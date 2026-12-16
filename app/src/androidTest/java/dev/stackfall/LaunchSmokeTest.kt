package dev.stackfall

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Proves the app launches and shows the game playfield on a device or emulator. */
@RunWith(AndroidJUnit4::class)
class LaunchSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun manualClock() {
        composeRule.mainClock.autoAdvance = false
    }

    @Test
    fun gameScreenShowsPlayfield() {
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("playfield").assertExists()
    }
}
