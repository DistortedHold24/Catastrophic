"""Instruments and work surfaces for the minigames, as pixel art: one pixel per unit of the workspace. Solid shapes are
described as distance fields, flat things (cloth, skin, panels) as height maps. Light only ever picks a step on the short
colour ramp of a material, edges are hard, and every picture ends with a handful of colours, like a block texture."""
import json
import math
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from PIL import Image

PX = 1  # Pixels per unit
W, H = 244, 190

# name: colour, how much it mirrors, how tight its highlight is
MATERIALS = {
    "steel": ((0.66, 0.71, 0.73), 0.95, 60), "dark_steel": ((0.36, 0.41, 0.43), 0.9, 40), "brass": ((0.72, 0.56, 0.30), 0.85, 40),
    "glove": ((0.42, 0.58, 0.66), 0.0, 14), "glove_cuff": ((0.36, 0.51, 0.59), 0.0, 10), "rubber": ((0.12, 0.14, 0.15), 0.0, 12),
    "plastic": ((0.80, 0.81, 0.76), 0.0, 30), "grey": ((0.30, 0.36, 0.38), 0.0, 24), "teal": ((0.22, 0.42, 0.42), 0.0, 24),
    "amber": ((0.80, 0.55, 0.22), 0.0, 30), "red": ((0.62, 0.17, 0.15), 0.0, 30), "white": ((0.93, 0.93, 0.93), 0.0, 40),
    "gauze": ((0.84, 0.80, 0.70), 0.0, 4), "wood": ((0.60, 0.42, 0.26), 0.0, 10), "skin": ((0.80, 0.60, 0.50), 0.0, 10),
    "bone": ((0.88, 0.83, 0.70), 0.0, 16), "carbon": ((0.16, 0.18, 0.20), 0.25, 30), "leather": ((0.42, 0.28, 0.19), 0.0, 10),
    "blood": ((0.52, 0.07, 0.09), 0.0, 50), "shard": ((0.52, 0.55, 0.57), 0.8, 30), "tape": ((0.88, 0.86, 0.80), 0.0, 8),
}


# --- Distance fields. Points are arrays of x, y (down) and z (towards the viewer). ---

def dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def cone(a, b, ra, rb=None):
    """A rod with round ends that may get thinner."""
    rb = ra if rb is None else rb
    ab = [b[i] - a[i] for i in range(3)]
    length = dot(ab, ab) or 1e-6

    def field(p):
        ap = [p[i] - a[i] for i in range(3)]
        t = np.clip(dot(ap, ab) / length, 0, 1)
        d = [ap[i] - ab[i] * t for i in range(3)]
        return np.sqrt(dot(d, d)) - (ra + (rb - ra) * t)
    return field


def rod(a, b, r, soft=0.3):
    """A cylinder with flat ends."""
    ab = np.subtract(b, a).astype(float)
    length = np.linalg.norm(ab)
    ab = ab / length

    def field(p):
        ap = [p[i] - a[i] for i in range(3)]
        t = dot(ap, ab)
        d = [ap[i] - ab[i] * t for i in range(3)]
        dx = np.sqrt(dot(d, d)) - r + soft
        dy = np.abs(t - length / 2) - length / 2 + soft
        return np.minimum(np.maximum(dx, dy), 0) + np.hypot(np.maximum(dx, 0), np.maximum(dy, 0)) - soft
    return field


def box(center, half, soft=0.5, angle=0.0, tilt=0.0):
    """A box turned in the picture by angle, and around its long axis by tilt."""
    ca, sa, ct, st = math.cos(angle), math.sin(angle), math.cos(tilt), math.sin(tilt)

    def field(p):
        x, y, z = (p[i] - center[i] for i in range(3))
        x, y = x * ca + y * sa, -x * sa + y * ca
        y, z = y * ct + z * st, -y * st + z * ct
        q = [np.abs(v) - h + soft for v, h in zip((x, y, z), half)]
        outside = np.sqrt(sum(np.maximum(v, 0) ** 2 for v in q))
        return outside + np.minimum(np.maximum.reduce(q), 0) - soft
    return field


def ring(center, radius, thick, flat=1.0):
    """A ring seen from above. flat below 1 makes it lower than wide."""
    def field(p):
        x, y, z = (p[i] - center[i] for i in range(3))
        return (np.hypot(np.hypot(x, y) - radius, z / flat) - thick) * min(1, flat)
    return field


