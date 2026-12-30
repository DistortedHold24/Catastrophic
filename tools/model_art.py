"""Turns the Blockbench models in tools/models into what BodyRenderer reads: every face with its corners already turned
and moved into the renderer's space (x to the viewer's right, y down from the top of the head, z to the viewer)."""
import base64
import json
import math
from pathlib import Path

SOURCE = Path(__file__).resolve().parent / "models"


def corners(face, x1, y1, z1, x2, y2, z2):
    """Top left, bottom left, bottom right, top right as seen from outside, in Blockbench space."""
    return {
        "north": ((x2, y2, z1), (x2, y1, z1), (x1, y1, z1), (x1, y2, z1)),
        "south": ((x1, y2, z2), (x1, y1, z2), (x2, y1, z2), (x2, y2, z2)),
        "west": ((x1, y2, z1), (x1, y1, z1), (x1, y1, z2), (x1, y2, z2)),
        "east": ((x2, y2, z2), (x2, y1, z2), (x2, y1, z1), (x2, y2, z1)),
        "up": ((x1, y2, z1), (x1, y2, z2), (x2, y2, z2), (x2, y2, z1)),
        "down": ((x1, y1, z2), (x1, y1, z1), (x2, y1, z1), (x2, y1, z2)),
    }[face]


def turn(point, origin, degrees):
    x, y, z = (p - o for p, o in zip(point, origin))
    a, b, c = (math.radians(d) for d in degrees)
    y, z = y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a)
    x, z = x * math.cos(b) + z * math.sin(b), -x * math.sin(b) + z * math.cos(b)
    x, y = x * math.cos(c) - y * math.sin(c), x * math.sin(c) + y * math.cos(c)
    return x + origin[0], y + origin[1], z + origin[2]


def convert(name, assets):
    model = json.loads((SOURCE / f"{name}.bbmodel").read_text(encoding="utf8"))
    elements = {element["uuid"]: element for element in model["elements"]}
    names = {group["uuid"]: group["name"] for group in model.get("groups", [])}
    size = model["resolution"]["width"]
    parts = {}
    for group in model["outliner"]:
        faces = []
        for child in group["children"]:
            cube = elements[child]
            grow = cube.get("inflate", 0)
            low = [v - grow for v in cube["from"]]
            high = [v + grow for v in cube["to"]]
            for side, face in cube["faces"].items():
                if face.get("texture") is None:
                    continue
                numbers = []
                for corner in corners(side, *low, *high):
                    x, y, z = turn(corner, cube.get("origin", (0, 0, 0)), cube.get("rotation", (0, 0, 0)))
                    numbers += [round(-x, 3), round(32 - y, 3), round(-z, 3)]
                faces.append(numbers + [round(v / size, 5) for v in face["uv"]])
        parts[group.get("name") or names[group["uuid"]]] = faces
    (assets / "body").mkdir(parents=True, exist_ok=True)
    (assets / f"body/{name}.json").write_text(json.dumps(parts, separators=(",", ":")) + "\n", encoding="utf8", newline="\n")
    texture = model["textures"][0]["source"].split(",", 1)[1]
    (assets / f"textures/body/{name}.png").write_bytes(base64.b64decode(texture))
    return sum(len(faces) for faces in parts.values())


def write(assets):
    (assets / "textures/body").mkdir(parents=True, exist_ok=True)
    return {name: convert(name, assets) for name in ("skeleton", "organs")}
