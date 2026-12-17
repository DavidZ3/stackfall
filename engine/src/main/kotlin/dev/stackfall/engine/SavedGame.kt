package dev.stackfall.engine

/**
 * A plain-data snapshot of a [Game], enough to rebuild an identical game with [Game.restore].
 * Produced by [Game.save] (ENGINE.md section 14). Soft drop and auto-shift holds are not saved:
 * a restored game starts with nothing held.
 *
 * @property boardText the board as text, `Board.HEIGHT` lines, top row first (see [Board.toText]).
 * @property rngState the internal state of the piece randomizer's [Rng].
 * @property gravityAccumulator gravity progress toward the next row, in the units used by [Game].
 * @property lowestY the lowest row the active piece has reached, for lock-delay resets.
 * @property lockTimerMs milliseconds the active piece has been grounded.
 * @property lockResets move or rotate resets used by the active piece.
 * @property lastActionWasRotation true when the active piece's last successful action was a rotation (T-spins).
 * @property lastKickIndex kick test index (0..4) of the active piece's last rotation (T-spins).
 */
data class SavedGame(
    val config: GameConfig,
    val boardText: String,
    val active: ActivePiece?,
    val hold: PieceType?,
    val holdAvailable: Boolean,
    val preview: List<PieceType>,
    val bagRemaining: List<PieceType>,
    val rngState: Long,
    val score: Long,
    val lines: Int,
    val level: Int,
    val combo: Int,
    val backToBack: Boolean,
    val elapsedMs: Long,
    val gravityAccumulator: Double,
    val lowestY: Int,
    val lockTimerMs: Int,
    val lockResets: Int,
    val lastActionWasRotation: Boolean = false,
    val lastKickIndex: Int = 0,
)
