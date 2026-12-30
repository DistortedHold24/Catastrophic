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


ORB, ORB_HIGH = 19, 23
MIDDLE = (9, 13)  # Of the ball. The room above it is for flames.
ORB_FRAMES = 6
ORB_STEPS = 13
BALL = 7.6  # Its radius with the outline. The rest of the picture is for flames and ice.
# The ball from freezing to burning: edge, shade, body, light, core. Grey is a body that needs nothing.
GLASS = {
    0: ((44, 112, 158), (88, 172, 208), (140, 214, 234), (206, 244, 252), (240, 254, 255)),
    3: ((62, 116, 142), (102, 162, 180), (142, 198, 210), (188, 226, 234), (120, 220, 246)),
    6: ((74, 74, 80), (108, 108, 114), (142, 142, 148), (182, 182, 188), (158, 158, 164)),
    9: ((128, 66, 40), (178, 108, 56), (216, 152, 84), (242, 198, 130), (252, 178, 48)),
    12: ((130, 30, 14), (200, 66, 22), (242, 118, 34), (255, 184, 72), (255, 228, 120))}
# From the skin of a flame to its heart.
FLAME = ((150, 24, 8), (222, 66, 12), (250, 132, 20), (255, 196, 48), (255, 240, 150))
ICE = ((40, 116, 190), (92, 188, 236), (170, 232, 252), (246, 254, 255))
# One arm of the crystal: how far out, how far to its side, how bright.
ARM = [(0, 0, 3), (1, 0, 3), (2, 0, 3), (3, 0, 2), (4, 0, 3), (5, 0, 2), (6, 0, 2), (7, 0, 1), (8, 0, 1), (4, 1, 2), (5, 2, 1), (6, 1, 1), (7, 2, 0)]


