"""What a crisis looks like from inside: the small scenes behind the episodes, 136 by 48, and the pieces that move in them."""
import numpy as np

from scene_art import bone_tile, crop, hide, inside, iron, lard, lobules, meat, opaque, over, pit, rim, scatter, slab, tiled, tones, wool

W, H = 136, 48
Y, X = np.mgrid[0:H, 0:W] + 0.5


def mat(material):
    return crop(material, W, H)


def shade(rgb, amount):
    """Darker towards the rim, over a chequered edge."""
    d = np.minimum(np.minimum(X, W - X), np.minimum(Y, H - Y))
    chequer = (np.floor(X) + np.floor(Y)) % 2 == 0
    return rgb * np.where((d < 2) | (d < 4) & chequer, 1 - amount, 1)[..., None]


def tunnel(rgb, middle, half, inner=(0.13, 0.04, 0.05), wall=(0.78, 0.36, 0.36)):
    """A tube of flesh lying across the picture."""
    d = np.abs(Y - middle) - half
    lining = mat(meat(302, wall))
    rgb = over(rgb, lining * np.where(np.floor(X) % 12 < 2, 0.78, 1)[..., None], inside(d - 6))
    rgb = rgb * np.where((d >= 6) & (d < 7), 0.45, 1)[..., None]
    return pit(rgb, d, np.asarray(inner))


def throat():
    rgb = mat(meat(301))
    rgb = tunnel(rgb, 24, 11)
    for x in range(20, 130, 14):  # Rings of gristle hold it open.
        for y in (4, 44):
            rgb = slab(rgb, np.maximum(np.abs(X - x) - 3, np.abs(Y - y) - 2), mat(bone_tile(303, (0.78, 0.84, 0.80))))
    return shade(rgb, 0.45)


def gullet():
    rgb = mat(meat(304, (0.56, 0.24, 0.20)))
    rgb = tunnel(rgb, 26, 9, (0.20, 0.08, 0.05), (0.82, 0.46, 0.38))
    d = (np.hypot((X - 4) / 26, (Y - 27) / 20) - 1) * 20
    rgb = slab(rgb, d, mat(meat(305, (0.76, 0.36, 0.32))))
    rgb = pit(rgb, d + 4, np.array([0.22, 0.12, 0.05]))
    rgb = np.where(((np.abs(Y - 26) < 8) & (X > 14) & (X < 40))[..., None], np.array([0.20, 0.08, 0.05]), rgb)
    return shade(rgb, 0.45)


def vessel():
    rgb = mat(hide(306))
    rgb = np.where((Y > 9)[..., None], mat(lard(307)), rgb)
    rgb = np.where((Y > 17)[..., None], mat(meat(308)), rgb)
    for y in (9, 17):
        rgb = rgb * np.where((Y > y) & (Y < y + 1), 0.55, 1)[..., None]
    rgb = tunnel(rgb, 34, 6, (0.46, 0.05, 0.07), (0.80, 0.42, 0.40))
    return shade(rgb, 0.35)


def chest():
    rgb = mat(meat(309, (0.34, 0.11, 0.12)))
    for i in range(5):
        y = 4 + i * 11
        d = np.abs(Y - y - np.round(((X - W / 2) / 26) ** 2)) - 2.2
        rgb = slab(rgb, d, mat(bone_tile(310 + i)) * 0.8)
    return shade(rgb * 0.8, 0.5)


def muscle():
    rgb = mat(meat(316, (0.60, 0.19, 0.18)))
    y = np.floor((Y + np.round(np.sin(X / 21) * 1.5)) / 8)
    rgb = rgb * np.where(np.floor((Y + np.round(np.sin(X / 21) * 1.5)) % 8) < 1, 0.55, np.where(y % 2 == 0, 1.06, 0.92))[..., None]
    for side in (0, 1):
        x = X if side == 0 else W - X
        rgb = np.where((x < 14 + np.floor(Y / 4) % 2 * 3)[..., None], mat(bone_tile(317, (0.88, 0.84, 0.76))), rgb)
    return shade(rgb, 0.35)


