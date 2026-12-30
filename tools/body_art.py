"""Paints the anatomy: textures in the layout of a Minecraft skin, at twice its resolution, so that muscles, bones,
wounds and dressings fit any player model. Called by gen_assets.py."""
import math
import random

from PIL import Image

S = 2  # texture pixels per model unit
# box: u, v, width, height, depth, in skin units
BOXES = {
    "head": (0, 0, 8, 8, 8), "body": (16, 16, 8, 12, 4), "right_arm": (40, 16, 4, 12, 4), "left_arm": (32, 48, 4, 12, 4),
    "right_leg": (0, 16, 4, 12, 4), "left_leg": (16, 48, 4, 12, 4),
}


def faces(box):
    u, v, w, h, d = BOXES[box]
    return {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
        "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h),
    }


class Noise:
    """Smooth value noise, 0 to 1."""

    def __init__(self, seed):
        self.random = random.Random(seed)
        self.grid = {}

    def corner(self, x, y):
        return self.grid.setdefault((x, y), self.random.random())

    def at(self, x, y, size):
        x, y = x / size, y / size
        ix, iy = math.floor(x), math.floor(y)
        fx, fy = x - ix, y - iy
        fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
        top = self.corner(ix, iy) * (1 - fx) + self.corner(ix + 1, iy) * fx
        bottom = self.corner(ix, iy + 1) * (1 - fx) + self.corner(ix + 1, iy + 1) * fx
        return top * (1 - fy) + bottom * fy

    def rough(self, x, y, size):
        return self.at(x, y, size) * 0.6 + self.at(x + 91, y + 37, size / 2) * 0.28 + self.at(x + 7, y + 71, size / 4) * 0.12


def clamp(color):
    return tuple(max(0, min(255, int(c))) for c in color)


def mix(a, b, t):
    return tuple(x + (y - x) * t for x, y in zip(a, b))


def paint(function):
    """function(box, face, x, y, w, h) gives a colour or None for every pixel of every face."""
    image = Image.new("RGBA", (64 * S, 64 * S))
    for box in BOXES:
        for face, (u, v, w, h) in faces(box).items():
            for y in range(h * S):
                for x in range(w * S):
                    color = function(box, face, x, y, w * S, h * S)
                    if color:
                        image.putpixel((u * S + x, v * S + y), clamp(color if len(color) == 4 else color + (255,)))
    return image


# --- Muscle ---
def muscle():
    noise = Noise(4)

    def pixel(box, face, x, y, w, h):
        fibre = noise.at(x * 7 + (31 if face == "back" else 0), y * 0.9, 3)
        base = mix((112, 28, 30), (188, 74, 62), fibre * 0.8 + noise.at(x, y, 9) * 0.2)
        tendon = (222, 200, 178)
        if box == "head":
            if face == "front":
                eye = math.hypot((abs(x - 7.5) - 3.5) / 2.2, (y - 7.5) / 1.6)
                if eye < 0.55:
                    return (28, 20, 22)
                if eye < 1.05:
                    return (236, 230, 220)
                if 11 <= y <= 13 and 3 < x < 12:
                    return (236, 228, 206) if (x % 2 or y != 12) else (150, 110, 96)
                if 8 <= y <= 10 and 7 <= x <= 8:
                    return (92, 26, 28)
            if y < 3 and face not in ("top", "bottom"):
                return mix(base, tendon, 0.45)
            return base
        if box == "body":
            cx = abs(x - (w - 1) / 2)
            if face == "front":
                if cx < 1:
                    return mix(base, tendon, 0.7 if y > 3 else 0.4)
                if y == 9 or (y == 0 and cx > 2):
                    return mix(base, (70, 14, 18), 0.7)
                if y > 11 and cx < 5 and (y - 12) % 4 == 3:
                    return mix(base, tendon, 0.6)
                if y > 10 and 5 <= cx < 6:
                    return mix(base, (70, 14, 18), 0.6)
            elif face == "back" and cx < 1:
                return mix(base, tendon, 0.75)
            elif face == "back" and abs((y - 2) - cx * 0.9) < 0.8:
                return mix(base, (70, 14, 18), 0.6)
            return base
        joint = 11 if "arm" in box else 10
        if abs(y - joint) < 1.2 or y > h - 3:
            return mix(base, tendon, 0.65)
        if face in ("front", "back") and x == w // 2:
            return mix(base, (70, 14, 18), 0.45)
        return base
    return paint(pixel)


