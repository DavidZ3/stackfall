package dev.stackfall.engine

/**
 * The seven tetromino types. The constant order is fixed because the randomizer depends on it.
 *
 * @property boxSize side length of the square bounding box the piece lives in.
 */
enum class PieceType(val boxSize: Int) {
    I(4),
    O(2),
    T(3),
    S(3),
    Z(3),
    J(3),
    L(3);

    /**
     * Local cells of this piece in [rotation], relative to the bottom-left corner of the box,
     * sorted by y ascending, then x ascending.
     */
    fun cells(rotation: Rotation): List<Cell> = when (this) {
        I -> when (rotation) {
            Rotation.SPAWN -> listOf(Cell(0, 2), Cell(1, 2), Cell(2, 2), Cell(3, 2))
            Rotation.RIGHT -> listOf(Cell(2, 0), Cell(2, 1), Cell(2, 2), Cell(2, 3))
            Rotation.REVERSE -> listOf(Cell(0, 1), Cell(1, 1), Cell(2, 1), Cell(3, 1))
            Rotation.LEFT -> listOf(Cell(1, 0), Cell(1, 1), Cell(1, 2), Cell(1, 3))
        }
        O -> listOf(Cell(0, 0), Cell(1, 0), Cell(0, 1), Cell(1, 1))
        T -> when (rotation) {
            Rotation.SPAWN -> listOf(Cell(0, 1), Cell(1, 1), Cell(2, 1), Cell(1, 2))
            Rotation.RIGHT -> listOf(Cell(1, 0), Cell(1, 1), Cell(2, 1), Cell(1, 2))
            Rotation.REVERSE -> listOf(Cell(1, 0), Cell(0, 1), Cell(1, 1), Cell(2, 1))
            Rotation.LEFT -> listOf(Cell(1, 0), Cell(0, 1), Cell(1, 1), Cell(1, 2))
        }
        S -> when (rotation) {
            Rotation.SPAWN -> listOf(Cell(0, 1), Cell(1, 1), Cell(1, 2), Cell(2, 2))
            Rotation.RIGHT -> listOf(Cell(2, 0), Cell(1, 1), Cell(2, 1), Cell(1, 2))
            Rotation.REVERSE -> listOf(Cell(0, 0), Cell(1, 0), Cell(1, 1), Cell(2, 1))
            Rotation.LEFT -> listOf(Cell(1, 0), Cell(0, 1), Cell(1, 1), Cell(0, 2))
        }
        Z -> when (rotation) {
            Rotation.SPAWN -> listOf(Cell(1, 1), Cell(2, 1), Cell(0, 2), Cell(1, 2))
            Rotation.RIGHT -> listOf(Cell(1, 0), Cell(1, 1), Cell(2, 1), Cell(2, 2))
            Rotation.REVERSE -> listOf(Cell(1, 0), Cell(2, 0), Cell(0, 1), Cell(1, 1))
            Rotation.LEFT -> listOf(Cell(0, 0), Cell(0, 1), Cell(1, 1), Cell(1, 2))
        }
        J -> when (rotation) {
            Rotation.SPAWN -> listOf(Cell(0, 1), Cell(1, 1), Cell(2, 1), Cell(0, 2))
            Rotation.RIGHT -> listOf(Cell(1, 0), Cell(1, 1), Cell(1, 2), Cell(2, 2))
            Rotation.REVERSE -> listOf(Cell(2, 0), Cell(0, 1), Cell(1, 1), Cell(2, 1))
            Rotation.LEFT -> listOf(Cell(0, 0), Cell(1, 0), Cell(1, 1), Cell(1, 2))
        }
        L -> when (rotation) {
            Rotation.SPAWN -> listOf(Cell(0, 1), Cell(1, 1), Cell(2, 1), Cell(2, 2))
            Rotation.RIGHT -> listOf(Cell(1, 0), Cell(2, 0), Cell(1, 1), Cell(1, 2))
            Rotation.REVERSE -> listOf(Cell(0, 0), Cell(0, 1), Cell(1, 1), Cell(2, 1))
            Rotation.LEFT -> listOf(Cell(1, 0), Cell(1, 1), Cell(0, 2), Cell(1, 2))
        }
    }
}
