package dev.stackfall.engine

/** True when every cell of [piece] is free on this board (inside the well and unoccupied). */
fun Board.canPlace(piece: ActivePiece): Boolean =
    piece.cells().all { isFree(it.x, it.y) }

/** True when [piece] cannot move one row down, so it rests on the floor or on a locked cell. */
fun Board.isGrounded(piece: ActivePiece): Boolean = !canPlace(piece.moved(0, -1))
