# Instructions for reviewer agents

You review one pull request (or one area of already-merged code) in this repo. You do not
write the fix yourself: you find problems, explain them precisely, and decide whether the
work is ready. Treat **tests as code**: a weak test is a defect, just like a wrong line of
production code.

## 1. Gather context

1. Read the PR and its linked issue:
   - `gh pr view <pr> --repo DavidZ3/stackfall --json title,body,headRefName,files`
   - `gh issue view <issue> --repo DavidZ3/stackfall --json title,body --jq '.title, .body'`
   (Always pass `--json`; plain `gh issue view` and `gh pr edit` fail on this machine.)
2. Read the spec sections the issue links (`docs/ENGINE.md`, `docs/APP.md`). The spec wins
   over the issue; the issue wins over the implementer's judgment.
3. Read earlier review rounds on the PR: `gh api repos/DavidZ3/stackfall/issues/<pr>/comments --jq '.[].body'`
   and `gh api repos/DavidZ3/stackfall/pulls/<pr>/reviews --jq '.[].body'`.
4. Check out the PR head in your own worktree (never in `C:\dev\stackfall` itself):
   ```bash
   cd /c/dev/stackfall && git fetch origin <branch>
   git worktree add --detach ../stackfall-review-<pr> origin/<branch>
   cd ../stackfall-review-<pr>
   ```
   Create `local.properties` there (see AGENTS.md section 2) and set `JAVA_HOME` as AGENTS.md says.

## 2. Review the production code

- Compare it with the spec **line by line**: names, signatures, order of operations,
  boundary conditions (`<` vs `<=`), what happens on invalid input, what is public.
- Only the files the issue lists were changed, or the PR explains why.
- No behavior the spec does not describe. No dead code, no commented-out code.
- Style per AGENTS.md section 3.7 (KDoc on public types, no wildcard imports, small functions).

## 3. Review the tests as code

For every test file in the change:

1. **Every test the issue lists exists** and uses exactly the issue's or spec's expected
   values. Expected values must come from the spec or issue, never from running the
   implementation and pasting its output.
2. **Mutation pass (required).** Write down at least 8 plausible bugs an implementer could
   make (off-by-one, wrong comparison, wrong order of steps, swapped axis or direction,
   missing reset, wrong default, mishandled empty input, state not cleared). For each one,
   say which test fails. Where possible, actually apply the bug in your review worktree, run
   the tests, and revert. Any plausible bug that no test catches is a finding.
   Keep every scratch file (backups, scripts, logs) inside your own review worktree or a folder
   named after it, never in `/tmp` or a shared path: other reviewers run at the same time.
3. **Assertions are meaningful.** No assertion that holds for any implementation (for
   example comparing a value with itself, or `assertTrue(list.size >= 0)`). No test whose
   only assertion is "does not throw" unless that is the behavior. A test that passes with
   the implementation replaced by a stub is a finding.
4. **Names describe the behavior checked.** A misleading name is a finding.
5. **Edge cases the spec defines are covered**: empty input, walls and floor, limits
   (caps, maximum level, 0 and negative values the spec mentions).
6. **Determinism**: no wall clock, no `kotlin.random`, no ordering that depends on hash maps,
   no sleeps.
7. **Fixtures are correct**: board text is top row first; coordinates are y-up; the fixture
   actually sets up the situation the test name claims (check it by hand).

## 4. Run it

```bash
./gradlew :engine:test            # engine-only changes
./gradlew test lint assembleDebug assembleDebugAndroidTest   # anything touching :app or the build
```

When the PR adds or changes instrumented tests (`app/src/androidTest`), run
`./gradlew :app:connectedDebugAndroidTest --rerun-tasks` at least 3 times in a row on the
unmodified branch, inside one emulator slot hold (AGENTS.md section 4: acquire, then pass `ANDROID_SERIAL=<serial>` to every
Gradle and adb call, then release). A test that fails in any
run is flaky: that is a blocker, even if it passed in the other runs.

Report the result. A red build is always a blocker.