# --- Wounds: three levels each ---
def wound(kind, level, seed):
    noise = Noise(seed)
    chance = random.Random(seed * 31 + level)
    marks = {}
    for box in BOXES:
        for face, (u, v, w, h) in faces(box).items():
            if face in ("top", "bottom"):
                continue
            for section in range(0, h * S, 8):
                for _ in range({1: 1, 2: 1, 3: 2}[level] if kind == "blood" else {1: 1, 2: 2, 3: 4}[level]):
                    marks.setdefault((box, face), []).append(
                        (chance.uniform(0, w * S), section + chance.uniform(0, 8), chance.uniform(-0.9, 0.9), chance.uniform(2, 3.5 + level)))

    def cuts(box, face, x, y, w, h):
        best = 9
        for mx, my, slope, length in marks.get((box, face), []):
            dx = x - mx
            if abs(dx) <= length:
                best = min(best, abs(y - my - dx * slope) + max(0, abs(dx) - length * 0.6) * 0.5)
        if best < 0.6:
            return (74, 6, 12, 255)
        if best < 1.3:
            return (164, 28, 30, 235)
        if best < 2.1 and noise.at(x, y, 2) > 0.45:
            return (142, 30, 32, 130)
        return None

    def blood(box, face, x, y, w, h):
        for i, (mx, my, _, length) in enumerate(marks.get((box, face), [])):
            width = 1 + (i + level) % 2
            if 0 <= x - int(mx) < width and my <= y <= my + length * 2.4:
                return (150 - (y - my) * 5, 12, 18, 240)
            if math.hypot(x - mx, (y - my) * 1.3) < 1.2 + level * 0.7:
                return (128, 10, 16, 235)
        return None

    def blotch(palette, size, cover):
        def pixel(box, face, x, y, w, h):
            value = noise.rough(x + hash_of(box, face), y + 13 * len(face), size)
            edge = 1 - cover[level - 1]
            if value < edge:
                return None
            depth = min(0.999, (value - edge) / 0.3)
            speck = noise.at(x + 300, y, 1.6)
            index = min(len(palette) - 1, int(depth * len(palette) + (speck - 0.5) * 0.9))
            return palette[max(0, index)]
        return pixel

    if kind == "cuts":
        return paint(cuts)
    if kind == "blood":
        return paint(blood)
    if kind == "bruise":
        return paint(blotch([(150, 132, 60, 70), (122, 62, 92, 130), (92, 34, 84, 165), (58, 20, 62, 195)], 8, (0.46, 0.58, 0.72)))
    if kind == "burn":
        return paint(blotch([(206, 84, 60, 150), (188, 48, 38, 215), (232, 150, 104, 235), (120, 26, 24, 245), (42, 26, 24, 255), (20, 16, 16, 255)], 6, (0.48, 0.66, 0.9)))
    if kind == "infection":
        return paint(blotch([(176, 60, 50, 110), (190, 92, 58, 160), (176, 168, 74, 215), (126, 138, 48, 235), (208, 206, 122, 245)], 5, (0.42, 0.54, 0.7)))
    return paint(blotch([(70, 40, 66, 170), (46, 30, 48, 225), (26, 20, 30, 250), (12, 12, 16, 255)], 7, (0.45, 0.62, 0.92)))


def hash_of(*parts):
    return sum((i + 1) * 37 * ord(c) for i, c in enumerate("".join(parts))) % 997


