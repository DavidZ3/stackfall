package dev.stackfall.engine

/**
 * The result of a single piece lock.
 *
 * @property points points awarded for this lock, including combo and back-to-back bonuses
 * @property linesCleared number of lines cleared by this lock (0..4)
 * @property combo combo counter after this lock; -1 when no lines were cleared
 * @property backToBack true when this lock was a back-to-back quad or line-clearing T-spin
 * @property levelUp true when this lock raised the level
 */
data class LockScore(
    val points: Int,
    val linesCleared: Int,
    val combo: Int,
    val backToBack: Boolean,
    val levelUp: Boolean,
)

/**
 * Tracks score, lines, level, combo and back-to-back state for one game.
 *
 * Rules are defined in docs/ENGINE.md sections 12 and 16.
 *
 * @property startLevel the level the game starts at
 */
class Scoring(val startLevel: Int = 1) {

    /** Total score so far. */
    var score: Long = 0
        private set

    /** Total lines cleared so far. */
    var lines: Int = 0
        private set

    /** Current level, derived from [startLevel] and [lines]. */
    var level: Int = startLevel
        private set

    /** Current combo counter; -1 when the last lock cleared no lines. */
    var combo: Int = -1
        private set

    /** True when the next quad or line-clearing T-spin would be back-to-back. */
    var backToBackActive: Boolean = false
        private set

    /** Records one row of soft drop. */
    fun onSoftDropRow() {
        score += 1
    }

    /** Records a hard drop that moved the piece down [rows] rows. */
    fun onHardDrop(rows: Int) {
        score += 2L * rows
    }

    /**
     * Scores a piece lock that cleared [linesCleared] lines, as a [tSpin] when it is not NONE
     * (ENGINE.md sections 12 and 16).
     *
     * @throws IllegalArgumentException if [linesCleared] is outside 0..4, or outside 0..3 for a
     * full T-spin or 0..2 for a mini T-spin.
     */
    fun onLock(linesCleared: Int, tSpin: TSpinKind = TSpinKind.NONE): LockScore {
        require(linesCleared in 0..4) { "linesCleared must be in 0..4, was $linesCleared" }
        require(tSpin == TSpinKind.NONE || linesCleared <= MAX_T_SPIN_LINES.getValue(tSpin)) {
            "a $tSpin T-spin cannot clear $linesCleared lines"
        }
        val levelBefore = level
        if (linesCleared == 0) {
            combo = -1
            val points = T_SPIN_POINTS[tSpin]?.get(0)?.times(levelBefore) ?: 0
            score += points
            return LockScore(points, 0, -1, false, false)
        }
        val chainLock = linesCleared == 4 || tSpin != TSpinKind.NONE
        var base = (T_SPIN_POINTS[tSpin]?.get(linesCleared) ?: BASE_POINTS[linesCleared]) * levelBefore
        val backToBack = chainLock && backToBackActive
        if (backToBack) base = base * 3 / 2
        backToBackActive = chainLock
        combo += 1
        val comboPoints = if (combo >= 1) COMBO_POINTS * combo * levelBefore else 0
        val points = base + comboPoints
        score += points
        lines += linesCleared
        level = startLevel + lines / LINES_PER_LEVEL
        return LockScore(points, linesCleared, combo, backToBack, level > levelBefore)
    }

    /**
     * Restores the saved counters and combo state. Used by [Game.restore].
     * The caller is trusted: values are not validated.
     */
    internal fun restore(
        score: Long,
        lines: Int,
        level: Int,
        combo: Int,
        backToBackActive: Boolean,
    ) {
        this.score = score
        this.lines = lines
        this.level = level
        this.combo = combo
        this.backToBackActive = backToBackActive
    }

    private companion object {
        val BASE_POINTS = intArrayOf(0, 100, 300, 500, 800)
        val T_SPIN_POINTS = mapOf(
            TSpinKind.FULL to intArrayOf(400, 800, 1200, 1600),
            TSpinKind.MINI to intArrayOf(100, 200, 400),
        )
        val MAX_T_SPIN_LINES = mapOf(TSpinKind.FULL to 3, TSpinKind.MINI to 2)
        const val COMBO_POINTS = 50
        const val LINES_PER_LEVEL = 10
    }
}
