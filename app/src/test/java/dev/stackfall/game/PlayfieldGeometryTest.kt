package dev.stackfall.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import dev.stackfall.engine.ActivePiece
import dev.stackfall.engine.Board
import dev.stackfall.engine.GameSnapshot
import dev.stackfall.engine.GameStatus
import dev.stackfall.engine.PieceType
import dev.stackfall.engine.Rotation
import dev.stackfall.ui.theme.DuskPalette
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit tests for the drawing rules behind [Playfield] and [BlockPainter]. Expected values come
 * from APP.md section 4 and the issue, with a cell size of 10 px unless a test says otherwise.
 */
class PlayfieldGeometryTest {

    @Test
    fun bottomLeftCellSitsAtTheBottomOfTheWell() {
        assertEquals(Offset(0f, 190f), cellOrigin(0, 0, 10f))
    }

    @Test
    fun topRightVisibleCellSitsAtTheTopOfTheWell() {
        assertEquals(Offset(90f, 0f), cellOrigin(9, 19, 10f))
    }

    @Test
    fun originScalesWithCellSize() {
        assertEquals(Offset(128f, 288f), cellOrigin(4, 10, 32f))
    }

    @Test
    fun lockedCellIsDrawnAtItsScreenPositionInItsPieceColor() {
        val board = Board.fromText("...T......")
        assertEquals(
            listOf(CellDraw(Offset(30f, 190f), DuskPalette.pieces.getValue(PieceType.T))),
            visibleCells(snapshot(board), 10f, DuskPalette, showGhost = true),
        )
    }

    @Test
    fun lockedCellsAboveTheVisibleRowsAreNotDrawn() {
        // 26 rows: row index r is y = 25 - r. Locked I at y = 25, 20 (hidden) and at y = 19 (visible).
        val rows = List(26) { r -> if (r == 0 || r == 5 || r == 6) "I........." else ".........." }
        val board = Board.fromText(rows.joinToString("\n"))
        assertEquals(
            listOf(CellDraw(Offset(0f, 0f), DuskPalette.pieces.getValue(PieceType.I))),
            visibleCells(snapshot(board), 10f, DuskPalette, showGhost = true),
        )
    }

    @Test
    fun activePieceDrawsOnlyCellsInVisibleRows() {
        // Vertical I at x = 0 with cells (2, 17), (2, 18), (2, 19), (2, 20). Row 20 is hidden.
        val active = ActivePiece(PieceType.I, Rotation.RIGHT, 0, 17)
        val i = DuskPalette.pieces.getValue(PieceType.I)
        assertEquals(
            listOf(
                CellDraw(Offset(20f, 20f), i),
                CellDraw(Offset(20f, 10f), i),
                CellDraw(Offset(20f, 0f), i),
            ),
            visibleCells(snapshot(Board.empty(), active), 10f, DuskPalette, showGhost = true),
        )
    }