def ball(center, half):
    def field(p):
        q = np.sqrt(sum(((p[i] - center[i]) / half[i]) ** 2 for i in range(3)))
        return (q - 1) * min(half)
    return field


def path(points, r, end=None):
    """A bent rod through several points."""
    end = r if end is None else end
    n = len(points) - 1
    return union(*(cone(points[i], points[i + 1], r + (end - r) * i / n, r + (end - r) * (i + 1) / n) for i in range(n)))


def union(*fields):
    return lambda p: np.minimum.reduce([f(p) for f in fields])


def blend(k, *fields):
    """A union whose joints flow into one another."""
    def field(p):
        d = fields[0](p)
        for f in fields[1:]:
            e = f(p)
            h = np.clip(0.5 + 0.5 * (e - d) / k, 0, 1)
            d = e + (d - e) * h - k * h * (1 - h)
        return d
    return field


def cut(field, *holes):
    return lambda p: np.maximum.reduce([field(p)] + [-hole(p) for hole in holes])


def bumpy(field, amount, scale):
    return lambda p: field(p) + amount * np.sin(p[0] * scale) * np.sin(p[1] * scale) * np.sin(p[2] * scale + 1)


# --- Light ---

KEY = np.array([-0.48, -0.70, 0.72])
KEY = KEY / np.linalg.norm(KEY)


def environment(ry, rz):
    """What polished metal sees: a bright ceiling, a dark horizon, a dim floor."""
    sky = np.interp(-ry, [-1, -0.45, -0.12, 0.02, 0.2, 0.55, 0.8, 1], [0.30, 0.46, 0.34, 0.16, 0.55, 1.12, 1.3, 1.0])
    return np.maximum(sky, np.clip(rz, 0, 1) ** 5 * 0.78)


STEPS = np.array([0.34, 0.54, 0.76, 1.0, 1.26])


def ramp(color, light):
    """Light as one of five shades. Shadows turn cold and highlights warm, as in hand-made pixel art."""
    step = np.digitize(light, [0.34, 0.56, 0.80, 1.06])
    tint = np.array([[0.86, 0.90, 1.14], [0.93, 0.95, 1.08], [1, 1, 1], [1, 1, 1], [1.05, 1.02, 0.94]])[step]
    return np.asarray(color) * STEPS[step][..., None] * tint


def render(parts, w, h, origin=(0, 0), depth=40, steps=80, outline=0.42, scale=PX):
    """Parts are (material, field). Returns floats, red green blue alpha, with the origin of the fields at origin."""
    gx, gy = np.meshgrid((np.arange(int(w * scale)) + 0.5) / scale - origin[0], (np.arange(int(h * scale)) + 0.5) / scale - origin[1])
    x, y = gx.ravel(), gy.ravel()
    z = np.full_like(x, depth)
    alive = np.arange(len(x))
    hit = np.zeros(len(x), bool)

    def field(q):
        return np.minimum.reduce([f(q) for _, f in parts])
    for _ in range(steps):
        d = field((x[alive], y[alive], z[alive]))
        z[alive] -= np.maximum(d, 0.02) * 0.9
        near = d < 0.03
        hit[alive[near]] = True
        alive = alive[~near & (z[alive] > -depth)]
        if not len(alive):
            break
    out = np.zeros((len(x), 4))
    index = np.flatnonzero(hit)
    if len(index):
        p = (x[index], y[index], z[index])
        e = 0.08
        n = np.stack([field(tuple(p[j] + (e if i == j else 0) for j in range(3))) - field(tuple(p[j] - (e if i == j else 0) for j in range(3))) for i in range(3)], 1)
        n /= np.linalg.norm(n, axis=1, keepdims=True) + 1e-9
        which = np.argmin(np.stack([f(p) for _, f in parts]), 0)
        color = np.array([MATERIALS[m][0] for m, _ in parts])[which]
        metal = np.array([MATERIALS[m][1] for m, _ in parts])[which][:, None]
        tight = np.array([MATERIALS[m][2] for m, _ in parts])[which]
        # How closed in a point is, and whether something stands between it and the lamp.
        closed = np.zeros(len(index))
        for reach in (0.6, 1.4, 3.0):
            closed += np.clip(reach - field(tuple(p[i] + n[:, i] * reach for i in range(3))), 0, None) / reach * 0.32
        shade = np.ones(len(index))
        for reach in (1.0, 2.2, 4.0, 7.0, 11.0):
            shade = np.minimum(shade, np.clip(field(tuple(p[i] + n[:, i] * 0.4 + KEY[i] * reach for i in range(3))) / reach * 5 + 0.35, 0.35, 1))
        lit = np.clip(n @ KEY, 0, 1) * shade
        diffuse = 0.30 + 0.16 * np.clip(-n[:, 1], 0, 1) + 0.72 * lit
        half = KEY + np.array([0, 0, 1])
        half = half / np.linalg.norm(half)
        gloss = np.clip(n @ half, 0, 1) ** tight * shade * np.interp(tight, [4, 60], [0.05, 0.75])
        mirror = environment(2 * n[:, 2] * n[:, 1], 2 * n[:, 2] ** 2 - 1)
        rough = diffuse * np.clip(1 - closed, 0.25, 1) + gloss * 0.6
        shiny = mirror * (0.55 + 0.45 * shade) * np.clip(1 - closed, 0.3, 1) + gloss * 0.4
        out[index, :3] = ramp(color, rough * (1 - metal[:, 0]) + shiny * metal[:, 0])
        out[index, 3] = 1
    out = out.reshape(int(h * scale), int(w * scale), 4)
    if outline:
        solid = np.pad(out[..., 3], 1)
        inner = np.minimum.reduce([solid[:-2, 1:-1], solid[2:, 1:-1], solid[1:-1, :-2], solid[1:-1, 2:]])
        rim = (out[..., 3] > 0) & (inner == 0)
        out[rim, :3] = out[rim, :3] * outline * np.array([0.8, 0.86, 1.0])
    return out


