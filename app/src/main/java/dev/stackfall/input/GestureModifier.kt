package dev.stackfall.input

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import dev.stackfall.engine.Input

/**
 * Feeds touch gestures on the game screen into a [GestureController] and reports the resulting
 * [Input]s. Only the first pointer is tracked. See APP.md section 8.
 *
 * Gestures are ignored until the area is at least 10 px wide and [cellWidthPx] is at least 1 px,
 * so a controller is never built from an unmeasured layout.
 *
 * @param cellWidthPx width of one cell of the well in pixels, measured by the caller.
 * @param onInput receives every input the gestures produce, in order.
 */
fun Modifier.gameGestures(cellWidthPx: Float, onInput: (Input) -> Unit): Modifier =
    pointerInput(cellWidthPx) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (size.width < 10 || cellWidthPx < 1f) return@awaitEachGesture
            val controller = GestureController(
                widthPx = size.width.toFloat(),
                cellWidthPx = cellWidthPx,
                density = density,
            )
            try {
                controller.onDown(down.position.x, down.position.y, down.uptimeMillis).forEach(onInput)
                val id = down.id
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == id } ?: break
                    if (change.changedToUp()) {
                        controller.onUp(change.position.x, change.position.y, change.uptimeMillis).forEach(onInput)
                        change.consume()
                        break
                    }
                    controller.onMove(change.position.x, change.position.y, change.uptimeMillis).forEach(onInput)
                    change.consume()
                }
            } finally {
                // Releases a held soft drop when the gesture ends without an up (APP.md section 8).
                // After onUp the controller is reset, so this emits nothing in the normal case.
                controller.onCancel().forEach(onInput)
            }
        }
    }
