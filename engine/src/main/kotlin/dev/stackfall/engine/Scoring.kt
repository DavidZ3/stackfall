package dev.stackfall.engine

/**
 * The result of a single piece lock.
 *
 * @property points points awarded for this lock, including combo and back-to-back bonuses
 * @property linesCleared number of lines cleared by this lock (0..4)
 * @property combo combo counter after this lock; -1 when no lines were cleared
 * @property backToBack true when this lock was a back-to-back quad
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
 * Rules are defined in docs/ENGINE.md section 12.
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

    /** True when the next quad clear would be back-to-back. */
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
     * Scores a piece lock that cleared [linesCleared] lines.
     *
     * @throws IllegalArgumentException if [linesCleared] is outside 0..4
     */
    fun onLock(linesCleared: Int): LockScore {
        require(linesCleared in 0..4) { "linesCleared must be in 0..4, was $linesCleared" }
        val levelBefore = level
        if (linesCleared == 0) {
            combo = -1
            return LockScore(0, 0, -1, false, false)
        }
        var base = BASE_POINTS[linesCleared] * levelBefore
        val isQuad = linesCleared == 4
        val backToBack = isQuad && backToBackActive
        if (backToBack) base = base * 3 / 2
        backToBackActive = isQuad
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
        const val COMBO_POINTS = 50
        const val LINES_PER_LEVEL = 10
    }
}
