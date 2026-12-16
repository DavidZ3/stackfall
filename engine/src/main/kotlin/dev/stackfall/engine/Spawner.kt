package dev.stackfall.engine

/**
 * Spawn positions for new pieces and the lock-out check. See ENGINE.md section 6.
 */
object Spawner {
    private const val SPAWN_X = 3
    private const val SPAWN_Y = 17
    private const val O_SPAWN_X = 4
    private const val O_SPAWN_Y = 18

    /**
     * A new piece of [type] in rotation [Rotation.SPAWN]. O spawns at (4, 18); every other type
     * spawns at (3, 17).
     */
    fun spawn(type: PieceType): ActivePiece =
        if (type == PieceType.O) {
            ActivePiece(type, Rotation.SPAWN, O_SPAWN_X, O_SPAWN_Y)
        } else {
            ActivePiece(type, Rotation.SPAWN, SPAWN_X, SPAWN_Y)
        }

    /**
     * True when every cell in [cells] lies above the visible area, that is, at `y >= Board.VISIBLE_HEIGHT`.
     * An empty list returns false.
     */
    fun isLockOut(cells: List<Cell>): Boolean =
        cells.isNotEmpty() && cells.all { it.y >= Board.VISIBLE_HEIGHT }
}
