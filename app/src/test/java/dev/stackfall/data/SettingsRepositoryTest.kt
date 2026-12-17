package dev.stackfall.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.intPreferencesKey
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun TestScope.newStore(scope: CoroutineScope = backgroundScope): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, "test.preferences_pb") },
        )

    @Test
    fun freshStoreEmitsDefaultSettings() = runTest {
        val repository = SettingsRepository(newStore())
        assertEquals(GameSettings(), repository.settings.first())
    }

    @Test
    fun eachSetterChangesOnlyItsOwnField() = runTest {
        val repository = SettingsRepository(newStore())
        var expected = GameSettings()

        repository.setControlScheme(ControlScheme.BUTTONS)
        expected = expected.copy(controlScheme = ControlScheme.BUTTONS)
        assertEquals(expected, repository.settings.first())

        repository.setDasMs(120)
        expected = expected.copy(dasMs = 120)
        assertEquals(expected, repository.settings.first())

        repository.setArrMs(30)
        expected = expected.copy(arrMs = 30)
        assertEquals(expected, repository.settings.first())

        repository.setHaptics(false)
        expected = expected.copy(haptics = false)
        assertEquals(expected, repository.settings.first())

        repository.setSound(false)
        expected = expected.copy(sound = false)
        assertEquals(expected, repository.settings.first())

        repository.setGhost(false)
        expected = expected.copy(ghost = false)
        assertEquals(expected, repository.settings.first())

        repository.setMusic(false)
        expected = expected.copy(music = false)
        assertEquals(expected, repository.settings.first())

        repository.setTheme(ThemeChoice.PAPER)
        expected = expected.copy(theme = ThemeChoice.PAPER)
        assertEquals(expected, repository.settings.first())
    }

    @Test
    fun setDasMsStoresClampedValue() = runTest {
        val store = newStore()
        val repository = SettingsRepository(store)

        repository.setDasMs(1000)
        assertEquals(300, store.data.first()[intPreferencesKey("das_ms")])
        assertEquals(300, repository.settings.first().dasMs)

        repository.setDasMs(10)
        assertEquals(50, store.data.first()[intPreferencesKey("das_ms")])
    }

    @Test
    fun setArrMsStoresClampedValue() = runTest {
        val store = newStore()
        val repository = SettingsRepository(store)

        repository.setArrMs(-1)
        assertEquals(0, store.data.first()[intPreferencesKey("arr_ms")])
        assertEquals(0, repository.settings.first().arrMs)

        repository.setArrMs(500)
        assertEquals(100, store.data.first()[intPreferencesKey("arr_ms")])
    }

    @Test
    fun unreadableFileEmitsDefaultSettingsInsteadOfThrowing() = runTest {
        File(tempFolder.root, "test.preferences_pb").writeBytes(byteArrayOf(0x7f, 0x01, 0x02, 0x03))
        val repository = SettingsRepository(newStore())
        assertEquals(GameSettings(), repository.settings.first())
    }

    @Test
    fun failureThatIsNotIOExceptionIsNotSwallowed() = runTest {
        val failingStore = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow { throw IllegalStateException("boom") }

            override suspend fun updateData(
                transform: suspend (t: Preferences) -> Preferences,
            ): Preferences = throw UnsupportedOperationException("not used")
        }
        assertFailsWith<IllegalStateException> { SettingsRepository(failingStore).settings.first() }
    }

    @Test
    fun valuesWrittenByOneRepositoryArePersistedToTheSameFile() = runTest {
        val writerJob = Job()
        val writerScope = CoroutineScope(StandardTestDispatcher(testScheduler) + writerJob)
        val writer = SettingsRepository(newStore(writerScope))
        writer.setTheme(ThemeChoice.PAPER)
        writer.setDasMs(1000)
        writer.setGhost(false)
        writerJob.cancelAndJoin()

        val reader = SettingsRepository(newStore())
        assertEquals(
            GameSettings(theme = ThemeChoice.PAPER, dasMs = 300, ghost = false),
            reader.settings.first(),
        )
    }
}
