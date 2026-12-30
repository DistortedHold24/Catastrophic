"""Pixel frames for the panels, and particle sprites. Particles are white, the game colours them."""
import math
import random

from PIL import Image

FRAME = 24  # Each frame: 8 pixel corners and edges around an 8 pixel middle that repeats.


def shift(color, amount):
    return tuple(max(0, min(255, int(c + amount))) for c in color)


def frame(fill, light, dark, line, corner=2, inset=False, dots=None, rivets=False, grain=3, seed=1):
    image = Image.new("RGBA", (FRAME, FRAME))
    noise = random.Random(seed)
    last = FRAME - 1
    for y in range(FRAME):
        for x in range(FRAME):
            edge = min(x, y, last - x, last - y)
            cut = min(x, last - x) + min(y, last - y)
            if cut < corner:
                continue
            color = shift(fill, noise.randint(-grain, grain) if edge > 2 else 0)
            if edge == 0 or cut == corner:
                color = line
            elif edge == 1 or cut == corner + 1:
                top = y + x < last
                color = light if top != inset else dark
            elif dots and x % 4 == 0 and y % 4 == 0:
                color = dots
            image.putpixel((x, y), color + (255,))
    if rivets:
        for x, y in ((4, 4), (last - 4, 4), (4, last - 4), (last - 4, last - 4)):
            image.putpixel((x, y), light + (255,))
            image.putpixel((min(x + 1, last), y), dark + (255,))
            image.putpixel((x, y + 1), dark + (255,))
            image.putpixel((x + 1, y + 1), line + (255,))
    return image


# Same order as Draw.Frame
FRAMES = [
    frame((32, 38, 41), (74, 87, 91), (19, 23, 25), (6, 8, 9), 3, rivets=True, seed=3),  # plate
    frame((44, 54, 58), (82, 97, 101), (27, 33, 36), (12, 15, 16), 2, grain=2, seed=4),  # header
    frame((13, 17, 18), (36, 44, 47), (4, 6, 7), (6, 8, 9), 1, inset=True, grain=1, seed=5),  # well
    frame((8, 18, 17), (34, 52, 50), (3, 8, 8), (5, 8, 8), 2, inset=True, dots=(17, 38, 35), grain=0, seed=6),  # glass
    frame((38, 47, 50), (72, 86, 90), (22, 27, 29), (9, 12, 13), 1, grain=1, seed=7),  # button
    frame((58, 76, 80), (112, 136, 138), (34, 45, 48), (12, 18, 19), 1, grain=1, seed=8),  # button, lit
]


def grid(rows):
    """. empty, 1 to 9 opacity steps, # solid"""
    rows = rows.split()
    image = Image.new("RGBA", (len(rows[0]), len(rows)))
    for y, row in enumerate(rows):
        for x, cell in enumerate(row):
            if cell != ".":
                image.putpixel((x, y), (255, 255, 255, 255 if cell == "#" else int(cell) * 28))
    return image


def puff(seed, holes):
    """A soft cloud, still made of pixels."""
    noise = random.Random(seed)
    blobs = [(noise.uniform(4, 11), noise.uniform(4, 11), noise.uniform(2, 4.2)) for _ in range(7)]
    image = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            near = max(1 - ((x - bx) ** 2 + (y - by) ** 2) / (r * r * 1.7) for bx, by, r in blobs)
            if near > 0 and noise.random() > holes:
                image.putpixel((x, y), (255, 255, 255, min(255, 70 + int(near * 4) * 46)))
    return image


