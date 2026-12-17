package dev.stackfall.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.stackfall.engine.Board
import dev.stackfall.engine.GameSnapshot
import dev.stackfall.ui.theme.Palette

/**
 * The well: the visible bottom [Board.VISIBLE_HEIGHT] rows of the board, drawn in one [Canvas].
 * The snapshot is read inside the draw lambda so new frames redraw without recomposition.
 * See APP.md section 4.
 */
@Composable
fun Playfield(
    snapshot: () -> GameSnapshot,
    palette: Palette,
    modifier: Modifier = Modifier,
    showGhost: Boolean = true,
    flash: () -> LineFlash? = { null },
) {
    PlayfieldCanvas(snapshot, palette, modifier, showGhost, flash, nanoTime = System::nanoTime)
}

/**
 * [Playfield] with the frame clock passed in, so a test can draw a flash at a known age. The flash
 * age is `nanoTime() - startNanos`. [Playfield] passes `System::nanoTime`.
 */
@Composable
internal fun PlayfieldCanvas(
    snapshot: () -> GameSnapshot,
    palette: Palette,
    modifier: Modifier,
    showGhost: Boolean,
    flash: () -> LineFlash?,
    nanoTime: () -> Long,
) {
    Canvas(modifier.testTag("playfield")) {
        val cell = size.width / Board.WIDTH
        drawRect(palette.wellBackground)
        drawGrid(cell, palette)
        visibleCells(snapshot(), cell, palette, showGhost).forEach {
            if (it.ghost) {
                drawGhost(it.origin.x, it.origin.y, cell, it.color)
            } else {
                drawBlock(it.origin.x, it.origin.y, cell, it.color)
            }
        }
        drawRect(
            color = palette.wellBorder,
            style = Stroke(width = 2.dp.toPx()),
        )
        val current = flash()
        val now = nanoTime()
        flashRows(current, now, cell).forEach {
            drawRect(
                color = Color.White,
                topLeft = Offset(0f, it.top),
                size = Size(size.width, it.height),
                alpha = it.alpha,
            )
        }
        val borderAlpha = quadBorderAlpha(current, now)
        if (borderAlpha > 0f) {
            drawRect(
                color = palette.accent,
                style = Stroke(width = 4.dp.toPx()),
                alpha = borderAlpha,
            )
        }
    }
}

/**
 * One block to draw: its top-left screen position and its color. [ghost] is true for a landing
 * ghost cell, which is drawn as an outline instead of a filled block.
 */
internal data class CellDraw(val origin: Offset, val color: Color, val ghost: Boolean = false)

/**
 * Every block that belongs in the well for [snapshot], in draw order: locked cells first (row by
 * row from the floor, left to right), then the ghost (when [showGhost]), then the active piece.
 * Cells at `y >= VISIBLE_HEIGHT` are hidden and skipped.
 */
internal fun visibleCells(
    snapshot: GameSnapshot,
    cell: Float,
    palette: Palette,
    showGhost: Boolean,
): List<CellDraw> {
    val draws = mutableListOf<CellDraw>()
    for (y in 0 until Board.VISIBLE_HEIGHT) {
        for (x in 0 until Board.WIDTH) {
            val type = snapshot.board[x, y] ?: continue
            draws += CellDraw(cellOrigin(x, y, cell), palette.pieces.getValue(type))
        }
    }
    draws += ghostCells(snapshot, showGhost, cell, palette)
    snapshot.active?.let { piece ->
        val color = palette.pieces.getValue(piece.type)
        piece.cells()
            .filter { it.y < Board.VISIBLE_HEIGHT }
            .forEach { draws += CellDraw(cellOrigin(it.x, it.y, cell), color) }
    }
    return draws
}

/**
 * The landing ghost cells for [snapshot], drawn in the active piece's color. Empty when
 * [showGhost] is false, when there is no active piece or ghost, or when a ghost cell is
 * occupied by the active piece (a resting piece hides its own ghost). Cells at
 * `y >= VISIBLE_HEIGHT` are skipped.
 */
internal fun ghostCells(
    snapshot: GameSnapshot,
    showGhost: Boolean,
    cell: Float,
    palette: Palette,
): List<CellDraw> {
    val active = snapshot.active ?: return emptyList()
    val ghost = snapshot.ghost ?: return emptyList()
    if (!showGhost) return emptyList()
    val color = palette.pieces.getValue(active.type)
    val activeCells = active.cells().toSet()
    return ghost.cells()
        .filter { it.y < Board.VISIBLE_HEIGHT && it !in activeCells }
        .map { CellDraw(cellOrigin(it.x, it.y, cell), color, ghost = true) }
}

/** Screen position of the top-left corner of board cell `(x, y)`. Row 0 is at the floor. */
internal fun cellOrigin(x: Int, y: Int, cellSize: Float): Offset =
    Offset(x * cellSize, (Board.VISIBLE_HEIGHT - 1 - y) * cellSize)

private fun DrawScope.drawGrid(cell: Float, palette: Palette) {
    for (i in 1 until Board.WIDTH) {
        drawLine(
            color = palette.gridLine,
            start = Offset(i * cell, 0f),
            end = Offset(i * cell, size.height),
            strokeWidth = 1f,
        )
    }
    for (j in 1 until Board.VISIBLE_HEIGHT) {
        drawLine(
            color = palette.gridLine,
            start = Offset(0f, j * cell),
            end = Offset(size.width, j * cell),
            strokeWidth = 1f,
        )
    }
}
