package dev.stackfall.game

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.center
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.stackfall.engine.Input
import dev.stackfall.ui.theme.DuskPalette
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Checks the seven on-screen buttons against APP.md section 7: the inputs each button sends,
 * when it sends them (press before release), the release path (cancel, slide off, removal
 * mid-press, callback switch), and the layout and style of the buttons.
 */
class ControlButtonsTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** Button names in the order they appear left to right (APP.md section 7). */
    private val buttonOrder = listOf(
        "Hold", "Rotate counter-clockwise", "Left", "Soft drop",
        "Right", "Rotate clockwise", "Hard drop",
    )

    /** Glyph shown on each button, keyed by its content description. */
    private val glyphByDescription = mapOf(
        "Hold" to "H",
        "Rotate counter-clockwise" to "↺",
        "Left" to "←",
        "Soft drop" to "↓",
        "Right" to "→",
        "Rotate clockwise" to "↻",
        "Hard drop" to "⇊",
    )

    private fun setButtons(inputs: MutableList<Input>, modifier: Modifier = Modifier) {
        composeRule.setContent {
            ControlButtons(onInput = { inputs += it }, palette = DuskPalette, modifier = modifier)
        }
    }

    /** Lays the row out at a fixed size so geometry checks have known numbers. */
    private fun setStyledButtons(inputs: MutableList<Input> = mutableListOf()) {
        setButtons(inputs, Modifier.width(350.dp).height(72.dp))
    }

    private fun button(description: String): SemanticsNodeInteraction =
        composeRule.onNodeWithContentDescription(description)

    private fun px(dp: Dp): Float = with(composeRule.density) { dp.toPx() }

    private fun assertNear(expected: Float, actual: Float, message: String) {
        assertTrue("$message: expected $expected but was $actual", abs(expected - actual) <= 1f)
    }

    private fun textLayout(glyph: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(glyph).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult]
            .action!!.invoke(results)
        return results.single()
    }

    private fun assertArgbNear(expected: Color, actual: Int, message: String) {
        val want = expected.toArgb()
        for (shift in listOf(16, 8, 0)) {
            val w = (want shr shift) and 0xFF
            val a = (actual shr shift) and 0xFF
            assertTrue("$message: expected ${expected} but was ${Integer.toHexString(actual)}", abs(w - a) <= 3)
        }
    }

    // Press and release through performClick (down and up at once).

    @Test
    fun leftSendsPressThenRelease() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        button("Left").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Input.MoveLeftPressed, Input.MoveLeftReleased), inputs)
    }

    @Test
    fun rightSendsPressThenRelease() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        button("Right").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Input.MoveRightPressed, Input.MoveRightReleased), inputs)
    }

    @Test
    fun softDropSendsPressThenRelease() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        button("Soft drop").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Input.SoftDropPressed, Input.SoftDropReleased), inputs)
    }

    // Single-shot buttons: the input must arrive on press (before the finger lifts), once only.

    @Test
    fun hardDropIsSentOnPressNotOnRelease() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        button("Hard drop").performTouchInput { down(center) }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.HardDrop), inputs)
        button("Hard drop").performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.HardDrop), inputs)
    }

    @Test
    fun holdIsSentOnPressNotOnRelease() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        button("Hold").performTouchInput { down(center) }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.Hold), inputs)
        button("Hold").performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.Hold), inputs)
    }

    @Test
    fun rotateClockwiseIsSentOnPressNotOnRelease() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        button("Rotate clockwise").performTouchInput { down(center) }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.RotateCw), inputs)
        button("Rotate clockwise").performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.RotateCw), inputs)
    }

    @Test
    fun rotateCounterClockwiseIsSentOnPressNotOnRelease() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        button("Rotate counter-clockwise").performTouchInput { down(center) }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.RotateCcw), inputs)
        button("Rotate counter-clockwise").performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.RotateCcw), inputs)
    }

    // Release path for auto-shift buttons: Released must follow every Pressed.

    @Test
    fun leftSendsOnlyPressedWhileFingerIsDownAndReleasedOnUp() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        button("Left").performTouchInput { down(center) }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.MoveLeftPressed), inputs)
        button("Left").performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.MoveLeftPressed, Input.MoveLeftReleased), inputs)
    }

    @Test
    fun leftSendsReleaseAfterCancelledGesture() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        button("Left").performTouchInput { down(center) }
        composeRule.waitForIdle()
        button("Left").performTouchInput { cancel() }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.MoveLeftPressed, Input.MoveLeftReleased), inputs)
    }

    @Test
    fun leftSendsReleaseWhenFingerSlidesOffButton() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        button("Left").performTouchInput { down(center) }
        composeRule.waitForIdle()
        button("Left").performTouchInput { moveTo(Offset(-200f, -200f)) }
        composeRule.waitForIdle()
        button("Left").performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.MoveLeftPressed, Input.MoveLeftReleased), inputs)
    }

    @Test
    fun softDropSendsOnlyPressedWhileHeldAndReleaseOnUp() {
        val inputs = mutableListOf<Input>()
        setButtons(inputs)
        button("Soft drop").performTouchInput { down(center) }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.SoftDropPressed), inputs)
        button("Soft drop").performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.SoftDropPressed, Input.SoftDropReleased), inputs)
    }

    @Test
    fun leftSendsReleaseWhenComposableLeavesCompositionMidPress() {
        val inputs = mutableListOf<Input>()
        var showButtons by mutableStateOf(true)
        composeRule.setContent {
            if (showButtons) {
                ControlButtons(onInput = { inputs += it }, palette = DuskPalette)
            }
        }
        button("Left").performTouchInput { down(center) }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.MoveLeftPressed), inputs)
        composeRule.runOnIdle { showButtons = false }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.MoveLeftPressed, Input.MoveLeftReleased), inputs)
    }

    @Test
    fun releaseGoesToNewCallbackWhenOnInputChangesMidPress() {
        val first = mutableListOf<Input>()
        val second = mutableListOf<Input>()
        var onInputCallback by mutableStateOf<(Input) -> Unit>({ first += it })
        composeRule.setContent {
            ControlButtons(onInput = onInputCallback, palette = DuskPalette)
        }
        button("Left").performTouchInput { down(center) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { onInputCallback = { second += it } }
        composeRule.waitForIdle()
        button("Left").performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(listOf(Input.MoveLeftPressed), first)
        assertEquals(listOf(Input.MoveLeftReleased), second)
    }

    // Layout and style (APP.md section 7).

    @Test
    fun buttonsAppearLeftToRightInSpecOrder() {
        setStyledButtons()
        val lefts = buttonOrder.map { button(it).fetchSemanticsNode().boundsInRoot.left }
        for (i in 1 until lefts.size) {
            assertTrue("${buttonOrder[i]} should sit right of ${buttonOrder[i - 1]}", lefts[i] > lefts[i - 1])
        }
    }

    @Test
    fun eachButtonContainsItsSpecGlyph() {
        setStyledButtons()
        glyphByDescription.forEach { (description, glyph) ->
            button(description).onChildren().filterToOne(hasText(glyph)).assertExists()
        }
    }

    @Test
    fun buttonsAreEqualWidthWithFourDpGapsAndFillTheRowHeight() {
        setStyledButtons()
        val bounds = buttonOrder.map { button(it).fetchSemanticsNode().boundsInRoot }
        bounds.forEach { assertNear(bounds[0].width, it.width, "button widths must be equal") }
        for (i in 1 until bounds.size) {
            assertNear(px(4.dp), bounds[i].left - bounds[i - 1].right, "gap before ${buttonOrder[i]}")
        }
        assertNear(px(72.dp), bounds[0].height, "button height fills the 72.dp row")
    }

    @Test
    fun glyphsUseTwentySpTextInPaletteTextColor() {
        setStyledButtons()
        glyphByDescription.values.forEach { glyph ->
            val style = textLayout(glyph).layoutInput.style
            assertEquals("font size for $glyph", 20.sp, style.fontSize)
            assertEquals("color for $glyph", DuskPalette.text, style.color)
        }
    }

    @Test
    fun buttonFillIsWellBackgroundAndBorderIsWellBorder() {
        setStyledButtons()
        val image = button("Left").captureToImage().asAndroidBitmap()
        // Left edge, mid height: inside the 1.dp border, not under the glyph.
        assertArgbNear(DuskPalette.wellBorder, image.getPixel(1, image.height / 2), "border colour")
        // Upper area, clear of the centred glyph: the fill.
        assertArgbNear(DuskPalette.wellBackground, image.getPixel(image.width / 2, image.height / 5), "fill colour")
    }
}
