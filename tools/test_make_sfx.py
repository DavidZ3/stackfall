#!/usr/bin/env python3
"""Tests for tools/make_sfx.py and the WAV files it commits to app/src/main/res/raw.

Run from the repo root: python tools/test_make_sfx.py

Most tests measure the committed WAV files (decoded with the standard library `wave` module), so they
check what ships rather than what the generator would produce today:
- frequency: spacing of interpolated zero crossings over a window (accurate to well under 1 percent)
- waveform shape: the third harmonic (a square wave has about 1/3 of the fundamental at 3f, a sine has
  almost none)
- envelope: the peak of each half cycle, compared with the recipe's decay or fade
"""

import functools
import hashlib
import math
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
import wave

import make_sfx

SAMPLE_RATE = 44100
FULL_SCALE = 32767
GENERATOR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "make_sfx.py")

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

# Note sequences in playback order: (frequency in Hz, duration in ms), from issue #39.
NOTES = {
    "sfx_clear": [(523, 60), (659, 60), (784, 60)],
    "sfx_clear4": [(523, 70), (659, 70), (784, 70), (1047, 270)],
    "sfx_levelup": [(392, 80), (523, 80), (659, 80), (784, 80)],
}

# Golden SHA-256 of each committed file, taken from the reviewed recipes. These catch changes that a
# regenerated file would hide (for example a different noise seed). Update them only when a recipe
# changes on purpose.
GOLDEN_SHA256 = {
    "sfx_move": "1a36db0ad2c07802dd2813f884af01dec783bd91799fc915679a011b058762a8",
    "sfx_rotate": "dfd35f79c6d598bf376d0b3551aaa9091bd984dc75859bc00c02ae0074826e44",
    "sfx_lock": "c9e77659ebebc93a104c0198ba49f41e7e183331eca85c214a714ad8c07b9989",
    "sfx_hold": "76b5a301f3a297770dc000307f24167f1cff5bbde28537573add86d0289654f8",
    "sfx_clear": "6c7d33a2b1a8812c16002844c5e29398bcae0e52602e6f6dd409ebfb17fb00c9",
    "sfx_clear4": "42e49ef639ab78bcfffed2aa0125d14187f9edfc8883b9e87dded9dd6a917b1e",
    "sfx_levelup": "cbc1e790fdc454f21d9a428fcd8163c300e423b43b915991900f89a8c135259e",
    "sfx_gameover": "e61293148045f308765cf94e8b1ffb95f3d57bc7eeb589ba2e816b34b69d0fd1",
}


def ms_to_index(ms):
    return round(ms * SAMPLE_RATE / 1000)


def sweep_hz(start_hz, end_hz, duration_ms, at_ms):
    """Frequency of a linear sweep at time at_ms."""
    return start_hz + (end_hz - start_hz) * at_ms / duration_ms


def note_windows(name):
    """(expected Hz, start ms, end ms) for the middle 70 percent of each note of a file."""
    result = []
    start = 0
    for hz, duration in NOTES[name]:
        result.append((hz, start + 0.15 * duration, start + 0.85 * duration))
        start += duration
    return result


@functools.lru_cache(maxsize=None)
def read_wav(name):
    """Return (wave parameters, tuple of signed 16-bit samples) for a committed sound file."""
    path = os.path.join(make_sfx.RAW_DIR, name + ".wav")
    with wave.open(path, "rb") as wav_file:
        params = (wav_file.getnchannels(), wav_file.getsampwidth(), wav_file.getframerate())
        frames = wav_file.readframes(wav_file.getnframes())
    samples = tuple(int.from_bytes(frames[i:i + 2], "little", signed=True) for i in range(0, len(frames), 2))
    return params, samples


def window(samples, start_ms, end_ms):
    return samples[ms_to_index(start_ms): ms_to_index(end_ms)]


def crossings(samples):
    """Fractional sample indices where the signal changes sign. Zero samples are skipped."""
    found = []
    last_index, last_value = None, 0
    for index, value in enumerate(samples):
        if value == 0:
            continue
        if last_index is not None and (value > 0) != (last_value > 0):
            found.append(last_index + (index - last_index) * last_value / (last_value - value))
        last_index, last_value = index, value
    return found


def frequency_hz(samples, start_ms, end_ms):
    """Mean frequency in a window, from the spacing of its first and last zero crossings."""
    found = crossings(window(samples, start_ms, end_ms))
    return (len(found) - 1) * SAMPLE_RATE / (2 * (found[-1] - found[0]))


def goertzel_amplitude(samples, hz):
    """Amplitude of the single frequency hz in samples (Goertzel algorithm)."""
    coeff = 2 * math.cos(2 * math.pi * hz / SAMPLE_RATE)
    s1 = s2 = 0.0
    for x in samples:
        s1, s2 = x + coeff * s1 - s2, s1
    power = s1 * s1 + s2 * s2 - coeff * s1 * s2
    return 2 * math.sqrt(max(power, 0.0)) / len(samples)


