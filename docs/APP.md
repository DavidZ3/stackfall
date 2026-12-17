# App specification

Single source of truth for the Android app module `:app`. Issues refer to sections by
number ("APP.md section 5"). If an issue and this document disagree, stop and ask.
Game rules live in `:engine` and are specified in [ENGINE.md](ENGINE.md).

The game is named **Airis** (app label, menu title, text shown to the player). The repository, the
Gradle modules, the package `dev.stackfall`, the applicationId and all code identifiers keep the
name Stackfall; only the player-visible name changes (the rename is its own issue).

## 1. Module and packages

- Gradle module `:app`. `namespace` and `applicationId` are both `dev.stackfall`
  (the applicationId never changes, even if the display name does).
- Kotlin sources: `app/src/main/java/dev/stackfall/...` (Kotlin files in the `java` folder
  is the Android convention). Unit tests: `app/src/test/java/dev/stackfall/...`.
  Instrumented tests: `app/src/androidTest/java/dev/stackfall/...`.
- Packages:

| Package | Contents |
|---|---|
| `dev.stackfall` | `MainActivity` |
| `dev.stackfall.ui.theme` | `Theme.kt` (Material theme), `Palette.kt` (game colors, section 5) |
| `dev.stackfall.game` | `GameViewModel`, `GameScreen`, `Playfield`, `PiecePreview`, `Hud`, `BlockPainter`, `PauseOverlay`, `GameOverOverlay` |
| `dev.stackfall.input` | `GestureController` (pure Kotlin), `GestureModifier.kt` |
| `dev.stackfall.feedback` | `Haptics`, `SoundEffects`, `Music` |
| `dev.stackfall.data` | `DataStore.kt`, `GameSettings`, `SettingsRepository`, `HighScore`, `HighScoreStore`, `HighScoreRepository`, `SavedGameRepository` |
| `dev.stackfall.nav` | `StackfallNavHost`, `Routes` |
| `dev.stackfall.ui.menu`, `.ui.scores`, `.ui.settings` | One screen each |

- Dependencies come only from `gradle/libs.versions.toml`. Do not add libraries that are
  not already in the catalog unless the issue says to.
- No dependency injection framework and no `Application` subclass. Repositories are cheap
  wrappers around the single DataStore (section 10) and are constructed where needed, for
  example `HighScoreRepository(LocalContext.current.applicationContext.dataStore)`.
  ViewModels that need constructor arguments are built with
  `viewModel { GameViewModel(...) }` (the `initializer` overload from
  `androidx.lifecycle.viewmodel.compose`).

## 2. Threading

Everything runs on the main thread: input handling, `Game.tick`, and drawing. The engine is
cheap enough (a few microseconds per ms of simulated time). Do not introduce background
threads or `Dispatchers.Default` for game logic. DataStore calls are `suspend` and run in
`viewModelScope`.

## 3. GameViewModel contract

File `app/src/main/java/dev/stackfall/game/GameViewModel.kt`.

```kotlin
class GameViewModel(private val configFactory: () -> GameConfig = { GameConfig(seed = System.nanoTime()) }) : ViewModel() {
    val state: StateFlow<GameSnapshot>          // latest snapshot, replaced every frame
    val events: SharedFlow<GameEvent>           // MutableSharedFlow(extraBufferCapacity = 64), tryEmit each event
    fun onInput(input: Input)                   // appends to a pending list; applied on the next frame
    fun start()                                 // calls game.start() if READY
    fun pause()
    fun resume()
    fun restart()                               // clear pending inputs, new Game(configFactory()), then start()
    suspend fun runFrameLoop()                  // never returns normally; cancelled when the screen leaves
    internal fun advanceFrame(frameTimeNanos: Long)   // one frame of work; unit tests call this directly
}
```

Exact behavior (`lastNanos = -1L` and `remainderNanos = 0L` are private fields; `restart()`
does not reset them):

