package dev.stackfall.engine

/** Horizontal direction of a held left or right input. */
enum class Direction { LEFT, RIGHT }

/**
 * A requested horizontal move.
 *
 * @property direction the direction to move in.
 * @property toWall true when the piece should slide to the wall instead of moving one column.
 */
data class Shift(val direction: Direction, val toWall: Boolean)

/**
 * Turns held left/right input into moves: one move on press, then after [dasMs] (delayed
 * auto-shift) a repeat every [arrMs] (auto-repeat rate). An [arrMs] of 0 slides to the wall.
 *
 * The UI reports only presses and releases. The caller advances time by calling [step] once per
 * millisecond and moves the piece for every non-null result.
 *
 * @property dasMs milliseconds a direction must be held before repeating starts.
 * @property arrMs milliseconds between repeats, or 0 for an instant slide to the wall.
 */
class AutoShift(val dasMs: Int = 170, val arrMs: Int = 50) {
    private var leftHeld = false
    private var rightHeld = false
    private var elapsedMs = 0

    /** The direction that is repeating, or null when no direction is held. */
    var active: Direction? = null
        private set

    /**
     * Records that [direction] was pressed. It becomes the active direction and its timer restarts.
     *
     * @return the move to make now, one column in [direction].
     */
    fun press(direction: Direction): Shift {
        setHeld(direction, true)
        active = direction
        elapsedMs = 0
        return Shift(direction, toWall = false)
    }

    /**
     * Records that [direction] was released. If it was the active direction and the other
     * direction is still held, the other direction becomes active with its timer restarted,
     * without an immediate move. Otherwise nothing is active.
     */
    fun release(direction: Direction) {
        setHeld(direction, false)
        if (active != direction) return
        val other = opposite(direction)
        if (isHeld(other)) {
            active = other
            elapsedMs = 0
        } else {
            active = null
        }
    }

    /**
     * Advances time by exactly 1 millisecond.
     *
     * @return the move to make at this millisecond, or null if none is due.
     */
    fun step(): Shift? {
        val direction = active ?: return null
        elapsedMs += 1
        if (elapsedMs < dasMs) return null
        if (arrMs == 0) return Shift(direction, toWall = true)
        if (elapsedMs == dasMs) return Shift(direction, toWall = false)
        return if ((elapsedMs - dasMs) % arrMs == 0) Shift(direction, toWall = false) else null
    }

    private fun isHeld(direction: Direction): Boolean =
        if (direction == Direction.LEFT) leftHeld else rightHeld

    private fun setHeld(direction: Direction, held: Boolean) {
        if (direction == Direction.LEFT) leftHeld = held else rightHeld = held
    }

    private fun opposite(direction: Direction): Direction =
        if (direction == Direction.LEFT) Direction.RIGHT else Direction.LEFT
}
