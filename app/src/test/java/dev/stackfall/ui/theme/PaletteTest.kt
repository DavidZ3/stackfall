package dev.stackfall.ui.theme

import androidx.compose.ui.graphics.Color
import dev.stackfall.engine.PieceType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Pins the default dark palette to the table in APP.md section 5 (classic piece colors).
 * Expected values come from the spec, never from the implementation.
 */
class PaletteTest {

    @Test
    fun backgroundIsDuskBackground() {
        assertEquals(Color(0xFF12131F), DuskPalette.background)
    }

    @Test
    fun wellBackgroundIsDuskWell() {
        assertEquals(Color(0xFF1A1C2C), DuskPalette.wellBackground)
    }

    @Test
    fun gridLineIsDuskGridLine() {
        assertEquals(Color(0xFF26293D), DuskPalette.gridLine)
    }

    @Test
    fun wellBorderIsDuskWellBorder() {
        assertEquals(Color(0xFF3A3F5C), DuskPalette.wellBorder)
    }

    @Test
    fun textIsDuskText() {
        assertEquals(Color(0xFFE8E6F0), DuskPalette.text)
    }

    @Test
    fun textMutedIsDuskTextMuted() {
        assertEquals(Color(0xFF9A98AC), DuskPalette.textMuted)
    }

    @Test
    fun accentIsDuskAccent() {
        assertEquals(Color(0xFFF2B880), DuskPalette.accent)
    }

    @Test
    fun iPieceIsCyan() {
        assertEquals(Color(0xFF00F0F0), DuskPalette.pieces.getValue(PieceType.I))
    }

    @Test
    fun oPieceIsYellow() {
        assertEquals(Color(0xFFF0F000), DuskPalette.pieces.getValue(PieceType.O))
    }

    @Test
    fun tPieceIsPurple() {
        assertEquals(Color(0xFFA000F0), DuskPalette.pieces.getValue(PieceType.T))
    }

    @Test
    fun sPieceIsGreen() {
        assertEquals(Color(0xFF00F000), DuskPalette.pieces.getValue(PieceType.S))
    }

    @Test
    fun zPieceIsRed() {
        assertEquals(Color(0xFFF00000), DuskPalette.pieces.getValue(PieceType.Z))
    }

    @Test
    fun jPieceIsBlue() {
        assertEquals(Color(0xFF2060FF), DuskPalette.pieces.getValue(PieceType.J))
    }

    @Test
    fun lPieceIsOrange() {
        assertEquals(Color(0xFFF0A000), DuskPalette.pieces.getValue(PieceType.L))
    }

    @Test
    fun everyPieceTypeHasAColor() {
        for (type in PieceType.entries) {
            assertTrue(DuskPalette.pieces.containsKey(type), "missing color for $type")
        }
        assertEquals(PieceType.entries.size, DuskPalette.pieces.size)
    }

    @Test
    fun sevenPieceColorsArePairwiseDistinct() {
        val colors = PieceType.entries.map { DuskPalette.pieces.getValue(it) }
        assertEquals(7, colors.toSet().size)
    }

    @Test
    fun noPieceColorEqualsTheWellBackground() {
        for ((type, color) in DuskPalette.pieces) {
            assertNotEquals(DuskPalette.wellBackground, color, "$type would be invisible in the well")
        }
    }
}