```kotlin
suspend fun runFrameLoop() {
    lastNanos = -1L                       // a fresh loop (screen re-entered) must not see a huge gap
    while (true) withFrameNanos { advanceFrame(it) }
}

internal fun advanceFrame(frameTimeNanos: Long) {
    if (lastNanos < 0) { lastNanos = frameTimeNanos; return }
    val total = frameTimeNanos - lastNanos + remainderNanos
    lastNanos = frameTimeNanos
    var dtMs = total / 1_000_000
    remainderNanos = total % 1_000_000
    if (dtMs > MAX_FRAME_MS) { dtMs = MAX_FRAME_MS; remainderNanos = 0 }   // MAX_FRAME_MS = 100L
    val inputs = pending.toList(); pending.clear()
    val result = game.tick(dtMs, inputs)
    result.events.forEach { _events.tryEmit(it) }
    _state.value = result.snapshot
}
```

`start()`, `pause()`, `resume()` and `restart()` also set `_state.value = game.snapshot()`
(and `start()`/`restart()` emit the events returned by `game.start()`), so the UI updates
even before the next frame.

`withFrameNanos` needs a frame clock, so the loop is launched from the composable:
`LaunchedEffect(viewModel) { viewModel.start(); viewModel.runFrameLoop() }` inside `GameScreen`
(`start()` is a no-op unless the game is READY, so a re-run of the effect does not restart it). When the
screen leaves composition the loop is cancelled and simulated time stops.

## 4. Rendering rules

- The well is drawn by one composable, `Playfield`, using a single `Canvas`.
- **Read game state only inside the draw lambda** so new frames redraw without
  recomposing: `Playfield(snapshot: () -> GameSnapshot, ...)`, and in the caller
  `val snapshot by viewModel.state.collectAsStateWithLifecycle()` then pass `{ snapshot }`.
- Geometry: `cell = size.width / 10f`. The Canvas has aspect ratio 1:2 (10 x 20 cells).
  Board row `y` (0..19) is drawn at screen row `19 - y`, so its top edge is
  `(19 - y) * cell`. Cells with `y >= 20` are never drawn.
