package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class TSpinTest {

    /** Corner names from ENGINE.md section 16 as offsets from the piece position (x, y). */
    private val cornerOffsets = mapOf('A' to Cell(0, 2), 'B' to Cell(2, 2), 'C' to Cell(0, 0), 'D' to Cell(2, 0))

    /** Front corners per rotation, written out from the issue's rules (not derived from the piece shape). */
    private val frontCorners = mapOf(
        Rotation.SPAWN to "AB",
        Rotation.RIGHT to "BD",
        Rotation.REVERSE to "CD",
        Rotation.LEFT to "AC",
    )

    private fun boardWith(cells: Collection<Cell>): Board = Board.fromCells(
        List(Board.WIDTH * Board.HEIGHT) { i -> if (Cell(i % Board.WIDTH, i / Board.WIDTH) in cells) PieceType.I else null },
    )

    /** A board with exactly the named corners of [piece] filled. */
    private fun boardWithCorners(piece: ActivePiece, names: String): Board =
        boardWith(names.map { cornerOffsets.getValue(it) }.map { Cell(piece.x + it.x, piece.y + it.y) })

    private fun t(rotation: Rotation, x: Int = 3, y: Int = 3) = ActivePiece(PieceType.T, rotation, x, y)

    private fun detect(board: Board, piece: ActivePiece, rotated: Boolean = true, kick: Int = 0) =
        TSpinDetector.detect(board, piece, rotated, kick)

    private fun subsets(): List<String> = (0 until 16).map { mask ->
        "ABCD".filterIndexed { i, _ -> mask and (1 shl i) != 0 }
    }

    @Test
    fun everyCornerSubsetOfEveryRotationClassifiesPerTheRules() {
        for (rotation in Rotation.entries) {
            val piece = t(rotation)
            val front = frontCorners.getValue(rotation)
            for (names in subsets()) {
                val expected = when {
                    names.length < 3 -> TSpinKind.NONE
                    front.all { it in names } -> TSpinKind.FULL
                    else -> TSpinKind.MINI
                }
                assertEquals(expected, detect(boardWithCorners(piece, names), piece), "$rotation corners '$names'")
            }
        }
    }

    @Test
    fun kickTestFourUpgradesEveryThreeCornerCaseToFullButNeverCreatesATSpin() {
        for (rotation in Rotation.entries) {
            val piece = t(rotation)
            for (names in subsets()) {
                val expected = if (names.length >= 3) TSpinKind.FULL else TSpinKind.NONE
                assertEquals(
                    expected,
                    detect(boardWithCorners(piece, names), piece, kick = 4),
                    "$rotation corners '$names' with kick 4",
                )
            }
        }
    }

    @Test
    fun kickTestsZeroToThreeDoNotUpgradeAMini() {
        for (rotation in Rotation.entries) {
            val piece = t(rotation)
            val front = frontCorners.getValue(rotation)
            val oneFrontAndBothBack = "ABCD".filter { it !in front } + front.first()
            for (kick in 0..3) {
                assertEquals(
                    TSpinKind.MINI,
                    detect(boardWithCorners(piece, oneFrontAndBothBack), piece, kick = kick),
                    "$rotation kick $kick",
                )
            }
        }
    }

    @Test
    fun spawnWithBothFrontCornersAndOneBackCornerIsFull() {
        val piece = t(Rotation.SPAWN)
        assertEquals(TSpinKind.FULL, detect(boardWithCorners(piece, "ABC"), piece))
    }

    @Test
    fun rightWithBothBackCornersAndOneFrontCornerIsMini() {
        val piece = t(Rotation.RIGHT)
        assertEquals(TSpinKind.MINI, detect(boardWithCorners(piece, "ACB"), piece))
    }

    @Test
    fun reverseWithFrontCornersCAndDAndAIsFull() {
        val piece = t(Rotation.REVERSE)
        assertEquals(TSpinKind.FULL, detect(boardWithCorners(piece, "CDA"), piece))
    }

    @Test
    fun leftWithFrontCornersAAndCAndDIsFull() {
        val piece = t(Rotation.LEFT)
        assertEquals(TSpinKind.FULL, detect(boardWithCorners(piece, "ACD"), piece))
    }

    @Test
    fun nothingLockedWithoutARotationIsEverATSpin() {
        for (rotation in Rotation.entries) {
            val piece = t(rotation)
            assertEquals(TSpinKind.NONE, detect(boardWithCorners(piece, "ABCD"), piece, rotated = false), "$rotation")
            assertEquals(TSpinKind.NONE, detect(boardWithCorners(piece, "ABCD"), piece, rotated = false, kick = 4), "$rotation")
        }
    }

    @Test
    fun onlyTPiecesAreEverATSpin() {
        for (type in PieceType.entries.filter { it != PieceType.T }) {
            val piece = ActivePiece(type, Rotation.SPAWN, 3, 3)
            assertEquals(TSpinKind.NONE, detect(boardWithCorners(piece, "ABCD"), piece), "$type")
            assertEquals(TSpinKind.NONE, detect(boardWithCorners(piece, "ABCD"), piece, kick = 4), "$type")
        }
    }

    @Test
    fun theFloorCountsAsFilledCorners() {
        val onFloor = t(Rotation.SPAWN, x = 3, y = -1)
        assertEquals(TSpinKind.MINI, detect(boardWithCorners(onFloor, "A"), onFloor))
        assertEquals(TSpinKind.FULL, detect(boardWithCorners(onFloor, "AB"), onFloor))
        assertEquals(TSpinKind.NONE, detect(Board.empty(), onFloor))
    }

    @Test
    fun theLeftWallCountsAsFilledCorners() {
        val atWall = t(Rotation.RIGHT, x = -1, y = 3)
        assertEquals(TSpinKind.NONE, detect(Board.empty(), atWall))
        assertEquals(TSpinKind.MINI, detect(boardWithCorners(atWall, "D"), atWall))
        assertEquals(TSpinKind.FULL, detect(boardWithCorners(atWall, "BD"), atWall))
    }

    @Test
    fun theRightWallCountsAsFilledCorners() {
        val atWall = t(Rotation.LEFT, x = 8, y = 3)
        assertEquals(TSpinKind.NONE, detect(Board.empty(), atWall))
        assertEquals(TSpinKind.MINI, detect(boardWithCorners(atWall, "A"), atWall))
        assertEquals(TSpinKind.FULL, detect(boardWithCorners(atWall, "AC"), atWall))
    }

    @Test
    fun theTPiecesOwnCellsAreNeverCorners() {
        for (rotation in Rotation.entries) {
            val piece = t(rotation)
            val cornerCells = cornerOffsets.values.map { Cell(piece.x + it.x, piece.y + it.y) }
            assertEquals(emptyList(), piece.cells().filter { it in cornerCells }, "$rotation")
        }
    }
}
