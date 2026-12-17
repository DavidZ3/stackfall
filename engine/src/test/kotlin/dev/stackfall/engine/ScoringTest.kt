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
    fun workedExampleMarksSecondAndFourthLockAsBackToBack() {
        val scoring = Scoring()
        val results = listOf(4, 4, 0, 4).map { scoring.onLock(it) }

        assertEquals(listOf(false, true, false, true), results.map { it.backToBack })
    }

    @Test
    fun backToBackActiveIsKeptAcrossZeroLineLockAndClearedBySmallerClear() {
        val scoring = Scoring()
        scoring.onLock(4)
        assertTrue(scoring.backToBackActive)
        scoring.onLock(4)
        assertTrue(scoring.backToBackActive)
        scoring.onLock(0)
        assertTrue(scoring.backToBackActive)
        scoring.onLock(2)
        assertFalse(scoring.backToBackActive)
    }

    @Test
    fun tripleBeforeQuadIsNotBackToBackAndScoresBaseOnly() {
        val scoring = Scoring()
        val results = listOf(3, 4).map { scoring.onLock(it) }

        assertEquals(listOf(500, 850), results.map { it.points })
        assertEquals(listOf(false, false), results.map { it.backToBack })
    }

    @Test
    fun tripleBreaksBackToBackChainAndIsNeverBackToBack() {
        val scoring = Scoring()
        val results = listOf(4, 3).map { scoring.onLock(it) }

        assertEquals(listOf(800, 550), results.map { it.points })
        assertEquals(listOf(false, false), results.map { it.backToBack })
        assertFalse(scoring.backToBackActive)
    }

    @Test
    fun comboAndBasePointsScaleWithStartLevelAcrossLocks() {
        val scoring = Scoring(startLevel = 3)
        val results = listOf(1, 1, 1).map { scoring.onLock(it) }

        assertEquals(listOf(300, 450, 600), results.map { it.points })
    }

    @Test
    fun lockPointsUseLevelBeforeTheLockThatRaisesIt() {
        val scoring = Scoring()
        repeat(9) {
            scoring.onLock(1)
            scoring.onLock(0)
        }
        val tenthLine = scoring.onLock(1)
        assertEquals(100, tenthLine.points)
        assertTrue(tenthLine.levelUp)
        assertEquals(2, scoring.level)

        val nextLock = scoring.onLock(1)
        assertEquals(300, nextLock.points)
        assertEquals(1, nextLock.combo)
    }

    @Test
    fun levelUpLockWithLiveComboUsesLevelBeforeForComboPoints() {
        val scoring = Scoring()
        val results = List(11) { scoring.onLock(1) }

        assertEquals(550, results[9].points)
        assertTrue(results[9].levelUp)
        assertEquals(1200, results[10].points)
    }

    @Test
    fun restoreSetsEveryCounterAndKeepsComboAndBackToBackState() {
        val scoring = Scoring()
        scoring.restore(1234L, 25, 3, 2, true)

        assertEquals(1234L, scoring.score)
        assertEquals(25, scoring.lines)
        assertEquals(3, scoring.level)
        assertEquals(2, scoring.combo)
        assertTrue(scoring.backToBackActive)

        val next = scoring.onLock(4)
        assertEquals(4050, next.points)
        assertTrue(next.backToBack)
        assertEquals(3, next.combo)
        assertEquals(5284L, scoring.score)
        assertEquals(29, scoring.lines)
        assertFalse(next.levelUp)
    }

    @Test
    fun outOfRangeLinesClearedThrows() {
        assertFailsWith<IllegalArgumentException> { Scoring().onLock(5) }
        assertFailsWith<IllegalArgumentException> { Scoring().onLock(-1) }
    }

    private val full = TSpinKind.FULL
    private val mini = TSpinKind.MINI

    @Test
    fun fullTSpinPointsAtLevelOneAndTwo() {
        assertEquals(listOf(400, 800, 1200, 1600), (0..3).map { Scoring().onLock(it, full).points })
        assertEquals(listOf(800, 1600, 2400, 3200), (0..3).map { Scoring(startLevel = 2).onLock(it, full).points })
    }

    @Test
    fun miniTSpinPointsAtLevelOneAndTwo() {
        assertEquals(listOf(100, 200, 400), (0..2).map { Scoring().onLock(it, mini).points })
        assertEquals(listOf(200, 400, 800), (0..2).map { Scoring(startLevel = 2).onLock(it, mini).points })
    }

    @Test
    fun zeroLineTSpinAddsItsPointsToTheScoreAndResetsTheCombo() {
        val scoring = Scoring()
        scoring.onLock(1)
        scoring.onLock(1)
        assertEquals(1, scoring.combo)

        val result = scoring.onLock(0, full)

        assertEquals(LockScore(400, 0, -1, false, false), result)
        assertEquals(-1, scoring.combo)
        assertEquals(100L + 150L + 400L, scoring.score)
        assertEquals(2, scoring.lines)
    }

    @Test
    fun lineClearingTSpinCountsItsLinesAndAddsComboPoints() {
        val scoring = Scoring()
        val first = scoring.onLock(2, full)
        val second = scoring.onLock(1, mini)

        assertEquals(LockScore(1200, 2, 0, false, false), first)
        assertEquals(LockScore(200 * 3 / 2 + 50, 1, 1, true, false), second)
        assertEquals(3, scoring.lines)
    }

    @Test
    fun noneTSpinKindScoresLikeAPlainLock() {
        for (n in 0..4) {
            assertEquals(Scoring().onLock(n), Scoring().onLock(n, TSpinKind.NONE))
        }
    }

    @Test
    fun lineClearingTSpinAfterAQuadIsBackToBack() {
        val scoring = Scoring()
        scoring.onLock(4)

        val result = scoring.onLock(1, full)

        assertEquals(LockScore(800 * 3 / 2 + 50, 1, 1, true, false), result)
        assertTrue(scoring.backToBackActive)
    }

    @Test
    fun firstLineClearingTSpinStartsTheChainAndTheSecondOneGetsTheBonus() {
        val scoring = Scoring()
        val first = scoring.onLock(2, full)
        assertFalse(first.backToBack)
        assertTrue(scoring.backToBackActive)

        val second = scoring.onLock(2, full)

        assertEquals(1200 * 3 / 2 + 50, second.points)
        assertTrue(second.backToBack)
    }

    @Test
    fun miniTSpinWithLinesAlsoStartsAndContinuesTheChain() {
        val scoring = Scoring()
        scoring.onLock(1, mini)
        assertTrue(scoring.backToBackActive)

        val quad = scoring.onLock(4)

        assertEquals(800 * 3 / 2 + 50, quad.points)
        assertTrue(quad.backToBack)
    }

    @Test
    fun quadAfterATSpinTripleIsBackToBack() {
        val scoring = Scoring()
        scoring.onLock(3, full)

        val quad = scoring.onLock(4)

        assertEquals(1250, quad.points)
        assertTrue(quad.backToBack)
    }

    @Test
    fun aPlainClearOfOneToThreeLinesBreaksAChainStartedByATSpin() {
        val scoring = Scoring()
        scoring.onLock(1, full)
        val single = scoring.onLock(1)
        assertFalse(single.backToBack)
        assertFalse(scoring.backToBackActive)

        val quad = scoring.onLock(4)

        assertEquals(800 + 100, quad.points)
        assertFalse(quad.backToBack)
    }

    @Test
    fun zeroLineTSpinKeepsAnActiveChainWithoutApplyingTheBonus() {
        val scoring = Scoring()
        scoring.onLock(4)

        val tSpin = scoring.onLock(0, full)

        assertEquals(400, tSpin.points)
        assertFalse(tSpin.backToBack)
        assertTrue(scoring.backToBackActive)
        val quad = scoring.onLock(4)
        assertEquals(1200, quad.points)
        assertTrue(quad.backToBack)
    }

    @Test
    fun zeroLineTSpinDoesNotStartAChain() {
        val scoring = Scoring()
        scoring.onLock(0, full)
        scoring.onLock(0, mini)
        assertFalse(scoring.backToBackActive)

        val quad = scoring.onLock(4)

        assertEquals(800, quad.points)
        assertFalse(quad.backToBack)
    }

    @Test
    fun tSpinBonusScalesWithLevelIncludingTheBackToBackMultiplier() {
        val scoring = Scoring(startLevel = 2)
        assertEquals(1600, scoring.onLock(4).points)

        val tSpin = scoring.onLock(2, full)

        assertEquals(2400 * 3 / 2 + 50 * 1 * 2, tSpin.points)
        assertTrue(tSpin.backToBack)
    }

    @Test
    fun tSpinThatRaisesTheLevelIsScoredAtTheOldLevel() {
        val scoring = Scoring()
        scoring.onLock(4)
        scoring.onLock(4)

        val tSpin = scoring.onLock(3, full)

        assertEquals(1600 * 3 / 2 + 50 * 2 * 1, tSpin.points)
        assertTrue(tSpin.levelUp)
        assertEquals(2, scoring.level)
        assertEquals(11, scoring.lines)
    }

    @Test
    fun impossibleTSpinLineCountsThrow() {
        assertFailsWith<IllegalArgumentException> { Scoring().onLock(3, mini) }
        assertFailsWith<IllegalArgumentException> { Scoring().onLock(4, mini) }
        assertFailsWith<IllegalArgumentException> { Scoring().onLock(4, full) }
    }
}
