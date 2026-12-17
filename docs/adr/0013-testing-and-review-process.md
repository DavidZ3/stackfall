# 0013. Testing and review process: spec-first issues, separate reviewers, mutation passes

Status: Accepted

References: AGENTS.md, REVIEWING.md, PLAN.md "How the work is organized".

## Context

Code is written by implementer agents in parallel worktrees from GitHub issues. An agent that
writes both the code and its tests can write tests that pass for the wrong implementation. There is
one shared emulator and no device farm.

## Decision

- **Specs and issues decide behavior.** `docs/ENGINE.md` and `docs/APP.md` are normative; issues
  give exact files, signatures, expected values and a Done-when list. Implementers stop and ask
  rather than guess (AGENTS.md section 1).
- **Test pyramid.** Engine rules and pure app functions are tested on the JVM; composables and
  wiring on the emulator with a manual Compose clock (APP.md section 12). No Robolectric.
- **Separate reviewer per PR.** A different agent reviews against the spec line by line, treats tests
  as code, and writes a mutation table of at least 8 plausible bugs, applying them where possible
  (REVIEWING.md section 3). Rounds repeat until APPROVE. #132 adds PIT for `:engine` (PR #134).
- **Three consecutive instrumented runs.** A PR that adds or changes instrumented tests must pass
  `./gradlew :app:connectedDebugAndroidTest --rerun-tasks` three times in a row, by the implementer
  and again by the reviewer; one failure is a flaky test and a blocker.
- **One emulator, taken in turns** with an atomic `mkdir` lock (`/c/dev/.emulator-lock`, AGENTS.md
  section 4); #121 adds a second slot (PR #131).
- **CI gate** is `./gradlew test lint assembleDebug` plus the sound generator tests.

## Alternatives considered

- **Self-review by the implementer.** Faster and cheaper; misses the "tests that pass for any
  implementation" class of bug the mutation pass exists for.
- **Robolectric for UI tests on the JVM.** Fast, CI-friendly, no emulator queue; adds a large
  dependency and simulates rather than runs Compose rendering and input.
- **Instrumented tests in CI** (an emulator on GitHub Actions or a device cloud). Catches UI
  regressions on every PR; slow, flaky on hosted runners, and cost or setup for a personal project.
- **Screenshot testing (Paparazzi, Roborazzi).** Broad visual coverage; golden image churn and a new
  dependency.

## Consequences

- High confidence in the engine (golden values, replays, reviewer mutations).
- UI regressions are caught only when an agent runs the emulator tests locally; CI cannot catch them.
- The emulator lock serializes UI work; a long instrumented run blocks other agents.
- Review rounds cost time per PR; specs must be precise enough to review against.
- Tests that show `GameScreen` must manage the manual clock and the random first piece (APP.md 12),
  which makes them longer than typical Compose tests.
