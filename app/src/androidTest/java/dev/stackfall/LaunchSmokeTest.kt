package dev.stackfall

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Proves the app launches on the menu and that "Play" opens the game playfield. See APP.md section 11. */
@RunWith(AndroidJUnit4::class)
class LaunchSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun manualClock() {
        composeRule.mainClock.autoAdvance = false
    }

    @Test
    fun menuThenPlay() {
        composeRule.onNodeWithText("Stackfall").assertExists()
        assertTrue("the playfield must not show before Play is clicked", !composeRule.isPlayfieldShown())

        composeRule.startGameFromMenu()

        assertTrue("Play should open the playfield", composeRule.isPlayfieldShown())
    }
}