# particle: its pictures, one is picked per particle
PARTICLES = {
    "blood": ["........ ...##... ..####.. ..#####. .######. ..#####. ...##... ........", "........ ........ ..###... .#####.. .#####.. ..####.. ....#... ........",
              "........ ....#... ...##... ...###.. ..####.. ..####.. ...##... ........"],
    "splat": ["...#....#....... ..##.....#.#.... ......##........ .#..######..#... ...########..... ..##########..#. .############... ..###########... "
              "..############.. ...##########... ..#########..#.. .....######..... ..#...###..#.... ......#......... .#......#...#... ................"],
    "bone": ["........ .##..... .###.... ..###... ...###.. ....##.. ........ ........", "........ ...#.... ..###... ..##.... .##..... ........ ........ ........"],
    "arc": [".......#........ ......##........ ......#......... .....##......... .....#####...... .........##..... .........#...... ........##...... "
            ".......##....... ......####...... .........##..... .........#...... ........#....... .......##....... .......#........ ......#.........",
            ".....#.......... .....##......... ......##........ .......#........ .......##....... .....###........ ....##.......... ....#........... "
            "....######...... .........#...... ........##...... ........#....... .......##....... ......##........ ......#......... ......#........."],
    "spark": ["...6.... ...#.... ...#.... 6######6 ...#.... ...#.... ...6.... ........"],
    "star": ["...6.... ...6.... ..666... 6666666. .66666.. .66.66.. .6...6.. ........"],
    "mote": ["........ ..66.... .6666... .6665... ..55.... ........ ........ ........", "........ ........ ...66... ...65... ........ ........ ........ ........",
             "........ .66..... .665.... ..5..6.. ....65.. ........ ........ ........"],
    "flake": ["...6.... .6.6.6.. ..666... 6666666. ..666... .6.6.6.. ...6.... ........", "........ ..6.6... ...6.... .66666.. ...6.... ..6.6... ........ ........"],
    "pulse": [".....######..... ...##555555##... ..#55......55#.. .#5..........5#. .#5..........5#. #5............5# #5............5# #5............5# "
              "#5............5# #5............5# #5............5# .#5..........5#. .#5..........5#. ..#55......55#.. ...##555555##... .....######....."],
}


# One drop above the food: outline, shade, middle, light and a shine.
DROP = "....k.... ...kmk... ...kmk... ..kwmmk.. .kwmmmdk. .kmmmmdk. .kmmmddk. ..kdddk.. ...kkk..."
DROP_COLORS = {"k": (12, 20, 34), "d": (36, 92, 168), "m": (62, 142, 220), "w": (186, 226, 252)}


def drops():
    """Empty, full, and half with the right side left, as the food empties too."""
    image = Image.new("RGBA", (27, 9))
    for y, row in enumerate(DROP.split()):
        for x, cell in enumerate(row):
            if cell == ".":
                continue
            for i in range(3):
                dry = i == 0 or i == 2 and x < 4
                color = DROP_COLORS["k"] if cell == "k" else (40, 46, 56) if dry else DROP_COLORS[cell]
                image.putpixel((i * 9 + x, y), (*color, 255))
    return image


ORB = 14
# How the orb glows from 28 to 42 degrees: dark, middle, bright.
WARMTH = [
    ((18, 34, 92), (54, 104, 206), (186, 232, 255)), ((20, 44, 104), (62, 124, 214), (180, 230, 255)), ((22, 58, 116), (66, 146, 216), (176, 232, 250)),
    ((20, 72, 116), (62, 162, 204), (178, 238, 240)), ((18, 84, 104), (60, 172, 176), (190, 242, 224)), ((20, 88, 74), (74, 176, 134), (208, 244, 204)),
    ((28, 90, 60), (98, 180, 106), (224, 246, 190)), ((74, 88, 32), (168, 186, 72), (246, 244, 172)), ((118, 78, 22), (222, 170, 52), (255, 236, 150)),
    ((132, 58, 18), (234, 134, 40), (255, 218, 122)), ((136, 38, 16), (232, 94, 34), (255, 192, 98)), ((130, 22, 18), (220, 58, 32), (255, 160, 80)),
    ((116, 10, 20), (204, 32, 30), (255, 132, 74))]
ORB_FRAMES = 6
# Ice that grows in from the rim, the first letters first.
FROST = [(3, 2), (10, 11), (2, 9), (11, 4), (4, 3), (9, 10), (3, 8), (10, 5), (6, 1), (7, 12), (5, 4), (8, 9), (4, 9), (9, 4), (6, 2), (7, 11), (1, 6), (12, 7), (4, 8), (9, 5)]


