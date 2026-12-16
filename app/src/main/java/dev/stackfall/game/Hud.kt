package dev.stackfall.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.stackfall.ui.theme.Palette

/** Score, level and lines. Stub: reserves the row height until #24 fills it in. */
@Composable
fun Hud(score: Long, level: Int, lines: Int, palette: Palette, modifier: Modifier = Modifier) {
    Box(modifier.height(48.dp))
}
