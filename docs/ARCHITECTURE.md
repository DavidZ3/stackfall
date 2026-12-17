# Architecture

How Airis (repository, Gradle project and package name: Stackfall) is built, described from the code
as it is. The specs say what the code must do: [ENGINE.md](ENGINE.md) (game rules) and
[APP.md](APP.md) (Android app). This document says how the pieces fit together and why. The
reasons behind individual choices are recorded as decision records in [adr/](adr/README.md).

Where the code and the specs differ, this document says so (section 12). The specs win: a
difference is either work in flight (an open issue) or a spec gap to raise on an issue.

**Last reviewed:** `main` at `c2fd55e` ("App: haptic feedback (#31) (#115)"),
2026-12-17. See the review log at the end.

## 1. Purpose and constraints

- A falling-block puzzle game for one person: the owner sideloads a debug APK on a Samsung Galaxy
  S24+ (about 384 dp wide). Development and instrumented tests run on the `Pixel_8_API_36` emulator.
  There is no store release (PLAN.md, "Dropped").
- Gestures only, portrait only, one dark palette (PLAN.md "Controls" and M5; ADR 0012).
- Game feel is the main product risk (PLAN.md "Risks"), so timing rules live in a deterministic,
  test-first engine and the app is a thin shell around it (ADR 0001, 0002).
- Work is done by implementer agents from fully specified GitHub issues and checked by separate
  reviewer agents (AGENTS.md, REVIEWING.md, ADR 0013). The architecture favours small files with
  pure functions that a reviewer can test and mutate on the JVM.
- Toolchain (PLAN.md, `gradle/libs.versions.toml`): Kotlin 2.4.21, AGP 9.5.3, Gradle 9.6.0,
  Compose BOM 2026.12.00, compile SDK 37.2, target SDK 36, min SDK 26, JVM target 17.

## 2. Module map

Two Gradle modules (`settings.gradle.kts`: `include(":engine", ":app")`).

```mermaid
flowchart LR
    subgraph app [":app (Android application, Compose)"]
        MainActivity --> game
        game["dev.stackfall.game"] --> input["dev.stackfall.input"]
        game --> theme["dev.stackfall.ui.theme"]
        game -.-> feedback["dev.stackfall.feedback"]
        game -.-> data["dev.stackfall.data"]
    end
    subgraph engine [":engine (pure Kotlin/JVM)"]
        enginepkg["dev.stackfall.engine"]
    end
    app --> engine
```

Dotted arrows are planned wiring: today `GameScreen` uses `feedback.Haptics` but not `SoundEffects`, and nothing uses `data` yet (section 12).

### 2.1 `:engine` (`engine/`)

Kotlin/JVM library (`engine/build.gradle.kts` applies only `kotlin.jvm`), one package
`dev.stackfall.engine`, Kotlin standard library only. Tests run on JUnit 5 through `kotlin-test`.

| Group | Files | Role |
|---|---|---|
| Value types | `Cell.kt`, `PieceType.kt`, `Rotation.kt`, `ActivePiece.kt` | Shapes as literal tables, immutable data classes |
| Board | `Board.kt`, `Collision.kt`, `LineClear.kt` | Immutable 10 x 40 grid with text fixtures; extension helpers `canPlace`, `dropDistance`, `ghostOf`, `isGrounded`, `fullRows`, `clearRows` |
| Rules | `Rotator.kt`, `Spawner.kt`, `Gravity.kt` | Stateless objects: wall kicks, spawn and game-over checks, the speed curve |
| Stateful parts | `LockDelay.kt`, `AutoShift.kt`, `HoldSlot.kt`, `Scoring.kt`, `PieceQueue.kt`, `BagRandomizer.kt`, `Rng.kt` | Small mutable classes, each stepped or called by `Game` |
| Facade | `Game.kt`, `GameConfig.kt`, `GameStatus.kt`, `Input.kt`, `GameEvent.kt`, `GameSnapshot.kt` (also holds `TickResult`), `SavedGame.kt` | The only types the app needs |
| Misc | `EngineInfo.kt` | `VERSION = "0.1.0"`, from the scaffold |

`Game` is the deep module of the engine: its interface is `start()`, `pause()`, `resume()`,
`tick(dtMs, inputs)`, `snapshot()`, `save()` and `Game.restore(saved)`; everything else is an
implementation detail it composes. The stateful helpers are public classes (the spec gives each a
public API and its own test file), but the app only calls `Game`, the value types and `Board`.

