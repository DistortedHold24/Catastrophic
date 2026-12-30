"""The place each minigame happens in: one picture per workspace, and the larger flat pieces that lie in it."""
import math
from functools import partial

import numpy as np

from prop_art import H, PX, W, box, canvas, cone, cut, disc, noise, over, panel, paste, picture, render, rod, smooth, sprite, union

SCREW_COLOR = (0.55, 0.58, 0.59)
OUTLINE = 0.38


def opaque(rgb):
    return np.dstack([rgb, np.ones(rgb.shape[:2])])


def inside(d, soft=0.0):
    """A mask with a hard edge, unless asked for a soft one."""
    return 1 - smooth(-soft, soft, d) if soft else (d < 0).astype(float)


# --- Materials: one 16x16 tile each, repeated over the workspace like blocks in a wall. ---

def tiled(tile):
    h, w = tile.shape[:2]
    return np.tile(tile, (H // h + 1, W // w + 1, 1))[:H, :W]


def tones(color, steps):
    """A tile of steps from -2 to 2 around a colour. Dark steps turn cold, light ones warm."""
    shift = np.array([(0.66, 0.68, 0.76), (0.84, 0.85, 0.89), (1, 1, 1), (1.12, 1.11, 1.08), (1.26, 1.23, 1.16)])
    return np.asarray(color) * shift[np.clip(steps, -2, 2) + 2]


def scatter(seed, runs, tall=False, size=16):
    """Steps in short runs, the way a hand sets them: runs are (step, how many, length)."""
    rng = np.random.default_rng(seed)
    grid = np.zeros((size, size), int)
    for step, count, length in runs:
        for _ in range(count):
            x, y = rng.integers(0, size, 2)
            for k in range(rng.integers(max(1, length - 1), length + 1)):
                if tall:
                    grid[(y + k) % size, x] = step
                else:
                    grid[y, (x + k) % size] = step
    return grid


def wool(seed, color=(0.24, 0.42, 0.40)):
    """Cloth: a coarse weave of short threads."""
    y, x = np.mgrid[0:16, 0:16]
    weave = np.where((x + y * 2) % 8 < 2, 1, np.where((x + y * 2) % 8 == 5, -1, 0))
    loose = scatter(seed, [(1, 7, 2), (-1, 9, 3)])
    return tiled(tones(color, np.where(loose != 0, loose, weave)))


def hide(seed, color=(0.86, 0.65, 0.53)):
    """Skin: nearly flat, with a few warm and pale flecks."""
    tile = tones(color, scatter(seed, [(1, 5, 3)]))
    flecks = scatter(seed + 1, [(1, 9, 2)])
    return tiled(np.where(flecks[..., None] > 0, np.asarray(color) * np.array([0.96, 0.90, 0.88]), tile))


def meat(seed, color=(0.62, 0.20, 0.19), tall=False):
    """Muscle: long fibres."""
    return tiled(tones(color, scatter(seed, [(-1, 16, 6), (1, 12, 5), (-2, 5, 4), (2, 3, 3)], tall)))


def lard(seed, color=(0.90, 0.74, 0.44)):
    """Fat: round lumps with a shaded lower edge."""
    grid = np.zeros((16, 16), int)
    for cx, cy in ((3, 3), (11, 2), (7, 8), (15, 9), (2, 12), (11, 13)):
        for dx, dy, step in ((-1, -1, 2), (0, -1, 1), (1, -1, 1), (-1, 0, 1), (2, 0, -1), (1, 2, -1), (0, 2, -1), (2, 1, -1), (-1, 2, -1)):
            grid[(cy + dy) % 16, (cx + dx) % 16] = step
    return tiled(tones(color, grid))


def bone_tile(seed, color=(0.91, 0.87, 0.74)):
    return tiled(tones(color, scatter(seed, [(-1, 9, 3), (1, 8, 3), (-2, 2, 2)])))


def iron(seed, color=(0.42, 0.47, 0.49)):
    """Sheet metal: broad quiet bands."""
    rows = np.repeat(np.array([1, 0, 0, 0, -1, 0, 0, 0, 1, 0, 0, -1, 0, 0, 0, 0])[:, None], 16, 1)
    loose = scatter(seed, [(1, 5, 4), (-1, 6, 5)])
    return tiled(tones(color, np.where(loose != 0, loose, rows)))


def planks(seed, color=(0.62, 0.46, 0.29)):
    """Boards eight high, each with one joint in 64."""
    grid = scatter(seed, [(-1, 90, 9), (1, 70, 8)], size=64)
    for row in range(0, 64, 8):
        grid[row + 7] = -2
        grid[row] = np.maximum(grid[row], 1)
        grid[row:row + 8, (row * 5 + 11) % 64] = -2
    return tiled(tones(color, grid))


def tiles(seed, color=(0.50, 0.60, 0.59)):
    """Glazed wall tiles, eight by eight."""
    y, x = np.mgrid[0:16, 0:16]
    grid = np.where((x % 8 == 0) | (y % 8 == 0), -2, np.where((x % 8 == 1) | (y % 8 == 1), 1, 0))
    return tiled(tones(color, grid))


def rim(rgb, d, light=1.28, dark=0.62):
    """The bevel of a block: one lit pixel along the upper left edge inside a shape, one dark one along the lower right."""
    gy, gx = np.gradient(d)
    edge = (d < 0) & (d >= -1.2)
    lit = edge & (gx + gy < -0.1)
    low = edge & (gx + gy > 0.1)
    return rgb * np.where(lit, light, np.where(low, dark, 1))[..., None]


def slab(under, d, material, light=1.28):
    """A raised piece of material with an outline and a hard shadow to the lower right."""
    shadow = np.roll(d < 0, (2, 2), (0, 1)) & (d >= 0)
    under = under * np.where(shadow, 0.55, 1)[..., None]
    under = under * np.where((d >= 0) & (d < 1), OUTLINE, 1)[..., None]
    return over(under, rim(material, d, light), inside(d))


def pit(under, d, material):
    """A sunken area: dark along the upper left, a lit lip on the other side."""
    gy, gx = np.gradient(d)
    lip = (d >= 0) & (d < 1)
    under = under * np.where(lip & (gx + gy > 0), 1.35, np.where(lip, 0.6, 1))[..., None]
    edge = (d < 0) & (d >= -2.2) & (gx + gy < -0.1)
    return over(under, np.broadcast_to(material, under.shape) * np.where(edge, 0.55, 1)[..., None], inside(d))


def recess(rgb, d, color, depth=1.0):
    return pit(rgb, d, np.asarray(color, float))


def screws(rgb, places):
    x, y = canvas()
    for i, (sx, sy) in enumerate(places):
        sx, sy = math.floor(sx) + 0.5, math.floor(sy) + 0.5
        dx, dy = np.abs(x - sx), np.abs(y - sy)
        rgb = over(rgb, rgb * 0.45, ((dx < 3) & (dy < 3) & (dx + dy < 5)).astype(float))
        head = (dx < 2) & (dy < 2)
        slot = head & ((dx < 0.4) if i % 2 else (dy < 0.4))
        rgb = over(rgb, np.asarray(SCREW_COLOR) * np.where(x + y < sx + sy, 1.25, 0.9)[..., None], head.astype(float))
        rgb = over(rgb, np.asarray(SCREW_COLOR) * 0.4, slot.astype(float))
    return rgb


def glass(rgb, d, seed=0):
    """A dark screen with a faint grid."""
    x, y = canvas()
    grid = (np.floor(x) % 8 == 4) | (np.floor(y) % 8 == 4)
    base = np.where(grid[..., None], (0.055, 0.115, 0.105), (0.035, 0.075, 0.070))
    corner = (np.abs(x + y - 60) < 3) | (np.abs(x + y - 68) < 1)
    return pit(rgb, d, base + (corner & (d < -6))[..., None] * np.array([0.02, 0.035, 0.035]))


def faceplate(seed, color=(0.42, 0.47, 0.49)):
    edge = panel(1, 1, W - 1, H - 1, 1)
    return over(np.zeros((H, W, 3)) + 0.05, rim(iron(seed, color), edge, 1.4, 0.55), inside(edge))


def engraved(rgb, d):
    return rgb * np.where((d >= 0) & (d < 1), 0.6, np.where((d >= 1) & (d < 2), 1.2, 1))[..., None]


def console(rgb, top, seed=5):
    """The front of an instrument along the lower edge of the workspace."""
    return slab(rgb, panel(-4, top, W + 4, H + 10, 0.5), iron(seed), 1.45)


def dial_face(rgb, cx, cy, r, red_from=2.0):
    x, y = canvas()
    dx, dy = x - cx, y - cy
    d = np.hypot(dx, dy)
    a = np.arctan2(dx, -dy)
    rgb = slab(rgb, d - r - 3, iron(8, (0.24, 0.27, 0.28)))
    face = np.where((d < r * 0.72)[..., None], (0.93, 0.90, 0.80), (0.84, 0.80, 0.69))
    ticks = np.zeros(d.shape, bool)
    for i in range(11):
        t = -2.2 + 0.44 * i
        off = np.abs(np.angle(np.exp(1j * (a - t)))) * d
        ticks |= (off < (1.0 if i % 5 == 0 else 0.6)) & (d > r * (0.62 if i % 5 == 0 else 0.76)) & (d < r * 0.9)
    face = np.where(ticks[..., None], (0.20, 0.20, 0.19), face)
    arc = (d > r * 0.84) & (a > -2.2 + 4.4 * red_from) & (a < 2.2)
    face = np.where((arc & ~ticks)[..., None], (0.76, 0.22, 0.17), face)
    return pit(rgb, d - r, face)


def drape_window(under, d, seed, color=(0.24, 0.42, 0.40)):
    """Cloth around an opening, with a folded hem."""
    sheet = wool(seed, color)
    hem = (d >= 1) & (d < 5)
    sheet = sheet * np.where(hem, 1.22, np.where((d >= 5) & (d < 6), 0.7, np.where((d >= 0) & (d < 1), 0.45, 1)))[..., None]
    shade = (d < 0) & (np.roll(d, (3, 2), (0, 1)) >= 0)
    return over(under * np.where(shade, 0.62, 1)[..., None], sheet, 1 - inside(d))


def put(rgb, name, x, y, shadow=0.45, turn=0):
    image, _ = sprite(name)
    if turn:
        image = np.rot90(image, turn)
    return paste(rgb, image, x, y, shadow, soft=0)


def stain(rgb, d, color, amount=0.5):
    """A flat mark with a frayed edge."""
    ragged = d + 2.5 * np.round(noise(W, H, 6, 77, 1) * 2) / 2
    return over(rgb, rgb * (1 - amount) + np.asarray(color) * amount, inside(ragged))


def curve(points, count=60):
    """A smooth way through points, for tubes."""
    points = np.asarray(points, float)
    padded = np.vstack([2 * points[0] - points[1], points, 2 * points[-1] - points[-2]])
    out = []
    for i in range(1, len(padded) - 2):
        for t in np.linspace(0, 1, count, endpoint=False):
            a, b, c, e = padded[i - 1:i + 3]
            out.append(0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - e) * t * t + (3 * b - a - 3 * c + e) * t ** 3))
    return np.array(out + [points[-1]])


