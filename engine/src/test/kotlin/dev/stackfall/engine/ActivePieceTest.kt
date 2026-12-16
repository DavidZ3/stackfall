package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class ActivePieceTest {
    private val spawnT = ActivePiece(PieceType.T, Rotation.SPAWN, 3, 17)

    @Test
    fun cellsAreLocalCellsOffsetByPosition() {
        assertEquals(
            listOf(Cell(3, 18), Cell(4, 18), Cell(5, 18), Cell(4, 19)),
            spawnT.cells(),
        )
    }

    @Test
    fun movedChangesOnlyPosition() {
        val moved = spawnT.moved(-1, 2)
        assertEquals(ActivePiece(PieceType.T, Rotation.SPAWN, 2, 19), moved)
        assertEquals(PieceType.T, moved.type)
        assertEquals(Rotation.SPAWN, moved.rotation)
    }

    @Test
    fun withRotationAppliesRotationAndOffset() {
        assertEquals(
            ActivePiece(PieceType.T, Rotation.RIGHT, 4, 16),
            spawnT.withRotation(Rotation.RIGHT, 1, -1),
        )
    }

    @Test
    fun withRotationDefaultsToNoOffset() {
        assertEquals(
            ActivePiece(PieceType.T, Rotation.LEFT, 3, 17),
            spawnT.withRotation(Rotation.LEFT),
        )
    }
}
