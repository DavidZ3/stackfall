package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PieceQueueTest {
    @Test
    fun previewIsFilledOnConstruction() {
        val queue = PieceQueue(BagRandomizer(42))
        assertEquals(listOf(PieceType.I, PieceType.O, PieceType.J, PieceType.L, PieceType.Z), queue.preview)
    }

    @Test
    fun takeReturnsFirstPieceAndShiftsPreview() {
        val queue = PieceQueue(BagRandomizer(42))
        assertEquals(PieceType.I, queue.take())
        assertEquals(listOf(PieceType.O, PieceType.J, PieceType.L, PieceType.Z, PieceType.S), queue.preview)
    }

    @Test
    fun previewSizeStaysFullAfterManyTakes() {
        val queue = PieceQueue(BagRandomizer(42))
        repeat(50) { queue.take() }
        assertEquals(5, queue.preview.size)
    }

    @Test
    fun customPreviewSizeIsHonoured() {
        val queue = PieceQueue(BagRandomizer(42), previewSize = 3)
        assertEquals(listOf(PieceType.I, PieceType.O, PieceType.J), queue.preview)
        queue.take()
        assertEquals(3, queue.preview.size)
    }

    @Test
    fun previewIsACopyThatTakeDoesNotChange() {
        val queue = PieceQueue(BagRandomizer(42))
        val before = queue.preview
        queue.take()
        assertEquals(listOf(PieceType.I, PieceType.O, PieceType.J, PieceType.L, PieceType.Z), before)
    }

    @Test
    fun zeroPreviewSizeThrows() {
        assertFailsWith<IllegalArgumentException> { PieceQueue(BagRandomizer(42), previewSize = 0) }
    }

    @Test
    fun negativePreviewSizeThrows() {
        assertFailsWith<IllegalArgumentException> { PieceQueue(BagRandomizer(42), previewSize = -1) }
    }

    @Test
    fun restoreShowsExactlyThePreviewAndPullsNothingFromRandomizer() {
        val randomizer = BagRandomizer(42)
        val remainingBefore = randomizer.remaining
        val stateBefore = randomizer.rngState
        val queue = PieceQueue.restore(randomizer, listOf(PieceType.T, PieceType.S, PieceType.Z))
        assertEquals(listOf(PieceType.T, PieceType.S, PieceType.Z), queue.preview)
        assertEquals(3, queue.previewSize)
        assertEquals(remainingBefore, randomizer.remaining)
        assertEquals(stateBefore, randomizer.rngState)
    }

    @Test
    fun restoredQueuePullsFromRandomizerOnTake() {
        val queue = PieceQueue.restore(BagRandomizer(42), listOf(PieceType.T, PieceType.S, PieceType.Z))
        assertEquals(PieceType.T, queue.take())
        assertEquals(listOf(PieceType.S, PieceType.Z, PieceType.I), queue.preview)
    }

    @Test
    fun restoreWithEmptyPreviewThrows() {
        assertFailsWith<IllegalArgumentException> { PieceQueue.restore(BagRandomizer(42), emptyList()) }
    }
}
