package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CollisionTest {

    @Test
    fun tSpawnFitsOnEmptyBoard() {
        assertTrue(Board.empty().canPlace(ActivePiece(PieceType.T, Rotation.SPAWN, 3, 17)))
    }

    @Test
    fun pieceOutsideLeftWallDoesNotFit() {
        assertFalse(Board.empty().canPlace(ActivePiece(PieceType.I, Rotation.SPAWN, -1, 5)))
    }

    @Test
    fun pieceOutsideRightWallDoesNotFit() {
        assertFalse(Board.empty().canPlace(ActivePiece(PieceType.I, Rotation.SPAWN, 7, 5)))
    }

    @Test
    fun pieceBelowFloorDoesNotFit() {
        assertFalse(Board.empty().canPlace(ActivePiece(PieceType.T, Rotation.SPAWN, 3, -2)))
    }

    @Test
    fun pieceAboveCeilingDoesNotFit() {
        assertFalse(Board.empty().canPlace(ActivePiece(PieceType.I, Rotation.SPAWN, 0, 38)))
    }

    @Test
    fun pieceOverlappingFilledCellDoesNotFit() {
        val board = Board.fromText("....#.....")
        assertFalse(board.canPlace(ActivePiece(PieceType.O, Rotation.SPAWN, 4, 0)))
    }

    @Test
    fun pieceBesideFilledCellFits() {
        val board = Board.fromText("....#.....")
        assertTrue(board.canPlace(ActivePiece(PieceType.O, Rotation.SPAWN, 5, 0)))
    }

    @Test
    fun pieceOnFloorIsGrounded() {
        assertTrue(Board.empty().isGrounded(ActivePiece(PieceType.O, Rotation.SPAWN, 4, 0)))
    }

    @Test
    fun pieceInMidAirIsNotGrounded() {
        assertFalse(Board.empty().isGrounded(ActivePiece(PieceType.O, Rotation.SPAWN, 4, 5)))
    }

    @Test
    fun pieceRestingOnFilledCellIsGrounded() {
        val board = Board.fromText("....##....")
        assertTrue(board.isGrounded(ActivePiece(PieceType.O, Rotation.SPAWN, 4, 1)))
    }
}
