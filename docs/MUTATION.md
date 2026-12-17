# Mutation testing (PIT)

PIT (pitest) mutates the compiled `:engine` classes (flips a comparison, drops a call, changes a
return value) and re-runs the tests for each mutant. A mutant the tests do not fail on has
"survived" and points at a behavior no test pins down. This is the automated version of the
reviewer's manual mutation pass in [REVIEWING.md](../REVIEWING.md).

## Running it

```bash
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"   # Git Bash, see AGENTS.md section 2
./gradlew :engine:pitest
tools/pit_summary.sh            # score + surviving mutants grouped by class and line
```

- Reports: `engine/build/reports/pitest/index.html` (browsable) and `mutations.xml`.
- PIT is not wired into `build`, `check` or `test`. Run it by hand.
- Tooling: `info.solidsoft.pitest` Gradle plugin 1.19.0, PIT 1.31.0, `pitest-junit5-plugin` 1.2.3
  (the engine tests use `kotlin.test` on the JUnit Platform). Versions are in `gradle/libs.versions.toml`.
- Configuration is in `engine/build.gradle.kts` (`pitest { ... }`): target `dev.stackfall.engine.*`,
  default mutators, 8 threads.

### Reading line numbers

Kotlin inlines stdlib functions (`all`, `filter`, `forEachIndexed`, `checkNotNull`). Mutants inside
those inlined bodies are reported with line numbers copied from the stdlib, which can be larger than
the file (for example `Collision.kt:26`, but the file has 24 lines). The tables below name the
inlined function in that case.

## Baseline (main at 42803d3)

| Metric | Value |
|---|---|
| Mutations generated | 423 |
| Killed | 389 |
| Timed out (counted as detected) | 2 |
| Survived | 16 |
| No coverage | 16 |
| **Mutation score** | **391/423 = 92.4%** |
| Test strength (detected / covered) | 96% |
| Line coverage of mutated classes | 100% |
| Run time | 42 s for `./gradlew :engine:pitest` with a warm daemon (PIT itself about 38 s); 2 min 13 s on the first run (cold daemon, compile, downloads) |

Survivors: 32 (17 equivalent, 15 gap). "Equivalent" means no test could fail, with the reason.
"Gap" means a test is missing. When in doubt a mutant is marked "gap".

Note on the numbers: PIT's console line "Killed 391 (92%)" counts timed-out mutants as killed.
This document reports them separately: 389 killed plus 2 timed out is the same 391 detected
mutations (391/423 = 92.4%). The XML and `tools/pit_summary.sh` use the same split.

## Surviving mutants on main

### AutoShift.kt

| Line | Mutant | Verdict | Reason / missing test |
|---|---|---|---|
| 24 | `getDasMs` returns 0 (no coverage) | gap | No test reads `dasMs` back through the property. |
| 24 | `getArrMs` returns 0 (no coverage) | gap | No test reads `arrMs` back through the property. |
| 72 | `elapsedMs == dasMs` check removed in `step` | equivalent | When `elapsedMs == dasMs` the next line computes `(0) % arrMs == 0`, which is true, so it returns the same `Shift`. |
| 84 | `opposite` always returns LEFT | gap | No test presses RIGHT, then LEFT, then releases LEFT and expects RIGHT to become active (hand-over to the still held opposite direction). |

### Board.kt

| Line | Mutant | Verdict | Reason / missing test |
|---|---|---|---|
| 88 | `lock`: removed `Intrinsics.checkNotNullExpressionValue` | equivalent | Compiler-inserted null assertion on `copyOf()`, which never returns null. |
| 130 | `fromText`: removed `throwIndexOverflow` call (no coverage) | equivalent | Inlined `forEachIndexed`: only runs when the Int index overflows, impossible for at most 40 rows. |
| 130 | `fromText`: `index < 0` check replaced with false | equivalent | Same inlined overflow guard. |

### Collision.kt

| Line | Mutant | Verdict | Reason / missing test |
|---|---|---|---|
| 26 (x2) | `canPlace`: inlined `all` fast path (`this is Collection && isEmpty()`) disabled | equivalent | The fast path only shortcuts an empty list to true, and the loop over an empty list also returns true. A piece always has 4 cells. |