def third_harmonic_ratio(samples, start_ms, end_ms):
    """Amplitude at 3f divided by amplitude at f, where f is the window's measured frequency."""
    segment = window(samples, start_ms, end_ms)
    hz = frequency_hz(samples, start_ms, end_ms)
    return goertzel_amplitude(segment, 3 * hz) / goertzel_amplitude(segment, hz)


def half_cycle_peaks(samples, start_ms, end_ms):
    """(centre ms, peak magnitude) for each half cycle whose centre lies in the window."""
    lo, hi = ms_to_index(start_ms), ms_to_index(end_ms)
    found = crossings(samples)
    peaks = []
    for first, second in zip(found, found[1:]):
        centre = (first + second) / 2
        if lo <= centre < hi:
            peak = max(abs(samples[j]) for j in range(math.ceil(first), math.floor(second) + 1))
            peaks.append((centre * 1000 / SAMPLE_RATE, peak))
    return peaks


def mean_envelope(samples, start_ms, end_ms):
    peaks = [peak for _, peak in half_cycle_peaks(samples, start_ms, end_ms)]
    return sum(peaks) / len(peaks)


def move_envelope(ms):
    return 0.1 ** (ms / 30)


def lock_envelope(ms):
    return 0.05 ** (ms / 60)


def gameover_envelope(ms):
    return min(1.0, (700 - ms) / 300)


def sha256_of(path):
    with open(path, "rb") as committed:
        return hashlib.sha256(committed.read()).hexdigest()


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

    def test_fades_are_linear_over_5_ms_at_both_ends(self):
        # Rotate has no decay, so |sample| / plateau is the envelope itself.
        _, samples = read_wav("sfx_rotate")
        plateau = max(abs(s) for s in window(samples, 10, 40))
        end = len(samples) - 1
        self.assertAlmostEqual(abs(samples[ms_to_index(1)]) / plateau, 0.2, delta=0.03)
        self.assertAlmostEqual(abs(samples[ms_to_index(2.5)]) / plateau, 0.5, delta=0.03)
        self.assertAlmostEqual(abs(samples[ms_to_index(5)]) / plateau, 1.0, delta=0.01)
        self.assertAlmostEqual(abs(samples[end - ms_to_index(1)]) / plateau, 0.2, delta=0.03)

    def test_move_tone_is_880_hz(self):
        _, samples = read_wav("sfx_move")
        self.assertLess(abs(frequency_hz(samples, 3, 27) / 880 - 1), 0.01)

    def test_lock_tone_is_220_hz_after_the_noise(self):
        _, samples = read_wav("sfx_lock")
        self.assertLess(abs(frequency_hz(samples, 20, 55) / 220 - 1), 0.01)

    def test_rotate_sweep_starts_at_660_and_ends_at_990_hz(self):
        _, samples = read_wav("sfx_rotate")
        start = frequency_hz(samples, 0, 10)
        end = frequency_hz(samples, 40, 50)
        self.assertLess(abs(start / sweep_hz(660, 990, 50, 5) - 1), 0.01)
        self.assertLess(abs(end / sweep_hz(660, 990, 50, 45) - 1), 0.01)

    def test_hold_sweep_starts_at_523_and_ends_at_392_hz(self):
        _, samples = read_wav("sfx_hold")
        self.assertLess(abs(frequency_hz(samples, 0, 10) / sweep_hz(523, 392, 80, 5) - 1), 0.01)
        self.assertLess(abs(frequency_hz(samples, 70, 80) / sweep_hz(523, 392, 80, 75) - 1), 0.01)

    def test_gameover_sweep_starts_at_392_and_ends_at_98_hz(self):
        _, samples = read_wav("sfx_gameover")
        self.assertLess(abs(frequency_hz(samples, 0, 20) / sweep_hz(392, 98, 700, 10) - 1), 0.01)
        self.assertLess(abs(frequency_hz(samples, 340, 360) / sweep_hz(392, 98, 700, 350) - 1), 0.01)
        self.assertLess(abs(frequency_hz(samples, 680, 700) / sweep_hz(392, 98, 700, 690) - 1), 0.01)

    def test_each_note_has_its_frequency_in_order(self):
        for name in NOTES:
            _, samples = read_wav(name)
            for index, (hz, start, end) in enumerate(note_windows(name)):
                with self.subTest(name=name, note=index):
                    self.assertLess(abs(frequency_hz(samples, start, end) / hz - 1), 0.01)

    def test_waveform_shape_of_every_segment(self):
        # Square: 3rd harmonic about 1/3 of the fundamental. Sine: almost none.
        single_windows = [
            ("sfx_move", 3, 27, True),
            ("sfx_rotate", 10, 20, True),
            ("sfx_lock", 20, 55, False),
            ("sfx_hold", 5, 75, False),
            ("sfx_gameover", 100, 120, False),
        ]
        for name, start, end, square in single_windows:
            _, samples = read_wav(name)
            with self.subTest(name=name):
                self.assert_shape(third_harmonic_ratio(samples, start, end), square)
        for name, square in (("sfx_clear", False), ("sfx_clear4", False), ("sfx_levelup", True)):
            _, samples = read_wav(name)
            for index, (_, start, end) in enumerate(note_windows(name)):
                with self.subTest(name=name, note=index):
                    self.assert_shape(third_harmonic_ratio(samples, start, end), square)

    def assert_shape(self, ratio, square):
        if square:
            self.assertGreater(ratio, 0.25, ratio)
        else:
            self.assertLess(ratio, 0.05, ratio)

    def test_move_decays_to_10_percent(self):
        _, samples = read_wav("sfx_move")
        measured = mean_envelope(samples, 22, 26) / mean_envelope(samples, 4, 8)
        expected = move_envelope(24) / move_envelope(6)
        self.assertLess(abs(measured / expected - 1), 0.10, (measured, expected))

    def test_lock_decays_to_5_percent(self):
        _, samples = read_wav("sfx_lock")
        measured = mean_envelope(samples, 44, 48) / mean_envelope(samples, 16, 20)
        expected = lock_envelope(46) / lock_envelope(18)
        self.assertLess(abs(measured / expected - 1), 0.10, (measured, expected))

    def test_gameover_fades_linearly_over_last_300_ms(self):
        _, samples = read_wav("sfx_gameover")
        measured = mean_envelope(samples, 600, 620) / mean_envelope(samples, 100, 120)
        expected = gameover_envelope(610) / gameover_envelope(110)
        self.assertLess(abs(measured / expected - 1), 0.05, (measured, expected))


