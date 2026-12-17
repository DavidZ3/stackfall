# 0011. Generated original sound effects and CC0 music

Status: Accepted

References: PLAN.md "Identity and ground rules", docs/ASSETS.md, #107, #119.

## Context

The genre's famous original is trademarked and its owners enforce trade dress, including audio.
The project has no sound designer, and assets must be reproducible and reviewable by agents.

## Decision

- Sound effects are synthesized by `tools/make_sfx.py` (Python 3 standard library only): the
  recipes (tones, sweeps, envelopes, seeded noise with `NOISE_SEED = 1`) are code, the output is
  deterministic 16-bit mono 44.1 kHz WAV with no timestamps, and the WAVs are committed under
  `app/src/main/res/raw/`. `tools/test_make_sfx.py` runs in CI.
- Music is a third-party CC0 track, "Level 1" by Juhani Junkala, converted to OGG Vorbis with the
  command in `docs/ASSETS.md`, which lists every third-party asset and its license.

## Alternatives considered

- **Hand-made or recorded sounds.** Better character, but not reproducible from the repo and needs
  a person with tools and skill.
- **Licensed sound packs (CC-BY or paid).** Higher quality, but attribution or license obligations,
  and provenance to track.
- **Generate music too.** Fully original, but writing a listenable looping chiptune generator is a
  project of its own.
- **The genre's famous folk-tune theme (in a new arrangement).** The melody itself is public domain
  and instantly recognizable, which is the point of using it; but it is so tied to the original game
  that it reads as its trade dress, which PLAN.md's identity rules avoid even for a personal build.

## Consequences

- No license risk for effects; CC0 needs no attribution, though `docs/ASSETS.md` records it anyway.
- Changing a sound is a code change to a recipe, reviewable and regenerable.
- The effects are simple beeps; quality is bounded by the synthesis recipes.
- The music choice is an owner decision (#119); more tracks follow the same conversion recipe.
