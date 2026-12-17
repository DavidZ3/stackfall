package dev.stackfall.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val CONTROL_SCHEME_KEY = stringPreferencesKey("control_scheme")
private val DAS_MS_KEY = intPreferencesKey("das_ms")
private val ARR_MS_KEY = intPreferencesKey("arr_ms")
private val HAPTICS_KEY = booleanPreferencesKey("haptics")
private val SOUND_KEY = booleanPreferencesKey("sound")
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

    /** The current settings. Emits again whenever any setting changes. */
    val settings: Flow<GameSettings> = dataStore.data.map { it.toGameSettings() }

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

    suspend fun setGhost(value: Boolean) {
        dataStore.edit { it[GHOST_KEY] = value }
    }

    suspend fun setTheme(value: ThemeChoice) {
        dataStore.edit { it[THEME_KEY] = value.name }
    }
}

/**
 * Builds [GameSettings] from stored preferences. Missing keys give the defaults, numeric values
 * are clamped to their range, and unknown enum names fall back to the default.
 */
internal fun Preferences.toGameSettings(): GameSettings {
    val defaults = GameSettings()
    return GameSettings(
        controlScheme = ControlScheme.entries.firstOrNull { it.name == this[CONTROL_SCHEME_KEY] }
            ?: defaults.controlScheme,
        dasMs = (this[DAS_MS_KEY] ?: defaults.dasMs).coerceIn(DAS_MS_RANGE),
        arrMs = (this[ARR_MS_KEY] ?: defaults.arrMs).coerceIn(ARR_MS_RANGE),
        haptics = this[HAPTICS_KEY] ?: defaults.haptics,
        sound = this[SOUND_KEY] ?: defaults.sound,
        ghost = this[GHOST_KEY] ?: defaults.ghost,
        theme = ThemeChoice.entries.firstOrNull { it.name == this[THEME_KEY] } ?: defaults.theme,
    )
}
