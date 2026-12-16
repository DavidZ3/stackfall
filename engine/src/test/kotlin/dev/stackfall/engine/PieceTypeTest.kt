package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PieceTypeTest {
    private fun cells(vararg xy: Pair<Int, Int>): List<Cell> = xy.map { Cell(it.first, it.second) }

    @Test
    fun enumOrderIsFixed() {
        assertEquals(listOf("I", "O", "T", "S", "Z", "J", "L"), PieceType.entries.map { it.name })
    }

    @Test
    fun boxSizes() {
        assertEquals(4, PieceType.I.boxSize)
        assertEquals(2, PieceType.O.boxSize)
        for (t in listOf(PieceType.T, PieceType.S, PieceType.Z, PieceType.J, PieceType.L)) {
            assertEquals(3, t.boxSize, "boxSize of $t")
        }
    }

    @Test
    fun iShapes() {
        assertEquals(cells(0 to 2, 1 to 2, 2 to 2, 3 to 2), PieceType.I.cells(Rotation.SPAWN))
        assertEquals(cells(2 to 0, 2 to 1, 2 to 2, 2 to 3), PieceType.I.cells(Rotation.RIGHT))
        assertEquals(cells(0 to 1, 1 to 1, 2 to 1, 3 to 1), PieceType.I.cells(Rotation.REVERSE))
        assertEquals(cells(1 to 0, 1 to 1, 1 to 2, 1 to 3), PieceType.I.cells(Rotation.LEFT))
    }

    @Test
    fun oShapes() {
        val square = cells(0 to 0, 1 to 0, 0 to 1, 1 to 1)
        for (r in Rotation.entries) {
            assertEquals(square, PieceType.O.cells(r), "O $r")
        }
    }

    @Test
    fun tShapes() {
        assertEquals(cells(0 to 1, 1 to 1, 2 to 1, 1 to 2), PieceType.T.cells(Rotation.SPAWN))
        assertEquals(cells(1 to 0, 1 to 1, 2 to 1, 1 to 2), PieceType.T.cells(Rotation.RIGHT))
        assertEquals(cells(1 to 0, 0 to 1, 1 to 1, 2 to 1), PieceType.T.cells(Rotation.REVERSE))
        assertEquals(cells(1 to 0, 0 to 1, 1 to 1, 1 to 2), PieceType.T.cells(Rotation.LEFT))
    }

    @Test
    fun sShapes() {
        assertEquals(cells(0 to 1, 1 to 1, 1 to 2, 2 to 2), PieceType.S.cells(Rotation.SPAWN))
        assertEquals(cells(2 to 0, 1 to 1, 2 to 1, 1 to 2), PieceType.S.cells(Rotation.RIGHT))
        assertEquals(cells(0 to 0, 1 to 0, 1 to 1, 2 to 1), PieceType.S.cells(Rotation.REVERSE))
        assertEquals(cells(1 to 0, 0 to 1, 1 to 1, 0 to 2), PieceType.S.cells(Rotation.LEFT))
    }

    @Test
    fun zShapes() {
        assertEquals(cells(1 to 1, 2 to 1, 0 to 2, 1 to 2), PieceType.Z.cells(Rotation.SPAWN))
        assertEquals(cells(1 to 0, 1 to 1, 2 to 1, 2 to 2), PieceType.Z.cells(Rotation.RIGHT))
        assertEquals(cells(1 to 0, 2 to 0, 0 to 1, 1 to 1), PieceType.Z.cells(Rotation.REVERSE))
        assertEquals(cells(0 to 0, 0 to 1, 1 to 1, 1 to 2), PieceType.Z.cells(Rotation.LEFT))
    }

    @Test
    fun jShapes() {
        assertEquals(cells(0 to 1, 1 to 1, 2 to 1, 0 to 2), PieceType.J.cells(Rotation.SPAWN))
        assertEquals(cells(1 to 0, 1 to 1, 1 to 2, 2 to 2), PieceType.J.cells(Rotation.RIGHT))
        assertEquals(cells(2 to 0, 0 to 1, 1 to 1, 2 to 1), PieceType.J.cells(Rotation.REVERSE))
        assertEquals(cells(0 to 0, 1 to 0, 1 to 1, 1 to 2), PieceType.J.cells(Rotation.LEFT))
    }

    @Test
    fun lShapes() {
        assertEquals(cells(0 to 1, 1 to 1, 2 to 1, 2 to 2), PieceType.L.cells(Rotation.SPAWN))
        assertEquals(cells(1 to 0, 2 to 0, 1 to 1, 1 to 2), PieceType.L.cells(Rotation.RIGHT))
        assertEquals(cells(0 to 0, 0 to 1, 1 to 1, 2 to 1), PieceType.L.cells(Rotation.REVERSE))
        assertEquals(cells(1 to 0, 1 to 1, 0 to 2, 1 to 2), PieceType.L.cells(Rotation.LEFT))
    }

    @Test
    fun everyShapeHasFourCellsInsideItsBox() {
        for (t in PieceType.entries) {
            for (r in Rotation.entries) {
                val list = t.cells(r)
                assertEquals(4, list.size, "$t $r size")
                for (c in list) {
                    assertTrue(c.x in 0 until t.boxSize && c.y in 0 until t.boxSize, "$t $r $c")
                }
            }
        }
    }

    @Test
    fun cwRotationMatchesCoordinateMapping() {
        for (t in PieceType.entries) {
            if (t == PieceType.O) continue
            for (r in Rotation.entries) {
                val mapped = t.cells(r)
                    .map { Cell(it.y, t.boxSize - 1 - it.x) }
                    .sortedWith(compareBy({ it.y }, { it.x }))
                assertEquals(t.cells(r.cw()), mapped, "$t $r -> ${r.cw()}")
            }
        }
    }
}
