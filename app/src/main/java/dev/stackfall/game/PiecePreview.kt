package dev.stackfall.game

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.stackfall.engine.PieceType
import dev.stackfall.ui.theme.Palette

/** One upcoming or held piece. Stub: draws nothing until #23 fills it in. */
@Composable
fun PiecePreview(type: PieceType?, palette: Palette, dimmed: Boolean, modifier: Modifier = Modifier) {
    Box(modifier)
}
