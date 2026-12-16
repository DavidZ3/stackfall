package dev.stackfall.engine

/**
 * The full visible state of a game at one moment.
 *
 * @property active the falling piece, null when READY or GAME_OVER.
 * @property ghost where [active] would land, null when [active] is null.
 * @property next upcoming pieces, soonest first.
 * @property elapsedMs milliseconds of PLAYING time simulated so far.
 */
data class GameSnapshot(
    val status: GameStatus,
    val board: Board,
    val active: ActivePiece?,
    val ghost: ActivePiece?,
    val hold: PieceType?,
    val holdAvailable: Boolean,
    val next: List<PieceType>,
    val score: Long,
    val level: Int,
    val lines: Int,
    val combo: Int,
    val backToBack: Boolean,
    val elapsedMs: Long,
)

/** The snapshot after a call, with the events that happened during it, in order. */
data class TickResult(val snapshot: GameSnapshot, val events: List<GameEvent>)
