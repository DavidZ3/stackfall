package dev.stackfall.game

import android.graphics.Bitmap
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
import androidx.test.platform.app.InstrumentationRegistry
import dev.stackfall.engine.Board
import dev.stackfall.engine.GameSnapshot
import dev.stackfall.engine.GameStatus
import dev.stackfall.ui.theme.DuskPalette
import kotlin.math.abs
import org.junit.Test
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith

/**
 * Draws [PlayfieldCanvas] with a fixed clock and checks the pixels of the flash against the blend
 * that APP.md and the issue describe: white over a flashed row at the flash alpha, and the accent
 * outline around the well for a quad. The clock is fixed, so the alpha is exact (0.36 at 100 ms)
 * and the result does not depend on how long the emulator takes to draw.
 *
 * Sampled pixels are at the centre of a cell (away from the 1 px grid lines), or at a dp offset
 * from the well edge for the outline. The tolerance covers 8-bit rounding only.
 */
@RunWith(AndroidJUnit4::class)
class LineFlashRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val flash = mutableStateOf<LineFlash?>(null)

    @Test
    fun flashedRowIsWhiteBlendedAtTheFlashAlpha() {
        val before = captureWell(flash = null)
        val after = captureWell(flash = LineFlash(rows = listOf(0), startNanos = 0L, quad = false))

        val cell = before.width / Board.WIDTH.toFloat()
        // Board row 0 is the bottom row, at screen row 19.
        val centre = Sample(x = 4.5f * cell, y = 19.5f * cell)
        val expected = pixel(before, centre).mix(WHITE, FLASH_ALPHA_AT_100_MS)
        assertNear(expected, pixel(after, centre), TOLERANCE, "flashed row")
    }

    @Test
    fun rowThatWasNotFlashedDoesNotChange() {
        val before = captureWell(flash = null)
        val after = captureWell(flash = LineFlash(rows = listOf(0), startNanos = 0L, quad = false))

        val cell = before.width / Board.WIDTH.toFloat()
        // Board row 10 is screen row 9. Only board row 0 is flashed.
        val centre = Sample(x = 4.5f * cell, y = 9.5f * cell)
        assertNear(pixel(before, centre), pixel(after, centre), UNCHANGED_TOLERANCE, "row not in the flash")
    }

    @Test
    fun quadClearOutlinesTheWellInTheAccentColour() {
        val before = captureWell(flash = null)
        val after = captureWell(flash = LineFlash(rows = listOf(0, 1, 2, 3), startNanos = 0L, quad = true))

        val density = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
        // Row 9 is not flashed, so the outline is the only change. 1.5 dp is inside the 4 dp stroke
        // (which reaches 2 dp from the edge), and the 2 dp well border reaches only 1 dp.
        val row = Sample(x = 1.5f * density, y = 9.5f * (before.width / Board.WIDTH.toFloat()))
        val accent = Rgb(DuskPalette.accent.red, DuskPalette.accent.green, DuskPalette.accent.blue)
        assertNear(pixel(before, row).mix(accent, FLASH_ALPHA_AT_100_MS), pixel(after, row), TOLERANCE, "accent outline")
    }

    @Test
    fun outlineStopsAtFourDpFromTheEdge() {
        val before = captureWell(flash = null)
        val after = captureWell(flash = LineFlash(rows = listOf(0, 1, 2, 3), startNanos = 0L, quad = true))

        val density = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
        // 3 dp is past the 2 dp reach of a 4 dp stroke centred on the edge, so it must not change.
        val beyond = Sample(x = 3f * density, y = 9.5f * (before.width / Board.WIDTH.toFloat()))
        assertNear(pixel(before, beyond), pixel(after, beyond), UNCHANGED_TOLERANCE, "outline beyond 4 dp stroke")
    }

    @Test
    fun aClearThatIsNotAQuadDoesNotOutlineTheWell() {
        val before = captureWell(flash = null)
        val after = captureWell(flash = LineFlash(rows = listOf(0, 1, 2), startNanos = 0L, quad = false))

        val density = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
        val edge = Sample(x = 1.5f * density, y = 9.5f * (before.width / Board.WIDTH.toFloat()))
        assertNear(pixel(before, edge), pixel(after, edge), UNCHANGED_TOLERANCE, "outline for a non-quad")
    }

    @Before
    fun setUp() {
        composeRule.setContent { PlayfieldUnderTest() }
    }

    /** Sets the flash, lets the well redraw, and returns the screenshot of the well. */
    private fun captureWell(flash: LineFlash?): Bitmap {
        this.flash.value = flash
        composeRule.waitForIdle()
        return composeRule.onNodeWithTag("playfield").captureToImage().asAndroidBitmap()
    }

    @Composable
    private fun PlayfieldUnderTest() {
        PlayfieldCanvas(
            snapshot = { EMPTY_SNAPSHOT },
            palette = DuskPalette,
            modifier = Modifier.size(200.dp, 400.dp),
            showGhost = true,
            flash = { flash.value },
            nanoTime = { CLOCK_NANOS },
        )
    }

    private data class Sample(val x: Float, val y: Float)

    private data class Rgb(val r: Float, val g: Float, val b: Float) {
        fun mix(to: Rgb, amount: Float) = Rgb(r + (to.r - r) * amount, g + (to.g - g) * amount, b + (to.b - b) * amount)
    }

    private fun pixel(bitmap: Bitmap, sample: Sample): Rgb {
        val argb = bitmap.getPixel(sample.x.toInt(), sample.y.toInt())
        return Rgb(AndroidColor.red(argb) / 255f, AndroidColor.green(argb) / 255f, AndroidColor.blue(argb) / 255f)
    }

    private fun assertNear(expected: Rgb, actual: Rgb, tolerance: Float, what: String) {
        val diff = maxOf(abs(expected.r - actual.r), abs(expected.g - actual.g), abs(expected.b - actual.b))
        assertTrue("$what: expected $expected, got $actual (max channel difference $diff)", diff <= tolerance)
    }

    private companion object {
        /** The frame clock for the render: a flash that started at 0 is 100 ms old, so alpha is 0.36. */
        const val CLOCK_NANOS = 100_000_000L

        /** 0.6 * (1 - 100 / 250), from the issue. */
        const val FLASH_ALPHA_AT_100_MS = 0.36f

        /** 8-bit rounding is about 0.004 per channel, so this allows a few levels of slack. */
        const val TOLERANCE = 0.03f

        /** Pixels that must not change should match almost exactly. */
        const val UNCHANGED_TOLERANCE = 0.01f

        val WHITE = Rgb(1f, 1f, 1f)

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
