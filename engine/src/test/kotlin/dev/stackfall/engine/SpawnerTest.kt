package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpawnerTest {

    @Test
    fun iSpawnsOnRowNineteen() {
        assertEquals(
            listOf(Cell(3, 19), Cell(4, 19), Cell(5, 19), Cell(6, 19)),
            Spawner.spawn(PieceType.I).cells(),
        )
    }

    @Test
    fun oSpawnsAtFourEighteen() {
        assertEquals(
            listOf(Cell(4, 18), Cell(5, 18), Cell(4, 19), Cell(5, 19)),
            Spawner.spawn(PieceType.O).cells(),
        )
    }

    @Test
    fun tSpawnsExactCells() {
        assertEquals(
            listOf(Cell(3, 18), Cell(4, 18), Cell(5, 18), Cell(4, 19)),
            Spawner.spawn(PieceType.T).cells(),
        )
    }

    @Test
    fun sSpawnsExactCells() {
        assertEquals(
            listOf(Cell(3, 18), Cell(4, 18), Cell(4, 19), Cell(5, 19)),
            Spawner.spawn(PieceType.S).cells(),
        )
    }

    @Test
    fun zSpawnsExactCells() {
        assertEquals(
            listOf(Cell(4, 18), Cell(5, 18), Cell(3, 19), Cell(4, 19)),
            Spawner.spawn(PieceType.Z).cells(),
        )
    }

    @Test
    fun jSpawnsExactCells() {
        assertEquals(
            listOf(Cell(3, 18), Cell(4, 18), Cell(5, 18), Cell(3, 19)),
            Spawner.spawn(PieceType.J).cells(),
        )
    }

    @Test
    fun lSpawnsExactCells() {
        assertEquals(
            listOf(Cell(3, 18), Cell(4, 18), Cell(5, 18), Cell(5, 19)),
            Spawner.spawn(PieceType.L).cells(),
        )
    }

    @Test
    fun spawnUsesSpawnRotation() {
        for (type in PieceType.entries) {
            assertEquals(Rotation.SPAWN, Spawner.spawn(type).rotation, "rotation for $type")
        }
    }

    @Test
    fun everySpawnedPieceFitsOnEmptyBoard() {
        for (type in PieceType.entries) {
            assertTrue(Board.empty().canPlace(Spawner.spawn(type)), "spawn of $type should fit")
        }
    }

    @Test
    fun lockOutWhenEveryCellIsAboveVisibleArea() {
        assertTrue(Spawner.isLockOut(listOf(Cell(0, 20), Cell(1, 21))))
    }

    @Test
    fun noLockOutWhenAnyCellIsVisible() {
        assertFalse(Spawner.isLockOut(listOf(Cell(0, 19), Cell(1, 20))))
    }

    @Test
    fun emptyCellListIsNotLockOut() {
        assertFalse(Spawner.isLockOut(emptyList()))
    }
}
