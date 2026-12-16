package dev.stackfall.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import dev.stackfall.ui.theme.Palette

/** Score, level and lines. Each value sits under its label, labels in the muted color. */
@Composable
fun Hud(score: Long, level: Int, lines: Int, palette: Palette, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        HudValue(label = "SCORE", value = score.toString(), palette = palette)
        HudValue(label = "LEVEL", value = level.toString(), palette = palette)
        HudValue(label = "LINES", value = lines.toString(), palette = palette)
    }
}

@Composable
private fun HudValue(label: String, value: String, palette: Palette) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = palette.textMuted, fontSize = 12.sp)
        Text(
            text = value,
            color = palette.text,
            fontSize = 20.sp,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}