def along_curve(points):
    """Distance from a curve for each pixel, and how far along it the nearest point is."""
    x, y = canvas()
    best = np.full(x.shape, 1e9)
    at = np.zeros(x.shape)
    side = np.zeros(x.shape)
    way = curve(points)
    length = np.concatenate([[0], np.cumsum(np.hypot(*np.diff(way, axis=0).T))])
    for i, (px, py) in enumerate(way):
        d = np.hypot(x - px, y - py)
        nearer = d < best
        best = np.where(nearer, d, best)
        at = np.where(nearer, length[i], at)
        side = np.where(nearer, (x - px) + (y - py), side)
    return best, at, side


def hose(rgb, points, r, color=(0.70, 0.78, 0.77), ribs=5):
    """A ribbed rubber hose that lies on something."""
    d, at, side = along_curve(points)
    material = np.asarray(color) * np.where(side < -r * 0.5, 1.22, np.where(side > r * 0.7, 0.66, 0.95))[..., None]
    material = material * np.where(np.floor(at) % ribs == 0, 0.72, 1)[..., None]
    shadow = np.roll(d < r, (2, 2), (0, 1)) & (d >= r)
    rgb = rgb * np.where(shadow, 0.55, 1)[..., None]
    rgb = rgb * np.where((d >= r) & (d < r + 1), OUTLINE, 1)[..., None]
    return over(rgb, material, (d < r).astype(float))


# --- Workspaces ---

def suture():
    d = panel(12, 24, 206, 152, 3)
    rgb = hide(11)
    x, y = canvas()
    rgb = stain(rgb, disc(109, 88, 88, 46), (0.72, 0.42, 0.20), 0.42)
    rgb = drape_window(rgb, d, 21)
    rgb = put(rgb, "scissors", 14, 150)
    rgb = put(rgb, "swab", 92, 158)
    rgb = put(rgb, "swab", 122, 154, turn=2)
    return pit(rgb, panel(216, 20, 236, 160, 1), iron(12, (0.20, 0.23, 0.24)))


def wrap():
    rgb = planks(31)
    rgb = slab(rgb, panel(14, 12, W - 14, H - 12, 2), wool(32))
    rgb = engraved(rgb, panel(19, 17, W - 19, H - 17, 2))
    rgb = put(rgb, "scissors", 20, 136)
    rgb = put(rgb, "roll", 206, 18)
    return put(rgb, "roll", 192, 32)


def inject():
    x, y = canvas()
    # A forearm on a table: its rounding is three flat steps on each side.
    rgb = planks(41, (0.50, 0.37, 0.24))
    arm_d = np.abs(x - W / 2) - 104 - 2 * np.round(np.sin(y / 34))
    flesh_tone = hide(42)
    flesh_tone = flesh_tone * np.where(arm_d > -7, 0.70, np.where(arm_d > -18, 0.85, np.where(arm_d > -34, 0.94, 1)))[..., None]
    rgb = slab(rgb, arm_d, flesh_tone, 1.0)
    rgb = stain(rgb, disc(122, 104, 66, 48), (0.74, 0.46, 0.26), 0.25)
    strap = np.abs(y - 13) - 8
    band = wool(43, (0.26, 0.44, 0.56)) * np.where(np.abs(np.abs(y - 13) - 6) < 1, 0.7, 1)[..., None]
    band = np.where((arm_d > -18)[..., None], band * 0.8, band)
    under = np.where(((y > 21) & (y < 24) & (arm_d < 0))[..., None], rgb * 0.6, rgb)
    rgb = over(under, band, inside(np.maximum(strap, arm_d - 2)))
    rgb = slab(rgb, np.maximum(np.abs(x - 122) - 9, np.abs(y - 13) - 6), iron(44, (0.58, 0.62, 0.63)))
    return rgb


def draw_up():
    """The wall behind the syringe while it is filled, with the rail that holds the vial."""
    x, y = canvas()
    rgb = tiles(45) * 0.72
    rgb = slab(rgb, panel(-4, 4, W + 4, 12, 0.5), iron(46, (0.44, 0.49, 0.49)))
    rgb = screws(rgb, [(20, 8), (W - 20, 8)])
    for side in (-1, 1):  # Two jaws.
        rgb = slab(rgb, panel(122 + side * 30 - 9, 1, 122 + side * 30 + 9, 17, 1), iron(47, (0.62, 0.50, 0.29)))
    return slab(rgb, panel(-4, 178, W + 4, H + 6, 0.5), planks(48, (0.50, 0.37, 0.24)))


def press_in():
    """The needle in the arm, cut open: cloth above, then skin, fat, the vein, and muscle under it."""
    x, y = canvas()
    rgb = wool(49, (0.17, 0.27, 0.27))
    bow = y + np.round(2 * np.cos((x - 122) / 62))
    rgb = rgb * np.where((bow > 143) & (bow <= 146), 0.6, 1)[..., None]
    for top, material in ((146, hide(42)), (151, lard(50)), (158, meat(51))):
        rgb = np.where((bow > top)[..., None], material * np.where(bow < top + 1, 0.55, np.where(bow < top + 2, 1.2, 1))[..., None], rgb)
    wall = np.abs(bow - 168) - 8
    rgb = np.where((wall < 0)[..., None], np.where((wall > -2)[..., None], tones((0.44, 0.40, 0.62), np.where(bow < 168, 1, -1)), tones((0.42, 0.07, 0.11), scatter(53, [(1, 9, 5), (-1, 9, 6)])[np.floor(y).astype(int) % 16, np.floor(x).astype(int) % 16])), rgb)
    return rgb * np.where((wall >= 0) & (wall < 1), 0.5, 1)[..., None]


DIGITS = ["111101101101111", "010110010010111", "111001111100111", "111001011001111", "101101111001001", "111100111001111", "111100111101111", "111001001010010",
          "111101111101111", "111101111001111"]

# Ramps from shadow to shine. Shadows turn cold, so that glass, steel and plastic belong to the other instruments.
RAMPS = {name: np.array(tones) / 255 for name, tones in {
    "glass": [(62, 82, 96), (88, 113, 124), (118, 146, 153), (150, 178, 181), (187, 211, 210), (232, 246, 243)],
    "steel": [(52, 55, 72), (82, 88, 106), (116, 125, 141), (154, 165, 177), (197, 207, 213), (240, 246, 246)],
    "hub": [(24, 62, 62), (34, 88, 80), (50, 118, 98), (76, 150, 116), (118, 184, 138), (178, 220, 170)],
    "plastic": [(92, 96, 106), (128, 134, 139), (164, 170, 169), (196, 200, 192), (222, 224, 212), (246, 246, 236)],
    "rubber": [(16, 18, 26), (26, 30, 39), (38, 44, 54), (54, 62, 72), (78, 88, 97), (116, 128, 134)],
}.items()}
EDGE = np.array((18, 21, 30)) / 255


def lathe(a, u, segments):
    """
    Round things from the side: segments (from, to, radius there, radius here, ramp) along the axis a, u across it.
    The shine sits left of the middle, every segment has a lit upper and a dark lower rim, and a dark line runs around it all.
    """
    owner, step = np.full(a.shape, -1), np.zeros(a.shape, int)
    for i, (start, stop, first, last, _) in enumerate(segments):
        half = first + (last - first) * np.clip((a - start) / (stop - start), 0, 1)
        t = u / np.maximum(half, 0.5)
        mask = (a >= start) & (a < stop) & (np.abs(u) < half)
        tone = np.select([t < -0.78, t < -0.5, t < -0.22, t < 0.2, t < 0.56, t < 0.82], [2, 4, 5, 4, 3, 2], 1)
        owner[mask], step[mask] = i, tone[mask]
    around = np.pad(owner, 1, constant_values=-1)
    solid = owner >= 0
    step = np.clip(step + (solid & (around[:-2, 1:-1] != owner)) - (solid & (around[2:, 1:-1] != owner)), 0, 5)
    out = np.zeros((*a.shape, 4))
    for i, segment in enumerate(segments):
        out[owner == i, :3] = RAMPS[segment[4]][step[owner == i]]
    out[solid, 3] = 1
    return outlined(out)


