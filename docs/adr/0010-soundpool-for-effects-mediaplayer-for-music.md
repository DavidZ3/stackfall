# 0010. `SoundPool` for sound effects, `MediaPlayer` for music

Status: Accepted. `SoundEffects` is implemented (#107) but not wired into the screen (#39); `Music` is #118.

## Context

Effects are eight short WAVs that must start within a frame of the event, sometimes several at once
(a lock and a clear in the same frame). Music is one long looping OGG track that pauses with the game.

## Decision

- `feedback/SoundEffects.kt`: one `SoundPool` (4 streams, `USAGE_GAME`, `CONTENT_TYPE_SONIFICATION`),
  all eight `R.raw.sfx_*` loaded in `init` with the load listener registered first, played only once
  loaded and only when `enabled`. The event-to-sound mapping is a pure function `soundFor(event)`
  (tested on the JVM, `SoundEffectsTest`). `release()` when the screen leaves.
- `feedback/Music.kt` (#118): one looping `MediaPlayer` for `R.raw.music_level1` at volume 0.5,
  playing only while enabled, the game is PLAYING and the screen is RESUMED (pure decision
  `musicShouldPlay`), resuming from the same position.

## Alternatives considered

- **`MediaPlayer` for everything.** One API, but high start latency and one decoder per player.
- **`AudioTrack` or Oboe/AAudio with our own mixer.** Lowest latency and full control, but native code
  or a mixer to write and test for eight blips.
- **ExoPlayer/Media3 for music.** Better streaming and gapless playlists; a large dependency for one
  local looping file.
- **`SoundPool` for music too.** Not meant for long files (size limit, decoded into memory).

## Consequences

- Two lifecycles to manage on the screen (`release()` on dispose for both), plus the music's
  dependence on the lifecycle state; #141 proposes one `GameFeedback` owner.
- An effect requested before its sample loads is skipped silently (by design).
- `SoundPool` and `MediaPlayer` cannot run in JVM tests, so tests cover the pure decisions and an
  instrumented test covers the player (#118).