- Draw order: well background, grid lines (1 px, `gridLine` color, every cell boundary),
  locked cells, ghost piece, active piece, well border (2 dp stroke, `wellBorder`), then the
  line-clear flash (#30) last: white rows, and on a 4-row clear the border again in `accent`.
- `BlockPainter` (file `BlockPainter.kt`) owns the cell look so every screen draws blocks
  the same way:
  - `fun DrawScope.drawBlock(left: Float, top: Float, size: Float, color: Color)`:
    rounded rect inset by `0.06 * size` on each side, corner radius `0.18 * size`, filled
    with `color`; then a highlight: a rounded rect covering the top 35% of the inset area,
    same corner radius, filled with white at alpha 0.18.
  - `fun DrawScope.drawGhost(left: Float, top: Float, size: Float, color: Color)`: same
    rounded rect, stroke only, stroke width `0.08 * size`, `color` at alpha 0.5.
- `PiecePreview(type: PieceType?, palette: Palette, dimmed: Boolean)` draws one piece
  centered in a square, using `type.cells(Rotation.SPAWN)` and the block painter. `null`
  draws nothing. `dimmed` draws at alpha 0.35.

## 5. Palette

The pieces use the classic per-piece colors (owner decision: this is a personal build): I cyan,
O yellow, T purple, S green, Z red, J blue, L orange. The rest of the look is our own.

```kotlin
data class Palette(
    val background: Color, val wellBackground: Color, val gridLine: Color, val wellBorder: Color,
    val text: Color, val textMuted: Color, val accent: Color,
    val pieces: Map<PieceType, Color>,
)
```

`Palette.kt` defines `val DuskPalette` (dark, the only palette; there is no light theme).

| Key | Dusk |
|---|---|
| background | #12131F |
| wellBackground | #1A1C2C |
| gridLine | #26293D |
| wellBorder | #3A3F5C |
| text | #E8E6F0 |
| textMuted | #9A98AC |
| accent | #F2B880 |
| I | #00F0F0 |
| O | #F0F000 |
| T | #A000F0 |
| S | #00F000 |
| Z | #F00000 |
| J | #2060FF |
| L | #F0A000 |

## 6. Game screen layout (portrait)

```
Column(fillMaxSize, background = palette.background, padding 8.dp, verticalArrangement = spacedBy(8.dp))
 ├─ Row(fillMaxWidth, height 60.dp, spacedBy 8.dp, verticalAlignment = Alignment.Bottom)   the top bar, testTag "topBar"
 │   ├─ Column(width 44.dp)     "HOLD" label (textMuted, 10.sp) + PiecePreview(hold, dimmed = !holdAvailable), fillMaxWidth, square
 │   ├─ Hud(Modifier.weight(1f))
 │   ├─ Column                  "NEXT" label + Row(spacedBy 4.dp, verticalAlignment = Alignment.Bottom) of the first
 │   │                          3 next pieces: PiecePreview 44.dp, 30.dp, 30.dp (square)
 │   └─ Pause button (#33)      last child, after the NEXT column: Box 40.dp square, glyph "II" (palette.text, 18.sp),
 │                              testTag "pauseButton", contentDescription "Pause", clickable { viewModel.pause() }
 └─ Box(Modifier.weight(1f).fillMaxWidth().testTag(GESTURE_AREA_TAG).gameGestures(...),
        contentAlignment = Alignment.Center)                                  the gesture area (#117)
     └─ Playfield               aspectRatio(0.5f, matchHeightConstraintsFirst = true), testTag "playfield",
                                Modifier.onSizeChanged { cellPx = it.width / 10f }
```

The outer Column also applies `Modifier.safeDrawingPadding()` so nothing sits under the system bars.
The board gets all the space below the top bar: the full height, or the full width when the
screen is too narrow for a 1:2 rectangle of that height (`aspectRatio` falls back to the width
constraint). On a Pixel 8 that is about 377 dp wide. Only 3 of the 5 next pieces are shown.

The gesture area is the Box that wraps the Playfield, so the whole area under the top bar takes
swipes and taps, not only the well itself (section 8 says how `widthPx` and `cellPx` are measured).
`GESTURE_AREA_TAG` is `"gestureArea"` (`internal const val` in `GameScreen.kt`).

Overlays: `PauseOverlay` (#33) and `GameOverOverlay` (#34) are full-screen and drawn over the
whole screen, consuming all touches. Paused: `PauseOverlay` with three buttons ("Resume",
"Restart", "Quit to menu"); it also appears when the activity is paused (auto-pause) and when
Back is pressed while playing. "Quit to menu" keeps the saved game (#57), so the menu offers
Continue; game over, "Restart" and "Play" clear it. `GameOverOverlay` has testTag
`"gameOverOverlay"` and the buttons "Play again" and "Menu". While the game status is `PLAYING`
the screen is kept on (`Modifier.keepScreenOn()` or `FLAG_KEEP_SCREEN_ON`, tied to the status and
cleared when paused, game over or when the screen leaves).

`Hud`: three labeled values ("SCORE", "LEVEL", "LINES") spread evenly, label in `textMuted` 10.sp, value in
`text` 18.sp, monospaced digits (`fontFeatureSettings = "tnum"`).

## 7. Button controls

Removed (owner decision): the game is played with gestures only (section 8). There are no
on-screen control buttons and no control-scheme setting.

## 8. Gesture controls

`GestureController` (file `input/GestureController.kt`) is pure Kotlin with no Android
imports, so it is unit-tested on the JVM.

```kotlin
class GestureController(private val widthPx: Float, private val cellWidthPx: Float, private val density: Float) {
    fun onDown(x: Float, y: Float, timeMs: Long): List<Input>
    fun onMove(x: Float, y: Float, timeMs: Long): List<Input>
    fun onUp(x: Float, y: Float, timeMs: Long): List<Input>
    fun onCancel(): List<Input>
}
```

Constants (dp values are converted with `px = dp * density`):

| Name | Value |
|---|---|
| TOUCH_SLOP_DP | 12 |
| TAP_MAX_MS | 250 |
| SOFT_DROP_START_DP | 24 |
| FLICK_MIN_DISTANCE_DP | 48 |
| FLICK_MIN_VELOCITY_DP_PER_S | 1500 |
| VELOCITY_WINDOW_MS | 100 |

Screen coordinates: x grows right, **y grows down** (Android convention).

Construction: `require(widthPx >= 1f && cellWidthPx >= 1f && density > 0f)`. (At least 1 px per
cell, because a smaller step can be lost to float rounding when added to a screen coordinate, and
the horizontal step loop would never end.)

What the sizes are: `widthPx` is the width of the whole gesture area (the Box that wraps the
Playfield, section 6, which spans the screen width inside the padding), used only for the tap's
left-third rule. `cellWidthPx` is the width of one cell of the **well** (measured well width / 10,
from the Playfield's `onSizeChanged`), so dragging by one drawn cell moves the piece one column.

- `onDown`: remember start point and time, `anchorX = x`, `axis = UNDECIDED`,
  `softDropping = false`, clear velocity samples, add a sample. Returns empty.
- `onMove`: add a sample; drop samples older than `timeMs - VELOCITY_WINDOW_MS`.
  If `axis == UNDECIDED` and the straight-line distance from start (`hypot(dx, dy)`)
  is `>= TOUCH_SLOP`, lock the axis (the soft-drop check below also runs on this same move):
  HORIZONTAL if `|dx| >= |dy|`, else VERTICAL.
  - HORIZONTAL: while `x - anchorX >= cellWidthPx` emit `MoveRightPressed, MoveRightReleased`
    and `anchorX += cellWidthPx`; while `anchorX - x >= cellWidthPx` emit
    `MoveLeftPressed, MoveLeftReleased` and `anchorX -= cellWidthPx`.
  - VERTICAL: if `!softDropping && y - startY >= SOFT_DROP_START` emit `SoftDropPressed`,
    `softDropping = true`.
- `onUp`: add a sample, then in this order:
  1. If `softDropping`, emit `SoftDropReleased`.
  2. If `axis == UNDECIDED` and `timeMs - startTime <= TAP_MAX_MS`: emit `RotateCcw` if
     `startX < widthPx / 3`, else `RotateCw`.
  3. If `axis == VERTICAL`: compute `vy` in dp/s from the oldest and newest samples in the
     window: `(yNew - yOld) / (tNew - tOld) * 1000 / density` (0 if `tNew == tOld`).
     Total `dyDp = (y - startY) / density`.
     If `dyDp >= FLICK_MIN_DISTANCE && vy >= FLICK_MIN_VELOCITY` emit `HardDrop`.
     If `dyDp <= -FLICK_MIN_DISTANCE && vy <= -FLICK_MIN_VELOCITY` emit `Hold`.
  4. Reset state (the gesture is over; a later `onCancel` emits nothing).
- `onCancel`: emit `SoftDropReleased` if `softDropping`; reset state.
- Velocity uses only samples inside the window: a sample is dropped when its time is
  `< timeMs - VELOCITY_WINDOW_MS` (a sample exactly 100 ms old is kept).

`GestureModifier.kt` provides
`fun Modifier.gameGestures(cellWidthPx: Float, onInput: (Input) -> Unit): Modifier`, implemented with
`pointerInput(cellWidthPx) { awaitEachGesture { ... } }` (restarts when the cell size changes). For
each gesture it creates a fresh `GestureController(widthPx = size.width, cellWidthPx, density)`, but
only if `size.width >= 10` and `cellWidthPx >= 1f`; otherwise it ignores that gesture (consumes
nothing). It uses `PointerInputChange.uptimeMillis` as the time and tracks only the first pointer.
If the gesture ends without the first pointer going up (a cancel, or the coroutine being cancelled
because the cell size changed or the screen left), it calls the controller's `onCancel()` in a
`finally`, so a held soft drop is always released.
`GameScreen` measures the well with `Modifier.onSizeChanged { cellPx = it.width / 10f }` on the
Playfield call site (state `var cellPx by remember { mutableFloatStateOf(0f) }`) and applies
`Modifier.gameGestures(cellPx, viewModel::onInput)` to the Box that wraps the Playfield
(`Box(Modifier.weight(1f).fillMaxWidth().testTag(GESTURE_AREA_TAG).gameGestures(...), contentAlignment = Alignment.Center)`).

## 9. Feedback (haptics and sound)

The game screen collects `viewModel.events` in a `LaunchedEffect` and forwards each event to
`Haptics` and `SoundEffects`, each of which checks its own enabled flag.

- `Haptics(view: View)`: `PieceLocked` -> `HapticFeedbackConstants.CLOCK_TICK`;
  `LinesCleared` -> `CONFIRM` on API 30+, else `VIRTUAL_KEY`; `GameOver` -> `LONG_PRESS`.
  Uses `view.performHapticFeedback(...)`.
- `SoundEffects(context)`: one `SoundPool` (max 4 streams, `USAGE_GAME`), WAV files in
  `app/src/main/res/raw/`: `sfx_move`, `sfx_rotate`, `sfx_lock`, `sfx_hold`, `sfx_clear`,
  `sfx_clear4`, `sfx_levelup`, `sfx_gameover`. `LinesCleared` with 4 rows plays `sfx_clear4`,
  otherwise `sfx_clear`. `release()` is called when the game screen leaves.
- `Music(context)`: one looping `MediaPlayer` playing `R.raw.music_level1` (OGG Vorbis,
  `USAGE_GAME`, `CONTENT_TYPE_MUSIC`, volume 0.5). It plays only while the music setting is on,
  the game phase is `PLAYING` and the screen is at least `RESUMED`; otherwise it is paused (and
  resumes from the same position). `release()` is called when the game screen leaves.
  The tracks and their licenses are listed in `docs/ASSETS.md`.

## 10. Persistence

One Preferences DataStore named `"stackfall"`, declared once, top level, in
`app/src/main/java/dev/stackfall/data/DataStore.kt`:
`val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "stackfall")`.
Always call it on the application context (`context.applicationContext.dataStore`).

| Key | Type | Default | Owner |
|---|---|---|---|
| `das_ms` | Int, 50..300 | 170 | SettingsRepository |
| `arr_ms` | Int, 0..100 | 50 | SettingsRepository |
| `haptics` | Boolean | true | SettingsRepository |
| `sound` | Boolean | true | SettingsRepository |
| `music` | Boolean | true | SettingsRepository |
| `ghost` | Boolean | true | SettingsRepository |
| `high_scores` | String (JSON list of `HighScore`) | `[]` | HighScoreRepository |
| `saved_game` | String (JSON, or absent) | absent | SavedGameRepository |

JSON uses `kotlinx.serialization` (`Json { ignoreUnknownKeys = true }`).

Reading never crashes on bad stored data: a missing key, a value of the wrong type (for example a
String under `das_ms`), an unknown enum name (matched case-sensitively) or unparseable JSON each
fall back to that key's default. A read failure of the whole file (`IOException`) is treated as
empty preferences.

## 11. Navigation

`StackfallNavHost` with string routes from `object Routes`:
`MENU = "menu"`, `GAME = "game"`, `GAME_CONTINUE = "game/continue"`, `SCORES = "scores"`,
`SETTINGS = "settings"`. Start destination is `MENU` (until M4 lands, `MainActivity` shows
`GameScreen` directly).

## 12. Testing

- JVM unit tests (`./gradlew :app:testDebugUnitTest`) use `kotlin.test` annotations and
  assertions (`import kotlin.test.Test`), backed by JUnit 4.
- Instrumented tests (`./gradlew :app:connectedDebugAndroidTest`) need a running emulator or
  device; see README. Tests of the whole screen use `createAndroidComposeRule<MainActivity>()`;
  tests of one composable in isolation (the HUD, a preview) use `createComposeRule()`.
- The game screen's frame loop requests a frame forever, so Compose never becomes idle while it
  runs. Every instrumented test that shows `GameScreen` must set
  `composeRule.mainClock.autoAdvance = false` first, then drive time explicitly with
  `composeRule.mainClock.advanceTimeByFrame()` / `advanceTimeBy(ms)` before asserting. Never
  work around it by removing the frame loop or using `waitForIdle` with auto-advance on.
- Once the app starts on the menu (#32), a screen test reaches the game by clicking "Play": set
  `autoAdvance = false` before the click, then `advanceTimeByFrame()` (a few times if needed)
  until `onNodeWithTag("playfield")` exists. Never turn auto-advance back on while the game shows.
- A game started from the screen has a random seed, so its first piece is random. A screen test
  that depends on the piece (for example a rotation, which an O piece never does) must check the
  active piece first and restart until it has a suitable one (bounded loop), or assert something
  every piece satisfies. A test that passes for six pieces out of seven is flaky.
- Anything that needs eyes on a real screen (feel, layout on a phone) is a `human` issue.