# --- Flat surfaces ---

def noise(w, h, cell, seed, octaves=3, stretch=(1.0, 1.0)):
    """Smooth noise between -1 and 1."""
    rng = np.random.default_rng(seed)
    total = np.zeros((h, w))
    weight = 0
    for octave in range(octaves):
        size = max(1.5, cell / 2 ** octave)
        gx, gy = np.arange(w) / size / stretch[0], np.arange(h) / size / stretch[1]
        grid = rng.uniform(-1, 1, (int(gy[-1]) + 3, int(gx[-1]) + 3))
        ix, iy = gx.astype(int), gy.astype(int)
        fx, fy = gx - ix, gy - iy
        fx, fy = fx * fx * (3 - 2 * fx), (fy * fy * (3 - 2 * fy))[:, None]
        rows = [grid[iy + k][:, ix] * (1 - fx) + grid[iy + k][:, ix + 1] * fx for k in (0, 1)]
        total += (rows[0] * (1 - fy) + rows[1] * fy) / 2 ** octave
        weight += 1 / 2 ** octave
    return total / weight


def relief(height, color, strength=1.0, gloss=0.0):
    """Lights a height map. Color is one colour or a picture."""
    dy, dx = np.gradient(height)
    n = np.stack([-dx * strength, -dy * strength, np.ones_like(height)], 2)
    n /= np.linalg.norm(n, axis=2, keepdims=True)
    lit = np.clip(n @ KEY, 0, 1)
    half = KEY + np.array([0, 0, 1])
    shine = np.clip(n @ (half / np.linalg.norm(half)), 0, 1) ** 30 * gloss
    return ramp(np.broadcast_to(np.asarray(color, float), height.shape + (3,)), 0.20 + 1.1 * lit + shine)


def canvas():
    return np.meshgrid((np.arange(W * PX) + 0.5) / PX, (np.arange(H * PX) + 0.5) / PX)


def speckle(seed, w=None, h=None, amount=0.10):
    """A few lighter and darker pixels in small groups, the grain of a block texture. Multiply a picture with it."""
    w, h = w or W * PX, h or H * PX
    rng = np.random.default_rng(seed)
    grain = rng.random((h, w))
    grain = np.maximum(grain, np.roll(grain, 1, 1) * 0.985)
    low = rng.random((h, w))
    low = np.maximum(low, np.roll(low, 1, 1) * 0.985)
    return (1 + (grain > 0.955) * amount - (low > 0.94) * amount)[..., None]


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def lamp(picture, cx, cy, inner=60, outer=190, dark=0.42):
    """The round light of an operating lamp."""
    x, y = canvas()
    near = np.round((1 - smooth(inner, outer, np.hypot(x - cx, (y - cy) * 1.15))) * 5) / 5
    warm = np.array([1.05, 1.0, 0.94])
    return picture * (dark + (1.06 - dark) * near)[..., None] * (warm * near[..., None] + np.array([0.88, 0.98, 1.05]) * (1 - near[..., None]))


