package dev.stackfall.engine

/** A player action passed to [Game.tick]. */
sealed interface Input {
    data object MoveLeftPressed : Input
    data object MoveLeftReleased : Input
    data object MoveRightPressed : Input
    data object MoveRightReleased : Input
    data object SoftDropPressed : Input
    data object SoftDropReleased : Input
    data object RotateCw : Input
    data object RotateCcw : Input
    data object HardDrop : Input
    data object Hold : Input
}
