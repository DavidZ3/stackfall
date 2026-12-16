package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameInputTest {

    private fun newGame(board: Board = Board.empty()): Game = Game(GameConfig(seed = 42), board)

    private fun startedGame(board: Board = Board.empty()): Game {
        val game = newGame(board)
        game.start()
        return game
    }

    @Test
    fun hardDropLocksPieceAndScores() {
        val game = startedGame()
        val result = game.tick(0, listOf(Input.HardDrop))
        assertEquals(
            listOf(
                GameEvent.HardDropped(19),
                GameEvent.PieceLocked(PieceType.I, listOf(Cell(3, 0), Cell(4, 0), Cell(5, 0), Cell(6, 0))),
                GameEvent.Spawned(PieceType.O),
            ),
            result.events,
        )
        assertEquals(38L, result.snapshot.score)
    }

    @Test
    fun holdTwiceInOneTickHoldsOnce() {
        val game = startedGame()
        val result = game.tick(0, listOf(Input.Hold, Input.Hold))
        assertEquals(listOf(GameEvent.Held(PieceType.I), GameEvent.Spawned(PieceType.O)), result.events)
        assertEquals(PieceType.I, result.snapshot.hold)
        assertEquals(false, result.snapshot.holdAvailable)
        assertEquals(ActivePiece(PieceType.O, Rotation.SPAWN, 4, 18), result.snapshot.active)
    }

    @Test
    fun holdSwapReturnsHeldPieceAfterLock() {
        val game = startedGame()
        game.tick(0, listOf(Input.Hold))
        val result = game.tick(0, listOf(Input.HardDrop, Input.Hold))
        assertEquals(
            listOf(
                GameEvent.HardDropped(18),
                GameEvent.PieceLocked(PieceType.O, listOf(Cell(4, 0), Cell(5, 0), Cell(4, 1), Cell(5, 1))),
                GameEvent.Spawned(PieceType.J),
                GameEvent.Held(PieceType.J),
                GameEvent.Spawned(PieceType.I),
            ),
            result.events,
        )
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 17), result.snapshot.active)
        assertEquals(PieceType.J, result.snapshot.hold)
    }

    @Test
    fun moveLeftPressedShiftsOneColumn() {
        val game = startedGame()
        val result = game.tick(0, listOf(Input.MoveLeftPressed))
        assertEquals(2, result.snapshot.active?.x)
        assertEquals(listOf<GameEvent>(GameEvent.Moved), result.events)
    }

    @Test
    fun autoShiftRepeatsAfterDelayThenAtRate() {
        val game = startedGame()
        game.tick(0, listOf(Input.MoveLeftPressed))
        val movedAt = mutableListOf<Int>()
        for (ms in 1..500) {
            if (game.tick(1).events.contains(GameEvent.Moved)) movedAt += ms
        }
        assertEquals(listOf(170, 220), movedAt)
        assertEquals(0, game.snapshot().active?.x)
        assertEquals(emptyList<GameEvent>(), game.tick(500).events)
    }

    @Test
    fun releaseStopsAutoShift() {
        val game = startedGame()
        game.tick(0, listOf(Input.MoveRightPressed))
        game.tick(100)
        game.tick(0, listOf(Input.MoveRightReleased))
        game.tick(500)
        assertEquals(4, game.snapshot().active?.x)
    }

    @Test
    fun rotateClockwiseFromSpawn() {
        val game = startedGame()
        val result = game.tick(0, listOf(Input.RotateCw))
        assertEquals(ActivePiece(PieceType.I, Rotation.RIGHT, 3, 17), result.snapshot.active)
        assertEquals(listOf<GameEvent>(GameEvent.Rotated), result.events)
    }

    @Test
    fun rotateCounterClockwiseFromSpawn() {
        val game = startedGame()
        val result = game.tick(0, listOf(Input.RotateCcw))
        assertEquals(ActivePiece(PieceType.I, Rotation.LEFT, 3, 17), result.snapshot.active)
    }

    @Test
    fun oPieceDoesNotRotate() {
        val game = startedGame()
        game.tick(0, listOf(Input.Hold))
        val before = game.snapshot().active
        val result = game.tick(0, listOf(Input.RotateCw))
        assertEquals(emptyList<GameEvent>(), result.events)
        assertEquals(before, result.snapshot.active)
    }

    @Test
    fun softDropMovesFasterWhileHeld() {
        val game = startedGame()
        game.tick(0, listOf(Input.SoftDropPressed))
        val first = game.tick(50).snapshot
        assertEquals(16, first.active?.y)
        assertEquals(1L, first.score)
        val second = game.tick(50).snapshot
        assertEquals(15, second.active?.y)
        assertEquals(2L, second.score)
    }

    @Test
    fun softDropReleaseRestoresNormalGravity() {
        val game = startedGame()
        game.tick(0, listOf(Input.SoftDropPressed))
        game.tick(100)
        game.tick(0, listOf(Input.SoftDropReleased))
        assertEquals(15, game.tick(999).snapshot.active?.y)
        assertEquals(14, game.tick(1).snapshot.active?.y)
    }

    @Test
    fun moveResetsLockDelay() {
        val game = startedGame()
        game.tick(19000)
        game.tick(399)
        val moved = game.tick(0, listOf(Input.MoveLeftPressed, Input.MoveLeftReleased))
        assertEquals(2, moved.snapshot.active?.x)
        assertTrue(game.tick(499).events.none { it is GameEvent.PieceLocked })
        assertTrue(game.tick(1).events.any { it is GameEvent.PieceLocked })
    }

    @Test
    fun blockOutAfterHardDropEndsGame() {
        val floor = Board.fromText(List(18) { "...####..." }.joinToString("\n"))
        val game = startedGame(floor)
        val result = game.tick(0, listOf(Input.HardDrop))
        assertEquals(GameEvent.HardDropped(1), result.events[0])
        assertTrue(result.events[1] is GameEvent.PieceLocked)
        assertEquals(GameEvent.GameOver(GameOverReason.BLOCK_OUT), result.events.last())
        assertEquals(GameStatus.GAME_OVER, result.snapshot.status)
        assertEquals(2L, result.snapshot.score)
    }

    @Test
    fun inputsAreIgnoredWhilePaused() {
        val game = startedGame()
        game.pause()
        assertEquals(emptyList<GameEvent>(), game.tick(0, listOf(Input.HardDrop)).events)
        game.resume()
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 17), game.snapshot().active)
    }

    @Test
    fun replayIsDeterministic() {
        val first = Game(GameConfig(seed = 1234))
        val second = Game(GameConfig(seed = 1234))
        first.start()
        second.start()
        val script = scriptedInputs(99, 400)
        val firstResults = script.map { (dt, inputs) -> first.tick(dt, inputs) }
        val secondResults = script.map { (dt, inputs) -> second.tick(dt, inputs) }
        assertEquals(firstResults, secondResults)
        assertEquals(GameStatus.PLAYING, first.status)
    }
}
