# Third-party assets

Everything else in the app (code, sound effects from `tools/make_sfx.py`, graphics) is our own.

| File | Source | Author | License |
|---|---|---|---|
| `app/src/main/res/raw/music_level1.ogg` | "Level 1" from "5 Chiptunes (Action)" (Retro Game Music Pack), https://opengameart.org/content/5-chiptunes-action | Juhani Junkala | CC0 1.0 (public domain dedication, no attribution required) |

## How the music files were made

The pack's WAV files (44.1 kHz stereo, they loop seamlessly) are converted to OGG Vorbis, with the
source metadata stripped:

```bash
ffmpeg -i "Juhani Junkala [Retro Game Music Pack] Level 1.wav" -map_metadata -1 -c:a libvorbis -q:a 4 music_level1.ogg
```

The pack also has "Level 2", "Level 3", "Title Screen" and "Ending". They will be added the same way
when the music choice setting exists.
