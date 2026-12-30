"""The drawings of the medical manual, in the inks of an old book. The plates of the procedures are engraved from pictures of
the minigames in tools/figures (244x190, taken by the showcase), everything else is drawn here."""
import json
import math
import random
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

INK, MID, LIGHT, WASH = (54, 42, 30, 255), (112, 90, 60, 255), (164, 142, 102, 255), (206, 190, 150, 255)
RED, ROSE, GREEN, LEAF, BLUE = (150, 52, 40, 255), (204, 142, 116, 255), (40, 104, 78, 255), (146, 176, 134, 255), (62, 92, 122, 255)
W = 168

LETTERS = {
    "A": "010101111101101", "B": "110101110101110", "C": "011100100100011", "D": "110101101101110", "E": "111100110100111", "F": "111100110100100", "G": "011100101101011",
    "H": "101101111101101", "I": "111010010010111", "K": "101101110101101", "L": "100100100100111", "M": "101111111101101", "N": "110101101101101", "O": "010101101101010",
    "P": "110101110100100", "R": "110101110101101", "S": "011100010001110", "T": "111010010010010", "U": "101101101101111", "X": "101101010101101",
    "0": "111101101101111", "1": "010110010010111", "2": "110001010100111", "3": "110001010001110", "4": "101101111001001", "5": "111100110001110", "6": "011100111101111",
    "7": "111001010010010", "8": "111101111101111", "9": "111101111001110", ".": "000000000000010", "-": "000000111000000", "/": "001001010100100", " ": "0" * 15,
}


