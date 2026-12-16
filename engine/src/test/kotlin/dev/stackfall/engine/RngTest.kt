package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class RngTest {
    @Test
    fun seedZeroFirstLongsMatchGoldenValues() {
        val rng = Rng(0)
        assertEquals(-2152535657050944081L, rng.nextLong())
        assertEquals(7960286522194355700L, rng.nextLong())
        assertEquals(487617019471545679L, rng.nextLong())
    }

    @Test
    fun seedFortyTwoFirstIntsMatchGoldenValues() {
        val rng = Rng(42)
        val values = List(5) { rng.nextInt(7) }
        assertEquals(listOf(2, 2, 0, 1, 3), values)
    }

    @Test
    fun nextIntWithZeroBoundThrows() {
        assertFailsWith<IllegalArgumentException> { Rng(1).nextInt(0) }
    }

    @Test
    fun nextIntStaysInRange() {
        val rng = Rng(99)
        repeat(10_000) {
            val value = rng.nextInt(7)
            assertTrue(value in 0..6, "out of range: $value")
        }
    }

    @Test
    fun nextIntWithNegativeBoundThrows() {
        assertFailsWith<IllegalArgumentException> { Rng(1).nextInt(-1) }
    }

    @Test
    fun nextIntWithBoundOneAlwaysReturnsZero() {
        val rng = Rng(5)
        repeat(100) { assertEquals(0, rng.nextInt(1)) }
    }

    @Test
    fun nextIntWithMaxIntBoundStaysInRange() {
        val rng = Rng(99)
        repeat(1_000) {
            val value = rng.nextInt(Int.MAX_VALUE)
            assertTrue(value in 0 until Int.MAX_VALUE, "out of range: $value")
        }
    }
}
