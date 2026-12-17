# 0009. No dependency injection framework; manual construction

Status: Accepted

References: APP.md section 1.

## Context

The app has one activity, one ViewModel and a few repositories over one DataStore. Implementer
agents need to understand construction from the code they are editing.

## Decision

No Hilt, Dagger, Koin or `Application` subclass. Repositories are cheap wrappers constructed where
needed, for example `HighScoreRepository(LocalContext.current.applicationContext.dataStore)`.
ViewModels with arguments are built with `viewModel { GameViewModel(...) }`. Collaborators that tests
replace are constructor parameters with production defaults (`GameViewModel(configFactory = ...)`,
`PlayfieldCanvas(nanoTime = ...)`).

## Alternatives considered

- **Hilt.** Standard on Android, scopes ViewModels and singletons for free; adds annotation
  processing (KSP), generated code, an `Application` class and test runners, for a handful of objects.
- **Koin.** Lighter, runtime resolution; errors move from compile time to run time, and it is one more
  library to learn and pin.
- **A hand-written container (`AppGraph`).** Still manual, gives one place to construct things. Not
  needed yet; #142 proposes it once the number of repositories grows.

## Consequences

- Construction is visible at the call site and needs no extra tooling.
- Construction is scattered: each nav destination and screen builds what it needs, and the
  ViewModel's constructor grows a parameter per feature (#34, #57, #49, #53). #142 tracks that.
- Default parameters double as test seams; nullable defaults (`highScores: HighScoreStore? = null`)
  force "do nothing when null" branches that tests must cover.
