package dev.stackfall.ui.theme

import androidx.compose.ui.graphics.Color
import dev.stackfall.engine.PieceType

/** Colors used by the game screen. See APP.md section 5. */
data class Palette(
    val background: Color,
    val wellBackground: Color,
    val gridLine: Color,
    val wellBorder: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val pieces: Map<PieceType, Color>,
)

/** The default dark palette. */
val DuskPalette = Palette(
    background = Color(0xFF12131F),
    wellBackground = Color(0xFF1A1C2C),
    gridLine = Color(0xFF26293D),
    wellBorder = Color(0xFF3A3F5C),
    text = Color(0xFFE8E6F0),
    textMuted = Color(0xFF9A98AC),
    accent = Color(0xFFF2B880),
    pieces = mapOf(
        PieceType.I to Color(0xFF00F0F0),
        PieceType.O to Color(0xFFF0F000),
        PieceType.T to Color(0xFFA000F0),
        PieceType.S to Color(0xFF00F000),
        PieceType.Z to Color(0xFFF00000),
        PieceType.J to Color(0xFF2060FF),
        PieceType.L to Color(0xFFF0A000),
    ),
)
