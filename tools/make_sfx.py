#!/usr/bin/env python3
"""Generate the eight original Stackfall sound effects.

Run from anywhere: python tools/make_sfx.py
Writes 16-bit mono 44 100 Hz WAV files to app/src/main/res/raw/. Standard library only.
The output is deterministic: the noise uses a fixed seed and the WAV header has no timestamp.
Recipes are from docs/APP.md section 9 and issue #39 / #107.
"""

import argparse
import io
import math
import os
import random
import struct
import wave
from collections import namedtuple

SAMPLE_RATE = 44100
PEAK = 0.3
FADE_MS = 5
NOISE_SEED = 1
FULL_SCALE = 32767
TAIL_MS = 300

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "res", "raw")

# One tone segment. Frequencies change linearly from f_start to f_end over ms.
Segment = namedtuple("Segment", "ms f_start f_end shape")
# Envelope: None, ("decay", floor) for an exponential decay to floor, or ("tail", ms) for a linear fade to 0 over the last ms.
# Noise: None, or (amplitude, ms) of white noise from the start of the file.
Recipe = namedtuple("Recipe", "segments envelope noise")


def note(ms, hz, shape="sine"):
    return Segment(ms, hz, hz, shape)


def sweep(ms, hz_start, hz_end, shape="sine"):
    return Segment(ms, hz_start, hz_end, shape)


RECIPES = {
    "sfx_move": Recipe([note(30, 880, "square")], ("decay", 0.10), None),
    "sfx_rotate": Recipe([sweep(50, 660, 990, "square")], None, None),
    "sfx_lock": Recipe([note(60, 220)], ("decay", 0.05), (0.1, 15)),
    "sfx_hold": Recipe([sweep(80, 523, 392)], None, None),
    "sfx_clear": Recipe([note(60, 523), note(60, 659), note(60, 784)], None, None),
    "sfx_clear4": Recipe([note(70, 523), note(70, 659), note(70, 784), note(270, 1047)], None, None),
    "sfx_levelup": Recipe(
        [note(80, 392, "square"), note(80, 523, "square"), note(80, 659, "square"), note(80, 784, "square")],
        None,
        None,
    ),
    "sfx_gameover": Recipe([sweep(700, 392, 98)], ("tail", 300), None),
}


def ms_to_samples(ms):
    return round(ms * SAMPLE_RATE / 1000)


def _oscillator(shape, phase):
    if shape == "square":
        return 1.0 if math.sin(phase) >= 0 else -1.0
    return math.sin(phase)


def envelope_gain(recipe, index, total):
    """Gain for sample index (0-based) of a file with total samples, including the 5 ms fades."""
    fade = ms_to_samples(FADE_MS)
    gain = min(1.0, index / fade, (total - 1 - index) / fade)
    if recipe.envelope is None:
        return max(gain, 0.0)
    kind, value = recipe.envelope
    if kind == "decay":
        gain *= value ** (index / total)
    elif kind == "tail":
        tail_start = total - ms_to_samples(value)
        if index >= tail_start:
            gain *= (total - index) / (total - tail_start)
    return max(gain, 0.0)


def render_signal(recipe):
    """Return the unscaled float signal for a recipe (before peak normalization)."""
    total = sum(ms_to_samples(seg.ms) for seg in recipe.segments)
    rng = random.Random(NOISE_SEED)
    noise_amp, noise_end = 0.0, 0
    if recipe.noise is not None:
        noise_amp, noise_ms = recipe.noise
        noise_end = ms_to_samples(noise_ms)
    signal = []
    phase = 0.0
    index = 0
    for seg in recipe.segments:
        count = ms_to_samples(seg.ms)
        for i in range(count):
            freq = seg.f_start + (seg.f_end - seg.f_start) * i / count
            phase += 2.0 * math.pi * freq / SAMPLE_RATE
            value = _oscillator(seg.shape, phase)
            if index < noise_end:
                value += noise_amp * rng.uniform(-1.0, 1.0)
            signal.append(value * envelope_gain(recipe, index, total))
            index += 1
    return signal


def render_pcm(name):
    """Return the 16-bit signed samples for a named effect, scaled so the peak is PEAK of full scale."""
    signal = render_signal(RECIPES[name])
    loudest = max(abs(v) for v in signal)
    scale = PEAK / loudest
    return [int(round(v * scale * FULL_SCALE)) for v in signal]


def render_wav(name):
    """Return the complete WAV file bytes for a named effect."""
    pcm = render_pcm(name)
    buffer = io.BytesIO()
    with wave.open(buffer, "wb") as wav:
        wav.setnchannels(1)
        wav.setsampwidth(2)
        wav.setframerate(SAMPLE_RATE)
        wav.writeframes(struct.pack("<%dh" % len(pcm), *pcm))
    return buffer.getvalue()


def main(argv=None):
    parser = argparse.ArgumentParser(description="Generate the Stackfall sound effects.")
    parser.add_argument("--out-dir", default=RAW_DIR, help="directory for the WAV files (default: app res/raw)")
    args = parser.parse_args(argv)
    os.makedirs(args.out_dir, exist_ok=True)
    for name in RECIPES:
        path = os.path.join(args.out_dir, name + ".wav")
        with open(path, "wb") as out:
            out.write(render_wav(name))
        print("wrote", path)


if __name__ == "__main__":
    main()
