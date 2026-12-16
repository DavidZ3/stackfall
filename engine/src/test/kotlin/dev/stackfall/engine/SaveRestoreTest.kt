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
    fun savedLockTimerAndGravityAccumulatorContinueTheLockCountdown() {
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
     * Ledge: the stack is 5 high on the left (cols 0..4), a 2-row floor on the right (cols 0..8 of rows 0..1).
     * The I piece lands on cols 3..4 at y = 3, which saves lowestY = 3. Two moves right
     * (x = 3 to 5) leave it grounded-then-airborne with resets = 2, with maxLockResets = 2.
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
        // lowest row (3) resets the resets count. It lands on the floor at y = 0 without locking.
        assertTrue(tickBoth(original, restored, 3000).events.isEmpty())
        // Grounded at 17000 ms for 200 ms, timer = 200 before the move.
        assertTrue(tickBoth(original, restored, 200).events.isEmpty())
        // Both games fell below the saved lowest row, which cleared the count: this move resets the timer.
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
     * Board for the scoring test. Rows 8 and 9 are missing only columns 4 and 5, so the O piece
     * (the second piece of seed 42) completes them: a double. Rows 0 to 7 are missing only column 9,
     * so the I pieces dropped down column 9 clear four rows each.
     */
    private val scoringBoard = Board.fromText(
        (listOf("####..####", "####..####") + List(8) { "#########." }).joinToString("\n"),
    )

    @Test
    fun savedScoringAndQueueStateSurvivesAQuadChainAndALevelUp() {
        val original = Game(GameConfig(seed = 42), scoringBoard)
        // Seed 42 bag: I O J L Z S T | I O J S T L Z | L I T O J S Z. Hold the first I for later.
        assertEquals(listOf<GameEvent>(GameEvent.Spawned(PieceType.I)), original.start().events)
        assertEquals(
            listOf(GameEvent.Held(PieceType.I), GameEvent.Spawned(PieceType.O)),
            original.tick(0, listOf(Input.Hold)).events,
        )

        // O falls 10 rows (y 18 to 8) and locks 499 ms after landing: a double worth 300 at level 1.
        assertEquals(
            listOf(
                GameEvent.PieceLocked(PieceType.O, listOf(Cell(4, 8), Cell(5, 8), Cell(4, 9), Cell(5, 9))),
                GameEvent.LinesCleared(rows = listOf(8, 9), points = 300, combo = 0, backToBack = false),
                GameEvent.Spawned(PieceType.J),
            ),
            original.tick(10499).events,
        )

        // Four pieces (J, L, Z, S) land in columns 3 to 5 without touching column 9 or clearing rows.
        for (next in listOf(PieceType.L, PieceType.Z, PieceType.S, PieceType.T)) {
            val events = tickUntilLock(original)
            assertEquals(2, events.size)
            assertEquals(GameEvent.Spawned(next), events.last())
        }

        // The active T goes to hold, and the held I comes back at the spawn position.
        assertEquals(
            listOf(GameEvent.Held(PieceType.T), GameEvent.Spawned(PieceType.I)),
            original.tick(0, listOf(Input.Hold)).events,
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
            original.tick(0, quad1).events,
        )

        // Quad 2 (the eighth piece, I): back-to-back, so 800 * 3 / 2 = 1200, plus combo 1 * 50 = 50 at level 1.
        // Drop 34. Score: 1134 + 34 + 1250 = 2418. Lines 10 reach level 2.
        val quad2 = listOf(Input.RotateCw) + repeatedMove(moveRight, 4) + listOf(Input.HardDrop)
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
            original.tick(0, quad2).events,
        )

        original.pause()
        val saved = original.save()
        assertEquals(2418L, saved.score)
        assertEquals(10, saved.lines)
        assertEquals(2, saved.level)
        assertEquals(1, saved.combo)
        assertEquals(true, saved.backToBack)
        assertEquals(PieceType.T, saved.hold)
        assertEquals(true, saved.holdAvailable)
        // Pieces 10 to 14 of seed 42 are J S T L Z, and the bag of seed 42 is now empty.
        assertEquals(listOf(PieceType.J, PieceType.S, PieceType.T, PieceType.L, PieceType.Z), saved.preview)
        assertEquals(emptyList(), saved.bagRemaining)
        assertEquals(ActivePiece(PieceType.O, Rotation.SPAWN, 4, 18), saved.active)

        // Eight more pieces, the first of them from bag 3 (L I T O J S Z), so the restored randomizer must refill the bag.
        // Each piece moves toward a side so the stacks stay low, then hard drops.
        val restored = Game.restore(saved)
        original.resume()
        restored.resume()
        val script = listOf(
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
        for (inputs in script) {
            val result = tickBoth(original, restored, 0, inputs)
            spawned += (result.events.last() as GameEvent.Spawned).type
        }
        // Spawned after each of the 8 locks: J S T L Z L I T (positions 10 to 17 of seed 42).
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
            val result = tickBoth(original, restored, 0, listOf(Input.HardDrop))
            spawned += (result.events.last() as GameEvent.Spawned).type
        }
        assertEquals(
            listOf(PieceType.O, PieceType.J, PieceType.L, PieceType.Z, PieceType.S, PieceType.T, PieceType.I, PieceType.O),
            spawned,
        )
        assertEquals(original.save(), restored.save())
    }
}
