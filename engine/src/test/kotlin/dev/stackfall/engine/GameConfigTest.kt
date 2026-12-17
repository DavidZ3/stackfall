package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every [GameConfig] field reaches the [Game] it configures (ENGINE.md section 14), and the
 * component classes expose the values they were built with (ENGINE.md sections 10, 11, 12).
 * Expected values come from the spec, not from running the code.
 */
class GameConfigTest {

    private fun startedGame(config: GameConfig): Game = Game(config).also { it.start() }

    /** Runs [ms] single millisecond ticks and returns the milliseconds (1-based) at which a Moved event occurred. */
    private fun movedAt(game: Game, ms: Int): List<Int> {
        val at = mutableListOf<Int>()
        for (t in 1..ms) {
            if (game.tick(1).events.contains(GameEvent.Moved)) at += t
        }
        return at
    }

    @Test
    fun defaultsMatchSpec() {
        // ENGINE.md section 14, the GameConfig declaration.
        val config = GameConfig(seed = 7)
        assertEquals(7L, config.seed)
        assertEquals(1, config.startLevel)
        assertEquals(170, config.dasMs)
        assertEquals(50, config.arrMs)
        assertEquals(500, config.lockDelayMs)
        assertEquals(15, config.maxLockResets)
        assertEquals(20, config.softDropFactor)
        assertEquals(5, config.previewSize)
    }

    @Test
    fun dasMsFromConfigDelaysAutoShift() {
        // ENGINE.md 11: a press moves once at once, the first repeat comes dasMs after the press,
        // then one every arrMs. With dasMs 100 and arrMs 20 the I (press at x 3, moved to x 2) repeats
        // at 100 ms and 120 ms, reaching the wall (x 0) at 120 ms.
        val game = startedGame(GameConfig(seed = 42, dasMs = 100, arrMs = 20))
        game.tick(0, listOf(Input.MoveLeftPressed))
        assertEquals(listOf(100, 120), movedAt(game, 120))
        assertEquals(0, game.snapshot().active?.x)
    }

    @Test
    fun lockDelayMsFromConfigIsHonoured() {
        // ENGINE.md 14.5: on an empty board the seed-42 I reaches the floor at 19000 ms and its lock
        // timer is 1 on that millisecond (ENGINE.md 10 and 14.2 step 3). It locks when the timer reaches
        // lockDelayMs, so the locking millisecond is 18999 + lockDelayMs. The default 500 gives 19499.
        val short = startedGame(GameConfig(seed = 42, lockDelayMs = 200))
        assertTrue(short.tick(19198).events.none { it is GameEvent.PieceLocked })
        val locked = short.tick(1)
        assertTrue(locked.events.any { it is GameEvent.PieceLocked })
        assertEquals(19199L, locked.snapshot.elapsedMs)

        val long = startedGame(GameConfig(seed = 42, lockDelayMs = 1000))
        assertTrue(long.tick(19998).events.none { it is GameEvent.PieceLocked })
        val lockedLong = long.tick(1)
        assertTrue(lockedLong.events.any { it is GameEvent.PieceLocked })
        assertEquals(19999L, lockedLong.snapshot.elapsedMs)
    }

    @Test
    fun maxLockResetsFromConfigIsHonoured() {
        // ENGINE.md 10: a grounded move resets the timer and counts one reset, while resets < maxResets.
        // With maxLockResets 2 the piece on the floor (timer 1 after 19000 ms, ENGINE.md 14.5) gets two resets.
        // The third grounded move gets no reset, so the timer keeps the 100 it had and the piece locks
        // 400 ms later (at timer 500), not 500 ms later.
        val game = startedGame(GameConfig(seed = 42, maxLockResets = 2))
        game.tick(19000)
        game.tick(100)
        game.tick(0, listOf(Input.MoveRightPressed, Input.MoveRightReleased)) // reset 1, timer 0
        game.tick(100)
        game.tick(0, listOf(Input.MoveLeftPressed, Input.MoveLeftReleased)) // reset 2, timer 0
        game.tick(100)
        game.tick(0, listOf(Input.MoveRightPressed, Input.MoveRightReleased)) // cap reached: no reset
        assertEquals(2, game.save().lockResets)
        assertTrue(game.tick(399).events.none { it is GameEvent.PieceLocked }, "timer 499, not yet locked")
        assertTrue(game.tick(1).events.any { it is GameEvent.PieceLocked }, "timer 500, locks")
    }