def bandage():
    noise = Noise(21)

    def pixel(box, face, x, y, w, h):
        if face in ("top", "bottom"):
            return (206, 198, 178, 255)
        shift = {"front": 0, "left": 3, "back": 6, "right": 9}[face]
        band = (y + (x + shift) * 0.4) % 5
        tone = 1.0 if band > 1 else 0.72 if band < 0.6 else 0.86
        weave = 0.96 if (x + y) % 2 else 1.02
        tone *= weave * (0.95 + noise.at(x, y, 4) * 0.08)
        return (230 * tone, 224 * tone, 204 * tone, 255)
    return paint(pixel)


# --- Tiles ---
def tile(size, function):
    image = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            image.putpixel((x, y), clamp(function(x, y) + (255,)))
    return image


def seamless(noise, x, y, size, scale):
    """Blends the noise with itself across the border so the tile repeats without a seam."""
    fx, fy = x / size, y / size
    a, b = noise.rough(x, y, scale), noise.rough(x - size, y, scale)
    c, d = noise.rough(x, y - size, scale), noise.rough(x - size, y - size, scale)
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def tiles():
    n = Noise(33)

    def flesh(x, y):
        value = seamless(n, x, y, 64, 14)
        fibre = seamless(n, x * 1.0, y * 4 % 64, 64, 9)
        return mix(mix((86, 18, 24), (150, 48, 46), value), (186, 82, 70), max(0, fibre - 0.62) * 1.6)

    def skin(x, y):
        value = seamless(n, x, y, 64, 12)
        pore = 0.93 if n.at(x + 500, y, 1.1) > 0.86 else 1
        shade = (212 + value * 38) * pore
        return (shade, shade, shade)

    def bone(x, y):
        value = seamless(n, x, y, 64, 16)
        crack = 0.86 if abs(seamless(n, x, y, 64, 22) - 0.5) < 0.012 else 1
        return tuple(c * (0.88 + value * 0.2) * crack for c in (232, 222, 196))
    return {"flesh": tile(64, flesh), "skin": tile(64, skin), "bone": tile(64, bone)}


def strip(size, functions):
    image = Image.new("RGBA", (size * len(functions), size))
    for i, function in enumerate(functions):
        for y in range(size):
            for x in range(size):
                image.putpixel((i * size + x, y), clamp(function(x, y) + (255,)))
    return image


def materials():
    """cross-section, wood, strap, buckle, steel"""
    n = Noise(41)

    def section(x, y):
        r = max(abs(x - 7.5), abs(y - 7.5))
        if r < 2:
            return (120, 40, 44)
        if r < 4:
            return (234, 224, 198)
        if r > 6.6:
            return (196, 132, 110)
        return mix((116, 24, 28), (172, 52, 50), n.at(x, y, 2.5))

    def wood(x, y):
        return mix((126, 88, 48), (176, 132, 80), n.at(x * 5, y * 0.8, 4))

    def strap(x, y):
        return mix((44, 50, 42), (70, 78, 62), 0.3 + 0.7 * ((x + y) % 2) * n.at(x, y, 3))

    def buckle(x, y):
        return mix((196, 100, 34), (236, 146, 62), n.at(x, y, 5))

    def steel(x, y):
        seam = 0.6 if x in (0, 15) or y % 8 == 0 else 1
        return tuple(c * seam for c in mix((104, 116, 122), (176, 188, 192), n.at(x * 0.5, y * 3, 5)))
    return strip(16, [section, wood, strap, buckle, steel])


def write(assets):
    body = assets / "textures/body"
    body.mkdir(parents=True, exist_ok=True)
    muscle().save(body / "muscle.png")
    bandage().save(body / "bandage.png")
    for i, kind in enumerate(("bruise", "cuts", "blood", "burn", "infection", "necrosis")):
        for level in (1, 2, 3):
            wound(kind, level, 100 + i * 7).save(body / f"{kind}_{level}.png")
    materials().save(body / "materials.png")
    for name, image in tiles().items():
        image.save(assets / f"textures/gui/tile_{name}.png")
