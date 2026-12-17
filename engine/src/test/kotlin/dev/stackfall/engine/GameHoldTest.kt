package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Hold edge cases: ENGINE.md section 13 (hold slot rules), 14.3 (the Hold input) and 14.4 (spawning).
 * Expected values come from the spec, not from running the code.
 */
class GameHoldTest {

    private fun startedGame(board: Board = Board.empty()): Game =
        Game(GameConfig(seed = 42), board).also { it.start() }

    /**
     * A PAUSED game restored from a seed-42 game, with the given board text, active piece and hold slot,
     * and the hold available. Used where the spawn position of a held piece must be blocked, which a
     * started seed-42 game cannot reach (its first piece, I, must spawn at the start).
     */
    private fun restoredGame(text: String, active: ActivePiece, hold: PieceType?): Game {
        val base = startedGame().save()
        val saved = base.copy(boardText = text, active = active, hold = hold, holdAvailable = true)
        return Game.restore(saved).also { it.resume() }
    }

    @Test
    fun holdSwapThatDoesNotFitIsBlockOut() {
        // ENGINE.md 14.3: Hold emits Held (the active O), then spawns the held I. ENGINE.md 14.5 and 6: the I
        // spawns on row 19 at columns 3..6. Column 6 of row 19 is filled, so it does not fit: BLOCK_OUT (ENGINE.md 6).
        // The active O spawns at (4, 18) and its cells (columns 4..5) are free, so the state is consistent.
        val rows = (19 downTo 0).joinToString("\n") { if (it == 19) "......#..." else ".........." }
        val game = restoredGame(rows, ActivePiece(PieceType.O, Rotation.SPAWN, 4, 18), hold = PieceType.I)
        val result = game.tick(0, listOf(Input.Hold))
        assertEquals(
            listOf(GameEvent.Held(PieceType.O), GameEvent.GameOver(GameOverReason.BLOCK_OUT)),
            result.events,
        )
        assertEquals(GameStatus.GAME_OVER, result.snapshot.status)
        assertNull(result.snapshot.active)
        assertEquals(PieceType.O, result.snapshot.hold)
        assertFalse(result.snapshot.holdAvailable)
    }

    @Test
    fun holdAvailableReturnsOnlyAfterTheNextLock() {
        // ENGINE.md 13: hold is unavailable until the next lock. ENGINE.md 14.5: seed 42 holds I first, then
        // the spawned O is the active piece, the next piece is J (queue O, J, L, Z, S).
        val game = startedGame()
        val first = game.tick(0, listOf(Input.Hold))
        assertEquals(listOf(GameEvent.Held(PieceType.I), GameEvent.Spawned(PieceType.O)), first.events)
        assertFalse(first.snapshot.holdAvailable)

        // Time passing with no lock does not make hold available again (ENGINE.md 13). The O falls from
        // y 18 at 1000 ms per row and is not grounded after 5000 ms, so nothing locks.
        val later = game.tick(5000)
        assertTrue(later.events.none { it is GameEvent.PieceLocked })
        assertFalse(later.snapshot.holdAvailable)

        val second = game.tick(0, listOf(Input.Hold))
        assertEquals(emptyList<GameEvent>(), second.events)
        assertEquals(PieceType.I, second.snapshot.hold)

        // The lock makes hold available again (ENGINE.md 13 and 14.4).
        val locked = game.tick(0, listOf(Input.HardDrop))
        assertTrue(locked.events.any { it is GameEvent.PieceLocked })
        assertTrue(locked.snapshot.holdAvailable)

        // The next hold swaps: J goes into the slot and the held I spawns (ENGINE.md 13, 14.3).
        val swapped = game.tick(0, listOf(Input.Hold))
        assertEquals(listOf(GameEvent.Held(PieceType.J), GameEvent.Spawned(PieceType.I)), swapped.events)
        assertEquals(PieceType.J, swapped.snapshot.hold)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 17), swapped.snapshot.active)
    }

    @Test
    fun holdOnAGroundedPieceResetsLockTimer() {
        // ENGINE.md 14.5: the seed-42 I lands on the floor at 19000 ms. A grounded move (ENGINE.md 10) resets
        // the lock timer and counts one reset. After 100 more ms the timer is 100 and resets is 1.
        // ENGINE.md 14.4 (spawnNext): the new piece starts with lockDelay.onNewPiece(), so timer and resets are 0.
        val game = startedGame()
        game.tick(19000)
        game.tick(0, listOf(Input.MoveRightPressed, Input.MoveRightReleased))
        game.tick(100)
        assertEquals(1, game.save().lockResets)
        assertEquals(100, game.save().lockTimerMs)

        val held = game.tick(0, listOf(Input.Hold))
        assertEquals(listOf(GameEvent.Held(PieceType.I), GameEvent.Spawned(PieceType.O)), held.events)
        val saved = game.save()
        assertEquals(0, saved.lockTimerMs)
        assertEquals(0, saved.lockResets)
    }

    @Test
    fun snapshotGhostFollowsTheStack() {
        // ENGINE.md 14.5: on an empty board the seed-42 ghost of the spawned I is (3, -2), on the floor.
        // Here row 5 has a block at column 4, which the I's cells (columns 3..6) cover. ENGINE.md 2 and 3: the I's
        // cells at y are on row y + 2. The ghost rests with its cells on row 6, so ghost y is 4, not -2.
        val board = Board.fromText("....#.....\n" + List(5) { ".........." }.joinToString("\n"))
        val snapshot = startedGame(board).snapshot()
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 17), snapshot.active)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 4), snapshot.ghost)
    }
}
