package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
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
    fun rowsMissingOneCellAreNotFull() {
        val board = Board.fromText(
            """
            #########.
            .#########
            #####.####
            ##########
            """.trimIndent(),
        )
        assertEquals(listOf(0), board.fullRows())
        assertEquals(
            """
            ..........
            #########.
            .#########
            #####.####
            """.trimIndent(),
            board.clearRows(listOf(0)).toText(rows = 4, shapeOnly = true),
        )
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
    fun fullRowAtTopOfWellIsReportedAndCleared() {
        val cells = MutableList<PieceType?>(Board.WIDTH * Board.HEIGHT) { null }
        for (x in 0 until Board.WIDTH) cells[39 * Board.WIDTH + x] = PieceType.O
        val board = Board.fromCells(cells)

        assertEquals(listOf(39), board.fullRows())
        val cleared = board.clearRows(board.fullRows())
        assertTrue(cleared.fullRows().isEmpty())
        for (x in 0 until Board.WIDTH) assertNull(cleared[x, 39], "column $x")
    }

    @Test
    fun clearingLowRowMovesHighCellsDownByOne() {
        val cells = MutableList<PieceType?>(Board.WIDTH * Board.HEIGHT) { null }
        for (x in 0 until Board.WIDTH) cells[x] = PieceType.O
        cells[39 * Board.WIDTH] = PieceType.T
        cells[35 * Board.WIDTH + 4] = PieceType.S
        val board = Board.fromCells(cells)

        val cleared = board.clearRows(listOf(0))
        assertEquals(PieceType.T, cleared[0, 38])
        assertEquals(PieceType.S, cleared[4, 34])
        assertNull(cleared[0, 39])
        assertNull(cleared[4, 35])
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
