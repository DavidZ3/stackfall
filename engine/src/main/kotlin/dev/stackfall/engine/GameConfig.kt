package dev.stackfall.engine

/**
 * Settings for one game. See ENGINE.md section 14.
 *
 * @property seed seed for the piece randomizer; the same seed yields the same piece order.
 * @property startLevel level the game starts at.
 * @property dasMs milliseconds a direction must be held before auto-shift repeats.
 * @property arrMs milliseconds between auto-shift repeats.
 * @property lockDelayMs milliseconds a grounded piece waits before locking.
 * @property maxLockResets number of move or rotate resets allowed per piece.
 * @property softDropFactor how many times faster gravity runs while soft drop is held.
 * @property previewSize number of upcoming pieces shown.
 */
data class GameConfig(
    val seed: Long,
    val startLevel: Int = 1,
    val dasMs: Int = 170,
    val arrMs: Int = 50,
    val lockDelayMs: Int = 500,
    val maxLockResets: Int = 15,
    val softDropFactor: Int = 20,
    val previewSize: Int = 5,
)
