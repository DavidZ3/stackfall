package dev.stackfall.input

import dev.stackfall.engine.Input
import dev.stackfall.engine.Input.HardDrop
import dev.stackfall.engine.Input.Hold
import dev.stackfall.engine.Input.MoveLeftPressed
import dev.stackfall.engine.Input.MoveLeftReleased
import dev.stackfall.engine.Input.MoveRightPressed
import dev.stackfall.engine.Input.MoveRightReleased
import dev.stackfall.engine.Input.RotateCcw
import dev.stackfall.engine.Input.RotateCw
import dev.stackfall.engine.Input.SoftDropPressed
import dev.stackfall.engine.Input.SoftDropReleased
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit tests for [GestureController] at width 400 px, cell width 40 px, density 2.
 * That gives slop 24 px, soft-drop start 48 px, flick distance 96 px and flick velocity 3 px/ms.
 */
class GestureControllerTest {

    private fun controller() = GestureController(widthPx = 400f, cellWidthPx = 40f, density = 2f)

    // Construction

    @Test(expected = IllegalArgumentException::class)
    fun zeroWidthIsRejected() {
        GestureController(widthPx = 0f, cellWidthPx = 40f, density = 2f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeWidthIsRejected() {
        GestureController(widthPx = -400f, cellWidthPx = 40f, density = 2f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroCellWidthIsRejected() {
        GestureController(widthPx = 400f, cellWidthPx = 0f, density = 2f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeCellWidthIsRejected() {
        GestureController(widthPx = 400f, cellWidthPx = -40f, density = 2f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroDensityIsRejected() {
        GestureController(widthPx = 400f, cellWidthPx = 40f, density = 0f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeDensityIsRejected() {
        GestureController(widthPx = 400f, cellWidthPx = 40f, density = -2f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun nanWidthIsRejected() {
        GestureController(widthPx = Float.NaN, cellWidthPx = 40f, density = 2f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun nanCellWidthIsRejected() {
        GestureController(widthPx = 400f, cellWidthPx = Float.NaN, density = 2f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun nanDensityIsRejected() {
        GestureController(widthPx = 400f, cellWidthPx = 40f, density = Float.NaN)
    }

    @Test
    fun oneBySizeIsAccepted() {
        val c = GestureController(widthPx = 1f, cellWidthPx = 1f, density = 0.5f)
        assertEquals(emptyList<Input>(), c.onDown(0f, 0f, 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun widthJustBelowOnePxIsRejected() {
        GestureController(widthPx = 0.999f, cellWidthPx = 1f, density = 0.5f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun cellWidthJustBelowOnePxIsRejected() {
        GestureController(widthPx = 400f, cellWidthPx = 0.999f, density = 0.5f)
    }

    // Taps

    @Test
    fun tapRightSideRotatesClockwise() {
        val c = controller()
        val out = c.onDown(300f, 500f, 0) + c.onUp(301f, 500f, 100)
        assertEquals(listOf<Input>(RotateCw), out)
    }

    @Test
    fun tapLeftThirdRotatesCounterClockwise() {
        val c = controller()
        val out = c.onDown(50f, 500f, 0) + c.onUp(50f, 500f, 100)
        assertEquals(listOf<Input>(RotateCcw), out)
    }

    @Test
    fun tapJustInsideLeftThirdRotatesCounterClockwise() {
        val c = controller()
        val out = c.onDown(133f, 500f, 0) + c.onUp(133f, 500f, 100)
        assertEquals(listOf<Input>(RotateCcw), out)
    }

    @Test
    fun tapJustOutsideLeftThirdRotatesClockwise() {
        val c = controller()
        val out = c.onDown(134f, 500f, 0) + c.onUp(134f, 500f, 100)
        assertEquals(listOf<Input>(RotateCw), out)
    }

    @Test
    fun tapStartingExactlyAtOneThirdRotatesClockwise() {
        val c = GestureController(widthPx = 300f, cellWidthPx = 40f, density = 2f)
        val out = c.onDown(100f, 500f, 0) + c.onUp(100f, 500f, 100)
        assertEquals(listOf<Input>(RotateCw), out)
    }

    @Test
    fun tapSideIsDecidedByStartXNotEndX() {
        val c = controller()
        val out = c.onDown(130f, 500f, 0) + c.onUp(140f, 500f, 100)
        assertEquals(listOf<Input>(RotateCcw), out)
    }

    @Test
    fun tapAtExactlyTapMaxTimeRotates() {
        val c = controller()
        val out = c.onDown(300f, 500f, 0) + c.onUp(300f, 500f, 250)
        assertEquals(listOf<Input>(RotateCw), out)
    }

    @Test
    fun tapOneMsOverTapMaxDoesNotRotate() {
        val c = controller()
        val out = c.onDown(300f, 500f, 0) + c.onUp(300f, 500f, 251)
        assertEquals(emptyList<Input>(), out)
    }

    @Test
    fun longPressIsNotATap() {
        val c = controller()
        val out = c.onDown(300f, 500f, 0) + c.onUp(300f, 500f, 400)
        assertEquals(emptyList<Input>(), out)
    }

    @Test
    fun jitterUnderSlopIsStillATap() {
        val c = controller()
        val out = c.onDown(300f, 500f, 0) + c.onMove(310f, 505f, 50) + c.onUp(305f, 500f, 120)
        assertEquals(listOf<Input>(RotateCw), out)
    }

    // Axis lock and slop

    @Test
    fun exactlySlopDistanceLocksAxis() {
        val c = controller()
        val out = c.onDown(200f, 300f, 0) + c.onMove(224f, 300f, 10) + c.onUp(224f, 300f, 100)
        assertEquals(emptyList<Input>(), out)
    }

    @Test
    fun diagonalBelowSlopDoesNotLockAxisAndStaysATap() {
        val c = controller()
        val out = c.onDown(200f, 300f, 0) + c.onMove(216f, 316f, 10) + c.onUp(216f, 316f, 100)
        assertEquals(listOf<Input>(RotateCw), out)
    }

    @Test
    fun diagonalJustAboveSlopLocksAxis() {
        val c = controller()
        val out = c.onDown(200f, 300f, 0) + c.onMove(217f, 317f, 10) + c.onUp(217f, 317f, 100)
        assertEquals(emptyList<Input>(), out)
    }

    @Test
    fun tieBetweenAxesGoesHorizontal() {
        val c = controller()
        assertEquals(emptyList<Input>(), c.onDown(200f, 300f, 0) + c.onMove(230f, 330f, 10))
        assertEquals(
            listOf<Input>(MoveRightPressed, MoveRightReleased),
            c.onMove(270f, 330f, 20),
        )
    }

    @Test
    fun horizontalMovesWaitForAxisLockWithLargeSlop() {
        val c = GestureController(widthPx = 400f, cellWidthPx = 40f, density = 4f)
        assertEquals(emptyList<Input>(), c.onDown(100f, 500f, 0) + c.onMove(145f, 500f, 10))
        assertEquals(
            listOf<Input>(MoveRightPressed, MoveRightReleased),
            c.onMove(148f, 500f, 20),
        )
    }

    @Test
    fun verticalLockIgnoresSidewaysDrag() {
        val c = controller()
        assertEquals(emptyList<Input>(), c.onDown(200f, 300f, 0) + c.onMove(200f, 330f, 10))
        assertEquals(emptyList<Input>(), c.onMove(400f, 330f, 20))
    }

    @Test
    fun axisLockIgnoresVerticalMovementAfterHorizontalLock() {
        val c = controller()
        c.onDown(100f, 500f, 0)
        c.onMove(150f, 500f, 20)
        assertEquals(emptyList<Input>(), c.onMove(150f, 700f, 40))
    }

    @Test
    fun fastSidewaysDragLockedHorizontalCannotHardDrop() {
        val c = controller()
        assertEquals(
            listOf<Input>(MoveRightPressed, MoveRightReleased),
            c.onDown(100f, 500f, 0) + c.onMove(150f, 500f, 20),
        )
        assertEquals(emptyList<Input>(), c.onUp(150f, 700f, 60))
    }

    // Horizontal drag

    @Test
    fun dragRightTwoCells() {
        val c = controller()
        assertEquals(emptyList<Input>(), c.onDown(100f, 500f, 0) + c.onMove(120f, 500f, 10))
        assertEquals(
            listOf<Input>(MoveRightPressed, MoveRightReleased),
            c.onMove(150f, 500f, 20),
        )
        assertEquals(
            listOf<Input>(MoveRightPressed, MoveRightReleased),
            c.onMove(185f, 500f, 30),
        )
        assertEquals(emptyList<Input>(), c.onUp(185f, 500f, 40))
    }

    @Test
    fun fastDragRightThreeCellsInOneMove() {
        val c = controller()
        val out = c.onDown(100f, 500f, 0) + c.onMove(230f, 500f, 20)
        assertEquals(
            listOf<Input>(
                MoveRightPressed, MoveRightReleased,
                MoveRightPressed, MoveRightReleased,
                MoveRightPressed, MoveRightReleased,
            ),
            out,
        )
    }

    @Test
    fun dragRightExactlyOneCellEmitsOnePairAndThirtyNineEmitsNone() {
        val c = controller()
        assertEquals(emptyList<Input>(), c.onDown(100f, 500f, 0) + c.onMove(139f, 500f, 10))
        assertEquals(
            listOf<Input>(MoveRightPressed, MoveRightReleased),
            c.onMove(140f, 500f, 20),
        )
    }

    @Test
    fun dragLeftExactlyOneCellEmitsOnePairAndThirtyNineEmitsNone() {
        val c = controller()
        assertEquals(emptyList<Input>(), c.onDown(200f, 500f, 0) + c.onMove(161f, 500f, 10))
        assertEquals(
            listOf<Input>(MoveLeftPressed, MoveLeftReleased),
            c.onMove(160f, 500f, 20),
        )
    }

    @Test
    fun halfCellDragEmitsNothing() {
        val c = controller()
        assertEquals(emptyList<Input>(), c.onDown(100f, 500f, 0) + c.onMove(125f, 500f, 10))
    }

    @Test
    fun fastDragLeftThreeCellsInOneMove() {
        val c = controller()
        val out = c.onDown(300f, 500f, 0) + c.onMove(170f, 500f, 20)
        assertEquals(
            listOf<Input>(
                MoveLeftPressed, MoveLeftReleased,
                MoveLeftPressed, MoveLeftReleased,
                MoveLeftPressed, MoveLeftReleased,
            ),
            out,
        )
    }

    // Soft drop

    @Test
    fun slowSoftDrop() {
        val c = controller()
        assertEquals(emptyList<Input>(), c.onDown(200f, 300f, 0) + c.onMove(200f, 330f, 50))
        assertEquals(listOf<Input>(SoftDropPressed), c.onMove(200f, 360f, 100))
        assertEquals(listOf<Input>(SoftDropReleased), c.onUp(200f, 370f, 400))
    }

    @Test
    fun upwardSlowDragNeverStartsSoftDrop() {
        val c = controller()
        val out = c.onDown(200f, 500f, 0) +
            c.onMove(200f, 480f, 10) +
            c.onMove(200f, 460f, 20) +
            c.onMove(200f, 440f, 30)
        assertEquals(emptyList<Input>(), out)
    }

    @Test
    fun softDropPressedOnlyOnce() {
        val c = controller()
        assertEquals(listOf<Input>(SoftDropPressed), c.onDown(200f, 300f, 0) + c.onMove(200f, 350f, 10))
        assertEquals(emptyList<Input>(), c.onMove(200f, 380f, 20))
    }

    @Test
    fun softDropStartsAtExactlyFortyEightPx() {
        val c = controller()
        assertEquals(emptyList<Input>(), c.onDown(200f, 300f, 0) + c.onMove(200f, 347f, 10))
        assertEquals(listOf<Input>(SoftDropPressed), c.onMove(200f, 348f, 20))
    }

    // Flicks

    @Test
    fun flickDownHardDrops() {
        val c = controller()
        assertEquals(emptyList<Input>(), c.onDown(200f, 300f, 0) + c.onMove(200f, 330f, 10))
        assertEquals(listOf<Input>(SoftDropPressed), c.onMove(200f, 400f, 30))
        assertEquals(listOf<Input>(SoftDropReleased, HardDrop), c.onUp(200f, 500f, 50))
    }

    @Test
    fun flickUpHolds() {
        val c = controller()
        val out = c.onDown(200f, 500f, 0) + c.onMove(200f, 470f, 10) + c.onUp(200f, 350f, 40)
        assertEquals(listOf<Input>(Hold), out)
    }

    @Test
    fun shortFlickIsIgnored() {
        val c = controller()
        val out = c.onDown(200f, 500f, 0) + c.onMove(200f, 470f, 5) + c.onUp(200f, 440f, 10)
        assertEquals(emptyList<Input>(), out)
    }

    @Test
    fun slowLongDragDownIsNotAFlick() {
        val c = controller()
        val out = c.onDown(200f, 300f, 1000) +
            c.onMove(200f, 340f, 1040) +
            c.onMove(200f, 380f, 1080) +
            c.onUp(200f, 420f, 1120)
        assertEquals(listOf<Input>(SoftDropPressed, SoftDropReleased), out)
    }

    @Test
    fun slowLongDragUpIsNotAHold() {
        val c = controller()
        val out = c.onDown(200f, 500f, 1000) +
            c.onMove(200f, 460f, 1040) +
            c.onMove(200f, 420f, 1080) +
            c.onUp(200f, 380f, 1120)
        assertEquals(emptyList<Input>(), out)
    }

    @Test
    fun flickDownAtExactlyFortyEightDpAndThreePxPerMsHardDrops() {
        val c = controller()
        val out = c.onDown(200f, 300f, 1000) + c.onMove(200f, 350f, 1016) + c.onUp(200f, 396f, 1032)
        assertEquals(listOf<Input>(SoftDropPressed, SoftDropReleased, HardDrop), out)
    }

    @Test
    fun flickDownJustUnderFortyEightDpDoesNotHardDrop() {
        val c = controller()
        val out = c.onDown(200f, 300f, 1000) + c.onMove(200f, 350f, 1016) + c.onUp(200f, 394f, 1024)
        assertEquals(listOf<Input>(SoftDropPressed, SoftDropReleased), out)
    }

    @Test
    fun flickDownAtTwoPxPerMsDoesNotHardDrop() {
        val c = controller()
        val out = c.onDown(200f, 300f, 1000) + c.onMove(200f, 350f, 1016) + c.onUp(200f, 396f, 1048)
        assertEquals(listOf<Input>(SoftDropPressed, SoftDropReleased), out)
    }

    @Test
    fun flickUpAtExactlyFortyEightDpAndThreePxPerMsHolds() {
        val c = controller()
        val out = c.onDown(200f, 500f, 1000) + c.onMove(200f, 450f, 1016) + c.onUp(200f, 404f, 1032)
        assertEquals(listOf<Input>(Hold), out)
    }

    @Test
    fun zeroElapsedTimeDoesNotFlick() {
        val c = controller()
        val out = c.onDown(200f, 300f, 1000) + c.onMove(200f, 400f, 1000) + c.onUp(200f, 500f, 1000)
        assertEquals(listOf<Input>(SoftDropPressed, SoftDropReleased), out)
    }

    @Test
    fun flickDistanceIsMeasuredFromStartNotFromWindowOldest() {
        val c = controller()
        val out = c.onDown(200f, 300f, 0) + c.onMove(200f, 340f, 100) + c.onUp(200f, 410f, 120)
        assertEquals(listOf<Input>(HardDrop), out)
    }

    @Test
    fun velocityWindowIsTheLastHundredMs() {
        val c = controller()
        val out = c.onDown(200f, 100f, 0) +
            c.onMove(200f, 200f, 100) +
            c.onMove(200f, 300f, 200) +
            c.onMove(200f, 400f, 300) +
            c.onMove(200f, 400f, 400) +
            c.onUp(200f, 720f, 500)
        assertEquals(listOf<Input>(SoftDropPressed, SoftDropReleased, HardDrop), out)
    }

    @Test
    fun pauseBeforeLiftMeansNoFlick() {
        val c = controller()
        val out = c.onDown(200f, 300f, 0) +
            c.onMove(200f, 400f, 20) +
            c.onMove(200f, 500f, 40) +
            c.onUp(200f, 500f, 200)
        assertEquals(listOf<Input>(SoftDropPressed, SoftDropReleased), out)
    }

    @Test
    fun upPointCountsTowardVelocity() {
        val c = controller()
        val out = c.onDown(200f, 300f, 0) + c.onMove(200f, 330f, 50) + c.onUp(200f, 500f, 60)
        assertEquals(listOf<Input>(HardDrop), out)
    }

    @Test
    fun downPointCountsTowardVelocity() {
        val c = controller()
        val out = c.onDown(200f, 300f, 0) + c.onMove(200f, 330f, 50) + c.onUp(200f, 420f, 80)
        assertEquals(emptyList<Input>(), out)
    }

    @Test
    fun movePointCountsTowardVelocity() {
        val c = controller()
        val out = c.onDown(200f, 300f, 0) + c.onMove(200f, 330f, 50) + c.onUp(200f, 560f, 120)
        assertEquals(listOf<Input>(HardDrop), out)
    }

    // Cancel, up and state reset

    @Test
    fun cancelWithoutSoftDropEmitsNothing() {
        val c = controller()
        assertEquals(emptyList<Input>(), c.onDown(200f, 300f, 0) + c.onCancel())
    }

    @Test
    fun cancelReleasesSoftDropOnce() {
        val c = controller()
        assertEquals(listOf<Input>(SoftDropPressed), c.onDown(200f, 300f, 0) + c.onMove(200f, 350f, 10))
        assertEquals(listOf<Input>(SoftDropReleased), c.onCancel())
        assertEquals(emptyList<Input>(), c.onCancel())
        assertEquals(emptyList<Input>(), c.onDown(200f, 300f, 1000) + c.onUp(200f, 300f, 2000))
    }

    @Test
    fun upEndsGestureSoCancelAfterUpEmitsNothing() {
        val c = controller()
        assertEquals(listOf<Input>(SoftDropPressed), c.onDown(200f, 300f, 0) + c.onMove(200f, 350f, 10))
        assertEquals(listOf<Input>(SoftDropReleased), c.onUp(200f, 400f, 100))
        assertEquals(emptyList<Input>(), c.onCancel())
    }

    @Test
    fun secondGestureStartsClean() {
        val c = controller()
        c.onDown(200f, 300f, 0)
        c.onMove(200f, 330f, 10)
        c.onMove(200f, 400f, 30)
        c.onUp(200f, 500f, 50)
        val out = c.onDown(300f, 500f, 100) + c.onUp(301f, 500f, 200)
        assertEquals(listOf<Input>(RotateCw), out)
    }

    @Test
    fun secondTapTimingUsesItsOwnStart() {
        val c = controller()
        assertEquals(listOf<Input>(RotateCw), c.onDown(200f, 300f, 0) + c.onUp(200f, 300f, 100))
        assertEquals(listOf<Input>(RotateCw), c.onDown(300f, 500f, 1000) + c.onUp(300f, 500f, 1100))
    }

    @Test
    fun newGestureDoesNotInheritVelocitySamplesFromCancelledGesture() {
        val c = controller()
        c.onDown(200f, 100f, 1000)
        assertEquals(listOf<Input>(SoftDropPressed), c.onMove(200f, 200f, 1020))
        assertEquals(listOf<Input>(SoftDropReleased), c.onCancel())
        val out = c.onDown(200f, 500f, 1030) +
            c.onMove(200f, 530f, 1040) +
            c.onMove(200f, 560f, 1060) +
            c.onUp(200f, 600f, 1090)
        assertEquals(listOf<Input>(SoftDropPressed, SoftDropReleased), out)
    }

    @Test
    fun flickDownJustUnderFifteenHundredDpPerSDoesNotHardDrop() {
        val c = controller()
        val out = c.onDown(200f, 300f, 1000) + c.onMove(200f, 350f, 1016) + c.onUp(200f, 396f, 1033)
        assertEquals(listOf<Input>(SoftDropPressed, SoftDropReleased), out)
    }

    @Test
    fun flickDownJustUnderFifteenHundredByMicroMarginDoesNotHardDrop() {
        val c = controller()
        val out = c.onDown(200f, 300f, 1000) + c.onMove(200f, 350f, 1016) + c.onUp(200f, 599.9f, 1100)
        assertEquals(listOf<Input>(SoftDropPressed, SoftDropReleased), out)
    }

    @Test
    fun flickUpJustUnderFifteenHundredByMicroMarginDoesNotHold() {
        val c = controller()
        val out = c.onDown(200f, 600f, 1000) + c.onMove(200f, 550f, 1016) + c.onUp(200f, 300.1f, 1100)
        assertEquals(emptyList<Input>(), out)
    }

    @Test
    fun slowDriftThenSlowLiftDoesNotHardDrop() {
        val c = controller()
        val out = c.onDown(200f, 300f, 0) +
            c.onMove(200f, 400f, 100) +
            c.onMove(200f, 500f, 200) +
            c.onMove(200f, 600f, 300) +
            c.onMove(200f, 700f, 400) +
            c.onUp(200f, 720f, 500)
        assertEquals(listOf<Input>(SoftDropPressed, SoftDropReleased), out)
    }

    @Test
    fun sampleOneMsOlderThanWindowIsIgnored() {
        val c = controller()
        val out = c.onDown(200f, 300f, 0) + c.onMove(200f, 330f, 60) + c.onUp(200f, 500f, 101)
        assertEquals(listOf<Input>(HardDrop), out)
    }

    @Test
    fun downWithoutPriorUpStartsCleanGesture() {
        val c = controller()
        assertEquals(listOf<Input>(SoftDropPressed), c.onDown(200f, 300f, 0) + c.onMove(200f, 350f, 10))
        assertEquals(emptyList<Input>(), c.onDown(300f, 500f, 20))
        assertEquals(listOf<Input>(RotateCw), c.onUp(301f, 500f, 100))
    }
}
