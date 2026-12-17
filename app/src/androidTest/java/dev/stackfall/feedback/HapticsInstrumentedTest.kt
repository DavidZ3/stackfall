package dev.stackfall.feedback

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.stackfall.engine.Cell
import dev.stackfall.engine.GameEvent
import dev.stackfall.engine.GameOverReason
import dev.stackfall.engine.PieceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Checks [Haptics.onEvent] against a real [View] that records the constants it is asked to perform,
 * instead of the system haptic engine (which an emulator cannot feel).
 */
@RunWith(AndroidJUnit4::class)
class HapticsInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun pieceLockedPerformsClockTick() {
        val view = RecordingView()
        Haptics(view).onEvent(GameEvent.PieceLocked(PieceType.T, listOf(Cell(0, 0))))
        assertEquals(listOf(HapticFeedbackConstants.CLOCK_TICK), view.performed)
    }

    @Test
    fun movedPerformsNothing() {
        val view = RecordingView()
        Haptics(view).onEvent(GameEvent.Moved)
        assertTrue("performed ${view.performed}", view.performed.isEmpty())
    }

    @Test
    fun disabledPerformsNothingForLock() {
        val view = RecordingView()
        val haptics = Haptics(view).apply { enabled = false }
        haptics.onEvent(GameEvent.PieceLocked(PieceType.T, listOf(Cell(0, 0))))
        assertTrue("performed ${view.performed}", view.performed.isEmpty())
    }

    @Test
    fun disabledPerformsNothingForGameOver() {
        val view = RecordingView()
        val haptics = Haptics(view).apply { enabled = false }
        haptics.onEvent(GameEvent.GameOver(GameOverReason.LOCK_OUT))
        assertTrue("performed ${view.performed}", view.performed.isEmpty())
    }

    @Test
    fun reEnabledPerformsAgain() {
        val view = RecordingView()
        val haptics = Haptics(view).apply { enabled = false }
        haptics.onEvent(GameEvent.GameOver(GameOverReason.LOCK_OUT))
        haptics.enabled = true
        haptics.onEvent(GameEvent.GameOver(GameOverReason.LOCK_OUT))
        assertEquals(listOf(HapticFeedbackConstants.LONG_PRESS), view.performed)
    }

    /** A [View] that records each constant passed to [performHapticFeedback] and does not call super. */
    private inner class RecordingView : View(context) {
        val performed = mutableListOf<Int>()

        override fun performHapticFeedback(feedbackConstant: Int): Boolean {
            performed += feedbackConstant
            return true
        }
    }
}
