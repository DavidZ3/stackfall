# 0002. Fixed 1 ms timestep, driven by the Compose frame clock from a ViewModel

Status: Accepted

References: PLAN.md decisions 1 and 2, APP.md section 3, issues #19 and #20.

## Context

Gravity at level 20 moves a piece every 0.46 ms (ENGINE.md section 8), lock delay is 500 ms and
auto-shift repeats every 50 ms by default. The results must not depend on the display's frame rate,
must survive rotation and must stop when the game is not visible.

## Decision

- The engine simulates in steps of exactly 1 ms: `Game.tick(dtMs, inputs)` applies the inputs, then
  runs `dtMs` steps of auto-shift, gravity and lock delay (`Game.step()`).
- `GameViewModel` owns the `Game`. `runFrameLoop()` is `while (true) withFrameNanos { advanceFrame(it) }`,
  launched from `GameScreen` by `LaunchedEffect(viewModel) { viewModel.start(); viewModel.runFrameLoop() }`.
- `advanceFrame` converts the frame delta to whole milliseconds, carries the remainder in
  `remainderNanos`, clamps one frame to `MAX_FRAME_MS = 100`, and resets `lastNanos` on each new loop.
- Inputs from gestures are queued in `pending` and applied at the start of the next frame's tick.

## Alternatives considered

- **Variable timestep (`tick(dt)` with continuous physics).** Fewer iterations, but results depend on
  frame timing, and lock delay and DAS boundaries would need careful interpolation. Not replayable.
- **A dedicated game thread or coroutine on `Dispatchers.Default` with `delay(16)`.** Decouples from
  UI jank, but needs synchronization between the engine and the UI, and `delay` drifts and is not
  vsync aligned. APP.md section 2 keeps everything on the main thread instead.
- **`Choreographer` callbacks or a `SurfaceView` render thread.** Precise vsync, but outside Compose
  and harder to cancel with the screen lifecycle.
- **Running the loop in `viewModelScope`.** Survives the screen, but there is no frame clock there,
  and the game would keep simulating while the screen is gone.

## Consequences

- Frame-rate independence and exact equivalence: `tick(1000)` equals 1000 x `tick(1)`.
- The loop stops when the composable leaves or the window stops producing frames; time does not
  advance in the background (explicit auto-pause arrives with #33).
- Up to 1000 engine steps per second run on the main thread. APP.md section 2 judges this cheap; it
  has not been profiled on the phone.
- Inputs are quantized to frame boundaries: an input is applied at the start of a frame's simulated
  interval, so its effective time can differ from the touch by up to one frame (about 8 to 17 ms).
  Accepted: feel is tuned on the phone (#29).
- Compose is never idle while the game shows, so instrumented tests must drive a manual clock
  (APP.md section 12, ADR 0013). `advanceFrame` is `internal` so JVM tests pass exact frame times
  (`GameViewModelTest`).