    @Test
    fun softDropFactorFromConfigIsHonoured() {
        // ENGINE.md 14.2: soft drop interval is msPerRow(level) / softDropFactor = 1000 / 40 = 25 ms.
        // Rows fall at 25 ms and 50 ms, so after 50 ms the I is at y 15 and the score is 2 (ENGINE.md 12).
        val game = startedGame(GameConfig(seed = 42, softDropFactor = 40))
        game.tick(0, listOf(Input.SoftDropPressed))
        val result = game.tick(50).snapshot
        assertEquals(15, result.active?.y)
        assertEquals(2L, result.score)
    }

    @Test
    fun softDropFactorOneIsNormalGravity() {
        // ENGINE.md 14.2: with factor 1 the interval is msPerRow(1) = 1000 ms, the same as normal gravity
        // (ENGINE.md 8, 14.5). Soft drop still scores one point per row moved (ENGINE.md 12).
        val game = startedGame(GameConfig(seed = 42, softDropFactor = 1))
        game.tick(0, listOf(Input.SoftDropPressed))
        val result = game.tick(1000).snapshot
        assertEquals(16, result.active?.y)
        assertEquals(1L, result.score)
    }

    @Test
    fun previewSizeFromConfigControlsSnapshotNext() {
        // ENGINE.md 14: the queue holds previewSize pieces. ENGINE.md 14.5: seed 42 previews O, J, L, Z, S.
        val three = startedGame(GameConfig(seed = 42, previewSize = 3))
        assertEquals(listOf(PieceType.O, PieceType.J, PieceType.L), three.snapshot().next)
        val one = startedGame(GameConfig(seed = 42, previewSize = 1))
        assertEquals(listOf(PieceType.O), one.snapshot().next)
    }

    @Test
    fun previewSizeKeepsTheSamePieceOrderAfterTenHardDrops() {
        // ENGINE.md 14 builds the queue from the same seed for any previewSize, and PieceQueue.take() pulls
        // one piece from the same randomizer each time. So after any number of hard drops, a preview of
        // size n is the first n pieces of the size-5 preview (ENGINE.md 14.5 gives the size-5 start).
        val five = startedGame(GameConfig(seed = 42))
        val three = startedGame(GameConfig(seed = 42, previewSize = 3))
        val one = startedGame(GameConfig(seed = 42, previewSize = 1))
        repeat(10) {
            five.tick(0, listOf(Input.HardDrop))
            three.tick(0, listOf(Input.HardDrop))
            one.tick(0, listOf(Input.HardDrop))
        }
        assertEquals(GameStatus.PLAYING, three.status)
        assertEquals(five.snapshot().next.take(3), three.snapshot().next)
        assertEquals(five.snapshot().next.take(1), one.snapshot().next)
        assertEquals(3, three.snapshot().next.size)
        assertEquals(1, one.snapshot().next.size)
    }

    @Test
    fun startLevelFromConfigSetsLevelAndGravity() {
        // ENGINE.md 12: the level starts at startLevel. ENGINE.md 8: level 3 is 617.796 ms per row, so the
        // first row falls on the 618th millisecond, not the 617th.
        val game = startedGame(GameConfig(seed = 42, startLevel = 3))
        assertEquals(3, game.snapshot().level)
        assertEquals(17, game.tick(617).snapshot.active?.y)
        assertEquals(16, game.tick(1).snapshot.active?.y)
    }

    @Test
    fun autoShiftExposesDasAndArr() {
        // ENGINE.md 11: AutoShift(dasMs = 170, arrMs = 50) by default.
        assertEquals(170, AutoShift().dasMs)
        assertEquals(50, AutoShift().arrMs)
        val custom = AutoShift(dasMs = 90, arrMs = 12)
        assertEquals(90, custom.dasMs)
        assertEquals(12, custom.arrMs)
    }

    @Test
    fun lockDelayExposesDelayAndResetCap() {
        // ENGINE.md 10: LockDelay(delayMs = 500, maxResets = 15) by default.
        assertEquals(500, LockDelay().delayMs)
        assertEquals(15, LockDelay().maxResets)
        val custom = LockDelay(delayMs = 250, maxResets = 4)
        assertEquals(250, custom.delayMs)
        assertEquals(4, custom.maxResets)
    }

    @Test
    fun scoringExposesStartLevelAndStartsAtIt() {
        // ENGINE.md 12: Scoring(startLevel = 1) by default, and level starts equal to startLevel.
        assertEquals(1, Scoring().startLevel)
        assertEquals(1, Scoring().level)
        val custom = Scoring(startLevel = 7)
        assertEquals(7, custom.startLevel)
        assertEquals(7, custom.level)
    }
}
