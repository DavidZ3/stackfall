package dev.stackfall.engine

/** Why a game ended. */
enum class GameOverReason {
    /** A newly spawned piece did not fit on the board. */
    BLOCK_OUT,

    /** A piece locked with every cell above the visible area. */
    LOCK_OUT,
}

/** Something that happened during [Game.start] or [Game.tick]. */
sealed interface GameEvent {
    /** A new piece of [type] appeared at its spawn position: the first piece from start, the next piece after a lock, or the piece taken from hold. */
    data class Spawned(val type: PieceType) : GameEvent

    /** The active piece moved one column, or slid to the wall for auto-shift. Emitted once per successful move. */
    data object Moved : GameEvent

    /** The active piece rotated, possibly with a wall kick. */
    data object Rotated : GameEvent

    /** The active piece was hard dropped [rows] rows, immediately before it locks. */
    data class HardDropped(val rows: Int) : GameEvent

    /** The active piece of [type] went into the hold slot. */
    data class Held(val type: PieceType) : GameEvent

    /** The active piece of [type] was written to the board. [cells] are its cells before any line clear. */
    data class PieceLocked(val type: PieceType, val cells: List<Cell>) : GameEvent

    /**
     * The piece just locked was a T-spin of [kind] (never [TSpinKind.NONE]) that cleared [lines] rows.
     * Emitted right after [PieceLocked] and before [LinesCleared] (ENGINE.md section 16).
     */
    data class TSpin(val kind: TSpinKind, val lines: Int) : GameEvent

    /**
     * Full rows were removed. [rows] are the heights (y, 0 at the floor) of the cleared rows, ascending,
     * before clearing. [points] include combo and back-to-back bonuses. [combo] is the combo counter after
     * this lock. [backToBack] is true when this clear itself earned the back-to-back bonus (a quad following
     * another quad), not the chain state in the snapshot.
     */
    data class LinesCleared(val rows: List<Int>, val points: Int, val combo: Int, val backToBack: Boolean) : GameEvent

    /** The level rose to [level] on this lock. Emitted after [LinesCleared] and before the next [Spawned]. */
    data class LevelUp(val level: Int) : GameEvent

    /** The game ended for [reason]. The status is GAME_OVER from this point. */
    data class GameOver(val reason: GameOverReason) : GameEvent
}
