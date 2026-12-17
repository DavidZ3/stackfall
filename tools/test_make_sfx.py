#!/usr/bin/env python3
"""Tests for tools/make_sfx.py and the WAV files it generates.

Run from the repo root: python tools/test_make_sfx.py
"""

import math
import os
import unittest
import wave

import make_sfx

SAMPLE_RATE = 44100
FULL_SCALE = 32767

# Expected duration in milliseconds for each committed file (from the recipes in issue #39).
DURATION_MS = {
    "sfx_move": 30,
    "sfx_rotate": 50,
    "sfx_lock": 60,
    "sfx_hold": 80,
    "sfx_clear": 180,
    "sfx_clear4": 480,
    "sfx_levelup": 320,
    "sfx_gameover": 700,
}


def read_wav(name):
    """Return (wave parameters, list of signed 16-bit samples) for a committed sound file."""
    path = os.path.join(make_sfx.RAW_DIR, name + ".wav")
    with wave.open(path, "rb") as wav:
        params = (wav.getnchannels(), wav.getsampwidth(), wav.getframerate())
        frames = wav.readframes(wav.getnframes())
    samples = [int.from_bytes(frames[i:i + 2], "little", signed=True) for i in range(0, len(frames), 2)]
    return params, samples


def sign_changes(samples):
    """Count sign changes between consecutive non-zero samples."""
    count = 0
    last_sign = 0
    for value in samples:
        if value == 0:
            continue
        sign = 1 if value > 0 else -1
        if last_sign and sign != last_sign:
            count += 1
        last_sign = sign
    return count


def within_percent(actual, expected, percent):
    return abs(actual - expected) <= expected * percent / 100.0


