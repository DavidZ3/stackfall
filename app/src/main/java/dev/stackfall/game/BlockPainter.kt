package dev.stackfall.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Draws one cell the same way on every screen. See APP.md section 4.
 *
 * [left] and [top] are the screen coordinates of the cell's top-left corner and [size] is the
 * cell edge in pixels.
 */
fun DrawScope.drawBlock(left: Float, top: Float, size: Float, color: Color) {
    val inset = BLOCK_INSET * size
    val innerLeft = left + inset
    val innerTop = top + inset
    val innerSize = size - 2 * inset
    val radius = CornerRadius(BLOCK_CORNER * size)
    drawRoundRect(
        color = color,
        topLeft = Offset(innerLeft, innerTop),
        size = Size(innerSize, innerSize),
        cornerRadius = radius,
    )
    drawRoundRect(
        color = Color.White.copy(alpha = HIGHLIGHT_ALPHA),
        topLeft = Offset(innerLeft, innerTop),
        size = Size(innerSize, innerSize * HIGHLIGHT_HEIGHT),
        cornerRadius = radius,
    )
}

/**
 * Draws the landing ghost of a piece as an outline in the same rounded shape as [drawBlock].
 * See APP.md section 4.
 */
fun DrawScope.drawGhost(left: Float, top: Float, size: Float, color: Color) {
    val inset = BLOCK_INSET * size
    drawRoundRect(
        color = color.copy(alpha = GHOST_ALPHA),
        topLeft = Offset(left + inset, top + inset),
        size = Size(size - 2 * inset, size - 2 * inset),
        cornerRadius = CornerRadius(BLOCK_CORNER * size),
        style = Stroke(width = GHOST_STROKE * size),
    )
}

private const val BLOCK_INSET = 0.06f
private const val BLOCK_CORNER = 0.18f
private const val HIGHLIGHT_HEIGHT = 0.35f
private const val HIGHLIGHT_ALPHA = 0.18f
private const val GHOST_STROKE = 0.08f
private const val GHOST_ALPHA = 0.5f
