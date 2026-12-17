package dev.stackfall.feedback

import android.content.Context
import android.os.Build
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
        val view = RecordingView(context)
        Haptics(view).onEvent(GameEvent.PieceLocked(PieceType.T, listOf(Cell(0, 0))))
        assertEquals(listOf(HapticFeedbackConstants.CLOCK_TICK), view.performed)
    }

    @Test
    fun linesClearedPerformsConfirmOnApi30AndUp_orVirtualKeyBelow() {
        val view = RecordingView(context)
        Haptics(view).onEvent(linesCleared())
        val expected = if (Build.VERSION.SDK_INT >= 30) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        assertEquals(listOf(expected), view.performed)
    }

    @Test
    fun movedPerformsNothing() {
        val view = RecordingView(context)
        Haptics(view).onEvent(GameEvent.Moved)
        assertTrue("performed ${view.performed}", view.performed.isEmpty())
    }

    @Test
    fun disabledPerformsNothingForLock() {
        val view = RecordingView(context)
        val haptics = Haptics(view).apply { enabled = false }
        haptics.onEvent(GameEvent.PieceLocked(PieceType.T, listOf(Cell(0, 0))))
        assertTrue("performed ${view.performed}", view.performed.isEmpty())
    }

    @Test
    fun disabledPerformsNothingForLinesCleared() {
        val view = RecordingView(context)
        val haptics = Haptics(view).apply { enabled = false }
        haptics.onEvent(linesCleared())
        assertTrue("performed ${view.performed}", view.performed.isEmpty())
    }

    @Test
    fun disabledPerformsNothingForGameOver() {
        val view = RecordingView(context)
        val haptics = Haptics(view).apply { enabled = false }
        haptics.onEvent(GameEvent.GameOver(GameOverReason.LOCK_OUT))
        assertTrue("performed ${view.performed}", view.performed.isEmpty())
    }

    @Test
    fun reEnabledPerformsAgain() {
        val view = RecordingView(context)
        val haptics = Haptics(view).apply { enabled = false }
        haptics.onEvent(GameEvent.GameOver(GameOverReason.LOCK_OUT))
        haptics.enabled = true
        haptics.onEvent(GameEvent.GameOver(GameOverReason.LOCK_OUT))
        assertEquals(listOf(HapticFeedbackConstants.LONG_PRESS), view.performed)
    }

    private fun linesCleared() = GameEvent.LinesCleared(rows = listOf(0), points = 100, combo = 0, backToBack = false)
}

/**
 * A [View] that records each constant passed to [performHapticFeedback] and does not call super, so
 * tests can check what [Haptics] asked for without the system haptic engine.
 */
internal class RecordingView(context: Context) : View(context) {
    val performed = mutableListOf<Int>()

    override fun performHapticFeedback(feedbackConstant: Int): Boolean {
        performed += feedbackConstant
        return true
    }
}
