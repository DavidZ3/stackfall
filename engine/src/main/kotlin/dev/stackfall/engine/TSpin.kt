package dev.stackfall.engine

/** The kind of T-spin a lock was, if any. */
enum class TSpinKind { NONE, MINI, FULL }

/**
 * Recognizes T-spins. Rules are in docs/ENGINE.md section 16.
 */
object TSpinDetector {

    /** The last kick test index, which upgrades a mini T-spin to a full one. */
    private const val UPGRADING_KICK_INDEX = 4

    /** Filled corners needed for any T-spin. */
    private const val MIN_FILLED_CORNERS = 3

    /**
     * Classifies locking [piece] on [board].
     *
     * @param board the board before [piece] is locked.
     * @param lastActionWasRotation true when the last successful action of [piece] was a rotation.
     * @param lastKickIndex the kick test index (0..4) of that rotation.
     */
    fun detect(board: Board, piece: ActivePiece, lastActionWasRotation: Boolean, lastKickIndex: Int): TSpinKind {
        if (piece.type != PieceType.T || !lastActionWasRotation) return TSpinKind.NONE
        val x = piece.x
        val y = piece.y
        val a = isFilled(board, x, y + 2)
        val b = isFilled(board, x + 2, y + 2)
        val c = isFilled(board, x, y)
        val d = isFilled(board, x + 2, y)
        if (listOf(a, b, c, d).count { it } < MIN_FILLED_CORNERS) return TSpinKind.NONE
        val frontFilled = when (piece.rotation) {
            Rotation.SPAWN -> a && b
            Rotation.RIGHT -> b && d
            Rotation.REVERSE -> c && d
            Rotation.LEFT -> a && c
        }
        return if (frontFilled || lastKickIndex == UPGRADING_KICK_INDEX) TSpinKind.FULL else TSpinKind.MINI
    }

    private fun isFilled(board: Board, x: Int, y: Int): Boolean = !board.isFree(x, y)
}
