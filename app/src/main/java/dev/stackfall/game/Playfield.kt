package dev.stackfall.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
fun Playfield(snapshot: () -> GameSnapshot, palette: Palette, modifier: Modifier = Modifier) {
    Canvas(modifier.testTag("playfield")) {
        val state = snapshot()
        val cell = size.width / Board.WIDTH
        drawRect(palette.wellBackground)
        drawGrid(cell, palette)
        drawLockedCells(state.board, cell, palette)
        state.active?.let { piece ->
            val color = palette.pieces.getValue(piece.type)
            piece.cells().forEach { (x, y) ->
                if (y < Board.VISIBLE_HEIGHT) {
                    val origin = cellOrigin(x, y, cell)
                    drawBlock(origin.x, origin.y, cell, color)
                }
            }
        }
        drawRect(
            color = palette.wellBorder,
            style = Stroke(width = 2.dp.toPx()),
        )
    }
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

private fun DrawScope.drawLockedCells(board: Board, cell: Float, palette: Palette) {
    for (y in 0 until Board.VISIBLE_HEIGHT) {
        for (x in 0 until Board.WIDTH) {
            val type = board[x, y] ?: continue
            val origin = cellOrigin(x, y, cell)
            drawBlock(origin.x, origin.y, cell, palette.pieces.getValue(type))
        }
    }
}
