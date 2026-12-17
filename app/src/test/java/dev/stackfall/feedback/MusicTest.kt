package dev.stackfall.feedback

import dev.stackfall.engine.GameStatus
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Checks the music decision against the APP.md section 9 rule (setting on, screen resumed, game
 * PLAYING) plus the audio focus rule: no music while another app holds the audio focus.
 */
class MusicTest {

    @Test
    fun playsOnlyWhenEnabledResumedPlayingAndFocused() {
        assertEquals(
            true,
            musicShouldPlay(enabled = true, status = GameStatus.PLAYING, resumed = true, hasFocus = true),
        )
    }

    @Test
    fun withoutFocusDoesNotPlayWhilePlaying() {
        assertEquals(
            false,
            musicShouldPlay(enabled = true, status = GameStatus.PLAYING, resumed = true, hasFocus = false),
        )
    }

    @Test
    fun readyDoesNotPlay() {
        assertEquals(
            false,
            musicShouldPlay(enabled = true, status = GameStatus.READY, resumed = true, hasFocus = true),
        )
    }

    @Test
    fun pausedDoesNotPlay() {
        assertEquals(
            false,
            musicShouldPlay(enabled = true, status = GameStatus.PAUSED, resumed = true, hasFocus = true),
        )
    }

    @Test
    fun gameOverDoesNotPlay() {
        assertEquals(
            false,
            musicShouldPlay(enabled = true, status = GameStatus.GAME_OVER, resumed = true, hasFocus = true),
        )
    }

    @Test
    fun notResumedDoesNotPlayWhilePlaying() {
        assertEquals(
            false,
            musicShouldPlay(enabled = true, status = GameStatus.PLAYING, resumed = false, hasFocus = true),
        )
    }

    @Test
    fun disabledDoesNotPlayWhilePlaying() {
        assertEquals(
            false,
            musicShouldPlay(enabled = false, status = GameStatus.PLAYING, resumed = true, hasFocus = true),
        )
    }

    @Test
    fun truthTableOverEnabledResumedFocusAndEveryStatus() {
        // Expected values written out from the rule, not computed: 2 x 2 x 2 x 4 rows.
        // Only the row with every condition true plays.
        val table = listOf(
            Row(true, GameStatus.READY, true, true) to false,
            Row(true, GameStatus.PLAYING, true, true) to true,
            Row(true, GameStatus.PAUSED, true, true) to false,
            Row(true, GameStatus.GAME_OVER, true, true) to false,
            Row(true, GameStatus.READY, false, true) to false,
            Row(true, GameStatus.PLAYING, false, true) to false,
            Row(true, GameStatus.PAUSED, false, true) to false,
            Row(true, GameStatus.GAME_OVER, false, true) to false,
            Row(true, GameStatus.READY, true, false) to false,
            Row(true, GameStatus.PLAYING, true, false) to false,
            Row(true, GameStatus.PAUSED, true, false) to false,
            Row(true, GameStatus.GAME_OVER, true, false) to false,
            Row(true, GameStatus.READY, false, false) to false,
            Row(true, GameStatus.PLAYING, false, false) to false,
            Row(true, GameStatus.PAUSED, false, false) to false,
            Row(true, GameStatus.GAME_OVER, false, false) to false,
            Row(false, GameStatus.READY, true, true) to false,
            Row(false, GameStatus.PLAYING, true, true) to false,
            Row(false, GameStatus.PAUSED, true, true) to false,
            Row(false, GameStatus.GAME_OVER, true, true) to false,
            Row(false, GameStatus.READY, false, true) to false,
            Row(false, GameStatus.PLAYING, false, true) to false,
            Row(false, GameStatus.PAUSED, false, true) to false,
            Row(false, GameStatus.GAME_OVER, false, true) to false,
            Row(false, GameStatus.READY, true, false) to false,
            Row(false, GameStatus.PLAYING, true, false) to false,
            Row(false, GameStatus.PAUSED, true, false) to false,
            Row(false, GameStatus.GAME_OVER, true, false) to false,
            Row(false, GameStatus.READY, false, false) to false,
            Row(false, GameStatus.PLAYING, false, false) to false,
            Row(false, GameStatus.PAUSED, false, false) to false,
            Row(false, GameStatus.GAME_OVER, false, false) to false,
        )
        assertEquals(32, table.size)
        for ((row, want) in table) {
            assertEquals(
                want,
                musicShouldPlay(row.enabled, row.phase, row.resumed, row.hasFocus),
                "enabled=${row.enabled} phase=${row.phase} resumed=${row.resumed} hasFocus=${row.hasFocus}",
            )
        }
    }

    private data class Row(
        val enabled: Boolean,
        val phase: GameStatus,
        val resumed: Boolean,
        val hasFocus: Boolean,
    )
}