    @Test
    fun activeOPieceDrawsItsFourCellsAtKnownPositions() {
        // O at x = 4, y = 10 covers (4, 10), (5, 10), (4, 11), (5, 11).
        val active = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 10)
        val o = DuskPalette.pieces.getValue(PieceType.O)
        assertEquals(
            listOf(
                CellDraw(Offset(40f, 90f), o),
                CellDraw(Offset(50f, 90f), o),
                CellDraw(Offset(40f, 80f), o),
                CellDraw(Offset(50f, 80f), o),
            ),
            visibleCells(snapshot(Board.empty(), active), 10f, DuskPalette, showGhost = true),
        )
    }

    @Test
    fun noActivePieceDrawsOnlyLockedCells() {
        assertEquals(emptyList<CellDraw>(), visibleCells(snapshot(Board.empty()), 10f, DuskPalette, showGhost = true))
    }

    @Test
    fun lockedPiecesOfDifferentTypesGetTheirOwnColors() {
        val board = Board.fromText("T........L")
        assertEquals(
            listOf(
                CellDraw(Offset(0f, 190f), DuskPalette.pieces.getValue(PieceType.T)),
                CellDraw(Offset(90f, 190f), DuskPalette.pieces.getValue(PieceType.L)),
            ),
            visibleCells(snapshot(board), 10f, DuskPalette, showGhost = true),
        )
    }

    @Test
    fun ghostCellsAreDrawnAtTheGhostPositionInTheActivePieceColor() {
        // O falls at x = 4, y = 10 and would land at y = 0.
        val active = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 10)
        val ghost = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 0)
        val o = DuskPalette.pieces.getValue(PieceType.O)
        assertEquals(
            listOf(
                CellDraw(Offset(40f, 190f), o, ghost = true),
                CellDraw(Offset(50f, 190f), o, ghost = true),
                CellDraw(Offset(40f, 180f), o, ghost = true),
                CellDraw(Offset(50f, 180f), o, ghost = true),
            ),
            ghostCells(snapshot(Board.empty(), active, ghost), showGhost = true, 10f, DuskPalette),
        )
    }

    @Test
    fun ghostCellsAboveTheVisibleRowsAreNotDrawn() {
        // Ghost I at x = 0, y = 17 (vertical, cells at y = 17..20). Row 20 is hidden.
        val active = ActivePiece(PieceType.I, Rotation.RIGHT, 0, 0)
        val ghost = ActivePiece(PieceType.I, Rotation.RIGHT, 0, 17)
        val i = DuskPalette.pieces.getValue(PieceType.I)
        assertEquals(
            listOf(
                CellDraw(Offset(20f, 20f), i, ghost = true),
                CellDraw(Offset(20f, 10f), i, ghost = true),
                CellDraw(Offset(20f, 0f), i, ghost = true),
            ),
            ghostCells(snapshot(Board.empty(), active, ghost), showGhost = true, 10f, DuskPalette),
        )
    }

    @Test
    fun noGhostCellsWhenShowGhostIsFalse() {
        val active = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 10)
        val ghost = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 0)
        assertEquals(
            emptyList<CellDraw>(),
            ghostCells(snapshot(Board.empty(), active, ghost), showGhost = false, 10f, DuskPalette),
        )
    }

    @Test
    fun noGhostCellsWhenThereIsNoActivePiece() {
        val ghost = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 0)
        assertEquals(
            emptyList<CellDraw>(),
            ghostCells(snapshot(Board.empty(), null, ghost), showGhost = true, 10f, DuskPalette),
        )
    }

    @Test
    fun ghostCellsCoveredByTheActivePieceAreSkipped() {
        // Ghost O at (4, 0) rests under active O at (4, 1); they share (4, 1) and (5, 1).
        val active = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 1)
        val ghost = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 0)
        val o = DuskPalette.pieces.getValue(PieceType.O)
        assertEquals(
            listOf(
                CellDraw(Offset(40f, 190f), o, ghost = true),
                CellDraw(Offset(50f, 190f), o, ghost = true),
            ),
            ghostCells(snapshot(Board.empty(), active, ghost), showGhost = true, 10f, DuskPalette),
        )
    }

    @Test
    fun noGhostCellsWhenTheGhostCoincidesWithTheActivePiece() {
        val piece = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 0)
        assertEquals(
            emptyList<CellDraw>(),
            ghostCells(snapshot(Board.empty(), piece, piece), showGhost = true, 10f, DuskPalette),
        )
    }

    @Test
    fun ghostIsDrawnAfterLockedCellsAndBeforeTheActivePiece() {
        val board = Board.fromText("T.........")
        val active = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 10)
        val ghost = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 0)
        val o = DuskPalette.pieces.getValue(PieceType.O)
        assertEquals(
            listOf(
                CellDraw(Offset(0f, 190f), DuskPalette.pieces.getValue(PieceType.T)),
                CellDraw(Offset(40f, 190f), o, ghost = true),
                CellDraw(Offset(50f, 190f), o, ghost = true),
                CellDraw(Offset(40f, 180f), o, ghost = true),
                CellDraw(Offset(50f, 180f), o, ghost = true),
                CellDraw(Offset(40f, 90f), o),
                CellDraw(Offset(50f, 90f), o),
                CellDraw(Offset(40f, 80f), o),
                CellDraw(Offset(50f, 80f), o),
            ),
            visibleCells(snapshot(board, active, ghost), 10f, DuskPalette, showGhost = true),
        )
    }

    @Test
    fun visibleCellsOmitsTheGhostWhenShowGhostIsFalse() {
        val active = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 10)
        val ghost = ActivePiece(PieceType.O, Rotation.SPAWN, 4, 0)
        val o = DuskPalette.pieces.getValue(PieceType.O)
        assertEquals(
            listOf(
                CellDraw(Offset(40f, 90f), o),
                CellDraw(Offset(50f, 90f), o),
                CellDraw(Offset(40f, 80f), o),
                CellDraw(Offset(50f, 80f), o),
            ),
            visibleCells(snapshot(Board.empty(), active, ghost), 10f, DuskPalette, showGhost = false),
        )
    }

    @Test
    fun blockBodyIsInsetSixPercentOfTheCell() {
        assertRect(Rect(6f, 6f, 94f, 94f), blockRect(0f, 0f, 100f))
    }

    @Test
    fun blockBodyIsOffsetByTheCellOrigin() {
        assertRect(Rect(106f, 206f, 194f, 294f), blockRect(100f, 200f, 100f))
    }

    @Test
    fun highlightCoversTheTop35PercentOfTheBody() {
        // Body is 88 px tall, so the band is 0.35 * 88 = 30.8 px from the body top (6 px).
        assertRect(Rect(6f, 6f, 94f, 36.8f), highlightRect(0f, 0f, 100f))
    }

    @Test
    fun ghostStrokeIsEightPercentOfTheCell() {
        assertEquals(8f, ghostStrokeWidth(100f), TOLERANCE)
    }

    @Test
    fun blockConstantsMatchTheSpec() {
        assertEquals(0.06f, BLOCK_INSET, 0f)
        assertEquals(0.18f, BLOCK_CORNER, 0f)
        assertEquals(0.35f, HIGHLIGHT_HEIGHT, 0f)
        assertEquals(0.18f, HIGHLIGHT_ALPHA, 0f)
        assertEquals(0.08f, GHOST_STROKE, 0f)
        assertEquals(0.5f, GHOST_ALPHA, 0f)
    }

    private fun snapshot(board: Board, active: ActivePiece? = null, ghost: ActivePiece? = null) = GameSnapshot(
        status = GameStatus.PLAYING,
        board = board,
        active = active,
        ghost = ghost,
        hold = null,
        holdAvailable = true,
        next = emptyList(),
        score = 0L,
        level = 1,
        lines = 0,
        combo = 0,
        backToBack = false,
        elapsedMs = 0L,
    )

    private fun assertRect(expected: Rect, actual: Rect) {
        assertEquals(expected.left, actual.left, TOLERANCE)
        assertEquals(expected.top, actual.top, TOLERANCE)
        assertEquals(expected.right, actual.right, TOLERANCE)
        assertEquals(expected.bottom, actual.bottom, TOLERANCE)
    }

    private companion object {
        const val TOLERANCE = 1e-3f
    }
}
