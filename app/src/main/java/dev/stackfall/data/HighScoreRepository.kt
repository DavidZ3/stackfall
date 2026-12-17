package dev.stackfall.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val HIGH_SCORES_KEY = stringPreferencesKey("high_scores")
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

/** [HighScoreStore] backed by the `high_scores` key of a Preferences DataStore. */
class HighScoreRepository(private val dataStore: DataStore<Preferences>) : HighScoreStore {

    override val scores: Flow<List<HighScore>> =
        dataStore.data.map { prefs -> decodeScores(prefs[HIGH_SCORES_KEY]) }

    override suspend fun submit(score: HighScore): Int? {
        var rank: Int? = null
        dataStore.edit { prefs ->
            val (updated, insertedRank) = insertScore(decodeScores(prefs[HIGH_SCORES_KEY]), score)
            rank = insertedRank
            if (insertedRank != null) {
                prefs[HIGH_SCORES_KEY] = json.encodeToString(scoresSerializer, updated)
            }
        }
        return rank
    }
}
