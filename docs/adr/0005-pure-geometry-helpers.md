# 0005. Pure, tested geometry helpers extracted from composables

Status: Accepted (practice since #21 and #22; implemented across `game/*.kt`)

## Context

Drawing code is where off-by-one and axis bugs hide (the engine's y grows up, the screen's y grows
down). Composables can only be tested on an emulator, which is slow and shared (ADR 0013).

## Decision

Every composable that draws computes its geometry in an `internal` pure function that returns plain
data, and the composable only loops over the result:

- `Playfield.kt`: `visibleCells`, `ghostCells`, `cellOrigin` (returning `CellDraw`).
- `PiecePreview.kt`: `previewBlocks`, `previewCellOrigins`, `previewColor` (returning `PreviewBlock`).
- `BlockPainter.kt`: `blockRect`, `highlightRect`, `ghostStrokeWidth`, with the ratios as `internal const`.
- `LineFlash.kt`: `flashAlpha`, `flashRows`, `quadBorderAlpha`, `lineFlashFor` (returning `FlashRect`, `LineFlash`).

They are tested on the JVM (`PlayfieldGeometryTest`, `PiecePreviewLayoutTest`, `LineFlashTest`).
A few pixel tests on the emulator (`LineFlashRenderTest`) check that the composable uses them.

## Alternatives considered

- **Screenshot tests only (Paparazzi, Roborazzi, emulator screenshots).** Catch visual regressions
  as a whole, but need golden images, a new dependency or the emulator, and say little about which
  number was wrong.
- **Test through the Compose semantics tree.** A `Canvas` exposes no semantics for what it draws.
- **No tests for drawing.** Fast to write, and bugs show up only when the owner plays.

## Consequences

- Most drawing logic is covered by fast JVM tests and is easy to mutate in review.
- There is a seam between "what to draw" and "how to draw"; a bug in the thin draw loop (wrong
  draw call, wrong order) is only caught by pixel tests or by eye.
- Functions stay `internal`, so they are not part of the module's public interface.