def outlined(out):
    solid = np.pad(out[..., 3] > 0, 1)
    line = ~solid[1:-1, 1:-1] & (solid[:-2, 1:-1] | solid[2:, 1:-1] | solid[1:-1, :-2] | solid[1:-1, 2:])
    out[line, :3], out[line, 3] = EDGE, 1
    return out


# From the end of the barrel outwards: shoulder, nozzle, a ribbed hub and a needle that is ground to a point.
TIP = [(0, 2, 18, 17, "glass"), (2, 4, 16, 13, "glass"), (4, 6, 11, 6, "glass"), (6, 11, 4, 4, "glass"), (11, 14, 7, 7, "hub"), (14, 20, 6, 5, "hub"),
       (20, 22, 5, 5, "hub"), (22, 25, 3, 2.6, "hub"), (25, 40, 1.5, 1.5, "steel")]


def syringe_glass(up):
    """The empty barrel, 100 pixels for ten millilitres. The part that lies behind the fluid."""
    n, m = 40, 104
    y, x = np.mgrid[0:m, 0:n] + 0.5
    u = x - 20
    step = np.select([u < -16, u < -12, u < -9, u < -5, u < 6, u < 12, u < 16], [5, 3, 4, 3, 2, 3, 2], 3)
    rgb = RAMPS["glass"][step]
    rgb[np.abs(u) > 18] = EDGE
    return np.dstack([rgb, np.abs(u) < 19]), (n, m, 20, 2)


def syringe_fluid():
    """Grey steps that the colour of the drug is laid over: a round column with a few lazy streaks."""
    n, m = 32, 100
    y, x = np.mgrid[0:m, 0:n] + 0.5
    light = np.select([x < 2, x < 5, x < 9, x < 19, x < 25, x < 29], [0.72, 0.86, 1.0, 0.86, 0.74, 0.62], 0.50)
    streaks = np.tile(scatter(54, [(1, 5, 5), (-1, 5, 5)], True), (7, 2))[:m, :n]
    return opaque(np.clip(light * (1 + streaks * 0.05), 0, 1)[..., None] * np.ones(3)), (n, m, 16, 0)