### 2.2 `:app` (`app/`)

Android application, `namespace` and `applicationId` `dev.stackfall` (`app/build.gradle.kts`).
Sources under `app/src/main/java/dev/stackfall/`.

| Package | Files today | Role |
|---|---|---|
| `dev.stackfall` | `MainActivity.kt` | Single activity; `setContent { StackfallTheme { GameScreen() } }` |
| `dev.stackfall.game` | `GameViewModel.kt`, `GameScreen.kt`, `Playfield.kt`, `LineFlash.kt`, `PiecePreview.kt`, `BlockPainter.kt`, `Hud.kt`, `ControlButtons.kt` | Frame loop, screen layout, drawing |
| `dev.stackfall.input` | `GestureController.kt` (pure), `GestureModifier.kt` | Touch to `Input` |
| `dev.stackfall.feedback` | `Haptics.kt`, `SoundEffects.kt` | Event to haptic (wired, #31) and event to sound (not wired yet, #39) |
| `dev.stackfall.data` | `GameSettings.kt`, `SettingsRepository.kt`, `HighScore.kt`, `HighScoreStore.kt`, `HighScoreRepository.kt`, `SavedGameRepository.kt` | DataStore repositories (not wired yet) |
| `dev.stackfall.ui.theme` | `Theme.kt`, `Palette.kt` | Material dark scheme, game colors |

APP.md section 1 also lists `nav`, `ui.menu`, `ui.scores`, `ui.settings`, `Music`,
`PauseOverlay`, `GameOverOverlay` and `data/DataStore.kt`; those arrive with #32 to #36, #57
and #118.

### 2.3 Dependency rules

1. `:engine` depends on nothing but the Kotlin standard library. No Android, no coroutines, no
   `kotlin.random`, no `System.currentTimeMillis()`/`nanoTime()` (ENGINE.md section 1). Engine
   types carry no serialization annotations: `SavedGameRepository.kt` mirrors them in DTOs.
2. `:app` depends on `:engine` (`implementation(project(":engine"))`), never the reverse.
3. Inside `:app`:
   - `input.GestureController` imports only `dev.stackfall.engine.Input` and `kotlin.math`; it must
     stay free of Android imports so it runs in JVM tests (APP.md section 8).
   - `data` and `feedback` must not depend on `game` or on Compose UI. They take engine types
     (`GameEvent`, `SavedGame`) and Android services (`Context`, `DataStore`).
   - `game` is the composition layer: it may use `input`, `feedback`, `data` and `ui.theme`.
     Planned `nav` and `ui.*` screens sit above `game`.
   - `ui.theme` depends only on Compose graphics and `engine.PieceType`.
4. New libraries only from `gradle/libs.versions.toml`, and only when an issue authorizes them
   (AGENTS.md 3.6).

Nothing enforces rules 1 and 3 mechanically except the module boundary for rule 1 (`:engine` has
no Android dependency on its classpath, so an Android import does not compile). A reviewer checks
the rest.

## 3. Core data flow

```mermaid
flowchart TD
    touch["Touch (pointerInput)"] --> gm["Modifier.gameGestures"]
    gm --> gc["GestureController (pure)"]
    gc -- "List<Input>" --> onInput["GameViewModel.onInput: pending list"]
    clock["withFrameNanos (Compose frame clock)"] --> af["GameViewModel.advanceFrame"]
    onInput --> af
    af -- "tick(dtMs, inputs)" --> game["Game (engine)"]
    game -- "TickResult" --> af
    af -- "snapshot" --> state["StateFlow<GameSnapshot>"]
    af -- "events, tryEmit" --> events["SharedFlow<GameEvent>"]
    state --> screen["GameScreen: Hud, PiecePreview, overlay"]
    state --> pf["Playfield Canvas (reads snapshot in draw)"]
    events --> collector["One collector in GameScreen"]
    collector --> flash["LineFlash state"] --> pf
    collector --> haptics["Haptics (#31)"]
    collector -.-> fb["SoundEffects, Music (planned)"]
```

1. **Input.** `Modifier.gameGestures(cellWidthPx, onInput)` (`input/GestureModifier.kt`) runs
   `awaitEachGesture`, builds a fresh `GestureController` per gesture and forwards its `Input`s.
   Today `GameScreen.kt` applies it to the middle `Row` (tag `gestureArea`), and `ControlButtons`
   also calls `viewModel::onInput` from a bottom button row.
2. **Queueing.** `GameViewModel.onInput` appends to `pending`. Inputs are applied at the start of
   the next frame's `tick`, before that frame's simulated milliseconds (ENGINE.md 14.1). An input
   is therefore quantized to a frame boundary: up to one frame of latency, and its simulated time is
   the start of the frame, not the moment of the touch.
3. **Frame loop.** `GameScreen` runs `LaunchedEffect(viewModel) { viewModel.start(); viewModel.runFrameLoop() }`.
   `runFrameLoop` is `while (true) withFrameNanos { advanceFrame(it) }`. `advanceFrame` converts the
   frame delta to whole milliseconds, carries the sub-millisecond remainder, clamps a frame to
   `MAX_FRAME_MS = 100`, drains `pending`, calls `game.tick(dtMs, inputs)`, emits each event with
   `tryEmit`, then sets `_state.value = result.snapshot` (APP.md section 3).
4. **Simulation.** `Game.tick` applies inputs in order, then runs `dtMs` steps of exactly 1 ms
   (auto-shift, gravity, lock delay). Events accumulate in order and are returned with a fresh
   snapshot (`Game.kt`).
5. **Rendering.** `GameScreen` collects `state` with `collectAsStateWithLifecycle()`. `Playfield`
   receives `snapshot = { snapshot }` and reads it inside the `Canvas` draw lambda.
6. **Feedback.** One `LaunchedEffect(viewModel) { viewModel.events.collect { ... } }` in
   `GameScreen` turns `LinesCleared` into a `LineFlash` (`lineFlashFor(event.rows, System.nanoTime())`).
   It also forwards every event to `Haptics` (`remember(view) { Haptics(view) }` with `view = LocalView.current`,
   #31). Sounds (#39) and music (#118) are specified to hook into this same
   collector or the screen lifecycle.
7. **Persistence.** Repositories exist and are tested but nothing calls them yet. The plan: high
   scores are submitted by the ViewModel on `GameOver` (#34), a paused game is saved by the
   ViewModel (#57), settings are read in the navigation destination and passed down (#36).

## 4. Threading and lifecycle

- Everything runs on the main thread: gesture handling, `Game.tick`, drawing (APP.md section 2).
  The engine is single-threaded and not thread-safe; that is fine because only the main thread
  touches it. `pending` is a plain `MutableList` for the same reason.
- DataStore calls are `suspend` functions; DataStore does its file IO on its own dispatcher.
- The `GameViewModel` is created with `viewModel()` in `GameScreen`, so today it is scoped to the
  activity. After #32 it is scoped to the GAME back-stack entry (a fresh game per Play).
- The frame loop runs inside a composition `LaunchedEffect`, so it is cancelled when `GameScreen`
  leaves composition, and it only advances when Compose produces frames. `runFrameLoop` resets
  `lastNanos` so a re-entered loop does not see a huge gap; `MAX_FRAME_MS` bounds any gap that slips
  through. While the app is in the background no frames are produced, so simulated time stops; there
  is no explicit auto-pause until #33 (`LifecycleEventEffect(ON_PAUSE) { viewModel.pause() }`).
- `SoundEffects` owns a `SoundPool` and must be `release()`d when the screen leaves (#39 adds the
  `DisposableEffect`). `Music` (#118) will own a `MediaPlayer` with the same rule.

## 5. State model

- **Engine state.** `Game` holds private mutable state (`board`, `active`, `randomizer`, `queue`,
  `holdSlot`, `scoring`, `lockDelay`, `autoShift`, `softDropHeld`, `gravityAccumulator`, `lowestY`,
  `elapsedMs`). The lifecycle is `GameStatus` READY -> PLAYING <-> PAUSED, and PLAYING -> GAME_OVER.
  `tick` is a no-op unless PLAYING; `start` throws unless READY.
- **Snapshots.** `GameSnapshot` is a data class of immutable values: `Board` is immutable (every
  change returns a new board, `Board.kt`), `ActivePiece` is a data class, and `next` is a copy
  (`PieceQueue.preview` returns `queue.toList()`). A snapshot can be held across frames and shared
  with the UI without copying. Equality is structural, so `StateFlow` drops a snapshot equal to the
  previous one (this matters for animations, section 7).
- **Events.** `GameEvent` is a sealed interface of data classes and objects (`GameEvent.kt`). They
  describe what happened in one call, in order, for side effects that the snapshot cannot express
  (sounds, haptics, flashes, score submission).
- **Save and restore.** `Game.save()` returns `SavedGame`, plain data with every field needed to
  rebuild an identical game (ENGINE.md section 15); `Game.restore(saved)` builds a PAUSED game. Held
  keys are deliberately not saved. `SavedGameRepository.kt` maps `SavedGame` to `SavedGameDto`
  (`@Serializable`, enums as names) and stores it as JSON under `saved_game`. `decodeSavedGame`
  validates by calling `Game.restore` and returns null on any `IllegalArgumentException`
  (kotlinx `SerializationException` is a subclass). Known gaps: `Game.restore` does not check that
  the active piece exists and fits the board, and the JSON has no schema version (#137, #140).
- **UI state.** `GameScreen` holds only screen-local state in `remember`: `cellPx` (measured well
  cell width) and `lineFlash`. Everything about the game is in the snapshot.

## 6. Determinism and randomness

- All randomness comes from `Rng` (SplitMix64, `Rng.kt`), seeded explicitly. `BagRandomizer` deals
  7-bags with a Fisher-Yates shuffle over `PieceType.entries` (whose order is normative) and
  `PieceQueue` keeps the preview full.
- Time enters only as `dtMs`, and is simulated in 1 ms steps, so `tick(1000)` equals 1000 x
  `tick(1)` without input (ENGINE.md 14.1).
- The same `GameConfig` (including `seed`) and the same `(dtMs, inputs)` script always give the
  same `TickResult`s. `GameInputTest.goldenReplayMatchesReferenceModel` pins one scripted game
  against values from a reference model, and `replayIsDeterministic` replays a pseudo-random script
  (`ScriptedInputs.kt`) twice.
- The app supplies the nondeterminism: `GameViewModel`'s default `configFactory` uses
  `GameConfig(seed = System.nanoTime())`, frame times come from the display, and gestures from
  the user. Recording `(seed, dtMs, inputs)` would be enough for replays (dropped: #51).
- Save and restore keep determinism across process death: `rngState` and `bagRemaining` are saved,
  and the restore contract says a restored game ticks identically to the original.

## 7. Rendering

- One `Canvas` per drawn thing: `Playfield` (the well) and `PiecePreview` (hold and next). No
  Views, no `SurfaceView`, no game engine (ADR 0004).
- `Playfield` reads the snapshot and the flash only inside the draw lambda (APP.md section 4), so a
  new snapshot invalidates drawing. Draw order: well background, grid, locked cells, ghost, active
  piece, border, line flash rows, quad border (`PlayfieldCanvas`).
- Pure geometry is separated from drawing and tested on the JVM (ADR 0005): `visibleCells`,
  `ghostCells`, `cellOrigin` (`Playfield.kt`), `previewBlocks`, `previewCellOrigins`,
  `previewColor` (`PiecePreview.kt`), `blockRect`, `highlightRect`, `ghostStrokeWidth`
  (`BlockPainter.kt`), `flashAlpha`, `flashRows`, `quadBorderAlpha`, `lineFlashFor`
  (`LineFlash.kt`). The composables only loop over the results and call `drawBlock`/`drawGhost`/
  `drawRect`.
- Time for animations: the flash takes its start and "now" from `System.nanoTime()`
  (`PlayfieldCanvas` has a `nanoTime` parameter so `LineFlashRenderTest` can fix the clock). It is
  not the frame clock and not game time.
- Recomposition: `GameScreen` itself reads `snapshot.score`, `snapshot.hold`, `snapshot.next` and
  `snapshot.status` during composition, so `GameScreen` recomposes on every frame while playing
  (every snapshot differs because `elapsedMs` grows). Child composables are skipped when their
  arguments are unchanged (strong skipping is the default with this Kotlin version), so the cost is
  the `GameScreen` body, not a full redraw of the tree. This is weaker than the APP.md section 4
  intent ("new frames redraw without recomposing"), which today holds only for the `Playfield`.

## 8. Testing architecture

| Layer | Where | Runner | What it covers |
|---|---|---|---|
| Engine unit tests | `engine/src/test/kotlin/...` (21 test classes and the `ScriptedInputs.kt` helper) | JUnit 5 via `kotlin-test` | Every rule, golden values from the spec, text-fixture boards, golden replay, determinism, save/restore round trips |
| App JVM tests | `app/src/test/java/...` (12 files) | JUnit 4 via `kotlin-test-junit`, `kotlinx-coroutines-test` | Pure functions extracted from composables, `GestureController`, `GameViewModel.advanceFrame` and `runFrameLoop` (with `BroadcastFrameClock`), repositories over a real `PreferenceDataStoreFactory` file in a `TemporaryFolder`, `soundFor`, `hapticFor` |
| Instrumented tests | `app/src/androidTest/java/...` (8 files) | `AndroidJUnitRunner`, Compose UI test | Launch smoke test, gestures wired into the screen, haptics wired into the screen (a recording `View` provided through `LocalView`), `Haptics` against a real `View`, the gesture modifier in isolation, HUD layout, flash pixels (`captureToImage`), control buttons |

Notes:

- No Robolectric. Anything that needs Android at runtime is either kept out of the tested function
  (`soundFor` returns `R.raw` ids, which exist in local unit tests; Haptics' `hapticFor` uses
  compile-time constants) or tested on the emulator.
- The frame loop requests frames forever, so Compose is never idle. Every instrumented test that
  shows `GameScreen` sets `composeRule.mainClock.autoAdvance = false` and advances the clock by hand
  (APP.md section 12). Tests that depend on the first piece must check it and restart (bounded),
  because the screen's seed is random.
- `GameViewModel.advanceFrame` is `internal` so tests drive frames with exact nanosecond times
  instead of a real clock.
- Instrumented tests do not run in CI (section 9). They run on the one shared emulator, taken in
  turns with the `/c/dev/.emulator-lock` directory (AGENTS.md section 4; #121 adds a second slot).
  A PR that adds or changes instrumented tests must pass three consecutive runs (AGENTS.md 5,
  REVIEWING.md 4).
- Review is part of the test architecture: each PR gets a separate reviewer agent that does a
  written mutation pass of at least 8 plausible bugs (REVIEWING.md 3). #132 adds PIT for `:engine`.
- The sound effect generator has its own tests: `tools/test_make_sfx.py`, run in CI with
  `python3`.

## 9. Build, CI and distribution

- `./gradlew test lint assembleDebug` is the gate, locally and in CI (`.github/workflows/ci.yml`,
  `build` job: Ubuntu, Temurin 21, `gradle/actions/setup-gradle`). It also runs
  `python3 tools/test_make_sfx.py` and uploads the lint report.
- On a push to `main`, the `build` job uploads `app-debug.apk` as the `stackfall-debug-apk`
  artifact (30 days), and a separate `release` job (the only job with `contents: write`) deletes
  and recreates the `latest` prerelease with the APK as `stackfall.apk`.
- Debug builds are signed with the committed `app/debug.keystore` (standard `android` passwords,
  `.gitignore` re-includes it with `!app/debug.keystore`), so every CI and local build has the same
  certificate and installs over the previous one (ADR 0014).
- `versionCode = 1` and `versionName = "0.1.0"` never change, so the installed APK does not say which
  commit it came from (#143).
- A `release` build type with R8 (`isMinifyEnabled`, `isShrinkResources`) and an optional upload
  key from `keystore.properties` or `SIGNING_*` variables still exists (#44, #45), and README.md
  still documents it, but the signed release path was dropped (PLAN.md, #46, #47, #56, #96). CI
  does not build it.
- `android:allowBackup="false"` (`AndroidManifest.xml`): uninstalling the app erases settings,
  scores and saved games.

## 10. Known limitations and risks

| Risk | Where | Tracking |
|---|---|---|
| `GameScreen` collects every responsibility: layout, frame loop launch, event collector, flash, haptics, sounds, music, pause, back handling, keep-screen-on, overlays, settings wiring, and test hooks for each | `game/GameScreen.kt` and #31, #33, #34, #36, #39, #114, #117, #118 | #141 |
| `GameViewModel`'s constructor grows one nullable dependency per feature (`highScores`, `savedGames`, `initialGame`, then mode and stats), each with a "never touch `viewModelScope` when null" rule, and mode-specific end-of-game recording | `game/GameViewModel.kt`, #34, #57, #49, #50, #53 | #142 |
| Save/restore is not closed: new `Game` state (T-spin tracking in #48) and new `GameConfig` fields (mode, sprint goal in #49) must be added to `SavedGame`, the DTO and `restore` by hand; `Game.restore` accepts a missing or overlapping active piece, which crashes on the first tick or lock | `engine/Game.kt`, `data/SavedGameRepository.kt` | #137, #140 |
| A crash on the phone leaves no trace, and the APK carries no build identity | `MainActivity.kt`, `app/build.gradle.kts` | #143 |
| Animations use `System.nanoTime()` and only advance when the snapshot changes: a line flash that starts in the same tick as game over (or right before pause) stays frozen under the overlay | `LineFlash.kt`, `Playfield.kt`, `GameScreen.kt` | #141 |
| Events emitted with no collector are dropped (`MutableSharedFlow` without replay). `start()` runs in a different `LaunchedEffect` than the collector, so the first `Spawned` can be lost. Harmless for feedback; anything that must see every event (scores, saves, stats) belongs in the ViewModel | `GameViewModel.kt`, `GameScreen.kt` | ADR 0007 |
| Inputs are quantized to frame boundaries (section 3) | `GameViewModel.advanceFrame` | Accepted (ADR 0002) |
| Portrait is not enforced: the manifest has no `screenOrientation`, and no issue adds it (#41 assumes #117 does) | `AndroidManifest.xml` | Spec gap, reported to the orchestrator |
| Instrumented tests only run locally on a shared emulator; CI cannot catch a UI regression | `ci.yml` | Accepted (ADR 0013) |
| Three repositories implement "wrong type falls back to default" three ways (`asMap()` lookup by name, `as?` cast, `ClassCastException` catch) | `data/*Repository.kt` | Minor; unify when next touched |
| Dead release-signing path documented in README.md | `app/build.gradle.kts`, `README.md` | Minor |

## 11. Where the code is going

Open issues that change the architecture, in the order their dependencies imply:

1. v1 app shell (#31 haptics merged as PR #115): #32 menu and navigation -> #117 gestures-only layout,
   #118 music, #128 Airis rename, #35 high scores screen -> #33 pause -> #34 game over and score
   submission -> #36 settings screen and wiring -> #39 sound wiring, #57 saved game and Continue
   -> #114 flash wiring test. #41 icon and splash, #116 classic colors (PR #120).
2. Stretch, one at a time: #48 T-spins (engine) -> #49 Sprint (engine `GameMode`, sprint times,
   mode picker, HUD timer) -> #50 Zen (no game over) -> #53 lifetime statistics (event collector in
   the ViewModel, stats screen).
3. Infra and tests: #121 emulator slots (PR #131), #130 DataStore test flake (PR #133), #132 PIT mutation testing (PR #134), and the test-audit issues #135 to #139 (#137 also makes `Game.restore` reject inconsistent saves).

## 12. Code versus spec at the reviewed commit

| Spec says | Code at `c2fd55e` | Status |
|---|---|---|
| APP.md 6: top bar (HOLD, HUD, 3 NEXT, pause) above a gesture Box with the Playfield; padding 8.dp; HUD 10/18 sp | HUD row on top, a middle Row (HOLD column, Playfield, NEXT column with 5 previews) as the gesture area, `ControlButtons` row at the bottom; padding 12.dp; HUD 12/20 sp | #117, #33 |
| APP.md 7: no on-screen buttons | `ControlButtons.kt` and `ControlButtonsTest.kt` exist and are used | #117 |
| APP.md 5: classic piece colors | `DuskPalette.pieces` are the earlier pastel colors | #116, PR #120 |
| APP.md 6: `GameOverOverlay`, `PauseOverlay` | An inline "Game over" box with "Play again" in `GameScreen` | #33, #34 |
| APP.md 1, 11: `nav`, menu, scores and settings screens | `MainActivity` shows `GameScreen` directly (APP.md 11 allows this until M4) | #32, #35, #36 |
| APP.md 10: `data/DataStore.kt`, `music` key, no control scheme or theme | No `DataStore.kt`; `GameSettings` has `controlScheme` and `theme`, no `music` | #32, #117, #118, #36 |
| APP.md 9: Haptics, SoundEffects and Music wired to events | The flash and `Haptics` are wired (one collector); `SoundEffects` exists unwired; no `Music`; `haptics.enabled` is not yet tied to a setting | #39, #118, #36 |
| PLAN.md: the player sees "Airis" | `app_name` is `Stackfall` | #128 |
| PLAN.md and #118 name the game state type | Code calls it `GameStatus`; #118's spec says `GamePhase` | Spec typo in #118 |
| PLAN.md: portrait only | Not enforced (section 10) | Spec gap |

## Review log

| Date | `main` commit | Reviewed | Notes |
|---|---|---|---|
| 2026-12-17 | `c2fd55e` | Whole repo: specs, build, CI, tools, all `engine` and `app` sources and tests, merged PRs #58 to #129 and #115, open issues and PRs | First version of this document and ADRs 0001 to 0014; filed #140 to #143 |