class Plate:
    def __init__(self, h, w=W):
        self.w, self.h = w, h
        self.image = Image.new("RGBA", (w, h))
        self.d = ImageDraw.Draw(self.image)

    def line(self, points, color=INK, width=1):
        self.d.line([(round(x), round(y)) for x, y in points], fill=color, width=width)

    def rect(self, x, y, w, h, color=INK):
        self.d.rectangle((round(x), round(y), round(x + w) - 1, round(y + h) - 1), fill=color)

    def shape(self, points, fill=None, tone=None, outline=INK, step=4, color=MID, lean=1):
        """An outline that is washed, hatched or both."""
        mask = Image.new("1", (self.w, self.h))
        ImageDraw.Draw(mask).polygon([(round(x), round(y)) for x, y in points], fill=1)
        self.fill(mask, fill, tone, step, color, lean)
        if outline:
            self.line([*points, points[0]], outline)

    def round(self, cx, cy, rx, ry, fill=None, tone=None, outline=INK, step=4, color=MID, lean=1):
        mask = Image.new("1", (self.w, self.h))
        box = (round(cx - rx), round(cy - ry), round(cx + rx), round(cy + ry))
        ImageDraw.Draw(mask).ellipse(box, fill=1)
        self.fill(mask, fill, tone, step, color, lean)
        if outline:
            self.d.ellipse(box, outline=outline)

    def fill(self, mask, fill, tone, step, color, lean):
        inside = np.asarray(mask)
        a = np.array(self.image)
        ys, xs = np.nonzero(inside)
        if fill:
            a[ys, xs] = fill
        if tone is not None:  # Hatched where the light does not reach: tone(x, y) from 0 bright to 1 dark.
            left, right, top, bottom = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
            for x, y in zip(xs, ys):
                t = tone((x - left) / (right - left), (y - top) / (bottom - top)) if callable(tone) else tone
                if t > 0.12 and (x + lean * y) % (step if t < 0.6 else max(2, step // 2)) == 0 or t > 0.85 and (x - lean * y) % step == 0:
                    a[y, x] = color
        self.image = Image.fromarray(a)
        self.d = ImageDraw.Draw(self.image)

    def text(self, x, y, text, color=INK):
        for i, letter in enumerate(text):
            for j, bit in enumerate(LETTERS[letter]):
                if bit == "1":
                    self.d.point((round(x) + i * 4 + j % 3, round(y) + j // 3), fill=color)

    def label(self, x, y, letter, to=None):
        """A letter in a ring, with a thin line to what it names."""
        x, y = round(x), round(y)
        if to:
            self.line([(x, y), to], RED)
            self.d.rectangle((to[0] - 1, to[1] - 1, to[0] + 1, to[1] + 1), fill=RED)
        self.d.ellipse((x - 5, y - 5, x + 5, y + 5), fill=(240, 231, 206, 255), outline=RED)
        self.text(x - 1, y - 2, letter, RED)

    def curve(self, function, x0, x1, color=INK, width=1):
        self.line([(x, function(x)) for x in range(round(x0), round(x1) + 1)], color, width)


def right(x, y):
    return x * 0.9


def under(x, y):
    return y * 0.8


# --- Plates of the procedures ---
def engrave(path):
    """Steel engraving: few tones, made of lines, dark edges."""
    source = Image.open(path).convert("RGB")
    h = round(source.height * W / source.width)
    a = np.asarray(source.resize((W, h), Image.LANCZOS)).astype(float) / 255
    light = a @ np.array([0.3, 0.55, 0.15])
    order = np.argsort(np.argsort(light.ravel())).reshape(light.shape) / light.size
    light = 0.45 * (light - light.min()) / (np.ptp(light) + 1e-6) + 0.55 * order  # Dark screens would drown the page.
    gy, gx = np.gradient(a.max(2))
    edge = np.hypot(gx, gy)
    y, x = np.mgrid[0:h, 0:W]
    ink = (light < 0.15) | (light < 0.3) & ((x + y) % 2 == 0) | (edge > 0.2)
    mid = (light < 0.45) & ((x + y) % 3 == 0) | (light < 0.36) & ((x - y) % 3 == 0) | (edge > 0.1)
    pale = (light < 0.68) & ((x + y) % 4 == 0)
    out = np.zeros((h, W, 4), np.uint8)
    red = (a[..., 0] - np.maximum(a[..., 1], a[..., 2]) > 0.2)
    green = (a[..., 1] - a[..., 0] > 0.12) & (a[..., 1] > a[..., 2] * 0.95)
    out[light < 0.86] = (*WASH[:3], 150)
    out[red] = (*ROSE[:3], 190)
    out[green] = (*LEAF[:3], 170)
    out[pale] = LIGHT
    out[mid] = MID
    out[mid & red] = RED
    out[mid & green] = GREEN
    out[ink] = INK
    plate = Plate(h)
    plate.image = Image.fromarray(out)
    plate.d = ImageDraw.Draw(plate.image)
    plate.d.rectangle((0, 0, W - 1, h - 1), outline=INK)
    plate.d.rectangle((2, 2, W - 3, h - 3), outline=LIGHT)
    return plate


# Where the letters stand on a plate, in pixels of the 244x190 picture: the letter, then what it points to.
CALLOUTS = {
    "wrap": [(30, 60, 72, 140), (214, 100, 160, 60), (166, 178, 124, 163)],
    "examine": [(30, 170, 74, 150), (222, 70, 180, 42), (222, 172, 180, 122)],
    "splint": [(180, 14, 132, 42), (226, 20, 148, 60), (122, 172, 60, 124), (226, 172, 200, 154)],
    "inject": [(60, 22, 112, 16), (190, 60, 134, 70), (60, 172, 122, 164), (196, 176, 160, 168)],
    "reduce": [(60, 70, 108, 92), (190, 126, 130, 126), (190, 40, 124, 30)],
    "suture": [(26, 24, 34, 70), (120, 24, 98, 72), (214, 24, 228, 110)],
    "extract": [(60, 24, 118, 30), (190, 60, 126, 62), (190, 166, 104, 166)],
    "culture": [(30, 24, 70, 64), (214, 170, 192, 104)],
    "aed": [(26, 28, 48, 60), (84, 160, 106, 118), (214, 24, 200, 106), (122, 176, 176, 160)],
    "transfuse": [(30, 40, 62, 40), (22, 176, 24, 130), (84, 172, 110, 148), (214, 160, 200, 132)],
    "drain": [(22, 28, 44, 26), (22, 92, 60, 70), (214, 120, 196, 90), (30, 172, 42, 152), (150, 176, 208, 152)],
    "defibrillate": [(20, 80, 60, 46), (150, 92, 60, 105), (14, 174, 40, 150), (112, 118, 97, 132), (150, 178, 134, 136), (226, 170, 206, 134)],
    "saw": [(30, 60, 60, 84), (190, 30, 150, 60), (150, 172, 122, 108)],
    "prosthesis": [(30, 30, 82, 30), (130, 176, 112, 84), (226, 176, 212, 100)],
    "intubate": [(20, 28, 40, 66), (84, 150, 116, 88), (226, 24, 214, 60), (226, 176, 212, 132)],
    "diagnose": [(20, 120, 60, 70), (226, 40, 204, 26), (226, 78, 206, 92), (30, 178, 50, 153)],
    "trepan": [(30, 30, 84, 60), (190, 30, 124, 68), (50, 178, 48, 162), (122, 146, 122, 162), (214, 178, 196, 162)],
    "neurostimulate": [(24, 80, 60, 60), (214, 100, 200, 126), (24, 116, 40, 150)],
    "surgery": [(30, 24, 60, 88), (214, 24, 150, 46), (180, 172, 116, 144)],
    "perfuse": [(26, 24, 70, 60), (214, 24, 196, 50), (26, 172, 69, 136), (214, 172, 207, 132)],
}


def procedure(name):
    plate = engrave(Path(__file__).parent / f"figures/{name}.png")
    k = W / 244
    for letter, (x, y, tx, ty) in zip("ABCDEF", CALLOUTS[name]):
        plate.label(x * k, y * k, letter, (round(tx * k), round(ty * k)))
    return plate


# --- Diagrams ---
def item(plate, folder, name, x, y, size=3):
    """An item of the game, copied by hand."""
    a = np.asarray(Image.open(folder / f"{name}.png").convert("RGBA"))
    for j in range(16):
        for i in range(16):
            r, g, b, alpha = a[j, i]
            if alpha < 128:
                continue
            light = (0.3 * int(r) + 0.55 * int(g) + 0.15 * int(b)) / 255
            base = INK if light < 0.22 else MID if light < 0.42 else LIGHT if light < 0.62 else WASH if light < 0.85 else (244, 236, 214, 255)
            plate.rect(x + i * size, y + j * size, size, size, base)
            if base in (MID, LIGHT):
                plate.d.point((x + i * size + (j % size), y + j * size + size - 1), fill=INK if base == MID else MID)


def start(items):
    p = Plate(62)
    for i, (name, letter) in enumerate((("sterile_dressing", "A"), ("tourniquet", "B"), ("vital_monitor", "C"))):
        x = 2 + i * 55
        p.round(x + 24, 53, 22, 4, tone=0.5, outline=None)
        item(p, items, name, x, 2)
        p.label(x + 48, 8, letter)
    return p


def beat(x, period):
    t = (x % period) / period
    for at, height, wide in ((0.16, 0.12, 0.035), (0.27, -0.1, 0.012), (0.3, 1.0, 0.014), (0.335, -0.22, 0.014), (0.55, 0.22, 0.05)):
        t_ = (t - at) / wide
        if abs(t_) < 3:
            return_value = height * math.exp(-t_ * t_)
            if abs(return_value) > 0.03:
                return return_value
    return 0


def reading(items):
    p = Plate(92)
    r = random.Random(4)
    trembling = [math.sin(x * 0.9) * 0.3 + math.sin(x * 0.53 + 1) * 0.35 + r.uniform(-0.12, 0.12) for x in range(W)]
    for i, wave in enumerate((lambda x: beat(x, 46), lambda x: beat(x, 24), lambda x: trembling[x], lambda x: 0)):
        y = 6 + i * 22
        p.rect(14, y - 4, W - 16, 20, WASH)
        for x in range(14, W - 2, 6):
            p.line([(x, y - 4), (x, y + 15)], (190, 172, 130, 255))
        for k in range(4):
            p.line([(14, y - 4 + k * 6), (W - 3, y - 4 + k * 6)], (190, 172, 130, 255))
        p.d.rectangle((14, y - 4, W - 3, y + 16), outline=MID)
        p.curve(lambda x: y + 9 - wave(x) * 10, 16, W - 5, RED if i > 1 else INK)
        p.label(6, y + 6, "ABCD"[i])
    return p


def order(items):
    p = Plate(82)
    # How long a body has, on a scale where each step is ten times the last.
    rows = ((16, RED), (34, RED), (30, RED), (72, MID), (84, MID), (104, LIGHT), (140, LIGHT))
    for i, (length, color) in enumerate(rows):
        y = 3 + i * 10
        p.text(1, y + 1, str(i + 1))
        p.shape([(8, y), (8 + length, y), (12 + length, y + 3.5), (8 + length, y + 7), (8, y + 7)], WASH if color == LIGHT else ROSE, 0.5, step=3 if color == RED else 4, color=color)
    for x in range(8, W - 4, 32):
        p.line([(x, 72), (x, 76)], INK)
    p.line([(8, 74), (W - 4, 74)], INK)
    p.shape([(W - 6, 71), (W - 1, 74), (W - 6, 77)], INK)
    return p


def bleeding(items):
    p = Plate(72)
    for i, litres in enumerate((5, 4, 3.5, 2.5, 1.5)):
        x, top, bottom = 4 + i * 34, 10, 56
        level = bottom - 2 - (litres / 5) * 38
        glass = [(x + 8, top - 6), (x + 18, top - 6), (x + 18, top + 2), (x + 25, top + 9), (x + 25, bottom), (x + 1, bottom), (x + 1, top + 9), (x + 8, top + 2)]
        p.shape(glass, (236, 228, 204, 255))
        p.shape([(x + 2, max(level, top + 9)), (x + 24, max(level, top + 9)), (x + 24, bottom - 1), (x + 2, bottom - 1)], ROSE, right, outline=None, color=RED, step=3)
        if level < top + 9:
            p.shape([(x + 3 + (top + 8 - level) * 0.8, level), (x + 23 - (top + 8 - level) * 0.8, level), (x + 24, top + 9), (x + 2, top + 9)], ROSE, right, outline=None, color=RED, step=3)
        p.line([(x + 2, level), (x + 24, level)], RED)
        p.line([*glass, glass[0]])
        p.rect(x + 7, top - 8, 13, 3, MID)
        for k in range(1, 5):
            p.line([(x + 21, bottom - 2 - k * 7.6), (x + 24, bottom - 2 - k * 7.6)], INK)
        p.text(x + (4 if litres % 1 else 8), 62, f"{litres:g} L")
    return p


def lung(side):
    points = []
    for i in range(25):
        a = math.pi * 2 * i / 24
        r = 1 + 0.08 * math.sin(3 * a)
        x = math.cos(a) * 21 * r * (1.15 if math.sin(a) > 0 else 0.85)
        points.append((side * (x + (6 if math.cos(a) < -0.4 and math.sin(a) < 0.5 else 0)), math.sin(a) * 34 * r))
    return points


def breath(items):
    p = Plate(100)
    cx = 80
    for side in (-1, 1):
        shape = [(cx + side * 27 + x, 60 + y) for x, y in lung(side)]
        p.shape(shape, ROSE, lambda x, y, s=side: (x if s > 0 else 1 - x) * 0.7 + y * 0.35, color=RED, lean=side)
        # The bronchi, from thick to thin.
        def branch(x, y, a, length, depth, s=side):
            if depth == 0:
                return
            ex, ey = x + math.sin(a) * length * s, y + math.cos(a) * length
            p.line([(x, y), (ex, ey)], INK, 2 if depth > 2 else 1)
            branch(ex, ey, a - 0.5, length * 0.72, depth - 1)
            branch(ex, ey, a + 0.45, length * 0.72, depth - 1)
        branch(cx + side * 2, 38, 0.85, 17, 4)
    p.shape([(cx - 4, 2), (cx + 4, 2), (cx + 4, 36), (cx + 8, 41), (cx, 44), (cx - 8, 41), (cx - 4, 36)], WASH)
    for y in range(5, 36, 4):
        p.line([(cx - 3, y), (cx + 3, y)], MID)
    p.curve(lambda x: 99 + ((x - cx) / 52) ** 2 * 7, cx - 54, cx + 54, INK, 2)
    p.label(cx - 30, 10, "A", (cx - 2, 14))
    p.label(8, 50, "B", (40, 58))
    p.label(156, 50, "C", (128, 74))
    p.label(156, 100, "D", (118, 102))
    return p


def pressure(items):
    p = Plate(94)
    cx, cy, r = 84, 74, 54
    zones = ((40, 90, BLUE, 0.7), (90, 145, GREEN, 0.4), (145, 220, RED, 0.7))
    at = lambda v: math.pi * (1 - (v - 40) / 180)
    for low, high, color, tone in zones:
        ring = [(cx + math.cos(at(v)) * r, cy - math.sin(at(v)) * r) for v in np.linspace(low, high, 14)]
        ring += [(cx + math.cos(at(v)) * (r - 14), cy - math.sin(at(v)) * (r - 14)) for v in np.linspace(high, low, 14)]
        p.shape(ring, WASH, tone, color=color, step=3)
    for v in range(40, 221, 10):
        a, long = at(v), 5 if v % 40 == 0 else 2
        p.line([(cx + math.cos(a) * (r + 2), cy - math.sin(a) * (r + 2)), (cx + math.cos(a) * (r + 2 + long), cy - math.sin(a) * (r + 2 + long))])
        if v % 40 == 0:
            p.text(cx + math.cos(a) * (r + 15) - 5, cy - math.sin(a) * (r + 12) - 2, str(v))
    a = at(120)
    p.shape([(cx - 3, cy), (cx + math.cos(a) * 46, cy - math.sin(a) * 46), (cx + 3, cy)], INK)
    p.round(cx, cy, 5, 5, MID)
    p.label(cx - 34, cy - 14, "A")
    p.label(cx, cy - 26, "B")
    p.label(cx + 34, cy - 14, "C")
    p.rect(cx - 62, cy + 7, 125, 1, MID)
    return p


def drop(p, x, y, share):
    points = [(x + 6, y)] + [(x + 6 + math.cos(a) * 6, y + 11 + math.sin(a) * 6) for a in np.linspace(-0.6, math.pi + 0.6, 14)]
    p.shape(points, (236, 228, 204, 255), outline=None)
    mask = Image.new("1", (p.w, p.h))
    ImageDraw.Draw(mask).polygon([(round(a), round(b)) for a, b in points], fill=1)
    ImageDraw.Draw(mask).rectangle((0, 0, p.w, round(y + 17 - share * 17)), fill=0)
    if share > 0:
        p.fill(mask, (150, 176, 190, 255), right, 3, BLUE, 1)
    p.line([*points, points[0]])


def water(items):
    p = Plate(46)
    for i in range(10):
        drop(p, 4 + i * 16, 6, min(1, max(0, 1 - i / 9)))
    for i, x in enumerate((84, 116, 148)):
        p.line([(x, 28), (x, 34)], RED)
        p.label(x, 39, "ABC"[i])
    return p


def temperature(items):
    p = Plate(58)
    x0, x1, y = 18, 160, 24
    at = lambda c: x0 + (c - 24) / 19 * (x1 - x0)
    p.d.rounded_rectangle((x0 - 4, y - 5, x1 + 4, y + 5), 5, fill=(236, 228, 204, 255), outline=INK)
    for low, high, color in ((24, 35, BLUE), (35, 38, GREEN), (38, 43, RED)):
        p.shape([(at(low), y - 3), (at(high), y - 3), (at(high), y + 3), (at(low), y + 3)], WASH, 0.65, outline=None, color=color, step=3)
    p.round(x0 - 6, y, 9, 9, RED, right, color=INK)
    for c in range(24, 44):
        p.line([(at(c), y + 7), (at(c), y + (11 if c % 5 == 0 else 9))])
        if c % 5 == 0:
            p.text(at(c) - 3, y + 14, str(c))
    for letter, c in zip("ABCDE", (26.5, 31, 35, 39.3, 42)):
        p.label(at(c), 7, letter, (round(at(c)), y - 3))
    return p


def wounds(items):
    p = Plate(100)
    r = random.Random(11)
    fields = [(20 + i * 42, 22) for i in range(4)] + [(41 + i * 42, 70) for i in range(3)]
    for index, (cx, cy) in enumerate(fields):
        p.round(cx, cy, 18, 18, (238, 230, 206, 255), lambda x, y: (math.hypot(x - 0.4, y - 0.4) - 0.35) * 1.2, color=LIGHT)
        p.round(cx, cy, 19, 19, outline=MID)
        if index == 0:  # chains
            for k in range(3):
                x, y, a = cx - 11 + k * 7, cy - 8 + k * 6, r.uniform(-0.6, 0.6)
                for _ in range(6):
                    p.round(x, y, 1.6, 1.6, RED)
                    a += r.uniform(-0.5, 0.5)
                    x, y = x + math.cos(a) * 3.6, y + math.sin(a) * 3.6
        elif index in (1, 4):  # clusters, and clusters in a hull
            for bx, by in ((-6, -4), (5, 5)):
                if index == 4:
                    p.round(cx + bx, cy + by, 8, 7, WASH, outline=INK)
                    p.round(cx + bx, cy + by, 7, 6, outline=MID)
                for _ in range(10):
                    p.round(cx + bx + r.gauss(0, 2.3), cy + by + r.gauss(0, 2.0), 1.5, 1.5, RED)
        elif index in (2, 3):  # slim rods, and thick ones with a spore
            for _ in range(8 if index == 2 else 5):
                a, x, y = r.uniform(0, 3.1), cx + r.uniform(-9, 9), cy + r.uniform(-9, 9)
                n = 3 if index == 2 else 4
                p.line([(x - math.cos(a) * n, y - math.sin(a) * n), (x + math.cos(a) * n, y + math.sin(a) * n)], RED, 1 if index == 2 else 3)
                if index == 3:
                    p.round(x + math.cos(a) * n, y + math.sin(a) * n, 2, 2, (244, 236, 214, 255))
        elif index == 5:  # commas with a tail
            for _ in range(7):
                a, x, y = r.uniform(0, 6.2), cx + r.uniform(-9, 9), cy + r.uniform(-9, 9)
                p.d.arc((x - 3, y - 3, x + 3, y + 3), math.degrees(a), math.degrees(a) + 170, fill=RED, width=2)
                p.line([(x + 3 * math.cos(a), y + 3 * math.sin(a)), (x + 6 * math.cos(a - 0.5), y + 6 * math.sin(a - 0.5))], MID)
        else:  # threads that branch wide
            for k in range(4):
                x, y, a = cx - 12, cy - 9 + k * 6, r.uniform(-0.3, 0.3)
                for s in range(6):
                    nx, ny = x + math.cos(a) * 4.5, y + math.sin(a) * 4.5
                    if math.hypot(nx - cx, ny - cy) > 16:
                        break
                    p.line([(x, y), (nx, ny)], RED, 2)
                    if s % 2:
                        p.line([(nx, ny), (nx + 3, ny - 5 if k % 2 else ny + 5)], RED)
                    x, y, a = nx, ny, a + r.uniform(-0.4, 0.4)
        p.label(cx - 14, cy - 14, "ABCDEFG"[index])
    return p


def axes(p, x, y, w, h):
    p.line([(x, y - h), (x, y), (x + w, y)], INK)
    p.shape([(x - 2, y - h + 3), (x, y - h - 1), (x + 2, y - h + 3)], INK)
    p.shape([(x + w - 3, y - 2), (x + w + 1, y), (x + w - 3, y + 2)], INK)


def illness(items):
    p = Plate(72)
    ill = lambda x: 62 - 46 * math.exp(-((x - 84) / 24) ** 2) 
    body = lambda x: 62 - 40 / (1 + math.exp(-(x - 100) / 9))
    p.shape([(x, ill(x)) for x in range(10, 158)] + [(158, 62), (10, 62)], ROSE, 0.4, outline=None, color=RED)
    p.curve(ill, 10, 158, RED, 2)
    p.curve(body, 10, 158, GREEN, 2)
    axes(p, 10, 63, 152, 56)
    p.label(38, 48, "A")
    p.label(84, 34, "B")
    p.label(146, 14, "C")
    for x in range(10, 160, 24):
        p.line([(x, 63), (x, 66)])
    return p


def mind(items):
    p = Plate(104)
    outline = [(28, 52), (30, 36), (42, 22), (60, 13), (82, 10), (104, 14), (122, 24), (134, 40), (136, 56), (128, 66), (112, 68), (92, 68), (76, 76), (56, 74), (48, 64), (34, 62)]
    smooth = []
    for i in range(len(outline)):
        a, b, c, d = (outline[(i + k) % len(outline)] for k in (-1, 0, 1, 2))
        for t in (0, 0.25, 0.5, 0.75):
            smooth.append(tuple(0.5 * (2 * b[k] + (c[k] - a[k]) * t + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * t * t + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * t ** 3) for k in (0, 1)))
    p.shape(smooth, WASH, lambda x, y: y * 0.7, color=LIGHT)
    regions = (([(28, 52), (30, 36), (42, 22), (60, 13), (76, 10), (72, 30), (66, 46), (50, 58), (34, 62)], ROSE), ([(78, 11), (104, 14), (118, 21), (110, 40), (100, 48), (70, 44), (74, 30)], LEAF),
               ([(120, 23), (134, 40), (136, 56), (128, 66), (112, 60), (104, 50), (112, 40)], (170, 184, 190, 255)), ([(50, 60), (68, 48), (100, 51), (108, 60), (92, 67), (76, 75), (56, 73), (48, 64)], (222, 196, 130, 255)))
    for points, color in regions:
        p.shape(points, color, under, outline=MID, color=MID)
    r = random.Random(3)
    for _ in range(26):  # folds
        x, y, a = r.uniform(36, 126), r.uniform(18, 66), r.uniform(0, 6)
        points = []
        for _ in range(7):
            points.append((x, y))
            a += r.uniform(-0.9, 0.9)
            x, y = x + math.cos(a) * 3, y + math.sin(a) * 2.4
        if all(p.image.getpixel((min(W - 1, max(0, round(a))), min(p.h - 1, max(0, round(b)))))[3] > 0 for a, b in points):
            p.line(points, MID)
    p.line([*smooth, smooth[0]], INK, 1)
    p.shape([(104, 69), (128, 67), (134, 74), (126, 84), (110, 84), (100, 77)], (206, 172, 160, 255), 0.5, step=3, color=MID)
    for k in range(4):
        p.curve(lambda x, k=k: 71 + k * 3.4 + ((x - 117) / 12) ** 2 * 2, 104 + k, 130 - k, MID)
    p.shape([(88, 70), (102, 70), (104, 84), (100, 100), (92, 100), (92, 84)], WASH, right)
    for letter, x, y, to in (("A", 12, 24, (46, 34)), ("B", 96, 4, (92, 26)), ("C", 156, 34, (124, 44)), ("D", 20, 88, (68, 62)), ("E", 156, 84, (120, 76)), ("F", 70, 96, (96, 90))):
        p.label(x, y + 2 if y < 6 else y, letter, to)
    return p


def crises(items):
    p = Plate(64)
    def build(x):
        if x < 66:
            return 54 - (x - 10) / 56 * 38
        if x < 86:
            return 16 + 6 * math.sin(x * 1.3)
        return 54 - 30 * math.exp(-(x - 86) / 18) if x < 120 else 54 - max(0, x - 120) * 0.25
    p.shape([(66, 8), (86, 8), (86, 55), (66, 55)], ROSE, 0.4, outline=None, color=RED)
    p.line([(10, 16), (158, 16)], LIGHT)
    p.curve(build, 10, 158, INK, 2)
    axes(p, 10, 55, 152, 50)
    p.label(34, 24, "A")
    p.label(76, 42, "B")
    p.label(112, 28, "C")
    p.label(148, 38, "D")
    return p


def level(x, doses, half=30.0, onset=5.0):
    """What a dose leaves in the blood, x in pixels."""
    total = 0
    for at in doses:
        t = x - at
        if t > 0:
            total += (0.5 ** (t / half)) * (1 - 0.5 ** (t / onset))
    return total


def doses(items):
    p = Plate(76)
    limit = 20
    p.shape([(10, 6), (160, 6), (160, limit), (10, limit)], ROSE, 0.4, outline=None, color=RED)
    p.line([(10, limit), (160, limit)], RED)
    p.curve(lambda x: 66 - 38 * level(x, (14, 74, 134)), 10, 160, GREEN, 2)
    p.curve(lambda x: max(7, 66 - 28 * level(x, (14, 20, 26, 32))), 10, 100, RED, 2)
    axes(p, 10, 67, 152, 62)
    p.label(136, 13, "A")
    p.label(114, 44, "B")
    p.label(58, 30 - 16, "C")
    for x in (14, 74, 134):
        p.shape([(x - 2, 74), (x, 69), (x + 2, 74)], GREEN)
    return p


def bone(p, x0, x1, y, fill=(238, 230, 206, 255), ends=(True, True)):
    p.shape([(x0, y - 4), (x1, y - 4), (x1, y + 4), (x0, y + 4)], fill, under, outline=None)
    p.line([(x0, y - 4), (x1, y - 4)])
    p.line([(x0, y + 4), (x1, y + 4)])
    for x, there, way in ((x0, ends[0], -1), (x1, ends[1], 1)):
        if there:
            p.round(x + way * 2, y - 4, 5, 5, fill, outline=INK)
            p.round(x + way * 2, y + 4, 5, 5, fill, under)
            p.rect(min(x, x + way * 3), y - 3, 4, 7, fill)


def limbs(items):
    p = Plate(98)
    # Broken, and between two boards
    bone(p, 12, 34, 14, ends=(True, False))
    bone(p, 40, 62, 17, ends=(False, True))
    p.line([(34, 9), (37, 13), (33, 16), (37, 19)], RED, 1)
    p.line([(40, 12), (38, 16), (41, 18), (39, 22)], RED, 1)
    p.shape([(98, 3), (158, 3), (158, 8), (98, 8)], LIGHT, 0.4)
    bone(p, 104, 152, 17)
    p.shape([(98, 26), (158, 26), (158, 31), (98, 31)], LIGHT, 0.4)
    for x in (108, 126, 144):
        p.rect(x, 1, 5, 32, MID)
        p.d.rectangle((x, 1, x + 4, 32), outline=INK)
    # Out of joint, and back
    for ox, off in ((20, 12), (112, 0)):
        p.shape([(ox, 44), (ox + 30, 44), (ox + 27, 56), (ox + 20, 61), (ox + 10, 61), (ox + 3, 56)], WASH, under)
        p.round(ox + 15 + off * 1.4, 66 - (0 if off else 4), 8, 8, (238, 230, 206, 255), right)
        p.shape([(ox + 11 + off * 1.8, 73 - (0 if off else 4)), (ox + 19 + off * 1.8, 73 - (0 if off else 4)), (ox + 20 + off * 2, 95), (ox + 12 + off * 2, 95)], (238, 230, 206, 255), right)
        if off:
            p.line([(ox + 44, 62), (ox + 52, 56)], RED)
            p.shape([(ox + 52, 60), (ox + 54, 53), (ox + 47, 54)], RED)
    for letter, x, y in (("A", 80, 16), ("B", 163 - 1, 17), ("C", 8, 80), ("D", 154, 80)):
        p.label(x, y, letter)
    p.shape([(76, 72), (88, 72), (88, 69), (94, 74), (88, 79), (88, 76), (76, 76)], MID)
    return p


def days(items):
    p = Plate(74)
    for i, share in enumerate((0.45, 0.63, 0.82, 1, 1)):
        x, h = 18 + i * 29, 50 * share
        p.shape([(x, 60 - h), (x + 18, 60 - h), (x + 18, 60), (x, 60)], ROSE if share == 1 else WASH, right, color=RED if share == 1 else MID, step=3)
        p.text(x + 8, 65, str(i + 1))
    p.line([(12, 10), (160, 10)], RED)
    axes(p, 12, 61, 150, 56)
    return p


def organs(items):
    p = Plate(100)
    cx, low = 84, 0.75  # So that the legend fits on the same page.
    shape = lambda points, *more, **looks: p.shape([(x, y * low) for x, y in points], *more, **looks)
    torso = [(cx - 10, 2), (cx - 11, 10), (cx - 34, 16), (cx - 40, 30), (cx - 34, 60), (cx - 32, 90), (cx - 36, 128), (cx + 36, 128), (cx + 32, 90), (cx + 34, 60), (cx + 40, 30), (cx + 34, 16), (cx + 11, 10), (cx + 10, 2)]
    shape(torso, (236, 226, 200, 255), lambda x, y: max(0, abs(x - 0.5) * 2.4 - 0.75), color=LIGHT)
    for side in (-1, 1):
        shape([(cx + side * 17 + x * 0.6, 42 + y * 0.66) for x, y in lung(side)], ROSE, 0.35, color=RED, lean=side)
    shape([(cx - 3, 6), (cx + 3, 6), (cx + 3, 28), (cx - 3, 28)], WASH)
    shape([(cx + 1, 38), (cx + 8, 35), (cx + 14, 41), (cx + 11, 52), (cx + 4, 59), (cx - 3, 50), (cx - 4, 42)], RED, right, color=INK, step=3)
    shape([(cx - 28, 70), (cx - 14, 66), (cx + 8, 68), (cx + 4, 76), (cx - 10, 84), (cx - 27, 86)], (170, 100, 74, 255), under, color=INK, step=3)
    shape([(cx + 6, 70), (cx + 20, 67), (cx + 27, 76), (cx + 22, 88), (cx + 8, 91), (cx - 2, 86), (cx + 8, 82)], (222, 196, 130, 255), under, color=MID)
    for side in (-1, 1):
        shape([(cx + side * 17 + math.cos(a) * 6 * (0.7 if math.cos(a) * side < 0 else 1), 100 + math.sin(a) * 10) for a in np.linspace(0, 6.1, 16)], (184, 92, 78, 255), right, color=INK, step=3)
    for y in range(93, 124, 6):  # The spine.
        p.d.rectangle((cx - 2, round(y * low), cx + 2, round(y * low) + 3), outline=MID)
    for letter, x, y, to in (("A", 10, 30, (60, 38)), ("B", 158, 42, (cx + 8, 46)), ("C", 10, 76, (66, 76)), ("D", 158, 78, (cx + 18, 78)), ("E", 10, 104, (cx - 18, 100)), ("F", 158, 112, (cx + 2, 112))):
        p.label(x, y * low, letter, (to[0], round(to[1] * low)))
    return p


def parts(items):
    p = Plate(118)
    for i, name in enumerate(("surgical_steel", "empty_vial", "tablet_binder", "rubber_tubing", "circuit_board", "reagent")):
        x, y = 2 + i % 3 * 55, i // 3 * 58
        p.round(x + 24, y + 51, 22, 4, tone=0.5, outline=None)
        item(p, items, name, x, y)
        p.label(x + 48, y + 8, "ABCDEF"[i])
    return p


# --- The book itself ---
def frontispiece(items):
    """A heart in a wreath, for the title page."""
    p = Plate(112)
    cx, cy = 84, 58
    for a in np.linspace(0, 2 * math.pi, 73)[:-1]:  # Rays, long and short.
        r = 46 if round(a / (2 * math.pi) * 72) % 2 else 42
        p.line([(cx + math.cos(a) * 34, cy + math.sin(a) * 34), (cx + math.cos(a) * r, cy + math.sin(a) * r)], LIGHT)
    for side in (-1, 1):  # Laurel, from the stem up.
        for i in range(11):
            a = math.pi / 2 - side * (0.18 + i * 0.235)
            x, y = cx + math.cos(a) * 50, cy + math.sin(a) * 48
            along = a - side * math.pi / 2
            for way in (-0.75, 0.75):
                b = along + way
                tip = (x + math.cos(b) * 11, y + math.sin(b) * 11)
                n = (-math.sin(b) * 2.6, math.cos(b) * 2.6)
                mid = (x + math.cos(b) * 5, y + math.sin(b) * 5)
                p.shape([(x, y), (mid[0] + n[0], mid[1] + n[1]), tip, (mid[0] - n[0], mid[1] - n[1])], LEAF, 0.4, outline=GREEN, color=GREEN, step=3)
        p.line([(cx + math.cos(math.pi / 2 - side * t) * 50, cy + math.sin(math.pi / 2 - side * t) * 48) for t in np.linspace(0.05, 2.6, 30)], INK)
    # The great vessels first, the heart lies in front of them.
    for points, color in (([(cx - 11, cy - 4), (cx - 12, cy - 31), (cx - 5, cy - 31), (cx - 3, cy - 4)], BLUE), ([(cx - 2, cy - 6), (cx - 1, cy - 22), (cx + 5, cy - 29), (cx + 13, cy - 27), (cx + 17, cy - 18), (cx + 16, cy - 8), (cx + 9, cy - 8), (cx + 9, cy - 16), (cx + 6, cy - 18), (cx + 5, cy - 6)], RED)):
        p.shape(points, WASH, right, color=color, step=3)
    for x in (cx + 3, cx + 8, cx + 13):
        p.rect(x, cy - 34, 3, 8, RED)
    heart = [(cx - 14, cy - 10), (cx - 4, cy - 13), (cx + 4, cy - 9), (cx + 12, cy - 11), (cx + 20, cy - 3), (cx + 22, cy + 8), (cx + 18, cy + 19), (cx + 9, cy + 29), (cx + 1, cy + 24), (cx - 9, cy + 15), (cx - 17, cy + 5), (cx - 18, cy - 4)]
    p.shape(heart, ROSE, lambda x, y: x * 0.55 + y * 0.45, color=RED, step=4)
    for vein in ([(cx + 2, cy - 9), (cx + 3, cy + 2), (cx + 8, cy + 11), (cx + 9, cy + 26)], [(cx + 3, cy + 2), (cx - 6, cy + 6), (cx - 11, cy + 4)], [(cx + 6, cy + 8), (cx + 14, cy + 9), (cx + 18, cy + 5)], [(cx + 8, cy + 14), (cx + 1, cy + 18)]):
        p.line(vein, INK)
    return p


def seal(items):
    """Pages that will not come apart."""
    p = Plate(96)
    r = random.Random(8)
    for i in range(9):  # Lines of writing that show through.
        x = 18
        while x < 146:
            w = r.randint(5, 17)
            p.rect(x, 10 + i * 9, min(w, 148 - x), 2, (206, 190, 150, 150))
            x += w + 4
    p.shape([(78, 40), (92, 40), (98, 92), (88, 84), (82, 94)], RED, 0.6, color=INK, step=3)
    p.shape([(76, 40), (66, 88), (74, 84), (80, 93), (88, 42)], RED, 0.4, color=INK, step=4)
    edge = [(84 + math.cos(a) * (25 + 2.4 * math.sin(a * 5) + 1.2 * math.sin(a * 11)), 42 + math.sin(a) * (25 + 2.4 * math.sin(a * 5 + 1))) for a in np.linspace(0, 2 * math.pi, 40)]
    p.shape(edge, (166, 58, 44, 255), lambda x, y: (x + y) * 0.55, color=INK, step=4)
    p.round(84, 42, 18, 18, (182, 74, 56, 255), right, color=(110, 34, 26, 255), outline=(110, 34, 26, 255))
    p.rect(83, 28, 3, 28, INK)  # A rod and its snake.
    p.line([(84 + math.sin(t) * (7 - t * 0.35), 54 - t * 2) for t in np.linspace(0, 12, 60)], INK, 2)
    return p


def paper():
    """Both pages, open: yellow at the edges, darker at the spine, and somebody has spilled something."""
    w, h = 396, 207
    r = np.random.default_rng(5)
    y, x = np.mgrid[0:h, 0:w].astype(float)
    side = np.where(x < w / 2, x, w - 1 - x)
    edge = np.minimum(np.minimum(side, y), h - 1 - y)
    light = 1 - 0.13 * np.exp(-edge / 5) - 0.05 * np.exp(-edge / 22)
    spine = np.abs(x - (w - 1) / 2)
    light -= 0.32 * np.exp(-spine / 5) + 0.1 * np.exp(-spine / 20)
    light += 0.03 * np.exp(-((spine - 34) / 18) ** 2)  # The page bends towards the light before it dives.
    coarse = np.kron(r.normal(0, 1, (h // 9 + 1, w // 9 + 1)), np.ones((9, 9)))[:h, :w]
    light += r.normal(0, 0.008, (h, w)) + coarse * 0.004
    for _ in range(26):  # Foxing.
        cx, cy, size = r.uniform(0, w), r.uniform(0, h), r.uniform(1, 3.4)
        light -= 0.09 * np.exp(-((x - cx) ** 2 + (y - cy) ** 2) / size ** 2)
    ring = np.abs(np.hypot(x - 352, y - 176) - 21)
    light -= 0.045 * np.exp(-(ring / 1.3) ** 2) * (np.sin(np.arctan2(y - 176, x - 352) * 1.5 + 1) > -0.6)
    light = np.round(light * 42) / 42  # As few tones as the drawings have.
    rgb = np.array([243, 233, 208]) * light[..., None] ** np.array([0.8, 1.05, 1.5])
    return Image.fromarray(np.dstack([rgb.clip(0, 255), np.full((h, w), 255)]).astype(np.uint8))


def cover():
    """Green leather with brass corners, and the edges of all the other pages."""
    w, h = 416, 222
    r = np.random.default_rng(6)
    y, x = np.mgrid[0:h, 0:w].astype(float)
    edge = np.minimum(np.minimum(x, w - 1 - x), np.minimum(y, h - 1 - y))
    light = 0.86 + 0.14 * np.exp(-((edge - 3) / 2) ** 2) - 0.25 * np.exp(-edge / 1.2) + np.kron(r.normal(0, 0.03, (h // 2, w // 2)), np.ones((2, 2)))
    rgb = np.array([36, 98, 74]) * np.round(light * 24)[..., None] / 24
    image = Image.fromarray(np.dstack([rgb.clip(0, 255), np.full((h, w), 255)]).astype(np.uint8))
    d = ImageDraw.Draw(image)
    d.rectangle((3, 3, w - 4, h - 4), outline=(176, 134, 58, 255))
    for i in range(4):  # Leaves under the open one.
        tone = (206, 192, 154, 255) if i % 2 else (176, 160, 120, 255)
        d.rectangle((6 + i, 9 - i // 2, w - 7 - i, h - 5 - i), fill=tone)
    for cx, cy, sx, sy in ((0, 0, 1, 1), (w - 1, 0, -1, 1), (0, h - 1, 1, -1), (w - 1, h - 1, -1, -1)):
        d.polygon([(cx, cy), (cx + sx * 17, cy), (cx, cy + sy * 17)], fill=(122, 86, 30, 255))
        d.polygon([(cx + sx, cy + sy), (cx + sx * 14, cy + sy), (cx + sx, cy + sy * 14)], fill=(200, 152, 62, 255))
        d.line([(cx + sx * 2, cy + sy * 2), (cx + sx * 11, cy + sy * 2)], fill=(242, 216, 138, 255))
        d.rectangle(sorted((cx + sx * 4, cx + sx * 5)) [:1] + sorted((cy + sy * 4, cy + sy * 5))[:1] + sorted((cx + sx * 4, cx + sx * 5))[1:] + sorted((cy + sy * 4, cy + sy * 5))[1:], fill=(96, 64, 20, 255))
    for cx, cy in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
        image.putpixel((cx, cy), (0, 0, 0, 0))
    d.rectangle((w // 2 - 6, h - 5, w // 2 + 5, h - 1), fill=(22, 62, 46, 255))
    return image


INSTRUCTIONS = [start, reading, order, organs, bleeding, breath, pressure, water, temperature, wounds, illness, mind, crises, doses, parts, limbs, days, frontispiece, seal]


def engraved(folder, name):
    """An item, three times as large and in ink, on a hatched shadow."""
    p = Plate(52, 52)
    p.round(26, 47, 21, 4, tone=0.55, outline=None)
    item(p, folder, name, 2, 0)
    return p.image


def write(assets):
    """After the items, which some drawings show."""
    folder, items = assets / "textures/manual", assets / "textures/item"
    pictures = {draw.__name__: draw(items).image for draw in INSTRUCTIONS}
    pictures.update({"plate_" + name: procedure(name).image for name in CALLOUTS})
    told = json.loads((assets / "lang/en_us.json").read_text(encoding="utf8"))
    pictures.update({"item/" + each.stem: engraved(items, each.stem) for each in items.glob("*.png")
                     if any(f"manual.catastrophic.{part}.{each.stem}.text" in told for part in ("medicine", "equipment"))})
    pictures.update({"paper": paper(), "cover": cover()})
    for old in folder.rglob("*.png"):
        if old.relative_to(folder).with_suffix("").as_posix() not in pictures:
            old.unlink()
    for name, picture in pictures.items():
        to = folder / f"{name}.png"
        to.parent.mkdir(parents=True, exist_ok=True)
        picture.save(to, optimize=True)
