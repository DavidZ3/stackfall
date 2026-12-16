package dev.stackfall.engine

/**
 * The heights (`y`) of every row whose cells are all filled, in ascending order.
 * Rows in the hidden buffer are included.
 */
fun Board.fullRows(): List<Int> =
    (0 until Board.HEIGHT).filter { y ->
        (0 until Board.WIDTH).all { x -> get(x, y) != null }
    }

/**
 * A new board with the rows at heights [rows] removed. Each remaining row moves down by the
 * number of removed rows below it, and empty rows fill the top. Rows not listed are kept,
 * even when they are full.
 */
fun Board.clearRows(rows: List<Int>): Board {
    val removed = rows.toSet()
    val keptRows = (0 until Board.HEIGHT).filter { it !in removed }
    val cells = MutableList<PieceType?>(Board.WIDTH * Board.HEIGHT) { null }
    keptRows.forEachIndexed { newY, oldY ->
        for (x in 0 until Board.WIDTH) {
            cells[newY * Board.WIDTH + x] = get(x, oldY)
        }
    }
    return Board.fromCells(cells)
}
