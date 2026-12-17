package dev.stackfall.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val CONTROL_SCHEME_KEY = stringPreferencesKey("control_scheme")
private val DAS_MS_KEY = intPreferencesKey("das_ms")
private val ARR_MS_KEY = intPreferencesKey("arr_ms")
private val HAPTICS_KEY = booleanPreferencesKey("haptics")
private val SOUND_KEY = booleanPreferencesKey("sound")
private val MUSIC_KEY = booleanPreferencesKey("music")
private val GHOST_KEY = booleanPreferencesKey("ghost")
private val THEME_KEY = stringPreferencesKey("theme")

private val DAS_MS_RANGE = 50..300
private val ARR_MS_RANGE = 0..100

/**
 * Reads and writes [GameSettings] in a Preferences DataStore.
 *
 * Setters clamp numeric values to their range before storing them, so the stored values are
 * always valid.
 */
class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    /**
     * The current settings. Emits again whenever any setting changes. A file that cannot be read
     * (an [IOException]) emits the default settings instead of failing the flow.
     */
    val settings: Flow<GameSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { it.toGameSettings() }

    suspend fun setControlScheme(value: ControlScheme) {
        dataStore.edit { it[CONTROL_SCHEME_KEY] = value.name }
    }

    suspend fun setDasMs(value: Int) {
        dataStore.edit { it[DAS_MS_KEY] = value.coerceIn(DAS_MS_RANGE) }
    }

    suspend fun setArrMs(value: Int) {
        dataStore.edit { it[ARR_MS_KEY] = value.coerceIn(ARR_MS_RANGE) }
    }

    suspend fun setHaptics(value: Boolean) {
        dataStore.edit { it[HAPTICS_KEY] = value }
    }

    suspend fun setSound(value: Boolean) {
        dataStore.edit { it[SOUND_KEY] = value }
    }

    suspend fun setMusic(value: Boolean) {
        dataStore.edit { it[MUSIC_KEY] = value }
    }

    suspend fun setGhost(value: Boolean) {
        dataStore.edit { it[GHOST_KEY] = value }
    }

    suspend fun setTheme(value: ThemeChoice) {
        dataStore.edit { it[THEME_KEY] = value.name }
    }
}

/**
 * Builds [GameSettings] from stored preferences. Each key is read on its own: a missing key, a
 * value of the wrong type, or an unknown enum name gives that key's default, numeric values are
 * clamped to their range, and the other keys are unaffected.
 */
internal fun Preferences.toGameSettings(): GameSettings {
    val defaults = GameSettings()
    return GameSettings(
        controlScheme = enumOr(CONTROL_SCHEME_KEY, defaults.controlScheme),
        dasMs = intOr(DAS_MS_KEY, defaults.dasMs).coerceIn(DAS_MS_RANGE),
        arrMs = intOr(ARR_MS_KEY, defaults.arrMs).coerceIn(ARR_MS_RANGE),
        haptics = booleanOr(HAPTICS_KEY, defaults.haptics),
        sound = booleanOr(SOUND_KEY, defaults.sound),
        music = booleanOr(MUSIC_KEY, defaults.music),
        ghost = booleanOr(GHOST_KEY, defaults.ghost),
        theme = enumOr(THEME_KEY, defaults.theme),
    )
}

/** The value stored under [key] if it is an Int, otherwise [default]. */
private fun Preferences.intOr(key: Preferences.Key<Int>, default: Int): Int =
    asMap()[key] as? Int ?: default

/** The value stored under [key] if it is a Boolean, otherwise [default]. */
private fun Preferences.booleanOr(key: Preferences.Key<Boolean>, default: Boolean): Boolean =
    asMap()[key] as? Boolean ?: default

/** The constant of [E] whose name is stored under [key], otherwise [default] (case-sensitive). */
private inline fun <reified E : Enum<E>> Preferences.enumOr(
    key: Preferences.Key<String>,
    default: E,
): E {
    val stored = asMap()[key] as? String
    return enumValues<E>().firstOrNull { it.name == stored } ?: default
}
