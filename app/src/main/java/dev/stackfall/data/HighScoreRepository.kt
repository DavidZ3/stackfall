package dev.stackfall.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private const val HIGH_SCORES_NAME = "high_scores"
private val HIGH_SCORES_KEY = stringPreferencesKey(HIGH_SCORES_NAME)
private val scoresSerializer = ListSerializer(HighScore.serializer())
private val json = Json { ignoreUnknownKeys = true }

/** Decodes the stored JSON list. Null, blank or unparseable text gives an empty list. */
internal fun decodeScores(text: String?): List<HighScore> {
    if (text.isNullOrBlank()) return emptyList()
    return try {
        json.decodeFromString(scoresSerializer, text)
    } catch (e: SerializationException) {
        emptyList()
    }
}

/**
 * The raw text under `high_scores`. A value of another type under that name reads as null,
 * so it decodes to an empty list instead of throwing.
 */
private fun Preferences.highScoresText(): String? =
    asMap().entries.firstOrNull { it.key.name == HIGH_SCORES_NAME }?.value as? String

/** [HighScoreStore] backed by the `high_scores` key of a Preferences DataStore. */
class HighScoreRepository(private val dataStore: DataStore<Preferences>) : HighScoreStore {

    /** A read failure of the whole file counts as empty preferences; other errors propagate. */
    private val preferences: Flow<Preferences> = dataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    override val scores: Flow<List<HighScore>> =
        preferences.map { prefs -> decodeScores(prefs.highScoresText()) }

    override suspend fun submit(score: HighScore): Int? {
        var rank: Int? = null
        dataStore.edit { prefs ->
            val (updated, insertedRank) = insertScore(decodeScores(prefs.highScoresText()), score)
            rank = insertedRank
            if (insertedRank != null) {
                prefs[HIGH_SCORES_KEY] = json.encodeToString(scoresSerializer, updated)
            }
        }
        return rank
    }
}
