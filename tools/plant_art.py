"""Wild plants, as they stand in the world: the greens, the soft shading and the shapes of vanilla ones, without outlines.

Those on the ground are crossed planes like flowers and bushes, peyote is a small cactus. Those on trees have two forms, one that
hangs from leaves and one that grows beside the bark.
"""
import math
import random

from PIL import Image

LEAF = ((46, 105, 36), (63, 121, 53), (74, 143, 40), (85, 171, 45), (118, 188, 74))  # Of flowers, from the shade to the light.
BUSH = ((29, 56, 34), (41, 82, 48), (40, 98, 64), (60, 110, 66), (84, 140, 88))  # Of berry bushes.
GLOSS = ((32, 74, 38), (42, 100, 48), (54, 126, 56), (78, 154, 70), (128, 192, 106))  # Of leaves like leather.
OLIVE = ((56, 72, 34), (73, 94, 39), (80, 105, 44), (108, 128, 49), (134, 162, 62))  # Of azaleas and acacias.
WOOD = ((62, 42, 18), (84, 58, 24), (110, 78, 40), (138, 100, 56), (164, 124, 78))
CAP = ((92, 62, 38), (126, 88, 54), (164, 118, 72), (198, 154, 100), (224, 188, 136))
STALK = ((148, 134, 112), (186, 174, 150), (214, 204, 182))
POD = ((84, 34, 12), (118, 56, 20), (150, 80, 32), (182, 112, 54), (208, 146, 86))
CACTUS = ((50, 78, 56), (68, 102, 72), (86, 124, 84), (106, 146, 98), (132, 168, 116))


