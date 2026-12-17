# Instructions for implementor agents

You are implementing one GitHub issue in this repo. Follow these steps exactly.

## 1. Before you write code

1. Read the whole issue:
   `gh issue view <number> --repo DavidZ3/stackfall --json title,body,labels,milestone,state --jq '.title, .body'`.
   (Plain `gh issue view <number>` without `--json` fails on this machine with a "Projects
   (classic) is being deprecated" GraphQL error. Always pass `--json`. `gh pr edit` fails the
   same way; to change a PR body afterwards use
   `gh api -X PATCH repos/DavidZ3/stackfall/pulls/<pr> -f body="..."`.)
2. Read every doc section the issue links to (`docs/ENGINE.md`, `docs/APP.md`).
   Those docs are the spec. Do not invent behavior that is not written down.
3. Check the issue's **Depends on** list. Every listed issue must be closed:
   `gh issue view <n> --repo DavidZ3/stackfall --json state`. If one is still open, stop and
   report that you are blocked. Do not implement the dependency yourself.
4. Issues labeled `human` are not for you. Stop if you were given one.
5. If anything in the issue is ambiguous or contradicts the docs, stop and comment on the
   issue with your question (`gh issue comment`). Do not guess.

## 2. Environment (Windows machine)

- Gradle must run on Android Studio's bundled JDK 21. The `java` on PATH is Java 8 and
  will not work.
  - Git Bash: `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`
  - PowerShell: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"`
- Android SDK: `C:\Users\david\AppData\Local\Android\Sdk` (referenced by `local.properties`,
  which is gitignored; create it if missing with
  `sdk.dir=C\:\\Users\\david\\AppData\\Local\\Android\\Sdk`).
- Run Gradle through the wrapper from the repo root: `./gradlew <task>` (Git Bash) or
  `.\gradlew.bat <task>` (PowerShell).
- Useful tasks: `:engine:test`, `:app:testDebugUnitTest`, `test`, `lint`, `assembleDebug`.
- Do not rely on `python` being available (on this machine it may be a Windows Store stub).
  Read test results from `build/test-results/**/TEST-*.xml` with `grep`, or from the Gradle output.

## 3. Doing the work

1. Work in your own git worktree so agents running at the same time never share a checkout.
   From `C:\dev\stackfall`:
   ```bash
   git fetch origin
   git worktree add ../stackfall-issue-<number> -b issue-<number>-<short-slug> origin/main
   cd ../stackfall-issue-<number>
   ```
   Create `local.properties` in the worktree (section 2). Do all work there. When your PR is
   open, leave the worktree in place (the owner removes it after merging).
2. Never change which branch `C:\dev\stackfall` itself has checked out, and never run `git pull`
   or `git merge` there. All worktrees share one repository, so a fetch you run can leave refs in
   `FETCH_HEAD` that a later plain `git pull` in the main checkout would merge into main.
3. Touch only the files the issue lists under **Files**. If you truly need another file,
   say why in the pull request.
4. Write the tests the issue lists. Where an issue gives exact expected values, use exactly
   those values. Prefer writing the test first, watching it fail, then implementing. When the
   class does not exist yet, a compile error ("Unresolved reference") counts as the failing
   step; do not write stubs just to get an assertion failure.
5. Do not edit `docs/ENGINE.md`, `docs/APP.md`, `PLAN.md` or this file unless the issue
   says so. If the spec is wrong, stop and comment on the issue.
6. Do not add dependencies that are not in `gradle/libs.versions.toml` unless the issue says so.
7. Style: Kotlin official code style, 4-space indent, no wildcard imports, KDoc on public
   types. Keep functions small. No commented-out code, no TODOs without an issue number.
8. **Never use the em dash character** (Unicode U+2014) anywhere: code, comments, docs,
   commit messages, PR text. Use a comma, colon, parentheses, or a plain hyphen. A hook on
   this machine rejects file writes that contain it.

## 4. Emulator

Run the app only when the issue's **Verify** section asks for it. The AVD `Pixel_8_API_36`
exists once issue #2 is closed (it is a dependency of every issue that needs it).
`adb` and `emulator` are not on PATH; use the full paths below.

Two emulator slots are shared by all agents, each taken in turns with its own lock directory
(slot 1: `/c/dev/.emulator-lock`, `emulator-5554`; slot 2: `/c/dev/.emulator-lock-2`,
`emulator-5556`). `tools/emulator_slot.sh` picks whichever slot is free, boots its emulator if
needed, and exports `ANDROID_SERIAL`, `EMU_SLOT` and `ADB` (Git Bash, from your worktree root):

```bash
source tools/emulator_slot.sh acquire issue-<number> || exit 1   # waits up to 90 minutes for a free slot
./gradlew installDebug                                         # only the acquired device: ANDROID_SERIAL is set
"$ADB" shell am start -n dev.stackfall/.MainActivity
mkdir -p build/screenshots
"$ADB" exec-out screencap -p > build/screenshots/<name>.png    # then open the PNG and look at it
bash tools/emulator_slot.sh release                            # release the lock as soon as you are done
```

