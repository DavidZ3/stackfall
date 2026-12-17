package dev.stackfall

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick

/** Test tag of the game playfield, shown on the game screen only. */
internal const val PLAYFIELD_TAG = "playfield"

private const val MAX_FRAMES = 300

/**
 * Starts a game the way a player does: with the clock under manual control, click "Play" on the menu,
 * then advance frames until the playfield exists. See APP.md section 12.
 */
internal fun ComposeTestRule.startGameFromMenu() {
    mainClock.autoAdvance = false
    onNodeWithText("Play").performClick()
    advanceFramesUntilPlayfield()
}

/** Advances the manual clock one frame at a time until the playfield exists (bounded). */
internal fun ComposeTestRule.advanceFramesUntilPlayfield() {
    repeat(MAX_FRAMES) {
        if (isPlayfieldShown()) return
        mainClock.advanceTimeByFrame()
    }
    throw AssertionError("playfield not shown after $MAX_FRAMES frames")
}

/** True when the playfield node is in the semantics tree. */
internal fun ComposeTestRule.isPlayfieldShown(): Boolean =
    onAllNodesWithTag(PLAYFIELD_TAG).fetchSemanticsNodes().isNotEmpty()
