package dev.stackfall.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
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
    fun concurrentSubmitsAreAllStoredWithConsistentRanks() = runTest {
        val file = File(tempFolder.root, "test.preferences_pb")
        val repository = HighScoreRepository(dataStore(backgroundScope, file))

        // Submitted in this order, the sequential ranks are 1, 2, 1, 3, 2 (300; 100 below it;
        // 500 on top; 200 between 300 and 100; 400 between 500 and 300).
        val submitted = listOf(300L, 100L, 500L, 200L, 400L)
        val ranks = submitted
            .mapIndexed { i, value -> async { repository.submit(score(value, epoch = i + 1L)) } }
            .awaitAll()

        assertEquals(listOf(1, 2, 1, 3, 2), ranks)
        assertEquals(listOf(500L, 400L, 300L, 200L, 100L), repository.scores.first().map { it.score })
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
    fun valueOfWrongTypeUnderHighScoresKeyEmitsEmptyListAndSubmitStillWorks() = runTest {
        val file = File(tempFolder.root, "test.preferences_pb")
        val store = dataStore(backgroundScope, file)
        val repository = HighScoreRepository(store)
        store.edit { it[intPreferencesKey("high_scores")] = 5 }

        assertEquals(emptyList(), repository.scores.first())
        assertEquals(1, repository.submit(score(100)))
        assertEquals(listOf(100L), repository.scores.first().map { it.score })
    }

    @Test
    fun ioExceptionWhileReadingEmitsEmptyList() = runTest {
        val repository = HighScoreRepository(FailingDataStore(IOException("disk gone")))

        assertEquals(emptyList(), repository.scores.first())
    }

    @Test
    fun nonIoReadFailurePropagates() = runTest {
        val repository = HighScoreRepository(FailingDataStore(IllegalStateException("bug")))

        assertFailsWith<IllegalStateException> { repository.scores.first() }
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
        val firstJob = Job()
        val firstScope = CoroutineScope(firstJob + Dispatchers.IO)
        try {
            val first = HighScoreRepository(dataStore(firstScope, file))
            first.submit(score(250, epoch = 5))
        } finally {
            // DataStore releases the file only when the scope job has completed, and cancel()
            // returns before that, so wait for it before opening a second store on the file.
            firstJob.cancelAndJoin()
        }

        val second = HighScoreRepository(dataStore(backgroundScope, file))

        assertEquals(listOf(HighScore(score = 250, level = 1, lines = 0, epochMillis = 5)), second.scores.first())
    }

    /** A DataStore whose reads always fail with [error]. */
    private class FailingDataStore(private val error: Throwable) : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow<Preferences> { throw error }

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            throw error
    }
}
