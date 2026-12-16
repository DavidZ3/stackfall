package dev.stackfall.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import dev.stackfall.engine.PieceType
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Layout of the cells of a [PiecePreview]: each piece is centered in a square and every cell is
 * a quarter of that square. Expected values come from the issue and APP.md section 4, worked out
 * by hand for a 100 px square, plus one 40 px case.
 */
class PiecePreviewLayoutTest {

    @Test
    fun iPieceIsCenteredHorizontallyOnTheMiddleRow() {
        assertEquals(
            listOf(Offset(0f, 37.5f), Offset(25f, 37.5f), Offset(50f, 37.5f), Offset(75f, 37.5f)),
            previewCellOrigins(PieceType.I, 100f),
        )
    }

    @Test
    fun oPieceFillsTheCenteredTwoByTwoSquare() {
        assertEquals(
            listOf(Offset(25f, 50f), Offset(50f, 50f), Offset(25f, 25f), Offset(50f, 25f)),
            previewCellOrigins(PieceType.O, 100f),
        )
    }

    @Test
    fun tPieceHasItsStemOnTheTopRowAndItsBarAtTheBottom() {
        assertEquals(
            listOf(Offset(12.5f, 50f), Offset(37.5f, 50f), Offset(62.5f, 50f), Offset(37.5f, 25f)),
            previewCellOrigins(PieceType.T, 100f),
        )
    }

    @Test
    fun dimmedPreviewUsesAlphaOf0Point35() {
        val base = Color(0xFF123456)
        assertEquals(0.35f, previewColor(base, dimmed = true).alpha, 0.005f)
    }

    @Test
    fun undimmedPreviewKeepsTheBaseColor() {
        val base = Color(0xFF123456)
        assertEquals(base, previewColor(base, dimmed = false))
    }

    @Test
    fun originsScaleWithTheSquareSize() {
        // cell = 10, I spans 40 px so x0 = 0, and the row is centered at (40 - 10) / 2 = 15.
        assertEquals(
            listOf(Offset(0f, 15f), Offset(10f, 15f), Offset(20f, 15f), Offset(30f, 15f)),
            previewCellOrigins(PieceType.I, 40f),
        )
    }
}
