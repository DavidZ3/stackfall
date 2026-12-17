package dev.stackfall.feedback

import android.view.HapticFeedbackConstants
import dev.stackfall.engine.Cell
import dev.stackfall.engine.GameEvent
import dev.stackfall.engine.GameOverReason
import dev.stackfall.engine.PieceType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Checks which haptic constant [hapticFor] picks for each engine event, as APP.md section 9 describes. */
class HapticsTest {

    @Test
    fun pieceLockedPlaysClockTick() {
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, hapticFor(lockEvent(), sdkInt = 34))
    }

    @Test
    fun linesClearedPlaysConfirmOnApi34() {
        assertEquals(HapticFeedbackConstants.CONFIRM, hapticFor(linesCleared(), sdkInt = 34))
    }

    @Test
    fun linesClearedPlaysConfirmOnApi30() {
        assertEquals(HapticFeedbackConstants.CONFIRM, hapticFor(linesCleared(), sdkInt = 30))
    }

    @Test
    fun linesClearedPlaysVirtualKeyBelowApi30() {
        assertEquals(HapticFeedbackConstants.VIRTUAL_KEY, hapticFor(linesCleared(), sdkInt = 29))
    }

    @Test
    fun gameOverPlaysLongPress() {
        assertEquals(
            HapticFeedbackConstants.LONG_PRESS,
            hapticFor(GameEvent.GameOver(GameOverReason.BLOCK_OUT), sdkInt = 34),
        )
    }

    @Test
    fun movedPlaysNothing() {
        assertNull(hapticFor(GameEvent.Moved, sdkInt = 34))
    }

    @Test
    fun spawnedPlaysNothing() {
        assertNull(hapticFor(GameEvent.Spawned(PieceType.I), sdkInt = 34))
    }

    private fun lockEvent() = GameEvent.PieceLocked(PieceType.I, listOf(Cell(0, 0)))

    private fun linesCleared() = GameEvent.LinesCleared(rows = listOf(0), points = 100, combo = 0, backToBack = false)
}