def syringe_front(up):
    """What lies before the fluid: shoulder, hub and needle, the finger rest, and the scale burnt into the glass. Zero is at the needle."""
    n, m = 64, 164
    top = 44 if up else 16  # Where the inside of the barrel begins.
    y, x = np.mgrid[0:m, 0:n] + 0.5
    cx = 32
    needle_end, far_end = (top, top + 100) if up else (top + 100, top)
    away = -1 if up else 1
    a = (y - needle_end) * away
    out = lathe(a, x - cx, TIP + [(-103, -100, 19, 19, "glass"), (-107, -103, 29, 29, "glass"), (-109, -107, 20, 19, "glass")])
    for row in range(3):  # Ground to a point: the slant faces the light.
        at = int(needle_end + away * (40 + row) - (1 if up else 0))
        out[at, cx - 1:cx + 1, :3], out[at, cx - 1:cx + 1, 3] = RAMPS["steel"][[5, 2]], 1
        out[at, cx - 2], out[at, cx + 1] = (*EDGE, row < 1), (*EDGE, 1)
        if row == 2:
            out[at, cx - 1] = 0

    def ink(px, py):
        out[int(py), int(px)] = (*EDGE, 1)
    for half in range(1, 21):
        row = needle_end - away * half * 5 - (0 if up else 1)
        if half == 20:
            row += away
        for i in range(4 if half % 2 == 0 else 2):
            ink(cx + 15 - i, row)
        if half % 2:
            continue
        digits = str(half // 2)
        for k, digit in enumerate(digits):
            for i, bit in enumerate(DIGITS[int(digit)]):
                if bit == "1":
                    ink(cx + 12 - len(digits) * 4 + k * 4 + i % 3, min(max(row - 2, top), top + 95) + i // 3)
    for i in range(94):  # A reflection down the glass, broken where the light is.
        if i % 31 not in (19, 20, 24):
            out[top + 3 + i, cx - 14] = (*RAMPS["glass"][5], 1)
        if 4 < i % 31 < 13:
            out[top + 3 + i, cx - 12] = (*RAMPS["glass"][4], 1)
    return out, (n, m, cx, top)


def syringe_piston(up):
    """Ribbed rubber on a cross-shaped plastic rod with a plate for the thumb. The pivot is where the rubber meets the fluid."""
    n, m = 44, 128
    y, x = np.mgrid[0:m, 0:n] + 0.5
    a = y if up else m - y
    u = x - 22
    out = lathe(a, u, [(0, 2, 15, 16, "rubber"), (2, 4, 16, 16, "rubber"), (4, 5, 14, 14, "rubber"), (5, 8, 16, 16, "rubber"), (8, 10, 13, 13, "rubber"),
                       (10, 12, 14, 14, "plastic"), (12, 119, 6, 6, "plastic"), (119, 121, 9, 10, "plastic"), (121, 125, 16, 16, "plastic")])
    rod = (a > 12) & (a < 119) & (np.abs(u) < 6)
    fins = RAMPS["plastic"][np.select([u < -5, u < -2, u < -1, u < 1, u < 2, u < 5], [4, 2, 3, 5, 3, 1], 2)]
    out[rod, :3] = fins[rod]
    for at in range(24, 119, 24):  # Webs between the fins.
        web = rod & (np.floor(a) == at)
        out[web, :3] = RAMPS["plastic"][4]
        out[rod & (np.floor(a) == at + 1), :3] = RAMPS["plastic"][1]
    return out, (n, m, 22, 0 if up else m)


def syringe_slant():
    """The same syringe small and at an angle, as it hangs from the cursor. Its barrel is open: the game fills it."""
    n = 80
    y, x = np.mgrid[0:n, 0:n] + 0.5
    a, u = ((x - 5) - (y - 75)) / math.sqrt(2), ((x - 5) + (y - 75)) / math.sqrt(2)
    out = lathe(a, u, [(0, 22, 0.8, 0.8, "steel"), (21, 24, 2.2, 2.4, "hub"), (24, 30, 3.0, 3.6, "hub"), (30, 32, 2.2, 2.2, "glass"), (32, 35, 4.0, 6.8, "glass"),
                       (35, 73, 6.8, 6.8, "glass"), (73, 76, 11.5, 11.5, "glass"), (76, 91, 2.9, 2.9, "plastic"), (91, 94, 7.2, 7.2, "plastic")])
    out[(np.abs(u) < 5) & (a > 35) & (a < 73)] = 0
    for i in range(1, 8):  # Ticks.
        tick = (np.abs(a - 35 - i * 4.6) < 0.6) & (u > (0.5 if i % 2 else 2.5)) & (u < 5)
        out[tick, :3], out[tick, 3] = EDGE, 1
    return out, (n, n, 5, 75)


def vial():
    """A small bottle upside down in its holder. Glass only, the fluid is drawn behind it."""
    n, m = 44, 44
    y, x = np.mgrid[0:m, 0:n] + 0.5
    u = x - 22
    out = lathe(y, u, [(-9, 24, 18, 18, "glass"), (24, 26, 18, 16, "glass"), (26, 28, 14, 11, "glass"), (28, 32, 8, 8, "glass"), (32, 35, 11, 11, "steel"), (35, 40, 10, 10, "steel"),
                       (40, 43, 8, 8, "rubber")])
    out[(np.abs(u) < 16) & (y < 24)] = 0
    paper = (np.abs(u) < 16) & (y < 13)
    out[paper, :3] = np.array([(150, 140, 126), (232, 222, 194), (244, 238, 216), (222, 210, 180), (178, 164, 142)])[
        np.select([u < -13, u < -9, u < -4, u < 11], [0, 1, 2, 3], 4)][paper] / 255 * np.where(np.floor(y) == 12, 0.78, 1)[paper][..., None]
    out[paper, 3] = 1
    out[3:6, 12:33, :3] = RAMPS["hub"][np.select([np.arange(21) < 8, np.arange(21) < 15], [3, 2], 1)]
    for row, half in ((8, 9), (10, 6)):
        out[row, 22 - half:22 + half, :3] = (0.36, 0.34, 0.36)
    out[13:24:1, 7][:8] = (*RAMPS["glass"][5], 1)
    return out, (n, m, 22, 0)


def reduce():
    rgb = faceplate(51, (0.34, 0.39, 0.41))
    x, y = canvas()
    film = panel(9, 12, W - 9, H - 7, 1)
    steps = scatter(52, [(1, 8, 4), (-1, 9, 4)])
    rgb = pit(rgb, film, tiled(tones((0.075, 0.135, 0.175), steps)))
    for cx in (52, 192):
        rgb = slab(rgb, panel(cx - 14, 4, cx + 14, 16, 1), iron(53, (0.60, 0.64, 0.65)))
        rgb = slab(rgb, panel(cx - 5, 2, cx + 5, 10, 1), iron(54, (0.36, 0.40, 0.42)))
    marks = np.zeros(x.shape, bool)
    for i in range(25):  # A ruler along the film.
        marks |= (np.floor(y) == 26 + i * 6) & (x > 14) & (x < (22 if i % 5 == 0 else 18))
    return over(rgb, (0.38, 0.55, 0.62), marks.astype(float))


def extract():
    x, y = canvas()
    edge = 23 + np.round(2 * np.sin(x / 9) + 1.4 * np.sin(x / 4.1 + 1))
    top = 12 + np.round(np.sin(x / 13))
    rgb = np.where((y < edge)[..., None], lard(62), meat(61))
    rgb = np.where((y < top)[..., None], hide(64), rgb)
    for line in (edge, top):
        rgb = rgb * np.where((y >= line) & (y < line + 1), 0.5, np.where((y >= line - 1) & (y < line), 0.82, 1))[..., None]
    return rgb


def chest():
    """The front of a chest on a stretcher. Everything left of 150 is the patient, right of it the tray."""
    x, y = canvas()
    rgb = wool(74, (0.33, 0.40, 0.44))
    trunk = np.maximum(np.abs(x - 78) - 62 + 10 * np.clip((y - 60) / 130, 0, 1), 24 - y)
    neck = np.maximum(np.abs(x - 78) - 17, y - 30)
    shoulders = np.maximum(np.abs(x - 78) - 74, np.maximum(24 + np.abs(x - 78) * 0.10 - y, y - 74))
    body = np.minimum(np.minimum(trunk, neck), shoulders)
    tone = hide(75) * np.where(body > -4, 0.72, np.where(body > -11, 0.88, 1))[..., None]
    rgb = slab(rgb, body, tone, 1.0)
    on = body < -3

    def crease(where, light=0.80):
        return np.where(where & on, light, 1)[..., None]
    rgb = rgb * crease((np.abs(x - 78) < 1) & (y > 52) & (y < 150))
    for side in (-1, 1):
        u = (x - 78) * side
        rgb = rgb * crease((np.abs(y - 40 - u * 0.12) < 1) & (u > 7) & (u < 56), 0.74)
        rgb = rgb * crease((np.abs(y - 40 - u * 0.12 + 2) < 1) & (u > 9) & (u < 54), 1.10)
        fold = 88 - np.round((u - 30) ** 2 / 90)
        rgb = rgb * crease((np.abs(y - fold) < 1) & (u > 5) & (u < 56), 0.78)
        rgb = over(rgb, (0.66, 0.38, 0.32), ((np.abs(u - 33) < 3) & (np.abs(y - 76) < 2.5) & (np.abs(u - 33) + np.abs(y - 76) < 4.4)).astype(float))
        for i in range(4):
            line = 104 + i * 12 + np.round(u * 0.10)
            rgb = rgb * crease((np.abs(y - line) < 1) & (u > 20 + i * 2) & (u < 52 - i * 2), 0.88)
    tray = panel(156, 12, W - 8, 92, 2)
    rgb = slab(rgb, tray, iron(76, (0.56, 0.61, 0.62)))
    return pit(rgb, panel(160, 16, W - 12, 88, 1), iron(77, (0.40, 0.45, 0.46)))


def defibrillate():
    x, y = canvas()
    rgb = faceplate(71, (0.72, 0.56, 0.22))
    rgb = slab(rgb, panel(5, 4, W - 5, 112, 2), iron(72, (0.25, 0.28, 0.30)))
    rgb = glass(rgb, panel(11, 10, W - 11, 92, 1))
    rgb = pit(rgb, panel(11, 98, W - 11, 108, 1), np.array([0.05, 0.06, 0.06]))
    rgb = slab(rgb, panel(5, 115, W - 5, H - 5, 2), iron(73, (0.25, 0.28, 0.30)))
    rgb = pit(rgb, panel(76, 119, 117, 152, 1), np.array([0.05, 0.05, 0.04]))
    guard = panel(120, 117, 239, 150, 1)
    stripes = np.where((np.floor((x + y) / 5) % 2 == 0)[..., None], (0.82, 0.64, 0.16), (0.12, 0.12, 0.12))
    rgb = over(rgb, stripes, inside(guard) * (1 - inside(guard + 3)))
    rgb = pit(rgb, np.hypot(x - 42, y - 151) - 21, iron(78, (0.16, 0.18, 0.19)))
    return screws(rgb, [(9, 119), (9, 181), (71, 119), (71, 181)])


def aed_unit():
    """The automatic one: a plain friendly box, mostly screen, with a loudspeaker and two buttons well below it."""
    n, m = 90, 100
    y, x = np.mgrid[0:m, 0:n] + 0.5
    def rect(x0, y0, x1, y1):
        return np.maximum(np.maximum(x0 - x, x - x1), np.maximum(y0 - y, y - y1))
    body = np.maximum(rect(1, 1, n - 1, m - 1), np.abs(x - n / 2) + np.abs(y - m / 2) - (n + m) / 2 + 5)
    shell = np.tile(tones((0.80, 0.70, 0.22), scatter(79, [(1, 6, 4), (-1, 6, 4)])), (m // 16 + 1, n // 16 + 1, 1))[:m, :n]
    rgb = rim(shell, body, 1.25, 0.66)
    bezel = rect(4, 4, n - 4, 52)
    rgb = np.where(((bezel >= 0) & (bezel < 1))[..., None], rgb * 0.6, rgb)
    rgb = np.where((bezel < 0)[..., None], rim(np.broadcast_to(np.array((0.20, 0.23, 0.25)), rgb.shape), bezel, 1.5, 0.6), rgb)
    screen = rect(6, 6, n - 6, 50)
    # Paper lines of a rhythm strip: small squares, and every fifth one stronger.
    fine, strong = ((x - 6.5) % 4 < 1) | ((y - 6.5) % 4 < 1), ((x - 6.5) % 20 < 1) | ((y - 6.5) % 20 < 1)
    paper = np.where(strong[..., None], (0.10, 0.23, 0.19), np.where(fine[..., None], (0.055, 0.125, 0.105), (0.03, 0.075, 0.065)))
    rgb = np.where((screen < 0)[..., None], paper, rgb)
    for i in range(9):
        holes = (np.abs(y - 56.5) < 1.6) & (np.abs(x - 25 - i * 5) < 1)
        rgb = np.where(holes[..., None], (0.22, 0.18, 0.05), rgb)
    return np.dstack([rgb * np.where((body < 0) & (body > -1), 0.75, 1)[..., None], body < 0]), (n, m, 0, 0)


def aed_guide():
    """What the screen shows before it hears anything: a chest, seen from the front."""
    n, m = 40, 40
    y, x = np.mgrid[0:m, 0:n] + 0.5
    u = np.abs(x - 20)
    d = np.minimum(np.maximum(u - 5, y - 8), np.maximum(np.maximum(u - 18 + np.maximum(0, 9 - y), 5 + u * 0.12 - y), y - 14))
    d = np.minimum(d, np.maximum(np.maximum(u - 13, 6 - y), y - 40))
    rgb = np.where((d > -1.2)[..., None], (0.50, 0.80, 0.62), (0.13, 0.27, 0.23))
    rgb = np.where(((np.abs(np.abs(u - 6) - (y - 18) * 0.1) < 0.7) & (y > 17) & (y < 21) | (u < 0.8) & (y > 14) & (y < 30))[..., None], (0.26, 0.46, 0.38), rgb)
    return np.dstack([rgb, d < 0]), (n, m, 0, 0)


def neurostimulate():
    x, y = canvas()
    rgb = faceplate(81, (0.36, 0.41, 0.48))
    rgb = glass(rgb, panel(11, 10, W - 11, 114, 1))
    rgb = pit(rgb, panel(11, 121, W - 11, 130, 1), np.array([0.05, 0.06, 0.07]))
    for i in range(4):
        cx = 41 + i * 54
        rgb = slab(rgb, panel(cx - 25, 133, cx + 25, 185, 1), iron(82, (0.25, 0.29, 0.34)))
        rgb = pit(rgb, np.hypot(x - cx, y - 158) - 18.5, iron(83, (0.14, 0.16, 0.19)))
        for k in range(21):
            a = math.radians(-135 + 13.5 * k)
            along = (x - cx) * math.sin(a) - (y - 158) * math.cos(a)
            across = np.abs((x - cx) * math.cos(a) + (y - 158) * math.sin(a))
            mark = (along > 20.5) & (along < (24.5 if k % 5 == 0 else 22.5)) & (across < 0.7)
            rgb = over(rgb, (0.74, 0.78, 0.76), mark.astype(float))
    return screws(rgb, [(6.5, 6.5), (W - 6.5, 6.5), (6.5, H - 6.5), (W - 6.5, H - 6.5)])


def trepan():
    x, y = canvas()
    d = np.hypot(x - 122, y - 70)
    a = np.arctan2(x - 122, y - 70)
    bone = bone_tile(91)
    wiggle = np.round(3 * np.sin(x * 0.9) + 1.6 * np.sin(x * 2.1 + 1))
    seam = np.abs(y - 52 - 0.25 * (x - 122) - wiggle) < 1
    bone = np.where(seam[..., None], bone * 0.62, bone)
    ragged = 57 + np.round(1.8 * np.sin(a * 7) + np.sin(a * 17))
    bone = np.where((d > ragged - 6)[..., None], bone * np.array([0.92, 0.55, 0.50]), bone)
    rgb = np.where((d < ragged)[..., None], bone, np.where((d < ragged + 5)[..., None], meat(93), np.where((d < ragged + 9)[..., None], lard(94), hide(95))))
    for offset in (0, 5, 9):
        rgb = rgb * np.where(np.abs(d - ragged - offset) < 0.7, 0.5, 1)[..., None]
    rgb = drape_window(rgb, d - 78, 96)
    for angle in (0.8, 2.35, 3.95, 5.5):
        rgb = blade(rgb, 122 + math.sin(angle) * 57, 70 - math.cos(angle) * 57, angle)
    rgb = console(rgb, 136)
    for i, red in enumerate((2, 2, 1 / 1.2)):
        rgb = dial_face(rgb, 48 + i * 74, 163, 19, red)
    return screws(rgb, [(6, 143), (W - 6, 143), (85, 163), (159, 163)])


def blade(rgb, x, y, angle):
    """A retractor hooked into an edge at x, y and pulling outwards. Angle clockwise from the top."""
    s, c = math.sin(angle), -math.cos(angle)
    parts = [("steel", union(box((0, 0, 1), (5.5, 1.6, 3), 0.8, angle), box((s * 32, c * 32, 0), (3.4, 32, 1.2), 0.7, angle)))]
    return paste(rgb, render(parts, 136, 136, (68, 68)), x - 68, y - 68, soft=0)


def surgery():
    """The open wall of the body. Its middle is a hole."""
    x, y = canvas()
    a = np.arctan2(y - 95, x - 122)
    d = (np.hypot((x - 122) / 103, (y - 95) / 77) - 1) * 80 + np.round(1.6 * np.sin(a * 9) + np.sin(a * 23))
    rgb = np.where((d < 6)[..., None], meat(102), np.where((d < 12)[..., None], lard(103), hide(104)))
    for offset in (0, 6, 12):
        rgb = rgb * np.where(np.abs(d - offset) < 0.8, 0.5, 1)[..., None]
    rgb = drape_window(rgb, (np.hypot((x - 122) / 128, (y - 95) / 101) - 1) * 100, 105)
    places = ((0.95, 206, 47), (2.19, 206, 143), (4.09, 38, 143), (5.33, 38, 47))
    for angle, px, py in places:
        rgb = blade(rgb, px, py, angle)
    shape = np.dstack([rgb, 1 - inside(d)])
    # Metal reaches over the edge.
    hooks = render([("steel", union(*(box((hx, hy, 1), (5.5, 1.6, 3), 0.8, a) for a, hx, hy in places)))], W, H)
    mask = hooks[..., 3:]
    shape[..., :3] = shape[..., :3] * (1 - mask) + hooks[..., :3] * mask
    shape[..., 3] = np.maximum(shape[..., 3], hooks[..., 3])
    return shape


def cavity():
    x, y = canvas()
    far = np.hypot((x - 122) / 118, (y - 95) / 90)
    return meat(111, (0.42, 0.13, 0.14)) * np.where(far > 0.92, 0.5, np.where(far > 0.76, 0.72, 1))[..., None]


def saw():
    rgb = planks(121, (0.46, 0.34, 0.22))
    rgb = slab(rgb, panel(10, 10, W - 10, H - 6, 2), wool(122, (0.60, 0.63, 0.60)))
    rgb = stain(rgb, disc(122, 128, 74, 34), (0.44, 0.08, 0.09), 0.55)
    rgb = put(rgb, "swab", 14, 146)
    return put(rgb, "swab", 30, 154)


def splint():
    x, y = canvas()
    rgb = planks(131)
    mat = panel(6, 5, W - 6, 130, 1)
    lines = (np.floor(x - 122) % 12 == 0) | (np.floor(y - 68) % 12 == 0)
    rgb = slab(rgb, mat, wool(132, (0.22, 0.36, 0.35)) * np.where(lines, 1.25, 1)[..., None])
    for i in range(6):
        cx, cy = 42 + i % 3 * 80, 148 + i // 3 * 26
        rgb = pit(rgb, panel(cx - 38, cy - 11.5, cx + 38, cy + 11.5, 1), planks(133, (0.34, 0.25, 0.17)))
    return rgb


# The jars of the drainage unit: middle and half width. DrainGame fills them.
JARS = ((171, 12), (199, 10), (225, 10))
JAR_TOP, JAR_BOTTOM = 26, 114


def drain():
    x, y = canvas()
    # Through the chest from left to right: skin, fat, muscle between two ribs, then the space around the lung.
    at = x + np.round(1.6 * np.sin(y / 11) + np.sin(y / 5))
    rgb = np.where((at < 14)[..., None], hide(142), np.where((at < 30)[..., None], lard(143), meat(144, tall=True)))
    for line in (14, 30):
        rgb = rgb * np.where(np.abs(at - line) < 1, 0.55, 1)[..., None]
    for ry in (24, 104):
        d = disc(46, ry, 14, 17)
        rgb = slab(rgb, d, bone_tile(145))
        marrow = disc(46, ry, 7, 9)
        rgb = pit(rgb, marrow, meat(146, (0.66, 0.30, 0.24)))
    # The drainage unit: three glass jars in an iron rack, joined by brass pipes.
    rgb = slab(rgb, panel(152, 2, W - 2, 126, 1), planks(147, (0.44, 0.32, 0.21)))
    rgb = slab(rgb, panel(155, 5, W - 5, 11, 1), iron(148, (0.36, 0.40, 0.42)))
    rgb = slab(rgb, panel(155, 117, W - 5, 124, 1), iron(149, (0.36, 0.40, 0.42)))
    brass = np.array([0.76, 0.58, 0.28])
    for (left, _), (right, _) in zip(JARS, JARS[1:]):
        bow = [(left + 5, 24), (left + 5, 16), (right - 5, 16), (right - 5, 24)]
        rgb = hose(rgb, bow, 2.0, brass, 7)
    for cx, half in JARS:
        jar = np.maximum(np.maximum(np.abs(x - cx) - half, JAR_TOP - y), y - JAR_BOTTOM)
        jar = np.maximum(jar, np.abs(x - cx) - half + 3 - (y - JAR_TOP))  # Sloping shoulders.
        rgb = rgb * np.where(np.roll(jar < 0, (2, 2), (0, 1)) & (jar >= 0), 0.55, 1)[..., None]
        glassy = np.where((np.abs(jar + 0.5) < 0.6)[..., None], (0.74, 0.86, 0.87), (0.10, 0.15, 0.17))
        rgb = over(rgb, glassy, inside(jar))
        rgb = slab(rgb, panel(cx - half + 2, 21, cx + half - 2, 28, 1), planks(150, (0.70, 0.52, 0.32)))
    rgb = console(rgb, 128)
    rgb = pit(rgb, np.hypot(x - 42, y - 152) - 21, iron(151, (0.16, 0.18, 0.19)))
    rgb = pit(rgb, panel(76, 137, 160, 168, 1), np.array([0.05, 0.06, 0.06]))
    return screws(rgb, [(6, 134), (W - 6, 134), (6, H - 5), (W - 6, H - 5)])


def prosthesis():
    x, y = canvas()
    rgb = planks(151)
    felt = wool(152, (0.22, 0.34, 0.35))
    d = np.hypot(x - 84, y - 96)
    rings = np.zeros(x.shape, bool)
    for r in (22, 39, 56, 73):
        rings |= np.abs(d - r) < 0.6
    rings |= (np.floor(x) == 84) | (np.floor(y) == 96)
    rgb = slab(rgb, panel(6, 6, 164, H - 6, 1), felt * np.where(rings, 1.25, 1)[..., None])
    marks = (np.floor(y) % 12 == 0) & (x < 180)
    return pit(rgb, panel(171, 6, W - 6, H - 6, 1), iron(153, (0.26, 0.30, 0.32)) * np.where(marks, 1.8, 1)[..., None])


def examine():
    rgb = faceplate(161, (0.36, 0.42, 0.43))
    rgb = glass(rgb, panel(8, 8, 110, H - 8, 1))
    rgb = glass(rgb, panel(118, 8, W - 8, 92, 1))
    for i in range(4):
        cx, cy = 126 + i % 2 * 56, 114 + i // 2 * 37
        rgb = pit(rgb, panel(cx, cy, cx + 54, cy + 34, 1), np.array([0.05, 0.075, 0.075]))
    return rgb


def transfuse():
    x, y = canvas()
    rgb = tiles(171)
    rgb = slab(rgb, panel(-4, 68, W + 4, 76, 0.5), iron(172, (0.52, 0.58, 0.57)))
    pole = render([("steel", union(rod((0, -10, 0), (0, 200, 0), 2.2), rod((-14, 8, 0), (16, 8, 0), 1.6), rod((16, 8, 0), (16, 13, 0), 1.6)))], 50, H, (25, 0))
    rgb = paste(rgb, pole, 64 - 41, 0, 0.45, (3, 3), 0)
    top = 142 - y + np.round(1.5 * np.sin(x / 22))
    sheet = wool(173, (0.76, 0.79, 0.76)) * np.where(y > 178, 0.72, np.where(y > 164, 0.86, 1))[..., None]
    rgb = slab(rgb, top, sheet, 1.15)
    # The warmer sits on the line.
    unit = render([("grey", cut(box((0, 0, 0), (23, 12, 8), 3), box((0, 5.5, 9), (24, 2.2, 3), 1))), ("teal", box((0, -5, 7.6), (18, 3.6, 1), 0.8))], 56, 34, (28, 17))
    return paste(rgb, unit, 108 - 28, 151 - 17, soft=0)


def culture():
    """A bench with a microscope: the round view, a wheel under it, and a rack for four cards."""
    x, y = canvas()
    rgb = planks(181)
    d = np.hypot(x - 82, y - 82)
    rgb = slab(rgb, d - 74, iron(182, (0.28, 0.31, 0.33)), 1.5)
    rgb = slab(rgb, d - 70, iron(183, (0.68, 0.54, 0.27)))
    rgb = pit(rgb, d - 66, np.array([0.03, 0.04, 0.04]))
    rgb = slab(rgb, panel(4, 158, 160, 183, 1), iron(184, (0.34, 0.38, 0.40)))
    rgb = pit(rgb, panel(9, 163, 155, 178, 1), np.array([0.07, 0.08, 0.09]))
    for i in range(4):
        rgb = slab(rgb, panel(162, 8 + i * 44, 238, 52 + i * 44, 1), wool(185, (0.24, 0.42, 0.40)))
        rgb = pit(rgb, panel(164, 10 + i * 44, 236, 50 + i * 44, 1), np.array([0.90, 0.87, 0.76]))
    return rgb


def smear():
    """The same bench with a slide on it."""
    rgb = planks(181)
    rgb = slab(rgb, panel(16, 44, 228, 144, 2), iron(186, (0.40, 0.45, 0.47)))
    rgb = pit(rgb, panel(24, 52, 220, 136, 1), iron(187, (0.22, 0.25, 0.27)))
    x, y = canvas()
    rgb = slab(rgb, panel(30, 58, 214, 130, 0.5), np.broadcast_to(np.array([0.70, 0.80, 0.80]), rgb.shape))
    shine = (np.abs(x + y - 120) < 4) | (np.abs(x + y - 132) < 1.5)
    rgb = over(rgb, (0.84, 0.92, 0.92), (shine & (panel(30, 58, 214, 130, 0.5) < -2)).astype(float))
    return rgb


def throat_way(t):
    """The same way as IntubateProcedure.wayX and wayY."""
    return (26 + t / 0.45 * 86, 58 + t * t * 60) if t < 0.45 else (112 + (t - 0.45) / 0.55 * 22, 70.15 + (t - 0.45) / 0.55 * 104)


def intubate():
    """A head from the side, cut in half: mouth, throat, the windpipe in front, the gullet behind."""
    x, y = canvas()
    rgb = wool(191, (0.24, 0.42, 0.40))
    face = np.minimum(np.maximum(disc(96, 52, 84, 74), 8 - y), np.maximum(np.maximum(70 - x, x - 176), 60 - y))
    face = np.minimum(face, np.maximum(np.abs(x - 14) + np.abs(y - 40) * 0.8 - 14, -y))
    rgb = slab(rgb, face, hide(192), 1.0)
    flesh_d = face + 7
    rgb = np.where((flesh_d < 0)[..., None], meat(193, (0.70, 0.30, 0.28)), rgb)
    rgb = rgb * np.where(np.abs(flesh_d) < 0.8, 0.5, 1)[..., None]
    skull = np.maximum(disc(104, 26, 66, 22), 6 - y)
    rgb = slab(rgb, skull, bone_tile(194))
    rgb = np.where((skull < -6)[..., None], tiled(tones((0.80, 0.62, 0.60), scatter(195, [(1, 10, 4), (-1, 12, 4)]))), rgb)
    spine = np.maximum(np.abs(x - 164) - 7, 58 - y)
    rgb = slab(rgb, spine, bone_tile(196) * np.where(np.floor(y) % 16 < 3, 0.6, 1)[..., None])
    way = np.array([throat_way(t) for t in np.linspace(0, 1, 160)])
    d = np.min(np.hypot(x[..., None] - way[:, 0], y[..., None] - way[:, 1]), 2)
    mouth = np.where(x < 112, 12, 9)
    gullet_way = np.array([(118 + 26 * s, 92 + 100 * s) for s in np.linspace(0, 1, 60)])
    g = np.min(np.hypot(x[..., None] - gullet_way[:, 0], y[..., None] - gullet_way[:, 1]), 2)
    air = np.minimum(np.minimum(d - mouth, g - 6), np.where(x < 30, np.abs(y - 60) - 12, 99))
    rgb = rgb * np.where((air >= 0) & (air < 2), 0.62, 1)[..., None]
    rgb = np.where((air < 0)[..., None], np.where((air < -3)[..., None], (0.12, 0.04, 0.05), (0.20, 0.07, 0.08)), rgb)
    # Rings of gristle along the windpipe.
    for i in range(6):
        rgb = slab(rgb, np.maximum(np.abs(x - 108 - i * 2.4) - 3, np.abs(y - 122 - i * 11) - 3), bone_tile(197, (0.78, 0.84, 0.80)))
    for tx, ty, h in ((28, 42, 8), (28, 80, -8), (35, 43, 6), (35, 79, -6)):
        rgb = slab(rgb, np.maximum(np.abs(x - tx) - 3, np.abs(y - ty) - abs(h) / 2 - 1), np.broadcast_to(np.array([0.95, 0.93, 0.86]), rgb.shape))
    rgb = slab(rgb, panel(190, 20, 236, 178, 1), iron(198))
    return pit(rgb, np.hypot(x - 212, y - 60) - 19, np.array([0.90, 0.87, 0.77]))


def tongue():
    n, m = 84, 40
    y, x = np.mgrid[0:m, 0:n] + 0.5
    d = (np.hypot((x - 46) / 38, (y - 24) / 16) - 1) * 16
    d = np.where(x > 46, np.maximum(d, y - 38), d)
    tile = np.tile(tones((0.80, 0.38, 0.40), scatter(199, [(1, 10, 2), (-1, 10, 3)])), (m // 16 + 1, n // 16 + 1, 1))[:m, :n]
    return np.dstack([rim(tile, d) * np.where(d > -1, 0.5, 1)[..., None], d < 0]), (n, m, 76, 26)


# --- Larger pieces ---

def crop(material, w, h):
    return np.tile(material[:176, :240], (2, 2, 1))[:h, :w]


def limb_section():
    """A limb from the end: skin, fat, bundles of muscle with their sheaths, vessels, bone and marrow."""
    n = 140
    x, y = np.meshgrid(np.arange(n) + 0.5 - n / 2, np.arange(n) + 0.5 - n / 2)
    d, a = np.hypot(x, y), np.arctan2(x, -y)
    uneven = np.round(np.sin(a * 11) + np.sin(a * 5 + 1))
    centers = [(math.sin(i * math.tau / 9 + 0.2) * 40, -math.cos(i * math.tau / 9 + 0.2) * 40) for i in range(9)]
    reach = np.sort(np.stack([np.hypot(x - cx, y - cy) for cx, cy in centers]), 0)
    which = np.argmin(np.stack([np.hypot(x - cx, y - cy) for cx, cy in centers]), 0)
    muscle = crop(meat(183), n, n) * np.array([1, 0.9, 1.08, 0.94, 1.04, 0.88, 1.06, 0.96, 1.1])[which][..., None]
    muscle = np.where((reach[1] - reach[0] < 1.8)[..., None], (0.86, 0.60, 0.54), muscle)
    rgb = np.where((d < 54 + uneven)[..., None], muscle, crop(lard(182), n, n))
    rgb = rgb * np.where(np.abs(d - 54 - uneven) < 0.8, 0.55, 1)[..., None]
    for cx, cy, r, color in ((-31, 15, 5, (0.70, 0.12, 0.13)), (-22, 24, 4, (0.24, 0.30, 0.56)), (25, 29, 3, (0.70, 0.12, 0.13)), (15, -34, 3, (0.90, 0.84, 0.56))):
        v = np.hypot(x - cx, y - cy)
        rgb = np.where((v < r + 1)[..., None], (0.40, 0.20, 0.19), rgb)
        rgb = np.where((v < r)[..., None], np.asarray(color) * np.where(x + y < cx + cy, 1.25, 0.9)[..., None], rgb)
    rgb = np.where((d < 24)[..., None], (0.34, 0.20, 0.17), rgb)
    rgb = np.where((d < 22.5)[..., None], crop(bone_tile(184), n, n) * np.where((d > 20) & (x + y > 0), 0.75, 1)[..., None], rgb)
    rgb = np.where((d < 11)[..., None], crop(meat(185, (0.66, 0.32, 0.25)), n, n), rgb)
    rgb = rgb * np.where(np.abs(d - 11) < 0.8, 0.6, 1)[..., None]
    rgb = np.where((d > 60)[..., None], crop(hide(186), n, n) * np.where(x + y > 20, 0.78, 1)[..., None], rgb)
    rgb = rgb * np.where(np.abs(d - 60) < 0.7, 0.6, 1)[..., None] * np.where(d > 62.8, 0.45, 1)[..., None]
    return np.dstack([rgb, d < 63.9]), (n, n, n / 2, n / 2)


def xray(shape, w, h, pivot):
    """How much bone the rays pass through: the edges of a tube glow, its middle is dimmer."""
    gx, gy = np.meshgrid((np.arange(int(w * PX)) + 0.5) / PX - pivot[0], (np.arange(int(h * PX)) + 0.5) / PX - pivot[1])
    hard = np.zeros_like(gx)
    spongy = np.zeros_like(gx)
    for z in np.linspace(-24, 24, 49):
        d = shape((gx, gy, np.full_like(gx, z)))
        hard += (d < 0) & (d > -1.7)
        spongy += d < -1.7
    texture = noise(gx.shape[1], gx.shape[0], 5, 191, 2, (0.7, 1.8))
    light = 1 - np.exp(-(hard * 0.115 + spongy * (0.022 + 0.010 * texture)))
    shades = np.array([(0.24, 0.36, 0.45), (0.38, 0.54, 0.63), (0.56, 0.73, 0.80), (0.76, 0.88, 0.92), (0.92, 0.97, 0.98)])
    return np.dstack([shades[np.digitize(light, [0.45, 0.6, 0.74, 0.87])], light > 0.12])


def blend_union(k, *fields):
    from prop_art import blend
    return blend(k, *fields)


def xray_socket():
    from prop_art import ball
    shaft = cone((0, -110, 0), (0, -44, 0), 9.5, 10.5)
    cup = cut(blend_union(8, shaft, ball((0, -20, 0), (27, 24, 24))), ball((0, 3, 0), (17.5, 18.5, 18.5)))
    return xray(cup, 70, 120, (35, 108)), (70, 120, 35, 108)


def xray_bone():
    from prop_art import ball
    head = ball((0, 0, 0), (14, 14, 14))
    bone = blend_union(6, head, cone((3, 8, 0), (8, 24, 0), 8, 9), cone((8, 24, 0), (6, 120, 0), 8.5, 8.5), ball((16, 23, 0), (7, 9, 8)))
    return xray(bone, 60, 130, (22, 18)), (60, 130, 22, 18)


def arm():
    from prop_art import ball
    parts = [("skin", blend_union(6, cone((-6, 0, 0), (60, -6, 0), 12, 15), ball((-16, 1, 0), (12, 9, 8)))),
             ("tape", union(box((0, -1, 11.6), (8, 6, 1.4), 1, 0.15))), ("teal", union(cone((-1, 0, 14.4), (7, -2, 13.6), 1.9), box((3, -1, 14), (1.4, 5, 1), 0.6)))]
    return render(parts, 76, 44, (30, 23)), (76, 44, 30, 23)


def lobules(n, m, seed, size=9, color=(0.84, 0.47, 0.48)):
    """Lung: uneven swollen lobules with soft seams, darker flecks between them, and fine vessels that branch."""
    rng = np.random.default_rng(seed)
    x, y = np.meshgrid(np.arange(n) + 0.5, np.arange(m) + 0.5)
    seeds = [(cx + rng.uniform(-0.38, 0.38) * size, cy + rng.uniform(-0.38, 0.38) * size, rng.integers(-1, 2))
             for row, cy in enumerate(np.arange(-size, m + size, size * 0.86)) for cx in np.arange(-size + row % 2 * size / 2, n + size, size)]
    far = np.array([np.hypot(x - cx, (y - cy) * 1.08) for cx, cy, _ in seeds])
    order = np.argsort(far, 0)[:2]
    near, second = np.take_along_axis(far, order, 0)
    cx, cy, tone = (np.array([each[i] for each in seeds])[order[0]] for i in range(3))
    step = tone * 0.5
    step = np.where((x - cx) + (y - cy) < -size * 0.34, step + 0.9, step)  # Each one is a small dome, lit from the upper left.
    step = np.where((x - cx) + (y - cy) > size * 0.42, step - 0.8, step)
    step = np.where(second - near < 1.0, -1.4, step)
    mottled = noise(n, m, 5, seed + 1, 2)
    step = step + np.where(mottled > np.quantile(mottled, 0.86), -0.7, np.where(mottled < np.quantile(mottled, 0.10), 0.7, 0))
    rgb = tones(color, np.clip(np.round(step), -2, 2).astype(int))
    for _ in range(max(2, n * m // 1500)):  # Vessels: they wander and fork.
        ways = [(rng.uniform(0, n), rng.uniform(0, m), rng.uniform(0, math.tau))]
        while ways:
            px, py, angle = ways.pop()
            for i in range(rng.integers(10, 24)):
                if 0 <= px < n and 0 <= py < m:
                    rgb[int(py), int(px)] = np.array((0.62, 0.20, 0.24))
                angle += rng.uniform(-0.45, 0.45)
                px, py = px + math.cos(angle), py + math.sin(angle)
                if i > 6 and rng.random() < 0.05 and len(ways) < 3:
                    ways.append((px, py, angle + rng.choice((-0.8, 0.8))))
    return rgb


def lung():
    """What waits behind the chest wall: two lobes of a wet pink sponge."""
    n, m = 90, 128
    x, y = np.meshgrid(np.arange(n) + 0.5, np.arange(m) + 0.5)
    d = np.hypot(x - 84, (y - 64) * 0.86) - 80
    rgb = lobules(n, m, 206, 10) * np.where(d > -3, 0.60, np.where(d > -8, 0.80, np.where(d > -15, 0.92, 1)))[..., None]
    fissure = y - 84 + (x - 4) * 0.42 + 2 * np.sin(x / 7)
    rgb = rgb * np.where(np.abs(fissure) < 1.2, 0.48, np.where((fissure > -3.4) & (fissure < 0), 0.80, np.where((fissure > 0) & (fissure < 2.6), 1.18, 1)))[..., None]
    shine = np.abs(d + 12 - 1.5 * np.sin(y / 5)) < 1
    rgb = np.where((shine & (y > 18) & (y < 66) & (np.floor(y / 3) % 4 != 0))[..., None], (0.98, 0.78, 0.76), rgb)
    return np.dstack([rgb, d < 0]), (n, m, 4, 64)


def pad(name):
    """Materials a splint board is put together from."""
    return opaque(crop(planks(211, (0.70, 0.52, 0.32)) if name == "pad_wood" else wool(212, (0.80, 0.77, 0.66)), 24, 24)), (24, 24, 0, 0)


def electrode(sealed):
    """A sticky pad with its gel, or with the backing still on."""
    n, m = 30, 38
    y, x = np.mgrid[0:m, 0:n] + 0.5
    d = np.maximum(np.maximum(np.abs(x - 15) - 13, np.abs(y - 19) - 17), np.abs(x - 15) + np.abs(y - 19) - 26)
    rgb = np.where((d < -3)[..., None], (0.62, 0.68, 0.70), (0.93, 0.93, 0.90))
    rgb = rgb * np.where((d < -3) & ((np.floor(x) + np.floor(y)) % 4 == 0), 0.86, 1)[..., None]
    rgb = rgb * np.where((d < 0) & (d > -1), 0.55, 1)[..., None]
    bolt = {(14, 13), (15, 13), (13, 14), (14, 14), (13, 15), (14, 15), (12, 16), (13, 16), (12, 17), (13, 17), (14, 17), (15, 17), (16, 17), (17, 17), (15, 18), (16, 18), (15, 19), (16, 19), (14, 20), (15, 20), (14, 21), (15, 21), (13, 22), (14, 22)}
    for bx, by in bolt:
        rgb[by, bx + 1] = (0.16, 0.26, 0.34)
    if sealed:
        rgb = rgb * np.array([0.72, 0.90, 1.0])
        corner = (x > 20) & (y < 12) & (x - y > 13)
        rgb = np.where(corner[..., None], (0.98, 0.98, 0.98), rgb)
        rgb = np.where((np.abs(x - y - 13) < 1)[..., None], (0.40, 0.50, 0.58), rgb)
    return np.dstack([rgb, d < 0]), (n, m, 15, 19)


def perfuse():
    """A board for pipes, four glass columns, four dials and a pad, with a strip of paper under them."""
    x, y = canvas()
    rgb = faceplate(221, (0.33, 0.40, 0.42))
    left, top, cell = 14, 12, 22
    rgb = slab(rgb, panel(left - 8, top - 5, left + 7 * cell + 8, top + 4 * cell + 5, 1), iron(222, (0.24, 0.29, 0.31)))
    rgb = pit(rgb, panel(left - 1, top - 1, left + 7 * cell + 1, top + 4 * cell + 1, 0.5), wool(223, (0.13, 0.21, 0.22)))
    grid = (x > left) & (x < left + 7 * cell) & (y > top) & (y < top + 4 * cell) & ((np.floor(x - left) % cell == 0) | (np.floor(y - top) % cell == 0))
    rgb = rgb * np.where(grid, 0.72, 1)[..., None]
    rgb = slab(rgb, panel(178, top - 5, W - 6, top + 4 * cell + 10, 1), iron(224, (0.42, 0.34, 0.22)))
    for i in range(4):
        rgb = pit(rgb, panel(182 + i * 14, 13, 192 + i * 14, 99, 1), np.array([0.07, 0.09, 0.10]))
        rgb = pit(rgb, panel(184 + i * 14, 104, 190 + i * 14, 109, 0.5), np.array([0.05, 0.06, 0.06]))
    for i in range(4):
        cx = 32 + i * 38
        rgb = pit(rgb, np.hypot(x - cx, y - 136) - 17, iron(225, (0.13, 0.16, 0.18)))
        for k in range(11):
            a = math.radians(-135 + 27 * k)
            along = (x - cx) * math.sin(a) - (y - 136) * math.cos(a)
            across = np.abs((x - cx) * math.cos(a) + (y - 136) * math.sin(a))
            rgb = over(rgb, (0.74, 0.78, 0.76), ((along > 18.5) & (along < (21.5 if k % 5 == 0 else 20.5)) & (across < 0.7)).astype(float))
    rgb = pit(rgb, np.hypot(x - 206, y - 136) - 21, iron(226, (0.13, 0.16, 0.18)))
    rgb = pit(rgb, panel(12, 163, W - 12, 184, 1), np.array([0.04, 0.08, 0.075]))
    lines = (x > 13) & (x < 167) & (y > 164) & (y < 183) & ((np.floor(x) % 8 == 0) | (np.floor(y) % 6 == 0))
    rgb = np.where(lines[..., None], (0.07, 0.14, 0.13), rgb)
    return screws(rgb, [(6, 180), (W - 6, 180), (178, 120), (W - 6, 120)])


def diagnose():
    """A laboratory console: a curved screen, gauges, a keypad, and eight keys in their wells, the last one behind bars."""
    x, y = canvas()
    rgb = faceplate(231, (0.40, 0.42, 0.38))
    rgb = slab(rgb, panel(3, 3, 177, 138, 3), iron(232, (0.21, 0.23, 0.23)), 1.5)
    rgb = pit(rgb, panel(7, 7, 173, 135, 3), np.array([0.025, 0.055, 0.045]))
    shine = (np.abs(x + y * 0.5 - 34) < 5) & (panel(9, 9, 171, 133, 3) < 0)
    rgb = np.where(shine[..., None], (0.035, 0.075, 0.062), rgb)
    rgb = np.where(((np.floor(y) % 2 == 0) & (panel(7, 7, 173, 135, 3) < 0))[..., None], rgb * 0.86, rgb)
    rgb = pit(rgb, panel(181, 7, 237, 53, 1), iron(233, (0.15, 0.17, 0.17)))
    rgb = pit(rgb, panel(181, 56, 237, 69, 1), np.array([0.09, 0.03, 0.03]))
    rgb = slab(rgb, panel(179, 71, 239, 135, 1), iron(234, (0.24, 0.25, 0.25)))
    for i in range(8):
        left, top = 7 + i % 4 * 58, 141 + i // 4 * 22
        rgb = pit(rgb, panel(left + 1, top + 1, left + 55, top + 20, 1), np.array([0.07, 0.08, 0.08]))
    stripes = (np.floor(x + y) % 8 < 4)[..., None]
    guard = panel(181, 163, 239, 185, 1)
    rgb = np.where(((guard < 0) & (panel(184, 166, 236, 182, 1) > 0))[..., None], np.where(stripes, (0.80, 0.62, 0.16), (0.12, 0.12, 0.11)), rgb)
    return screws(rgb, [(178, 5), (W - 4, 5)])


def pipe_way(mask, n=22):
    """Distance from the middle line of a pipe with these openings (1 up, 2 right, 4 down, 8 left), and where its light side is."""
    y, x = np.mgrid[0:n, 0:n] + 0.5
    half = n / 2
    if mask % 5 == 0:
        off = x - half if mask == 5 else y - half
        return np.abs(off), off < 0, np.minimum(y, n - y) if mask == 5 else np.minimum(x, n - x)
    cx, cy = n if mask & 2 else 0, n if mask & 4 else 0
    r = np.hypot(x - cx, y - cy)
    light = np.where(r > half, (cx - x) + (cy - y) > 0, (x - cx) + (y - cy) > 0)
    return np.abs(r - half), light, np.minimum(np.abs(x - cx), np.abs(y - cy))


def pipe(mask):
    d, light, end = pipe_way(mask)
    glass_tones = RAMPS["glass"]
    out = np.zeros((*d.shape, 4))
    body = d < 4
    out[body, :3] = np.where((d < 2)[..., None], np.array((26, 34, 42)) / 255, np.where(light[..., None], glass_tones[4], glass_tones[1]))[body]
    shine = (d < 3) & (d >= 2) & light & (end > 5)
    out[shine, :3] = glass_tones[5]
    collar = (end < 3) & (d < 5)
    out[collar, :3] = np.where((d < 2)[..., None], np.array((26, 34, 42)) / 255, np.where(light[..., None], RAMPS["steel"][4], RAMPS["steel"][2]))[collar]
    out[body | collar, 3] = 1
    return outlined(out), (22, 22, 11, 11)


def flow(mask):
    d, light, _ = pipe_way(mask)
    out = np.dstack([np.where(light & (d >= 1), 1.0, np.where(d < 1, 0.86, 0.66))[..., None] * np.ones(3), (d < 2).astype(float)])
    return out, (22, 22, 11, 11)


def machine_part(name):
    """What is built into the pipes: a steel case with a window that shows what it does."""
    y, x = np.mgrid[0:22, 0:22] + 0.5
    u, v = x - 11, y - 11
    d = np.maximum(np.maximum(np.abs(u), np.abs(v)) - 8, np.abs(u) + np.abs(v) - 13.5)
    steel = RAMPS["steel"]
    out = np.zeros((22, 22, 4))
    out[d < 0, :3] = np.where((v + u < 0)[..., None], steel[3], steel[2])[d < 0]
    edge = (d < 0) & (d >= -1)
    out[edge, :3] = np.where((v + u < 0)[..., None], steel[5], steel[1])[edge]
    out[d < 0, 3] = 1
    window = np.hypot(u, v) < 6 if name == "pump" else np.maximum(np.abs(u), np.abs(v)) < 5
    px, py = np.floor(x).astype(int), np.floor(y).astype(int)
    if name == "pump":
        look = np.where((np.hypot(u, v) > 5)[..., None], (0.09, 0.10, 0.13), (0.20, 0.23, 0.27))
        look = np.where((np.hypot(u, v) < 1.5)[..., None], (0.80, 0.64, 0.32), look)
    elif name == "lung":
        stripe = px % 4
        look = np.select([(stripe == 0)[..., None], (stripe == 1)[..., None], (stripe == 2)[..., None]], [np.array((0.85, 0.24, 0.24)), np.array((0.62, 0.13, 0.17)), np.array((0.46, 0.68, 0.84))], np.array((0.27, 0.45, 0.66)))
    elif name == "warmer":
        coil = (py % 3 == 0) & (np.abs(u) < 4) | (np.abs(u) >= 3) & (np.abs(u) < 4) & ((py // 3 % 2 == 0) == (u > 0)) & (py % 3 != 0)
        look = np.where(coil[..., None], np.where((v < 0)[..., None], (1.0, 0.78, 0.36), (0.94, 0.52, 0.20)), (0.24, 0.09, 0.07))
    else:
        mesh = (px + py) % 3 == 0
        look = np.where(mesh[..., None], (0.52, 0.66, 0.66), (0.10, 0.19, 0.21))
        for bx, by in ((9, 8), (13, 10), (10, 13)):
            look = np.where(((np.abs(x - bx) < 1.1) & (np.abs(y - by) < 1.1))[..., None], (0.90, 0.98, 0.98), look)
    out[window, :3] = np.broadcast_to(look, (22, 22, 3))[window]
    return outlined(out), (22, 22, 11, 11)


def rubber_pad(down):
    """A dark red pad for the flat of the hand."""
    n = 44
    y, x = np.mgrid[0:n, 0:n] + 0.5
    v = y - 22 - (1 if down else -1)
    d = np.hypot(x - 22, v)
    out = np.zeros((n, n, 4))
    skirt = np.hypot(x - 22, y - 23) < 18
    out[skirt, :3] = (0.22, 0.07, 0.08)
    lit = (x - 22) + v
    step = np.select([d > 16, d > 14, d > 9.5, d > 8.5], [np.where(lit < 0, 3, 1), 2, 2, np.where(lit < 0, 0, 3)], 2)
    reds = np.array([(0.30, 0.09, 0.10), (0.42, 0.13, 0.13), (0.60, 0.20, 0.17), (0.80, 0.34, 0.27), (0.94, 0.58, 0.48)])
    shine = (d > 11) & (d < 13) & (lit < -13)
    out[d < 17, :3] = np.where(shine[..., None], reds[4], reds[step] * (0.84 if down else 1))[d < 17]
    out[skirt | (d < 17), 3] = 1
    return outlined(out), (n, n, 22, 22)


SCENES = {f"scene_{f.__name__}": f for f in (suture, wrap, inject, draw_up, press_in, reduce, extract, defibrillate, neurostimulate, trepan, surgery, cavity, saw, splint, drain,
                                             prosthesis, examine, transfuse, chest, culture, smear, intubate, perfuse, diagnose)}
PIPES = (3, 5, 6, 9, 10, 12)
SCENES.update({f"pipe_{m}": partial(pipe, m) for m in PIPES} | {f"flow_{m}": partial(flow, m) for m in PIPES}
              | {f"device_{name}": partial(machine_part, name) for name in ("pump", "lung", "warmer", "trap")}
              | {"pad_up": partial(rubber_pad, False), "pad_down": partial(rubber_pad, True)})
SCENES.update({"limb_section": limb_section, "xray_socket": xray_socket, "xray_bone": xray_bone, "arm": arm, "lung": lung,
               "aed_unit": aed_unit, "aed_guide": aed_guide, "vial": vial, "syringe_fluid": syringe_fluid, "syringe": syringe_slant,
               "syringe_glass": lambda: syringe_glass(True), "syringe_front_up": lambda: syringe_front(True), "syringe_front_down": lambda: syringe_front(False),
               "syringe_piston_up": lambda: syringe_piston(True), "syringe_piston_down": lambda: syringe_piston(False),
               "tongue": tongue, "electrode": lambda: electrode(False), "electrode_sealed": lambda: electrode(True),
               "pad_wood": lambda: pad("pad_wood"), "pad_foam": lambda: pad("pad_foam")})


import episode_art  # noqa: E402  At the end, because it is built from the materials above.
SCENES.update(episode_art.SCENES)


def make(name):
    result = SCENES[name]()
    if isinstance(result, tuple):
        return picture(result[0]), result[1]
    return picture(result if result.shape[2] == 4 else opaque(result)), (W, H, 0, 0)
