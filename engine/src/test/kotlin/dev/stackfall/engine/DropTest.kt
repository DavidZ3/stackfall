package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DropTest {

    @Test
    fun iSpawnOnEmptyBoardDropsNineteenRows() {
        val piece = ActivePiece(PieceType.I, Rotation.SPAWN, 3, 17)
        assertEquals(19, Board.empty().dropDistance(piece))
    }

    @Test
    fun iSpawnGhostSitsOnFloor() {
        val piece = ActivePiece(PieceType.I, Rotation.SPAWN, 3, 17)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, -2), Board.empty().ghostOf(piece))
    }

    @Test
    fun oSpawnStopsOnTopOfFilledCell() {
        val board = Board.fromText("....##....")
        val piece = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 18)
        assertEquals(17, board.dropDistance(piece))
        assertEquals(ActivePiece(PieceType.O, Rotation.SPAWN, 4, 1), board.ghostOf(piece))
    }

    @Test
    fun pieceRestingOnFloorHasZeroDistanceAndGhostEqualsPiece() {
        val piece = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 0)
        assertEquals(0, Board.empty().dropDistance(piece))
        assertEquals(piece, Board.empty().ghostOf(piece))
    }

    @Test
    fun pieceThatDoesNotFitThrows() {
        val piece = ActivePiece(PieceType.O, Rotation.SPAWN, 4, -2)
        assertFailsWith<IllegalArgumentException> { Board.empty().dropDistance(piece) }
        assertFailsWith<IllegalArgumentException> { Board.empty().ghostOf(piece) }
    }
}
