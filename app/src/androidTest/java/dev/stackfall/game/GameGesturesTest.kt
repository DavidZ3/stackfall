package dev.stackfall.game

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.stackfall.engine.GameStatus
import dev.stackfall.engine.PieceType
import dev.stackfall.isPlayfieldShown
import dev.stackfall.nav.Routes
import dev.stackfall.nav.StackfallNavHost
import dev.stackfall.startGameFromMenu
import dev.stackfall.ui.theme.StackfallTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Drives the game screen with touch input and checks the resulting game state, so the wiring of
 * `gameGestures` into `GameScreen` is covered without a manual run. See APP.md sections 8 and 12.
 *
 * The frame clock is driven by hand. Touches are placed relative to the gesture area (the middle
 * Row, tagged [GESTURE_AREA_TAG]) or the playfield. The gesture area is as wide as the Row, so its
 * left third starts at the Row's left edge. Its cell width is one tenth of the playfield width.
 */
@RunWith(AndroidJUnit4::class)
class GameGesturesTest {
    /**
     * A plain activity hosting [StackfallNavHost] with a controller the test owns. The game's view
     * model is scoped to its back-stack entry, so the test needs that entry to read the game state.
     */
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController
    private lateinit var viewModel: GameViewModel

    @Before
    fun startGameFromMenuAndMeasureLayout() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            StackfallTheme {
                val controller = rememberNavController()
                navController = controller
                StackfallNavHost(navController = controller)
            }
        }
        composeRule.startGameFromMenu()
        viewModel = ViewModelProvider(navController.getBackStackEntry(Routes.GAME))[GameViewModel::class.java]
        check(composeRule.isPlayfieldShown())
        advanceFramesUntil { viewModel.state.value.status == GameStatus.PLAYING }
        // One frame to measure the playfield (sets the cell size), one to apply the change.
        repeat(SETTLE_FRAMES) { composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS) }
        ensureRotatablePiece()
    }

    @Test
    fun tapOnWellRightOfThirdRotatesClockwise() {
        val before = checkNotNull(viewModel.state.value.active)

        composeRule.onNodeWithTag(PLAYFIELD).performTouchInput {
            down(center)
            advanceEventTime(TAP_HOLD_MS)
            up()
        }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        assertEquals(before.rotation.cw(), checkNotNull(viewModel.state.value.active).rotation)
    }

    @Test
    fun tapOnNextColumnRotatesClockwise() {
        // The NEXT column is in the right two thirds of the gesture area, so the tap rotates clockwise.
        val before = checkNotNull(viewModel.state.value.active)
        val target = centreInGestureArea(composeRule.onNodeWithText("NEXT"))

        composeRule.onNodeWithTag(GESTURE_AREA_TAG).performTouchInput {
            down(target)
            advanceEventTime(TAP_HOLD_MS)
            up()
        }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        assertEquals(before.rotation.cw(), checkNotNull(viewModel.state.value.active).rotation)
    }

    @Test
    fun tapOnHoldColumnRotatesCounterClockwise() {
        // The HOLD column is inside the left third of the gesture area, so the tap rotates counter-clockwise.
        val before = checkNotNull(viewModel.state.value.active)
        val target = centreInGestureArea(composeRule.onNodeWithText("HOLD"))

        composeRule.onNodeWithTag(GESTURE_AREA_TAG).performTouchInput {
            down(target)
            advanceEventTime(TAP_HOLD_MS)
            up()
        }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        assertEquals(before.rotation.ccw(), checkNotNull(viewModel.state.value.active).rotation)
    }

    @Test
    fun tapInLeftThirdOfWellRotatesCounterClockwise() {
        // 20% of the way across the gesture area is in the left third (before 1/3), inside the well.
        val before = checkNotNull(viewModel.state.value.active)
        val area = composeRule.onNodeWithTag(GESTURE_AREA_TAG).fetchSemanticsNode().size

        composeRule.onNodeWithTag(GESTURE_AREA_TAG).performTouchInput {
            down(Offset(area.width * 0.2f, area.height / 2f))
            advanceEventTime(TAP_HOLD_MS)
            up()
        }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        assertEquals(before.rotation.ccw(), checkNotNull(viewModel.state.value.active).rotation)
    }

    @Test
    fun tapInGapAboveGestureAreaIsIgnored() {
        // The gap between the HUD and the Row belongs to the outer Column, not to the gesture area.
        val before = checkNotNull(viewModel.state.value.active)
        val area = composeRule.onNodeWithTag(GESTURE_AREA_TAG).fetchSemanticsNode().size
        val gapY = -COLUMN_GAP_DP * composeRule.activity.resources.displayMetrics.density / 2f

        composeRule.onNodeWithTag(GESTURE_AREA_TAG).performTouchInput {
            down(Offset(area.width / 2f, gapY))
            advanceEventTime(TAP_HOLD_MS)
            up()
        }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        assertEquals(before.rotation, checkNotNull(viewModel.state.value.active).rotation)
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
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        assertEquals(before.x + 3, checkNotNull(viewModel.state.value.active).x)
    }

    @Test
    fun fastDownFlickHardDropsActivePiece() {
        val cell = cellWidthPx()
        val before = viewModel.state.value
        assertNotNull(before.active)

        composeRule.onNodeWithTag(PLAYFIELD).performTouchInput {
            down(center)
            moveTo(center + Offset(0f, cell * 2f), delayMillis = 20)
            moveTo(center + Offset(0f, cell * 4f), delayMillis = 20)
            moveTo(center + Offset(0f, cell * 6f), delayMillis = 20)
            up()
        }
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        val after = viewModel.state.value
        assertTrue("hard drop should award points", after.score > before.score)
        assertTrue("the piece should lock into the board", after.board != before.board)
        assertNotNull("a new piece should spawn", after.active)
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
        composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)

        val after = viewModel.state.value
        assertEquals(before.type, after.hold)
        assertNotNull(after.active)
    }

    /**
     * An O piece never rotates (ENGINE.md), and the first piece of a game is random. The rotation
     * tests therefore start new games until the active piece can rotate. Each restart uses a new seed.
     */
    private fun ensureRotatablePiece() {
        repeat(MAX_RESTARTS) {
            if (checkNotNull(viewModel.state.value.active).type != PieceType.O) return
            composeRule.runOnIdle { viewModel.restart() }
            composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)
        }
        throw AssertionError("no rotatable active piece after $MAX_RESTARTS restarts")
    }

    private fun advanceFramesUntil(condition: () -> Boolean) {
        repeat(MAX_FRAMES) {
            if (condition()) return
            composeRule.mainClock.advanceTimeBy(INPUT_SETTLE_MS)
        }
        assertTrue("condition not met within $MAX_FRAMES frames", condition())
    }

    /** Centre of [node] in px, relative to the top-left corner of the gesture area. */
    private fun centreInGestureArea(node: SemanticsNodeInteraction): Offset {
        val area: Rect = composeRule.onNodeWithTag(GESTURE_AREA_TAG).fetchSemanticsNode().boundsInRoot
        return node.fetchSemanticsNode().boundsInRoot.center - area.topLeft
    }

    private fun cellWidthPx(): Float =
        composeRule.onNodeWithTag(PLAYFIELD).fetchSemanticsNode().size.width / WELL_COLUMNS.toFloat()

    private companion object {
        const val PLAYFIELD = "playfield"
        const val WELL_COLUMNS = 10
        const val DRAG_CELLS = 3.5f
        const val COLUMN_GAP_DP = 8f
        const val TAP_HOLD_MS = 50L
        const val INPUT_SETTLE_MS = 100L
        const val MAX_FRAMES = 120
        const val MAX_RESTARTS = 50
        const val SETTLE_FRAMES = 3
    }
}
