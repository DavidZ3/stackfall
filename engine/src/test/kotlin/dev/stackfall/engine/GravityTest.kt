package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GravityTest {
    @Test
    fun goldenValuesMatchSpec() {
        val expected = listOf(
            1000.000000,
            793.000000,
            617.796000,
            472.729139,
            355.196928,
            262.003550,
            189.677245,
            134.734731,
            93.882249,
            64.151585,
            42.976258,
            28.217678,
            18.153329,
            11.439342,
            7.058616,
            4.263557,
            2.520084,
            1.457139,
            0.823907,
            0.455398,
        )
        expected.forEachIndexed { index, value ->
            val level = index + 1
            assertEquals(value, Gravity.msPerRow(level), 0.001, "level $level")
        }
    }

    @Test
    fun levelZeroAndNegativeClampToLevelOne() {
        assertEquals(Gravity.msPerRow(1), Gravity.msPerRow(0))
        assertEquals(Gravity.msPerRow(1), Gravity.msPerRow(-5))
    }

    @Test
    fun levelAboveTwentyClampsToLevelTwenty() {
        assertEquals(Gravity.msPerRow(20), Gravity.msPerRow(25))
    }

    @Test
    fun speedStrictlyDecreasesFromLevelOneToTwenty() {
        for (level in 1 until 20) {
            assertTrue(
                Gravity.msPerRow(level) > Gravity.msPerRow(level + 1),
                "level $level should be slower than level ${level + 1}",
            )
        }
    }
}
