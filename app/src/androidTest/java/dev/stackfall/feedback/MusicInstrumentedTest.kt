package dev.stackfall.feedback

import android.media.AudioManager
import androidx.test.platform.app.InstrumentationRegistry
import dev.stackfall.engine.GameStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Checks [Music] with a real MediaPlayer on the device. MediaPlayer calls run on the main thread,
 * as the game screen runs them.
 */
class MusicInstrumentedTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var music: Music

    @Before
    fun createMusic() {
        music = onMain { Music(instrumentation.targetContext) }
    }

    @After
    fun releaseMusic() {
        onMain { music.release() }
    }

    @Test
    fun playingAndResumedStartsPlayback() {
        onMain { music.update(GameStatus.PLAYING, resumed = true) }
        assertTrue(onMain { music.isPlaying })
    }

    @Test
    fun pausedGameStopsPlaybackAndPlayingResumesFromTheSamePosition() {
        onMain { music.update(GameStatus.PLAYING, resumed = true) }
        awaitOnMain("playback should advance past 300 ms") { music.positionMs >= 300 }

        onMain { music.update(GameStatus.PAUSED, resumed = true) }
        assertFalse(onMain { music.isPlaying })
        val pausedAt = onMain { music.positionMs }
        assertTrue("playback should have advanced before the pause", pausedAt >= 300)

        onMain { music.update(GameStatus.PLAYING, resumed = true) }
        assertTrue(onMain { music.isPlaying })
        // MediaPlayer reports the position from the audio output, which lags a few tens of
        // milliseconds right after a start (seen: 107 paused, 85 on the first read after resume).
        // A restart from the beginning would read about 0 here, far below the tolerance.
        val resumedAt = onMain { music.positionMs }
        assertTrue(
            "resumed at $resumedAt ms, paused at $pausedAt ms: playback restarted from earlier than the pause",
            resumedAt >= pausedAt - RESUME_LATENCY_TOLERANCE_MS,
        )
    }

    @Test
    fun disablingStopsPlaybackAndPlayingDoesNotRestartIt() {
        onMain { music.update(GameStatus.PLAYING, resumed = true) }
        assertTrue(onMain { music.isPlaying })

        onMain { music.enabled = false }
        assertFalse(onMain { music.isPlaying })

        onMain { music.update(GameStatus.PLAYING, resumed = true) }
        assertFalse(onMain { music.isPlaying })
    }

    @Test
    fun transientFocusLossPausesAndGainResumesPlayback() {
        onMain { music.update(GameStatus.PLAYING, resumed = true) }
        assertTrue(onMain { music.isPlaying })

        onMain { music.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) }
        assertFalse(onMain { music.isPlaying })

        onMain { music.onFocusChange(AudioManager.AUDIOFOCUS_GAIN) }
        assertTrue(onMain { music.isPlaying })
    }

    @Test
    fun permanentFocusLossPausesPlayback() {
        onMain { music.update(GameStatus.PLAYING, resumed = true) }
        assertTrue(onMain { music.isPlaying })

        onMain { music.onFocusChange(AudioManager.AUDIOFOCUS_LOSS) }
        assertFalse(onMain { music.isPlaying })
    }

    @Test
    fun focusGainDoesNotStartPlaybackWhileTheGameIsPaused() {
        onMain { music.update(GameStatus.PLAYING, resumed = true) }
        onMain { music.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) }
        onMain { music.update(GameStatus.PAUSED, resumed = true) }

        onMain { music.onFocusChange(AudioManager.AUDIOFOCUS_GAIN) }
        assertFalse(onMain { music.isPlaying })
    }

    @Test
    fun notResumedDoesNotPlayEvenWhilePlaying() {
        onMain { music.update(GameStatus.PLAYING, resumed = false) }
        assertFalse(onMain { music.isPlaying })
    }

    @Test
    fun focusIsHeldWhilePlayingAndGivenUpWhenPausedOrReleased() {
        onMain { music.update(GameStatus.PLAYING, resumed = true) }
        assertTrue(onMain { music.holdsFocus })

        onMain { music.update(GameStatus.PAUSED, resumed = true) }
        assertFalse(onMain { music.holdsFocus })

        onMain { music.update(GameStatus.PLAYING, resumed = true) }
        assertTrue(onMain { music.holdsFocus })

        onMain { music.release() }
        assertFalse(onMain { music.holdsFocus })
    }

    @Test
    fun releaseTwiceAndUpdateAfterReleaseDoNotThrow() {
        onMain { music.update(GameStatus.PLAYING, resumed = true) }
        onMain { music.release() }
        onMain { music.release() }
        onMain { music.update(GameStatus.PLAYING, resumed = true) }
        assertFalse(onMain { music.isPlaying })
        assertEquals(0, onMain { music.positionMs })
    }

    /** Runs [block] on the main thread and returns its result, rethrowing any failure on the test thread. */
    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    /** Polls [condition] on the main thread for up to five seconds, then fails with [message]. */
    private fun awaitOnMain(message: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        while (!onMain(condition)) {
            check(System.currentTimeMillis() < deadline) { message }
            Thread.sleep(POLL_MS)
        }
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val POLL_MS = 20L
        const val RESUME_LATENCY_TOLERANCE_MS = 100
    }
}
