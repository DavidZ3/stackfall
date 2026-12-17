package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.test.fail

private const val MAX_LOCK_WAIT_MS = 20_000

class SaveRestoreTest {

    private val releaseAll = listOf(Input.MoveLeftReleased, Input.MoveRightReleased, Input.SoftDropReleased)
    private val moveLeft = listOf(Input.MoveLeftPressed, Input.MoveLeftReleased)
    private val moveRight = listOf(Input.MoveRightPressed, Input.MoveRightReleased)

    private fun playFor(game: Game, steps: List<Pair<Long, List<Input>>>) {
        for ((dt, inputs) in steps) game.tick(dt, inputs)
    }

    /** Ticks both games with the same input and checks they agree. Returns the original's result. */
    private fun tickBoth(original: Game, restored: Game, dtMs: Long, inputs: List<Input> = emptyList()): TickResult {
        val a = original.tick(dtMs, inputs)
        val b = restored.tick(dtMs, inputs)
        assertEquals(a.snapshot, b.snapshot)
        assertEquals(a.events, b.events)
        return a
    }

    /** Ticks 1 ms at a time until a piece locks, and returns the events of that millisecond. */
    private fun tickUntilLock(game: Game): List<GameEvent> {
        repeat(MAX_LOCK_WAIT_MS) {
            val events = game.tick(1).events
            if (events.any { it is GameEvent.PieceLocked }) return events
        }
        fail("no piece locked within $MAX_LOCK_WAIT_MS ms")
    }

    private fun repeatedMove(move: List<Input>, count: Int): List<Input> = List(count) { move }.flatten()

    private fun spawnedType(events: List<GameEvent>): PieceType = (events.last() as GameEvent.Spawned).type

    @Test
    fun roundTripRestoresIdenticalSnapshot() {
        val script = scriptedInputs(99, 400)
        val original = Game(GameConfig(seed = 1234))
        original.start()
        playFor(original, script.take(200))
        original.tick(0, releaseAll)
        assertEquals(GameStatus.PLAYING, original.status)
        original.pause()

        val saved = original.save()
        val restored = Game.restore(saved)

        assertEquals(original.snapshot(), restored.snapshot())
        assertEquals(GameStatus.PAUSED, restored.status)
    }

    @Test
    fun restoredGameContinuesIdentically() {
        val script = scriptedInputs(99, 400)
        val original = Game(GameConfig(seed = 1234))
        original.start()
        playFor(original, script.take(200))
        original.tick(0, releaseAll)
        original.pause()
        val restored = Game.restore(original.save())

        original.resume()
        restored.resume()
        for ((dt, inputs) in script.drop(200)) {
            val a = original.tick(dt, inputs)
            val b = restored.tick(dt, inputs)
            assertEquals(a.snapshot, b.snapshot)
            assertEquals(a.events, b.events)
        }
    }

    @Test
    fun saveOnReadyGameThrows() {
        val game = Game(GameConfig(seed = 42))
        assertFailsWith<IllegalStateException> { game.save() }
    }

    @Test
    fun saveOnGameOverGameThrows() {
        val rows = listOf(".#########", ".#########") + List(18) { ".........." }
        val game = Game(GameConfig(seed = 42), Board.fromText(rows.joinToString("\n")))
        game.start()
        assertEquals(GameStatus.GAME_OVER, game.status)
        assertFailsWith<IllegalStateException> { game.save() }
    }

    @Test
    fun savedBoardHasFortyLines() {
        val game = Game(GameConfig(seed = 42))
        game.start()
        game.pause()
        assertEquals(Board.HEIGHT, game.save().boardText.lines().size)
    }

    @Test
    fun savedBoardRestoresTheSameCells() {
        val board = Board.fromText(listOf("#.........", "##...#####", ".........#").joinToString("\n"))
        val game = Game(GameConfig(seed = 42), board)
        game.start()
        game.pause()
        assertEquals(board, Board.fromText(game.save().boardText))
    }

