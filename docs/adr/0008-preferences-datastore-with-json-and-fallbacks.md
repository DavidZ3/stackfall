# 0008. One Preferences DataStore, JSON via kotlinx.serialization, fallback on bad data

Status: Accepted

References: APP.md section 10, #104, #105, #106.

Implementation: the repositories exist and are tested; nothing in the UI uses them yet (#32 to #36, #57).

## Context

The app stores a handful of settings, a top-10 score table and at most one saved game. A sideloaded
build is updated in place many times; a bad or old stored value must never crash the game.

## Decision

- One Preferences DataStore named `"stackfall"`, always on the application context (APP.md 10;
  the `data/DataStore.kt` declaration arrives with #32).
- Repositories take a `DataStore<Preferences>` in their constructor: `SettingsRepository`,
  `HighScoreRepository` (implements `HighScoreStore`), `SavedGameRepository`.
- Scalars use typed keys (`das_ms`, `arr_ms`, booleans). Structured values are JSON strings via
  `kotlinx.serialization` with `Json { ignoreUnknownKeys = true }`: `high_scores` (list of
  `HighScore`) and `saved_game` (`SavedGameDto`, a serializable mirror of the engine's `SavedGame`).
- Reading never crashes: a missing key, a wrong type, an unknown enum name or unparseable JSON gives
  that key's default; an `IOException` reading the file counts as empty preferences; other errors
  propagate. `decodeSavedGame` additionally runs `Game.restore` and treats `IllegalArgumentException`
  as "no saved game".

## Alternatives considered

- **SharedPreferences.** Synchronous and familiar, but blocking IO on the main thread and no
  transactional read-modify-write (`submit` needs one to compute a rank).
- **Proto DataStore.** Typed schema and versioning, but needs protobuf code generation for three small
  records.
- **Room (SQLite).** Queries and migrations; overkill for ten scores and one save, and a schema to
  migrate on every change.
- **Files with JSON.** Simple, but atomic writes, concurrency and corruption handling would be ours.

## Consequences

- Repositories are tested on the JVM against a real file store (`PreferenceDataStoreFactory` in a
  `TemporaryFolder`); two stores on one file in one test can race (#130, PR #133).
- The JSON layout is an on-disk schema. #137 pins its keys; #140 adds the rule that new fields get
  defaults so old saves still decode.
- The "wrong type falls back" rule is implemented three ways (lookup by key name in
  `HighScoreRepository`, `as?` casts in `SettingsRepository`, a caught `ClassCastException` in
  `SavedGameRepository`); unify when next touched.
- `allowBackup="false"`, so data does not survive an uninstall.