def ear():
    rgb = mat(bone_tile(318, (0.52, 0.47, 0.42)))
    for cx, cy, r in ((38, 24, 17), (68, 24, 20), (98, 24, 17)):
        d = np.abs(np.hypot(X - cx, Y - cy) - r) - 3
        rgb = pit(rgb, d, np.array([0.10, 0.13, 0.17]))
    return shade(rgb, 0.45)


def mind():
    """Folds of grey matter in the dark."""
    fold = np.sin(X * 0.33 + 3 * np.sin(Y * 0.21) + 2 * np.sin(X * 0.07)) + np.sin(Y * 0.47 + 2.4 * np.sin(X * 0.13))
    tone = np.where(fold > 0.9, 1.25, np.where(fold > 0, 1, np.where(fold > -0.7, 0.72, 0.45)))
    rgb = np.array([0.44, 0.33, 0.38]) * tone[..., None] * np.where(scatter(319, [(1, 40, 3), (-1, 40, 3)], size=64)[np.floor(Y).astype(int) % 64, np.floor(X).astype(int) % 64][..., None] < 0, 0.9, 1)
    return shade(rgb * 0.7, 0.55)


def frozen():
    rgb = mat(wool(320, (0.20, 0.27, 0.36)))
    return shade(rgb, 0.4)


def face():
    """A head from the side in front of dark cloth. The nose looks to the right."""
    rgb = mat(wool(321, (0.15, 0.20, 0.23)))
    return shade(rgb, 0.4)


def profile():
    n, m = 40, 44
    y, x = np.mgrid[0:m, 0:n] + 0.5
    d = np.hypot((x - 16) / 14, (y - 17) / 15) - 1
    head = np.minimum(d * 14, np.maximum(np.abs(x - 13) - 7, np.abs(y - 36) - 9))
    nose = np.maximum(np.maximum(18 - y, y - 25), x - 28 - (y - 18) * 0.75)
    head = np.minimum(head, np.maximum(nose, 24 - x))
    head = np.minimum(head, np.maximum(np.maximum(24 - y, y - 33), x - 28))
    skin = np.tile(tones((0.86, 0.65, 0.53), scatter(322, [(1, 5, 3), (-1, 4, 2)])), (3, 3, 1))[:m, :n]
    rgb = rim(skin, head)
    rgb = np.where(((y < 9) | (x < 9) & (y < 22))[..., None], np.array([0.26, 0.17, 0.11]) * np.where(np.floor(x + y) % 3 == 0, 1.2, 1)[..., None], rgb)
    rgb = np.where(((np.abs(x - 25) < 1.6) & (np.abs(y - 16) < 1))[..., None], (0.12, 0.10, 0.12), rgb)
    rgb = np.where(((x > 25) & (np.abs(y - 29) < 0.6))[..., None], (0.48, 0.22, 0.20), rgb)
    return np.dstack([rgb * np.where(head > -1, 0.62, 1)[..., None], head < 0]), (n, m, 16, 40)


def heart():
    n = 36
    y, x = np.mgrid[0:n, 0:n] + 0.5
    body = np.maximum(np.hypot((x - 18) / 13, (y - 19) / 14) - 1, -9) * 13
    tip = np.maximum(np.abs(x - 20 - (y - 19) * 0.1) - (33 - y) * 0.85, 19 - y)
    d = np.minimum(body, tip)
    vessels = np.minimum(np.maximum(np.abs(x - 13) - 3, np.abs(y - 5) - 4), np.maximum(np.abs(x - 22) - 4, np.abs(y - 5) - 4))
    tile = np.tile(tones((0.66, 0.13, 0.16), scatter(323, [(1, 9, 2), (-1, 10, 3)])), (3, 3, 1))[:n, :n]
    blue = np.where((x < 17)[..., None], np.array([0.30, 0.32, 0.56]), np.array([0.80, 0.24, 0.22]))
    rgb = np.where((d < 0)[..., None], rim(tile, d, 1.45, 0.55), rim(blue, vessels))
    crack = np.abs(x - 12 - y * 0.42 - np.round(np.sin(y * 0.8))) < 0.8
    rgb = np.where((crack & (y > 11) & (d < -1))[..., None], (0.90, 0.68, 0.36), rgb)
    return np.dstack([rgb * np.where(np.minimum(d, vessels) > -1, 0.6, 1)[..., None], np.minimum(d, vessels) < 0]), (n, n, 18, 19)


