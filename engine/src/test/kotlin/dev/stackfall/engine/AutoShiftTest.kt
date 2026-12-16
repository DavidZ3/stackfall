package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AutoShiftTest {
    /** Calls [AutoShift.step] [ms] times and returns the 1-based step numbers that produced a shift. */
    private fun AutoShift.run(ms: Int): List<Int> {
        val steps = mutableListOf<Int>()
        repeat(ms) { index ->
            if (step() != null) steps += index + 1
        }
        return steps
    }

    @Test
    fun pressMovesImmediatelyThenRepeatsAfterDasAndArr() {
        val shift = AutoShift(dasMs = 170, arrMs = 50)

        assertEquals(Shift(Direction.LEFT, toWall = false), shift.press(Direction.LEFT))
        assertEquals(listOf(170, 220, 270, 320, 370), shift.run(400))
    }

    @Test
    fun defaultDasAndArrAreOneSeventyAndFifty() {
        val shift = AutoShift()

        assertEquals(Shift(Direction.LEFT, toWall = false), shift.press(Direction.LEFT))
        assertEquals(listOf(170, 220, 270, 320, 370), shift.run(400))
    }

    @Test
    fun nonDefaultDasAndArrAreUsed() {
        val shift = AutoShift(dasMs = 100, arrMs = 30)

        shift.press(Direction.RIGHT)
        assertEquals(listOf(100, 130, 160), shift.run(170))
    }

    @Test
    fun repressingActiveDirectionRestartsTheDasTimer() {
        val shift = AutoShift(dasMs = 170, arrMs = 50)

        shift.press(Direction.LEFT)
        shift.run(100)

        assertEquals(Shift(Direction.LEFT, toWall = false), shift.press(Direction.LEFT))
        assertEquals(listOf(170), shift.run(170))
    }

    @Test
    fun fallbackToOlderDirectionRestartsTimerFromZero() {
        val shift = AutoShift(dasMs = 170, arrMs = 50)

        shift.press(Direction.LEFT)
        shift.run(100)
        shift.press(Direction.RIGHT)
        shift.run(50)
        shift.release(Direction.RIGHT)

        assertEquals(Direction.LEFT, shift.active)
        assertEquals(listOf(170), shift.run(170))
    }

    @Test
    fun releasingBothDirectionsLeavesNothingActiveAndNoMoves() {
        val shift = AutoShift(dasMs = 170, arrMs = 50)

        shift.press(Direction.LEFT)
        shift.press(Direction.RIGHT)
        shift.release(Direction.LEFT)
        shift.release(Direction.RIGHT)

        assertNull(shift.active)
        assertEquals(emptyList(), shift.run(500))
    }

    @Test
    fun noMovesAfterRelease() {
        val shift = AutoShift(dasMs = 170, arrMs = 50)

        shift.press(Direction.LEFT)
        shift.run(100)
        shift.release(Direction.LEFT)

        assertEquals(emptyList(), shift.run(500))
        assertNull(shift.active)
    }

    @Test
    fun arrZeroShiftsToWallEveryStepFromDas() {
        val shift = AutoShift(dasMs = 170, arrMs = 0)

        shift.press(Direction.RIGHT)

        assertEquals(emptyList(), shift.run(169))
        for (step in 170..400) {
            assertEquals(Shift(Direction.RIGHT, toWall = true), shift.step(), "step $step")
        }
    }

    @Test
    fun lastPressedDirectionWins() {
        val shift = AutoShift(dasMs = 170, arrMs = 50)

        shift.press(Direction.LEFT)
        shift.run(100)

        assertEquals(Shift(Direction.RIGHT, toWall = false), shift.press(Direction.RIGHT))
        assertEquals(Direction.RIGHT, shift.active)
        assertEquals(listOf(170), shift.run(170))
    }

    @Test
    fun releasingNewerDirectionFallsBackToOlderWithoutImmediateMove() {
        val shift = AutoShift(dasMs = 170, arrMs = 50)

        shift.press(Direction.LEFT)
        shift.press(Direction.RIGHT)
        shift.release(Direction.RIGHT)

        assertEquals(Direction.LEFT, shift.active)
        assertEquals(listOf(170), shift.run(170))
    }

    @Test
    fun releasingInactiveDirectionKeepsActiveTimerRunning() {
        val shift = AutoShift(dasMs = 170, arrMs = 50)

        shift.press(Direction.LEFT)
        shift.press(Direction.RIGHT)
        assertEquals(emptyList(), shift.run(100))

        shift.release(Direction.LEFT)

        assertEquals(Direction.RIGHT, shift.active)
        assertEquals(listOf(70), shift.run(100))
    }

    @Test
    fun stepWithNothingPressedReturnsNull() {
        val shift = AutoShift()

        assertNull(shift.step())
        assertEquals(emptyList(), shift.run(300))
    }
}