### Game.kt

| Line | Mutant | Verdict | Reason / missing test |
|---|---|---|---|
| 88 | `start`: `events.clear()` removed | equivalent | `events` is empty in READY: nothing adds to it before `start()` and `start()` runs only once from READY. |
| 113 | `tick`: early return when not PLAYING removed | equivalent | The input loop and the millisecond loop both break on the same status check and `events` was just cleared, so the result is the same empty-events snapshot. |
| 213 | `tryMove` returns true instead of false | equivalent | The only caller (`applyShift`) discards the return value. Cleanup candidate: make `tryMove` return Unit. |
| 217 | `tryMove` returns false instead of true | equivalent | Same: return value is never read. |
| 282 | `piece()`: `checkNotNull` check removed | equivalent | `piece()` is only called while PLAYING, when `active` is never null (invariant, see its KDoc). The guard is unreachable. |

### GameEvent.kt (all NO_COVERAGE: no test reads these properties directly, tests compare whole events with `==`)

| Line | Mutant | Verdict | Reason / missing test |
|---|---|---|---|
| 24 | `HardDropped.getRows` returns 0 | gap | Assert `rows` through the property. |
| 30 | `PieceLocked.getCells` returns empty list | gap | Assert `cells` through the property. |
| 38 | `LinesCleared.getRows` returns empty list | gap | Assert `rows` through the property. |
| 38 | `LinesCleared.getPoints` returns 0 | gap | Assert `points` through the property. |
| 38 | `LinesCleared.getCombo` returns 0 | gap | Assert `combo` through the property. |
| 38 | `LinesCleared.getBackToBack` returns true / false (2 mutants) | gap | Assert `backToBack` true and false through the property. |
| 41 | `LevelUp.getLevel` returns 0 | gap | Assert `level` through the property. |

### LineClear.kt

| Line | Mutant | Verdict | Reason / missing test |
|---|---|---|---|
| 31 (x2, one with no coverage) | `fullRows`: inlined `all` fast path disabled | equivalent | The receiver is an `IntRange`, which is not a `Collection`, so the fast path never runs. |
| 40 (x2, one with no coverage) | `clearRows`: inlined `forEachIndexed` Int overflow guard removed | equivalent | Only matters if the index overflows Int, impossible for 40 rows. |

### LockDelay.kt

| Line | Mutant | Verdict | Reason / missing test |
|---|---|---|---|
| 7 | `getDelayMs` returns 0 (no coverage) | gap | No test reads `delayMs` through the property. |
| 7 | `getMaxResets` returns 0 (no coverage) | gap | No test reads `maxResets` through the property. |

### PieceQueue.kt

| Line | Mutant | Verdict | Reason / missing test |
|---|---|---|---|
| 44 | `restore`: `require(preview.isNotEmpty())` removed | gap (low value) | Equivalent by exception type only (message differs): an empty preview then reaches the constructor, whose `require(previewSize > 0)` throws the same exception type. A test asserting the message would kill it. |

### Scoring.kt

| Line | Mutant | Verdict | Reason / missing test |
|---|---|---|---|
| 27 | `getStartLevel` returns 0 (no coverage) | gap | No test reads `startLevel` through the property. |

### Spawner.kt

| Line | Mutant | Verdict | Reason / missing test |
|---|---|---|---|
| 31 (x2) | `isLockOut`: inlined `all` fast path disabled | equivalent | `isNotEmpty()` is checked first, so the list is never empty and the fast path never applies. |

## Proposed follow-ups (gaps)

1. Test that releasing the active direction while the opposite one is held hands over to the opposite
   direction in both orders (kills `AutoShift.opposite`).
2. Assert the payload properties of `GameEvent.HardDropped`, `PieceLocked`, `LinesCleared`, `LevelUp`
   through the accessors (kills 8 getter mutants).
3. Assert the constructor properties of `AutoShift`, `LockDelay` and `Scoring.startLevel`
   (kills 5 getter mutants).
