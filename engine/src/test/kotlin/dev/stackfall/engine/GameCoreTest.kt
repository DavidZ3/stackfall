package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameCoreTest {

    private fun newGame(board: Board = Board.empty()): Game = Game(GameConfig(seed = 42), board)

    @Test
    fun newGameIsReadyWithNothingSpawned() {
        val game = newGame()
        val snapshot = game.snapshot()
        assertEquals(GameStatus.READY, snapshot.status)
        assertNull(snapshot.active)
        assertEquals(5, snapshot.next.size)
    }

    @Test
    fun startSpawnsFirstPieceAndSetsPlaying() {
        val game = newGame()
        val result = game.start()
        assertEquals(GameStatus.PLAYING, game.snapshot().status)
        assertEquals(listOf<GameEvent>(GameEvent.Spawned(PieceType.I)), result.events)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 17), result.snapshot.active)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, -2), result.snapshot.ghost)
        assertEquals(
            listOf(PieceType.O, PieceType.J, PieceType.L, PieceType.Z, PieceType.S),
            result.snapshot.next,
        )
    }

    @Test
    fun startTwiceThrows() {
        val game = newGame()
        game.start()
        assertFailsWith<IllegalStateException> { game.start() }
    }

    @Test
    fun negativeDtThrows() {
        val game = newGame()
        game.start()
        assertFailsWith<IllegalArgumentException> { game.tick(-1) }
    }

    @Test
    fun oneSecondMovesPieceOneRow() {
        val game = newGame()
        game.start()
        val snapshot = game.tick(1000).snapshot
        assertEquals(16, snapshot.active?.y)
        assertEquals(1000L, snapshot.elapsedMs)
    }

    @Test
    fun singleTickEqualsOneMillisecondTicks() {
        val oneCall = newGame()
        oneCall.start()
        oneCall.tick(1000)

        val manyCalls = newGame()
        manyCalls.start()
        repeat(1000) { manyCalls.tick(1) }

        assertEquals(oneCall.snapshot(), manyCalls.snapshot())
    }

    @Test
    fun pieceLocksAfterGroundedLockDelay() {
        val game = newGame()
        game.start()
        val before = game.tick(19498)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, -2), before.snapshot.active)
        assertTrue(before.events.isEmpty())

        val locked = game.tick(1)
        assertEquals(
            listOf(
                GameEvent.PieceLocked(
                    PieceType.I,
                    listOf(Cell(3, 0), Cell(4, 0), Cell(5, 0), Cell(6, 0)),
                ),
                GameEvent.Spawned(PieceType.O),
            ),
            locked.events,
        )
        assertEquals(ActivePiece(PieceType.O, Rotation.SPAWN, 4, 18), locked.snapshot.active)
        assertEquals("...IIII...", game.snapshot().board.toText(1))
    }

    @Test
    fun naturalLineClearScoresAndEmptiesBoard() {
        val game = newGame(Board.fromText("###....###"))
        game.start()
        val result = game.tick(19499)
        assertEquals(
            listOf(
                GameEvent.PieceLocked(
                    PieceType.I,
                    listOf(Cell(3, 0), Cell(4, 0), Cell(5, 0), Cell(6, 0)),
                ),
                GameEvent.LinesCleared(rows = listOf(0), points = 100, combo = 0, backToBack = false),
                GameEvent.Spawned(PieceType.O),
            ),
            result.events,
        )
        val snapshot = game.snapshot()
        assertEquals(100L, snapshot.score)
        assertEquals(1, snapshot.lines)
        assertEquals(Board.empty(), snapshot.board)
    }

    @Test
    fun blockOutEndsGameAtStart() {
        val game = newGame(blockedSpawnBoard())
        val result = game.start()
        assertEquals(listOf<GameEvent>(GameEvent.GameOver(GameOverReason.BLOCK_OUT)), result.events)
        assertEquals(GameStatus.GAME_OVER, game.snapshot().status)
        assertNull(game.snapshot().active)
    }

    @Test
    fun pauseStopsTimeAndResumeContinues() {
        val game = newGame()
        game.start()
        game.pause()
        val paused = game.tick(5000)
        assertTrue(paused.events.isEmpty())
        assertEquals(0L, paused.snapshot.elapsedMs)

        game.resume()
        val resumed = game.tick(1000)
        assertEquals(16, resumed.snapshot.active?.y)
    }

    @Test
    fun tickAfterGameOverChangesNothing() {
        val game = newGame(blockedSpawnBoard())
        game.start()
        val before = game.snapshot()
        val result = game.tick(1000)
        assertTrue(result.events.isEmpty())
        assertEquals(before, result.snapshot)
    }

    @Test
    fun rotationOnGroundedPieceResetsLockTimer() {
        // Empty board: the I piece reaches y = -2 (cells on row 0) at 19000 ms and is grounded from then on.
        // Only the (1, 2) kick fits there, so the rotated piece sits at (4, 0), vertical in column 6.
        val game = newGame()
        game.start()
        game.tick(19000)
        game.tick(300)
        assertEquals(301, game.save().lockTimerMs)
        val rotated = game.tick(0, listOf(Input.RotateCw))
        assertEquals(listOf<GameEvent>(GameEvent.Rotated), rotated.events)
        assertEquals(ActivePiece(PieceType.I, Rotation.RIGHT, 4, 0), rotated.snapshot.active)
        assertEquals(0, game.save().lockTimerMs)
        assertTrue(game.tick(499).events.isEmpty())
        assertEquals(
            listOf(
                GameEvent.PieceLocked(
                    PieceType.I,
                    listOf(Cell(6, 0), Cell(6, 1), Cell(6, 2), Cell(6, 3)),
                ),
                GameEvent.Spawned(PieceType.O),
            ),
            game.tick(1).events,
        )
    }

    @Test
    fun slidingOffLedgeOntoLowerFloorClearsLockResets() {
        // (6,18) supports the piece at x 3..6. (4,15) is the lower floor under x 2..5.
        val game = Game(GameConfig(seed = 42), boardOf(18 to "......#...", 15 to "....#....."))
        game.start()
        game.tick(0, listOf(Input.MoveRightPressed, Input.MoveRightReleased)) // x 4, grounded: reset 1
        game.tick(0, listOf(Input.MoveLeftPressed, Input.MoveLeftReleased)) // x 3, grounded: reset 2
        game.tick(0, listOf(Input.MoveLeftPressed, Input.MoveLeftReleased)) // x 2, leaves the ledge: reset 3
        assertEquals(3, game.save().lockResets)
        // Falls one row per 1000 ms: row 16 at 1000, row 15 at 2000, row 14 at 3000 (rests on (4,15)).
        game.tick(3000)
        val landed = game.save()
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 2, 14), game.snapshot().active)
        assertEquals(14, landed.lowestY)
        assertEquals(0, landed.lockResets)
        assertEquals(1, landed.lockTimerMs)
        game.tick(400)
        // Grounded move on the lower floor: resets the timer, so the lock is 500 ms after this move.
        val moved = game.tick(0, listOf(Input.MoveRightPressed, Input.MoveRightReleased))
        assertEquals(listOf<GameEvent>(GameEvent.Moved), moved.events)
        assertTrue(game.tick(499).events.isEmpty())
        assertEquals(
            listOf(
                GameEvent.PieceLocked(
                    PieceType.I,
                    listOf(Cell(3, 16), Cell(4, 16), Cell(5, 16), Cell(6, 16)),
                ),
                GameEvent.Spawned(PieceType.O),
            ),
            game.tick(1).events,
        )
    }

    @Test
    fun movingOntoLedgeFromAirDoesNotCountAsReset() {
        // (2,18) supports only the piece after it moves to x 2. The move starts in the air, so no reset.
        val game = Game(GameConfig(seed = 42), boardOf(18 to "..#......."))
        game.start()
        game.tick(0, listOf(Input.MoveLeftPressed, Input.MoveLeftReleased))
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 2, 17), game.snapshot().active)
        assertEquals(0, game.save().lockResets)
    }

    @Test
    fun rotationKickedOneRowDownSetsNewLowestRow() {
        // (0,0), (-2,0) and (1,0) are blocked by (5,20), (3,20) and (6,20). (-2,-1) checks column 3, rows 16..19,
        // which is free, so the piece drops to y = 16.
        val game = Game(GameConfig(seed = 42), boardOf(20 to "...#.##..."))
        game.start()
        val result = game.tick(0, listOf(Input.RotateCw))
        assertEquals(listOf<GameEvent>(GameEvent.Rotated), result.events)
        assertEquals(ActivePiece(PieceType.I, Rotation.RIGHT, 1, 16), result.snapshot.active)
        assertEquals(16, game.save().lowestY)
        assertEquals(0, game.save().lockResets)
    }

    @Test
    fun rotationBetweenLowestRowAndOldRowIsNotNewLowestRow() {
        // Lowest row is 17 (spawn). The first RotateCw fails kicks (0,0), (-2,0), (1,0), (-2,-1) on (5,18), (3,18),
        // (6,18), (3,18), and takes kick (1,2): RIGHT at (4,19), column 6 rows 19..22. Row 19 is above lowestY 17.
        // The second RotateCw (RIGHT to REVERSE, ENGINE 9) fails kicks (0,0), (-1,0), (2,0), (-1,2) on (5,20),
        // (5,20), (8,20), (4,22), and takes kick (2,-1): REVERSE at (6,18), cells on row 19. Row 18 is between
        // lowestY 17 and the old row 19. The rule compares with lowestY, so there is no new low: resets keep
        // counting (2) and the timer is 0 (grounded on (6,18), so the rotation itself reset it).
        val game = Game(
            GameConfig(seed = 42),
            boardOf(
                18 to "...#.##...",
                20 to ".....#..#.",
                22 to "....#.....",
            ),
        )
        game.start()
        game.tick(0, listOf(Input.RotateCw))
        assertEquals(ActivePiece(PieceType.I, Rotation.RIGHT, 4, 19), game.snapshot().active)
        assertEquals(1, game.save().lockResets)

        val second = game.tick(0, listOf(Input.RotateCw))
        assertEquals(listOf<GameEvent>(GameEvent.Rotated), second.events)
        assertEquals(ActivePiece(PieceType.I, Rotation.REVERSE, 6, 18), second.snapshot.active)
        val saved = game.save()
        assertEquals(17, saved.lowestY)
        assertEquals(2, saved.lockResets)
        assertEquals(0, saved.lockTimerMs)
    }

    @Test
    fun rotationInPlaceOnGroundedPieceCountsOneReset() {
        // The piece rests on (4,18). Rotating in place (kick (0,0)) is a successful rotation while grounded.
        // Its lowest row does not change, so the reset count must be 1, not cleared.
        val game = Game(GameConfig(seed = 42), boardOf(18 to "....#....."))
        game.start()
        game.tick(100)
        assertEquals(100, game.save().lockTimerMs)
        game.tick(0, listOf(Input.RotateCw))
        val saved = game.save()
        assertEquals(0, saved.lockTimerMs)
        assertEquals(1, saved.lockResets)
        assertEquals(ActivePiece(PieceType.I, Rotation.RIGHT, 3, 17), game.snapshot().active)
    }

    @Test
    fun sixteenthGroundedResetDoesNotExtendLockDelay() {
        // Row 4 supports columns 4..6. The I piece falls 14 rows (14000 ms) and rests at y 3 (cells on row 5).
        val game = Game(GameConfig(seed = 42), boardOf(4 to "....###..."))
        game.start()
        game.tick(14000)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 3), game.snapshot().active)
        assertEquals(1, game.save().lockTimerMs)
        // Fifteen grounded moves alternate between x 3 and x 4. Each one is a reset.
        for (move in 1..15) {
            val input = if (move % 2 == 1) Input.MoveRightPressed else Input.MoveLeftPressed
            val release = if (move % 2 == 1) Input.MoveRightReleased else Input.MoveLeftReleased
            game.tick(0, listOf(input, release))
        }
        assertEquals(15, game.save().lockResets)
        assertEquals(0, game.save().lockTimerMs)
        game.tick(100)
        assertEquals(100, game.save().lockTimerMs)
        // The sixteenth move is allowed, but it is past the cap: the timer keeps running.
        val sixteenth = game.tick(0, listOf(Input.MoveLeftPressed, Input.MoveLeftReleased))
        assertEquals(listOf<GameEvent>(GameEvent.Moved), sixteenth.events)
        assertEquals(15, game.save().lockResets)
        assertEquals(100, game.save().lockTimerMs)
        assertTrue(game.tick(399).events.isEmpty())
        // The timer reaches 500 at 100 + 399 + 1 ms after the fifteenth reset, so the piece locks then.
        assertEquals(
            listOf(
                GameEvent.PieceLocked(
                    PieceType.I,
                    listOf(Cell(3, 5), Cell(4, 5), Cell(5, 5), Cell(6, 5)),
                ),
                GameEvent.Spawned(PieceType.O),
            ),
            game.tick(1).events,
        )
        // The next piece starts with a full set of resets and an empty timer.
        assertEquals(0, game.save().lockResets)
        assertEquals(0, game.save().lockTimerMs)
    }

    @Test
    fun hardDropDuringGravityDoesNotCarryIntoNextPiece() {
        // tick(900) leaves 900 ms of gravity progress. The hard drop spawns O, which must start from zero.
        val game = newGame()
        game.start()
        game.tick(900)
        game.tick(0, listOf(Input.HardDrop))
        game.tick(99)
        assertEquals(18, game.snapshot().active?.y)
        assertEquals(99.0, game.save().gravityAccumulator)
        // The next row comes 1000 ms after the spawn: no move at 999 ms, a move at 1000 ms.
        game.tick(900)
        assertEquals(18, game.snapshot().active?.y)
        game.tick(1)
        assertEquals(17, game.snapshot().active?.y)
    }

    @Test
    fun autoShiftSlideToWallCountsAsGroundedReset() {
        // arrMs 0 slides to the wall at 170 ms (DAS). Support (4,18) holds the piece at x 3 and x 2 (cols 2..5),
        // but not at x 0 (cols 0..3). The slide starts grounded, so it is a reset; the piece then ends in the air.
        val game = Game(GameConfig(seed = 42, arrMs = 0), boardOf(18 to "....#....."))
        game.start()
        game.tick(0, listOf(Input.MoveLeftPressed)) // x 2, grounded: reset 1
        val slide = game.tick(170)
        assertEquals(listOf<GameEvent>(GameEvent.Moved), slide.events)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 0, 17), slide.snapshot.active)
        assertEquals(2, game.save().lockResets)
        assertEquals(0, game.save().lockTimerMs)
    }

    @Test
    fun groundedTimeDoesNotBuildGravityProgress() {
        // Level 10 is 64.151585 ms per row (ENGINE 8). The piece rests on (6,18) at x 3 for 100 ms, then slides to
        // x 2 in the air. While grounded, the accumulator counts up and is zeroed when it crosses 64.15 (at 65 ms),
        // so it is 35 when the piece leaves. The first row in the air then comes 30 ms later (35 + 30 = 65 > 64.15),
        // and the second at 94 ms. Without the grounded zeroing the accumulator would be 100 and a row would fall
        // at once. Checks at 20 ms and 40 ms keep clear of the 30 ms and 94 ms boundaries.
        val game = Game(GameConfig(seed = 42, startLevel = 10), boardOf(18 to "......#..."))
        game.start()
        game.tick(100)
        game.tick(0, listOf(Input.MoveLeftPressed, Input.MoveLeftReleased))
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 2, 17), game.snapshot().active)
        assertEquals(17, game.tick(20).snapshot.active?.y)
        assertEquals(16, game.tick(20).snapshot.active?.y)
    }

    @Test
    fun fractionalGravityRemainderCarriesBetweenRows() {
        // Level 3 is 617.796 ms per row (ENGINE 8). Row k lands at ceil(k * 617.796) ms, so row 15 lands at 9267 ms.
        // Resetting the accumulator to 0 instead of subtracting the interval would land row 15 at 15 * 618 = 9270 ms.
        // 9268 ms is 1.06 ms after the row-15 boundary and 2 ms before the drifted version, so it is not a tie.
        val game = Game(GameConfig(seed = 42, startLevel = 3))
        game.start()
        game.tick(9268)
        assertEquals(2, game.snapshot().active?.y)
    }

    @Test
    fun levelTwoFallsOneRowBetween792And794Ms() {
        // Level 2 is 793 ms per row (ENGINE.md section 8). Boundary 793 is not tested; 792 and 794 are.
        val game = Game(GameConfig(seed = 42, startLevel = 2))
        game.start()
        game.tick(792)
        assertEquals(17, game.snapshot().active?.y)
        game.tick(2)
        assertEquals(16, game.snapshot().active?.y)
        assertEquals(2, game.snapshot().level)
    }

    @Test
    fun restoredLevelTwoGravityUsesScoringLevelNotStartLevel() {
        // Level 2 reached by lines (10 lines), with startLevel 1 in the config.
        val game = restoredGame(boardText(), lines = 10, level = 2)
        game.tick(792)
        assertEquals(17, game.snapshot().active?.y)
        game.tick(2)
        assertEquals(16, game.snapshot().active?.y)
        assertEquals(2, game.snapshot().level)
    }

    @Test
    fun tenthLineClearEmitsLevelUpBetweenLinesClearedAndSpawn() {
        // Nine lines are already cleared, so this single-line clear is the tenth: level 1 + 10 / 10 = 2.
        // The hard drop lands the I piece on row 0 (19 rows), scoring 38 + 100 (level 1, no combo).
        val game = restoredGame(boardText(0 to "###....###"), lines = 9)
        val result = game.tick(0, listOf(Input.HardDrop))
        assertEquals(
            listOf(
                GameEvent.HardDropped(19),
                GameEvent.PieceLocked(
                    PieceType.I,
                    listOf(Cell(3, 0), Cell(4, 0), Cell(5, 0), Cell(6, 0)),
                ),
                GameEvent.LinesCleared(rows = listOf(0), points = 100, combo = 0, backToBack = false),
                GameEvent.LevelUp(2),
                GameEvent.Spawned(PieceType.O),
            ),
            result.events,
        )
        assertEquals(2, result.snapshot.level)
        assertEquals(10, result.snapshot.lines)
        assertEquals(138L, result.snapshot.score)
    }

    @Test
    fun consecutiveClearsCountComboAndBreakBackToBack() {
        // Rows 0..3 need column 0 for a vertical I (quad, 800). Rows 4..5 become rows 0..1 after the clear,
        // and an O in columns 0..1 completes them (double, 300 + combo 1 * 50 * level 1 = 350).
        val game = Game(
            GameConfig(seed = 42),
            boardOf(
                0 to ".#########",
                1 to ".#########",
                2 to ".#########",
                3 to ".#########",
                4 to "..########",
                5 to "..########",
            ),
        )
        game.start()
        val quad = game.tick(
            0,
            listOf(Input.RotateCcw) + pressAndRelease(Input.MoveLeftPressed, Input.MoveLeftReleased, 4) +
                listOf(Input.HardDrop),
        )
        assertEquals(
            listOf(
                GameEvent.Rotated,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.HardDropped(17),
                GameEvent.PieceLocked(
                    PieceType.I,
                    listOf(Cell(0, 0), Cell(0, 1), Cell(0, 2), Cell(0, 3)),
                ),
                GameEvent.LinesCleared(rows = listOf(0, 1, 2, 3), points = 800, combo = 0, backToBack = false),
                GameEvent.Spawned(PieceType.O),
            ),
            quad.events,
        )
        assertEquals(0, quad.snapshot.combo)
        assertEquals(true, quad.snapshot.backToBack)

        val double = game.tick(
            0,
            pressAndRelease(Input.MoveLeftPressed, Input.MoveLeftReleased, 4) + listOf(Input.HardDrop),
        )
        assertEquals(
            listOf(
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.HardDropped(18),
                GameEvent.PieceLocked(
                    PieceType.O,
                    listOf(Cell(0, 0), Cell(1, 0), Cell(0, 1), Cell(1, 1)),
                ),
                GameEvent.LinesCleared(rows = listOf(0, 1), points = 350, combo = 1, backToBack = false),
                GameEvent.Spawned(PieceType.J),
            ),
            double.events,
        )
        assertEquals(1, double.snapshot.combo)
        assertEquals(false, double.snapshot.backToBack)
        assertEquals(6, double.snapshot.lines)
    }

    @Test
    fun backToBackSurvivesZeroLineLockAndQuadPays1200() {
        // Rows 0..7 hold column 0 open. After the first quad, rows 4..7 become rows 0..3 with column 0 open again.
        // Preview is O, I, J, L, Z: O locks on rows 4..5 (no clear, combo reset), then the second I makes a quad.
        val text = boardText(0 to ".#########", 1 to ".#########", 2 to ".#########", 3 to ".#########",
            4 to ".#########", 5 to ".#########", 6 to ".#########", 7 to ".#########")
        val game = restoredGame(text, preview = listOf(PieceType.O, PieceType.I, PieceType.J, PieceType.L, PieceType.Z))
        val firstQuad = game.tick(
            0,
            listOf(Input.RotateCcw) + pressAndRelease(Input.MoveLeftPressed, Input.MoveLeftReleased, 4) +
                listOf(Input.HardDrop),
        )
        assertEquals(
            GameEvent.LinesCleared(rows = listOf(0, 1, 2, 3), points = 800, combo = 0, backToBack = false),
            firstQuad.events.single { it is GameEvent.LinesCleared },
        )
        assertEquals(true, firstQuad.snapshot.backToBack)

        val zeroLine = game.tick(0, listOf(Input.HardDrop))
        assertEquals(
            listOf(
                GameEvent.HardDropped(14),
                GameEvent.PieceLocked(
                    PieceType.O,
                    listOf(Cell(4, 4), Cell(5, 4), Cell(4, 5), Cell(5, 5)),
                ),
                GameEvent.Spawned(PieceType.I),
            ),
            zeroLine.events,
        )
        assertEquals(-1, zeroLine.snapshot.combo)
        assertEquals(true, zeroLine.snapshot.backToBack)
        assertEquals(4, zeroLine.snapshot.lines)

        val secondQuad = game.tick(
            0,
            listOf(Input.RotateCcw) + pressAndRelease(Input.MoveLeftPressed, Input.MoveLeftReleased, 4) +
                listOf(Input.HardDrop),
        )
        assertEquals(
            listOf(
                GameEvent.Rotated,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.Moved,
                GameEvent.HardDropped(17),
                GameEvent.PieceLocked(
                    PieceType.I,
                    listOf(Cell(0, 0), Cell(0, 1), Cell(0, 2), Cell(0, 3)),
                ),
                GameEvent.LinesCleared(rows = listOf(0, 1, 2, 3), points = 1200, combo = 0, backToBack = true),
                GameEvent.Spawned(PieceType.J),
            ),
            secondQuad.events,
        )
        assertEquals(true, secondQuad.snapshot.backToBack)
        assertEquals(0, secondQuad.snapshot.combo)
        assertEquals(8, secondQuad.snapshot.lines)
    }

    @Test
    fun lockWithEveryCellAboveVisibleAreaIsLockOut() {
        // The first RotateCw kicks the I piece to (4,19) with its column above the blocks. The second RotateCw
        // puts it horizontal on row 20. (7,19) stops the hard drop at once. Row 20 would be full after the lock,
        // so a clear-before-check bug would show a LinesCleared event.
        val game = Game(
            GameConfig(seed = 42),
            boardOf(
                18 to "...#.##...",
                19 to ".......#..",
                20 to "####....##",
            ),
        )
        game.start()
        val result = game.tick(0, listOf(Input.RotateCw, Input.RotateCw, Input.HardDrop))
        assertEquals(
            listOf(
                GameEvent.Rotated,
                GameEvent.Rotated,
                GameEvent.HardDropped(0),
                GameEvent.PieceLocked(
                    PieceType.I,
                    listOf(Cell(4, 20), Cell(5, 20), Cell(6, 20), Cell(7, 20)),
                ),
                GameEvent.GameOver(GameOverReason.LOCK_OUT),
            ),
            result.events,
        )
        assertEquals(GameStatus.GAME_OVER, result.snapshot.status)
        // The board keeps the full row: lines are not cleared when the game ends by lock out.
        assertEquals(PieceType.I, result.snapshot.board[0, 20])
        assertEquals(PieceType.I, result.snapshot.board[4, 20])
    }

    @Test
    fun lockWithSomeCellsVisibleIsNotLockOut() {
        // Same board, but the piece locks in column 6 with rows 19..22: one visible cell, so not lock out.
        // The next O cannot spawn because (5,18) is filled, which is the only game over expected here.
        val game = Game(
            GameConfig(seed = 42),
            boardOf(
                18 to "...#.##...",
                19 to ".......#..",
                20 to "####....##",
            ),
        )
        game.start()
        val result = game.tick(0, listOf(Input.RotateCw, Input.HardDrop))
        assertEquals(
            listOf(
                GameEvent.Rotated,
                GameEvent.HardDropped(0),
                GameEvent.PieceLocked(
                    PieceType.I,
                    listOf(Cell(6, 19), Cell(6, 20), Cell(6, 21), Cell(6, 22)),
                ),
                GameEvent.GameOver(GameOverReason.BLOCK_OUT),
            ),
            result.events,
        )
    }
}

