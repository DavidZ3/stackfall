package dev.stackfall.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import dev.stackfall.engine.GameSnapshot
import dev.stackfall.ui.theme.Palette

/** The well. Stub: draws only the well background until #21 fills it in. */
@Composable
fun Playfield(snapshot: () -> GameSnapshot, palette: Palette, modifier: Modifier = Modifier) {
    Canvas(modifier.testTag("playfield")) { drawRect(palette.wellBackground) }
}
