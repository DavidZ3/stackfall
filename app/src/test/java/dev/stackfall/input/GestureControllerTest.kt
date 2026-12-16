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

    @Test
    fun axisLockIgnoresVerticalMovementAfterHorizontalLock() {
        val c = controller()
        c.onDown(100f, 500f, 0)
        c.onMove(150f, 500f, 20)
        assertEquals(emptyList<Input>(), c.onMove(150f, 700f, 40))
    }

    @Test
    fun slowSoftDrop() {
        val c = controller()
        assertEquals(emptyList<Input>(), c.onDown(200f, 300f, 0) + c.onMove(200f, 330f, 50))
        assertEquals(listOf<Input>(SoftDropPressed), c.onMove(200f, 360f, 100))
        assertEquals(listOf<Input>(SoftDropReleased), c.onUp(200f, 370f, 400))
    }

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
    fun cancelDuringSoftDropReleasesIt() {
        val c = controller()
        c.onDown(200f, 300f, 0)
        c.onMove(200f, 330f, 50)
        assertEquals(listOf<Input>(SoftDropPressed), c.onMove(200f, 360f, 100))
        assertEquals(listOf<Input>(SoftDropReleased), c.onCancel())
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
}
