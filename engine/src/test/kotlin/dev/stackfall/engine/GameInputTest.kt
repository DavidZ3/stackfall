package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GameInputTest {

    private fun newGame(board: Board = Board.empty()): Game = Game(GameConfig(seed = 42), board)

    private fun startedGame(board: Board = Board.empty()): Game {
        val game = newGame(board)
        game.start()
        return game
    }

    @Test
    fun hardDropLocksPieceAndScores() {
        val game = startedGame()
        val result = game.tick(0, listOf(Input.HardDrop))
        assertEquals(
            listOf(
                GameEvent.HardDropped(19),
                GameEvent.PieceLocked(PieceType.I, listOf(Cell(3, 0), Cell(4, 0), Cell(5, 0), Cell(6, 0))),
                GameEvent.Spawned(PieceType.O),
            ),
            result.events,
        )
        assertEquals(38L, result.snapshot.score)
    }

    @Test
    fun holdTwiceInOneTickHoldsOnce() {
        val game = startedGame()
        val result = game.tick(0, listOf(Input.Hold, Input.Hold))
        assertEquals(listOf(GameEvent.Held(PieceType.I), GameEvent.Spawned(PieceType.O)), result.events)
        assertEquals(PieceType.I, result.snapshot.hold)
        assertEquals(false, result.snapshot.holdAvailable)
        assertEquals(ActivePiece(PieceType.O, Rotation.SPAWN, 4, 18), result.snapshot.active)
    }

    @Test
    fun holdSwapReturnsHeldPieceAfterLock() {
        val game = startedGame()
        game.tick(0, listOf(Input.Hold))
        val result = game.tick(0, listOf(Input.HardDrop, Input.Hold))
        assertEquals(
            listOf(
                GameEvent.HardDropped(18),
                GameEvent.PieceLocked(PieceType.O, listOf(Cell(4, 0), Cell(5, 0), Cell(4, 1), Cell(5, 1))),
                GameEvent.Spawned(PieceType.J),
                GameEvent.Held(PieceType.J),
                GameEvent.Spawned(PieceType.I),
            ),
            result.events,
        )
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 17), result.snapshot.active)
        assertEquals(PieceType.J, result.snapshot.hold)
    }

    @Test
    fun moveLeftPressedShiftsOneColumn() {
        val game = startedGame()
        val result = game.tick(0, listOf(Input.MoveLeftPressed))
        assertEquals(2, result.snapshot.active?.x)
        assertEquals(listOf<GameEvent>(GameEvent.Moved), result.events)
    }

    @Test
    fun moveRightPressedShiftsOneColumnRight() {
        val game = startedGame()
        val result = game.tick(0, listOf(Input.MoveRightPressed))
        assertEquals(4, result.snapshot.active?.x)
        assertEquals(listOf<GameEvent>(GameEvent.Moved), result.events)
    }

    @Test
    fun autoShiftRepeatsAfterDelayThenAtRate() {
        val game = startedGame()
        game.tick(0, listOf(Input.MoveLeftPressed))
        val movedAt = mutableListOf<Int>()
        for (ms in 1..500) {
            if (game.tick(1).events.contains(GameEvent.Moved)) movedAt += ms
        }
        assertEquals(listOf(170, 220), movedAt)
        assertEquals(0, game.snapshot().active?.x)
        assertEquals(emptyList<GameEvent>(), game.tick(500).events)
    }

    @Test
    fun releaseStopsAutoShift() {
        val game = startedGame()
        game.tick(0, listOf(Input.MoveRightPressed))
        game.tick(100)
        game.tick(0, listOf(Input.MoveRightReleased))
        game.tick(500)
        assertEquals(4, game.snapshot().active?.x)
    }

    @Test
    fun releasingTheOtherDirectionKeepsAutoShiftGoing() {
        val game = startedGame()
        game.tick(0, listOf(Input.MoveLeftPressed))
        game.tick(0, listOf(Input.MoveRightReleased))
        // Left was pressed at 0 ms: x 3 -> 2 on press, repeat at 170 ms (x 1), then 220 ms (x 0).
        assertEquals(1, game.tick(170).snapshot.active?.x)
        assertEquals(0, game.tick(50).snapshot.active?.x)
    }

    @Test
    fun rotateClockwiseFromSpawn() {
        val game = startedGame()
        val result = game.tick(0, listOf(Input.RotateCw))
        assertEquals(ActivePiece(PieceType.I, Rotation.RIGHT, 3, 17), result.snapshot.active)
        assertEquals(listOf<GameEvent>(GameEvent.Rotated), result.events)
    }

    @Test
    fun rotateCounterClockwiseFromSpawn() {
        val game = startedGame()
        val result = game.tick(0, listOf(Input.RotateCcw))
        assertEquals(ActivePiece(PieceType.I, Rotation.LEFT, 3, 17), result.snapshot.active)
    }

    @Test
    fun oPieceDoesNotRotate() {
        val game = startedGame()
        game.tick(0, listOf(Input.Hold))
        val before = game.snapshot().active
        val result = game.tick(0, listOf(Input.RotateCw))
        assertEquals(emptyList<GameEvent>(), result.events)
        assertEquals(before, result.snapshot.active)
    }

    @Test
    fun softDropMovesFasterWhileHeld() {
        val game = startedGame()
        game.tick(0, listOf(Input.SoftDropPressed))
        val first = game.tick(50).snapshot
        assertEquals(16, first.active?.y)
        assertEquals(1L, first.score)
        val second = game.tick(50).snapshot
        assertEquals(15, second.active?.y)
        assertEquals(2L, second.score)
    }

    @Test
    fun softDropReleaseRestoresNormalGravity() {
        val game = startedGame()
        game.tick(0, listOf(Input.SoftDropPressed))
        game.tick(100)
        game.tick(0, listOf(Input.SoftDropReleased))
        assertEquals(15, game.tick(999).snapshot.active?.y)
        assertEquals(14, game.tick(1).snapshot.active?.y)
    }

    @Test
    fun softDropPressedInSameTickAsTimeAppliesToThatTime() {
        // Inputs run before time (ENGINE.md 14.1). Soft drop is held for all 50 ms: 1 row, 1 point.
        // If time ran first, gravity would still be 1000 ms per row and the piece would stay at y 17.
        val result = startedGame().tick(50, listOf(Input.SoftDropPressed))
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 16), result.snapshot.active)
        assertEquals(1L, result.snapshot.score)
    }

    @Test
    fun softDropPressResetsTheGravityAccumulator() {
        // 400 ms of normal gravity leaves 400 in the accumulator. Pressing soft drop resets it
        // (ENGINE.md 14.3), so the next row takes 1000 / 20 = 50 ms from the press.
        val game = startedGame()
        game.tick(400)
        game.tick(0, listOf(Input.SoftDropPressed))
        assertEquals(17, game.tick(49).snapshot.active?.y)
        val row = game.tick(1).snapshot
        assertEquals(16, row.active?.y)
        assertEquals(1L, row.score)
    }

    @Test
    fun softDropReleaseResetsTheGravityAccumulator() {
        // 30 ms of soft drop leaves 30 in the accumulator (50 ms per row). Releasing resets it, so
        // normal gravity needs a full 1000 ms from the release: 999 ms is not enough, 1000 ms is.
        val game = startedGame()
        game.tick(0, listOf(Input.SoftDropPressed))
        game.tick(30)
        game.tick(0, listOf(Input.SoftDropReleased))
        assertEquals(17, game.tick(999).snapshot.active?.y)
        val row = game.tick(1).snapshot
        assertEquals(16, row.active?.y)
        assertEquals(0L, row.score)
    }

    @Test
    fun inputsAreAppliedBeforeTimeAdvances() {
        val game = startedGame()
        // Hard drop first: I falls 19 rows (38 points) and locks, O spawns at (4, 18).
        // Then 1000 ms of gravity moves the O exactly one row, to y 17.
        // If time ran first, the I would fall 1 row at 1000 ms and the drop would be 18 rows (36 points).
        val result = game.tick(1000, listOf(Input.HardDrop))
        assertEquals(
            listOf(
                GameEvent.HardDropped(19),
                GameEvent.PieceLocked(PieceType.I, listOf(Cell(3, 0), Cell(4, 0), Cell(5, 0), Cell(6, 0))),
                GameEvent.Spawned(PieceType.O),
            ),
            result.events,
        )
        assertEquals(38L, result.snapshot.score)
        assertEquals(ActivePiece(PieceType.O, Rotation.SPAWN, 4, 17), result.snapshot.active)
    }

    @Test
    fun gameEndingMidTickStopsInputsAndTime() {
        val floor = Board.fromText(List(18) { "...####..." }.joinToString("\n"))
        val single = startedGame(floor).tick(0, listOf(Input.HardDrop)).events
        val game = startedGame(floor)
        // The first hard drop ends the game (block out). The remaining inputs and the 1000 ms must not run.
        val result = game.tick(1000, listOf(Input.HardDrop, Input.MoveLeftPressed, Input.HardDrop))
        assertEquals(single, result.events)
        assertEquals(GameStatus.GAME_OVER, result.snapshot.status)
        assertEquals(0L, result.snapshot.elapsedMs)
    }

    @Test
    fun softDropIsNotCarriedOverToTheSpawnedPiece() {
        val game = startedGame()
        // Soft drop stays held across the hard drop. The new O spawns at (4, 18), where the
        // spawn clears only the gravity accumulator, so it still falls 1 row in 50 ms at soft drop speed.
        val dropped = game.tick(0, listOf(Input.SoftDropPressed, Input.HardDrop))
        assertEquals(38L, dropped.snapshot.score)
        val result = game.tick(50)
        assertEquals(ActivePiece(PieceType.O, Rotation.SPAWN, 4, 17), result.snapshot.active)
        assertEquals(39L, result.snapshot.score)
    }

    @Test
    fun moveResetsLockDelay() {
        val game = startedGame()
        game.tick(19000)
        game.tick(399)
        val moved = game.tick(0, listOf(Input.MoveLeftPressed, Input.MoveLeftReleased))
        assertEquals(2, moved.snapshot.active?.x)
        assertTrue(game.tick(499).events.none { it is GameEvent.PieceLocked })
        assertTrue(game.tick(1).events.any { it is GameEvent.PieceLocked })
    }

    @Test
    fun lockHappensAt19499MsAndCountsTheLockingStep() {
        val game = startedGame()
        // Lands on the floor at 19000 ms; the lock timer reaches 500 at 19499 ms (ENGINE.md 14.5).
        val before = game.tick(19498)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, -2), before.snapshot.active)
        assertEquals(19498L, before.snapshot.elapsedMs)
        assertTrue(before.events.none { it is GameEvent.PieceLocked })
        val locking = game.tick(1)
        assertTrue(locking.events.any { it is GameEvent.PieceLocked })
        assertEquals(19499L, locking.snapshot.elapsedMs)
    }

    @Test
    fun groundedPieceDoesNotBankGravityWhileWaiting() {
        // Row 0 has one block at x 6, so the I (x 3..6) lands with its cells on row 1 at y -1.
        // Lock delay is reset by each grounded move. Gravity during grounded time must not
        // accumulate: the 1000 ms boundary at 19000 ms resets it, so after moving off at 19400 ms
        // the piece falls one row when 1000 ms have passed since that reset (at 20000 ms), not at once.
        val game = Game(GameConfig(seed = 42), Board.fromText("......#..."))
        game.start()
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, -1), game.tick(18000).snapshot.active)
        game.tick(400)
        game.tick(0, listOf(Input.MoveRightPressed, Input.MoveRightReleased)) // 18400: x 4, still on the block
        game.tick(400)
        game.tick(0, listOf(Input.MoveLeftPressed, Input.MoveLeftReleased)) // 18800: x 3
        game.tick(400)
        game.tick(0, listOf(Input.MoveRightPressed, Input.MoveRightReleased)) // 19200: x 4
        game.tick(200)
        // 19400 ms: left twice. x 3 is still on the block, x 2 is off it (cells 2..5 over empty row 0).
        val off = game.tick(0, listOf(Input.MoveLeftPressed, Input.MoveLeftReleased, Input.MoveLeftPressed, Input.MoveLeftReleased))
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 2, -1), off.snapshot.active)
        assertEquals(19400L, off.snapshot.elapsedMs)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 2, -1), game.tick(599).snapshot.active)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 2, -2), game.tick(1).snapshot.active)
    }

    @Test
    fun autoShiftIsAppliedBeforeGravityInTheSameMillisecond() {
        // Row 2 has a block at x 1, so a piece at x 1 with y 1 rests on it.
        // Left is pressed at 16830 ms: an immediate move to x 2 at y 1 (not grounded). The repeat
        // at 17000 ms (170 ms after the press) and the gravity row at 17000 ms fall on the same millisecond.
        // Shift first: the piece moves to x 1, where it is grounded, so gravity skips the row: (1, 1).
        // Gravity first: the piece drops to y 0 at x 2, and the shift to x 1 is then blocked by the block: (2, 0).
        val game = Game(GameConfig(seed = 42), Board.fromText(".#........\n..........\n.........."))
        game.start()
        game.tick(16000)
        game.tick(830)
        game.tick(0, listOf(Input.MoveLeftPressed))
        val result = game.tick(170)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 1, 1), result.snapshot.active)
        assertEquals(17000L, result.snapshot.elapsedMs)
    }

    @Test
    fun arrZeroSlidesToTheWallInOneStep() {
        val game = Game(GameConfig(seed = 42, arrMs = 0))
        game.start()
        game.tick(0, listOf(Input.MoveLeftPressed))
        assertEquals(2, game.snapshot().active?.x)
        assertEquals(emptyList<GameEvent>(), game.tick(169).events)
        val slide = game.tick(1)
        assertEquals(0, slide.snapshot.active?.x)
        assertEquals(listOf<GameEvent>(GameEvent.Moved), slide.events)
        // Already at the wall: a further 100 ms moves nothing and emits nothing (ENGINE.md 14.3).
        assertEquals(emptyList<GameEvent>(), game.tick(100).events)
        assertEquals(0, game.snapshot().active?.x)
    }

    @Test
    fun arrZeroSlideResetsTheLockTimerOnce() {
        val game = Game(GameConfig(seed = 42, arrMs = 0))
        game.start()
        // Lands at 19000 ms: lock timer 1 (the lock step runs after gravity in the same millisecond).
        game.tick(19000)
        game.tick(300) // timer 301
        game.tick(0, listOf(Input.MoveLeftPressed)) // one-column move while grounded: timer 0, resets 1
        game.tick(169) // timer 169
        val slide = game.tick(1) // slide at 170 ms: timer reset to 0, then the lock step adds 1
        assertEquals(0, slide.snapshot.active?.x)
        val saved = game.save()
        assertEquals(2, saved.lockResets)
        assertEquals(1, saved.lockTimerMs)
        // The timer must keep counting at the wall: no lock at 498 ms more (timer 499), lock at 500.
        assertTrue(game.tick(498).events.none { it is GameEvent.PieceLocked })
        assertTrue(game.tick(1).events.any { it is GameEvent.PieceLocked })
    }

    @Test
    fun wallSlideThatEndsGroundedDoesNotResetWhenItStartedUngrounded() {
        // Only (0, 17) is supported, so the I at y 16 (cells on row 18) is grounded only at x 0.
        // The press moves it to x 2 (not grounded). The slide at 170 ms reaches x 0 and becomes grounded,
        // but wasGrounded is read before the slide, so no reset: resets 0, timer 1 (the lock step adds 1).
        val board = Board.fromText("#.........\n" + List(17) { ".........." }.joinToString("\n"))
        val game = Game(GameConfig(seed = 42, arrMs = 0), board)
        game.start()
        assertEquals(16, game.tick(1000).snapshot.active?.y)
        game.tick(0, listOf(Input.MoveLeftPressed))
        assertEquals(2, game.snapshot().active?.x)
        assertEquals(0, game.tick(170).snapshot.active?.x)
        val saved = game.save()
        assertEquals(0, saved.lockResets)
        assertEquals(1, saved.lockTimerMs)
    }

    @Test
    fun heldLeftKeepsAutoShiftingTheNextPieceAfterAHardDrop() {
        val game = startedGame()
        game.tick(0, listOf(Input.MoveLeftPressed)) // I to x 2, auto-shift timer starts at 0 ms
        val dropped = game.tick(0, listOf(Input.HardDrop))
        assertEquals(ActivePiece(PieceType.O, Rotation.SPAWN, 4, 18), dropped.snapshot.active)
        // Repeats at 170 ms and 220 ms after the press: the new O moves to x 3, then x 2.
        assertEquals(3, game.tick(170).snapshot.active?.x)
        assertEquals(2, game.tick(50).snapshot.active?.x)
    }

    @Test
    fun blockOutAfterHardDropEndsGame() {
        val floor = Board.fromText(List(18) { "...####..." }.joinToString("\n"))
        val game = startedGame(floor)
        val result = game.tick(0, listOf(Input.HardDrop))
        assertEquals(GameEvent.HardDropped(1), result.events[0])
        assertTrue(result.events[1] is GameEvent.PieceLocked)
        assertEquals(GameEvent.GameOver(GameOverReason.BLOCK_OUT), result.events.last())
        assertEquals(GameStatus.GAME_OVER, result.snapshot.status)
        assertEquals(2L, result.snapshot.score)
    }

    @Test
    fun pauseDoesNothingBeforeStart() {
        val game = newGame()
        game.pause()
        assertEquals(GameStatus.READY, game.status)
        assertEquals(GameStatus.PLAYING, game.start().snapshot.status)
    }

    @Test
    fun resumeDoesNothingBeforeStartOrAfterGameOver() {
        val game = newGame()
        game.resume()
        assertEquals(GameStatus.READY, game.status)
        game.start()
        game.resume()
        assertEquals(GameStatus.PLAYING, game.status)
        val floor = Board.fromText(List(18) { "...####..." }.joinToString("\n"))
        val over = startedGame(floor)
        over.tick(0, listOf(Input.HardDrop))
        over.resume()
        assertEquals(GameStatus.GAME_OVER, over.status)
    }

    @Test
    fun pauseAndResumeDoNothingAfterGameOver() {
        val floor = Board.fromText(List(18) { "...####..." }.joinToString("\n"))
        val over = startedGame(floor)
        over.tick(0, listOf(Input.HardDrop))
        val before = over.snapshot()
        over.pause()
        assertEquals(GameStatus.GAME_OVER, over.status)
        over.resume()
        val after = over.tick(1000)
        assertEquals(GameStatus.GAME_OVER, after.snapshot.status)
        assertEquals(emptyList<GameEvent>(), after.events)
        assertEquals(before, after.snapshot)
    }

    @Test
    fun pauseTwiceThenResumeReturnsToPlaying() {
        val game = startedGame()
        game.pause()
        game.pause()
        assertEquals(GameStatus.PAUSED, game.status)
        game.resume()
        assertEquals(GameStatus.PLAYING, game.status)
    }

    @Test
    fun timeDoesNotAdvanceWhenNotPlaying() {
        val game = newGame()
        val ready = game.tick(1000, listOf(Input.HardDrop))
        assertEquals(emptyList<GameEvent>(), ready.events)
        assertEquals(0L, ready.snapshot.elapsedMs)
        game.start()
        game.tick(100)
        game.pause()
        assertEquals(100L, game.tick(500).snapshot.elapsedMs)
        val floor = Board.fromText(List(18) { "...####..." }.joinToString("\n"))
        val over = startedGame(floor)
        over.tick(100)
        over.tick(0, listOf(Input.HardDrop)) // block out at 100 ms
        assertEquals(GameStatus.GAME_OVER, over.status)
        val afterOver = over.tick(1000)
        assertEquals(100L, afterOver.snapshot.elapsedMs)
        assertEquals(emptyList<GameEvent>(), afterOver.events)
    }

    @Test
    fun inputsAreIgnoredWhilePaused() {
        val game = startedGame()
        game.pause()
        assertEquals(emptyList<GameEvent>(), game.tick(0, listOf(Input.HardDrop)).events)
        game.resume()
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 17), game.snapshot().active)
    }

    @Test
    fun movingSoftDropRotateAndHoldAreIgnoredWhilePausedAndDoNotLeak() {
        val game = startedGame()
        game.pause()
        val before = game.snapshot()
        val result = game.tick(0, listOf(Input.MoveLeftPressed, Input.SoftDropPressed, Input.RotateCw, Input.Hold))
        assertEquals(emptyList<GameEvent>(), result.events)
        assertEquals(before, result.snapshot)
        game.resume()
        val after = game.tick(50).snapshot
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 17), after.active)
        assertEquals(0L, after.score)
        assertEquals(null, after.hold)
        assertEquals(true, after.holdAvailable)
    }

    @Test
    fun movingSoftDropRotateAndHoldAreIgnoredWhileReady() {
        val game = newGame()
        val before = game.snapshot()
        val result = game.tick(0, listOf(Input.MoveLeftPressed, Input.SoftDropPressed, Input.RotateCw, Input.Hold))
        assertEquals(emptyList<GameEvent>(), result.events)
        assertEquals(before, result.snapshot)
        val started = game.start().snapshot
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 17), started.active)
        assertEquals(null, started.hold)
    }

    /**
     * Regression guard, not a spec check: the figures below were recorded from the implementation, not
     * derived from ENGINE.md. Spec facts for these inputs are in ENGINE.md 14.3 and 14.5 and the tests above.
     * A change here means behaviour changed; check it against the spec before updating the figures.
     */
    @Test
    fun characterizationReplayIsStable() {
        val game = startedGame()
        val script = listOf(
            0L to listOf(Input.MoveLeftPressed),
            300L to emptyList(),
            0L to listOf(Input.RotateCw),
            0L to listOf(Input.HardDrop),
            500L to listOf(Input.MoveRightPressed),
            0L to listOf(Input.SoftDropPressed),
            1000L to emptyList(),
            0L to listOf(Input.SoftDropReleased, Input.HardDrop),
            0L to listOf(Input.Hold),
            200L to listOf(Input.RotateCcw),
            0L to listOf(Input.HardDrop),
            2000L to emptyList(),
            0L to listOf(Input.MoveLeftPressed, Input.MoveLeftPressed, Input.HardDrop),
            0L to listOf(Input.MoveRightPressed),
            400L to listOf(Input.MoveRightReleased),
            0L to listOf(Input.RotateCw, Input.RotateCw, Input.HardDrop),
            3000L to emptyList(),
        )
        val events = script.flatMap { (dt, inputs) -> game.tick(dt, inputs).events }
        val snapshot = game.snapshot()
        assertEquals(GameStatus.PLAYING, snapshot.status)
        assertEquals(132L, snapshot.score)
        assertEquals(0, snapshot.lines)
        assertEquals(7400L, snapshot.elapsedMs)
        assertEquals(ActivePiece(PieceType.T, Rotation.SPAWN, 0, 14), snapshot.active)
        assertEquals(PieceType.J, snapshot.hold)
        assertEquals(true, snapshot.holdAvailable)
        assertEquals(listOf(PieceType.I, PieceType.O, PieceType.J, PieceType.S, PieceType.T), snapshot.next)
        assertEquals(46, events.size)
        assertEquals(25, events.count { it == GameEvent.Moved })
        assertEquals(6, events.count { it is GameEvent.Spawned })
        assertEquals(5, events.count { it is GameEvent.HardDropped })
        assertEquals(5, events.count { it is GameEvent.PieceLocked })
        assertEquals(4, events.count { it == GameEvent.Rotated })
        assertEquals(1, events.count { it is GameEvent.Held })
        assertEquals(
            """
            ......ZZ..
            .SS....LL.
            SSI.....L.
            ..I.....L.
            ..I.....OO
            ..I.....OO
            """.trimIndent(),
            snapshot.board.toText(rows = 6),
        )
    }

    @Test
    fun holdLeftThenPressRightReleaseRightResumesLeftWithoutImmediateMove() {
        // ENGINE.md 11: releasing the active direction hands over to the other held one, with its timer
        // restarted and no immediate move. Left pressed at 0 ms (x 2), right pressed at 100 ms (x 3), right
        // released at 150 ms: left is active again, x stays 3. Left repeats 170 ms after the hand-over.
        val game = startedGame()
        game.tick(0, listOf(Input.MoveLeftPressed))
        game.tick(100)
        game.tick(0, listOf(Input.MoveRightPressed))
        assertEquals(3, game.snapshot().active?.x)
        game.tick(50)
        val handOver = game.tick(0, listOf(Input.MoveRightReleased))
        assertEquals(emptyList<GameEvent>(), handOver.events)
        assertEquals(3, handOver.snapshot.active?.x)
        assertEquals(listOf(170, 220, 270), movedAt(game, 270))
        assertEquals(0, game.snapshot().active?.x)
    }

    @Test
    fun holdRightThenPressLeftReleaseLeftResumesRightWithoutImmediateMove() {
        // Mirror of the test above (ENGINE.md 11). Right pressed at 0 ms (x 4), left pressed at 100 ms (x 3),
        // left released at 150 ms: right is active again with x 3, and repeats at 170, 220 and 270 ms after
        // the hand-over, reaching the right wall (x 6) at 270 ms.
        val game = startedGame()
        game.tick(0, listOf(Input.MoveRightPressed))
        game.tick(100)
        game.tick(0, listOf(Input.MoveLeftPressed))
        assertEquals(3, game.snapshot().active?.x)
        game.tick(50)
        val handOver = game.tick(0, listOf(Input.MoveLeftReleased))
        assertEquals(emptyList<GameEvent>(), handOver.events)
        assertEquals(3, handOver.snapshot.active?.x)
        assertEquals(listOf(170, 220, 270), movedAt(game, 270))
        assertEquals(6, game.snapshot().active?.x)
    }

    @Test
    fun hardDropEventReportsRowsDropped() {
        // ENGINE.md 14.5: the seed-42 I hard drops 19 rows from y 17 to the floor (y -2).
        val events = startedGame().tick(0, listOf(Input.HardDrop)).events
        assertEquals(19, events.filterIsInstance<GameEvent.HardDropped>().single().rows)
    }

    @Test
    fun pieceLockedEventReportsTypeAndCells() {
        // ENGINE.md 3: I spawns with cells (0..3, 2) relative to y, so it lands on row 0 at columns 3..6.
        val events = startedGame().tick(0, listOf(Input.HardDrop)).events
        val locked = events.filterIsInstance<GameEvent.PieceLocked>().single()
        assertEquals(PieceType.I, locked.type)
        assertEquals(listOf(Cell(3, 0), Cell(4, 0), Cell(5, 0), Cell(6, 0)), locked.cells)
    }

    @Test
    fun linesClearedEventReportsRowsPointsComboAndBackToBack() {
        // A vertical I in column 0 fills rows 0..3 (ENGINE.md 3: LEFT cells are column x + 1, and the I falls to
        // row 0). ENGINE.md 12: a quad at level 1 scores 800 with no combo and no back-to-back.
        val cleared = quadWithVerticalI(restoredGame(quadBoardText())).events
            .filterIsInstance<GameEvent.LinesCleared>().single()
        assertEquals(listOf(0, 1, 2, 3), cleared.rows)
        assertEquals(800, cleared.points)
        assertEquals(0, cleared.combo)
        assertFalse(cleared.backToBack)
    }

    @Test
    fun linesClearedEventReportsBackToBackQuad() {
        // ENGINE.md 12 worked example, second quad: the chain is back-to-back and the combo is live (the first
        // quad set it to 0). Base 800 x 3 / 2 = 1200, plus combo 1 x 50 x level 1 = 50, so 1250. Combo becomes 1.
        val cleared = quadWithVerticalI(restoredGame(quadBoardText(), backToBack = true, combo = 0)).events
            .filterIsInstance<GameEvent.LinesCleared>().single()
        assertEquals(listOf(0, 1, 2, 3), cleared.rows)
        assertEquals(1250, cleared.points)
        assertEquals(1, cleared.combo)
        assertTrue(cleared.backToBack)
    }

    @Test
    fun levelUpEventReportsNewLevel() {
        // ENGINE.md 12: the tenth line raises the level to startLevel + 10 / 10 = 2. The game has 9 lines already
        // and the I clears row 0 (see the line-clear tests above for the drop).
        val game = restoredGame(board = "###....###", lines = 9)
        val levelUp = game.tick(0, listOf(Input.HardDrop)).events
            .filterIsInstance<GameEvent.LevelUp>().single()
        assertEquals(2, levelUp.level)
    }

    /** Rows 0..3 are full except column 0, which a vertical I fills (ENGINE.md 3 LEFT shape). */
    private fun quadBoardText(): String = List(4) { ".#########" }.joinToString("\n")

    /** Rotates the spawned I to LEFT, moves it 4 columns left into column 0, and hard drops it. */
    private fun quadWithVerticalI(game: Game): TickResult {
        game.tick(0, listOf(Input.RotateCcw))
        return game.tick(0, List(4) { listOf(Input.MoveLeftPressed, Input.MoveLeftReleased) }.flatten() + Input.HardDrop)
    }

    /** A PAUSED seed-42 game (resumed) with the given board text, back-to-back flag, or line count. */
    private fun restoredGame(
        board: String = quadBoardText(),
        lines: Int = 0,
        backToBack: Boolean = false,
        combo: Int = -1,
    ): Game {
        val base = startedGame().save()
        val saved = base.copy(
            boardText = board,
            lines = lines,
            level = 1,
            combo = combo,
            backToBack = backToBack,
        )
        return Game.restore(saved).also { it.resume() }
    }

    /** Runs [ms] single millisecond ticks and returns the milliseconds (1-based) at which a Moved event occurred. */
    private fun movedAt(game: Game, ms: Int): List<Int> {
        val at = mutableListOf<Int>()
        for (t in 1..ms) {
            if (game.tick(1).events.contains(GameEvent.Moved)) at += t
        }
        return at
    }

    @Test
    fun replayIsDeterministic() {
        val first = Game(GameConfig(seed = 1234))
        val second = Game(GameConfig(seed = 1234))
        first.start()
        second.start()
        val script = scriptedInputs(99, 400)
        val firstResults = script.map { (dt, inputs) -> first.tick(dt, inputs) }
        val secondResults = script.map { (dt, inputs) -> second.tick(dt, inputs) }
        assertEquals(firstResults, secondResults)
        assertEquals(GameStatus.PLAYING, first.status)
    }
}
