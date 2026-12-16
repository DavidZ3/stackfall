package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HoldSlotTest {
    @Test
    fun newSlotIsEmptyAndAvailable() {
        val slot = HoldSlot()
        assertNull(slot.held)
        assertTrue(slot.available)
    }

    @Test
    fun firstHoldStoresPieceAndUsesSlot() {
        val slot = HoldSlot()
        val outcome = slot.hold(PieceType.T)
        assertEquals(HoldOutcome(previouslyHeld = null), outcome)
        assertEquals(PieceType.T, slot.held)
        assertFalse(slot.available)
    }

    @Test
    fun secondHoldBeforeLockReturnsNullAndChangesNothing() {
        val slot = HoldSlot()
        slot.hold(PieceType.T)
        assertNull(slot.hold(PieceType.I))
        assertEquals(PieceType.T, slot.held)
        assertFalse(slot.available)
    }

    @Test
    fun holdAfterLockSwapsAndReturnsPreviousPiece() {
        val slot = HoldSlot()
        slot.hold(PieceType.T)
        slot.onPieceLocked()
        assertEquals(HoldOutcome(previouslyHeld = PieceType.T), slot.hold(PieceType.I))
        assertEquals(PieceType.I, slot.held)
        assertFalse(slot.available)
    }

    @Test
    fun restoreSetsHeldPieceAndUnavailableState() {
        val slot = HoldSlot()
        slot.restore(PieceType.T, available = false)
        assertEquals(PieceType.T, slot.held)
        assertFalse(slot.available)
        assertNull(slot.hold(PieceType.I))
    }

    @Test
    fun restoreWithEmptySlotClearsPreviousHold() {
        val slot = HoldSlot()
        slot.hold(PieceType.T)
        slot.restore(null, available = true)
        assertNull(slot.held)
        assertEquals(HoldOutcome(previouslyHeld = null), slot.hold(PieceType.I))
    }
}