def orb(warmth, moment):
    """A glass ball in a brass ring. What moves in it is cold and slow, or hot and rises."""
    image = Image.new("RGBA", (ORB, ORB))
    dark, middle, bright = WARMTH[warmth]
    c = (ORB - 1) / 2
    turn = moment / ORB_FRAMES * math.tau
    heat = max(0, warmth - 7) / 5
    cold = max(0, 5 - warmth) / 5
    for y in range(ORB):
        for x in range(ORB):
            dx, dy = x - c, y - c
            r = math.hypot(dx, dy)
            if r > 7:
                continue
            if r > 6:  # The outline.
                image.putpixel((x, y), (26, 18, 12, 255))
                continue
            if r > 4.95:  # The ring, lit from the upper left.
                lit = (-dx - dy) / 8
                tone = (250, 222, 140) if lit > 0.75 else (206, 160, 74) if lit > 0 else (150, 104, 42) if lit > -0.75 else (98, 62, 26)
                image.putpixel((x, y), (*tone, 255))
                continue
            swirl = math.sin(dx * 0.9 + math.sin(dy * 0.8 + turn) * 1.4 + (dy * 0.5 * heat)) + 0.7 * math.sin(dy * 1.1 - turn + dx * 0.4)
            light = 0.5 + 0.22 * swirl - 0.1 * (dx + dy) / 5 - (r / 4.95) ** 3 * 0.3
            if heat:  # Tongues of fire from below.
                tongue = 1.6 + 2.6 * heat + 1.5 * math.sin(dx * 1.7 + turn) + 0.8 * math.sin(dx * 2.9 - 2 * turn)
                light += 0.55 * heat if c + 4.5 - y < tongue else -0.12 * heat
            step = max(0, min(4, int(light * 5)))
            tones = (dark, tuple((a + b) // 2 for a, b in zip(dark, middle)), middle, tuple((a + b) // 2 for a, b in zip(middle, bright)), bright)
            image.putpixel((x, y), (*tones[step], 255))
    for x, y in FROST[:round(cold * len(FROST))]:
        image.putpixel((x, y), (232, 248, 255, 255) if math.hypot(x - c, y - c) < 4.95 else (196, 226, 244, 255))
    for x, y, a in ((4, 4, 235), (5, 3, 200), (4, 5, 130), (9, 10, 70)):  # Glass.
        base = image.getpixel((x, y))
        image.putpixel((x, y), tuple(int(b + (255 - b) * a / 255) for b in base[:3]) + (255,))
    return image


def orbs():
    sheet = Image.new("RGBA", (ORB * len(WARMTH), ORB * ORB_FRAMES))
    for i in range(len(WARMTH)):
        for k in range(ORB_FRAMES):
            sheet.paste(orb(i, k), (i * ORB, k * ORB))
    return sheet


def write(assets, save_json):
    gui = assets / "textures/gui"
    gui.mkdir(parents=True, exist_ok=True)
    drops().save(gui / "hydration.png")
    orbs().save(gui / "temperature.png")
    sheet = Image.new("RGBA", (FRAME * len(FRAMES), FRAME))
    for i, image in enumerate(FRAMES):
        sheet.paste(image, (i * FRAME, 0))
    sheet.save(gui / "frames.png")
    folder = assets / "textures/particle"
    folder.mkdir(parents=True, exist_ok=True)
    pictures = {name: [grid(rows) for rows in takes] for name, takes in PARTICLES.items()}
    pictures["breath"] = [puff(seed, 0.12) for seed in (3, 4, 5)]
    pictures["miasma"] = [puff(seed, 0.45) for seed in (6, 7, 8)]
    for name, takes in pictures.items():
        for i, image in enumerate(takes):
            image.save(folder / f"{name}_{i + 1}.png")
        save_json(assets / f"particles/{name}.json", {"textures": [f"catastrophic:{name}_{i + 1}" for i in range(len(takes))]})
