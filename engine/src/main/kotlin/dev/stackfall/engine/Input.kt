package dev.stackfall.engine

/** A player action passed to [Game.tick]. Inputs are applied in list order before the time steps. */
sealed interface Input {
    /** Left key pressed: one column left, then auto-shift repeats while it is held. */
    data object MoveLeftPressed : Input

    /** Left key released: auto-shift stops for left. */
    data object MoveLeftReleased : Input

    /** Right key pressed: one column right, then auto-shift repeats while it is held. */
    data object MoveRightPressed : Input

    /** Right key released: auto-shift stops for right. */
    data object MoveRightReleased : Input

    /** Soft drop key pressed: gravity runs [GameConfig.softDropFactor] times faster until released. */
    data object SoftDropPressed : Input

    /** Soft drop key released: gravity returns to its normal speed. */
    data object SoftDropReleased : Input

    /** Rotate clockwise, with wall kicks. */
    data object RotateCw : Input

    /** Rotate counter-clockwise, with wall kicks. */
    data object RotateCcw : Input

    /** Drop the active piece to its landing row and lock it at once. */
    data object HardDrop : Input

    /** Swap the active piece with the hold slot, once per piece. */
    data object Hold : Input
}
