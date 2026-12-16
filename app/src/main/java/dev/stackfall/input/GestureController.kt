package dev.stackfall.input

import dev.stackfall.engine.Input
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Turns raw touch points into game [Input]s: drag to move, tap to rotate, drag down to soft drop,
 * flick down to hard drop, and flick up to hold.
 *
 * Pure Kotlin with no Android imports so it can be unit-tested on the JVM. Coordinates are in
 * pixels with y growing downward. Time is in milliseconds.
 *
 * @param widthPx width of the play area in pixels, used to pick the rotation side of a tap.
 * @param cellWidthPx width of one board cell in pixels, the drag distance per horizontal step.
 * @param density screen density, used to convert the dp constants to pixels.
 * @throws IllegalArgumentException if width or cell width is below 1 px, or density is not above zero.
 */
class GestureController(
    private val widthPx: Float,
    private val cellWidthPx: Float,
    private val density: Float,
) {
    init {
        require(widthPx >= 1f && cellWidthPx >= 1f && density > 0f)
    }

    private var startX = 0f
    private var startY = 0f
    private var startTime = 0L
    private var anchorX = 0f
    private var axis = Axis.UNDECIDED
    private var softDropping = false
    private val samples = mutableListOf<Sample>()

    /** Starts a new gesture at ([x], [y]). Emits nothing. */
    fun onDown(x: Float, y: Float, timeMs: Long): List<Input> {
        reset()
        startX = x
        startY = y
        startTime = timeMs
        anchorX = x
        addSample(timeMs, y)
        return emptyList()
    }

    /** Handles a pointer move to ([x], [y]) and returns the inputs it produces. */
    fun onMove(x: Float, y: Float, timeMs: Long): List<Input> {
        addSample(timeMs, y)
        val out = mutableListOf<Input>()
        if (axis == Axis.UNDECIDED && hypot(x - startX, y - startY) >= touchSlop()) {
            axis = if (abs(x - startX) >= abs(y - startY)) Axis.HORIZONTAL else Axis.VERTICAL
        }
        when (axis) {
            Axis.HORIZONTAL -> horizontalMove(x, out)
            Axis.VERTICAL -> verticalMove(y, out)
            Axis.UNDECIDED -> Unit
        }
        return out
    }

    /**
     * Ends the gesture at ([x], [y]) and returns the inputs it produces. The gesture is over
     * afterwards. [x] is accepted for symmetry with [onDown] and [onMove]; only [y] is used.
     */
    fun onUp(x: Float, y: Float, timeMs: Long): List<Input> {
        addSample(timeMs, y)
        val out = mutableListOf<Input>()
        if (softDropping) out += Input.SoftDropReleased
        if (axis == Axis.UNDECIDED && timeMs - startTime <= TAP_MAX_MS) {
            out += if (startX < widthPx / 3f) Input.RotateCcw else Input.RotateCw
        }
        if (axis == Axis.VERTICAL) flickInput(y)?.let { out += it }
        reset()
        return out
    }

    /** Cancels the gesture. Releases soft drop if it was held. */
    fun onCancel(): List<Input> {
        val out = if (softDropping) listOf<Input>(Input.SoftDropReleased) else emptyList()
        reset()
        return out
    }

    private fun horizontalMove(x: Float, out: MutableList<Input>) {
        while (x - anchorX >= cellWidthPx) {
            out += Input.MoveRightPressed
            out += Input.MoveRightReleased
            anchorX += cellWidthPx
        }
        while (anchorX - x >= cellWidthPx) {
            out += Input.MoveLeftPressed
            out += Input.MoveLeftReleased
            anchorX -= cellWidthPx
        }
    }

    private fun verticalMove(y: Float, out: MutableList<Input>) {
        if (!softDropping && y - startY >= softDropStart()) {
            out += Input.SoftDropPressed
            softDropping = true
        }
    }

    private fun flickInput(y: Float): Input? {
        val dyDp = (y - startY) / density
        val vyDpPerS = velocityDpPerS()
        return when {
            dyDp >= FLICK_MIN_DISTANCE_DP && vyDpPerS >= FLICK_MIN_VELOCITY_DP_PER_S -> Input.HardDrop
            dyDp <= -FLICK_MIN_DISTANCE_DP && vyDpPerS <= -FLICK_MIN_VELOCITY_DP_PER_S -> Input.Hold
            else -> null
        }
    }

    private fun velocityDpPerS(): Float {
        val oldest = samples.first()
        val newest = samples.last()
        if (newest.timeMs == oldest.timeMs) return 0f
        return (newest.y - oldest.y) / (newest.timeMs - oldest.timeMs) * 1000f / density
    }

    private fun addSample(timeMs: Long, y: Float) {
        samples += Sample(timeMs, y)
        samples.removeAll { it.timeMs < timeMs - VELOCITY_WINDOW_MS }
    }

    private fun reset() {
        axis = Axis.UNDECIDED
        softDropping = false
        samples.clear()
    }

    private fun touchSlop(): Float = TOUCH_SLOP_DP * density

    private fun softDropStart(): Float = SOFT_DROP_START_DP * density

    private enum class Axis { UNDECIDED, HORIZONTAL, VERTICAL }

    private data class Sample(val timeMs: Long, val y: Float)

    private companion object {
        private const val TOUCH_SLOP_DP = 12f
        private const val TAP_MAX_MS = 250L
        private const val SOFT_DROP_START_DP = 24f
        private const val FLICK_MIN_DISTANCE_DP = 48f
        private const val FLICK_MIN_VELOCITY_DP_PER_S = 1500f
        private const val VELOCITY_WINDOW_MS = 100L
    }
}
