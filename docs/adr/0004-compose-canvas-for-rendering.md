# 0004. Compose `Canvas` for the playfield, Compose for everything else

Status: Accepted

References: PLAN.md "Tech stack", APP.md section 4. Implemented in `Playfield.kt`, `PiecePreview.kt`, `BlockPainter.kt`.

## Context

The game draws a 10 x 20 grid of rounded blocks, a ghost, previews and a flash, plus menus, overlays
and settings. One person maintains it through agents, and screens are tested with Compose UI tests.

## Decision

Use Jetpack Compose for all UI. The well is one `Canvas` composable (`Playfield`) that reads the
snapshot inside its draw lambda; previews are small `Canvas`es (`PiecePreview`). Block appearance is
centralized in `DrawScope.drawBlock` and `DrawScope.drawGhost` (`BlockPainter.kt`).

## Alternatives considered

- **Android Views with a custom `View.onDraw`.** Mature and fast, but two UI toolkits (Views for the
  game, Compose for menus) and View tests instead of Compose tests.
- **`SurfaceView`/`TextureView` with a render thread.** Best for heavy, high-frequency drawing; adds a
  second thread, manual lifecycle and synchronization, and makes UI tests and semantics harder. The
  well is at most 200 blocks (two rounded rects each) plus grid lines per frame, which does not need it.
- **A game engine (libGDX, Godot, Unity, Korge).** Brings loops, audio and sprites, but a large
  dependency, a different build and test story, and nothing the genre needs that Compose lacks.
- **OpenGL ES directly (`GLSurfaceView`).** GPU batching, shaders for glow or particle effects,
  and a render thread; costs a renderer, shader and texture management, a second thread, and the
  loss of Compose testing and semantics, for a scene that Compose draws in well under a frame.

## Consequences

- One toolkit, one test framework (`createComposeRule`, `captureToImage` in `LineFlashRenderTest`).
- Drawing runs on the main thread inside Compose's draw phase; jank in composition can delay a frame.
- Semantics are available for tests (`testTag("playfield")`, `gestureArea`).
- Accepted cost: per-frame recomposition of `GameScreen` because it reads snapshot fields in
  composition (ARCHITECTURE.md section 7, #141).
