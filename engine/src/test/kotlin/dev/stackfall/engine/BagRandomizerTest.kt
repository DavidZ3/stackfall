package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BagRandomizerTest {
    private fun BagRandomizer.letters(count: Int): String =
        buildString { repeat(count) { append(next().name) } }

    @Test
    fun seedFortyTwoMatchesGoldenSequence() {
        assertEquals("IOJLZSTIOJSTLZLITOJSZ", BagRandomizer(42).letters(21))
    }

    @Test
    fun seedSevenMatchesGoldenSequence() {
        assertEquals("LJTOSIZOZJITSL", BagRandomizer(7).letters(14))
    }

    @Test
    fun everyGroupOfSevenContainsEachTypeOnce() {
        val randomizer = BagRandomizer(123)
        repeat(10) {
            val group = List(7) { randomizer.next() }
            assertEquals(PieceType.entries.toSet(), group.toSet(), "group $it")
            assertEquals(7, group.toSet().size, "group $it has duplicates")
        }
    }

    @Test
    fun remainingIsTheRestOfTheBagInDrawOrder() {
        val randomizer = BagRandomizer(42)
        randomizer.next()
        assertEquals(listOf(PieceType.O, PieceType.J, PieceType.L, PieceType.Z, PieceType.S, PieceType.T), randomizer.remaining)
    }

    @Test
    fun bagRefillsOnlyWhenEmpty() {
        val randomizer = BagRandomizer(42)
        for (drawn in 1..7) {
            randomizer.next()
            assertEquals(7 - drawn, randomizer.remaining.size, "after $drawn pieces")
        }
        randomizer.next()
        assertEquals(6, randomizer.remaining.size)
    }

    @Test
    fun restoreContinuesTheSameSequence() {
        val original = BagRandomizer(42)
        repeat(3) { original.next() }
        val restored = BagRandomizer.restore(original.rngState, original.remaining)
        assertEquals(List(30) { original.next() }, List(30) { restored.next() })
    }

    @Test
    fun restoreAcceptsSevenDistinctPieces() {
        val restored = BagRandomizer.restore(1L, PieceType.entries)
        assertEquals(PieceType.entries, restored.remaining)
    }

    @Test
    fun restoreRejectsMoreThanSevenPieces() {
        assertFailsWith<IllegalArgumentException> { BagRandomizer.restore(1L, List(8) { PieceType.I }) }
    }

    @Test
    fun restoreRejectsDuplicatePieces() {
        assertFailsWith<IllegalArgumentException> { BagRandomizer.restore(1L, listOf(PieceType.I, PieceType.I)) }
    }
}
