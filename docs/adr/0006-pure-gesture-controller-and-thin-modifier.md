# 0006. Gesture recognition as a pure `GestureController` plus a thin modifier

Status: Accepted

References: PLAN.md "Risks", APP.md section 8, issues #28, #55, #81.

## Context

Telling a tap from a drag from a flick decides how the game feels, and the thresholds will be tuned.
Compose's pointer APIs are coroutine based and need a device to exercise.

## Decision

- `input/GestureController.kt` is plain Kotlin with no Android imports: `onDown`, `onMove`, `onUp`,
  `onCancel` take pixel coordinates and millisecond times and return `List<Input>`. Thresholds are
  dp constants converted with the density passed in. It holds per-gesture state (start point, axis
  lock, anchor for column steps, velocity samples in a 100 ms window).
- `input/GestureModifier.kt` provides `Modifier.gameGestures(cellWidthPx, onInput)`: `pointerInput`
  plus `awaitEachGesture`, one fresh controller per gesture, first pointer only, uptime as the clock,
  and `onCancel()` in a `finally` so a held soft drop is always released.

## Alternatives considered

- **Compose's built-in detectors (`detectDragGestures`, `detectTapGestures`, `VelocityTracker`).**
  Less code, but they compete for the same pointer stream, their thresholds are not ours, and the
  combination (axis lock, column stepping, flick on release) still needs custom logic.
- **Recognition inside the engine.** Keeps "feel" in one place, but the engine would learn about
  pixels and density, which are UI concerns.
- **Android `GestureDetector`.** View-based, and not unit-testable without Robolectric.

## Consequences

- `GestureControllerTest` covers the thresholds with synthetic touch sequences on the JVM (the
  largest app test file); the modifier is covered on the emulator (`GameGesturesModifierTest`,
  `GameGesturesTest`).
- The controller needs measured sizes, so the modifier ignores gestures until `cellWidthPx >= 1`
  and the area is at least 10 px wide (#81 fixed a hang on zero width).
- The modifier restarts when `cellWidthPx` changes (`pointerInput(cellWidthPx)`), cancelling a
  gesture in progress.
- Thresholds are compile-time constants; making them settings would need a constructor change.
