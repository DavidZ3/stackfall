package dev.stackfall.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.stackfall.engine.Input
import dev.stackfall.input.gameGestures
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests [gameGestures] on its own, in a plain Box, so the cell size and the area size can be set
 * directly. Covers the measurement guard, the restart when the cell size changes, the release of
 * a cancelled gesture, and the rule that only the first pointer counts. See APP.md section 8.
 */
@RunWith(AndroidJUnit4::class)
class GameGesturesModifierTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val recorded = mutableListOf<Input>()
    private val cellWidth = mutableFloatStateOf(0f)

    @Before
    fun manualClock() {
        composeRule.mainClock.autoAdvance = false
    }

    @Test
    fun dragIsIgnoredWhileCellWidthIsNotMeasured() {
        setHost(width = HOST_WIDTH)

        composeRule.onNodeWithTag(HOST_TAG).performTouchInput { dragRight(cells = 3.5f) }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        assertEquals(emptyList<Input>(), recorded)
    }

    @Test
    fun dragMovesThreeColumnsAfterCellWidthIsMeasured() {
        setHost(width = HOST_WIDTH)
        composeRule.runOnIdle { cellWidth.floatValue = CELL_PX }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        composeRule.onNodeWithTag(HOST_TAG).performTouchInput { dragRight(cells = 3.5f) }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        assertEquals(rightMoves(count = 3), recorded)
    }

    @Test
    fun dragIsIgnoredWhenAreaIsNarrowerThan10Px() {
        setHost(width = NARROW_WIDTH)
        composeRule.runOnIdle { cellWidth.floatValue = CELL_PX }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        composeRule.onNodeWithTag(HOST_TAG).performTouchInput { dragRight(cells = 3.5f) }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        assertEquals(emptyList<Input>(), recorded)
    }

    @Test
    fun cancelledGestureReleasesHeldSoftDrop() {
        setHost(width = HOST_WIDTH)
        composeRule.runOnIdle { cellWidth.floatValue = CELL_PX }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        composeRule.onNodeWithTag(HOST_TAG).performTouchInput {
            down(center)
            moveTo(center + Offset(0f, CELL_PX * 3f), delayMillis = 16)
        }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)
        assertEquals(listOf(Input.SoftDropPressed), recorded)

        // Changing the cell size restarts the pointer input while the finger is still down.
        composeRule.runOnIdle { cellWidth.floatValue = CELL_PX * 2f }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        assertEquals(listOf(Input.SoftDropPressed, Input.SoftDropReleased), recorded)
    }

    @Test
    fun secondPointerDoesNotChangeTheFirstPointersGesture() {
        setHost(width = HOST_WIDTH)
        composeRule.runOnIdle { cellWidth.floatValue = CELL_PX }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        // Pointer 1 is the tracked one (it goes down first). Pointer 0 is the intruder: it has the
        // lower id, so it comes first in the event's change list, and it drags five cells right.
        composeRule.onNodeWithTag(HOST_TAG).performTouchInput {
            down(1, center)
            down(0, center + Offset(0f, CELL_PX * 2f))
            move()
            moveTo(0, center + Offset(CELL_PX * 5f, CELL_PX * 2f))
            move()
            moveTo(1, center + Offset(CELL_PX * 3.5f, 0f))
            move()
            up(0)
            move()
            up(1)
        }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        assertEquals(rightMoves(count = 3), recorded)
    }

    @Test
    fun dragUsesDensityForSlopAtDensity1() {
        setHost(width = HOST_WIDTH, density = 1f)
        composeRule.runOnIdle { cellWidth.floatValue = SLOP_CELL_PX }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        composeRule.onNodeWithTag(HOST_TAG).performTouchInput { dragRight(px = SLOP_DRAG_PX, durationMs = SLOW_DRAG_MS) }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        // 13 px is past the 12 dp slop at density 1, so the axis locks and one cell step is taken.
        assertEquals(rightMoves(count = 1), recorded)
    }

    @Test
    fun dragUsesDensityForSlopAtDensity3() {
        setHost(width = HOST_WIDTH, density = 3f)
        composeRule.runOnIdle { cellWidth.floatValue = SLOP_CELL_PX }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        composeRule.onNodeWithTag(HOST_TAG).performTouchInput { dragRight(px = SLOP_DRAG_PX, durationMs = SLOW_DRAG_MS) }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        // The same 13 px is short of the 36 px slop at density 3, so the drag never commits.
        assertEquals(emptyList<Input>(), recorded)
    }

    @Test
    fun flickUsesDensityForVelocityAtDensity1() {
        setHost(width = HOST_WIDTH, density = 1f)
        composeRule.runOnIdle { cellWidth.floatValue = CELL_PX }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        composeRule.onNodeWithTag(HOST_TAG).performTouchInput { dragDown(px = FLICK_DRAG_PX, durationMs = FLICK_MS) }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        // 100 px is 100 dp at density 1: past the 48 dp distance and the 1500 dp/s velocity (2000 dp/s).
        assertEquals(listOf(Input.SoftDropPressed, Input.SoftDropReleased, Input.HardDrop), recorded)
    }

    @Test
    fun flickUsesDensityForVelocityAtDensity3() {
        setHost(width = HOST_WIDTH, density = 3f)
        composeRule.runOnIdle { cellWidth.floatValue = CELL_PX }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        composeRule.onNodeWithTag(HOST_TAG).performTouchInput { dragDown(px = FLICK_DRAG_PX, durationMs = FLICK_MS) }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        // The same 100 px is 33 dp at density 3: short of the 48 dp distance, so no hard drop.
        assertEquals(listOf(Input.SoftDropPressed, Input.SoftDropReleased), recorded)
    }

    private fun setHost(width: Dp, density: Float? = null) {
        val host: @Composable () -> Unit = {
            Box(
                Modifier
                    .testTag(HOST_TAG)
                    .size(width = width, height = HOST_HEIGHT)
                    .gameGestures(cellWidth.floatValue) { recorded += it },
            )
        }
        composeRule.setContent {
            if (density == null) {
                host()
            } else {
                CompositionLocalProvider(LocalDensity provides Density(density)) { host() }
            }
        }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)
    }

    private fun rightMoves(count: Int): List<Input> =
        List(count) { listOf(Input.MoveRightPressed, Input.MoveRightReleased) }.flatten()

    private fun androidx.compose.ui.test.TouchInjectionScope.dragRight(cells: Float) {
        down(center)
        moveTo(center + Offset(CELL_PX * cells, 0f), delayMillis = 16)
        up()
    }

    private fun androidx.compose.ui.test.TouchInjectionScope.dragRight(px: Float, durationMs: Long) {
        down(center)
        moveTo(center + Offset(px, 0f), delayMillis = durationMs)
        up()
    }

    private fun androidx.compose.ui.test.TouchInjectionScope.dragDown(px: Float, durationMs: Long) {
        down(center)
        moveTo(center + Offset(0f, px), delayMillis = durationMs)
        up()
    }

    private companion object {
        const val HOST_TAG = "gestureHost"
        const val CELL_PX = 50f
        const val SLOP_CELL_PX = 10f
        const val SLOP_DRAG_PX = 13f
        const val SLOW_DRAG_MS = 400L
        const val FLICK_DRAG_PX = 100f
        const val FLICK_MS = 50L
        const val INPUT_SETTLE_MS = 100L
        val HOST_WIDTH: Dp = 300.dp
        val NARROW_WIDTH: Dp = 2.dp
        val HOST_HEIGHT: Dp = 300.dp
    }
}