def glass(warmth):
    low = min(warmth // 3 * 3, 9)
    share = (warmth - low) / 3
    return [tuple(round(a + (b - a) * share) for a, b in zip(one, other)) for one, other in zip(GLASS[low], GLASS[low + 3])]


def outlined(cells):
    """Pixels with a black line around them, like every sign beside the hearts."""
    image = Image.new("RGBA", (ORB, ORB_HIGH))
    for x, y in cells:
        for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            if 0 <= x + dx < ORB and 0 <= y + dy < ORB_HIGH:
                image.putpixel((x + dx, y + dy), (0, 0, 0, 255))
    for at, color in cells.items():
        image.putpixel(at, (*color, 255))
    return image


def ball(warmth, turn):
    cells, (cx, cy) = {}, MIDDLE
    edge, shade, body, light, core = glass(warmth)
    far = abs(warmth - 6) / 6
    for y in range(ORB_HIGH):
        for x in range(ORB):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            if r > BALL - 1:
                continue
            lit = (-dx * 0.5 - dy) / 6  # Light from above, a little from the left.
            color = edge if r > 5.6 and lit < 0.35 or lit < -0.85 else shade if r > 5.6 or lit < -0.35 else light if lit > 0.62 else body
            # What glows inside swells and shrinks, and the further from normal the more there is of it.
            glow = r + 0.5 * math.sin(turn) + 0.4 * math.sin(2 * math.atan2(dy, dx) + turn)
            if glow < 1.2 + 2.4 * far:
                color = core
            elif glow < 2.6 + 2.4 * far and color == body:
                color = light
            cells[x, y] = color
    for x, y in ((-4, -4), (-3, -4), (-4, -3), (-3, -3), (-2, -5)):
        cells[cx + x, cy + y] = (255, 255, 255) if x + y == -8 else tuple((a + 255 * 2) // 3 for a in light)
    return cells


def flames(turn, size, bright=0):
    """Tongues from the ground up, size 1 fills the picture. They sway once in a round."""
    inside, c, floor = set(), MIDDLE[0], ORB_HIGH - 4
    for at, tall, wide, lean, phase in ((0, 17, 4.6, 1.5, 0), (-3.7, 12, 3.6, -2, 2.1), (3.8, 13, 3.5, 1.8, 4.0), (-1.8, 14.5, 3, -2.2, 5.2), (2.4, 10, 3.4, 1.8, 1.1)):
        tall = (tall + 1.3 * math.sin(turn + phase)) * size
        for y in range(1, floor + 1):
            up = (floor + 0.5 - y) / tall
            if up >= 1:
                continue
            middle = c + at + lean * up * up + 0.9 * up * math.sin(turn + phase - 4 * up)
            half = wide * (1 - up) ** 0.75
            inside.update((x, y) for x in range(1, ORB - 1) if abs(x - middle) <= half and abs(x - c) <= 7.9 - 1.6 * max(0, y - floor + 2))
    depth, rest = {}, set(inside)
    for level in range(8):
        skin = {(x, y) for x, y in rest if level == 7 or not {(x + 1, y), (x - 1, y), (x, y - 1)} <= rest}
        depth.update((at, level) for at in skin)
        rest -= skin
    return {(x, y): FLAME[min(4, (level + 1 + bright + (y > floor - 3)) // 2)] for (x, y), level in depth.items()}


def crystal(turn, size):
    """Four arms and four shorter ones between them. Light runs outward along them."""
    cells, (cx, cy) = {}, MIDDLE
    for out, side, tone in ARM:
        if out > size:
            continue
        tone = min(3, tone + (math.cos(turn - out * 0.8) > 0.6))
        for a, b in ((out, side), (out, -side)):
            for x, y in ((a, b), (-a, b), (b, a), (b, -a)):
                cells[cx + x, cy + y] = ICE[tone]
    for out in range(1, min(6, size - 1)):
        for x, y in ((out, out), (-out, out), (out, -out), (-out, -out)):
            cells[cx + x, cy + y] = ICE[(2, 2, 1, 2, 0, 0)[out] if math.cos(turn - out * 1.1) < 0.6 else 3]
    return cells


def orb(warmth, moment):
    """A ball of glass that is grey when all is well. Cold freezes it into a crystal, heat sets it on fire."""
    turn = moment / ORB_FRAMES * math.tau
    if warmth == 0:
        return outlined(crystal(turn, 8))
    if warmth == 12:
        return outlined(flames(turn, 1.05))
    image = outlined(ball(warmth, turn))
    if warmth >= 10:  # Fire behind the glass and around it.
        fire = outlined({at: color for at, color in flames(turn, 1.05 if warmth == 10 else 1.15, 2).items() if warmth == 11 or at[1] < MIDDLE[1]})
        fire.alpha_composite(image)
        image = fire
        if warmth == 11:
            front = {(x, y): color for (x, y), color in flames(turn + 2, 0.55).items() if y > 12}
            for at, color in front.items():
                image.putpixel(at, (*color, 255))
    if warmth <= 2:  # Ice on the rim, then needles out of it.
        cx, cy = MIDDLE
        needles = {}
        for i in range(8 if warmth == 1 else 0):
            a = i / 8 * math.tau
            for step in range(5, 9 if i % 2 == 0 else 8):
                needles[round(cx + math.cos(a) * step), round(cy + math.sin(a) * step)] = ICE[3 if (step + moment) % 6 == 0 else 2]
        spikes = outlined(needles)
        spikes.alpha_composite(image)
        image = spikes
        rim = {(x, y): r for x in range(ORB) for y in range(ORB_HIGH) for r in [math.hypot(x - cx, y - cy)] if 5.2 < r <= BALL - 1}
        for (x, y), r in rim.items():
            if r > 5.9 or (x * 5 + y * 3) % 4 < 3 - warmth:
                image.putpixel((x, y), (*ICE[3 if (x * 3 + y * 5 + moment) % 6 == 0 else 2 if y < cy + 2 else 1], 255))
        for at, color in needles.items():
            image.putpixel(at, (*color, 255))
    return image


def orbs():
    sheet = Image.new("RGBA", (ORB * ORB_STEPS, ORB_HIGH * ORB_FRAMES))
    for i in range(ORB_STEPS):
        for k in range(ORB_FRAMES):
            sheet.paste(orb(i, k), (i * ORB, k * ORB_HIGH))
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
