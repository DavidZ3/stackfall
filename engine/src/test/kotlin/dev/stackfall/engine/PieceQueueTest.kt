package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals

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
}
