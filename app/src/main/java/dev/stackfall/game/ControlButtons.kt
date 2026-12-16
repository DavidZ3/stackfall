package dev.stackfall.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.stackfall.engine.Input
import dev.stackfall.ui.theme.Palette

/**
 * The seven on-screen buttons in one row: Hold, rotate counter-clockwise, Left, Soft drop,
 * Right, rotate clockwise, Hard drop. Left, Right and Soft drop send press and release so
 * auto-shift works. See APP.md section 7.
 */
@Composable
fun ControlButtons(onInput: (Input) -> Unit, palette: Palette, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ControlButton(
            glyph = "H",
            description = "Hold",
            palette = palette,
            onPress = { onInput(Input.Hold) },
            onRelease = null,
        )
        ControlButton(
            glyph = "↺",
            description = "Rotate counter-clockwise",
            palette = palette,
            onPress = { onInput(Input.RotateCcw) },
            onRelease = null,
        )
        ControlButton(
            glyph = "←",
            description = "Left",
            palette = palette,
            onPress = { onInput(Input.MoveLeftPressed) },
            onRelease = { onInput(Input.MoveLeftReleased) },
        )
        ControlButton(
            glyph = "↓",
            description = "Soft drop",
            palette = palette,
            onPress = { onInput(Input.SoftDropPressed) },
            onRelease = { onInput(Input.SoftDropReleased) },
        )
        ControlButton(
            glyph = "→",
            description = "Right",
            palette = palette,
            onPress = { onInput(Input.MoveRightPressed) },
            onRelease = { onInput(Input.MoveRightReleased) },
        )
        ControlButton(
            glyph = "↻",
            description = "Rotate clockwise",
            palette = palette,
            onPress = { onInput(Input.RotateCw) },
            onRelease = null,
        )
        ControlButton(
            glyph = "⇊",
            description = "Hard drop",
            palette = palette,
            onPress = { onInput(Input.HardDrop) },
            onRelease = null,
        )
    }
}

/**
 * One equal-width button. [onPress] runs when the finger goes down, [onRelease] (if any) when it
 * lifts or the gesture is cancelled. The latest callbacks are read at each event, so the gesture
 * is not restarted when the parent recomposes.
 */
@Composable
private fun RowScope.ControlButton(
    glyph: String,
    description: String,
    palette: Palette,
    onPress: () -> Unit,
    onRelease: (() -> Unit)?,
) {
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(onRelease)
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(shape)
            .background(palette.wellBackground)
            .border(1.dp, palette.wellBorder, shape)
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    currentOnPress()
                    tryAwaitRelease()
                    currentOnRelease?.invoke()
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = glyph, color = palette.text, fontSize = 20.sp)
    }
}
