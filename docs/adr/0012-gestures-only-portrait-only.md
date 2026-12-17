# 0012. Gestures only and portrait only (personal build)

Status: Accepted

References: owner decision #27, PLAN.md "Controls" and M5.

Implementation: not complete. The button row and the control-scheme setting are removed by #117;
portrait is not yet locked by any issue.

## Context

The game is for one person on one phone (Galaxy S24+, about 384 dp wide). Supporting several input
methods and orientations multiplies layouts, settings and tests.

## Decision

- Input is touch gestures only (ADR 0006): drag to move, tap to rotate (left third: counter-clockwise),
  slow drag down to soft drop, flick down to hard drop, flick up to hold. No on-screen buttons, no
  control-scheme setting, no keyboard or controller support (#52 dropped).
- The layout is portrait only (APP.md section 6), one dark palette (`DuskPalette`), no light theme
  (#40 dropped) and no accessibility pass (#43 dropped).

## Alternatives considered

- **Buttons as an option** (they existed: `ControlButtons.kt`, #25). Discoverable and precise, but
  the 72 dp button row takes height from the board and doubles the input paths to test.
- **Landscape and tablet layouts.** Needed for a store release, not for one phone.
- **Hardware keyboard and controller.** Cheap with Compose key events, but nobody plays that way.

## Consequences

- The board can take almost the full width (#117 targets at least 85% of the screen width).
- Fewer settings and tests; `GameSettings.controlScheme` and `theme` are removed (#117, #36).
- The game is not accessible to players who cannot use gestures; accepted for a personal build.
- Portrait must be enforced in the manifest (`android:screenOrientation="portrait"`); #41 assumes
  #117 adds it, but #117 does not list it. Until then, rotating the phone recreates the activity
  (the ViewModel survives) and shows the portrait layout in landscape.
