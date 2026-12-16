package dev.stackfall.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.stackfall.MainActivity
import dev.stackfall.engine.GameStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Drives the game screen with touch input and checks the resulting game state, so the wiring of
 * `gameGestures` into `GameScreen` is covered without a manual run. See APP.md sections 8 and 12.
 *
 * The frame clock is driven by hand. Touches are placed relative to the playfield, which lies
 * inside the gesture area. Its cell width is one tenth of its measured width.
 */
@RunWith(AndroidJUnit4::class)
class GameGesturesTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private lateinit var viewModel: GameViewModel

    @Before
    fun startGameAndMeasureLayout() {
        composeRule.mainClock.autoAdvance = false
        viewModel = ViewModelProvider(composeRule.activity)[GameViewModel::class.java]
        advanceFramesUntil { viewModel.state.value.status == GameStatus.PLAYING }
        // One frame to measure the playfield (sets the cell size), one to apply the change.
        repeat(SETTLE_FRAMES) { composeRule.mainClock.advanceTimeByFrame() }
    }

    @Test
    fun tapOnGestureAreaRotatesActivePieceClockwise() {
        val before = checkNotNull(viewModel.state.value.active)

        composeRule.onNodeWithTag(PLAYFIELD).performTouchInput {
            down(center)
            up()
        }
        composeRule.mainClock.advanceTimeByFrame()

        val after = checkNotNull(viewModel.state.value.active)
        assertEquals(before.rotation.cw(), after.rotation)
    }

    @Test
    fun horizontalDragOfThreeCellsMovesActivePieceThreeColumns() {
        val cell = cellWidthPx()
        val before = checkNotNull(viewModel.state.value.active)

        composeRule.onNodeWithTag(PLAYFIELD).performTouchInput {
            down(center)
            moveTo(center + Offset(cell * DRAG_CELLS, 0f), delayMillis = 16)
            up()
        }
        composeRule.mainClock.advanceTimeByFrame()

        val after = checkNotNull(viewModel.state.value.active)
        assertEquals(before.x + 3, after.x)
    }

    @Test
    fun fastDownFlickHardDropsActivePiece() {
        val cell = cellWidthPx()
        val before = viewModel.state.value
        assertNotEquals(null, before.active)

        composeRule.onNodeWithTag(PLAYFIELD).performTouchInput {
            down(center)
            moveTo(center + Offset(0f, cell * 2f), delayMillis = 20)
            moveTo(center + Offset(0f, cell * 4f), delayMillis = 20)
            moveTo(center + Offset(0f, cell * 6f), delayMillis = 20)
            up()
        }
        composeRule.mainClock.advanceTimeByFrame()

        val after = viewModel.state.value
        assertTrue("hard drop should award points", after.score > before.score)
        assertTrue("the piece should lock into the board", after.board != before.board)
        assertNotEquals("a new piece should spawn", null, after.active)
    }

    @Test
    fun fastUpFlickHoldsActivePiece() {
        val cell = cellWidthPx()
        val before = checkNotNull(viewModel.state.value.active)

        composeRule.onNodeWithTag(PLAYFIELD).performTouchInput {
            down(center)
            moveTo(center + Offset(0f, -cell * 2f), delayMillis = 20)
            moveTo(center + Offset(0f, -cell * 4f), delayMillis = 20)
            moveTo(center + Offset(0f, -cell * 6f), delayMillis = 20)
            up()
        }
        composeRule.mainClock.advanceTimeByFrame()

        val after = viewModel.state.value
        assertEquals(before.type, after.hold)
        assertNotEquals(null, after.active)
    }

    private fun advanceFramesUntil(condition: () -> Boolean) {
        repeat(MAX_FRAMES) {
            if (condition()) return
            composeRule.mainClock.advanceTimeByFrame()
        }
        assertTrue("condition not met within $MAX_FRAMES frames", condition())
    }

    private fun cellWidthPx(): Float =
        composeRule.onNodeWithTag(PLAYFIELD).fetchSemanticsNode().size.width / WELL_COLUMNS.toFloat()

    private companion object {
        const val PLAYFIELD = "playfield"
        const val WELL_COLUMNS = 10
        const val DRAG_CELLS = 3.5f
        const val MAX_FRAMES = 120
        const val SETTLE_FRAMES = 3
    }
}
