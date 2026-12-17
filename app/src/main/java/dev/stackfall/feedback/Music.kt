package dev.stackfall.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import dev.stackfall.R
import dev.stackfall.engine.GameStatus

/**
 * Whether the background music plays: the music setting is on, the screen is at least RESUMED,
 * the game is PLAYING and this app holds the audio focus. See APP.md section 9.
 */
internal fun musicShouldPlay(enabled: Boolean, status: GameStatus, resumed: Boolean, hasFocus: Boolean): Boolean =
    enabled && resumed && status == GameStatus.PLAYING && hasFocus

/**
 * Plays the level 1 track on a looping [MediaPlayer], and only while this app holds the audio focus
 * (so the owner's podcasts or music apps are not played over). Call [update] whenever the game phase
 * or the screen's lifecycle changes, and [release] when the game screen leaves.
 */
class Music(context: Context) {

    /** The music setting. Turning it off pauses the track at once; turning it on resumes it if the game is playing. */
    var enabled: Boolean = true
        set(value) {
            field = value
            refresh()
        }

    private var phase = GameStatus.READY
    private var resumed = false
    private var hasFocus = false
    private var focusRequested = false

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val focusRequest: AudioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(MUSIC_ATTRIBUTES)
        .setOnAudioFocusChangeListener { onFocusChange(it) }
        .build()
    private var player: MediaPlayer? = createPlayer(context)

    /** True while the track is playing. */
    internal val isPlaying: Boolean
        get() = player?.isPlaying == true

    /** True while this instance holds an audio focus request. */
    internal val holdsFocus: Boolean
        get() = focusRequested

    /** Playback position in milliseconds, or 0 after [release]. */
    internal val positionMs: Int
        get() = player?.currentPosition ?: 0

    /** Records the current [phase] and whether the screen is [resumed], then starts or pauses the track. */
    fun update(phase: GameStatus, resumed: Boolean) {
        this.phase = phase
        this.resumed = resumed
        refresh()
    }

    /**
     * Reacts to an audio focus change. Gaining the focus resumes the track if it should play. Losing
     * it pauses the track; a permanent loss also gives the focus up, so the next [update] asks again.
     */
    internal fun onFocusChange(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasFocus = true
                refresh()
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                releaseFocus()
                pauseIfPlaying()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
            -> {
                hasFocus = false
                pauseIfPlaying()
            }
        }
    }

    /** Frees the [MediaPlayer] and gives up the audio focus. Safe to call twice; [update] does nothing afterwards. */
    fun release() {
        releaseFocus()
        player?.release()
        player = null
    }

    private fun refresh() {
        val current = player ?: return
        if (enabled && resumed && phase == GameStatus.PLAYING) requestFocus() else releaseFocus()
        if (musicShouldPlay(enabled, phase, resumed, hasFocus)) {
            if (!current.isPlaying) current.start()
        } else {
            pauseIfPlaying()
        }
    }

    private fun pauseIfPlaying() {
        val current = player ?: return
        if (current.isPlaying) current.pause()
    }

    private fun requestFocus() {
        if (focusRequested) return
        hasFocus = audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        focusRequested = hasFocus
    }

    private fun releaseFocus() {
        if (!focusRequested) return
        audioManager.abandonAudioFocusRequest(focusRequest)
        focusRequested = false
        hasFocus = false
    }

    private companion object {
        const val VOLUME = 0.5f

        val MUSIC_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        fun createPlayer(context: Context): MediaPlayer = MediaPlayer().apply {
            setAudioAttributes(MUSIC_ATTRIBUTES)
            context.resources.openRawResourceFd(R.raw.music_level1).use { fd ->
                setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
            }
            prepare()
            isLooping = true
            setVolume(VOLUME, VOLUME)
        }
    }
}
