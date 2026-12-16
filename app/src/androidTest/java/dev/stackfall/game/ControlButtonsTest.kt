package dev.stackfall.game

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.stackfall.engine.Input
import dev.stackfall.ui.theme.DuskPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Checks the seven on-screen buttons send the inputs listed in APP.md section 7. */
class ControlButtonsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setButtons(inputs: MutableList<Input>) {
        composeRule.setContent { ControlButtons(onInput = { inputs += it }, palette = DuskPalette) }
    }

    @Test
    fun leftSendsPressThenRelease() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        composeRule.onNodeWithContentDescription("Left").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Input.MoveLeftPressed, Input.MoveLeftReleased), inputs)
    }

    @Test
    fun rightSendsPressThenRelease() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        composeRule.onNodeWithContentDescription("Right").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Input.MoveRightPressed, Input.MoveRightReleased), inputs)
    }

    @Test
    fun softDropSendsPressThenRelease() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        composeRule.onNodeWithContentDescription("Soft drop").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Input.SoftDropPressed, Input.SoftDropReleased), inputs)
    }

    @Test
    fun hardDropSendsHardDrop() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        composeRule.onNodeWithContentDescription("Hard drop").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Input.HardDrop), inputs)
    }

    @Test
    fun holdSendsHold() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        composeRule.onNodeWithContentDescription("Hold").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Input.Hold), inputs)
    }

    @Test
    fun rotateClockwiseSendsRotateCw() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        composeRule.onNodeWithContentDescription("Rotate clockwise").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Input.RotateCw), inputs)
    }

    @Test
    fun rotateCounterClockwiseSendsRotateCcw() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        composeRule.onNodeWithContentDescription("Rotate counter-clockwise").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Input.RotateCcw), inputs)
    }

    @Test
    fun buttonsAppearLeftToRightInSpecOrder() {
        setButtons(mutableListOf())
        val order = listOf(
            "Hold", "Rotate counter-clockwise", "Left", "Soft drop",
            "Right", "Rotate clockwise", "Hard drop",
        )
        val lefts = order.map { composeRule.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot.left }
        for (i in 1 until lefts.size) {
            assertTrue("${order[i]} should sit right of ${order[i - 1]}", lefts[i] > lefts[i - 1])
        }
    }

    @Test
    fun buttonsShowSpecGlyphs() {
        setButtons(mutableListOf())
        listOf("H", "↺", "←", "↓", "→", "↻", "⇊").forEach { glyph ->
            composeRule.onNodeWithText(glyph).assertExists()
        }
    }
}
