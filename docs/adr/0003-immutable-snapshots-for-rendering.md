# 0003. Immutable snapshots for rendering

Status: Accepted

References: PLAN.md decision 4, ENGINE.md section 14. Implemented in `GameSnapshot.kt`, `Board.kt`.

## Context

The UI must draw the game every frame without being able to corrupt it, and tests must be able to
compare whole game states.

## Decision

The engine exposes its state only as `GameSnapshot`, a data class of immutable values: an immutable
`Board` (every change returns a new board; `equals` compares cells), `ActivePiece` and ghost data
classes, `next` as a copied list (`PieceQueue.preview` returns `queue.toList()`), and plain numbers.
`Game.snapshot()` builds a fresh one; `tick` and `start` return one in `TickResult`. The ViewModel
publishes it in a `StateFlow<GameSnapshot>`; the renderer only reads it.

## Alternatives considered

- **Expose the mutable `Game` to the renderer.** No allocation per frame, but the UI could mutate
  rules state, and reads during a tick would see half-updated state.
- **A mutable board with copy-on-read.** Cheaper locks (no 400-cell array copy per lock) but every
  reader must remember to copy, and equality is easy to get wrong.
- **Compose `mutableStateOf` fields inside the engine.** Fine-grained recomposition for free, but it
  ties the engine to Compose, breaking ADR 0001.

## Consequences

- Rendering cannot change the game; snapshots can be held, compared and asserted in tests
  (`SaveRestoreTest` compares snapshots of original and restored games).
- One snapshot per frame plus one board copy per lock; at 60 to 120 frames per second this is small.
- `StateFlow` conflates equal values. When nothing changes (paused, game over), no new snapshot is
  emitted and the `Playfield` is not redrawn, so anything animated must not rely on snapshot changes
  to advance (the frozen line flash in #141).
- Snapshot fields read during composition recompose their readers every frame; only reads inside
  the draw lambda avoid it (ARCHITECTURE.md section 7).
