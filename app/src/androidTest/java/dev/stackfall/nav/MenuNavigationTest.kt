package dev.stackfall.nav

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.stackfall.MainActivity
import dev.stackfall.isPlayfieldShown
import dev.stackfall.startGameFromMenu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Each menu button opens its own screen, and back returns to the menu. The screen transitions are
 * animated, so each step advances the manual clock past them before asserting. See APP.md section 11.
 */
@RunWith(AndroidJUnit4::class)
class MenuNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun manualClock() {
        composeRule.mainClock.autoAdvance = false
    }

    @Test
    fun highScoresButtonOpensScoresScreenOnly() {
        composeRule.onNodeWithText("High scores").performClick()
        advancePastTransition()

        composeRule.onNodeWithText("High scores").assertExists()
        composeRule.onNodeWithText("Back").assertExists()
        composeRule.onNodeWithText("Settings").assertDoesNotExist()
        composeRule.onNodeWithText("Play").assertDoesNotExist()
        assertFalse(composeRule.isPlayfieldShown())
    }

    @Test
    fun settingsButtonOpensSettingsScreenOnly() {
        composeRule.onNodeWithText("Settings").performClick()
        advancePastTransition()

        composeRule.onNodeWithText("Settings").assertExists()
        composeRule.onNodeWithText("Back").assertExists()
        composeRule.onNodeWithText("High scores").assertDoesNotExist()
        composeRule.onNodeWithText("Play").assertDoesNotExist()
        assertFalse(composeRule.isPlayfieldShown())
    }

    @Test
    fun backFromScoresReturnsToMenu() {
        composeRule.onNodeWithText("High scores").performClick()
        advancePastTransition()
        composeRule.onNodeWithText("Back").performClick()
        advancePastTransition()

        composeRule.onNodeWithText("Stackfall").assertExists()
        composeRule.onNodeWithText("Play").assertExists()
        composeRule.onNodeWithText("Back").assertDoesNotExist()
        assertMenuIsRoot()
    }

    @Test
    fun backFromSettingsReturnsToMenu() {
        composeRule.onNodeWithText("Settings").performClick()
        advancePastTransition()
        composeRule.onNodeWithText("Back").performClick()
        advancePastTransition()

        composeRule.onNodeWithText("Stackfall").assertExists()
        composeRule.onNodeWithText("Play").assertExists()
        composeRule.onNodeWithText("Back").assertDoesNotExist()
        assertMenuIsRoot()
    }

    @Test
    fun systemBackFromGameReturnsToMenu() {
        composeRule.startGameFromMenu()
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        advancePastTransition()

        assertFalse("the game should be gone after back", composeRule.isPlayfieldShown())
        composeRule.onNodeWithText("Stackfall").assertExists()
        composeRule.onNodeWithText("Play").assertExists()
    }

    @Test
    fun systemBackFromScoresReturnsToMenuThenBackFromMenuLeavesApp() {
        composeRule.onNodeWithText("High scores").performClick()
        advancePastTransition()
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        advancePastTransition()

        composeRule.onNodeWithText("Play").assertExists()
        assertFalse("back on the menu must not leave the app yet", composeRule.activity.isFinishing)

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        assertTrue("back on the menu should leave the app", composeRule.activity.isFinishing)
    }

    /** The menu is the only entry: one more system back must leave the app. */
    private fun assertMenuIsRoot() {
        var pressThatFinished = -1
        for (press in 0 until MAX_BACK_PRESSES) {
            composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
            if (composeRule.activity.isFinishing) {
                pressThatFinished = press
                break
            }
        }
        assertEquals("presses needed to leave the app from the menu (-1 = never)", 0, pressThatFinished)
    }

    /**
     * Advances whole frames past the NavHost transition (about 700 ms) and the frame that removes
     * the exited entry from the back stack, then waits for Compose to settle. Advancing a single
     * long step is not enough: the removal happens on a later frame, and a back press in that gap
     * is not handled by the menu.
     */
    private fun advancePastTransition() {
        repeat(TRANSITION_FRAMES) { composeRule.mainClock.advanceTimeByFrame() }
        composeRule.waitForIdle()
    }

    private companion object {
        /** Two seconds at 60 frames per second: longer than the default transition and its cleanup. */
        const val TRANSITION_FRAMES = 120
        const val MAX_BACK_PRESSES = 5
    }
}
