package dev.stackfall.data

import kotlinx.serialization.Serializable

/** One finished game as stored in the high score table. */
@Serializable
data class HighScore(
    val score: Long,
    val level: Int,
    val lines: Int,
    val epochMillis: Long,
)
