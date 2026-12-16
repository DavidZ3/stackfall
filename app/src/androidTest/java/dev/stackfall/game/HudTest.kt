package dev.stackfall.game

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import dev.stackfall.ui.theme.DuskPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Checks that the HUD labels and formats score, level and lines as APP.md section 6 describes. */
class HudTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun showsValues() {
        composeRule.setContent { Hud(score = 1234, level = 3, lines = 25, palette = DuskPalette) }
        composeRule.onNodeWithText("SCORE").assertExists()
        composeRule.onNodeWithText("1234").assertExists()
        composeRule.onNodeWithText("3").assertExists()
        composeRule.onNodeWithText("25").assertExists()
    }

    @Test
    fun showsAllThreeLabels() {
        composeRule.setContent { Hud(score = 0, level = 1, lines = 0, palette = DuskPalette) }
        composeRule.onNodeWithText("SCORE").assertExists()
        composeRule.onNodeWithText("LEVEL").assertExists()
        composeRule.onNodeWithText("LINES").assertExists()
    }

    @Test
    fun formatsScoreWithoutThousandsSeparatorsAndWithoutOverflow() {
        composeRule.setContent { Hud(score = 3_000_000_000L, level = 1, lines = 0, palette = DuskPalette) }
        composeRule.onNodeWithText("3000000000").assertExists()
        composeRule.onNodeWithText("3,000,000,000").assertDoesNotExist()
    }

    @Test
    fun showsLevelAndLinesAsTheirOwnValues() {
        composeRule.setContent { Hud(score = 0, level = 12, lines = 7, palette = DuskPalette) }
        composeRule.onNodeWithText("12").assertExists()
        composeRule.onNodeWithText("7").assertExists()
    }

    @Test
    fun putsEachValueUnderItsOwnLabel() {
        composeRule.setContent { Hud(score = 1234, level = 3, lines = 25, palette = DuskPalette) }
        assertValueUnderLabel(label = "SCORE", value = "1234")
        assertValueUnderLabel(label = "LEVEL", value = "3")
        assertValueUnderLabel(label = "LINES", value = "25")
    }

    @Test
    fun laysOutScoreThenLevelThenLines() {
        composeRule.setContent { Hud(score = 1234, level = 3, lines = 25, palette = DuskPalette) }
        val score = composeRule.onNodeWithText("SCORE").fetchSemanticsNode().boundsInRoot.center.x
        val level = composeRule.onNodeWithText("LEVEL").fetchSemanticsNode().boundsInRoot.center.x
        val lines = composeRule.onNodeWithText("LINES").fetchSemanticsNode().boundsInRoot.center.x
        assertTrue("SCORE must be left of LEVEL", score < level)
        assertTrue("LEVEL must be left of LINES", level < lines)
    }

    /** The value is centered under its label and sits below it. */
    private fun assertValueUnderLabel(label: String, value: String) {
        val labelBounds = composeRule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
        val valueBounds = composeRule.onNodeWithText(value).fetchSemanticsNode().boundsInRoot
        assertEquals("$value is not centered under $label", labelBounds.center.x, valueBounds.center.x, 1f)
        assertTrue("$value is not below $label", valueBounds.top >= labelBounds.bottom)
    }
}