def cloth(seed, color=(0.23, 0.38, 0.38), folds=1.0):
    h, w = H * PX, W * PX
    big = noise(w, h, 150, seed, 2, (1.4, 1)) * 26 * folds
    ridges = np.abs(noise(w, h, 120, seed + 1, 2, (0.6, 2.4)))
    x, y = np.meshgrid(np.arange(w), np.arange(h))
    # The weave: threads that show every fourth pixel.
    weave = 1 - 0.07 * ((x + 2 * (y // 2 % 2)) % 4 == 0) * (y % 2 == 0)
    return relief(big - np.minimum(ridges, 0.25) * 34 * folds, color, 0.75) * weave[..., None]


def skin(seed, tone=(0.80, 0.60, 0.50)):
    h, w = H * PX, W * PX
    pores = noise(w, h, 90, seed + 1, 2) * 9
    creases = np.minimum(np.abs(noise(w, h, 26, seed + 2, 2, (1.8, 0.8))), 0.08) * 4
    patch = noise(w, h, 60, seed + 3, 3)[..., None]
    color = np.asarray(tone) + patch * np.array([0.03, -0.025, -0.02])
    return relief(pores + creases, color, 0.55, 0.05) * speckle(seed + 4, amount=0.08)


def metal(seed, color=(0.34, 0.39, 0.41), brushed=1.0):
    h, w = H * PX, W * PX
    return relief(noise(w, h, 6, seed, 2, (14, 0.4)) * 0.3 * brushed, color, 0.6, 0.12)


def paste(under, sprite, x, y, shadow=0.5, drop=(1.5, 2.5), soft=3):
    """Puts a rendered sprite on a picture, corner at x, y, with the shadow it throws."""
    px, py = int(round(x * PX)), int(round(y * PX))
    h, w = sprite.shape[:2]
    full = np.zeros(under.shape[:2] + (4,))
    x0, y0, x1, y1 = max(px, 0), max(py, 0), min(px + w, full.shape[1]), min(py + h, full.shape[0])
    if x1 <= x0 or y1 <= y0:
        return under
    full[y0:y1, x0:x1] = sprite[y0 - py:y1 - py, x0 - px:x1 - px]
    if shadow:
        dark = blur(np.roll(full[..., 3], (int(drop[1] * PX), int(drop[0] * PX)), (0, 1)), int(soft * PX)) * shadow
        under = under * (1 - dark)[..., None]
    a = full[..., 3:]
    return under * (1 - a) + full[..., :3] * a


def blur(picture, r):
    if r < 1:
        return picture
    kernel = np.hanning(2 * r + 3)[1:-1]
    kernel /= kernel.sum()
    for axis in (0, 1):
        picture = np.apply_along_axis(lambda v: np.convolve(np.pad(v, r, "edge"), kernel, "valid"), axis, picture)
    return picture


def panel(x0, y0, x1, y1, r=3.0):
    """Distance from a rounded rectangle on the canvas, negative inside."""
    x, y = canvas()
    dx, dy = np.abs(x - (x0 + x1) / 2) - (x1 - x0) / 2 + r, np.abs(y - (y0 + y1) / 2) - (y1 - y0) / 2 + r
    return np.hypot(np.maximum(dx, 0), np.maximum(dy, 0)) + np.minimum(np.maximum(dx, dy), 0) - r


def disc(cx, cy, rx, ry=None):
    x, y = canvas()
    ry = rx if ry is None else ry
    return (np.hypot((x - cx) / rx, (y - cy) / ry) - 1) * min(rx, ry)


def over(under, color, mask):
    """Paints a colour or picture where the mask is 1."""
    return under * (1 - mask[..., None]) + np.asarray(color) * mask[..., None]


def bevel(d, width=1.5, height=3.0):
    """Turns a distance into a raised plateau with sloping edges."""
    return smooth(0, width, -d) * height


# --- Instruments. The point that works is the origin. ---

def along(length, angle, z=0.0):
    return (math.cos(angle) * length, math.sin(angle) * length, z)


def turned(point, angle, base=(0, 0)):
    x, y, z = point
    return (base[0] + x * math.cos(angle) - y * math.sin(angle), base[1] + x * math.sin(angle) + y * math.cos(angle), z)


def scissor_handles(angle, start, end, spread, loop, r=1.5, base=(0, 0)):
    """Two crossed shanks that end in finger rings."""
    fields = []
    for side in (-1, 1):
        a, b, c = (turned(p, angle, base) for p in ((start, 0, side * 0.7), (start + (end - start) * 0.4, side * spread * 0.45, side * 0.7), (end, side * spread, side * 0.4)))
        fields += [path([a, b, c], r, r * 0.9), ring(turned((end + loop, side * (spread + 0.6), 0), angle, base), loop, 1.25)]
    return union(*fields)


def needle_holder():
    a, b = 0.86, (13.5, -5)
    jaws = union(path([turned((0, 1.0, 0), a, b), turned((16, 1.5, 0), a, b)], 1.2, 2.1), path([turned((0, -1.0, 0), a, b), turned((16, -1.5, 0), a, b)], 1.2, 2.1))
    arc = [(8 - 8 * math.cos(t), -8 * math.sin(t), 1.0) for t in np.linspace(0, 2.75, 14)]
    return [("steel", union(jaws, scissor_handles(a, 16, 50, 6.4, 5.4, 1.9, b))), ("brass", ball(turned((16, 0, 2), a, b), (2.4, 2.4, 1.5))),
            ("steel", path(arc, 0.35, 1.0))], 72, 70, (5, 16)


def forceps(open_by):
    a = -1.12
    arms = []
    for side in (-1, 1):
        arms.append(path([turned((0, side * open_by, 0), a), turned((22, side * (open_by * 0.6 + 1.6), 0.4), a), turned((62, side * 3.0, 0.6), a), turned((92, side * 0.8, 0), a)], 0.9, 2.5))
    grips = [box(turned((60 + i * 3, side * 3.1, 1.6), a), (0.5, 2.0, 0.8), 0.2, a) for i in range(5) for side in (-1, 1)]
    return [("steel", union(*arms)), ("dark_steel", union(*grips))], 54, 96, (8, 88)


def hemostat():
    a = 0.95
    jaws = union(path([turned((0, 0.7, 0), a), turned((17, 1.0, 0), a)], 0.9, 1.9), path([turned((0, -0.7, 0), a), turned((17, -1.0, 0), a)], 0.9, 1.9))
    return [("steel", union(jaws, scissor_handles(a, 17, 48, 5.8, 4.8, 1.7))), ("dark_steel", ball(turned((17, 0, 1.4), a), (1.8, 1.8, 1.2)))], 52, 60, (6, 6)


def clamp():
    a = 0.6
    body = union(box(turned((0, -1.5, 0), a), (9, 1.0, 1.2), 0.5, a), box(turned((0, 1.5, 0), a), (9, 1.0, 1.2), 0.5, a))
    teeth = union(*(box(turned((-7 + i * 2, 0, 1), a), (0.4, 1.2, 0.9), 0.2, a) for i in range(5)))
    return [("steel", body), ("dark_steel", teeth), ("brass", union(ring(turned((12, 0, 0), a), 3.4, 1.0), rod(turned((7.5, 0, -1.5), a), turned((7.5, 0, 2.2), a), 1.7)))], 32, 28, (13, 11)


def suction():
    a = 1.0
    tube = path([(0, 0, 0), turned((14, 0, 1), a), turned((26, -2, 2), a), turned((60, -2, 2), a)], 2.0, 2.4)
    return [("steel", cut(tube, ball((0, 0, 1.5), (1.3, 1.3, 3)))), ("grey", cone(turned((52, -2, 2), a), turned((90, -2, 2), a), 4.2, 4.6)),
            ("dark_steel", union(*(ball(turned((3.5 + i * 3, 0, 2.2), a), (0.7, 0.7, 0.7)) for i in range(3))))], 60, 82, (6, 6)


def saw():
    blade = box((0, -10.5, 0), (118, 9, 0.5), 0.2)
    spine = box((0, -21, 0), (118, 2.2, 2.0), 0.7)
    grip = blend(2, path([(120, -18, 0), (132, -26, 0), (146, -20, 0), (150, -6, 0), (140, 4, 0), (126, 0, 0), (120, -10, 0)], 4.4), box((118, -13, 0), (5, 8, 2.4), 1))
    rivets = union(*(ball((114 + i * 5, -16 + i * 5, 2.4), (1.2, 1.2, 1)) for i in range(2)))
    teeth = union(*(box((-117 + i * 3.4, -1.2, 0), (1.9, 1.9, 0.45), 0.1, 0.45) for i in range(69)))  # Raked: they bite to the left.
    return [("steel", union(blade, teeth)), ("dark_steel", union(spine, rivets)), ("leather", grip)], 276, 42, (119, 34)


def burr():
    blades = []
    for i in range(10):
        a = i * math.tau / 10
        blades.append(path([(math.cos(a) * 6, math.sin(a) * 6, 5), (math.cos(a + 0.35) * 13, math.sin(a + 0.35) * 13, 3.4), (math.cos(a + 0.5) * 19.5, math.sin(a + 0.5) * 19.5, 0)], 1.5, 1.1))
    return [("dark_steel", ball((0, 0, 0), (19, 19, 3.6))), ("steel", union(*blades, ring((0, 0, 0), 19.5, 1.2), ball((0, 0, 5), (7.5, 7.5, 3.4)))),
            ("brass", ball((0, 0, 8), (3, 3, 1.4)))], 46, 46, (23, 23)


def retractor():
    return [("steel", union(box((0, 3, 1), (6, 1.4, 3.2), 0.8), box((0, -20, 0), (3.2, 24, 1.0), 0.6), *(path([(x, 0, 1), (x, 5, 2), (x, 7, -1)], 0.9, 0.5) for x in (-4.5, 0, 4.5))))], 16, 54, (8, 44)


def roll():
    layers = [ring((0, 0, 7.4), r, 0.42) for r in np.arange(2.8, 9.6, 1.5)]
    return [("gauze", cut(rod((0, 0, -6), (0, 0, 8), 10.4, 0.8), rod((0, 0, 4), (0, 0, 20), 2.2))), ("tape", union(*layers))], 24, 24, (12, 12)


def wrench():
    a = 0.75
    head = cut(ball((0, 0, 0), (11, 11, 3.2)), box(turned((-7, 0, 0), a), (9, 5.2, 9), 0.6, a))
    grip = box(turned((38, 0, 0), a), (20, 3.6, 2.8), 1.6, a)
    bands = union(*(box(turned((22 + i * 5, 0, 0), a), (0.7, 4.0, 3.2), 0.4, a) for i in range(8)))
    return [("steel", union(head, box(turned((16, 0, 0), a), (12, 3.0, 2.2), 1, a))), ("rubber", grip), ("grey", bands)], 58, 58, (13, 13)


def shard():
    return [("shard", union(box((-1, 0, 0), (6, 3.4, 2.4), 0.2, 0.5, 0.4), box((3, 2, 0), (4.5, 2.2, 2.0), 0.2, -0.5, 0.3), box((-3, 2, 1), (3.5, 2.4, 1.6), 0.2, 1.1, -0.4)))], 20, 16, (10, 8)


def knob():
    """Seen from above, its mark pointing up."""
    grip = [rod((math.sin(i * math.tau / 20) * 15.4, math.cos(i * math.tau / 20) * 15.4, -3), (math.sin(i * math.tau / 20) * 14.6, math.cos(i * math.tau / 20) * 14.6, 5), 1.0) for i in range(20)]
    body = blend(1, rod((0, 0, -4), (0, 0, 5), 15, 1.2), rod((0, 0, 3), (0, 0, 7.6), 11, 1.4))
    return [("grey", union(cut(body, box((0, -9, 8.4), (1.0, 6.5, 1.6), 0.3)), *grip)), ("tape", box((0, -9.4, 6.6), (0.9, 5.6, 0.5), 0.2))], 38, 38, (19, 19)


def valve():
    spokes = union(*(cone((0, 0, 2), (math.sin(i * math.tau / 5) * 15, -math.cos(i * math.tau / 5) * 15, 1), 2.4, 1.8) for i in range(5)))
    bumps = union(*(ball((math.sin((i + 0.5) * math.tau / 10) * 16.4, math.cos((i + 0.5) * math.tau / 10) * 16.4, 0), (3.2, 3.2, 3)) for i in range(10)))
    return [("red", union(ring((0, 0, 0), 15.5, 2.8), spokes, bumps)), ("brass", ball((0, 0, 3), (5, 5, 4))), ("tape", ball((0, -15.5, 2.8), (1.5, 2.4, 1)))], 42, 42, (21, 21)


def screw():
    return [("steel", cut(ball((0, 0, 0), (9.5, 9.5, 4.2)), box((0, 0, 4), (7.5, 1.3, 2.2), 0.2), box((0, 0, 4), (1.3, 7.5, 2.2), 0.2))), ("dark_steel", ring((0, 0, -1), 10.2, 1.6))], 26, 26, (13, 13)


def coupling(radius, material):
    notch = box((0, -radius, 4), (2.6, 5, 3.4), 0.4)
    grooves = [rod((math.sin(a) * (radius + 6), math.cos(a) * (radius + 6), -4), (math.sin(a) * (radius + 6), math.cos(a) * (radius + 6), 5), 0.8) for a in np.arange(0, math.tau, math.tau / (radius * 1.6 // 1))]
    body = cut(rod((0, 0, -3), (0, 0, 4), radius + 6.6, 1.0), rod((0, 0, -20), (0, 0, 20), radius - 6.6, 0.4), notch, *grooves)
    marks = [ball((math.sin(i * math.tau / 8) * radius, -math.cos(i * math.tau / 8) * radius, 4), (0.9, 0.9, 0.7)) for i in range(1, 8)]
    size = 2 * radius + 18
    return [(material, body), ("tape", box((0, -radius, 1.6), (1.6, 4.4, 0.8), 0.3)), ("dark_steel", union(*marks))], size, size, (size / 2, size / 2)


def limb_part(which):
    if which == "socket":
        return [("carbon", cut(blend(3, cone((0, -26, 0), (0, 0, 0), 15, 9.5)), rod((0, -60, 0), (0, -27, 0), 18))), ("teal", ring((0, 0, 0), 0.1, 0.1)),
                ("leather", union(box((0, -20, 13), (17, 1.8, 3), 1), box((0, -9, 11), (13, 1.6, 3), 1))), ("steel", union(rod((0, 6, 0), (0, 14, 0), 5.5), box((0, -20, 16.4), (3, 2.6, 1), 0.5)))], 40, 58, (20, 38)
    if which == "pylon":
        return [("steel", rod((0, 0, 0), (0, 40, 0), 3.8)), ("dark_steel", union(rod((0, 0, 0), (0, 5, 0), 5.8), rod((0, 35, 0), (0, 41, 0), 5.8))), ("brass", union(ball((0, 2.5, 5.8), (1.2, 1.2, 0.8)), ball((0, 38, 5.8), (1.2, 1.2, 0.8))))], 16, 46, (8, 2)
    if which == "grip":
        fingers = union(*(path([(x, 10, 1), (x * 1.25, 20, 3), (x * 1.1, 27, 6)], 1.9, 1.5) for x in (-6, -2, 2, 6)))
        return [("carbon", blend(2, box((0, 7, 0), (8, 6, 3.5), 2), cone((0, 0, 0), (0, 5, 0), 5, 5))), ("dark_steel", union(fingers, path([(8, 6, 2), (13, 11, 4), (12, 17, 6)], 2.0, 1.6))),
                ("steel", rod((0, -5, 0), (0, 1, 0), 5.2))], 34, 38, (17, 6)
    return [("carbon", blend(4, cone((0, 0, 0), (0, 8, 0), 5, 5), cone((-5, 11, 0), (22, 13.5, 0), 4.5, 3))), ("rubber", box((8, 16.4, 0), (18, 1.6, 6), 1)), ("steel", rod((0, -5, 0), (0, 1, 0), 5.2))], 46, 26, (15, 6)


def probe():
    a = 0.85
    return [("white", blend(3, box(turned((3, 0, 0), a), (3.4, 9, 4), 2, a), cone(turned((8, 0, 0), a), turned((40, 0, 0), a), 6.2, 4.8))), ("rubber", union(box(turned((-0.6, 0, 0), a), (1.2, 8.2, 3.4), 0.8, a),
            path([turned((40, 0, 0), a), turned((52, 1, 0), a), turned((70, -4, 0), a)], 2.6, 1.8))), ("teal", box(turned((22, 0, 5), a), (6, 1.4, 1.4), 0.6, a))], 66, 70, (9, 9)


def bag():
    body = blend(3, box((0, 28, 0), (19, 24, 4.5), 4), box((0, 5, 0), (12, 4, 2), 1.6))
    return [("plastic", cut(body, rod((0, 4, -9), (0, 4, 9), 2.2)))], 44, 62, (22, 2)


def drip():
    return [("plastic", union(rod((0, 0, 0), (0, 4, 0), 4.6), rod((0, 20, 0), (0, 25, 0), 4.2, 1.2))), ("steel", rod((0, -5, 0), (0, 0, 0), 1.2))], 14, 34, (7, 6)


def roller():
    return [("white", cut(box((0, 0, 0), (8, 34, 4), 2), box((0, 0, 5), (3.2, 28, 4), 1)))], 20, 72, (10, 36)


def wheel():
    ridges = union(*(box((0, -5 + i * 2, 4.6), (4.8, 0.4, 0.8), 0.2) for i in range(6)))
    return [("teal", union(rod((-4.6, 0, 0), (4.6, 0, 0), 6), ridges))], 14, 16, (7, 8)


def buckle():
    return [("dark_steel", cut(box((0, 0, 0), (7.5, 6, 1.8), 1), box((-2.6, 0, 0), (1.6, 3.6, 9), 0.5), box((2.6, 0, 0), (1.6, 3.6, 9), 0.5))), ("steel", box((0, 0, 1.2), (0.9, 5, 0.9), 0.4))], 18, 16, (9, 8)


def scissors():
    a = 0.4
    blades = union(*(path([turned((0, s * 2.4, s * 0.4), a), turned((20, -s * 0.4, s * 0.4), a)], 0.7, 2.1) for s in (-1, 1)))
    return [("steel", union(blades, scissor_handles(a, 20, 40, 6, 5, 1.5))), ("brass", ball(turned((20, 0, 1.4), a), (2, 2, 1.2)))], 62, 46, (6, 8)


def swab():
    return [("wood", cone((0, 0, 0), (30, 17, 0), 0.8)), ("gauze", bumpy(ball((-1, -0.6, 0), (4.4, 3.4, 3)), 0.25, 2.4))], 42, 30, (7, 7)


def paddle():
    return [("grey", blend(2, box((0, 0, 0), (16, 11, 3), 3), box((0, -13, 3), (7, 9, 4), 3))), ("steel", box((0, 1, 3.4), (12, 7.4, 0.7), 0.6)), ("amber", ball((0, -18, 7.4), (2.6, 2.6, 1.2)))], 40, 42, (20, 26)


SPRITES = {
    "needle_holder": needle_holder,
    "forceps_open": lambda: forceps(4.5), "forceps_closed": lambda: forceps(1.2), "hemostat": hemostat, "clamp": clamp, "suction": suction,
    "saw": saw, "burr": burr, "retractor": retractor, "roll": roll,
    "wrench": wrench, "shard": shard, "knob": knob, "valve": valve, "screw": screw,
    "ring_0": lambda: coupling(22, "brass"), "ring_1": lambda: coupling(39, "steel"), "ring_2": lambda: coupling(56, "dark_steel"),
    "socket": lambda: limb_part("socket"), "pylon": lambda: limb_part("pylon"), "foot": lambda: limb_part("foot"), "grip": lambda: limb_part("grip"),
    "probe": probe, "bag": bag, "drip": drip, "roller": roller, "wheel": wheel, "buckle": buckle, "scissors": scissors, "swab": swab, "paddle": paddle,
}


def picture(rgba, colors=28):
    """Hard edges and few colours. A colour is chosen per picture, never mixed from a pattern of others."""
    alpha = rgba[..., 3] >= 0.5
    flat = (np.clip(rgba[..., :3], 0, 1) ** 0.94 * 255 + 0.5).astype(np.uint8)
    flat[~alpha] = flat[alpha][0] if alpha.any() else 0
    few = np.asarray(Image.fromarray(flat, "RGB").quantize(colors, Image.Quantize.MAXCOVERAGE, dither=Image.Dither.NONE).convert("RGB"))
    return Image.fromarray(np.dstack([few * alpha[..., None], alpha * np.uint8(255)]).astype(np.uint8), "RGBA")


def sprite(name):
    parts, w, h, pivot = SPRITES[name]()
    return render(parts, w, h, pivot), (w, h) + tuple(pivot)


def job(name):
    if name in SPRITES:
        image, size = sprite(name)
        return name, picture(image), size
    import scene_art
    return name, *scene_art.make(name)


def write(assets):
    import scene_art
    folder = assets / "textures/cmi"
    folder.mkdir(parents=True, exist_ok=True)
    sizes = {}
    with ProcessPoolExecutor(6) as pool:
        for name, image, size in pool.map(job, list(SPRITES) + list(scene_art.SCENES)):
            image.save(folder / f"{name}.png", optimize=True)
            sizes[name] = [round(v, 3) for v in size]
    (folder / "sprites.json").write_text(json.dumps(sizes, indent=1) + "\n", encoding="utf8", newline="\n")
    return len(sizes)
