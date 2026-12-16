package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScoringTest {

    @Test
    fun freshScoringStartsAtZero() {
        val scoring = Scoring()
        assertEquals(0L, scoring.score)
        assertEquals(0, scoring.lines)
        assertEquals(1, scoring.level)
        assertEquals(-1, scoring.combo)
        assertFalse(scoring.backToBackActive)
    }

    @Test
    fun singleLocksAtLevelOneScoreByLinesCleared() {
        assertEquals(100, Scoring().onLock(1).points)
        assertEquals(300, Scoring().onLock(2).points)
        assertEquals(500, Scoring().onLock(3).points)
        assertEquals(800, Scoring().onLock(4).points)
    }

    @Test
    fun singleLocksScaleWithStartLevel() {
        assertEquals(300, Scoring(startLevel = 3).onLock(1).points)
        assertEquals(900, Scoring(startLevel = 3).onLock(2).points)
        assertEquals(1500, Scoring(startLevel = 3).onLock(3).points)
        assertEquals(2400, Scoring(startLevel = 3).onLock(4).points)
    }

    @Test
    fun workedExampleFromSectionTwelve() {
        val scoring = Scoring()
        val results = listOf(4, 4, 0, 4).map { scoring.onLock(it) }

        assertEquals(listOf(800, 1250, 0, 1200), results.map { it.points })
        assertEquals(3250L, scoring.score)
        assertEquals(12, scoring.lines)
        assertEquals(2, scoring.level)
        assertEquals(-1, results[2].combo)
    }

    @Test
    fun comboAddsFiftyTimesComboCountAtLevelOne() {
        val scoring = Scoring()
        val results = listOf(1, 1, 1).map { scoring.onLock(it) }
        assertEquals(listOf(100, 150, 200), results.map { it.points })
    }

    @Test
    fun backToBackIsBrokenByASmallerClear() {
        val scoring = Scoring()
        val results = listOf(4, 1, 4).map { scoring.onLock(it) }

        assertEquals(listOf(800, 150, 900), results.map { it.points })
        results.forEach { assertFalse(it.backToBack) }
    }

    @Test
    fun levelUpHappensAfterTenLines() {
        val scoring = Scoring()
        val results = mutableListOf<LockScore>()
        repeat(10) {
            results += scoring.onLock(1)
            if (it < 9) results += scoring.onLock(0)
        }
        val singles = results.filter { it.linesCleared == 1 }

        assertEquals(10, scoring.lines)
        assertEquals(2, scoring.level)
        assertEquals(List(9) { false } + true, singles.map { it.levelUp })
    }

    @Test
    fun startLevelIsAddedToLevelFromLines() {
        val scoring = Scoring(startLevel = 5)
        repeat(10) { scoring.onLock(1) }
        assertEquals(6, scoring.level)
    }

    @Test
    fun softDropAddsOnePointPerRow() {
        val scoring = Scoring()
        repeat(3) { scoring.onSoftDropRow() }
        assertEquals(3L, scoring.score)
    }

    @Test
    fun hardDropAddsTwoPointsPerRow() {
        val scoring = Scoring()
        scoring.onHardDrop(19)
        assertEquals(38L, scoring.score)
    }

    @Test
    fun outOfRangeLinesClearedThrows() {
        assertFailsWith<IllegalArgumentException> { Scoring().onLock(5) }
        assertFailsWith<IllegalArgumentException> { Scoring().onLock(-1) }
    }
}
