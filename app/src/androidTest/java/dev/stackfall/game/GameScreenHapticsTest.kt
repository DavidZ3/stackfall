package dev.stackfall.game

import android.view.HapticFeedbackConstants
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.stackfall.engine.GameConfig
import dev.stackfall.engine.Input
import dev.stackfall.feedback.RecordingView
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Checks the wiring in [GameScreen]: a piece locking in the real game reaches [dev.stackfall.feedback.Haptics]
 * through the screen's event collector, which must play CLOCK_TICK. The frame clock is manual, so the
 * game advances only when the test advances it.
 */
@RunWith(AndroidJUnit4::class)
class GameScreenHapticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun manualClock() {
        composeRule.mainClock.autoAdvance = false
    }

    @Test
    fun hardDropLockingAPieceRecordsClockTick() {
        val view = RecordingView(context)
        val viewModel = GameViewModel(configFactory = { GameConfig(seed = 1L) })
        composeRule.setContent {
            CompositionLocalProvider(LocalView provides view) {
                GameScreen(viewModel = viewModel)
            }
        }
        advanceFrames(3)
        viewModel.onInput(Input.HardDrop)
        advanceFrames(3)
        assertEquals(listOf(HapticFeedbackConstants.CLOCK_TICK), view.performed)
    }

    private fun advanceFrames(count: Int) {
        composeRule.waitForIdle()
        repeat(count) { composeRule.mainClock.advanceTimeByFrame() }
        composeRule.waitForIdle()
    }
}