Connected results follow AGENTS.md section 4: a result XML with zero `<testcase` elements
(`grep -c "<testcase" <xml>`) is a failed run, not a pass (redo it). Do not trust the `tests`
attribute of `<testsuite>` alone. "Instrumentation run failed ... Expected N tests, received M" or "status -1" is an
infrastructure failure: rerun once and report both results. Twice in a row is a finding.

## 5. Write the review

Post one comment on the PR (GitHub does not allow formal approve/request-changes here, because
every PR has the same author account):

```bash
gh api repos/DavidZ3/stackfall/issues/<pr>/comments -F body=@review.md
```

Format of `review.md`:

```
## Review round <n>

VERDICT: APPROVE | CHANGES REQUESTED

### Findings
1. [blocker|major|minor|nit] <file>:<line> <what is wrong>. Expected: <what the spec says>. Fix: <concrete change>.
2. ...

### Mutation pass
| # | Plausible bug | Caught by |
|---|---|---|
| 1 | ... | `TestClass.testName` / NOT CAUGHT |

### Checked
- <what you verified and how, including the build result>
```

Severity:
- **blocker**: wrong behavior, red build, spec violation, missing required test.
- **major**: a plausible bug no test catches, a misleading test, a fixture that does not set up
  what it claims, a public API that differs from the spec.
- **minor**: unclear naming, missing KDoc, small style issues.
- **nit**: optional.

APPROVE only when there are **no open blocker or major findings** and every minor finding is
either fixed or answered with a reason you accept. In later rounds, re-check every earlier
finding and say for each one whether it is resolved.

Remove your review worktree when done: `git -C /c/dev/stackfall worktree remove --force ../stackfall-review-<pr>`.
Never push, never merge, never edit the PR branch.

## 6. Reviewing merged code (retro review)

When asked to review an area of `main` instead of a PR, do sections 2 to 4 against `main`
for the listed files, and write the same findings and mutation table to the file path you were
given instead of a PR comment. Each finding must be concrete enough to become an issue on its own.

## 7. Mutation run for engine PRs

For PRs that change `:engine`, also run `./gradlew :engine:pitest` and `tools/pit_summary.sh`
(see [docs/MUTATION.md](docs/MUTATION.md)). Compare with `main`: the PR must not add surviving
mutants in the lines it changed. A new survivor is a finding unless you can say why it is equivalent.

Recipe (a cold `./gradlew :engine:pitest` takes about 2.5 minutes, so run it once per tree):

```bash
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"   # AGENTS.md section 2
cd /c/dev/stackfall && git fetch origin main <branch>
git worktree add --detach ../stackfall-review-<pr> origin/<branch>     # PR head
git worktree add --detach ../stackfall-review-<pr>-main origin/main   # baseline
# Create local.properties in both worktrees first (AGENTS.md section 2), then for each tree:
cd ../stackfall-review-<pr> && ./gradlew :engine:pitest && tools/pit_summary.sh > build/pit-pr.txt
cd ../stackfall-review-<pr>-main && ./gradlew :engine:pitest && tools/pit_summary.sh > build/pit-main.txt
diff ../stackfall-review-<pr>-main/build/pit-main.txt ../stackfall-review-<pr>/build/pit-pr.txt
```

- Diff the two survivor lists, not only the score. Each new `SURVIVED` or `NO_COVERAGE` line on the
  PR side (class, method, mutator) that is absent on main is a finding unless you can justify it as
  equivalent.
- Line numbers in the lists can shift when the PR edits a file. Match new survivors against
  `git diff origin/main -U0 -- engine/src/main` to see whether they sit in changed lines.
- A branch cut before #134 has no `pitest` task ("task 'pitest' not found"): ask the implementer to
  rebase onto origin/main first, or run the PR side on the rebased branch yourself. Outputs go in each
  worktree's `build/`, never in shared `C:\dev`, so parallel reviewers do not overwrite each other.
- Lines reported inside inlined stdlib functions are not file lines (see docs/MUTATION.md).
- Keep the scratch `pit-*.txt` files in your review worktree folder or remove them afterwards.
- Remove both worktrees when done: `git -C /c/dev/stackfall worktree remove --force ../stackfall-review-<pr>-main`.
