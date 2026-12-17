package dev.stackfall.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import dev.stackfall.engine.PieceType
import dev.stackfall.ui.theme.DuskPalette
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Layout and drawing rules of a [PiecePreview]: each piece is centered in a square and every cell
 * is a quarter of that square, dimmed pieces are drawn at alpha 0.35. Expected values come from the
 * issue and APP.md section 4, worked out by hand for a 100 px square, plus a 40 px case and a
 * non-square case.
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
    fun originsScaleWithTheSquareSize() {
        // cell = 10, I spans 40 px so x0 = 0, and the row is centered at (40 - 10) / 2 = 15.
        assertEquals(
            listOf(Offset(0f, 15f), Offset(10f, 15f), Offset(20f, 15f), Offset(30f, 15f)),
            previewCellOrigins(PieceType.I, 40f),
        )
    }

    @Test
    fun cellSizeIsAQuarterOfTheSquareSide() {
        assertEquals(listOf(25f, 25f, 25f, 25f), previewBlocks(PieceType.I, Size(100f, 100f), DuskPalette, false).map { it.cellSize })
        assertEquals(listOf(10f, 10f, 10f, 10f), previewBlocks(PieceType.I, Size(40f, 40f), DuskPalette, false).map { it.cellSize })
    }

    @Test
    fun nonSquareAreaUsesTheShortSideAsTheSquare() {
        // The square is 60 px (the short side), so cell = 15 and I is centered at y = (60 - 15) / 2 = 22.5.
        val blocks = previewBlocks(PieceType.I, Size(100f, 60f), DuskPalette, dimmed = false)
        assertEquals(listOf(15f, 15f, 15f, 15f), blocks.map { it.cellSize })
        assertEquals(listOf(0f, 15f, 30f, 45f), blocks.map { it.origin.x })
        assertEquals(listOf(22.5f, 22.5f, 22.5f, 22.5f), blocks.map { it.origin.y })
    }

    @Test
    fun nonSquareTallAreaUsesTheShortSideAsTheSquare() {
        // The square is the 60 px width (the short side), so cell = 15. T is 3 cells wide and 2 high:
        // x0 = (60 - 3 * 15) / 2 = 7.5 and y0 = (60 - 2 * 15) / 2 = 15, so the origins are
        // (7.5, 30), (22.5, 30), (37.5, 30), (22.5, 15). Only the square side matters, so a mutant that
        // uses the height (100) gives cell 25 and fails.
        val blocks = previewBlocks(PieceType.T, Size(60f, 100f), DuskPalette, dimmed = false)
        assertEquals(listOf(15f, 15f, 15f, 15f), blocks.map { it.cellSize })
        assertEquals(
            listOf(Offset(7.5f, 30f), Offset(22.5f, 30f), Offset(37.5f, 30f), Offset(22.5f, 15f)),
            blocks.map { it.origin },
        )
    }

    @Test
    fun dimmedBlocksAreDrawnAtAlphaOf0Point35() {
        val base = DuskPalette.pieces.getValue(PieceType.T)
        val blocks = previewBlocks(PieceType.T, Size(100f, 100f), DuskPalette, dimmed = true)
        assertEquals(4, blocks.size)
        blocks.forEach {
            assertEquals(0.35f, it.color.alpha, 0.005f)
            assertEquals(base.red, it.color.red, 0.005f)
            assertEquals(base.green, it.color.green, 0.005f)
            assertEquals(base.blue, it.color.blue, 0.005f)
        }
    }

    @Test
    fun undimmedBlocksAreDrawnInThePaletteColor() {
        val blocks = previewBlocks(PieceType.T, Size(100f, 100f), DuskPalette, dimmed = false)
        assertEquals(4, blocks.size)
        blocks.forEach { assertEquals(DuskPalette.pieces.getValue(PieceType.T), it.color) }
    }

    @Test
    fun nullPieceDrawsNothing() {
        assertEquals(emptyList<PreviewBlock>(), previewBlocks(null, Size(100f, 100f), DuskPalette, dimmed = false))
        assertEquals(emptyList<PreviewBlock>(), previewBlocks(null, Size(100f, 100f), DuskPalette, dimmed = true))
    }

    @Test
    fun dimmedPreviewUsesAlphaOf0Point35() {
        val base = Color(0xFF123456)
        val dimmed = previewColor(base, dimmed = true)
        assertEquals(0.35f, dimmed.alpha, 0.005f)
        assertEquals(base.red, dimmed.red, 0.005f)
        assertEquals(base.green, dimmed.green, 0.005f)
        assertEquals(base.blue, dimmed.blue, 0.005f)
    }

    @Test
    fun undimmedPreviewKeepsTheBaseColor() {
        val base = Color(0xFF123456)
        assertEquals(base, previewColor(base, dimmed = false))
    }
}
