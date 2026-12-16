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
    fun tSpawnStopsOnCellUnderItsRightArm() {
        // Single filled cell at (5, 0). The T's right arm is local (2, 1), so at x = 3 it sits
        // at column 5. The piece's bottom row can reach y = 1, so it stops at y = 0.
        val board = Board.fromText(".....#....")
        val piece = ActivePiece(PieceType.T, Rotation.SPAWN, 3, 10)
        assertEquals(10, board.dropDistance(piece))
        assertEquals(ActivePiece(PieceType.T, Rotation.SPAWN, 3, 0), board.ghostOf(piece))
    }

    @Test
    fun sSpawnLandsWithItsLowCellOnObstacle() {
        // One filled cell at (3, 5). The S's low cell (local (0, 1)) sits at column 3, so the
        // piece stops with that cell at y = 6, meaning y = 5 for the piece.
        val board = Board.fromText(
            "...#......\n..........\n..........\n..........\n..........\n..........",
        )
        val piece = ActivePiece(PieceType.S, Rotation.SPAWN, 3, 20)
        assertEquals(15, board.dropDistance(piece))
        assertEquals(ActivePiece(PieceType.S, Rotation.SPAWN, 3, 5), board.ghostOf(piece))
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
