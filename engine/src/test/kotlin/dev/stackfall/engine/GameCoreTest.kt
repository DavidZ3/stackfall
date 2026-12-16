package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameCoreTest {

    private fun newGame(board: Board = Board.empty()): Game = Game(GameConfig(seed = 42), board)

    @Test
    fun newGameIsReadyWithNothingSpawned() {
        val game = newGame()
        val snapshot = game.snapshot()
        assertEquals(GameStatus.READY, snapshot.status)
        assertNull(snapshot.active)
        assertEquals(5, snapshot.next.size)
    }

    @Test
    fun startSpawnsFirstPieceAndSetsPlaying() {
        val game = newGame()
        val result = game.start()
        assertEquals(GameStatus.PLAYING, game.snapshot().status)
        assertEquals(listOf<GameEvent>(GameEvent.Spawned(PieceType.I)), result.events)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 17), result.snapshot.active)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, -2), result.snapshot.ghost)
        assertEquals(
            listOf(PieceType.O, PieceType.J, PieceType.L, PieceType.Z, PieceType.S),
            result.snapshot.next,
        )
    }

    @Test
    fun startTwiceThrows() {
        val game = newGame()
        game.start()
        assertFailsWith<IllegalStateException> { game.start() }
    }

    @Test
    fun negativeDtThrows() {
        val game = newGame()
        game.start()
        assertFailsWith<IllegalArgumentException> { game.tick(-1) }
    }

    @Test
    fun oneSecondMovesPieceOneRow() {
        val game = newGame()
        game.start()
        val snapshot = game.tick(1000).snapshot
        assertEquals(16, snapshot.active?.y)
        assertEquals(1000L, snapshot.elapsedMs)
    }

    @Test
    fun singleTickEqualsOneMillisecondTicks() {
        val oneCall = newGame()
        oneCall.start()
        oneCall.tick(1000)

        val manyCalls = newGame()
        manyCalls.start()
        repeat(1000) { manyCalls.tick(1) }

        assertEquals(oneCall.snapshot(), manyCalls.snapshot())
    }

    @Test
    fun pieceLocksAfterGroundedLockDelay() {
        val game = newGame()
        game.start()
        val before = game.tick(19498)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, -2), before.snapshot.active)
        assertTrue(before.events.isEmpty())

        val locked = game.tick(1)
        assertEquals(
            listOf(
                GameEvent.PieceLocked(
                    PieceType.I,
                    listOf(Cell(3, 0), Cell(4, 0), Cell(5, 0), Cell(6, 0)),
                ),
                GameEvent.Spawned(PieceType.O),
            ),
            locked.events,
        )
        assertEquals(ActivePiece(PieceType.O, Rotation.SPAWN, 4, 18), locked.snapshot.active)
        assertEquals("...IIII...", game.snapshot().board.toText(1))
    }

    @Test
    fun naturalLineClearScoresAndEmptiesBoard() {
        val game = newGame(Board.fromText("###....###"))
        game.start()
        val result = game.tick(19499)
        assertEquals(
            listOf(
                GameEvent.PieceLocked(
                    PieceType.I,
                    listOf(Cell(3, 0), Cell(4, 0), Cell(5, 0), Cell(6, 0)),
                ),
                GameEvent.LinesCleared(rows = listOf(0), points = 100, combo = 0, backToBack = false),
                GameEvent.Spawned(PieceType.O),
            ),
            result.events,
        )
        val snapshot = game.snapshot()
        assertEquals(100L, snapshot.score)
        assertEquals(1, snapshot.lines)
        assertEquals(Board.empty(), snapshot.board)
    }

    @Test
    fun blockOutEndsGameAtStart() {
        val rows = List(20) { index -> if (index < 2) ".#########" else ".........." }
        val game = newGame(Board.fromText(rows.joinToString("\n")))
        val result = game.start()
        assertEquals(listOf<GameEvent>(GameEvent.GameOver(GameOverReason.BLOCK_OUT)), result.events)
        assertEquals(GameStatus.GAME_OVER, game.snapshot().status)
        assertNull(game.snapshot().active)
    }

    @Test
    fun pauseStopsTimeAndResumeContinues() {
        val game = newGame()
        game.start()
        game.pause()
        val paused = game.tick(5000)
        assertTrue(paused.events.isEmpty())
        assertEquals(0L, paused.snapshot.elapsedMs)

        game.resume()
        val resumed = game.tick(1000)
        assertEquals(16, resumed.snapshot.active?.y)
    }

    @Test
    fun tickAfterGameOverChangesNothing() {
        val rows = List(20) { index -> if (index < 2) ".#########" else ".........." }
        val game = newGame(Board.fromText(rows.joinToString("\n")))
        game.start()
        val before = game.snapshot()
        val result = game.tick(1000)
        assertTrue(result.events.isEmpty())
        assertEquals(before, result.snapshot)
    }
}