class SoundFileTest(unittest.TestCase):

    def test_every_file_is_44100_hz_mono_16_bit(self):
        for name in DURATION_MS:
            with self.subTest(name=name):
                params, _ = read_wav(name)
                self.assertEqual(params, (1, 2, SAMPLE_RATE))

    def test_duration_is_within_1_ms_of_recipe(self):
        for name, expected_ms in DURATION_MS.items():
            with self.subTest(name=name):
                _, samples = read_wav(name)
                actual_ms = len(samples) * 1000.0 / SAMPLE_RATE
                self.assertLessEqual(abs(actual_ms - expected_ms), 1.0)

    def test_peak_is_between_0_25_and_0_31_of_full_scale(self):
        for name in DURATION_MS:
            with self.subTest(name=name):
                _, samples = read_wav(name)
                peak = max(abs(s) for s in samples) / FULL_SCALE
                self.assertGreaterEqual(peak, 0.25)
                self.assertLessEqual(peak, 0.31)

    def test_first_and_last_sample_are_near_zero(self):
        for name in DURATION_MS:
            with self.subTest(name=name):
                _, samples = read_wav(name)
                self.assertLess(abs(samples[0]) / FULL_SCALE, 0.01)
                self.assertLess(abs(samples[-1]) / FULL_SCALE, 0.01)

    def test_move_is_an_880_hz_square_wave(self):
        # 880 Hz gives 2 * 880 * 0.020 = 35.2 zero crossings in 20 ms, allow 5 percent.
        _, samples = read_wav("sfx_move")
        first_20_ms = samples[: round(SAMPLE_RATE * 0.020)]
        self.assertTrue(within_percent(sign_changes(first_20_ms), 35.2, 5))

    def test_move_is_a_square_wave(self):
        # Between 5 and 10 ms the decay only shrinks the magnitude from 0.68 to 0.46 of its start,
        # so a square wave never has a sample below half the window maximum. A sine does.
        _, samples = read_wav("sfx_move")
        window = [abs(s) for s in samples[round(SAMPLE_RATE * 0.005): round(SAMPLE_RATE * 0.010)]]
        self.assertTrue(min(window) >= 0.5 * max(window))

    def test_rotate_is_a_square_wave_with_no_decay(self):
        # A square wave has the same magnitude on every sample away from the 5 ms fades.
        _, samples = read_wav("sfx_rotate")
        middle = samples[round(SAMPLE_RATE * 0.010): round(SAMPLE_RATE * 0.040)]
        self.assertEqual(len({abs(s) for s in middle}), 1)

    def test_move_decays_to_about_10_percent(self):
        # Exponential decay to 10 percent over 30 ms: the window maximum at 25..30 ms should be
        # about 0.215 times the one at 5..10 ms (0.1 ** (20 / 30)).
        _, samples = read_wav("sfx_move")
        early = max(abs(s) for s in samples[round(SAMPLE_RATE * 0.005): round(SAMPLE_RATE * 0.010)])
        late = max(abs(s) for s in samples[round(SAMPLE_RATE * 0.025): round(SAMPLE_RATE * 0.030)])
        self.assertTrue(0.15 <= late / early <= 0.30, late / early)

    def test_gameover_fades_linearly_over_last_300_ms(self):
        # Full level at 100..150 ms; linear tail from 400 ms to 700 ms, so 600..650 ms is about 1/3 to 1/6.
        _, samples = read_wav("sfx_gameover")
        full = max(abs(s) for s in samples[round(SAMPLE_RATE * 0.100): round(SAMPLE_RATE * 0.150)])
        tail = max(abs(s) for s in samples[round(SAMPLE_RATE * 0.600): round(SAMPLE_RATE * 0.650)])
        self.assertTrue(0.20 <= tail / full <= 0.40, tail / full)

    def test_hold_sweep_starts_at_523_hz(self):
        # Over the first 20 ms the frequency is about 506.6 Hz, so 2 * 506.6 * 0.020 = 20.3 crossings.
        # A reversed sweep (392 to 523 Hz) would give about 16.
        _, samples = read_wav("sfx_hold")
        self.assertTrue(within_percent(sign_changes(samples[: round(SAMPLE_RATE * 0.020)]), 20.3, 5))

    def test_hold_sweep_follows_integrated_phase(self):
        # Sweep 523 to 392 Hz over 80 ms: average 457.5 Hz, so 2 * 457.5 * 0.080 = 73.2 crossings.
        # A phase of sin(2 pi f(t) t) instead would give about 62.7 crossings.
        _, samples = read_wav("sfx_hold")
        self.assertTrue(within_percent(sign_changes(samples), 73.2, 5))

    def test_gameover_sweep_follows_integrated_phase(self):
        # Sweep 392 to 98 Hz over 700 ms: average 245 Hz, so 2 * 245 * 0.700 = 343 crossings.
        # A phase of sin(2 pi f(t) t) instead would give about 137 crossings.
        _, samples = read_wav("sfx_gameover")
        self.assertTrue(within_percent(sign_changes(samples), 343, 5))


class GeneratorTest(unittest.TestCase):

    def test_lock_noise_is_only_in_the_first_15_ms_and_at_most_0_1(self):
        # Compare the lock recipe with and without its noise, before normalization.
        recipe = make_sfx.RECIPES["sfx_lock"]
        with_noise = make_sfx.render_signal(recipe)
        without_noise = make_sfx.render_signal(recipe._replace(noise=None))
        diff = [abs(a - b) for a, b in zip(with_noise, without_noise)]
        split = round(SAMPLE_RATE * 0.015)
        self.assertEqual(max(diff[split:]), 0.0)
        self.assertGreater(max(diff[:split]), 0.02)
        self.assertGreater(max(diff[split - round(SAMPLE_RATE * 0.003): split]), 0.02)
        self.assertLessEqual(max(diff[:split]), 0.1 + 1e-9)

    def test_running_the_generator_twice_gives_identical_bytes(self):
        for name in DURATION_MS:
            with self.subTest(name=name):
                self.assertEqual(make_sfx.render_wav(name), make_sfx.render_wav(name))

    def test_committed_files_are_the_generator_output(self):
        for name in DURATION_MS:
            with self.subTest(name=name):
                path = os.path.join(make_sfx.RAW_DIR, name + ".wav")
                with open(path, "rb") as committed:
                    self.assertEqual(committed.read(), make_sfx.render_wav(name))


if __name__ == "__main__":
    unittest.main()