def lungs():
    n, m = 52, 40
    y, x = np.mgrid[0:m, 0:n] + 0.5
    out = np.full((m, n), 9.0)
    for side in (-1, 1):
        cx = 26 + side * 14
        d = (np.hypot((x - cx) / 10.5, (y - 24) / 15) - 1) * 10.5
        d = np.where((x - cx) * side < 0, np.maximum(d, (-(x - cx) * side) - 7), d)
        out = np.minimum(out, d)
    pipe = np.minimum(np.maximum(np.abs(x - 26) - 2, np.abs(y - 8) - 8), np.maximum(np.abs(np.abs(x - 26) - (y - 13) * 1.1) - 2, np.abs(y - 17) - 4))
    rgb = lobules(n, m, 326, 6)
    rgb = np.where((out < 0)[..., None], rim(rgb, out), rim(np.broadcast_to(np.array([0.78, 0.84, 0.80]), rgb.shape), pipe))
    return np.dstack([rgb * np.where(np.minimum(out, pipe) > -1, 0.62, 1)[..., None], np.minimum(out, pipe) < 0]), (n, m, 26, 20)


def chunk():
    """Whatever is stuck in there. Half chewed."""
    n, m = 18, 18
    y, x = np.mgrid[0:m, 0:n] + 0.5
    a = np.arctan2(y - 9, x - 9)
    d = np.hypot(x - 9, y - 9) - 7 - np.round(np.sin(a * 3 + 1) + np.sin(a * 5)) * 0.7
    tile = np.tile(tones((0.70, 0.48, 0.27), scatter(324, [(1, 12, 2), (-1, 12, 2), (-2, 6, 1), (2, 4, 1)])), (2, 2, 1))[:m, :n]
    return np.dstack([rim(tile, d) * np.where(d > -1, 0.5, 1)[..., None], d < 0]), (n, m, 9, 9)


def compress():
    """A folded cloth that is pressed on something."""
    n, m = 34, 14
    y, x = np.mgrid[0:m, 0:n] + 0.5
    d = np.maximum(np.abs(x - 17) - 16, np.abs(y - 7) - 6)
    tile = np.tile(tones((0.88, 0.86, 0.78), np.where((np.arange(16)[:, None] + np.arange(16)) % 4 == 0, -1, 0)), (1, 3, 1))[:m, :n]
    rgb = rim(tile, d) * np.where((np.abs(y - 5) < 0.6) | (np.abs(y - 9) < 0.6), 0.75, 1)[..., None]
    return np.dstack([rgb * np.where(d > -1, 0.62, 1)[..., None], d < 0]), (n, m, 17, 13)


def jaw():
    """One cheek of a vice."""
    n, m = 30, 48
    y, x = np.mgrid[0:m, 0:n] + 0.5
    d = np.minimum(np.maximum(np.abs(x - 24) - 5, np.abs(y - 24) - 17), np.maximum(np.abs(x - 10) - 10, np.abs(y - 24) - 5))
    d = np.where((x > 27) & (np.floor(y / 4) % 2 == 0), 1, d)
    rgb = rim(np.tile(iron(325)[:16, :16], (3, 2, 1))[:m, :n], d, 1.5, 0.5)
    return np.dstack([rgb * np.where(d > -1, 0.5, 1)[..., None], d < 0]), (n, m, 29, 24)


SCENES = {f"inner_{f.__name__}": lambda f=f: (opaque(f()), (W, H, 0, 0)) for f in (throat, gullet, vessel, chest, muscle, ear, mind, frozen, face)}
SCENES.update({f"inner_{f.__name__}": f for f in (profile, heart, lungs, chunk, compress, jaw)})
