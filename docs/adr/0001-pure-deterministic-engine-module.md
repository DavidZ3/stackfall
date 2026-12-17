# 0001. A pure, deterministic engine module separate from Android

Status: Accepted

References: PLAN.md "Architecture", issue #1. Implemented in `:engine`.

## Context

The rules of the genre (gravity, lock delay, wall kicks, auto-shift, scoring) are where the bugs
are, and game feel depends on their exact timing. The work is done by agents from specs with exact
reference values, so the rules must be checkable quickly, repeatably and without a device.

## Decision

Put all game rules in a Gradle module `:engine` (Kotlin/JVM, `engine/build.gradle.kts` applies only
`kotlin.jvm`) with the Kotlin standard library as its only dependency. Time and randomness are
inputs: `tick(dtMs, inputs)` and `GameConfig.seed`. ENGINE.md section 1 forbids Android, coroutines,
`kotlin.random` and wall-clock calls in the module. Randomness comes only from the spec's SplitMix64
`Rng` (`Rng.kt`) feeding a 7-bag (`BagRandomizer.kt`). `:app` depends on `:engine`, never the reverse.

## Alternatives considered

- **Rules inside the app module, in the ViewModel or in composables.** One module less and no API
  boundary to design. But tests need Android or Robolectric, the rules mix with lifecycle code, and
  nothing stops a `System.nanoTime()` from creeping into a rule.
- **A Kotlin Multiplatform common module.** Same purity, plus a future desktop or web build. Costs
  KMP Gradle setup and slower builds for a target nobody asked for (personal Android build).
- **Real-time engine with wall-clock timers.** Simpler to write first, but untestable to the
  millisecond and impossible to replay or save/restore exactly.

## Consequences

- The engine suite (`engine/src/test`, 266 `@Test` methods at `c2fd55e`) runs on the JVM in seconds,
  with golden values from the spec, text fixtures (`Board.fromText`) and replay tests
  (`GameInputTest.goldenReplayMatchesReferenceModel`, `replayIsDeterministic`).
- Save/restore can promise an identical continuation (ENGINE.md 15, `SaveRestoreTest`).
- The module boundary enforces "no Android"; the other bans (coroutines, `kotlin.random`, wall
  clock) are enforced only by review.
- The app has to supply the nondeterminism (seed from `System.nanoTime()` in `GameViewModel`) and
  translate engine types for persistence (DTOs in `data/SavedGameRepository.kt`), since engine
  types carry no serialization annotations.
- Every new piece of mutable `Game` state must also be saved (#140).
