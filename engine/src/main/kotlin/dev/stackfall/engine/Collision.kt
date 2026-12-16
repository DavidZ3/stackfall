package dev.stackfall.engine

/** True when every cell of [piece] is free on this board (inside the well and unoccupied). */
fun Board.canPlace(piece: ActivePiece): Boolean =
    piece.cells().all { isFree(it.x, it.y) }

/** True when [piece] cannot move one row down, so it rests on the floor or on a locked cell. */
fun Board.isGrounded(piece: ActivePiece): Boolean = !canPlace(piece.moved(0, -1))

/**
 * How many rows [piece] can fall before it would collide: the largest d >= 0 such that the
 * piece moved down by d still fits. Requires that [piece] currently fits.
 */
fun Board.dropDistance(piece: ActivePiece): Int {
    require(canPlace(piece)) { "piece does not fit on the board: $piece" }
    var distance = 0
    while (canPlace(piece.moved(0, -(distance + 1)))) {
        distance++
    }
    return distance
}

/** Where [piece] lands if it is hard dropped: the piece moved down by [dropDistance]. */
fun Board.ghostOf(piece: ActivePiece): ActivePiece = piece.moved(0, -dropDistance(piece))
