package dev.stackfall.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.stackfall.ui.theme.DuskPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Checks that the HUD labels, formats, styles and lays out score, level and lines as APP.md section 6 describes. */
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

    @Test
    fun usesSpecColorsSizesAndTabularDigits() {
        composeRule.setContent { Hud(score = 1234, level = 3, lines = 25, palette = DuskPalette) }
        for (label in listOf("SCORE", "LEVEL", "LINES")) {
            assertEquals("color of $label", DuskPalette.textMuted, styleOf(label).color)
            assertEquals("font size of $label", 12.sp, styleOf(label).fontSize)
        }
        for (value in listOf("1234", "3", "25")) {
            assertEquals("color of $value", DuskPalette.text, styleOf(value).color)
            assertEquals("font size of $value", 20.sp, styleOf(value).fontSize)
            assertEquals("font features of $value", "tnum", styleOf(value).fontFeatureSettings)
        }
    }

    /**
     * Spreads the three columns across the full width with equal gaps: before the first column,
     * between columns and after the last column. Single-digit values keep each label the widest
     * item in its column, so the label bounds are the column bounds.
     */
    @Test
    fun spreadsColumnsEvenlyAcrossTheFullWidth() {
        composeRule.setContent {
            Box(Modifier.width(360.dp).testTag("hud-host")) {
                Hud(score = 0, level = 1, lines = 0, palette = DuskPalette)
            }
        }
        val host = composeRule.onNodeWithTag("hud-host").fetchSemanticsNode().boundsInRoot
        val score = composeRule.onNodeWithText("SCORE").fetchSemanticsNode().boundsInRoot
        val level = composeRule.onNodeWithText("LEVEL").fetchSemanticsNode().boundsInRoot
        val lines = composeRule.onNodeWithText("LINES").fetchSemanticsNode().boundsInRoot
        val gaps = listOf(
            score.left - host.left,
            level.left - score.right,
            lines.left - level.right,
            host.right - lines.right,
        )
        assertTrue("every gap must be positive, was $gaps", gaps.all { it > 0f })
        assertTrue("gaps must be equal, were $gaps", gaps.max() - gaps.min() <= 1f)
    }

    /** The value is centered under its label and sits below it. */
    private fun assertValueUnderLabel(label: String, value: String) {
        val labelBounds = composeRule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
        val valueBounds = composeRule.onNodeWithText(value).fetchSemanticsNode().boundsInRoot
        assertEquals("$value is not centered under $label", labelBounds.center.x, valueBounds.center.x, 1f)
        assertTrue("$value is not below $label", valueBounds.top >= labelBounds.bottom)
    }

    /** The resolved text style of the node whose text is [text]. */
    private fun styleOf(text: String): TextStyle {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        return layouts.first().layoutInput.style
    }
}
