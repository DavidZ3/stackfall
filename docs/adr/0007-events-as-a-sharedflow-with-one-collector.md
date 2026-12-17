# 0007. Game events as a `SharedFlow` consumed by one collector

Status: Accepted

References: PLAN.md decision 3, APP.md sections 3 and 9, #30, #31.

## Context

Some reactions are not state: a sound when a piece locks, a haptic tick, a flash when rows clear,
submitting a score at game over. The snapshot only shows the result, not what happened in between
(several events can happen in one frame).

## Decision

- `Game.tick` and `Game.start` return the ordered list of `GameEvent`s of that call.
- `GameViewModel` re-emits each one with `tryEmit` into `MutableSharedFlow<GameEvent>(extraBufferCapacity = 64)`
  and exposes it as `events: SharedFlow<GameEvent>`.
- `GameScreen` has exactly one `LaunchedEffect(viewModel) { viewModel.events.collect { ... } }`
  that dispatches every event to all screen-side consumers (today the line flash and `Haptics`; #31 required
  haptics to join this collector instead of adding a second one).
- Anything that must not miss an event (high score submission #34, saved game clearing #57, stats
  #53) is handled inside the ViewModel when the event is produced, not by a UI collector.

## Alternatives considered

- **Callbacks on `Game`** (`onLock = { ... }`). Direct, but the engine would call into UI code during
  a tick and ordering with the snapshot would be implicit.
- **Events inside the snapshot** (`GameSnapshot.events`). One stream, but `StateFlow` conflates, so
  events would be lost or duplicated when snapshots are skipped or equal.
- **`Channel` instead of `SharedFlow`.** Guarantees delivery to one receiver and buffers while nobody
  listens, but then the first collector takes each event and a second consumer would steal events.
- **One collector per consumer.** Simple to add, but the dispatch order between consumers is
  undefined and each consumer needs its own lifecycle handling.
- **`MutableSharedFlow(replay = n)`.** Fixes the dropped early events (a late collector gets the last
  n), but a collector that restarts (screen re-entered) would replay old events and play their
  sounds and haptics twice; a small replay would need de-duplication, so it is not used.

## Consequences

- Events are best effort for the UI: with no subscriber (before the collector's `LaunchedEffect`
  runs, or after the screen leaves) they are dropped. `start()` runs in a separate effect from the
  collector, so the first `Spawned` can be dropped today; harmless because nothing reacts to it.
- `tryEmit` never suspends the frame loop; if a collector fell more than 64 events behind, newer
  events would be dropped silently. The collector runs on the main thread like the producer, so this
  needs a pathological frame. #136 adds tests that pin the buffer contract.
- The single collector concentrates wiring in `GameScreen`; #141 proposes one `GameFeedback` seam so
  the collector calls one thing.
