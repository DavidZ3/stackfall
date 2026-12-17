package dev.stackfall.game

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.stackfall.engine.Board
import dev.stackfall.engine.GameSnapshot
import dev.stackfall.engine.GameStatus
import dev.stackfall.ui.theme.DuskPalette
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Renders [Playfield] on a device and checks the pixels of a line-clear flash. The flash is drawn
 * over the well, so a flashed row is much brighter than the same row without it, and a row that
 * was not flashed does not change. Sampled at the middle of each cell, away from the grid lines,
 * with a generous threshold so the test does not depend on exact colours.
 */
@RunWith(AndroidJUnit4::class)
class LineFlashRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val flash = mutableStateOf<LineFlash?>(null)

    @Test
    fun flashedRowIsBrighterThanTheSameRowWithoutTheFlash() {
        composeRule.setContent { PlayfieldUnderTest() }
        composeRule.waitForIdle()
        val before = composeRule.onNodeWithTag("playfield").captureToImage().asAndroidBitmap()

        // Board row 0 is the bottom row, drawn at screen row 19.
        flash.value = LineFlash(rows = listOf(0), startNanos = System.nanoTime(), quad = false)
        composeRule.waitForIdle()
        val after = composeRule.onNodeWithTag("playfield").captureToImage().asAndroidBitmap()

        val cell = before.width / Board.WIDTH.toFloat()
        val flashedRow = (19.5f * cell).toInt()
        val brightnessGain = brightness(after, flashedRow, cell) - brightness(before, flashedRow, cell)
        assertTrue("flashed row should be much brighter, gained $brightnessGain", brightnessGain > 0.2f)
    }

    @Test
    fun rowThatWasNotFlashedDoesNotChange() {
        composeRule.setContent { PlayfieldUnderTest() }
        composeRule.waitForIdle()
        val before = composeRule.onNodeWithTag("playfield").captureToImage().asAndroidBitmap()

        // Board row 10 is screen row 9. Only board row 0 is flashed.
        flash.value = LineFlash(rows = listOf(0), startNanos = System.nanoTime(), quad = false)
        composeRule.waitForIdle()
        val after = composeRule.onNodeWithTag("playfield").captureToImage().asAndroidBitmap()

        val cell = before.width / Board.WIDTH.toFloat()
        val unflashedRow = (9.5f * cell).toInt()
        val change = abs(brightness(after, unflashedRow, cell) - brightness(before, unflashedRow, cell))
        assertTrue("row not in the flash should not change, changed by $change", change < 0.02f)
    }

    @Composable
    private fun PlayfieldUnderTest() {
        Playfield(
            snapshot = { EMPTY_SNAPSHOT },
            palette = DuskPalette,
            modifier = Modifier.size(200.dp, 400.dp),
            flash = { flash.value },
        )
    }

    /** Mean of the red, green and blue channels (0..1) at the centre of one row, across three cells. */
    private fun brightness(bitmap: android.graphics.Bitmap, row: Int, cell: Float): Float {
        val xs = listOf(3.5f, 4.5f, 5.5f).map { (it * cell).toInt() }
        var total = 0f
        for (x in xs) {
            val pixel = bitmap.getPixel(x, row)
            total += (AndroidColor.red(pixel) + AndroidColor.green(pixel) + AndroidColor.blue(pixel)) / (3f * 255f)
        }
        return total / xs.size
    }

    private companion object {
        val EMPTY_SNAPSHOT = GameSnapshot(
            status = GameStatus.PLAYING,
            board = Board.empty(),
            active = null,
            ghost = null,
            hold = null,
            holdAvailable = true,
            next = emptyList(),
            score = 0L,
            level = 1,
            lines = 0,
            combo = 0,
            backToBack = false,
            elapsedMs = 0L,
        )
    }
}