class Sheet:
    def __init__(self, seed=0):
        self.image = Image.new("RGBA", (16, 16))
        self.random = random.Random(seed)

    def put(self, x, y, color):
        x, y = round(x), round(y)
        if 0 <= x < 16 and 0 <= y < 16:
            self.image.putpixel((x, y), (*color, 255))

    def line(self, points, colors):
        """Through all the points, one pixel wide. The color turns lighter towards the end."""
        path = []
        for (x0, y0), (x1, y1) in zip(points, points[1:]):
            n = max(abs(x1 - x0), abs(y1 - y0), 1)
            path += [(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n) for i in range(int(n) + 1)]
        for i, (x, y) in enumerate(path):
            self.put(x, y, colors[min(len(colors) - 1, i * len(colors) // len(path))])

    def leaf(self, x, y, side, long, tones, droop=1):
        """One that arches out from a stem at x, y. Lit on its upper edge, with a darker belly."""
        for i in range(1, long + 1):
            share = i / long
            top = y - math.sin(share * math.pi * 0.62) * long * 0.42 + max(0, share - 0.7) * 3 * droop
            thick = 1 if i in (1, long) else 2 if i < long * 0.45 or i > long * 0.8 else 3 if long > 5 else 2
            for k in range(thick):
                tone = tones[4] if k == 0 and 0.25 < share < 0.75 else tones[3] if k == 0 else tones[2] if k == 1 else tones[1]
                self.put(x + side * i, top + k, tone)

    def foliage(self, cx, cy, wide, high, tones):
        """A cloud of small leaves with gaps between them. Each has a light tip and a shadow under it."""
        for y in range(16):  # What is dark between them.
            for x in range(16):
                if ((x - cx) / wide) ** 2 + ((y - cy) / high) ** 2 < 0.62 and self.random.random() < 0.8:
                    self.put(x, y, tones[self.random.choice((0, 1, 1))])
        for row in range(math.ceil(cy - high), math.floor(cy + high) + 1, 2):
            half = wide * math.sqrt(max(0, 1 - ((row - cy) / high) ** 2))
            x = cx - half + self.random.random()
            while x <= cx + half:
                y, side = row + self.random.choice((0, 0, 1)), 1 if x > cx else -1
                light = 2 if row > cy + high * 0.4 else 3
                self.put(x, y + 1, tones[light - 2])
                self.put(x + side, y + 1, tones[light - 1])
                self.put(x, y, tones[light - self.random.choice((0, 1))])
                self.put(x + side, y, tones[light + (self.random.random() < 0.6)])
                x += self.random.choice((2, 2, 3))


def psilocybe(seed):
    p = Sheet(seed)
    # x of the foot, height, width of the cap, lean
    for x, high, wide, lean in ([(12, 6, 3, 1), (3, 7, 3, -1), (6, 12, 5, 0), (10, 9, 5, 1)] if seed == 0 else [(13, 5, 3, 0), (2, 5, 3, 0), (4, 9, 5, -1), (8, 7, 3, 1), (11, 11, 5, 0)]):
        top = 16 - high
        for y in range(top + 2, 16):
            p.put(x + lean * (1 if y < 16 - high * 0.45 else 0), y, STALK[0] if y == top + 3 or y == 15 else STALK[1] if (y + x) % 3 == 0 else STALK[2])
        x += lean
        # A bell with a nipple, darker towards the rim, like those that have just rained dry.
        half = wide // 2
        p.put(x, top, CAP[4])
        for i in range(-half + (wide > 3), half + 1 - (wide > 3)):
            p.put(x + i, top + 1, CAP[4 if i < 0 else 3 if i == 0 else 2])
        for i in range(-half, half + 1):
            p.put(x + i, top + 2, CAP[3 if i == -half + 1 and wide > 3 else 2 if i <= 0 else 1])
            if wide > 3:
                p.put(x + i, top + 3, CAP[0 if i % 2 else 1])
    for x in (0, 5, 9, 14) if seed == 0 else (1, 6, 9, 15):  # The moss they come out of.
        p.put(x, 15, OLIVE[2])
        p.put(x + 1, 15, OLIVE[1])
        p.put(x, 14, OLIVE[3])
    return p.image


def salvia(seed):
    p = Sheet(seed)
    violet, pale, white = (123, 78, 160), (166, 94, 225), (238, 232, 246)
    for stem, foot, top in ((8, 15, 4), (4, 15, 8), (12, 15, 9)) if seed == 0 else ((6, 15, 5), (11, 15, 7)):
        small = top > 7
        for y in range(top, foot + 1):
            p.put(stem, y, LEAF[1] if y % 4 == 0 else LEAF[0] if y > 11 else LEAF[2])
        for i, y in enumerate(range(top + 4, 15, 3)):
            long = (3 if small else 4) + (i > 0) + (i > 1)
            p.leaf(stem, y, -1, long, LEAF)
            p.leaf(stem, y + (i % 2), 1, long, LEAF)
        # White tongues out of violet cups, in rings around the tip.
        for y in range(max(0, top - (3 if small else 4)), top + 2):
            p.put(stem, y, violet if y % 2 else pale)
            if y % 2 == top % 2 and y > top - 4:
                p.put(stem - 1, y, white)
                p.put(stem + 1, y, white)
                p.put(stem - 1, y - 1, pale)
                p.put(stem + 1, y - 1, violet)
    return p.image


def iboga(seed):
    p = Sheet(seed + 4)
    for points in ([(8, 15), (8, 11), (5, 8)], [(8, 12), (11, 8)], [(8, 11), (8, 6)]) if seed == 0 else ([(7, 15), (7, 11), (11, 7)], [(7, 12), (4, 8)], [(7, 11), (7, 5)]):
        p.line(points, WOOD[1:4])
    p.put(7 if seed == 0 else 8, 15, WOOD[0])
    for x, y, wide, high in ((4, 9, 3.6, 3.4), (12, 9, 3.4, 3.4), (8, 4, 5, 3.6)) if seed == 0 else ((4, 8, 3.6, 4), (11, 8, 4.4, 4), (7, 3, 4, 2.6)):
        p.foliage(x, y, wide, high, BUSH)
    # The fruit hangs on short stalks, like drops.
    for x, y in ((3, 12), (6, 9), (11, 12), (13, 9), (9, 5)) if seed == 0 else ((2, 11), (10, 11), (13, 8), (5, 6)):
        p.put(x, y - 1, BUSH[1])
        for dx, dy, color in ((0, 0, (246, 176, 58)), (1, 0, (228, 128, 38)), (0, 1, (235, 137, 49)), (1, 1, (196, 92, 28)), (0, 2, (178, 84, 28))):
            p.put(x + dx, y + dy, color)
    return p.image


def chacruna(seed):
    p = Sheet(seed)
    for stem, top in ((3, 9), (13, 8), (8, 3)) if seed == 0 else ((12, 6), (5, 3)):
        for y in range(top, 16):
            p.put(stem, y, WOOD[2 if y % 3 else 1] if y > 8 else GLOSS[1])
        for i, y in enumerate(range(top + 3, 16, 4)):
            for side in (-1, 1):  # In pairs, rising, long and pointed.
                long = (3 if i == 0 else 5) - (side > 0) + (i == 1 and top < 5)
                foot = y + (side > 0)
                for k in range(1, long + 1):
                    rise = foot - round(k * 0.55 + (0.6 if k > 1 else 0)) + (k == long)
                    p.put(stem + side * k, rise + 1, GLOSS[1 if k < long else 2])
                    p.put(stem + side * k, rise, GLOSS[4 if k in (3, 4) else 3 if k < long else 2])
                    if 1 < k < long - 1:
                        p.put(stem + side * k, rise + 2, GLOSS[0 if k == 2 else 1])
        for dx, dy, color in ((0, -1, (247, 247, 247)), (-1, 0, (231, 231, 231)), (1, 0, (247, 247, 247)), (0, 0, (190, 210, 160)), (0, 1, GLOSS[3])):
            p.put(stem + dx, top + dy, color)
    for x, y in ((6, 13), (10, 12)) if seed == 0 else ((7, 13), (9, 10)):  # Berries that follow the flowers.
        p.put(x, y, (190, 34, 26))
        p.put(x + 1, y, (150, 22, 20))
        p.put(x, y - 1, GLOSS[1])
    return p.image


def peyote():
    """The top of the button, below it a strip of its side, and beside it the flower."""
    p = Sheet()
    for y in range(10):
        for x in range(10):
            dx, dy = x - 4.5, y - 4.5
            r, rib = math.hypot(dx, dy), math.cos(4 * math.atan2(dy, dx))
            tone = 0 if rib < -0.75 and r > 1 else 1 if rib < -0.2 else 3 if (dx + dy) < 0 else 2
            p.put(x, y, CACTUS[max(0, tone - (r > 5.2))])
    for x, y in ((4, 1), (5, 8), (1, 5), (8, 4), (2, 2), (7, 7), (7, 2), (2, 7), (4, 4), (5, 5)):  # Wool instead of spines.
        p.put(x, y, (222, 218, 190) if (x + y) % 2 else (190, 191, 149))
    for x in range(16):
        for y in range(11, 16):
            tone = (0, 2, 3, 2, 1)[x % 5] - (y == 15) + (y == 11 and x % 5 == 2)
            p.put(x, y, CACTUS[max(0, tone)])
        if x % 5 == 2:
            p.put(x, 12, (222, 218, 190))
            p.put(x, 14, (159, 167, 109))
    pink = ((229, 99, 163), (246, 161, 212), (252, 213, 235))
    for y, row in enumerate(("2...2", "12.21", "01310", ".010.")):
        for x, letter in enumerate(row):
            if letter != ".":
                p.put(11 + x, y, (250, 208, 74) if letter == "3" else pink[int(letter)])
    return p.image


def caapi():
    """Bark of the twisted stems on the left, two sprigs of leaves beside it."""
    p = Sheet(3)
    for y in range(16):
        for x in range(4):
            p.put(x, y, WOOD[(1, 3, 2, 0)[(x + y // 3) % 4] + (p.random.random() < 0.25)])
    for left, seed in ((4, 1), (10, 2)):
        for y in range(7):
            p.put(left + 2 + (y > 3) * (seed == 1), y, LEAF[0])
        for y, side in ((0, -1), (1, 1), (3, -1), (4, 1), (6, -1)):
            for dx, dy, tone in ((1, 0, 3), (2, 0, 4), (1, 1, 1), (2, 1, 2)):
                x = left + 2 + side * dx
                if left <= x < left + 6:
                    p.put(x, y + dy, LEAF[tone])
    return p.image


def liana(p, points, tones, leaves, every, start=1):
    """A stem that hangs in waves, with leaves in pairs."""
    path = []
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        path += [(round(x0 + (x1 - x0) * i / (y1 - y0)), y0 + i) for i in range(y1 - y0)]
    for i, (x, y) in enumerate(path):
        p.put(x, y, tones[1 + (i % 3 == 0) + (i % 5 == 0)])
    for i, (x, y) in enumerate(path[start:]):
        if i % every == 0:
            for side in (-1, 1) if i % (2 * every) == 0 else (1,):
                p.put(x + side, y, leaves[3])
                p.put(x + side * 2, y, leaves[4 if side < 0 else 2])
                p.put(x + side * 2, y + 1, leaves[1])
                p.put(x + side, y + 1, leaves[2])


def caapi_climbing():
    """What spreads over the bark behind the stems."""
    p = Sheet(5)
    liana(p, [(2, 0), (3, 5), (1, 10), (3, 16)], WOOD, LEAF, 4)
    liana(p, [(12, 0), (13, 6), (11, 11), (13, 16)], WOOD, LEAF, 4, 3)
    liana(p, [(7, 0), (6, 8), (8, 16)], WOOD, LEAF, 5, 2)
    return p.image


def caapi_hanging():
    p = Sheet(6)
    liana(p, [(3, 0), (4, 4), (2, 8), (3, 11)], WOOD, LEAF, 3)
    liana(p, [(12, 0), (11, 4), (13, 9), (12, 13)], WOOD, LEAF, 3, 2)
    liana(p, [(8, 0), (7, 3), (9, 7), (7, 11), (8, 16)], WOOD, LEAF, 4)
    for x, y in ((4, 11), (13, 13), (6, 9), (9, 4)):  # Its flowers are small and pink.
        p.put(x, y, (246, 161, 212))
        p.put(x + 1, y, (252, 213, 235))
        p.put(x, y + 1, (229, 99, 163))
    return p.image


def frond(p, points, tones, reach=2):
    """A stalk with fine leaves to both sides, as acacias have them."""
    (x0, y0), (x1, y1) = points
    n = max(abs(x1 - x0), abs(y1 - y0))
    flat = abs(x1 - x0) >= abs(y1 - y0)
    for i in range(n + 1):
        x, y = x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n
        if i % 2 == 0:
            for k in range(1, (reach if 0 < i < n - 1 else 1) + 1):
                for side in (-1, 1):
                    p.put(x + (0 if flat else side * k), y + (side * k if flat else 0), tones[4 if side < 0 else 2] if k == 1 else tones[3 if side < 0 else 1])
        p.put(x, y, tones[1])


def yopo():
    """Seeds and waist of a pod, and the twig it hangs on."""
    p = Sheet(2)
    for y in range(16):
        for x in range(4):
            edge = x in (0, 3) or y % 4 == 3
            p.put(x, y, POD[(1 if edge else 3) + (x == 1 and y % 4 == 0) - (x == 3)])
        for x in range(4, 8):
            p.put(x, y, WOOD[1 + (x + y // 2) % 3])
    return p.image


def yopo_leaves():
    p = Sheet(1)
    for points in (((7, 13), (1, 10)), ((9, 13), (15, 10)), ((7, 8), (0, 4)), ((9, 8), (15, 4)), ((8, 15), (8, 0))):
        frond(p, points, OLIVE, 2)
    return p.image


def yopo_hanging():
    p = Sheet(4)
    p.line([(1, 1), (14, 0)], WOOD[1:3])
    for points in (((3, 0), (0, 4)), ((5, 0), (4, 5)), ((8, 0), (9, 4)), ((11, 0), (12, 5)), ((13, 0), (15, 3))):
        frond(p, points, OLIVE, 2)
    for x, top, long in ((3, 5, 8), (7, 3, 13), (11, 5, 10)):  # Flat pods with a waist between the seeds.
        p.put(x, top - 1, WOOD[1])
        for i in range(long):
            y, waist = top + i, i % 3 == 2
            p.put(x, y, POD[1 if waist else 4 if i % 3 == 0 else 3])
            if not waist:
                p.put(x + 1, y, POD[2 if i % 3 == 0 else 1])
    return p.image


PICTURES = {
    "wild_psilocybe": lambda: psilocybe(0), "wild_psilocybe_2": lambda: psilocybe(1), "wild_salvia": lambda: salvia(0), "wild_salvia_2": lambda: salvia(1),
    "wild_iboga": lambda: iboga(0), "wild_iboga_2": lambda: iboga(1), "wild_chacruna": lambda: chacruna(0), "wild_chacruna_2": lambda: chacruna(1), "wild_peyote": peyote,
    "wild_caapi": caapi, "wild_caapi_climbing": caapi_climbing, "wild_caapi_hanging": caapi_hanging,
    "wild_yopo": yopo, "wild_yopo_leaves": yopo_leaves, "wild_yopo_hanging": yopo_hanging}


def crossed(name):
    return {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": {"cross": f"catastrophic:block/{name}"}}


def box(x, y, z, wide, high, deep, uv, texture="#plant"):
    """A block of a model. Each side shows the corner of the picture at uv, as much of it as it is large."""
    u, v = uv
    side = {"uv": [u, v, min(16, u + wide), min(16, v + high)], "texture": texture}
    flank = {**side, "uv": [u, v, min(16, u + deep), min(16, v + high)]}
    end = {**side, "uv": [u, v, min(16, u + wide), min(16, v + deep)]}
    return {"from": [x, y, z], "to": [x + wide, y + high, z + deep], "faces": {"north": side, "south": side, "east": flank, "west": flank, "up": end, "down": end}}


def sheet(corner, to, uv, texture, ways=("north", "south"), turn=None):
    """A flat picture, seen from both sides."""
    face = {"uv": uv, "texture": texture}
    return {"from": corner, "to": to, "shade": False, "faces": {way: face for way in ways}, **({"rotation": turn} if turn else {})}


def button(x, z, wide, high):
    """One head of peyote: a cross of two boxes looks round, and a smaller one lies on top."""
    strip = lambda length: {"uv": [0, 11, length, 11 + min(5, high)], "texture": "#plant"}
    parts = []
    for x0, z0, w, d, h in ((x, z + 1, wide, wide - 2, high), (x + 1, z, wide - 2, wide, high), (x + 2, z + 2, wide - 4, wide - 4, high + 1)):
        faces = {way: strip(w if way in ("north", "south") else d) for way in ("north", "south", "east", "west")}
        off = (10 - wide) / 2
        faces["up"] = {"uv": [off + x0 - x, off + z0 - z, off + x0 - x + w, off + z0 - z + d], "texture": "#plant"}
        parts.append({"from": [x0, 0, z0], "to": [x0 + w, h, z0 + d], "faces": faces})
    return parts


def flower(x, y, z):
    return [sheet([x - 2.5, y, z], [x + 2.5, y + 4, z], [11, 0, 16, 4], "#plant", turn={"origin": [x, y, z], "axis": "y", "angle": angle}) for angle in (45, -45)]


def models():
    """Whatever is more than two crossed planes. North is the way it looks, away from the trunk in the south."""
    textures = lambda name, **more: {"ambientocclusion": False, "render_type": "minecraft:cutout",
                                     "textures": {"particle": "#plant", "plant": f"catastrophic:block/{name}", **{key: f"catastrophic:block/{name}_{key}" for key in more}}}
    twist = []
    # Two stems that wind around each other, a step to the side every four pixels.
    for x, y, z, thick in ((3, 0, 12, 3), (5, 4, 11, 3), (8, 8, 12, 3), (6, 12, 13, 3), (10, 0, 13, 2), (8, 3, 14, 2), (5, 7, 14, 2), (4, 11, 12, 2), (7, 14, 11, 2)):
        twist.append(box(x, y, z, thick, min(16 - y, 5), thick, (0, y % 11)))
    sprigs = [sheet([x, y, z], [x + 6, y + 7, z], [u, 0, u + 6, 7], "#plant", turn={"origin": [x + 3, y, z], "axis": "y", "angle": angle})
              for x, y, z, u, angle in ((-1, 2, 11.5, 4, 22.5), (9, 6, 11.5, 10, -22.5), (2, 9, 10.5, 10, 45), (10, 0, 12.5, 4, -45))]
    pods = [box(7.5, 12, 9, 1, 1, 7, (4, 0)), box(4, 12, 10, 8, 1, 1, (4, 3))]
    for x, z, seeds in ((3, 10.2, 3), (6.5, 8.6, 4), (10, 10.6, 2)):
        for i in range(seeds):  # Seed by seed, with a waist between them.
            pods += [box(x, 9 - 3 * i, z, 3, 2, 1, (0, 4 * i)), box(x + 0.5, 11 - 3 * i, z + 0.1, 2, 1, 0.8, (0, 4 * i + 3))]
    crown = [sheet([0, 13, 0], [16, 13, 16], [0, 0, 16, 16], "#leaves", ("up", "down"), {"origin": [8, 13, 16], "axis": "x", "angle": 22.5}),
             sheet([0, 11, 15.4], [16, 16, 15.4], [0, 0, 16, 5], "#leaves")]
    return {
        "wild_peyote": {**textures("wild_peyote"), "elements": [*button(3, 3, 10, 4), *flower(8, 5, 8)]},
        "wild_peyote_2": {**textures("wild_peyote"), "elements": [*button(1, 5, 8, 4), *button(9, 1, 6, 3), *button(9, 9, 6, 2), *flower(12, 4, 4)]},
        "wild_caapi": {**textures("wild_caapi", climbing=1), "elements": [sheet([0, 0, 15.8], [16, 16, 15.8], [0, 0, 16, 16], "#climbing"), *twist, *sprigs]},
        "wild_yopo": {**textures("wild_yopo", leaves=1), "elements": [*pods, *crown]},
        "wild_caapi_hanging": crossed("wild_caapi_hanging"), "wild_yopo_hanging": crossed("wild_yopo_hanging")}


def write(folder):
    folder.mkdir(parents=True, exist_ok=True)
    for old in folder.glob("wild_*.png"):
        if old.stem not in PICTURES:
            old.unlink()
    for name, draw in PICTURES.items():
        draw().save(folder / f"{name}.png")
