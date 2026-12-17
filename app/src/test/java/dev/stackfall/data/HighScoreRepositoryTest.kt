package dev.stackfall.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class HighScoreRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun dataStore(scope: CoroutineScope, file: File): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })

    private fun score(value: Long, epoch: Long = 1L) =
        HighScore(score = value, level = 1, lines = 0, epochMillis = epoch)

    @Test
    fun freshStoreEmitsEmptyList() = runTest {
        val file = File(tempFolder.root, "test.preferences_pb")
        val repository = HighScoreRepository(dataStore(backgroundScope, file))

        assertEquals(emptyList(), repository.scores.first())
    }

    @Test
    fun submitReturnsRanksAndScoresAreStoredBestFirst() = runTest {
        val file = File(tempFolder.root, "test.preferences_pb")
        val repository = HighScoreRepository(dataStore(backgroundScope, file))

        assertEquals(1, repository.submit(score(300, epoch = 1)))
        assertEquals(2, repository.submit(score(200, epoch = 2)))
        assertEquals(1, repository.submit(score(400, epoch = 3)))

        assertEquals(listOf(400L, 300L, 200L), repository.scores.first().map { it.score })
    }

    @Test
    fun submitStoresJsonListUnderHighScoresKey() = runTest {
        val file = File(tempFolder.root, "test.preferences_pb")
        val store = dataStore(backgroundScope, file)
        val repository = HighScoreRepository(store)

        repository.submit(score(300, epoch = 4))

        val raw = store.data.first()[stringPreferencesKey("high_scores")]
        assertEquals(listOf(score(300, epoch = 4)), decodeScores(raw))
    }

    @Test
    fun scoreOutsideTopTenReturnsNullAndLeavesStoredListUnchanged() = runTest {
        val file = File(tempFolder.root, "test.preferences_pb")
        val repository = HighScoreRepository(dataStore(backgroundScope, file))
        for (i in 10 downTo 1) {
            repository.submit(score(i * 100L, epoch = i.toLong()))
        }
        val before = repository.scores.first()

        assertNull(repository.submit(score(50, epoch = 99)))

        assertEquals(before, repository.scores.first())
    }

    @Test
    fun garbageStoredUnderKeyEmitsEmptyListAndSubmitStillWorks() = runTest {
        val file = File(tempFolder.root, "test.preferences_pb")
        val store = dataStore(backgroundScope, file)
        val repository = HighScoreRepository(store)
        store.edit { it[stringPreferencesKey("high_scores")] = "{garbage" }

        assertEquals(emptyList(), repository.scores.first())
        assertEquals(1, repository.submit(score(100)))
        assertEquals(listOf(100L), repository.scores.first().map { it.score })
    }

    @Test
    fun rejectedSubmitWritesNothing() = runTest {
        val file = File(tempFolder.root, "test.preferences_pb")
        val store = dataStore(backgroundScope, file)
        val repository = HighScoreRepository(store)
        store.edit { it[stringPreferencesKey("high_scores")] = "{garbage" }

        assertNull(repository.submit(score(0)))

        assertEquals("{garbage", store.data.first()[stringPreferencesKey("high_scores")])
    }

    @Test
    fun scoresPersistAcrossRepositoriesOverTheSameFile() = runTest {
        val file = File(tempFolder.root, "test.preferences_pb")
        val firstScope = CoroutineScope(Job() + Dispatchers.IO)
        val first = HighScoreRepository(dataStore(firstScope, file))
        first.submit(score(250, epoch = 5))
        firstScope.cancel()

        val second = HighScoreRepository(dataStore(backgroundScope, file))

        assertEquals(listOf(HighScore(score = 250, level = 1, lines = 0, epochMillis = 5)), second.scores.first())
    }
}
