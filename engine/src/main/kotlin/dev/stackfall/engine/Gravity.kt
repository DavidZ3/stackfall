package dev.stackfall.engine

import kotlin.math.pow

/** Gravity speed curve: how long a piece takes to fall one row at a given level. */
object Gravity {
    private const val MIN_LEVEL = 1
    private const val MAX_LEVEL = 20

    /**
     * Milliseconds per row of falling at [level].
     *
     * Levels below 1 behave as level 1, and levels above 20 behave as level 20.
     */
    fun msPerRow(level: Int): Double {
        val lvl = level.coerceIn(MIN_LEVEL, MAX_LEVEL)
        return 1000.0 * (0.8 - (lvl - 1) * 0.007).pow(lvl - 1)
    }
}
