package dev.stackfall.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsTest {

    private val controlScheme = stringPreferencesKey("control_scheme")
    private val dasMs = intPreferencesKey("das_ms")
    private val arrMs = intPreferencesKey("arr_ms")
    private val haptics = booleanPreferencesKey("haptics")
    private val sound = booleanPreferencesKey("sound")
    private val music = booleanPreferencesKey("music")
    private val ghost = booleanPreferencesKey("ghost")
    private val theme = stringPreferencesKey("theme")

    @Test
    fun emptyPreferencesGiveDefaultSettings() {
        assertEquals(GameSettings(), mutablePreferencesOf().toGameSettings())
    }

    @Test
    fun defaultsMatchSpecSection10() {
        val settings = mutablePreferencesOf().toGameSettings()
        assertEquals(ControlScheme.GESTURES, settings.controlScheme)
        assertEquals(170, settings.dasMs)
        assertEquals(50, settings.arrMs)
        assertEquals(true, settings.haptics)
        assertEquals(true, settings.sound)
        assertEquals(true, settings.music)
        assertEquals(true, settings.ghost)
        assertEquals(ThemeChoice.DUSK, settings.theme)
    }

    @Test
    fun dasAboveMaximumIsClampedToMaximum() {
        assertEquals(300, preferencesOf(dasMs to 500).toGameSettings().dasMs)
    }

    @Test
    fun dasBelowMinimumIsClampedToMinimum() {
        assertEquals(50, preferencesOf(dasMs to 10).toGameSettings().dasMs)
    }

    @Test
    fun dasJustBelowMinimumIsClampedToMinimum() {
        assertEquals(50, preferencesOf(dasMs to 49).toGameSettings().dasMs)
    }

    @Test
    fun dasJustAboveMaximumIsClampedToMaximum() {
        assertEquals(300, preferencesOf(dasMs to 301).toGameSettings().dasMs)
    }

    @Test
    fun dasAtBoundariesIsKept() {
        assertEquals(50, preferencesOf(dasMs to 50).toGameSettings().dasMs)
        assertEquals(300, preferencesOf(dasMs to 300).toGameSettings().dasMs)
    }

    @Test
    fun arrAboveMaximumIsClampedToMaximum() {
        assertEquals(100, preferencesOf(arrMs to 200).toGameSettings().arrMs)
    }

    @Test
    fun arrBelowMinimumIsClampedToMinimum() {
        assertEquals(0, preferencesOf(arrMs to -5).toGameSettings().arrMs)
    }

    @Test
    fun arrAtBoundariesIsKept() {
        assertEquals(0, preferencesOf(arrMs to 0).toGameSettings().arrMs)
        assertEquals(100, preferencesOf(arrMs to 100).toGameSettings().arrMs)
    }

    @Test
    fun dasAndArrAreReadFromTheirOwnKeys() {
        val settings = preferencesOf(dasMs to 120, arrMs to 30).toGameSettings()
        assertEquals(120, settings.dasMs)
        assertEquals(30, settings.arrMs)
    }

    @Test
    fun buttonsControlSchemeIsRead() {
        assertEquals(
            ControlScheme.BUTTONS,
            preferencesOf(controlScheme to "BUTTONS").toGameSettings().controlScheme,
        )
    }

    @Test
    fun unknownControlSchemeFallsBackToGestures() {
        assertEquals(
            ControlScheme.GESTURES,
            preferencesOf(controlScheme to "nonsense").toGameSettings().controlScheme,
        )
    }

    @Test
    fun paperThemeIsRead() {
        assertEquals(ThemeChoice.PAPER, preferencesOf(theme to "PAPER").toGameSettings().theme)
    }

    @Test
    fun unknownThemeFallsBackToDusk() {
        assertEquals(ThemeChoice.DUSK, preferencesOf(theme to "nonsense").toGameSettings().theme)
    }

    @Test
    fun hapticsFalseIsRead() {
        assertEquals(false, preferencesOf(haptics to false).toGameSettings().haptics)
    }

    @Test
    fun soundFalseIsRead() {
        assertEquals(false, preferencesOf(sound to false).toGameSettings().sound)
    }

    @Test
    fun musicFalseIsRead() {
        assertEquals(false, preferencesOf(music to false).toGameSettings().music)
    }

    @Test
    fun wrongTypedMusicFallsBackToTrue() {
        assertEquals(true, preferencesOf(intPreferencesKey("music") to 0).toGameSettings().music)
    }

    @Test
    fun ghostFalseIsRead() {
        assertEquals(false, preferencesOf(ghost to false).toGameSettings().ghost)
    }

    @Test
    fun lowercaseControlSchemeFallsBackToGestures() {
        assertEquals(
            ControlScheme.GESTURES,
            preferencesOf(controlScheme to "buttons").toGameSettings().controlScheme,
        )
    }

    @Test
    fun stringUnderDasMsGivesDefaultWhileOtherFieldsStillRead() {
        val settings = preferencesOf(
            stringPreferencesKey("das_ms") to "120",
            arrMs to 30,
            sound to false,
            controlScheme to "BUTTONS",
        ).toGameSettings()
        assertEquals(
            GameSettings(controlScheme = ControlScheme.BUTTONS, arrMs = 30, sound = false),
            settings,
        )
    }

    @Test
    fun intUnderHapticsGivesDefaultWhileOtherFieldsStillRead() {
        val settings = preferencesOf(
            intPreferencesKey("haptics") to 0,
            dasMs to 120,
            theme to "PAPER",
        ).toGameSettings()
        assertEquals(GameSettings(dasMs = 120, theme = ThemeChoice.PAPER), settings)
    }

    @Test
    fun intUnderControlSchemeGivesDefaultWhileOtherFieldsStillRead() {
        val settings = preferencesOf(
            intPreferencesKey("control_scheme") to 1,
            arrMs to 30,
            ghost to false,
        ).toGameSettings()
        assertEquals(GameSettings(arrMs = 30, ghost = false), settings)
    }

    @Test
    fun wrongTypedValueUnderEveryKeyGivesAllDefaults() {
        val settings = preferencesOf(
            intPreferencesKey("control_scheme") to 1,
            stringPreferencesKey("das_ms") to "120",
            stringPreferencesKey("arr_ms") to "30",
            intPreferencesKey("haptics") to 0,
            intPreferencesKey("sound") to 0,
            intPreferencesKey("ghost") to 0,
            intPreferencesKey("music") to 0,
            intPreferencesKey("theme") to 1,
        ).toGameSettings()
        assertEquals(GameSettings(), settings)
    }

    @Test
    fun missingKeysGiveDefaultsWhilePresentKeysAreRead() {
        val settings = preferencesOf(dasMs to 120).toGameSettings()
        assertEquals(GameSettings(dasMs = 120), settings)
    }
}
