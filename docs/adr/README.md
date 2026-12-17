# Architecture decision records

Each file records one decision that shapes the code: the context, what was decided, the
alternatives that were considered with their trade-offs, and the consequences we accept. The
overview is in [../ARCHITECTURE.md](../ARCHITECTURE.md).

Implementers follow these decisions. A change that contradicts an accepted ADR needs a new ADR in
the same PR (or before it) that supersedes the old one; the reviewer checks for it.

## Index

| # | Decision | Status |
|---|---|---|
| [0001](0001-pure-deterministic-engine-module.md) | A pure, deterministic engine module separate from Android | Accepted |
| [0002](0002-fixed-timestep-tick-on-the-compose-frame-clock.md) | Fixed 1 ms timestep, driven by the Compose frame clock from a ViewModel | Accepted |
| [0003](0003-immutable-snapshots-for-rendering.md) | Immutable snapshots for rendering | Accepted |
| [0004](0004-compose-canvas-for-rendering.md) | Compose `Canvas` for the playfield, Compose for everything else | Accepted |
| [0005](0005-pure-geometry-helpers.md) | Pure, tested geometry helpers extracted from composables | Accepted |
| [0006](0006-pure-gesture-controller-and-thin-modifier.md) | Gesture recognition as a pure `GestureController` plus a thin modifier | Accepted |
| [0007](0007-events-as-a-sharedflow-with-one-collector.md) | Game events as a `SharedFlow` consumed by one collector | Accepted |
| [0008](0008-preferences-datastore-with-json-and-fallbacks.md) | One Preferences DataStore, JSON via kotlinx.serialization, fallback on bad data | Accepted |
| [0009](0009-no-di-framework.md) | No dependency injection framework; manual construction | Accepted |
| [0010](0010-soundpool-for-effects-mediaplayer-for-music.md) | `SoundPool` for sound effects, `MediaPlayer` for music | Accepted |
| [0011](0011-generated-sound-effects-and-cc0-music.md) | Generated original sound effects and CC0 music | Accepted |
| [0012](0012-gestures-only-portrait-only.md) | Gestures only and portrait only (personal build) | Accepted |
| [0013](0013-testing-and-review-process.md) | Testing and review process: spec-first issues, separate reviewers, mutation passes | Accepted |
| [0014](0014-sideloaded-debug-apk-with-committed-debug-key.md) | Distribution: sideloaded debug APK signed with a committed debug key | Accepted |

## Adding an ADR

1. Take the next free number and a short kebab-case title: `NNNN-title.md` (four digits).
2. Use the sections below. Keep `Status:` to the state alone and put sources on `References:`. Name real alternatives and their honest trade-offs, and point at the
   files that embody the decision.
3. Add a row to the index above.
4. If it replaces an earlier decision, set the old one's status to `Superseded by NNNN` and link
   both ways. Do not delete or rewrite old ADRs; their history is the point.
5. Never use the em dash character (AGENTS.md 3.8).

Template:

```markdown
# NNNN. <Decision in a few words>

Status: Proposed | Accepted | Superseded by NNNN

References: <spec sections, issues and PRs>

Implementation: <only while the decision is not fully in the code: what is missing and which issue adds it>

## Context

What forces are at play: requirements, constraints, the problem.

## Decision

What we do, concretely, and where in the code it lives.

## Alternatives considered

- **<Option>.** What it would give, what it would cost, why not.

## Consequences

What becomes easier, what becomes harder, what we accept, and follow-up issues.
```
