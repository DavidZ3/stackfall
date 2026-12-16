package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SaveRestoreTest {

    private val releaseAll = listOf(Input.MoveLeftReleased, Input.MoveRightReleased, Input.SoftDropReleased)

    private fun playFor(game: Game, steps: List<Pair<Long, List<Input>>>) {
        for ((dt, inputs) in steps) game.tick(dt, inputs)
    }

    @Test
    fun roundTripRestoresIdenticalSnapshot() {
        val script = scriptedInputs(99, 400)
        val original = Game(GameConfig(seed = 1234))
        original.start()
        playFor(original, script.take(200))
        original.tick(0, releaseAll)
        assertEquals(GameStatus.PLAYING, original.status)
        original.pause()

        val saved = original.save()
        val restored = Game.restore(saved)

        assertEquals(original.snapshot(), restored.snapshot())
        assertEquals(GameStatus.PAUSED, restored.status)
    }

    @Test
    fun restoredGameContinuesIdentically() {
        val script = scriptedInputs(99, 400)
        val original = Game(GameConfig(seed = 1234))
        original.start()
        playFor(original, script.take(200))
        original.tick(0, releaseAll)
        original.pause()
        val restored = Game.restore(original.save())

        original.resume()
        restored.resume()
        for ((dt, inputs) in script.drop(200)) {
            val a = original.tick(dt, inputs)
            val b = restored.tick(dt, inputs)
            assertEquals(a.snapshot, b.snapshot)
            assertEquals(a.events, b.events)
        }
    }

    @Test
    fun saveOnReadyGameThrows() {
        val game = Game(GameConfig(seed = 42))
        assertFailsWith<IllegalStateException> { game.save() }
    }

    @Test
    fun saveOnGameOverGameThrows() {
        val rows = listOf(".#########", ".#########") + List(18) { ".........." }
        val game = Game(GameConfig(seed = 42), Board.fromText(rows.joinToString("\n")))
        game.start()
        assertEquals(GameStatus.GAME_OVER, game.status)
        assertFailsWith<IllegalStateException> { game.save() }
    }

    @Test
    fun savedBoardHasFortyLines() {
        val game = Game(GameConfig(seed = 42))
        game.start()
        game.pause()
        assertEquals(Board.HEIGHT, game.save().boardText.lines().size)
    }
}
