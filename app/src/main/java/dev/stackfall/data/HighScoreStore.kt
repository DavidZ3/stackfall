package dev.stackfall.data

import kotlinx.coroutines.flow.Flow

/** The top-10 high score table. */
interface HighScoreStore {
    /** Stored scores, best first. */
    val scores: Flow<List<HighScore>>

    /** Adds the score if it makes the top 10. Returns its 1-based rank, or null. */
    suspend fun submit(score: HighScore): Int?
}

internal const val MAX_SCORES = 10

/**
 * Inserts [new] into [current] and keeps the best [MAX_SCORES] entries, sorted by score
 * descending and then by epoch ascending. Returns the new list and the 1-based rank of [new],
 * or null when the score is not positive or was cut from the list.
 */
internal fun insertScore(current: List<HighScore>, new: HighScore): Pair<List<HighScore>, Int?> {
    if (new.score <= 0) return current to null
    val kept = (current + new)
        .sortedWith(compareByDescending<HighScore> { it.score }.thenBy { it.epochMillis })
        .take(MAX_SCORES)
    val index = kept.indexOfFirst { it === new }
    return kept to (if (index < 0) null else index + 1)
}
