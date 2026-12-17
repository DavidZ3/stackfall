package dev.stackfall.feedback

import android.annotation.SuppressLint
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import dev.stackfall.engine.GameEvent

/**
 * Plays haptic feedback on [view] for game events: a tick when a piece locks, a confirm (or a
 * virtual key on API 29 and below) for a line clear, and a long press on game over. Pass every game
 * event to [onEvent]. Nothing plays while [enabled] is false.
 */
class Haptics(private val view: View) {

    /** When false, [onEvent] plays nothing. The game screen sets this from the Haptics setting. */
    var enabled: Boolean = true

    /** Performs the haptic feedback for [event] when [enabled] is true and the event has one. */
    fun onEvent(event: GameEvent) {
        if (!enabled) return
        hapticFor(event, Build.VERSION.SDK_INT)?.let { view.performHapticFeedback(it) }
    }
}

/**
 * The [HapticFeedbackConstants] value to play for [event] on a device with API level [sdkInt], or
 * null when the event has no haptic. [HapticFeedbackConstants.CONFIRM] needs API 30.
 */
// CONFIRM is inlined by the compiler; the sdkInt guard keeps it off API 29 and below.
@SuppressLint("InlinedApi")
internal fun hapticFor(event: GameEvent, sdkInt: Int): Int? = when (event) {
    is GameEvent.PieceLocked -> HapticFeedbackConstants.CLOCK_TICK
    is GameEvent.LinesCleared ->
        if (sdkInt >= CONFIRM_MIN_SDK) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
    is GameEvent.GameOver -> HapticFeedbackConstants.LONG_PRESS
    else -> null
}

/** First API level with [HapticFeedbackConstants.CONFIRM]. */
private const val CONFIRM_MIN_SDK = 30
