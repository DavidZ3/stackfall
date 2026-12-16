package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals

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
}
