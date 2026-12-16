package dev.stackfall.engine

/** Why a game ended. */
enum class GameOverReason { BLOCK_OUT, LOCK_OUT }

/** Something that happened during [Game.start] or [Game.tick]. */
sealed interface GameEvent {
    data class Spawned(val type: PieceType) : GameEvent
    data object Moved : GameEvent
    data object Rotated : GameEvent
    data class HardDropped(val rows: Int) : GameEvent
    data class Held(val type: PieceType) : GameEvent
    data class PieceLocked(val type: PieceType, val cells: List<Cell>) : GameEvent
    data class LinesCleared(val rows: List<Int>, val points: Int, val combo: Int, val backToBack: Boolean) : GameEvent
    data class LevelUp(val level: Int) : GameEvent
    data class GameOver(val reason: GameOverReason) : GameEvent
}
