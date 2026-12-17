package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RotatorTest {

    private val boardK = Board.fromText(
        """
        ..........
        ###.......
        #.........
        #..#######
        #...######
        """.trimIndent(),
    )

    @Test
    fun r1TSpawnRotatesClockwiseWithoutKick() {
        val result = Rotator.rotate(Board.empty(), ActivePiece(PieceType.T, Rotation.SPAWN, 3, 17), clockwise = true)
        assertEquals(ActivePiece(PieceType.T, Rotation.RIGHT, 3, 17), result)
    }

    @Test
    fun r2ILeftKicksOneRightToSpawn() {
        val result = Rotator.rotate(Board.empty(), ActivePiece(PieceType.I, Rotation.LEFT, -1, 5), clockwise = true)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 0, 5), result)
    }

    @Test
    fun r3TLeftKicksOneLeftOffRightWall() {
        val result = Rotator.rotate(Board.empty(), ActivePiece(PieceType.T, Rotation.LEFT, 8, 5), clockwise = true)
        assertEquals(ActivePiece(PieceType.T, Rotation.SPAWN, 7, 5), result)
    }

    @Test
    fun r4TSpawnKicksOffFloorWithTest2() {
        val result = Rotator.rotate(Board.empty(), ActivePiece(PieceType.T, Rotation.SPAWN, 3, -1), clockwise = true)
        assertEquals(ActivePiece(PieceType.T, Rotation.RIGHT, 2, 0), result)
    }

    @Test
    fun r5TSpawnInTightSlotReturnsNullBothWays() {
        val piece = ActivePiece(PieceType.T, Rotation.SPAWN, 3, -1)
        val filled = (0..5).flatMap { y -> (0..9).map { x -> Cell(x, y) } } - piece.cells().toSet()
        val cells = List(Board.WIDTH * Board.HEIGHT) { i ->
            if (Cell(i % Board.WIDTH, i / Board.WIDTH) in filled) PieceType.I else null
        }
        val board = Board.fromCells(cells)
        assertNull(Rotator.rotate(board, piece, clockwise = true))
        assertNull(Rotator.rotate(board, piece, clockwise = false))
    }

    @Test
    fun r6ZRightKicksUpAndRightAgainstBoardK() {
        val result = Rotator.rotate(boardK, ActivePiece(PieceType.Z, Rotation.RIGHT, 1, 1), clockwise = true)
        assertEquals(ActivePiece(PieceType.Z, Rotation.REVERSE, 2, 3), result)
    }

    @Test
    fun r7JLeftKicksUpAgainstBoardK() {
        val result = Rotator.rotate(boardK, ActivePiece(PieceType.J, Rotation.LEFT, 2, 2), clockwise = true)
        assertEquals(ActivePiece(PieceType.J, Rotation.SPAWN, 2, 4), result)
    }

    @Test
    fun r8OPieceNeverRotates() {
        val result = Rotator.rotate(Board.empty(), ActivePiece(PieceType.O, Rotation.SPAWN, 4, 18), clockwise = true)
        assertNull(result)
    }

    @Test
    fun rotateWithKickReportsTheKickTestIndexOfEachReferenceScenario() {
        val empty = Board.empty()
        assertEquals(
            ActivePiece(PieceType.T, Rotation.RIGHT, 3, 17) to 0,
            Rotator.rotateWithKick(empty, ActivePiece(PieceType.T, Rotation.SPAWN, 3, 17), clockwise = true),
        )
        assertEquals(
            ActivePiece(PieceType.I, Rotation.SPAWN, 0, 5) to 1,
            Rotator.rotateWithKick(empty, ActivePiece(PieceType.I, Rotation.LEFT, -1, 5), clockwise = true),
        )
        assertEquals(
            ActivePiece(PieceType.T, Rotation.SPAWN, 7, 5) to 1,
            Rotator.rotateWithKick(empty, ActivePiece(PieceType.T, Rotation.LEFT, 8, 5), clockwise = true),
        )
        assertEquals(
            ActivePiece(PieceType.T, Rotation.RIGHT, 2, 0) to 2,
            Rotator.rotateWithKick(empty, ActivePiece(PieceType.T, Rotation.SPAWN, 3, -1), clockwise = true),
        )
        assertEquals(
            ActivePiece(PieceType.J, Rotation.SPAWN, 2, 4) to 3,
            Rotator.rotateWithKick(boardK, ActivePiece(PieceType.J, Rotation.LEFT, 2, 2), clockwise = true),
        )
        assertEquals(
            ActivePiece(PieceType.Z, Rotation.REVERSE, 2, 3) to 4,
            Rotator.rotateWithKick(boardK, ActivePiece(PieceType.Z, Rotation.RIGHT, 1, 1), clockwise = true),
        )
    }

    @Test
    fun rotateWithKickReturnsNullForOAndForBlockedRotations() {
        assertNull(Rotator.rotateWithKick(Board.empty(), ActivePiece(PieceType.O, Rotation.SPAWN, 4, 18), true))
        val piece = ActivePiece(PieceType.T, Rotation.SPAWN, 3, -1)
        val filled = (0..5).flatMap { y -> (0..9).map { x -> Cell(x, y) } } - piece.cells().toSet()
        val board = Board.fromCells(
            List(Board.WIDTH * Board.HEIGHT) { i ->
                if (Cell(i % Board.WIDTH, i / Board.WIDTH) in filled) PieceType.I else null
            },
        )
        assertNull(Rotator.rotateWithKick(board, piece, clockwise = true))
    }

    @Test
    fun rotateReturnsThePieceOfRotateWithKick() {
        val piece = ActivePiece(PieceType.Z, Rotation.RIGHT, 1, 1)
        assertEquals(
            Rotator.rotateWithKick(boardK, piece, clockwise = true)?.first,
            Rotator.rotate(boardK, piece, clockwise = true),
        )
    }

    @Test
    fun everyOneStepTransitionExistsInBothTables() {
        for (from in Rotation.entries) {
            for (to in listOf(from.cw(), from.ccw())) {
                assertTrue(Rotator.kicksJlstz.containsKey(from to to), "JLSTZ missing $from -> $to")
                assertTrue(Rotator.kicksI.containsKey(from to to), "I missing $from -> $to")
            }
        }
    }

    @Test
    fun everyKickListHasFiveEntriesStartingAtOrigin() {
        for (table in listOf(Rotator.kicksJlstz, Rotator.kicksI)) {
            for ((pair, offsets) in table) {
                assertEquals(5, offsets.size, "wrong length for $pair")
                assertEquals(Cell(0, 0), offsets.first(), "first offset for $pair must be (0,0)")
            }
        }
    }

    @Test
    fun jlstzKickTableMatchesSectionNine() {
        val expected = mapOf(
            (Rotation.SPAWN to Rotation.RIGHT) to listOf(Cell(0, 0), Cell(-1, 0), Cell(-1, 1), Cell(0, -2), Cell(-1, -2)),
            (Rotation.RIGHT to Rotation.SPAWN) to listOf(Cell(0, 0), Cell(1, 0), Cell(1, -1), Cell(0, 2), Cell(1, 2)),
            (Rotation.RIGHT to Rotation.REVERSE) to listOf(Cell(0, 0), Cell(1, 0), Cell(1, -1), Cell(0, 2), Cell(1, 2)),
            (Rotation.REVERSE to Rotation.RIGHT) to listOf(Cell(0, 0), Cell(-1, 0), Cell(-1, 1), Cell(0, -2), Cell(-1, -2)),
            (Rotation.REVERSE to Rotation.LEFT) to listOf(Cell(0, 0), Cell(1, 0), Cell(1, 1), Cell(0, -2), Cell(1, -2)),
            (Rotation.LEFT to Rotation.REVERSE) to listOf(Cell(0, 0), Cell(-1, 0), Cell(-1, -1), Cell(0, 2), Cell(-1, 2)),
            (Rotation.LEFT to Rotation.SPAWN) to listOf(Cell(0, 0), Cell(-1, 0), Cell(-1, -1), Cell(0, 2), Cell(-1, 2)),
            (Rotation.SPAWN to Rotation.LEFT) to listOf(Cell(0, 0), Cell(1, 0), Cell(1, 1), Cell(0, -2), Cell(1, -2)),
        )
        assertEquals(expected, Rotator.kicksJlstz)
    }

    @Test
    fun iKickTableMatchesSectionNine() {
        val expected = mapOf(
            (Rotation.SPAWN to Rotation.RIGHT) to listOf(Cell(0, 0), Cell(-2, 0), Cell(1, 0), Cell(-2, -1), Cell(1, 2)),
            (Rotation.RIGHT to Rotation.SPAWN) to listOf(Cell(0, 0), Cell(2, 0), Cell(-1, 0), Cell(2, 1), Cell(-1, -2)),
            (Rotation.RIGHT to Rotation.REVERSE) to listOf(Cell(0, 0), Cell(-1, 0), Cell(2, 0), Cell(-1, 2), Cell(2, -1)),
            (Rotation.REVERSE to Rotation.RIGHT) to listOf(Cell(0, 0), Cell(1, 0), Cell(-2, 0), Cell(1, -2), Cell(-2, 1)),
            (Rotation.REVERSE to Rotation.LEFT) to listOf(Cell(0, 0), Cell(2, 0), Cell(-1, 0), Cell(2, 1), Cell(-1, -2)),
            (Rotation.LEFT to Rotation.REVERSE) to listOf(Cell(0, 0), Cell(-2, 0), Cell(1, 0), Cell(-2, -1), Cell(1, 2)),
            (Rotation.LEFT to Rotation.SPAWN) to listOf(Cell(0, 0), Cell(1, 0), Cell(-2, 0), Cell(1, -2), Cell(-2, 1)),
            (Rotation.SPAWN to Rotation.LEFT) to listOf(Cell(0, 0), Cell(-1, 0), Cell(2, 0), Cell(-1, 2), Cell(2, -1)),
        )
        assertEquals(expected, Rotator.kicksI)
    }

    @Test
    fun tSpawnRotatesCounterClockwiseWithoutKick() {
        val result = Rotator.rotate(Board.empty(), ActivePiece(PieceType.T, Rotation.SPAWN, 3, 17), clockwise = false)
        assertEquals(ActivePiece(PieceType.T, Rotation.LEFT, 3, 17), result)
    }

    @Test
    fun jSpawnRotatesCounterClockwiseWithoutKick() {
        val result = Rotator.rotate(Board.empty(), ActivePiece(PieceType.J, Rotation.SPAWN, 3, 17), clockwise = false)
        assertEquals(ActivePiece(PieceType.J, Rotation.LEFT, 3, 17), result)
    }

    @Test
    fun tRightKicksRightOffLeftWallCounterClockwise() {
        val result = Rotator.rotate(Board.empty(), ActivePiece(PieceType.T, Rotation.RIGHT, -1, 5), clockwise = false)
        assertEquals(ActivePiece(PieceType.T, Rotation.SPAWN, 0, 5), result)
    }

    @Test
    fun sLeftKicksLeftOffRightWallCounterClockwise() {
        val result = Rotator.rotate(Board.empty(), ActivePiece(PieceType.S, Rotation.LEFT, 8, 5), clockwise = false)
        assertEquals(ActivePiece(PieceType.S, Rotation.REVERSE, 7, 5), result)
    }

    @Test
    fun iRightRotatesCounterClockwiseWithoutKick() {
        val result = Rotator.rotate(Board.empty(), ActivePiece(PieceType.I, Rotation.RIGHT, 3, 10), clockwise = false)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 10), result)
    }

    @Test
    fun iSpawnKicksOffFloorCounterClockwiseWithTest3() {
        val result = Rotator.rotate(Board.empty(), ActivePiece(PieceType.I, Rotation.SPAWN, 3, -2), clockwise = false)
        assertEquals(ActivePiece(PieceType.I, Rotation.LEFT, 2, 0), result)
    }
}
