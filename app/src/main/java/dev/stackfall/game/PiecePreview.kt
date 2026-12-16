package dev.stackfall.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import dev.stackfall.engine.PieceType
import dev.stackfall.engine.Rotation
import dev.stackfall.ui.theme.Palette

/**
 * One upcoming or held piece, centered in a square. `null` draws nothing. `dimmed` draws the piece
 * at [DIMMED_ALPHA]. See APP.md section 4.
 */
@Composable
fun PiecePreview(type: PieceType?, palette: Palette, dimmed: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (type == null) return@Canvas
        val color = previewColor(palette.pieces.getValue(type), dimmed)
        val cellSize = size.minDimension / 4f
        previewCellOrigins(type, size.minDimension).forEach { drawBlock(it.x, it.y, cellSize, color) }
    }
}

/** The fill color of a preview: [base] as is, or at [DIMMED_ALPHA] when [dimmed]. */
internal fun previewColor(base: Color, dimmed: Boolean): Color =
    if (dimmed) base.copy(alpha = DIMMED_ALPHA) else base

/**
 * Top-left screen positions of the four cells of [type] in spawn rotation, for a square preview of
 * edge [size]. Every cell is a quarter of the square and the piece's bounding box is centered.
 * The result keeps the order of `type.cells(Rotation.SPAWN)`.
 */
internal fun previewCellOrigins(type: PieceType, size: Float): List<Offset> {
    val cells = type.cells(Rotation.SPAWN)
    val cell = size / 4f
    val minX = cells.minOf { it.x }
    val maxX = cells.maxOf { it.x }
    val minY = cells.minOf { it.y }
    val maxY = cells.maxOf { it.y }
    val width = maxX - minX + 1
    val height = maxY - minY + 1
    val x0 = (size - width * cell) / 2f
    val y0 = (size - height * cell) / 2f
    return cells.map { Offset(x0 + (it.x - minX) * cell, y0 + (maxY - it.y) * cell) }
}

private const val DIMMED_ALPHA = 0.35f
