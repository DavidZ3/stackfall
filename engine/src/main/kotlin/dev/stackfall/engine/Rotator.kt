package dev.stackfall.engine

/**
 * Rotates a piece with the SRS wall-kick tables from ENGINE.md section 9.
 *
 * Offsets use y up: a positive `dy` moves the piece up. O never rotates.
 */
object Rotator {

    /** Kick offsets for J, L, S, T and Z, keyed by (from, to). */
    internal val kicksJlstz: Map<Pair<Rotation, Rotation>, List<Cell>> = mapOf(
        (Rotation.SPAWN to Rotation.RIGHT) to listOf(Cell(0, 0), Cell(-1, 0), Cell(-1, 1), Cell(0, -2), Cell(-1, -2)),
        (Rotation.RIGHT to Rotation.SPAWN) to listOf(Cell(0, 0), Cell(1, 0), Cell(1, -1), Cell(0, 2), Cell(1, 2)),
        (Rotation.RIGHT to Rotation.REVERSE) to listOf(Cell(0, 0), Cell(1, 0), Cell(1, -1), Cell(0, 2), Cell(1, 2)),
        (Rotation.REVERSE to Rotation.RIGHT) to listOf(Cell(0, 0), Cell(-1, 0), Cell(-1, 1), Cell(0, -2), Cell(-1, -2)),
        (Rotation.REVERSE to Rotation.LEFT) to listOf(Cell(0, 0), Cell(1, 0), Cell(1, 1), Cell(0, -2), Cell(1, -2)),
        (Rotation.LEFT to Rotation.REVERSE) to listOf(Cell(0, 0), Cell(-1, 0), Cell(-1, -1), Cell(0, 2), Cell(-1, 2)),
        (Rotation.LEFT to Rotation.SPAWN) to listOf(Cell(0, 0), Cell(-1, 0), Cell(-1, -1), Cell(0, 2), Cell(-1, 2)),
        (Rotation.SPAWN to Rotation.LEFT) to listOf(Cell(0, 0), Cell(1, 0), Cell(1, 1), Cell(0, -2), Cell(1, -2)),
    )

    /** Kick offsets for the I piece, keyed by (from, to). */
    internal val kicksI: Map<Pair<Rotation, Rotation>, List<Cell>> = mapOf(
        (Rotation.SPAWN to Rotation.RIGHT) to listOf(Cell(0, 0), Cell(-2, 0), Cell(1, 0), Cell(-2, -1), Cell(1, 2)),
        (Rotation.RIGHT to Rotation.SPAWN) to listOf(Cell(0, 0), Cell(2, 0), Cell(-1, 0), Cell(2, 1), Cell(-1, -2)),
        (Rotation.RIGHT to Rotation.REVERSE) to listOf(Cell(0, 0), Cell(-1, 0), Cell(2, 0), Cell(-1, 2), Cell(2, -1)),
        (Rotation.REVERSE to Rotation.RIGHT) to listOf(Cell(0, 0), Cell(1, 0), Cell(-2, 0), Cell(1, -2), Cell(-2, 1)),
        (Rotation.REVERSE to Rotation.LEFT) to listOf(Cell(0, 0), Cell(2, 0), Cell(-1, 0), Cell(2, 1), Cell(-1, -2)),
        (Rotation.LEFT to Rotation.REVERSE) to listOf(Cell(0, 0), Cell(-2, 0), Cell(1, 0), Cell(-2, -1), Cell(1, 2)),
        (Rotation.LEFT to Rotation.SPAWN) to listOf(Cell(0, 0), Cell(1, 0), Cell(-2, 0), Cell(1, -2), Cell(-2, 1)),
        (Rotation.SPAWN to Rotation.LEFT) to listOf(Cell(0, 0), Cell(-1, 0), Cell(2, 0), Cell(-1, 2), Cell(2, -1)),
    )

    /**
     * Returns [piece] rotated one step (clockwise when [clockwise] is true) with the first kick
     * offset that fits [board], or `null` if no offset fits or the piece is an O.
     */
    fun rotate(board: Board, piece: ActivePiece, clockwise: Boolean): ActivePiece? =
        rotateWithKick(board, piece, clockwise)?.first

    /**
     * Like [rotate], but also returns the index (0..4) of the kick test that fit, where 0 is the
     * plain rotation without a kick. Returns `null` if no offset fits or the piece is an O.
     */
    fun rotateWithKick(board: Board, piece: ActivePiece, clockwise: Boolean): Pair<ActivePiece, Int>? {
        if (piece.type == PieceType.O) return null
        val to = if (clockwise) piece.rotation.cw() else piece.rotation.ccw()
        val table = if (piece.type == PieceType.I) kicksI else kicksJlstz
        val offsets = table.getValue(piece.rotation to to)
        offsets.forEachIndexed { index, offset ->
            val candidate = piece.withRotation(to, offset.x, offset.y)
            if (board.canPlace(candidate)) return candidate to index
        }
        return null
    }
}