private const val EMPTY_ROW = ".........."

/** Board text, top row first, with the given (height, row text) pairs and every other row empty. */
private fun boardText(vararg rows: Pair<Int, String>): String {
    val byHeight = rows.toMap()
    val top = rows.maxOfOrNull { it.first } ?: 0
    return (top downTo 0).joinToString("\n") { byHeight[it] ?: EMPTY_ROW }
}

private fun boardOf(vararg rows: Pair<Int, String>): Board = Board.fromText(boardText(*rows))

/** Board with rows 18 and 19 full, so a new piece cannot spawn. */
private fun blockedSpawnBoard(): Board = boardOf(18 to ".#########", 19 to ".#########")

private fun pressAndRelease(press: Input, release: Input, times: Int): List<Input> =
    List(times) { listOf(press, release) }.flatten()

/**
 * A PLAYING game restored from a fresh seed-42 game with the given board text and state changes. Used where a
 * test needs a particular queue or line count; the piece randomizer state stays the seed-42 state.
 */
private fun restoredGame(
    text: String,
    preview: List<PieceType>? = null,
    lines: Int = 0,
    level: Int = 1,
    combo: Int = -1,
    backToBack: Boolean = false,
): Game {
    val fresh = Game(GameConfig(seed = 42))
    fresh.start()
    val base = fresh.save()
    val saved = base.copy(
        boardText = text,
        preview = preview ?: base.preview,
        lines = lines,
        level = level,
        combo = combo,
        backToBack = backToBack,
    )
    return Game.restore(saved).also { it.resume() }
}
