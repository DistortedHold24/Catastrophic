"""Synthesizes every sound of the mod from layers: struck resonances, shaped noise, voice formants, small rooms.
Nothing is sampled except the ten lines in voice/, spoken by Windows. Needs numpy, and ffmpeg on the PATH. Sounds that repeat have several takes, so no two sound the same."""
import os
import subprocess
import wave
import zlib
from concurrent.futures import ProcessPoolExecutor
from functools import partial
from pathlib import Path

import numpy as np

RATE = 44100
rng = np.random.default_rng(1)


# --- Building blocks ---

def times(seconds):
    return np.arange(int(seconds * RATE)) / RATE


def noise(seconds):
    return rng.standard_normal(int(seconds * RATE)) * 0.35


def band(x, low, high, slope=0.35):
    """Keeps what lies between two frequencies, with soft shoulders measured in octaves."""
    padded = np.concatenate([x, np.zeros(RATE // 5)])
    f = np.maximum(np.fft.rfftfreq(len(padded), 1 / RATE), 1)
    gain = 1 / (1 + np.exp(-(np.log2(f / max(low, 1))) / slope * 2)) if low else np.ones_like(f)
    gain = gain / (1 + np.exp((np.log2(f / high)) / slope * 2))
    return np.fft.irfft(np.fft.rfft(padded) * gain, len(padded))[:len(x)]


def env(seconds, *points):
    """Straight lines through (time, level)."""
    t, v = zip(*points)
    return np.interp(times(seconds), t, v)


def decay(seconds, rate, attack=0.002):
    t = times(seconds)
    return np.exp(-rate * t) * np.minimum(1, t / attack)


def glide(seconds, start, end, speed):
    """A sine whose pitch falls or climbs from start to end."""
    t = times(seconds)
    return np.sin(2 * np.pi * np.cumsum(end + (start - end) * np.exp(-speed * t)) / RATE)


def struck(seconds, partials):
    """Resonances set off at once: (frequency, level, decay). Nothing real is quite round, so each is a pair that beats."""
    t = times(seconds)
    out = np.zeros(len(t))
    for f, level, d in partials:
        apart = 1 + rng.uniform(0.0015, 0.005)
        for freq, share, faster in ((f, 0.68, 1), (f * apart, 0.4, 1.35)):
            out += level * share * np.sin(2 * np.pi * freq * t + rng.uniform(0, 6)) * np.exp(-d * faster * t)
    return out


def saw(seconds, freq):
    f = np.broadcast_to(freq, (int(seconds * RATE),))
    phase = np.cumsum(f) / RATE
    top = max(2, int(9000 / np.max(f)))
    return sum(np.sin(2 * np.pi * k * phase) / k for k in range(1, min(top, 40))) * 0.6


def place(canvas, sound, at, level=1.0):
    start = int(at * RATE)
    end = min(len(canvas), start + len(sound))
    if end > start:
        canvas[start:end] += sound[:end - start] * level
    return canvas


def room(x, seconds=0.35, wet=0.25, tone=3500, tail=None):
    """A small room, or with a long time a large one: first the nearest walls one by one, then a tail that loses its highs early."""
    n = int(seconds * RATE)
    fall = np.arange(n) / n
    bright, dull = (rng.standard_normal(n) * np.exp(-speed * fall) for speed in (13, 6.9))
    impulse = band(bright, 900, tone * 1.5) + band(dull, 120, min(tone, 1400))
    impulse[:int(0.004 * RATE)] = 0
    for _ in range(6):
        at = int(min(seconds * 0.5, rng.uniform(0.004, 0.02 + seconds * 0.06)) * RATE)
        impulse[at] += rng.choice((-1, 1)) * rng.uniform(1.5, 4) * np.exp(-3 * at / n)
    impulse = band(impulse, 120, tone)
    impulse /= np.sqrt(np.sum(impulse ** 2)) + 1e-9
    length = len(x) + int((seconds if tail is None else tail) * RATE)
    size = 1 << int(np.ceil(np.log2(length + n)))
    out = np.fft.irfft(np.fft.rfft(x, size) * np.fft.rfft(impulse, size), size)[:length]
    dry = np.zeros(length)
    dry[:len(x)] = x
    return dry + out * wet


def drive(x, amount=1.5):
    return np.tanh(x * amount) / np.tanh(amount)


def voice(source, formants):
    """Puts a throat around a noise or a buzz. formants: (frequency, width, level)."""
    f = np.maximum(np.fft.rfftfreq(len(source), 1 / RATE), 1)
    gain = sum(level / (1 + ((f - c) / w) ** 2) for c, w, level in formants)
    return np.fft.irfft(np.fft.rfft(source) * gain, len(source))


def throat(seconds, pitch, rough=0.25):
    """Vocal folds: they open slowly, snap shut, never twice alike, and let air through while they are open."""
    t = times(seconds)
    wobble = band(rng.standard_normal(len(t)), 0, 14)
    wobble /= np.max(np.abs(wobble)) + 1e-9
    f = np.interp(t, np.linspace(0, seconds, len(pitch)), pitch) * (1 + rough * 0.2 * wobble)
    cycles = np.cumsum(f) / RATE
    count = int(cycles[-1]) + 3
    cycles = cycles + np.interp(cycles, np.arange(count), rng.normal(0, 0.012 + 0.03 * rough, count))  # Early or late,
    loud = np.interp(cycles, np.arange(count), 1 + rng.normal(0, 0.05 + 0.16 * rough, count))  # loud or soft.
    phase = cycles % 1
    opened = np.where(phase < 0.6, np.sin(np.pi * phase / 1.2) ** 2, np.where(phase < 0.72, np.cos(np.pi * (phase - 0.6) / 0.24) ** 2, 0))
    pulse = np.diff(opened, prepend=0) * RATE / np.maximum(f, 1) * 0.16
    raw = 1 - rough * 0.45 + rough * 0.45 * np.sign(np.sin(cycles * np.pi))
    return (pulse * raw + band(noise(seconds), 900, 7000) * opened * (0.12 + 0.25 * rough)) * loud


def bubbles(seconds, count, low, high, level=0.5):
    """Wet sounds are many small bubbles, each a short rising chirp."""
    out = np.zeros(int(seconds * RATE))
    for _ in range(count):
        d = rng.uniform(0.012, 0.05)
        f = rng.uniform(low, high)
        t = times(d)
        chirp = np.sin(2 * np.pi * (f * t + f * rng.uniform(2, 9) * t * t)) * np.sin(np.pi * t / d) ** 2
        place(out, chirp, rng.beta(1.2, 2.6) * (seconds - d), rng.uniform(0.2, 1) * level)
    return out


def grains(seconds, count, low, high, length=0.006, shape=(1, 1)):
    """Fibres tearing, grit, crackle."""
    out = np.zeros(int(seconds * RATE))
    for _ in range(count):
        d = length * rng.uniform(0.4, 1.8)
        place(out, band(noise(d), low, high) * decay(d, 5 / d, 0.0004), rng.beta(*shape) * (seconds - d), rng.uniform(0.2, 1) ** 2 * 3)
    return out


# --- The sounds ---

def heartbeat(strength=1.0):
    x = np.zeros(int(0.62 * RATE))
    for at, start, end, level in ((0.01, 78, 41, 1), (0.25, 92, 52, 0.62)):
        body = glide(0.3, start * rng.uniform(0.97, 1.03), end, 26) * decay(0.3, 17, 0.007)
        skin = band(noise(0.12), 60, 340) * decay(0.12, 42, 0.004) * 1.5
        thump = drive(body * 1.1, 1.9)  # The overtones carry it on small speakers.
        thump[:len(skin)] += skin
        place(x, thump, at, level)
    return room(band(x, 28, 520 if strength > 0.7 else 260), 0.16, 0.12, 500, 0.05)


def tinnitus():
    s = 5.0
    t = times(s)
    x = np.zeros(len(t))
    for f, level, rate in ((5870, 1, 0.31), (5893, 0.7, 0.23), (7420, 0.35, 0.47), (3985, 0.16, 0.19)):
        x += level * np.sin(2 * np.pi * f * t) * (0.75 + 0.25 * np.sin(2 * np.pi * rate * t + f))
    x += band(noise(s), 5200, 6600, 0.1) * 0.8
    return x * env(s, (0, 0), (0.05, 1), (1.4, 0.75), (s, 0)) ** 1.4


def speaker(x):
    """The cheap loudspeaker of a bedside monitor."""
    return room(band(drive(x, 1.6), 480, 5200, 0.25), 0.12, 0.18, 4200, 0.08)


def monitor_beep():
    s = 0.13
    t = times(s)
    tone = np.sin(2 * np.pi * 987 * t) + 0.28 * np.sin(2 * np.pi * 1974 * t) + 0.12 * np.sin(2 * np.pi * 2961 * t)
    return speaker(tone * env(s, (0, 0), (0.004, 1), (0.085, 0.8), (s, 0)))


def flatline():
    s = 2.6
    t = times(s)
    tone = np.sin(2 * np.pi * 987 * t) + 0.3 * np.sin(2 * np.pi * 1974 * t) + 0.1 * np.sin(2 * np.pi * 991 * t)
    return speaker(tone * env(s, (0, 0), (0.005, 1), (2.2, 1), (s, 0)))


def bone_crack():
    s = 0.42
    x = np.zeros(int(s * RATE))
    at = 0.004
    for i in range(rng.integers(5, 9)):
        d = 0.05
        snap = struck(d, [(rng.uniform(900, 1500), 1, 130), (rng.uniform(2100, 3400), 0.8, 190), (rng.uniform(4200, 6500), 0.5, 260)])
        snap += band(noise(d), 1200, 9000) * decay(d, 190, 0.0003) * 2.4
        place(x, snap, at, rng.uniform(0.35, 1) * (1.5 if i == 1 else 0.9))
        at += rng.uniform(0.006, 0.05)
    x[:int(0.3 * RATE)] += glide(0.3, 150, 58, 30) * decay(0.3, 20, 0.002) * 1.3
    x += bubbles(s, 22, 260, 900, 0.22) + grains(s, 60, 1500, 7000, 0.003, (1.2, 4)) * 0.35
    return room(drive(x, 1.5), 0.2, 0.16, 3000, 0.1)


def joint_pop():
    s = 0.3
    x = np.zeros(int(s * RATE))
    place(x, struck(0.12, [(430, 1.2, 70), (910, 0.7, 95), (1730, 0.4, 150)]) + band(noise(0.12), 500, 4000) * decay(0.12, 150, 0.0004) * 2, 0.05)
    place(x, glide(0.22, 190, 74, 34) * decay(0.22, 26, 0.002), 0.055, 1.2)
    x += grains(s, 26, 700, 3500, 0.004, (1, 1.5)) * 0.25 + bubbles(s, 10, 240, 600, 0.2)
    return room(x, 0.15, 0.12, 2600, 0.08)


def crackle(seconds, density):
    """Electric arcs: noise that switches on and off at mains rhythm, irregularly."""
    t = times(seconds)
    gate = (np.abs(np.sin(2 * np.pi * 50 * t)) > rng.uniform(0.3, 0.8)) * np.repeat(rng.random(len(t) // 180 + 1) < density, 180)[:len(t)]
    return band(noise(seconds) * gate, 1100, 13000) * 2.4 + band(noise(seconds) * gate, 200, 900)


def shock():
    s = 0.7
    x = drive(glide(s, 120, 36, 18) * decay(s, 7, 0.002) * 1.8, 2)
    place(x, crackle(0.22, 0.75) * decay(0.22, 14, 0.0005), 0, 1.4)
    place(x, band(noise(0.2), 80, 700) * decay(0.2, 24, 0.002), 0.03, 2.2)  # The body jumps.
    x += grains(s, 26, 300, 2600, 0.012, (1.5, 3)) * 0.35
    return room(x, 0.4, 0.2, 3200, 0.25)


def drill():
    s = 0.3
    t = times(s)
    motor = band(saw(s, 173 * (1 + 0.012 * np.sin(2 * np.pi * 9 * t))), 120, 3800) * 0.7
    grit = band(noise(s), 1500, 6500) * (0.55 + 0.45 * np.sin(2 * np.pi * 57.6 * t)) * 0.9 + grains(s, 50, 1800, 8000, 0.003) * 0.35
    return (motor + grit) * env(s, (0, 0), (0.025, 1), (0.255, 1), (s, 0))


def flesh_hit():
    s = 0.36
    x = drive(glide(s, 170, 52, 32) * decay(s, 17, 0.002) * 1.6, 1.8)
    place(x, band(noise(0.12), 250, 2600) * decay(0.12, 48, 0.0008), 0, 2.2)
    x += bubbles(s, 34, 220, 1000, 0.32) + grains(s, 24, 600, 4200, 0.006, (1, 3)) * 0.3
    return room(x, 0.16, 0.12, 2400, 0.08)


def squelch():
    s = rng.uniform(0.34, 0.5)
    pull = band(noise(s), 240, 1500) * env(s, (0, 0), (0.05, 0.7), (s * 0.55, 0.35), (s * 0.8, 0.9), (s, 0)) * 0.7
    return room(bubbles(s, 95, 190, 1300, 0.5) + pull + bubbles(s, 26, 900, 2600, 0.18), 0.12, 0.1, 2600, 0.05)


def blood_spurt():
    s = 0.5
    shape = env(s, (0, 0), (0.03, 1), (0.14, 0.55), (0.3, 0.2), (s, 0))
    x = band(noise(s), 900, 5200) * shape * 1.2 + band(noise(s), 240, 800) * shape
    x += bubbles(s, 60, 500, 2400, 0.3)
    for _ in range(9):  # Drops landing.
        place(x, band(noise(0.03), 500, 5000) * decay(0.03, 170, 0.0005), rng.uniform(0.18, 0.45), rng.uniform(0.3, 1.1))
    return room(x, 0.15, 0.12, 3500, 0.05)


def drip():
    s = 0.24
    x = np.zeros(int(s * RATE))
    f = rng.uniform(620, 980)
    t = times(0.07)
    place(x, np.sin(2 * np.pi * (f * t + f * 7 * t * t)) * decay(0.07, 44, 0.001), 0.012)
    place(x, band(noise(0.02), 1400, 8000) * decay(0.02, 300, 0.0003), 0, 0.9)
    return room(x, 0.55, 0.3, 3800, 0.35)


THROAT_OPEN = [(640, 130, 1), (1180, 180, 0.7), (2550, 320, 0.4), (3600, 600, 0.22)]
THROAT_NARROW = [(420, 90, 0.6), (1750, 220, 1), (2700, 300, 0.7), (4300, 800, 0.4)]


def breath_in():
    s = 1.15
    x = voice(noise(s), THROAT_NARROW) * env(s, (0, 0), (0.25, 0.5), (0.85, 1), (1.05, 0.35), (s, 0)) ** 1.3
    return room(band(x, 260, 7500), 0.12, 0.1, 4000, 0.05)


def breath_out():
    s = 1.3
    x = voice(noise(s), THROAT_OPEN) * env(s, (0, 0), (0.09, 1), (0.5, 0.55), (1.0, 0.16), (s, 0)) ** 1.2
    return room(band(x, 180, 5600), 0.12, 0.1, 3200, 0.05)


def gasp():
    s = 0.85
    x = voice(noise(s), THROAT_NARROW) * env(s, (0, 0), (0.05, 0.6), (0.34, 1), (0.42, 0.05), (0.5, 0), (s, 0)) * 1.4
    x += voice(throat(s, [210, 330, 300, 240], 0.6), THROAT_NARROW) * env(s, (0, 0), (0.08, 0.25), (0.33, 0.4), (0.4, 0), (s, 0)) * 0.35
    return room(band(x, 220, 8000), 0.18, 0.13, 4200, 0.08)


def cough():
    s = 0.62
    x = np.zeros(int(s * RATE))
    for at, level in ((0, 1), (rng.uniform(0.24, 0.3), rng.uniform(0.55, 0.8))):
        d = 0.27
        burst = voice(noise(d), THROAT_OPEN) * env(d, (0, 0), (0.008, 1), (0.05, 0.5), (0.16, 0.22), (d, 0)) * 1.6
        buzz = voice(throat(d, [190, 150, 105], 0.9), THROAT_OPEN) * env(d, (0, 0), (0.02, 0.9), (0.12, 0.5), (d, 0)) * 0.6
        place(x, burst + buzz + bubbles(d, 12, 300, 900, 0.12), at, level)
        place(x, glide(0.1, 150, 80, 40) * decay(0.1, 40, 0.002), at, level * 0.6)
    return room(drive(x, 1.4), 0.2, 0.14, 3500, 0.1)


def gag():
    s = 1.15
    heave = voice(throat(s, [120, 165, 150, 88, 70], 1), [(520, 110, 1), (980, 150, 0.8), (2300, 350, 0.25)])
    x = heave * env(s, (0, 0), (0.1, 0.5), (0.35, 1), (0.6, 0.45), (0.75, 0), (s, 0)) * 0.8
    x += voice(noise(s), THROAT_OPEN) * env(s, (0, 0), (0.3, 0.7), (0.62, 0.9), (0.95, 0.3), (s, 0)) * 0.7
    x += bubbles(s, 90, 200, 1000, 0.4) * env(s, (0, 0), (0.45, 0.2), (0.6, 1), (1, 0.8), (s, 0))
    return room(x, 0.2, 0.14, 2800, 0.1)


def choke():
    s = 0.95
    t = times(s)
    flutter = np.clip(np.sin(2 * np.pi * np.cumsum(24 + 6 * np.sin(2 * np.pi * 2.3 * t)) / RATE), 0, 1)
    x = voice(throat(s, [150, 130, 175, 110], 1), THROAT_NARROW) * flutter * 0.6
    x += voice(noise(s), THROAT_NARROW) * (0.25 + 0.75 * flutter) * 0.9
    x += bubbles(s, 40, 250, 800, 0.25)
    return room(x * env(s, (0, 0), (0.05, 1), (0.7, 0.8), (s, 0)), 0.15, 0.12, 3200, 0.06)


def head_impact():
    s = 1.6
    x = drive(glide(s, 130, 29, 9) * decay(s, 3.4, 0.002) * 1.9, 2.2)
    place(x, band(noise(0.1), 200, 3000) * decay(0.1, 60, 0.0005), 0, 2.6)
    ring = struck(s, [(2230, 0.24, 2.6), (3410, 0.18, 3.1), (5170, 0.14, 2.2), (5203, 0.14, 2.1)]) * env(s, (0, 0), (0.12, 1), (s, 1))
    wash = band(noise(s), 90, 620) * env(s, (0, 0.4), (0.1, 0.9), (0.8, 0.4), (s, 0)) * 0.9
    return room(x + ring + wash, 1.1, 0.32, 1500, 0.5)


def aura():
    """The world turns strange: slow, detuned, breathing."""
    s = 4.6
    t = times(s)
    x = np.zeros(len(t))
    for f in (98, 98.7, 146.4, 207.1, 208.3, 293.4, 415.3):
        x += np.sin(2 * np.pi * f * t + 3 * np.sin(2 * np.pi * rng.uniform(0.1, 0.4) * t)) * (0.6 + 0.4 * np.sin(2 * np.pi * rng.uniform(0.15, 0.6) * t + f)) / (f / 90)
    x += band(noise(s), 1800, 4200, 0.15) * (0.4 + 0.6 * np.sin(2 * np.pi * 0.33 * t) ** 2) * 0.35
    return room(x * env(s, (0, 0), (1.7, 1), (3.1, 0.9), (s, 0)) ** 1.5, 1.4, 0.5, 2600, 0.3)


def blood_rush():
    s = 2.4
    t = times(s)
    pulse = 0.35 + 0.65 * np.clip(np.sin(2 * np.pi * 1.7 * t), 0, 1) ** 1.6
    x = band(noise(s), 70, 540) * pulse * 2 + band(noise(s), 700, 1900) * pulse ** 2 * 0.4
    return x * env(s, (0, 0), (0.5, 1), (1.9, 0.9), (s, 0))


def wrap():
    s = rng.uniform(0.36, 0.5)
    stroke = env(s, (0, 0), (s * 0.25, 1), (s * 0.6, 0.6), (s, 0))
    x = band(noise(s), 1400, 8200) * stroke * (0.7 + 0.3 * np.sin(2 * np.pi * rng.uniform(18, 30) * times(s)))
    return x + grains(s, 130, 1500, 9000, 0.003) * stroke * 0.5 + band(noise(s), 200, 700) * stroke * 0.4


def inject():
    s = 0.75
    x = np.zeros(int(s * RATE))
    place(x, struck(0.05, [(2900, 1, 190), (4700, 0.6, 260)]) + band(noise(0.05), 1500, 9000) * decay(0.05, 210, 0.0003) * 1.4, 0.01, 0.7)
    place(x, band(noise(0.55), 2300, 7600) * env(0.55, (0, 0), (0.08, 1), (0.42, 0.7), (0.55, 0)) * 0.5, 0.1)
    place(x, bubbles(0.5, 16, 700, 1800, 0.18), 0.12)
    place(x, struck(0.05, [(1300, 1, 150), (2500, 0.5, 200)]), 0.66, 0.5)
    return room(x, 0.1, 0.1, 5000, 0.04)


def pills():
    s = 0.62
    x = np.zeros(int(s * RATE))
    for _ in range(17):
        place(x, struck(0.05, [(rng.uniform(1500, 2100), 1, 120), (rng.uniform(3300, 4600), 0.7, 170), (rng.uniform(6000, 7600), 0.4, 240)]),
              rng.choice([0.03, 0.2, 0.37]) + rng.exponential(0.03), rng.uniform(0.2, 0.9))
    return room(x, 0.12, 0.14, 6500, 0.06)


def saw_stroke():
    s = rng.uniform(0.34, 0.42)
    t = times(s)
    teeth = np.abs(np.sin(2 * np.pi * np.cumsum(env(s, (0, 45), (s * 0.5, 150), (s, 60))) / RATE)) ** 3
    x = band(noise(s), 900, 5600) * (0.25 + teeth) * 1.4 + band(saw(s, env(s, (0, 190), (s * 0.5, 330), (s, 210))), 300, 3400) * teeth * 0.35
    x += grains(s, 60, 1200, 6000, 0.004) * 0.35 + bubbles(s, 14, 250, 700, 0.15)
    return room(x * env(s, (0, 0), (0.04, 1), (s * 0.8, 0.8), (s, 0)) * (1 + 0 * t), 0.14, 0.12, 3600, 0.05)


def scalpel():
    s = 0.42
    hiss = band(noise(s), 3400, 11000) * env(s, (0, 0), (0.06, 1), (0.28, 0.6), (s, 0)) * 0.7
    ring = struck(s, [(6120, 0.12, 9), (8350, 0.08, 12)]) * env(s, (0, 0), (0.03, 1), (s, 1))
    return hiss + ring + bubbles(s, 24, 400, 1500, 0.22)


def clamp():
    s = 0.24
    x = np.zeros(int(s * RATE))
    for i in range(3):  # The ratchet.
        place(x, struck(0.07, [(2450 + i * 120, 1, 85), (4870, 0.7, 120), (7300, 0.4, 170)]) + band(noise(0.07), 2000, 10000) * decay(0.07, 260, 0.0002), 0.005 + i * 0.045, 0.6 + i * 0.2)
    return room(x, 0.12, 0.14, 7000, 0.08)


def switch_on(up=True):
    s = 0.46
    x = np.zeros(int(s * RATE))
    place(x, struck(0.04, [(1700, 1, 170), (3600, 0.6, 230)]) + band(noise(0.04), 1200, 8000) * decay(0.04, 220, 0.0003), 0, 0.7)
    for i, f in enumerate((740, 1108) if up else (1108, 740)):
        d = 0.12
        t = times(d)
        place(x, (np.sin(2 * np.pi * f * t) + 0.25 * np.sin(4 * np.pi * f * t)) * env(d, (0, 0), (0.006, 1), (0.07, 0.6), (d, 0)), 0.09 + i * 0.12, 0.55)
    return speaker(x)


def click():
    s = 0.06
    x = struck(s, [(1250, 1, 130), (2700, 0.6, 190), (4400, 0.25, 260)]) * np.minimum(1, times(s) / 0.0006)
    return room(x + band(noise(s), 900, 6000) * decay(s, 260, 0.0003), 0.05, 0.1, 5000, 0.03)


def compression():
    s = 0.4
    x = drive(glide(s, 112, 48, 24) * decay(s, 15, 0.006) * 1.7, 1.6)
    x += band(noise(s), 120, 900) * decay(s, 24, 0.008) * 1.3
    x += voice(noise(s), THROAT_OPEN) * env(s, (0, 0), (0.08, 0.6), (0.2, 0.25), (s, 0)) * 0.3  # Air pushed out.
    return room(x + grains(s, 7, 700, 2600, 0.008) * 0.25, 0.14, 0.1, 2200, 0.05)


def teeth():
    s = 0.8
    x = np.zeros(int(s * RATE))
    at = 0.02
    while at < 0.72:
        place(x, struck(0.04, [(rng.uniform(1900, 2300), 1, 170), (rng.uniform(3700, 4500), 0.7, 230)]), at, rng.uniform(0.4, 1))
        at += rng.uniform(0.05, 0.085)
    return room(x + voice(noise(s), THROAT_NARROW) * env(s, (0, 0), (0.3, 0.3), (s, 0)) * 0.4, 0.08, 0.1, 5000, 0.04)


def whisper():
    """Speech without words, from nowhere in particular."""
    s = rng.uniform(1.3, 1.9)
    x = np.zeros(int(s * RATE))
    at = 0.05
    while at < s - 0.32:
        d = rng.uniform(0.1, 0.24)
        first, second = rng.uniform(300, 850), rng.uniform(950, 2300)
        syllable = voice(noise(d), [(first, 80, 1), (second, 130, 0.9), (2800, 300, 0.5), (5200, 900, 0.35 if rng.random() < 0.6 else 1.2)])
        place(x, syllable * np.sin(np.pi * times(d) / d) ** 0.8, at, rng.uniform(0.5, 1))
        at += d * rng.uniform(0.7, 1.25)
    back = room(x[::-1], 0.7, 0.9, 3000, 0)[::-1][:len(x)] if rng.random() < 0.7 else x
    return room(x * 0.8 + back * 0.4, 0.8, 0.5, 3600, 0.4)


def onset():
    """Something goes wrong inside: the world is pulled in."""
    s = 1.1
    swell = band(noise(s), 120, 1400) * env(s, (0, 0), (0.75, 0.7), (0.86, 1), (0.9, 0), (s, 0)) ** 2
    x = swell * 1.3 + glide(s, 52, 118, 2) * env(s, (0, 0), (0.8, 0.5), (0.88, 0), (s, 0))
    place(x, drive(glide(0.24, 105, 36, 16) * decay(0.24, 13, 0.003) * 1.6, 1.8), 0.86)
    return room(x, 0.8, 0.3, 1400, 0.4)


def relief():
    s = 1.7
    out = voice(noise(s), THROAT_OPEN) * env(s, (0, 0), (0.14, 0.8), (0.8, 0.35), (s, 0)) ** 1.3 * 0.7
    warm = sum(np.sin(2 * np.pi * f * times(s)) * l for f, l in ((130.8, 0.5), (196, 0.35), (261.6, 0.22), (329.6, 0.12)))
    return room(band(out, 200, 4200) + warm * env(s, (0, 0), (0.5, 0.5), (1, 0.35), (s, 0)), 0.9, 0.3, 2400, 0.4)


def worsen():
    s = 1.5
    x = drive(glide(s, 96, 31, 4) * decay(s, 3, 0.01) * 1.5, 1.8)
    for f in (233, 247, 349, 371):
        x += np.sin(2 * np.pi * np.cumsum(f * (1 - 0.18 * times(s))) / RATE) * decay(s, 2.6, 0.03) * 0.16
    return room(x, 1.0, 0.35, 1600, 0.4)


def crunch():
    """Dead tissue and dressings coming off, limbs lost."""
    s = 0.75
    x = flesh_hit()
    x = np.concatenate([x, np.zeros(max(0, int(s * RATE) - len(x)))])
    place(x, bone_crack(), 0.05, 0.9)
    place(x, squelch(), 0.18, 0.7)
    return x


# --- The talking defibrillator ---

def spoken(line):
    """A recorded line through a small loudspeaker, with the tone that wakes the listener."""
    with wave.open(str(Path(__file__).parent / "voice" / f"{line}.wav")) as file:
        x = np.frombuffer(file.readframes(file.getnframes()), "<i2") / 32768
    loud = np.nonzero(np.abs(x) > 0.01)[0]
    x = x[max(0, loud[0] - 400):loud[-1] + 2500]
    x = band(drive(x / np.max(np.abs(x)), 2.2), 380, 4300, 0.22)
    chime = np.zeros(int(0.2 * RATE))
    for at, f in ((0.0, 880), (0.08, 1174)):
        place(chime, np.sin(2 * np.pi * f * times(0.07)) * env(0.07, (0, 0), (0.004, 1), (0.05, 0.7), (0.07, 0)), at, 0.35)
    return room(np.concatenate([chime, x / np.max(np.abs(x))]), 0.12, 0.14, 3600, 0.1)


# --- The manual one ---

def defib_charge():
    """A capacitor bank fills: the whine climbs in steps, relays drop in, the transformer growls below."""
    s = 2.7
    t = times(s)
    climb = np.floor((1 - np.exp(-1.25 * t)) * 34) / 34
    f = 310 + 3300 * climb
    whine = np.sign(np.sin(2 * np.pi * np.cumsum(f) / RATE)) * 0.16 + np.sin(2 * np.pi * np.cumsum(f * 2.01) / RATE) * 0.22
    growl = band(saw(s, 50) + 0.6 * saw(s, 100.7), 50, 900) * (0.75 - 0.35 * climb)
    x = whine * env(s, (0, 0), (0.12, 0.6), (2.4, 1), (s, 0)) + growl * env(s, (0, 0), (0.04, 1), (2.5, 0.8), (s, 0)) * 0.55
    for at in (0, 0.62, 1.35, 2.52):
        place(x, struck(0.07, [(1420, 1, 120), (3150, 0.7, 180), (5600, 0.3, 260)]) + band(noise(0.07), 700, 9000) * decay(0.07, 140, 0.0004) * 2, at, 0.9)
    return room(band(x, 60, 10000), 0.14, 0.12, 4500, 0.05)


def defib_ready():
    s = 1.0
    t = times(s)
    f = np.where((t * 8).astype(int) % 2 == 0, 1480, 1860)
    return speaker(np.sin(2 * np.pi * np.cumsum(f) / RATE) * env(s, (0, 0), (0.005, 1), (0.92, 0.9), (s, 0)))


def defib_shock():
    """Relay, crack, the jump of the body, then the table rings and the air smells."""
    s = 1.5
    x = np.zeros(int(s * RATE))
    place(x, struck(0.05, [(1700, 1, 150), (4100, 0.6, 220)]) * 1.2, 0)
    place(x, band(noise(0.03), 1500, 16000) * decay(0.03, 160, 0.0002) * 6, 0.045)
    place(x, crackle(0.3, 0.85) * decay(0.3, 11, 0.0005) * 1.7, 0.048)
    place(x, drive(glide(0.6, 160, 32, 15) * decay(0.6, 7, 0.001) * 2.6, 2.6), 0.05, 1.6)
    place(x, band(noise(0.25), 70, 800) * decay(0.25, 18, 0.002) * 2.6, 0.12)
    place(x, struck(1.0, [(311, 0.35, 5), (523, 0.25, 6), (1210, 0.16, 8), (2030, 0.08, 11)]), 0.16, 0.8)
    place(x, crackle(0.7, 0.14) * env(0.7, (0, 0.6), (0.7, 0)), 0.4, 0.5)
    return room(x, 0.5, 0.22, 4200, 0.3)


def pad_peel():
    s = 0.5
    x = grains(s, 210, 1400, 9000, 0.004, (1.4, 1)) * env(s, (0, 0.2), (0.4, 1), (s, 0)) + band(noise(s), 1800, 7000) * env(s, (0, 0), (0.42, 0.55), (0.46, 0), (s, 0))
    return room(x, 0.08, 0.1, 5000, 0.04)


def pad_stick():
    s = 0.28
    x = band(noise(s), 160, 1900) * decay(s, 34, 0.002) * 2 + glide(s, 150, 80, 24) * decay(s, 26, 0.003)
    return room(x + bubbles(s, 16, 300, 1100, 0.24), 0.1, 0.1, 2400, 0.04)


def dial():
    x = struck(0.06, [(rng.uniform(2500, 2800), 1, 190), (rng.uniform(4700, 5200), 0.5, 280), (820, 0.7, 150)])
    return room(x + band(noise(0.06), 1200, 8000) * decay(0.06, 260, 0.0003) * 1.6, 0.05, 0.08, 5000, 0.03)


def tray():
    s = 0.6
    x = np.zeros(int(s * RATE))
    at = 0.0
    for i in range(rng.integers(2, 5)):
        place(x, struck(0.4, [(rng.uniform(1500, 1900), 1, 16), (rng.uniform(2700, 3300), 0.8, 20), (rng.uniform(4800, 6200), 0.5, 30)]) + band(noise(0.4), 2000, 9000) * decay(0.4, 200, 0.0003), at, 0.8 ** i)
        at += rng.uniform(0.04, 0.09)
    return room(x, 0.2, 0.16, 5200, 0.08)


# --- Vials and syringes ---

def plunger():
    s = 0.2
    x = band(noise(s), 500, 3200) * env(s, (0, 0), (0.05, 0.8), (0.15, 0.5), (s, 0)) + np.sin(2 * np.pi * np.cumsum(np.linspace(520, 680, int(s * RATE))) / RATE) * env(s, (0, 0), (0.08, 0.16), (s, 0))
    return room(x + bubbles(s, 7, 600, 1600, 0.2), 0.06, 0.08, 3600, 0.03)


def flick():
    s = 0.22
    return room(struck(s, [(rng.uniform(2900, 3300), 1, 38), (rng.uniform(5200, 6100), 0.6, 52), (1100, 0.4, 80)]) + band(noise(s), 800, 6000) * decay(s, 220, 0.0004) * 1.6, 0.07, 0.1, 6000, 0.03)


def needle():
    s = 0.34
    x = np.zeros(int(s * RATE))
    place(x, band(noise(0.05), 1800, 8000) * decay(0.05, 110, 0.001) * 1.4, 0.02)
    place(x, band(noise(0.18), 300, 1700) * env(0.18, (0, 0), (0.03, 1), (0.18, 0)), 0.05, 0.9)
    return room(x + bubbles(s, 6, 400, 900, 0.18), 0.08, 0.1, 3000, 0.04)


def pop():
    s = 0.14
    return room(glide(s, 480, 1500, 40) * decay(s, 46, 0.002) + band(noise(s), 700, 4000) * decay(s, 130, 0.0005), 0.08, 0.1, 4000, 0.03)


def glass():
    s = 0.7
    x = struck(s, [(rng.uniform(2300, 2600), 1, 9), (rng.uniform(4100, 4500), 0.7, 13), (rng.uniform(6300, 7200), 0.4, 18)])
    place(x, struck(0.4, [(2950, 0.6, 14), (5300, 0.4, 20)]), rng.uniform(0.05, 0.1), 0.6)
    return room(x, 0.15, 0.14, 7000, 0.06)


def swab():
    s = 0.24
    return band(noise(s), 900, 4600) * env(s, (0, 0), (0.07, 0.9), (0.15, 0.6), (s, 0)) + grains(s, 22, 1500, 5000, 0.004) * 0.3


def paper():
    s = 0.45
    return room(grains(s, 95, 1300, 9500, 0.008, (1.3, 1.8)) + band(noise(s), 2200, 8000) * env(s, (0, 0), (0.1, 0.5), (0.22, 0.1), (0.3, 0.45), (s, 0)), 0.08, 0.08, 6000, 0.03)


def pour():
    s = 1.0
    return room(bubbles(s, 150, 420, 1800, 0.35) + band(noise(s), 900, 4200) * env(s, (0, 0), (0.12, 0.45), (0.8, 0.35), (s, 0)), 0.14, 0.14, 4000, 0.06)


def powder():
    s = 0.7
    return room(grains(s, 320, 2600, 11000, 0.003, (1.2, 1.6)) + band(noise(s), 3200, 10000) * env(s, (0, 0), (0.15, 0.4), (s, 0)), 0.06, 0.06, 8000, 0.02)


def ice_crunch():
    s = 0.6
    x = grains(s, 46, 1500, 8000, 0.014, (1, 1.6)) * 0.8
    for _ in range(5):
        place(x, struck(0.16, [(rng.uniform(1800, 3800), 1, 45), (rng.uniform(4500, 7000), 0.6, 70)]), rng.uniform(0, 0.42), rng.uniform(0.3, 0.8))
    return room(x, 0.1, 0.1, 6500, 0.04)


def swallow():
    s = 0.62
    x = voice(noise(s), [(320, 90, 1), (780, 150, 0.5)]) * env(s, (0, 0), (0.1, 0.5), (0.18, 0), (s, 0))
    place(x, glide(0.2, 260, 120, 18) * decay(0.2, 20, 0.02), 0.2, 0.9)
    place(x, bubbles(0.24, 16, 240, 700, 0.5), 0.22)
    return room(x, 0.08, 0.1, 1800, 0.04)


# --- The body ---

def groan():
    s = rng.uniform(0.8, 1.2)
    low = rng.uniform(92, 118)
    x = voice(throat(s, [low * 1.12, low * 1.25, low, low * 0.82], 0.7), [(480, 90, 1), (1050, 140, 0.5), (2500, 300, 0.2)])
    x += voice(noise(s), THROAT_OPEN) * 0.3
    return room(x * env(s, (0, 0), (0.12, 1), (s * 0.6, 0.7), (s, 0)), 0.2, 0.14, 2600, 0.1)


def scream():
    s = rng.uniform(0.9, 1.2)
    high = rng.uniform(300, 360)
    x = voice(throat(s, [high * 0.8, high * 1.25, high * 1.15, high * 0.7], 0.9), [(820, 130, 1), (1500, 190, 0.8), (2900, 380, 0.5)])
    return room(drive(x * env(s, (0, 0), (0.05, 1), (s * 0.7, 0.85), (s, 0)) * 2 + voice(noise(s), THROAT_OPEN) * 0.3 * decay(s, 2), 1.6), 0.4, 0.2, 3600, 0.2)


def nerve_zap():
    s = 0.5
    x = crackle(s, 0.5) * decay(s, 7, 0.001)
    return room(x + np.sin(2 * np.pi * np.cumsum(2100 * np.exp(-3 * times(s)) + 180) / RATE) * decay(s, 9, 0.001) * 0.7, 0.2, 0.2, 5000, 0.12)


def artery_burst():
    s = 0.9
    x = np.zeros(int(s * RATE))
    place(x, band(noise(0.06), 400, 6000) * decay(0.06, 70, 0.0005) * 3, 0)
    for i, at in enumerate((0.03, 0.34, 0.63)):
        place(x, band(noise(0.26), 700, 6400) * env(0.26, (0, 0), (0.03, 1), (0.12, 0.35), (0.26, 0)) * 1.3 + bubbles(0.26, 30, 400, 2000, 0.3), at, 1 - i * 0.24)
    return room(x, 0.14, 0.12, 4200, 0.06)


def eye_hit():
    s = 0.4
    x = bubbles(s, 60, 300, 1600, 0.6) + band(noise(s), 200, 1200) * decay(s, 30, 0.002) * 1.6
    place(x, struck(0.3, [(3300, 0.3, 8), (4150, 0.25, 9)]), 0.06, 0.5)
    return room(x, 0.2, 0.16, 2800, 0.1)


def heart_stop():
    s = 2.4
    x = np.zeros(int(s * RATE))
    for at, level in ((0.02, 1), (0.34, 0.8), (0.98, 0.95), (1.1, 0.45), (1.86, 0.7)):
        place(x, drive(glide(0.34, 74, 34, 20) * decay(0.34, 13, 0.006) * 1.5, 2), at, level)
    x += glide(s, 70, 30, 1) * env(s, (0, 0), (1.9, 0.18), (s, 0))
    return room(band(x, 24, 420), 0.5, 0.2, 500, 0.3)


def stomach():
    s = rng.uniform(1.0, 1.5)
    x = np.zeros(int(s * RATE))
    for _ in range(rng.integers(4, 7)):
        d = rng.uniform(0.18, 0.42)
        f = rng.uniform(70, 150)
        growl = voice(throat(d, [f, f * rng.uniform(1.1, 1.7), f * 0.8], 1.0), [(240, 80, 1), (560, 110, 0.4)])
        place(x, growl * np.sin(np.pi * times(d) / d), rng.uniform(0, s - d), rng.uniform(0.4, 1))
    return room(band(x, 50, 900) + bubbles(s, 26, 140, 420, 0.3), 0.12, 0.1, 700, 0.06)


def nod_off():
    s = 1.3
    x = voice(noise(s), THROAT_OPEN) * env(s, (0, 0), (0.5, 0.7), (0.85, 0.1), (0.9, 0.9), (s, 0)) * 0.7
    place(x, drive(glide(0.3, 90, 40, 20) * decay(0.3, 14, 0.003), 1.6), 0.86, 0.8)
    return room(x, 0.7, 0.35, 1200, 0.3)


def swell():
    s = 2.2
    t = times(s)
    x = band(noise(s), 60, 520) * env(s, (0, 0), (1.9, 1), (s, 0)) ** 2 * 1.6
    x += np.sin(2 * np.pi * np.cumsum(46 + 26 * t / s) / RATE) * env(s, (0, 0), (1.9, 0.7), (s, 0)) * (0.7 + 0.3 * np.sin(2 * np.pi * (2 + 3 * t / s) * t))
    return room(x, 0.6, 0.25, 700, 0.2)


# --- Episodes ---

def spin():
    """The room goes round: a wind that circles, with a falling and climbing tone under it."""
    s = 2.4
    t = times(s)
    turn = 0.5 + 0.5 * np.sin(2 * np.pi * 1.25 * t)
    x = band(noise(s), 180, 900) * (1 - turn) + band(noise(s), 700, 2600) * turn * 0.8
    x += np.sin(2 * np.pi * np.cumsum(150 + 60 * np.sin(2 * np.pi * 1.25 * t)) / RATE) * 0.35
    return room(x * env(s, (0, 0), (0.3, 1), (2, 0.9), (s, 0)), 0.5, 0.25, 1800, 0.2)


def balance():
    s = 0.36
    return room(band(noise(s), 350, 2400) * env(s, (0, 0), (0.05, 1), (0.2, 0.5), (s, 0)) + grains(s, 40, 900, 5000, 0.006) * 0.5, 0.1, 0.1, 2600, 0.04)


def slip():
    s = 0.4
    x = np.sin(2 * np.pi * np.cumsum(np.linspace(900, 420, int(s * RATE)) * (1 + 0.05 * np.sign(np.sin(2 * np.pi * 63 * times(s))))) / RATE)
    return room(x * env(s, (0, 0), (0.03, 0.5), (s, 0)) + band(noise(s), 600, 3000) * decay(s, 9, 0.004), 0.12, 0.12, 3000, 0.05)


def grip():
    s = 0.22
    return room(glide(s, 130, 84, 24) * decay(s, 24, 0.004) + band(noise(s), 200, 1500) * decay(s, 38, 0.004) * 1.5 + grains(s, 12, 500, 2400, 0.008) * 0.4, 0.08, 0.1, 1800, 0.03)


def flash_in():
    """A picture forces its way in: everything runs backwards into one blow."""
    s = 1.0
    x = (band(noise(s), 300, 6000) * decay(s, 5, 0.001))[::-1] * 1.2 + (struck(s, [(440, 0.5, 4), (466, 0.5, 4), (1210, 0.3, 6)]))[::-1]
    x = np.concatenate([x, np.zeros(int(0.7 * RATE))])
    place(x, drive(glide(0.6, 130, 30, 12) * decay(0.6, 6, 0.001) * 2, 2.4), 1.0, 1.3)
    place(x, band(noise(0.1), 800, 12000) * decay(0.1, 60, 0.0004) * 3, 1.0)
    return room(x, 1.1, 0.35, 2600, 0.5)


def flash_out():
    s = 1.2
    x = band(noise(s), 200, 3800) * env(s, (0, 0.9), (0.2, 0.5), (s, 0)) ** 1.5 + glide(s, 420, 110, 3) * decay(s, 3, 0.01) * 0.4
    return room(x, 0.9, 0.35, 1800, 0.4)


def film():
    s = 0.7
    x = np.zeros(int(s * RATE))
    for i in range(16):
        place(x, struck(0.03, [(rng.uniform(1300, 1700), 1, 190)]) + band(noise(0.03), 900, 7000) * decay(0.03, 220, 0.0003) * 1.4, i * 0.043 + rng.uniform(0, 0.004), rng.uniform(0.6, 1))
    return room(x + band(noise(s), 2000, 6000) * 0.12, 0.2, 0.18, 3800, 0.08)


def static_burst():
    s = rng.uniform(0.3, 0.6)
    gate = np.repeat(rng.random(int(s * RATE) // 400 + 1) < 0.6, 400)[:int(s * RATE)]
    return band(noise(s) * gate, 500, 11000) * env(s, (0, 1), (s * 0.8, 0.7), (s, 0)) + band(saw(s, 59) * gate, 100, 1800) * 0.3


def mind_blank():
    """A thought breaks off: a tone that loses its floor, then too much silence."""
    s = 1.5
    t = times(s)
    x = sum(np.sin(2 * np.pi * np.cumsum(f * (1 - 0.45 * np.clip(t - 0.35, 0, 1))) / RATE) * l for f, l in ((392, 0.5), (494, 0.35), (587, 0.25)))
    return room(x * env(s, (0, 0), (0.05, 1), (0.35, 0.8), (0.95, 0), (s, 0)) * np.where(t > 0.35, np.sign(np.sin(2 * np.pi * 13 * t)) * 0.5 + 0.5, 1), 0.9, 0.4, 2000, 0.4)


def recall():
    s = 1.0
    x = np.zeros(int(s * RATE))
    for i, f in enumerate((392, 494, 587, 784)):
        place(x, struck(0.6, [(f, 1, 6), (f * 2, 0.35, 9), (f * 3.01, 0.15, 14)]), i * 0.09, 0.7)
    return room(x, 0.7, 0.3, 3200, 0.3)


def lung_strain():
    s = 1.1
    x = voice(noise(s), THROAT_NARROW) * env(s, (0, 0), (0.25, 0.6), (0.9, 1), (s, 0)) + voice(throat(s, [150, 190, 240], 1.0), THROAT_NARROW) * env(s, (0, 0), (0.6, 0.25), (s, 0))
    return room(x, 0.12, 0.12, 3000, 0.05)


def light_flicker():
    s = 1.6
    gate = np.repeat(rng.random(int(s * RATE) // 1700 + 1) < 0.62, 1700)[:int(s * RATE)]
    x = band(saw(s, 100), 90, 5200) * gate * 0.7
    for _ in range(4):
        place(x, struck(0.12, [(3600, 1, 60), (6100, 0.6, 80)]), rng.uniform(0, s - 0.15), 0.35)
    return room(x, 0.25, 0.2, 4600, 0.1)


def throat_free():
    s = 1.3
    x = np.zeros(int(s * RATE))
    place(x, band(noise(0.09), 250, 2600) * decay(0.09, 40, 0.001) * 3 + glide(0.09, 420, 160, 30) * decay(0.09, 34, 0.001), 0)
    place(x, voice(noise(1.1), THROAT_OPEN) * env(1.1, (0, 0), (0.12, 1), (0.5, 0.7), (1.1, 0)) * 1.4, 0.13)
    return room(x, 0.2, 0.14, 4200, 0.1)


# --- What is not there. Far away or right behind, always a little too real. ---

def murmur():
    s = rng.uniform(1.4, 2.1)
    x = np.zeros(int(s * RATE))
    base = rng.uniform(96, 190)
    at = 0.0
    while at < s - 0.3:
        d = rng.uniform(0.11, 0.26)
        pitch = base * rng.uniform(0.86, 1.2)
        syllable = voice(throat(d, [pitch, pitch * rng.uniform(0.85, 1.15)], 0.3), [(rng.uniform(300, 750), 80, 1), (rng.uniform(900, 2000), 130, 0.7), (2600, 300, 0.25)])
        place(x, syllable * np.sin(np.pi * times(d) / d) ** 0.7, at, rng.uniform(0.5, 1))
        at += d * rng.uniform(0.85, 1.5)
    return room(band(x, 160, 1500), 0.8, 0.55, 1500, 0.4)


def footfall():
    s = 1.5
    x = np.zeros(int(s * RATE))
    for at in (0.02, 0.55, 1.06):
        at = max(0, at + rng.uniform(-0.03, 0.03))
        place(x, glide(0.16, 110, 60, 26) * decay(0.16, 26, 0.003) + band(noise(0.16), 180, 1700) * decay(0.16, 36, 0.003) * 1.5 + grains(0.16, 20, 700, 4500, 0.006) * 0.4, at, rng.uniform(0.75, 1))
    return room(x, 0.3, 0.2, 1900, 0.15)


def knock():
    s = 1.0
    x = np.zeros(int(s * RATE))
    for at in (0.0, 0.22, 0.44):
        place(x, struck(0.2, [(rng.uniform(190, 215), 1.2, 26), (430, 0.7, 36), (905, 0.4, 60)]) + band(noise(0.2), 200, 2600) * decay(0.2, 90, 0.0006) * 1.5, at, rng.uniform(0.8, 1))
    return room(x, 0.35, 0.25, 1800, 0.2)


def breath_behind():
    s = 1.8
    x = voice(noise(s), [(520, 120, 1), (1400, 240, 0.7), (3100, 600, 0.35)]) * env(s, (0, 0), (0.5, 0.9), (0.8, 0.05), (1.2, 0.8), (s, 0)) ** 1.4
    return x


def name_called():
    """Two syllables from the next room, whoever they are meant for."""
    s = 1.0
    x = np.zeros(int(s * RATE))
    high = rng.uniform(170, 290)
    for at, d, pitch, first, second in ((0.0, 0.26, (1, 1.18), rng.uniform(420, 700), rng.uniform(1000, 1900)), (0.24, 0.5, (1.25, 0.86), rng.uniform(400, 780), rng.uniform(900, 1700))):
        x_part = voice(throat(d, [high * p for p in pitch], 0.35), [(first, 90, 1), (second, 150, 0.8), (2800, 350, 0.35)])
        place(x, x_part * np.sin(np.pi * times(d) / d) ** 0.6, at)
    return room(band(x, 220, 2600), 1.0, 0.5, 2000, 0.5)


def hum():
    s = 2.6
    t = times(s)
    x = sum(np.sin(2 * np.pi * f * t + i) * l for i, (f, l) in enumerate(((58, 1), (61.3, 0.8), (116.5, 0.4), (233, 0.12))))
    return room(x * env(s, (0, 0), (0.8, 1), (1.9, 0.8), (s, 0)), 0.6, 0.2, 700, 0.3)


# --- The heart-lung machine ---

def pipe_turn():
    """Ground glass in a steel collar, a quarter turn, home."""
    s = 0.26
    x = band(noise(s), 1600, 6800) * env(s, (0, 0), (0.03, 0.5), (0.12, 0.35), (0.15, 0), (s, 0)) * (0.7 + 0.3 * np.sin(2 * np.pi * 71 * times(s)))
    x += np.sin(2 * np.pi * np.cumsum(np.linspace(1150, 1480, len(x))) / RATE) * env(s, (0, 0), (0.05, 0.1), (0.13, 0.05), (0.15, 0), (s, 0))
    place(x, struck(0.11, [(rng.uniform(2100, 2500), 1, 75), (rng.uniform(4200, 5100), 0.6, 110), (690, 0.6, 90)]) + band(noise(0.11), 1200, 8000) * decay(0.11, 230, 0.0003) * 1.2, 0.14)
    return room(x, 0.1, 0.12, 6000, 0.05)


def pipe_stuck():
    s = 0.24
    x = struck(s, [(310, 1, 42), (745, 0.8, 60), (1630, 0.4, 85)]) + band(noise(s), 300, 2800) * decay(s, 90, 0.0006) * 1.8
    return room(x, 0.12, 0.14, 2400, 0.06)


def pump_start():
    """A relay, then a motor that finds its speed while the rollers begin to press the hose."""
    s = 1.9
    t = times(s)
    rise = 1 - np.exp(-2.6 * t)
    f = 28 + 62 * rise
    motor = band(saw(s, f) + 0.5 * saw(s, f * 2.02), 60, 1100) * (0.4 + 0.6 * rise)
    turns = np.cumsum(0.6 + 2.6 * rise) / RATE
    roll = np.clip(np.sin(2 * np.pi * turns * 1.5), 0, 1) ** 2
    x = motor * 0.55 + band(noise(s), 250, 1500) * roll * 0.7 + bubbles(s, 40, 220, 800, 0.22) * rise
    x = x * env(s, (0, 0), (0.05, 0.8), (1.3, 1), (s, 0))
    place(x, struck(0.08, [(1250, 1, 120), (2900, 0.6, 180)]) + band(noise(0.08), 700, 7000) * decay(0.08, 170, 0.0003) * 1.5, 0, 0.9)
    return room(x, 0.25, 0.16, 2600, 0.12)


def pump_stroke():
    """Rubber gives, a valve falls shut, and half a cup of blood moves on."""
    s = 0.55
    x = drive(glide(s, 96, 44, 20) * decay(s, 13, 0.012) * 1.5, 1.7)
    x += band(noise(s), 240, 1500) * env(s, (0, 0), (0.05, 0.9), (0.22, 0.4), (s, 0)) * 0.9 + bubbles(s, 34, 180, 760, 0.4)
    place(x, struck(0.07, [(rng.uniform(820, 940), 1, 85), (2050, 0.4, 130)]), 0.2, 0.55)
    return room(x, 0.16, 0.12, 2000, 0.07)


def pump_surge():
    """Machine and heart push against each other: the hoses jump."""
    s = 0.95
    x = drive(glide(s, 175, 40, 11) * decay(s, 6, 0.003) * 2, 2.4)
    place(x, band(noise(0.35), 500, 4200) * env(0.35, (0, 0), (0.02, 1), (0.1, 0.4), (0.35, 0)), 0.03, 1.6)
    for i in range(5):
        place(x, struck(0.12, [(rng.uniform(380, 520), 1, 45), (rng.uniform(1100, 1500), 0.6, 70)]), 0.08 + i * rng.uniform(0.06, 0.09), 0.7 * 0.75 ** i)
    return room(x + bubbles(s, 60, 200, 1100, 0.35), 0.3, 0.2, 2600, 0.18)


def splash():
    """Blood hits a tiled floor and keeps dropping."""
    s = 1.2
    x = band(noise(s), 350, 5200) * decay(s, 13, 0.004) * 2 + band(noise(s), 120, 600) * decay(s, 18, 0.004) * 1.6 + bubbles(s, 120, 280, 1900, 0.42)
    for _ in range(14):
        place(x, band(noise(0.03), 600, 5600) * decay(0.03, 170, 0.0005) + glide(0.03, 1300, 700, 60) * decay(0.03, 120, 0.001) * 0.5, 0.2 + rng.exponential(0.25), rng.uniform(0.2, 0.9))
    return room(x, 0.45, 0.24, 3800, 0.3)


def alarm():
    """Three falling tones, twice: the kind nobody sleeps through."""
    s = 1.25
    x = np.zeros(int(s * RATE))
    for i, f in enumerate((988, 784, 659) * 2):
        d = 0.15
        t = times(d)
        tone = sum(np.sin(2 * np.pi * f * k * t) / k ** 1.3 for k in (1, 2, 3, 5))
        place(x, tone * env(d, (0, 0), (0.006, 1), (0.1, 0.75), (d, 0)), i * 0.17 + (0.12 if i > 2 else 0), 0.6)
    return speaker(x)


# --- Work done well or badly ---

def wrap_slip():
    """Cloth that was pulled too fast: a snap, then loose turns sliding over each other."""
    s = 0.6
    x = np.zeros(int(s * RATE))
    place(x, band(noise(0.09), 500, 7000) * decay(0.09, 75, 0.0008) * 2.6 + glide(0.09, 240, 120, 40) * decay(0.09, 50, 0.001), 0.02)
    for at in (0.12, 0.27, 0.4):
        place(x, band(noise(0.16), 1100, 6400) * np.sin(np.pi * times(0.16) / 0.16), at, rng.uniform(0.35, 0.7))
    return room(x + grains(s, 70, 1500, 8000, 0.004) * 0.35, 0.08, 0.09, 4200, 0.04)


def syringe_ready():
    """The needle is screwed on, its cap comes off."""
    s = 0.7
    x = np.zeros(int(s * RATE))
    for i in range(4):
        place(x, struck(0.05, [(rng.uniform(1900, 2300), 1, 170), (rng.uniform(3900, 4600), 0.6, 220)]), 0.02 + i * 0.055, 0.35 + 0.1 * i)
    place(x, band(noise(0.16), 900, 4200) * env(0.16, (0, 0), (0.12, 0.6), (0.16, 0)), 0.28)
    place(x, glide(0.08, 520, 1250, 50) * decay(0.08, 60, 0.001) + band(noise(0.08), 900, 7000) * decay(0.08, 130, 0.0004) * 1.3, 0.44)
    return room(x, 0.08, 0.1, 5600, 0.04)


def mistake():
    """The moment the hand knows before the head does."""
    s = 1.5
    x = drive(glide(s, 82, 33, 7) * decay(s, 4.5, 0.004) * 1.7, 2)
    for f in (185, 196, 277):
        x += np.sin(2 * np.pi * np.cumsum(f * (1 - 0.1 * times(s))) / RATE) * env(s, (0, 0), (0.05, 0.16), (s, 0)) ** 1.2
    place(x, bubbles(0.4, 40, 220, 1100, 0.45) + band(noise(0.4), 250, 1500) * decay(0.4, 16, 0.003), 0.02)
    return room(x, 0.9, 0.3, 1500, 0.4)


def page():
    """A leaf of thin card, turned."""
    s = 0.42
    x = band(noise(s), 1500, 9000) * env(s, (0, 0), (0.09, 0.4), (0.2, 0.75), (0.27, 0.1), (s, 0)) * (0.75 + 0.25 * np.sin(2 * np.pi * 33 * times(s)))
    place(x, band(noise(0.07), 400, 5200) * decay(0.07, 85, 0.0008) * 1.7, 0.25)
    return room(x + grains(s, 30, 2200, 9500, 0.004) * 0.35, 0.08, 0.08, 6000, 0.03)


# --- Cold and thin air ---

def shiver():
    """A breath that is shaken to pieces."""
    s = 1.3
    t = times(s)
    shake = np.clip(0.45 + 0.55 * np.sin(2 * np.pi * np.cumsum(9.5 + 1.5 * np.sin(2 * np.pi * 1.1 * t)) / RATE), 0, 1)
    x = voice(noise(s), THROAT_NARROW) * shake * env(s, (0, 0), (0.12, 0.8), (0.6, 1), (s, 0)) * 1.2
    x += voice(throat(s, [205, 235, 190], 0.6), THROAT_NARROW) * shake * env(s, (0, 0), (0.2, 0.22), (0.7, 0.12), (s, 0))
    return room(band(x, 220, 7600), 0.12, 0.1, 4200, 0.05)


def pant():
    """In and out before either is done."""
    s = 0.8
    x = voice(noise(s), THROAT_NARROW) * env(s, (0, 0), (0.09, 0.9), (0.26, 0.7), (0.33, 0), (s, 0))
    x += voice(noise(s), THROAT_OPEN) * env(s, (0, 0), (0.36, 0), (0.43, 1), (0.6, 0.45), (s, 0)) * 1.1
    return room(band(x, 230, 6800), 0.12, 0.1, 3800, 0.05)


# --- Journeys ---

def endless(seconds, octaves, side=0):
    """Tones an octave apart that climb without end: at the top they fade, at the bottom new ones come in. Side: how far this ear is off."""
    t = times(seconds)
    out = np.zeros(len(t))
    climbed = np.cumsum(np.broadcast_to(octaves, (len(t),))) / RATE
    for k in range(8):
        at = (k + climbed) % 8
        f = 42 * 2 ** at * (1 + side * 0.004)
        out += np.sin(2 * np.pi * np.cumsum(f) / RATE + k * 1.7 + side) * np.exp(-((at - 3.4) / 1.35) ** 2)
    return out


def chant(seconds, pitch, vowels, speed, side=0):
    """A voice without breath whose mouth keeps changing shape."""
    t = times(seconds)
    source = saw(seconds, pitch * (1 + 0.004 * np.sin(2 * np.pi * 0.7 * t + side * 2)))
    turn = (t * speed + side * 0.35) % len(vowels)
    out = np.zeros(len(t))
    for i, vowel in enumerate(vowels):
        near = np.abs((turn - i + len(vowels) / 2) % len(vowels) - len(vowels) / 2)
        out += voice(source, vowel) * np.cos(np.clip(near, 0, 1) * np.pi / 2) ** 2
    return out


def backwards(seconds, count, side=0):
    """Bells that ring before they are struck, bending as they come."""
    out = np.zeros(int(seconds * RATE))
    for i in range(count):
        d = rng.uniform(0.7, 1.5)
        t = times(d)
        f = 220 * 2 ** (rng.choice((0, 3, 7, 10, 12, 15, 19, 22, 26)) / 12)
        bell = sum(np.sin(2 * np.pi * np.cumsum(f * k * (1 + 0.05 * (t / d) ** 3)) / RATE) * l for k, l in ((1, 1), (2.76, 0.4), (5.4, 0.18)))
        place(out, bell * np.exp(-5.5 * (d - t)) * np.minimum(1, (d - t) / 0.03), (i + rng.uniform(0, 0.6)) / count * (seconds - 1.6), rng.uniform(0.35, 1) * (1 + side * rng.uniform(-0.8, 0.8)))
    return out


VOWELS = (((300, 70, 1), (870, 90, 0.35), (2240, 160, 0.1)), ((640, 100, 1), (1190, 120, 0.6), (2390, 200, 0.2)),
          ((400, 80, 1), (1920, 150, 0.45), (2560, 200, 0.25)), ((280, 60, 1), (2250, 170, 0.4), (2890, 220, 0.25)))


def trip_rise():
    """The floor of the world climbs out from under it, wider and wider, until it opens."""
    s = 5.2
    t = times(s)
    ears = []
    air = noise(s)
    for side in (-1, 1):
        x = endless(s, 0.12 + 0.75 * (t / s) ** 2, side) * env(s, (0, 0), (2, 0.35), (3.9, 1), (4.3, 0.5), (s, 0))
        sweep = 0.5 + 0.5 * np.sin(2 * np.pi * (0.25 * t + 0.16 * t * t) + side * 1.2)
        x += (band(air, 300, 1500) * (1 - sweep) + band(air, 1500, 7000) * sweep) * env(s, (0, 0), (3.8, 0.9), (4.05, 0.15), (s, 0)) ** 1.5
        x += backwards(s, 9, side) * env(s, (0, 0.2), (3.6, 0.8), (s, 0)) * 0.7
        place(x, chant(1.4, 110, VOWELS, 1.8, side) * env(1.4, (0, 0), (0.04, 1), (0.4, 0.5), (1.4, 0)) * 0.8 + glide(1.4, 95, 38, 5) * decay(1.4, 3, 0.01) * 1.6, 3.85)
        ears.append(room(x, 1.6, 0.4, 4200, 0.8))
    return tuple(ears)


def trip_drone():
    """What the world hums while it breathes. Fades at both ends, so that the next one can begin inside it."""
    s = 9.0
    t = times(s)
    ears = []
    for side in (-1, 1):
        x = np.zeros(len(t))
        for i, (ratio, level) in enumerate(((1, 1), (1.5, 0.6), (2, 0.7), (2.5, 0.35), (3, 0.4), (3.5, 0.28), (4.5, 0.2), (5.5, 0.12))):
            swell = 0.5 + 0.5 * np.sin(2 * np.pi * (0.11 + 0.047 * i) * t + i * 2.1 + side * 1.1)
            x += np.sin(2 * np.pi * 55 * ratio * (1 + side * 0.0035) * t + 0.6 * np.sin(2 * np.pi * 0.23 * t + i)) * level * swell
        x += chant(s, 82.5, VOWELS, 0.55, side) * (0.55 + 0.3 * np.sin(2 * np.pi * 0.31 * t + side)) * 0.9
        x += backwards(s, 11, side) * 0.55
        x += endless(s, 0.09, side) * 0.3
        ears.append(room(x * env(s, (0, 0), (2.2, 1), (6.8, 1), (s, 0)), 1.8, 0.45, 3800, 0.4))
    return tuple(ears)


def trip_fall():
    """It all sinks back to where it was. The last thing heard is the ground."""
    s = 4.0
    t = times(s)
    ears = []
    for side in (-1, 1):
        x = endless(s, -0.95 * np.exp(-0.5 * t), side) * env(s, (0, 0), (0.25, 1), (1.6, 0.6), (3.1, 0), (s, 0))
        x = band(x, 0, 2600) * np.exp(-0.9 * t) + band(x, 0, 420) * (1 - np.exp(-0.9 * t))
        x += chant(s, 110 * 2 ** (-0.5 * t / s), VOWELS[:2], 0.6, side) * env(s, (0, 0), (0.2, 0.6), (2.2, 0), (s, 0))
        place(x, glide(0.9, 70, 36, 9) * decay(0.9, 5, 0.02) * 1.3, 2.75)
        ears.append(room(x, 1.2, 0.3, 2400, 0.4))
    return tuple(ears)


def autopilot():
    """The thoughts go under, and the feet go on."""
    s = 4.2
    t = times(s)
    ears = []
    air = noise(s)
    for side in (-1, 1):
        sinking = np.clip(t / 1.4, 0, 1)
        x = band(air, 900, 5000) * (1 - sinking) ** 2 * np.minimum(1, t / 0.3) * 0.6 + band(air, 60, 260) * sinking * 1.1
        for i, f in enumerate((196, 247, 294, 370)):
            x += np.sin(2 * np.pi * np.cumsum(f * (1 + side * 0.003) * 2 ** (-1.1 * sinking ** 1.5)) / RATE + i) * env(s, (0, 0), (0.5, 0.22), (1.6, 0.16), (3.6, 0.08), (s, 0))
        for i, at in enumerate((1.5, 2.12, 2.74, 3.36)):  # Steps, heard through the bones.
            place(x, glide(0.3, 88, 44, 24) * decay(0.3, 16, 0.006) + band(noise(0.3), 120, 700) * decay(0.3, 26, 0.004) * 0.5, at, 0.9 if (i % 2) * 2 - 1 == side else 0.55)
        ears.append(room(x * env(s, (0, 1), (3.5, 1), (s, 0)), 0.9, 0.3, 1100, 0.3))
    return tuple(ears)


# --- The laboratory ---

def centrifuge():
    """Runs up, runs 2.6 seconds in all, and rolls out."""
    s = 4.3
    t = times(s)
    speed = np.interp(t, (0, 0.25, 1.5, 2.6, s), (0.02, 0.12, 0.92, 1, 0.06)) ** 1.2
    turns = np.cumsum(speed * 92) / RATE  # Turns of the rotor.
    x = np.zeros(len(t))
    for k, level in ((1, 0.55), (2, 0.3), (4, 0.22), (7, 0.16), (12, 0.1), (24, 0.045)):
        x += np.sin(2 * np.pi * k * turns + k) * level * (0.25 + 0.75 * speed)
    wind = noise(s)
    x += (band(wind, 180, 900) * (1 - speed) * 0.5 + band(wind, 600, 3600) * speed * 1.1) * speed * (1 + 0.25 * np.sin(2 * np.pi * turns))
    x += band(noise(s), 2500, 7500) * np.maximum(0, np.sin(2 * np.pi * turns / 2)) ** 14 * (1 - speed) * 0.9 * np.minimum(1, speed * 9)  # The bearing, while it is slow.
    place(x, struck(0.12, [(420, 1, 45), (1130, 0.7, 60), (2650, 0.4, 90)]) + band(noise(0.12), 500, 6000) * decay(0.12, 70, 0.0006), 0.0, 0.8)
    return room(x * env(s, (0, 1), (3.6, 0.6), (s, 0)), 0.18, 0.14, 4200, 0.1)


def gel_hum():
    """A transformer under load, and the buffer fizzing at the wires. Overlaps with the next."""
    s = 1.8
    t = times(s)
    x = sum(np.sin(2 * np.pi * f * t + f) * l for f, l in ((50, 0.4), (100, 1), (200, 0.5), (300, 0.42), (400, 0.16), (700, 0.12), (1100, 0.05)))
    x = drive(x * (1 + 0.08 * np.sin(2 * np.pi * 3.1 * t)), 1.3) * 0.6 + grains(s, 260, 2500, 9500, 0.003) * 0.4 + bubbles(s, 90, 900, 3200, 0.16)
    return room(x * env(s, (0, 0), (0.35, 1), (1.45, 1), (s, 0)), 0.1, 0.1, 4200, 0.05)


def key():
    """A stiff key of a laboratory device: down, contact, up."""
    s = 0.17
    x = np.zeros(int(s * RATE))
    pitch = rng.uniform(0.94, 1.06)
    place(x, struck(0.09, [(310 * pitch, 1, 70), (840 * pitch, 0.7, 95), (2150 * pitch, 0.45, 150)]) + band(noise(0.09), 700, 5200) * decay(0.09, 170, 0.0005) * 1.5, 0.004)
    place(x, struck(0.05, [(1250 * pitch, 0.6, 150), (3300 * pitch, 0.4, 230)]) + band(noise(0.05), 1500, 8000) * decay(0.05, 260, 0.0004), 0.075 + rng.uniform(-0.01, 0.012), 0.42)
    return room(x, 0.06, 0.09, 4600, 0.04)


def vent():
    """The autoclave lets go: a valve, a rush of steam, a last drip of it."""
    s = 1.7
    t = times(s)
    rush = env(s, (0, 0), (0.05, 0), (0.09, 1), (0.5, 0.75), (1.1, 0.22), (s, 0))
    x = (band(noise(s), 1300, 9500) + band(noise(s), 260, 1200) * 0.5) * rush * (1 + 0.14 * band(rng.standard_normal(len(t)), 8, 40))
    x += np.sin(2 * np.pi * np.cumsum(2900 - 900 * t / s + 60 * np.sin(2 * np.pi * 11 * t)) / RATE) * rush ** 2 * 0.09
    place(x, struck(0.15, [(610, 1, 40), (1710, 0.6, 55), (3650, 0.35, 80)]), 0.03, 0.8)
    return room(x, 0.2, 0.15, 5200, 0.12)


def buzzer():
    """No."""
    s = 0.46
    t = times(s)
    f = 148
    tone = drive(saw(s, f) + 0.7 * saw(s, f * 1.498), 2.2) * (0.7 + 0.3 * np.sign(np.sin(2 * np.pi * 50 * t)))
    gate = env(s, (0, 0), (0.004, 1), (0.15, 1), (0.16, 0), (0.215, 0), (0.22, 1), (0.43, 0.95), (s, 0))
    return room(band(tone * gate, 170, 3400), 0.1, 0.14, 3000, 0.06)


def pacer():
    """One spike: a relay, and the muscle under the pads that jumps with it."""
    s = 0.3
    x = np.zeros(int(s * RATE))
    place(x, struck(0.04, [(1480, 1, 130), (2960, 0.45, 190)]) + band(noise(0.04), 1800, 9000) * decay(0.04, 330, 0.0003) * 1.4, 0.004, 0.8)
    place(x, glide(0.24, 118, 64, 30) * decay(0.24, 24, 0.006) * 0.6 + band(noise(0.24), 150, 900) * decay(0.24, 34, 0.005) * 0.9, 0.022)
    return room(x, 0.08, 0.1, 3600, 0.04)


# --- Breathed in and stuck on ---

def inhaler():
    """The can is pressed down, the dose shoots out, a breath takes it along."""
    s = 1.9
    x = np.zeros(int(s * RATE))
    place(x, struck(0.07, [(720, 1, 75), (1900, 0.6, 110)]) + band(noise(0.07), 800, 6000) * decay(0.07, 130, 0.0005), 0.03, 0.55)
    puff = noise(0.42)
    place(x, (band(puff, 2200, 11000) + band(puff, 700, 2200) * 0.4) * env(0.42, (0, 0), (0.008, 1), (0.13, 0.8), (0.26, 0.2), (0.42, 0)) * 1.25, 0.09)
    place(x, voice(noise(1.4), THROAT_NARROW) * env(1.4, (0, 0), (0.15, 0.7), (0.8, 1), (1.15, 0.5), (1.4, 0)), 0.14, 0.95)
    place(x, struck(0.05, [(980, 1, 110), (2500, 0.5, 160)]), 1.62, 0.25)
    return room(x, 0.12, 0.1, 5200, 0.05)


def gas():
    """A valve opens. Two breaths through a mask, the flap ticking shut after each."""
    s = 3.4
    t = times(s)
    flow = band(noise(s), 1500, 6500) * env(s, (0, 0), (0.12, 0), (0.22, 0.42), (2.9, 0.34), (3.1, 0), (s, 0))
    x = flow * (1 + 0.12 * np.sin(2 * np.pi * 23 * t))
    place(x, struck(0.12, [(530, 1, 40), (1240, 0.7, 60), (3100, 0.4, 90)]), 0.08, 0.6)
    for at in (0.35, 1.75):
        for source, low, start, long in ((THROAT_NARROW, 260, 0, 0.75), (THROAT_OPEN, 200, 0.72, 0.62)):
            breath = voice(noise(long), source) * np.sin(np.pi * np.clip(times(long) / long, 0, 1) ** 0.7)
            place(x, band(breath, low, 2600), at + start, 1.35 if start == 0 else 1)
        place(x, struck(0.05, [(460, 1, 90), (1350, 0.6, 130)]) + band(noise(0.05), 400, 3000) * decay(0.05, 160, 0.0006), at + 0.73, 0.5)
    return room(band(x, 170, 9000), 0.16, 0.22, 2600, 0.1)


def patch():
    """The film comes off, the plaster is pressed down and stroked flat."""
    s = 1.05
    x = np.zeros(int(s * RATE))
    d = 0.34
    place(x, band(noise(d), 1600, 9500) * env(d, (0, 0), (0.05, 0.5), (0.28, 1), (d, 0)) * (0.7 + 0.3 * np.sin(2 * np.pi * np.cumsum(55 + 150 * times(d) / d) / RATE)), 0.01, 0.8)
    place(x, glide(0.16, 170, 88, 35) * decay(0.16, 34, 0.003) + band(noise(0.16), 250, 2600) * decay(0.16, 48, 0.002) * 1.2, 0.45)
    for at in (0.6, 0.78):
        place(x, band(noise(0.2), 700, 4200) * np.sin(np.pi * times(0.2) / 0.2) ** 1.5, at, rng.uniform(0.3, 0.45))
    return room(x, 0.08, 0.08, 4600, 0.04)


# --- The manual ---

def book_open():
    """A heavy cover: the spine gives, the board lies down, some leaves follow."""
    s = 1.05
    x = np.zeros(int(s * RATE))
    creak = saw(0.36, np.interp(times(0.36), (0, 0.2, 0.36), (46, 74, 58)) * (1 + 0.05 * band(rng.standard_normal(int(0.36 * RATE)), 0, 30)))
    place(x, voice(creak, ((520, 90, 1), (1150, 130, 0.7), (2300, 260, 0.35))) * env(0.36, (0, 0), (0.1, 0.55), (0.28, 0.3), (0.36, 0)), 0.02, 0.6)
    place(x, band(noise(0.3), 500, 3800) * np.sin(np.pi * times(0.3) / 0.3) ** 2, 0.14, 0.8)
    place(x, glide(0.28, 150, 88, 24) * decay(0.28, 22, 0.004) * 0.5 + band(noise(0.28), 180, 1900) * decay(0.28, 30, 0.002) * 1.5, 0.42)
    for at in (0.52, 0.63, 0.72):
        place(x, band(noise(0.2), 1400, 8500) * np.sin(np.pi * times(0.2) / 0.2) ** 1.4, at, rng.uniform(0.4, 0.75))
    return room(x + grains(s, 40, 1800, 8000, 0.004) * 0.25, 0.16, 0.12, 3600, 0.08)


def book_close():
    """The leaves fall together, the board comes down on them, air escapes."""
    s = 0.72
    x = np.zeros(int(s * RATE))
    place(x, band(noise(0.22), 1100, 7500) * env(0.22, (0, 0), (0.17, 0.8), (0.22, 0)), 0.01, 1)
    place(x, drive(glide(0.4, 150, 80, 22) * decay(0.4, 18, 0.003) * 0.9, 1.6) * 0.55 + band(noise(0.4), 160, 2400) * decay(0.4, 30, 0.0015) * 2, 0.22)
    place(x, band(noise(0.25), 350, 2200) * decay(0.25, 17, 0.02), 0.24, 0.5)
    return room(x, 0.2, 0.14, 2800, 0.1)


def unlock():
    """Bound pages come apart along their fold, and something rings that was not there before."""
    s = 1.9
    x = np.zeros(int(s * RATE))
    d = 0.45
    place(x, band(noise(d), 1300, 8800) * env(d, (0, 0), (0.05, 0.4), (0.38, 0.9), (d, 0)) * 0.7 + grains(d, 90, 1600, 9000, 0.004) * 0.6, 0.02)
    for i, f in enumerate((523.25, 783.99, 1046.5, 1318.5)):
        place(x, struck(1.4, [(f, 1, 3.6), (f * 2.76, 0.22, 8), (f * 5.4, 0.08, 15)]) * np.minimum(1, times(1.4) / 0.006), 0.42 + i * 0.085, 0.42 - i * 0.05)
    return room(x, 0.9, 0.3, 4800, 0.35)


def frost_crackle():
    """Skin that is freezing: thin ice, very near."""
    s = 1.5
    x = np.zeros(int(s * RATE))
    for _ in range(26):
        f = rng.uniform(1700, 6200)
        place(x, struck(0.08, [(f, 1, 90), (f * 1.53, 0.6, 120)]) + band(noise(0.08), 2200, 11000) * decay(0.08, 210, 0.0003) * 1.4, rng.beta(1.3, 1.8) * (s - 0.2), rng.uniform(0.12, 0.9) ** 1.6)
    strain = saw(0.7, np.interp(times(0.7), (0, 0.7), (92, 168)) * (1 + 0.09 * band(rng.standard_normal(int(0.7 * RATE)), 0, 25)))
    place(x, voice(strain, ((1300, 160, 1), (2700, 260, 0.8), (4300, 400, 0.4))) * np.sin(np.pi * times(0.7) / 0.7) ** 2, 0.25, 0.35)
    return room(x, 0.25, 0.16, 6500, 0.12)


# name: (takes, loudness from 0 to 1, how to make it)
SOUNDS = {
    "heartbeat": (3, 0.9, heartbeat), "tinnitus": (1, 0.35, tinnitus), "monitor_beep": (1, 0.4, monitor_beep),
    "flatline": (1, 0.4, flatline), "bone_crack": (4, 0.95, bone_crack), "joint_pop": (3, 0.85, joint_pop), 
    "shock": (2, 1, shock), "drill": (3, 0.55, drill), "flesh_hit": (4, 0.9, flesh_hit), "squelch": (4, 0.7, squelch),
    "blood_spurt": (4, 0.6, blood_spurt), "drip": (4, 0.5, drip), "breath_in": (3, 0.5, breath_in), "breath_out": (3, 0.5, breath_out),
    "gasp": (3, 0.75, gasp), "cough": (4, 0.85, cough), "gag": (3, 0.8, gag), "choke": (3, 0.75, choke), "head_impact": (2, 1, head_impact),
    "aura": (2, 0.55, aura), "blood_rush": (2, 0.6, blood_rush), "wrap": (4, 0.5, wrap), "inject": (2, 0.5, inject), "pills": (3, 0.5, pills),
    "saw_stroke": (5, 0.6, saw_stroke), "scalpel": (3, 0.5, scalpel), "clamp": (3, 0.5, clamp), "monitor_on": (1, 0.45, switch_on),
    "monitor_off": (1, 0.45, lambda: switch_on(False)), "click": (3, 0.35, click), "compression": (4, 0.8, compression), "teeth": (3, 0.45, teeth),
    "whisper": (5, 0.5, whisper), "onset": (2, 0.75, onset), "relief": (2, 0.55, relief), "worsen": (2, 0.8, worsen), "limb_loss": (2, 1, crunch),
    "defib_charge": (1, 0.6, defib_charge), "defib_ready": (1, 0.5, defib_ready), "defib_shock": (3, 1, defib_shock), "pad_peel": (3, 0.6, pad_peel),
    "pad_stick": (3, 0.75, pad_stick), "dial": (5, 0.5, dial), "tray": (3, 0.5, tray), "plunger": (4, 0.45, plunger), "flick": (4, 0.6, flick),
    "needle": (3, 0.6, needle), "pop": (3, 0.5, pop), "glass": (4, 0.5, glass), "swab": (4, 0.45, swab), "paper": (3, 0.5, paper),
    "pour": (3, 0.6, pour), "powder": (2, 0.5, powder), "ice_crunch": (3, 0.65, ice_crunch), "swallow": (3, 0.6, swallow), "groan": (5, 0.75, groan),
    "scream": (4, 0.95, scream), "nerve_zap": (3, 0.7, nerve_zap), "artery_burst": (3, 0.8, artery_burst), "eye_hit": (2, 0.85, eye_hit),
    "heart_stop": (1, 0.95, heart_stop), "stomach": (4, 0.6, stomach), "nod_off": (2, 0.6, nod_off), "swell": (1, 0.7, swell),
    "spin": (2, 0.65, spin), "balance": (4, 0.55, balance), "slip": (3, 0.6, slip), "grip": (4, 0.65, grip), "flash_in": (2, 0.95, flash_in),
    "flash_out": (1, 0.6, flash_out), "film": (2, 0.55, film), "static_burst": (4, 0.55, static_burst), "mind_blank": (2, 0.6, mind_blank),
    "recall": (1, 0.55, recall), "lung_strain": (3, 0.65, lung_strain), "light_flicker": (2, 0.5, light_flicker),
    "throat_free": (2, 0.8, throat_free), "murmur": (5, 0.55, murmur), "footfall": (4, 0.6, footfall), "knock": (3, 0.65, knock),
    "breath_behind": (3, 0.5, breath_behind), "name_called": (4, 0.55, name_called), "hum": (1, 0.5, hum),
    "pipe_turn": (4, 0.5, pipe_turn), "pipe_stuck": (3, 0.6, pipe_stuck), "pump_start": (1, 0.65, pump_start), "pump_stroke": (4, 0.7, pump_stroke),
    "pump_surge": (3, 0.95, pump_surge), "splash": (3, 0.8, splash), "alarm": (1, 0.6, alarm), "wrap_slip": (4, 0.6, wrap_slip),
    "syringe_ready": (2, 0.5, syringe_ready), "mistake": (2, 0.8, mistake), "page": (3, 0.4, page), "shiver": (3, 0.55, shiver), "pant": (4, 0.55, pant),
    "trip_rise": (2, 0.75, trip_rise), "trip_drone": (3, 0.55, trip_drone), "trip_fall": (1, 0.65, trip_fall), "autopilot": (1, 0.6, autopilot),
    "centrifuge": (1, 0.6, centrifuge), "gel_hum": (3, 0.4, gel_hum), "key": (5, 0.45, key), "vent": (2, 0.55, vent), "buzzer": (1, 0.5, buzzer),
    "pacer": (3, 0.55, pacer), "inhaler": (3, 0.6, inhaler), "gas": (2, 0.55, gas), "patch": (3, 0.5, patch), "book_open": (2, 0.55, book_open),
    "book_close": (2, 0.6, book_close), "unlock": (1, 0.55, unlock), "frost_crackle": (4, 0.5, frost_crackle),
    **{f"aed_{line}": (1, 1, partial(spoken, line)) for line in ("attach", "analyzing", "shockable", "not_shockable", "charging", "clear", "press", "delivered", "cpr", "check")},
}


def finish(x, loudness):
    """No clicks at the ends, no rumble below hearing, and a level by how loud it seems, not by its highest peak."""
    x = band(x - np.mean(x), 24, 17000, 0.2)
    fade = min(len(x) // 8, int(0.02 * RATE))
    x[-fade:] *= np.cos(np.linspace(0, np.pi / 2, fade)) ** 2
    x[:40] *= np.linspace(0, 1, 40)
    # The ear hears little below 200 Hz and most around 3 kHz, and it takes about a tenth of a second to judge.
    heard = band(x, 150, 14000) + 0.6 * band(x, 1800, 7000)
    window = min(len(x), int(0.1 * RATE))
    energy = np.cumsum(np.concatenate([[0], heard ** 2]))
    level = np.sqrt(np.max(energy[window:] - energy[:-window]) / window) + 1e-9
    peak = np.max(np.abs(x)) + 1e-9
    gain = min((0.05 + 0.25 * loudness ** 1.3) / level, (0.35 + 0.95 * loudness) / peak)
    x = x * gain
    knee = 0.62  # What still stands out is bent, not cut.
    over = np.abs(x) > knee
    x[over] = np.sign(x[over]) * (knee + (0.88 - knee) * np.tanh((np.abs(x[over]) - knee) / (0.88 - knee)))
    return x


def record(job):
    """One take of one sound as a file."""
    global rng
    name, i, folder = job
    count, loudness, make = SOUNDS[name]
    rng = np.random.default_rng(zlib.crc32(f"{name}{i}".encode()))  # A change to one sound leaves the others as they are.
    made = make()
    ears = made if isinstance(made, tuple) else (made,)  # Two for what happens in the head. The world needs one, or it has no direction.
    samples = (np.stack([finish(ear, loudness) for ear in ears], 1) * 32767).astype("<i2").tobytes()
    file = name if count == 1 else f"{name}_{i + 1}"
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(RATE), "-ac", str(len(ears)), "-i", "-", "-c:a", "libvorbis",
                    "-q:a", "5", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", str(folder / f"{file}.ogg")],
                   input=samples, check=True)
    return name, file


def write(folder):
    """Writes the files, several at once, and returns the takes of each sound."""
    folder.mkdir(parents=True, exist_ok=True)
    for old in folder.glob("*.ogg"):
        old.unlink()
    takes = {name: [] for name in SOUNDS}
    with ProcessPoolExecutor(max(1, (os.cpu_count() or 2) // 2)) as pool:
        for name, file in pool.map(record, [(name, i, folder) for name, (count, _, _) in SOUNDS.items() for i in range(count)], chunksize=4):
            takes[name].append(file)
    return takes
