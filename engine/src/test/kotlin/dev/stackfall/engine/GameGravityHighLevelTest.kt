package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Gravity and soft drop at the top of the level curve (ENGINE.md sections 8, 12 and 14.2).
 * Expected values come from the spec, not from running the code.
 */
class GameGravityHighLevelTest {

    /**
     * Level 20 falls 0.455398 ms per row (ENGINE.md 8). The seed-42 I starts at y 17 and rests at y -2, which is
     * 19 rows, so the floor is reached when 19 x 0.455398 = 8.65 ms have passed: after 8 ms the I is at y 0 (17 rows,
     * 7.74 ms), and after 9 ms it is at y -2 (19 rows, 8.65 ms <= 9 ms).
     */
    @Test
    fun levelTwentyPieceReachesTheFloorWithinOneFrame() {
        val game = Game(GameConfig(seed = 42, startLevel = 20)).also { it.start() }
        assertEquals(0, game.tick(8).snapshot.active?.y)
        assertEquals(-2, game.tick(1).snapshot.active?.y)
    }

    @Test
    fun softDropAtLevelTwentyScoresOnePointPerRow() {
        // ENGINE.md 14.2: with soft drop held at level 20 the interval is 0.455398 / 20 ms per row, so the
        // whole 19-row fall happens within the first millisecond, and the piece stops on the floor (grounded
        // rows are not moved, ENGINE.md 14.2). ENGINE.md 12: soft drop scores one point per row moved: 19.
        val game = Game(GameConfig(seed = 42, startLevel = 20)).also { it.start() }
        val result = game.tick(1, listOf(Input.SoftDropPressed)).snapshot
        assertEquals(-2, result.active?.y)
        assertEquals(19L, result.score)
    }

    @Test
    fun startLevelAbove20ClampsGravity() {
        // ENGINE.md 8: level 21 and above behave as level 20. The start level is not capped anywhere in ENGINE.md,
        // so only the gravity clamp is tested: level 25 falls at the level-20 rate, with the same 8 ms and 9 ms timing.
        val game = Game(GameConfig(seed = 42, startLevel = 25)).also { it.start() }
        assertEquals(25, game.snapshot().level)
        assertEquals(0, game.tick(8).snapshot.active?.y)
        assertEquals(-2, game.tick(1).snapshot.active?.y)
    }
}
