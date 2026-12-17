package dev.stackfall.feedback

import dev.stackfall.R
import dev.stackfall.engine.Cell
import dev.stackfall.engine.GameEvent
import dev.stackfall.engine.GameOverReason
import dev.stackfall.engine.PieceType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SoundEffectsTest {

    @Test
    fun movedPlaysMoveSound() {
        assertEquals(R.raw.sfx_move, soundFor(GameEvent.Moved))
    }

    @Test
    fun rotatedPlaysRotateSound() {
        assertEquals(R.raw.sfx_rotate, soundFor(GameEvent.Rotated))
    }

    @Test
    fun pieceLockedPlaysLockSound() {
        assertEquals(R.raw.sfx_lock, soundFor(GameEvent.PieceLocked(PieceType.I, listOf(Cell(0, 0)))))
    }

    @Test
    fun heldPlaysHoldSound() {
        assertEquals(R.raw.sfx_hold, soundFor(GameEvent.Held(PieceType.I)))
    }

    @Test
    fun threeRowsClearedPlaysClearSound() {
        val event = GameEvent.LinesCleared(rows = listOf(0, 1, 2), points = 300, combo = 0, backToBack = false)
        assertEquals(R.raw.sfx_clear, soundFor(event))
    }

    @Test
    fun fourRowsClearedPlaysClear4Sound() {
        val event = GameEvent.LinesCleared(rows = listOf(0, 1, 2, 3), points = 800, combo = 0, backToBack = false)
        assertEquals(R.raw.sfx_clear4, soundFor(event))
    }

    @Test
    fun levelUpPlaysLevelUpSound() {
        assertEquals(R.raw.sfx_levelup, soundFor(GameEvent.LevelUp(level = 2)))
    }

    @Test
    fun gameOverPlaysGameOverSound() {
        assertEquals(R.raw.sfx_gameover, soundFor(GameEvent.GameOver(GameOverReason.BLOCK_OUT)))
    }

    @Test
    fun spawnedHasNoSound() {
        assertNull(soundFor(GameEvent.Spawned(PieceType.I)))
    }

    @Test
    fun hardDroppedHasNoSound() {
        assertNull(soundFor(GameEvent.HardDropped(5)))
    }

    @Test
    fun disabledEffectsPlayNothing() {
        assertNull(soundToPlay(GameEvent.Moved, enabled = false, loaded = mapOf(R.raw.sfx_move to 7)))
    }

    @Test
    fun notYetLoadedSoundPlaysNothing() {
        assertNull(soundToPlay(GameEvent.Moved, enabled = true, loaded = emptyMap()))
    }

    @Test
    fun enabledAndLoadedSoundPlaysItsSampleId() {
        assertEquals(7, soundToPlay(GameEvent.Moved, enabled = true, loaded = mapOf(R.raw.sfx_move to 7)))
    }

    @Test
    fun fourRowsPlayClear4SampleNotClear() {
        val event = GameEvent.LinesCleared(rows = listOf(0, 1, 2, 3), points = 800, combo = 0, backToBack = false)
        val loaded = mapOf(R.raw.sfx_clear to 8, R.raw.sfx_clear4 to 9)
        assertEquals(9, soundToPlay(event, enabled = true, loaded = loaded))
    }

    @Test
    fun silentEventPlaysNothingEvenWhenEverythingIsLoaded() {
        assertNull(soundToPlay(GameEvent.Spawned(PieceType.I), enabled = true, loaded = mapOf(R.raw.sfx_move to 7)))
    }
}
