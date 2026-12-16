package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LockDelayTest {
    @Test
    fun notGroundedNeverLocks() {
        val lockDelay = LockDelay()
        repeat(10_000) {
            assertFalse(lockDelay.step(false))
        }
        assertEquals(0, lockDelay.timerMs)
    }

    @Test
    fun groundedLocksOnStepFiveHundred() {
        val lockDelay = LockDelay()
        repeat(499) { call ->
            assertFalse(lockDelay.step(true), "call ${call + 1} should not lock")
        }
        assertTrue(lockDelay.step(true), "call 500 should lock")
    }

    @Test
    fun largeDeltaLocksInOneCall() {
        val lockDelay = LockDelay()
        assertTrue(lockDelay.step(true, 500))
    }

    @Test
    fun leavingTheGroundResetsTheTimer() {
        val lockDelay = LockDelay()
        repeat(300) { lockDelay.step(true) }
        assertFalse(lockDelay.step(false))
        repeat(499) { call ->
            assertFalse(lockDelay.step(true), "call ${call + 1} after leaving ground should not lock")
        }
        assertTrue(lockDelay.step(true))
    }

    @Test
    fun successfulMoveWhileGroundedResetsTimerAndCountsReset() {
        val lockDelay = LockDelay()
        repeat(400) { lockDelay.step(true) }
        lockDelay.onSuccessfulMoveOrRotate(true)
        assertEquals(0, lockDelay.timerMs)
        assertEquals(1, lockDelay.resets)
        repeat(499) { call ->
            assertFalse(lockDelay.step(true), "call ${call + 1} after reset should not lock")
        }
        assertTrue(lockDelay.step(true))
    }

    @Test
    fun successfulMoveWhileNotGroundedDoesNotReset() {
        val lockDelay = LockDelay()
        repeat(100) { lockDelay.step(true) }
        lockDelay.onSuccessfulMoveOrRotate(false)
        assertEquals(100, lockDelay.timerMs)
        assertEquals(0, lockDelay.resets)
    }

    @Test
    fun resetsAreCappedAtFifteen() {
        val lockDelay = LockDelay()
        repeat(15) {
            lockDelay.step(true, 10)
            lockDelay.onSuccessfulMoveOrRotate(true)
        }
        assertEquals(15, lockDelay.resets)
        assertEquals(0, lockDelay.timerMs)

        lockDelay.step(true, 10)
        lockDelay.onSuccessfulMoveOrRotate(true)
        assertEquals(10, lockDelay.timerMs)
        assertEquals(15, lockDelay.resets)
    }

    @Test
    fun reachingNewLowestRowClearsTimerAndResets() {
        val lockDelay = LockDelay()
        repeat(3) {
            lockDelay.step(true, 10)
            lockDelay.onSuccessfulMoveOrRotate(true)
        }
        lockDelay.step(true, 10)
        lockDelay.onReachedNewLowestRow()
        assertEquals(0, lockDelay.timerMs)
        assertEquals(0, lockDelay.resets)
    }

    @Test
    fun notGroundedStepKeepsResetCount() {
        val lockDelay = LockDelay()
        repeat(3) {
            lockDelay.step(true, 10)
            lockDelay.onSuccessfulMoveOrRotate(true)
        }
        assertFalse(lockDelay.step(false))
        assertEquals(0, lockDelay.timerMs)
        assertEquals(3, lockDelay.resets)
    }

    @Test
    fun restoreSetsTimerAndResetsAndKeepsThemInEffect() {
        val lockDelay = LockDelay()
        lockDelay.restore(250, 7)

        assertEquals(250, lockDelay.timerMs)
        assertEquals(7, lockDelay.resets)
        assertTrue(lockDelay.step(true, 250))

        lockDelay.restore(0, 14)
        lockDelay.onSuccessfulMoveOrRotate(true)
        assertEquals(15, lockDelay.resets)
        lockDelay.onSuccessfulMoveOrRotate(true)
        assertEquals(15, lockDelay.resets)
    }

    @Test
    fun customDelayAndResetCapFromConstructorAreUsed() {
        val lockDelay = LockDelay(delayMs = 100, maxResets = 2)
        assertFalse(lockDelay.step(true, 99))
        assertTrue(lockDelay.step(true, 1))

        lockDelay.onNewPiece()
        repeat(3) {
            lockDelay.step(true, 10)
            lockDelay.onSuccessfulMoveOrRotate(true)
        }
        assertEquals(2, lockDelay.resets)
        assertEquals(10, lockDelay.timerMs)
    }

    @Test
    fun newPieceClearsTimerAndResets() {
        val lockDelay = LockDelay()
        repeat(3) {
            lockDelay.step(true, 10)
            lockDelay.onSuccessfulMoveOrRotate(true)
        }
        lockDelay.step(true, 10)
        lockDelay.onNewPiece()
        assertEquals(0, lockDelay.timerMs)
        assertEquals(0, lockDelay.resets)
    }
}