    @Test
    fun savedGravityAccumulatorSetsWhenThePieceFallsAfterRestore() {
        val original = Game(GameConfig(seed = 42))
        original.start()
        original.tick(1500)
        original.pause()

        val saved = original.save()
        // Level 1 falls one row per 1000 ms. The piece fell at 1000 ms, so 500 ms of progress is saved.
        assertEquals(500.0, saved.gravityAccumulator)
        assertEquals(16, saved.lowestY)
        assertEquals(0, saved.lockTimerMs)
        assertEquals(0, saved.lockResets)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 16), saved.active)

        val restored = Game.restore(saved)
        original.resume()
        restored.resume()
        // The next row is due at 2000 ms, so 499 ms after the save the piece is still at y = 16.
        val before = tickBoth(original, restored, 499)
        assertEquals(16, before.snapshot.active?.y)
        assertTrue(before.events.isEmpty())
        // At 2000 ms the piece falls to y = 15 in both games.
        val after = tickBoth(original, restored, 1)
        assertEquals(15, after.snapshot.active?.y)
        assertEquals(listOf<GameEvent>(), after.events)
    }

    /**
     * Level 1 piece on an empty board, grounded at y = -2 from 19000 ms. A left move at 19000 ms
     * resets the lock timer (resets = 1). After 300 more grounded ms the timer reads 300 and
     * the piece locks at 500 ms of grounded time.
     */
    private fun groundedGame(): Game {
        val game = Game(GameConfig(seed = 42, maxLockResets = 2))
        game.start()
        game.tick(19000)
        game.tick(0, moveLeft)
        game.tick(300)
        game.pause()
        return game
    }

    @Test
    fun savedLockTimerContinuesTheLockCountdown() {
        val original = groundedGame()

        val saved = original.save()
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 2, -2), saved.active)
        assertEquals(300, saved.lockTimerMs)
        assertEquals(1, saved.lockResets)
        assertEquals(-2, saved.lowestY)
        assertEquals(300.0, saved.gravityAccumulator)
        assertEquals(19300L, saved.elapsedMs)

        val restored = Game.restore(saved)
        original.resume()
        restored.resume()
        // 200 more grounded ms: not locked yet. One more ms reaches 500 and the piece locks.
        assertTrue(tickBoth(original, restored, 199).events.isEmpty())
        val locked = tickBoth(original, restored, 1)
        assertEquals(
            listOf(
                GameEvent.PieceLocked(
                    PieceType.I,
                    listOf(Cell(2, 0), Cell(3, 0), Cell(4, 0), Cell(5, 0)),
                ),
                GameEvent.Spawned(PieceType.O),
            ),
            locked.events,
        )
    }

    @Test
    fun restoredPieceStillUsesTheSavedLockResetCount() {
        val original = groundedGame()
        val restored = Game.restore(original.save())
        original.resume()
        restored.resume()

        // Cap is 2 and one reset is used, so this move resets the timer (resets = 2).
        tickBoth(original, restored, 0, moveRight)
        tickBoth(original, restored, 400)
        // The cap is reached, so this move does not reset the timer: it stays at 400.
        tickBoth(original, restored, 0, moveLeft)
        assertTrue(tickBoth(original, restored, 99).events.isEmpty())
        // The timer reaches 500 now. Both games lock the piece back at x = 2 in the same millisecond.
        val locked = tickBoth(original, restored, 1)
        assertEquals(GameEvent.PieceLocked(PieceType.I, listOf(Cell(2, 0), Cell(3, 0), Cell(4, 0), Cell(5, 0))), locked.events[0])
        assertEquals(GameEvent.Spawned(PieceType.O), locked.events[1])
    }

    /**
     * A one-row shelf at y = 4 (cols 0 to 4), empty rows 2 and 3 under it, and a two-row floor
     * at y = 0 and 1 (cols 0 to 8). Column 9 is empty everywhere.
     */
    private val ledgeBoard = Board.fromText(
        listOf("#####.....", "..........", "..........", "#########.", "#########.").joinToString("\n"),
    )

    @Test
    fun savedLowestRowAfterALedgeDecidesWhetherTheLockResetCounts() {
        val original = Game(GameConfig(seed = 42, maxLockResets = 2), ledgeBoard)
        original.start()
        original.tick(14000)
        original.tick(0, moveRight)
        original.tick(0, moveRight)
        original.pause()

        val saved = original.save()
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 5, 3), saved.active)
        assertEquals(3, saved.lowestY)
        assertEquals(2, saved.lockResets)
        assertEquals(0, saved.lockTimerMs)
        assertEquals(0.0, saved.gravityAccumulator)

        val restored = Game.restore(saved)
        original.resume()
        restored.resume()
        // The piece falls to y = 2, 1, 0 (at 15000, 16000 and 17000 ms). Going below the saved
        // lowest row (3) clears the reset count, and it lands on the floor at y = 0 without locking.
        assertTrue(tickBoth(original, restored, 3000).events.isEmpty())
        // Grounded at 17000 ms: the landing step set the timer to 1, so after 200 more ms it reads 201.
        assertTrue(tickBoth(original, restored, 200).events.isEmpty())
        // Both games fell below the saved lowest row, so the count was cleared: this move resets the timer.
        assertEquals(listOf<GameEvent>(GameEvent.Moved), tickBoth(original, restored, 0, moveLeft).events)
        // 499 ms after the move, not yet locked.
        assertTrue(tickBoth(original, restored, 499).events.isEmpty())
        // 500 ms after the move the piece locks at x = 4, y = 2.
        val locked = tickBoth(original, restored, 1)
        assertEquals(
            listOf(
                GameEvent.PieceLocked(
                    PieceType.I,
                    listOf(Cell(4, 2), Cell(5, 2), Cell(6, 2), Cell(7, 2)),
                ),
                GameEvent.Spawned(PieceType.O),
            ),
            locked.events,
        )
        assertEquals(original.save(), restored.save())
    }

    /**
     * Columns 3 to 6 are filled in rows 0 and 1, so an I piece dropped at x = 3 lands at y = 0 (SPAWN cells
     * on row 2). Clockwise rotation: kicks 0 to 3 are blocked (cells hit the support or the floor), and kick 4
     * (+1, +2) puts it at RIGHT (4, 2): two rows above its lowest row 0 (ENGINE.md 9, table I, SPAWN to RIGHT).
     */
    private val liftedBoard = Board.fromText(listOf("...####...", "...####...").joinToString("\n"))

    @Test
    fun restoredLowestRowBelowALiftedPieceKeepsTheResetCount() {
        val original = Game(GameConfig(seed = 42, maxLockResets = 2), liftedBoard)
        original.start()
        // The I piece lands at y = 0 after 17000 ms (17 rows at 1000 ms each).
        original.tick(17000)
        // Rotation lifts it to RIGHT (4, 2) (resets 1). One step right to x = 5 leaves the support:
        // column 7 is empty below, so the piece is airborne with resets = 2 (the cap).
        original.tick(0, listOf(Input.RotateCw))
        original.tick(0, moveRight)
        original.pause()

        val saved = original.save()
        assertEquals(ActivePiece(PieceType.I, Rotation.RIGHT, 5, 2), saved.active)
        // lowestY is the lowest row reached (0), not the piece row (2).
        assertEquals(0, saved.lowestY)
        assertEquals(2, saved.lockResets)
        assertEquals(0, saved.lockTimerMs)

        val restored = Game.restore(saved)
        original.resume()
        restored.resume()
        // The piece falls to y = 1 and y = 0 (not below lowestY 0 at y = 1, so no reset),
        // lands on the floor at 19000 ms with the timer at 1.
        assertTrue(tickBoth(original, restored, 2000).events.isEmpty())
        // 200 more grounded ms: timer 201.
        assertTrue(tickBoth(original, restored, 200).events.isEmpty())
        // The cap is reached, so this move does not reset: the timer keeps running (201).
        assertEquals(listOf<GameEvent>(GameEvent.Moved), tickBoth(original, restored, 0, moveRight).events)
        // 298 more ms: timer 499, not locked.
        assertTrue(tickBoth(original, restored, 298).events.isEmpty())
        // Timer reaches 500 in the original. A restored game that lost the lowest row would have reset.
        val locked = tickBoth(original, restored, 1)
        assertEquals(
            listOf(
                GameEvent.PieceLocked(PieceType.I, listOf(Cell(8, 0), Cell(8, 1), Cell(8, 2), Cell(8, 3))),
                GameEvent.Spawned(PieceType.O),
            ),
            locked.events,
        )
    }

    /**
     * Rows 12 and 13 are missing only columns 4 and 5, so the O piece (the second piece of seed 42)
     * completes them: a double. Rows 0 to 11 are missing only column 9, so I pieces dropped down
     * column 9 clear four rows each.
     */
    private val scoringBoard = Board.fromText(
        (listOf("####..####", "####..####") + List(12) { "#########." }).joinToString("\n"),
    )

    /**
     * Plays from the start to just after the first quad: a double, then a quad. The I piece that the
     * queue holds next is active afterwards, and the back-to-back chain is on with combo 0.
     */
    private fun playToFirstQuad(): Game {
        val game = Game(GameConfig(seed = 42), scoringBoard)
        // Seed 42 bag: I O J L Z S T | I O J S T L Z | L I T O J S Z. The first I goes to hold.
        assertEquals(listOf<GameEvent>(GameEvent.Spawned(PieceType.I)), game.start().events)
        assertEquals(
            listOf(GameEvent.Held(PieceType.I), GameEvent.Spawned(PieceType.O)),
            game.tick(0, listOf(Input.Hold)).events,
        )

        // O falls 6 rows (y 18 to 12) and locks 499 ms after landing at 6000 ms: a double worth 300 at level 1.
        assertEquals(
            listOf(
                GameEvent.PieceLocked(PieceType.O, listOf(Cell(4, 12), Cell(5, 12), Cell(4, 13), Cell(5, 13))),
                GameEvent.LinesCleared(rows = listOf(12, 13), points = 300, combo = 0, backToBack = false),
                GameEvent.Spawned(PieceType.J),
            ),
            game.tick(6499).events,
        )

        // Four pieces (J, L, Z, S) move to columns 0 to 2 or 6 to 8, so none touches column 9 or
        // blocks the spawn area, and no row is completed.
        val fillerMoves = listOf(
            repeatedMove(moveLeft, 3),
            repeatedMove(moveRight, 3),
            repeatedMove(moveLeft, 3),
            repeatedMove(moveRight, 3),
        )
        val afterFiller = listOf(PieceType.L, PieceType.Z, PieceType.S, PieceType.T)
        for (index in afterFiller.indices) {
            game.tick(0, fillerMoves[index])
            val events = tickUntilLock(game)
            assertEquals(2, events.size)
            assertEquals(GameEvent.Spawned(afterFiller[index]), events.last())
        }

        // The active T goes to hold, and the held I comes back at the spawn position.
        assertEquals(
            listOf(GameEvent.Held(PieceType.T), GameEvent.Spawned(PieceType.I)),
            game.tick(0, listOf(Input.Hold)).events,
        )

        // Quad 1: rotate clockwise (column 5), move right 4 columns to column 9, drop 17 rows (2 points each).
        // Score: 300 + 34 + 800 = 1134, lines 6, back-to-back on, combo 0.
        val quad1 = listOf(Input.RotateCw) + repeatedMove(moveRight, 4) + listOf(Input.HardDrop)
        assertEquals(
            listOf(
                GameEvent.Rotated,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.HardDropped(17),
                GameEvent.PieceLocked(PieceType.I, listOf(Cell(9, 0), Cell(9, 1), Cell(9, 2), Cell(9, 3))),
                GameEvent.LinesCleared(rows = listOf(0, 1, 2, 3), points = 800, combo = 0, backToBack = false),
                GameEvent.Spawned(PieceType.I),
            ),
            game.tick(0, quad1).events,
        )
        return game
    }

    /** The quad 2 keys: rotate, move to column 9, hard drop. Used after [playToFirstQuad]. */
    private val quadKeys = listOf(Input.RotateCw) + repeatedMove(moveRight, 4) + listOf(Input.HardDrop)

    /**
     * Plays from the start to just after the second quad: a double, then two back-to-back quads.
     * The O piece of the ninth piece is active afterwards, with combo 1 and back-to-back on.
     */
    private fun playToSecondQuad(): Game {
        val game = playToFirstQuad()
        // Quad 2 (the eighth piece, I): back-to-back, so 800 * 3 / 2 = 1200, plus combo 1 * 50 = 50 at level 1.
        // Drop 34. Score: 1134 + 34 + 1250 = 2418. Lines 10 reach level 2.
        assertEquals(
            listOf(
                GameEvent.Rotated,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.HardDropped(17),
                GameEvent.PieceLocked(PieceType.I, listOf(Cell(9, 0), Cell(9, 1), Cell(9, 2), Cell(9, 3))),
                GameEvent.LinesCleared(rows = listOf(0, 1, 2, 3), points = 1250, combo = 1, backToBack = true),
                GameEvent.LevelUp(2),
                GameEvent.Spawned(PieceType.O),
            ),
            game.tick(0, quadKeys).events,
        )
        return game
    }

    @Test
    fun savedScoringAndQueueStateAfterTheFirstQuad() {
        val original = playToFirstQuad()
        original.pause()

        val saved = original.save()
        assertEquals(1134L, saved.score)
        assertEquals(6, saved.lines)
        assertEquals(1, saved.level)
        assertEquals(0, saved.combo)
        assertEquals(true, saved.backToBack)
        assertEquals(PieceType.T, saved.hold)
        assertEquals(true, saved.holdAvailable)
        // Queue after the first quad: the active piece is I (piece 8), then O J S T L (pieces 9 to 13).
        // Piece 14 (Z) is the only one left in bag 2.
        assertEquals(listOf(PieceType.O, PieceType.J, PieceType.S, PieceType.T, PieceType.L), saved.preview)
        assertEquals(listOf(PieceType.Z), saved.bagRemaining)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 17), saved.active)
        assertEquals(17, saved.lowestY)
        assertEquals(0, saved.lockResets)
        assertEquals(0.0, saved.gravityAccumulator)
    }

    @Test
    fun restoredQuadClearsWithTheSavedComboAndBackToBack() {
        val original = playToFirstQuad()
        original.pause()
        val restored = Game.restore(original.save())
        // Right after the restore both games report the same state, including combo 0 and back-to-back on.
        assertEquals(original.snapshot(), restored.snapshot())
        assertEquals(0, restored.snapshot().combo)
        assertEquals(true, restored.snapshot().backToBack)
        original.resume()
        restored.resume()

        // Quad 2 right after the restore: back-to-back on, so 800 * 3 / 2 = 1200; combo 0 -> 1, so + 50 * 1 * 1.
        // Points 1250 (a combo of 0 or a back-to-back flag of false would give 1200 or 800), level 1 -> 2.
        assertEquals(
            listOf(
                GameEvent.Rotated,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.HardDropped(17),
                GameEvent.PieceLocked(PieceType.I, listOf(Cell(9, 0), Cell(9, 1), Cell(9, 2), Cell(9, 3))),
                GameEvent.LinesCleared(rows = listOf(0, 1, 2, 3), points = 1250, combo = 1, backToBack = true),
                GameEvent.LevelUp(2),
                GameEvent.Spawned(PieceType.O),
            ),
            tickBoth(original, restored, 0, quadKeys).events,
        )
        assertEquals(1, restored.snapshot().combo)
        assertEquals(true, restored.snapshot().backToBack)
        assertEquals(2418L, restored.snapshot().score)
        assertEquals(original.save(), restored.save())
    }

    @Test
    fun restoredGameWithComboKeepsTheSameQueueAcrossTheBagRefill() {
        val original = playToSecondQuad()
        original.pause()
        val saved = original.save()
        assertEquals(1, saved.combo)
        assertEquals(true, saved.backToBack)
        assertEquals(2, saved.level)
        assertEquals(emptyList(), saved.bagRemaining)

        val restored = Game.restore(saved)
        // Right after the restore both games report combo 1, back-to-back on, level 2.
        assertEquals(original.snapshot(), restored.snapshot())
        assertEquals(1, restored.snapshot().combo)
        assertEquals(true, restored.snapshot().backToBack)
        original.resume()
        restored.resume()

        // Eight pieces (O J S T L Z L I), each moved away from column 9 and hard dropped. None
        // completes a row, so the queue crosses the bag refill (piece 15 is the first of bag 3).
        val drops = listOf(
            repeatedMove(moveLeft, 4),
            repeatedMove(moveRight, 3),
            repeatedMove(moveLeft, 3),
            repeatedMove(moveRight, 3),
            repeatedMove(moveLeft, 3),
            repeatedMove(moveRight, 3),
            repeatedMove(moveLeft, 3),
            repeatedMove(moveLeft, 3),
        ).map { it + Input.HardDrop }
        val spawned = mutableListOf<PieceType>()
        for (inputs in drops) {
            spawned += spawnedType(tickBoth(original, restored, 0, inputs).events)
        }
        // Spawned after each of the 8 locks: seed 42 pieces 10 to 17 are J S T L Z L I T.
        assertEquals(
            listOf(PieceType.J, PieceType.S, PieceType.T, PieceType.L, PieceType.Z, PieceType.L, PieceType.I, PieceType.T),
            spawned,
        )
        assertEquals(original.save(), restored.save())
    }

    @Test
    fun savedUsedHoldStaysUnavailableAfterRestore() {
        val original = Game(GameConfig(seed = 42))
        original.start()
        // The first Hold stores the I piece and spawns O. The hold is now used for this piece.
        assertEquals(
            listOf(GameEvent.Held(PieceType.I), GameEvent.Spawned(PieceType.O)),
            original.tick(0, listOf(Input.Hold)).events,
        )
        original.pause()

        val saved = original.save()
        assertEquals(PieceType.I, saved.hold)
        assertEquals(false, saved.holdAvailable)

        val restored = Game.restore(saved)
        original.resume()
        restored.resume()
        // A second Hold before the next lock does nothing, in both games.
        assertTrue(tickBoth(original, restored, 0, listOf(Input.Hold)).events.isEmpty())
        assertEquals(original.save(), restored.save())
    }

    @Test
    fun restoredGameDrawsTheSameBagPiecesAcrossTheRefill() {
        val original = Game(GameConfig(seed = 42))
        original.start()
        original.pause()

        val saved = original.save()
        // Seed 42 bag 1 is I O J L Z S T. After the first piece (I) and the preview, only T remains.
        assertEquals(listOf(PieceType.T), saved.bagRemaining)
        assertEquals(listOf(PieceType.O, PieceType.J, PieceType.L, PieceType.Z, PieceType.S), saved.preview)

        val restored = Game.restore(saved)
        original.resume()
        restored.resume()
        // Hard drop 8 pieces in a row. Spawned pieces after each lock: O J L Z S T I O (seed 42, pieces 2 to 9).
        val spawned = mutableListOf<PieceType>()
        repeat(8) {
            spawned += spawnedType(tickBoth(original, restored, 0, listOf(Input.HardDrop)).events)
        }
        assertEquals(
            listOf(PieceType.O, PieceType.J, PieceType.L, PieceType.Z, PieceType.S, PieceType.T, PieceType.I, PieceType.O),
            spawned,
        )
        assertEquals(original.save(), restored.save())
    }

    // Validation (ENGINE.md section 15): every rule rejects its first invalid value and accepts the boundary.

    /** A saved game with a piece in play, from a fresh seed-42 game. */
    private fun validSaved(): SavedGame {
        val game = Game(GameConfig(seed = 42))
        game.start()
        game.pause()
        return game.save()
    }

    private fun assertRejected(saved: SavedGame) {
        assertFailsWith<IllegalArgumentException> { Game.restore(saved) }
    }

    /** Restores [saved] and checks it ticks without throwing after resume. */
    private fun assertRestoresAndTicks(saved: SavedGame) {
        val game = Game.restore(saved)
        game.resume()
        game.tick(1000)
    }

    /** [boardText] of 40 lines with the cell at ([x], [y]) filled with an I. */
    private fun boardWithCell(x: Int, y: Int): String {
        val lines = MutableList(Board.HEIGHT) { ".".repeat(Board.WIDTH) }
        val row = Board.HEIGHT - 1 - y
        lines[row] = lines[row].replaceRange(x, x + 1, "I")
        return lines.joinToString("\n")
    }

    @Test
    fun restoreRejectsASavedGameWithNoActivePiece() {
        assertRejected(validSaved().copy(active = null))
    }

    @Test
    fun restoreRejectsAnActivePieceOverlappingTheBoard() {
        val saved = validSaved()
        val cell = saved.active!!.cells().first()
        assertRejected(saved.copy(boardText = boardWithCell(cell.x, cell.y)))
    }

    @Test
    fun restoreAcceptsAnActivePieceNextToFilledCells() {
        val saved = validSaved()
        val cell = saved.active!!.cells().first()
        assertRestoresAndTicks(saved.copy(boardText = boardWithCell(cell.x, cell.y - 1)))
    }

    @Test
    fun restoreRejectsAnActivePieceOutsideTheBoard() {
        val piece = validSaved().active!!
        assertRejected(validSaved().copy(active = piece.copy(x = -5)))
        assertRejected(validSaved().copy(active = piece.copy(x = Board.WIDTH)))
        assertRejected(validSaved().copy(active = piece.copy(y = -10)))
        assertRejected(validSaved().copy(active = piece.copy(y = Board.HEIGHT)))
    }

    @Test
    fun restoreAcceptsAnActivePieceTouchingTheFloorAndTheWalls() {
        val saved = validSaved()
        // A SPAWN I piece occupies its box row 2 and columns x to x + 3.
        assertRestoresAndTicks(saved.copy(active = ActivePiece(PieceType.I, Rotation.SPAWN, 0, -2)))
        assertRestoresAndTicks(saved.copy(active = ActivePiece(PieceType.I, Rotation.SPAWN, 6, -2)))
    }

    @Test
    fun restoreRejectsALevelBelowOne() {
        assertRejected(validSaved().copy(level = 0))
        assertRejected(validSaved().copy(level = -3))
    }

    @Test
    fun restoreAcceptsLevelOneAndALevelAboveTheGravityCap() {
        assertRestoresAndTicks(validSaved().copy(level = 1))
        assertRestoresAndTicks(validSaved().copy(level = 50))
    }

    @Test
    fun restoreRejectsNegativeLines() {
        assertRejected(validSaved().copy(lines = -1))
    }

    @Test
    fun restoreAcceptsZeroLines() {
        assertRestoresAndTicks(validSaved().copy(lines = 0))
    }

    @Test
    fun restoreRejectsNegativeScore() {
        assertRejected(validSaved().copy(score = -1L))
    }

    @Test
    fun restoreAcceptsZeroScore() {
        assertRestoresAndTicks(validSaved().copy(score = 0L))
    }

    @Test
    fun restoreRejectsAComboBelowMinusOne() {
        assertRejected(validSaved().copy(combo = -2))
    }

    @Test
    fun restoreAcceptsNoComboAndComboZero() {
        assertRestoresAndTicks(validSaved().copy(combo = -1))
        assertRestoresAndTicks(validSaved().copy(combo = 0))
    }

    @Test
    fun restoreRejectsNegativeLockResets() {
        assertRejected(validSaved().copy(lockResets = -1))
    }

    @Test
    fun restoreAcceptsZeroLockResets() {
        assertRestoresAndTicks(validSaved().copy(lockResets = 0))
    }

    @Test
    fun restoreRejectsANegativeLockTimer() {
        assertRejected(validSaved().copy(lockTimerMs = -1))
    }

    @Test
    fun restoreAcceptsAZeroLockTimer() {
        assertRestoresAndTicks(validSaved().copy(lockTimerMs = 0))
    }

    @Test
    fun restoreRejectsANegativeNaNOrInfiniteGravityAccumulator() {
        assertRejected(validSaved().copy(gravityAccumulator = -0.5))
        assertRejected(validSaved().copy(gravityAccumulator = Double.NaN))
        assertRejected(validSaved().copy(gravityAccumulator = Double.POSITIVE_INFINITY))
        assertRejected(validSaved().copy(gravityAccumulator = Double.NEGATIVE_INFINITY))
    }

    @Test
    fun restoreAcceptsZeroAndHugeGravityAccumulators() {
        assertRestoresAndTicks(validSaved().copy(gravityAccumulator = 0.0))
        assertRestoresAndTicks(validSaved().copy(gravityAccumulator = Double.MAX_VALUE))
    }

    @Test
    fun restoreRejectsNegativeElapsedTime() {
        assertRejected(validSaved().copy(elapsedMs = -1L))
    }

    @Test
    fun restoreAcceptsZeroElapsedTime() {
        assertRestoresAndTicks(validSaved().copy(elapsedMs = 0L))
    }
}
