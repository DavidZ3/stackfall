package dev.stackfall.engine

/**
 * A piece in play. [x] and [y] are the board position of the bounding box's bottom-left
 * corner; they may be negative or beyond the board, only the cells must be in bounds.
 */
data class ActivePiece(val type: PieceType, val rotation: Rotation, val x: Int, val y: Int) {
    /** Board cells currently occupied, in the same order as [PieceType.cells]. */
    fun cells(): List<Cell> = type.cells(rotation).map { Cell(it.x + x, it.y + y) }

    /** A copy shifted by ([dx], [dy]). */
    fun moved(dx: Int, dy: Int): ActivePiece = copy(x = x + dx, y = y + dy)

    /** A copy with the new [rotation], shifted by ([dx], [dy]). */
    fun withRotation(rotation: Rotation, dx: Int = 0, dy: Int = 0): ActivePiece =
        copy(rotation = rotation, x = x + dx, y = y + dy)
}
