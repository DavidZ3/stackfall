package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardTest {

    private val sample = """
        ..........
        ..........
        OO.T......
        OOTTT.....
    """.trimIndent()

    @Test
    fun emptyBoardHasEveryCellFree() {
        val board = Board.empty()
        for (y in 0 until Board.HEIGHT) {
            for (x in 0 until Board.WIDTH) {
                assertTrue(board.isFree(x, y), "cell ($x, $y) should be free")
                assertNull(board[x, y])
            }
        }
    }

    @Test
    fun isInsideMatchesBoardBounds() {
        assertTrue(Board.empty().isInside(0, 0))
        assertTrue(Board.empty().isInside(9, 39))
        assertFalse(Board.empty().isInside(-1, 0))
        assertFalse(Board.empty().isInside(10, 0))
        assertFalse(Board.empty().isInside(0, -1))
        assertFalse(Board.empty().isInside(0, 40))
    }

    @Test
    fun getOutsideBoardThrows() {
        assertFailsWith<IndexOutOfBoundsException> { Board.empty()[10, 0] }
    }

    @Test
    fun getOutsideBoardThrowsOnEverySide() {
        // 429496730 * 10 wraps to 4 in Int arithmetic, so an x-only guard would read cells[4].
        val outside = listOf(-1 to 1, 0 to -1, 0 to 40, 9 to 40, 10 to 39, 0 to 429496730)
        for ((x, y) in outside) {
            assertFailsWith<IndexOutOfBoundsException>("get($x, $y)") { Board.empty()[x, y] }
            assertFalse(Board.empty().isFree(x, y), "isFree($x, $y) should be false")
        }
    }

    @Test
    fun isFreeOutsideBoardReturnsFalseWithoutThrowing() {
        assertFalse(Board.empty().isFree(10, 0))
    }

    @Test
    fun textRoundTripKeepsPicture() {
        assertEquals(sample, Board.fromText(sample).toText(rows = 4))
    }

    @Test
    fun textCellsMapToCoordinates() {
        val board = Board.fromText(sample)
        assertEquals(PieceType.O, board[0, 0])
        assertEquals(PieceType.T, board[3, 1])
        assertNull(board[5, 0])
    }

    @Test
    fun fewerLinesAreBottomAligned() {
        val board = Board.fromText("#.........")
        assertEquals(PieceType.I, board[0, 0])
        for (y in 0 until Board.HEIGHT) {
            for (x in 0 until Board.WIDTH) {
                if (x == 0 && y == 0) continue
                assertTrue(board.isFree(x, y), "cell ($x, $y) should be free")
            }
        }
    }

    @Test
    fun hashCharacterIsStoredAsIPiece() {
        val board = Board.fromText("#.........")
        assertEquals("I.........", board.toText(rows = 1))
        assertEquals("#.........", board.toText(rows = 1, shapeOnly = true))
    }

    @Test
    fun toTextWithoutArgumentsReturnsVisibleHeight() {
        assertEquals(Board.VISIBLE_HEIGHT, Board.empty().toText().lines().size)
    }

    @Test
    fun indentedInputAndBlankLinesAreAccepted() {
        val indented = """
            ..........

            OO.T......
            OOTTT.....
        """
        assertEquals(sample, Board.fromText(indented).toText(rows = 4))
    }

    @Test
    fun wrongLineLengthThrows() {
        assertFailsWith<IllegalArgumentException> { Board.fromText(".........") }
    }

    @Test
    fun elevenCharacterLineThrows() {
        assertFailsWith<IllegalArgumentException> { Board.fromText("...........") }
    }

    @Test
    fun unknownCharacterThrows() {
        assertFailsWith<IllegalArgumentException> { Board.fromText("x.........") }
    }

    @Test
    fun lowercasePieceLetterThrows() {
        assertFailsWith<IllegalArgumentException> { Board.fromText("t.........") }
        assertFailsWith<IllegalArgumentException> { Board.fromText("o.........") }
    }

    @Test
    fun everyPieceLetterParsesToItsType() {
        val board = Board.fromText("IOTSZJL...")
        val expected = listOf(
            PieceType.I, PieceType.O, PieceType.T, PieceType.S,
            PieceType.Z, PieceType.J, PieceType.L,
        )
        expected.forEachIndexed { x, type -> assertEquals(type, board[x, 0], "column $x") }
        for (x in 7 until Board.WIDTH) assertNull(board[x, 0], "column $x")
        assertEquals("IOTSZJL...", board.toText(rows = 1))
    }

    @Test
    fun moreThanFortyLinesThrows() {
        val text = List(41) { ".........." }.joinToString("\n")
        assertFailsWith<IllegalArgumentException> { Board.fromText(text) }
    }

    @Test
    fun lockAddsPieceCellsAndKeepsOriginal() {
        val original = Board.empty()
        val locked = original.lock(ActivePiece(PieceType.O, Rotation.SPAWN, 0, 0))
        assertEquals(
            Board.fromText("""
                OO........
                OO........
            """.trimIndent()),
            locked,
        )
        assertTrue(original.isFree(0, 0))
    }

    @Test
    fun lockOnOccupiedCellThrows() {
        val board = Board.fromText("O.........")
        assertFailsWith<IllegalArgumentException> {
            board.lock(ActivePiece(PieceType.O, Rotation.SPAWN, 0, 0))
        }
    }

    @Test
    fun lockOutsideBoardThrows() {
        assertFailsWith<IllegalArgumentException> {
            Board.empty().lock(ActivePiece(PieceType.O, Rotation.SPAWN, -1, 0))
        }
    }

    @Test
    fun boardsFromSameTextAreEqual() {
        val a = Board.fromText(sample)
        val b = Board.fromText(sample)
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
    }

    @Test
    fun boardsDifferingInOneHiddenBufferCellAreNotEqual() {
        val withCell = boardWith(Cell(0, 39) to PieceType.I)
        assertNotEquals(Board.empty(), withCell)
        assertNotEquals(withCell, Board.empty())
    }

    @Test
    fun boardsWithSameShapeButDifferentTypeAreNotEqual() {
        val oPiece = boardWith(Cell(0, 0) to PieceType.O)
        val tPiece = boardWith(Cell(0, 0) to PieceType.T)
        assertNotEquals(oPiece, tPiece)
    }

    @Test
    fun boardIsNotEqualToNullOrOtherValues() {
        val board = Board.fromText(sample)
        assertFalse(board.equals(null))
        assertFalse(board.equals(sample))
    }

    @Test
    fun boardsDifferingInOneCellHaveDifferentHashCodes() {
        // The hash is a sum of per-cell terms, so a single filled cell changes it. Enum hash
        // codes are identity-based, but a HotSpot identity hash is never 0, so this cannot collide.
        val empty = Board.empty()
        val withCell = boardWith(Cell(0, 39) to PieceType.I)
        assertNotEquals(empty.hashCode(), withCell.hashCode())
    }

    @Test
    fun toStringMatchesToText() {
        val board = Board.fromText(sample)
        assertEquals(board.toText(), board.toString())
    }

    @Test
    fun fromCellsRejectsWrongSize() {
        assertFailsWith<IllegalArgumentException> {
            Board.fromCells(List(Board.WIDTH * Board.HEIGHT - 1) { null })
        }
    }

    @Test
    fun fromCellsCopiesTheList() {
        val list = MutableList<PieceType?>(Board.WIDTH * Board.HEIGHT) { null }
        val board = Board.fromCells(list)
        list[0] = PieceType.L
        assertNull(board[0, 0])
    }

    private fun boardWith(vararg placed: Pair<Cell, PieceType>): Board {
        val cells = MutableList<PieceType?>(Board.WIDTH * Board.HEIGHT) { null }
        for ((cell, type) in placed) cells[cell.y * Board.WIDTH + cell.x] = type
        return Board.fromCells(cells)
    }
}