- Never call `adb` without `-s`/`ANDROID_SERIAL` and never run a task that targets every device:
  the other slot belongs to another agent. `"$ADB"` honours `ANDROID_SERIAL`.
- Hold the lock for every emulator step (install, instrumented tests, screenshots) and release it
  right after, even when a step failed. Batch your emulator work to keep your turn short.
- Never start an emulator yourself and never `emu kill` a slot you do not hold: leave the emulators
  running for the next agent. (The owner shuts them down.) If the emulator of the slot you hold is
  wedged (adb shows `offline` for over a minute), you may `"$ADB" emu kill` it, then `release` and
  `acquire` again (the script boots whatever emulator is missing).
- `acquire` returns non-zero after 90 minutes without a free slot: then stop, say so in the PR, and
  report it. It also returns non-zero if the emulator does not boot within 10 minutes; the lock is
  then still yours, so run `release`.
- Slot 2 uses its own AVD `Pixel_8_API_36_b` (a copy of the config of `Pixel_8_API_36`, created by
  the script on first use; the first boot is slower because the data partition is built).
- When an issue says `adb ...`, it means `"$ADB" ...` as above.
- Screenshots go in `build/screenshots/` (gitignored). Never commit them. Describe what you saw
  in the PR body.
- Instrumented tests: `./gradlew :app:connectedDebugAndroidTest` (while holding a slot; it runs only on
  `$ANDROID_SERIAL`).
- If the emulator will not start (for example the AVD is missing), say so in the PR and stop
  short of claiming the UI was checked.
- A cold boot takes about 2 to 3 minutes (rendering is in software). After `am start`, wait about
  10 seconds before the screenshot, or you will capture the system splash screen.
- Use Git Bash for these commands: in PowerShell, `>` re-encodes the PNG and corrupts it.

## 5. Before you open a pull request

Run the issue's **Verify** commands and make sure they pass. At minimum:

- Engine-only issues: `./gradlew :engine:test`
- Anything touching `:app` or the build: `./gradlew test lint assembleDebug`

If you added or changed instrumented tests, run `./gradlew :app:connectedDebugAndroidTest --rerun-tasks`
3 times in a row (one lock hold) and report all three results. One green run proves nothing about
flakiness, and a reviewer will repeat it.

Then go through the issue's **Done when** checklist and confirm every item.

Known lint warnings you can ignore (report the count, do not fix): `OldTargetApi` (target SDK 36
is deliberate), `DataExtractionRules` (backup rules, revisited with #36/#57) and, until #41 adds an
icon, `MissingApplicationIcon`, and until #118 plays it, `UnusedResources` on `raw/music_level1.ogg`. Any lint **error**, or a
new warning your change introduced, must be fixed or explained in the PR.

## 6. Commit and pull request

- Commits with imperative messages that end with the issue number, for example
  `Add Board text fixtures (#6)`. One commit per issue is fine when the pieces only compile together.
- Push the branch (`git push -u origin <branch>`) and open a PR against main:
  `gh pr create --repo DavidZ3/stackfall --base main --title "<issue title> (#<number>)" --body "<body>"`.
  The body starts with `Closes #<number>`, then a short summary, the verification you ran with
  results, and anything you skipped or were unsure about.
  Always push with the explicit `origin <branch>` form: a worktree created from `origin/main`
  tracks main, so a bare `git push` would aim at the wrong branch.
- If the issue asks you to watch CI, the run takes 20 to 60 seconds to appear after the PR is
  opened. Wait, then use `gh run list --repo DavidZ3/stackfall --branch <branch>` and
  `gh run watch <id> --repo DavidZ3/stackfall`. Never merge, even when CI is green.
- Do not merge the PR yourself. Do not push to main directly. Do not push tags.
- If a step failed or you skipped something, say so plainly in the PR body.

## 7. Review rounds

Every PR is reviewed by a separate reviewer agent following [REVIEWING.md](REVIEWING.md). Your
tests are reviewed as strictly as your code, including a "which plausible bugs would these
tests miss" pass, so write tests that would fail for a wrong implementation.

When you are asked to address a review:

1. Read every review comment: `gh api repos/DavidZ3/stackfall/issues/<pr>/comments --jq '.[].body'`.
2. Work in the PR's existing worktree (or recreate it from the PR branch:
   `git worktree add ../stackfall-issue-<n> origin/<branch>` then `git checkout -B <branch> origin/<branch>`).
3. For each finding: fix it, or, if you believe it is wrong, explain why with a reference to the
   spec or issue. Do not silently skip any finding.
4. Run the Verify commands again. Commit (`Address review round <n> (#<issue>)`) and push to
   the same branch with `git push origin <branch>`.
5. Post one reply comment listing every finding by number with `fixed in <commit>` or
   `disputed: <reason>`:
   `gh api repos/DavidZ3/stackfall/issues/<pr>/comments -F body=@reply.md`.
