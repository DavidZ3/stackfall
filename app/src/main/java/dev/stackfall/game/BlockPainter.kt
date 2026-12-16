package dev.stackfall.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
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
    val body = blockRect(left, top, size)
    val radius = CornerRadius(BLOCK_CORNER * size)
    drawRoundRect(
        color = color,
        topLeft = body.topLeft,
        size = body.size,
        cornerRadius = radius,
    )
    val highlight = highlightRect(left, top, size)
    drawRoundRect(
        color = Color.White.copy(alpha = HIGHLIGHT_ALPHA),
        topLeft = highlight.topLeft,
        size = highlight.size,
        cornerRadius = radius,
    )
}

/**
 * Draws the landing ghost of a piece as an outline in the same rounded shape as [drawBlock].
 * See APP.md section 4.
 */
fun DrawScope.drawGhost(left: Float, top: Float, size: Float, color: Color) {
    val body = blockRect(left, top, size)
    drawRoundRect(
        color = color.copy(alpha = GHOST_ALPHA),
        topLeft = body.topLeft,
        size = body.size,
        cornerRadius = CornerRadius(BLOCK_CORNER * size),
        style = Stroke(width = ghostStrokeWidth(size)),
    )
}

/** The rounded body of a cell: the cell inset by [BLOCK_INSET] of its size on each side. */
internal fun blockRect(left: Float, top: Float, size: Float): Rect {
    val inset = BLOCK_INSET * size
    return Rect(left + inset, top + inset, left + size - inset, top + size - inset)
}

/** The highlight band: the top [HIGHLIGHT_HEIGHT] of the body rectangle. */
internal fun highlightRect(left: Float, top: Float, size: Float): Rect {
    val body = blockRect(left, top, size)
    return Rect(body.left, body.top, body.right, body.top + body.height * HIGHLIGHT_HEIGHT)
}

/** Stroke width of a ghost outline for a cell of [size] pixels. */
internal fun ghostStrokeWidth(size: Float): Float = GHOST_STROKE * size

internal const val BLOCK_INSET = 0.06f
internal const val BLOCK_CORNER = 0.18f
internal const val HIGHLIGHT_HEIGHT = 0.35f
internal const val HIGHLIGHT_ALPHA = 0.18f
internal const val GHOST_STROKE = 0.08f
internal const val GHOST_ALPHA = 0.5f