class GeneratorTest(unittest.TestCase):

    def test_lock_noise_is_only_in_the_first_15_ms_and_at_most_0_1_times_the_gain(self):
        # The noise is added before the gain, so with and without noise the difference at each sample
        # is noise * gain(i). Each sample must be within 0.1 * gain(i) of the noise-free signal.
        recipe = make_sfx.RECIPES["sfx_lock"]
        with_noise = make_sfx.render_signal(recipe)
        without_noise = make_sfx.render_signal(recipe._replace(noise=None))
        total = len(with_noise)
        diff = [abs(a - b) for a, b in zip(with_noise, without_noise)]
        split = ms_to_index(15)
        self.assertEqual(max(diff[split:]), 0.0)
        ratios = []
        for index in range(split):
            gain = make_sfx.envelope_gain(recipe, index, total)
            self.assertLessEqual(diff[index], 0.1 * gain + 1e-9, index)
            if gain > 0.01:
                ratios.append(diff[index] / gain)
        # The largest of about 660 uniform draws is well above 0.99 of full amplitude, so the peak
        # ratio must reach 0.1 (with a small margin); a lower noise amplitude fails here.
        self.assertGreater(max(ratios), 0.099)
        self.assertGreater(max(diff[:split]), 0.02)
        self.assertGreater(max(diff[split - ms_to_index(3): split]), 0.02)

    def test_committed_files_match_golden_hashes(self):
        for name in DURATION_MS:
            with self.subTest(name=name):
                self.assertEqual(sha256_of(os.path.join(make_sfx.RAW_DIR, name + ".wav")), GOLDEN_SHA256[name])


class DeterminismTest(unittest.TestCase):
    """Runs the generator in fresh interpreters, so a global RNG state cannot hide a difference."""

    def setUp(self):
        os.makedirs(os.path.join(make_sfx.REPO_ROOT, "build"), exist_ok=True)
        self.scratch = tempfile.mkdtemp(dir=os.path.join(make_sfx.REPO_ROOT, "build"))

    def tearDown(self):
        shutil.rmtree(self.scratch, ignore_errors=True)

    def run_generator(self, out_name):
        out_dir = os.path.join(self.scratch, out_name)
        subprocess.run([sys.executable, GENERATOR, "--out-dir", out_dir], check=True, stdout=subprocess.DEVNULL)
        return out_dir

    def test_two_fresh_runs_give_identical_bytes(self):
        first = self.run_generator("first")
        second = self.run_generator("second")
        for name in DURATION_MS:
            with self.subTest(name=name):
                self.assertEqual(sha256_of(os.path.join(first, name + ".wav")),
                                 sha256_of(os.path.join(second, name + ".wav")))

    def test_fresh_run_matches_committed_files(self):
        out_dir = self.run_generator("fresh")
        for name in DURATION_MS:
            with self.subTest(name=name):
                self.assertEqual(sha256_of(os.path.join(out_dir, name + ".wav")),
                                 sha256_of(os.path.join(make_sfx.RAW_DIR, name + ".wav")))


if __name__ == "__main__":
    unittest.main()
