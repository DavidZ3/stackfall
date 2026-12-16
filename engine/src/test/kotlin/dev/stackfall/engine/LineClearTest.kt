package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LineClearTest {

    @Test
    fun emptyBoardHasNoFullRows() {
        assertTrue(Board.empty().fullRows().isEmpty())
    }

    @Test
    fun fullRowsReportsFullRowsAscending() {
        val board = Board.fromText(
            """
            ..T.......
            ##########
            #.#.......
            ##########
            """.trimIndent(),
        )
        assertEquals(listOf(0, 2), board.fullRows())
    }

    @Test
    fun clearRowsRemovesRowsAndShiftsRemainingRowsDown() {
        val board = Board.fromText(
            """
            ..T.......
            ##########
            #.#.......
            ##########
            """.trimIndent(),
        )
        val cleared = board.clearRows(listOf(0, 2))
        assertEquals(
            """
            ..........
            ..........
            ..#.......
            #.#.......
            """.trimIndent(),
            cleared.toText(rows = 4, shapeOnly = true),
        )
        assertEquals(PieceType.T, cleared[2, 1])
    }

    @Test
    fun clearingFourRowsMovesCellAboveThemToFloor() {
        val board = Board.fromText(
            """
            #.........
            ##########
            ##########
            ##########
            ##########
            """.trimIndent(),
        )
        val cleared = board.clearRows(listOf(0, 1, 2, 3))
        assertEquals(
            """
            ..........
            ..........
            ..........
            ..........
            #.........
            """.trimIndent(),
            cleared.toText(rows = 5, shapeOnly = true),
        )
    }

    @Test
    fun fullRowInHiddenBufferIsReportedAndCleared() {
        val cells = MutableList<PieceType?>(Board.WIDTH * Board.HEIGHT) { null }
        for (x in 0 until Board.WIDTH) cells[25 * Board.WIDTH + x] = PieceType.O
        cells[24 * Board.WIDTH + 3] = PieceType.T
        val board = Board.fromCells(cells)

        assertEquals(listOf(25), board.fullRows())
        val cleared = board.clearRows(board.fullRows())
        assertEquals(PieceType.T, cleared[3, 24])
        assertTrue(cleared.fullRows().isEmpty())
    }

    @Test
    fun clearRowsWithEmptyListReturnsEqualBoard() {
        val board = Board.fromText(
            """
            ..T.......
            ##########
            #.#.......
            ##########
            """.trimIndent(),
        )
        assertEquals(board, board.clearRows(emptyList()))
    }

    @Test
    fun fullRowsNotListedAreNotRemoved() {
        val board = Board.fromText(
            """
            ##########
            ##########
            """.trimIndent(),
        )
        assertEquals(Board.fromText("##########"), board.clearRows(listOf(1)))
    }
}
