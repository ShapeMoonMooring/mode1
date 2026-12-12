#!/usr/bin/env python3
"""Builds the stick of dynamite: its sheet, the stick as it lies in a box, and one model for each length of the fuse
as it burns down, each of those twice over with the spark at the end of the fuse turned, so that it flickers.

The stick stands along y, eight-sided: four slabs crossed, of which only the narrow ends and the caps are drawn.

Needs Pillow and numpy; run from the repository root.
"""
import json
import math
import os

import numpy as np
from PIL import Image

ASSETS = "src/main/resources/assets/golfgti"
SHEET = 32
STAGES = 6
BOTTOM, TOP = 3.0, 12.0
# Half the width across the flats, and half the width of one flat of an eight-sided stick that wide
HALF = 1.3
FLAT = HALF * math.tan(math.radians(22.5))
FUSE = 3.6


def noise(x, y, seed):
    """A number from 0 to 1 for each pixel, the same on every machine."""
    h = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def clamp(v):
    return int(max(0, min(255, round(v))))


def sheet():
    img = np.zeros((SHEET, SHEET, 4), dtype=np.uint8)

    def put(x, y, rgb, a=255):
        img[y, x] = (clamp(rgb[0]), clamp(rgb[1]), clamp(rgb[2]), a)

    # The wrapper, 16 by 16: waxed red paper, creased where it is folded in at the ends, with the maker's band
    for y in range(16):
        for x in range(16):
            b = 0.86 + 0.2 * noise(x, y, 1) + 0.08 * noise(x // 3, y // 2, 2)
            rgb = (176 * b, 34 * b, 28 * b)
            if y in (0, 15):
                rgb = (118 * b, 20 * b, 18 * b)
            elif y in (1, 14) and noise(x, y, 3) > 0.4:
                rgb = (140 * b, 24 * b, 20 * b)
            if 6 <= y <= 10:
                rgb = (226 * b, 210 * b, 168 * b)
                if y in (6, 10):
                    rgb = (58, 40, 30)
                elif y == 8 and x % 16 in (1, 2, 4, 5, 6, 8, 10, 11, 13, 14):
                    # Lettering, as much of it as two pixels a side will carry
                    rgb = (46, 30, 26)
            # The seam of the wrapper down one side
            if x == 15 and not 6 <= y <= 10:
                rgb = tuple(c * 0.78 for c in rgb)
            # Faceted wax highlights, gold rules framing the printed band.
            shade = (0.78, 0.91, 1.03, 1.16, 1.30, 1.12, 1.05, 1.0,
                     0.97, 0.94, 0.87, 0.81, 0.76, 0.71, 0.85, 0.70)[x]
            if y in (5, 11):
                rgb = (239, 170, 64)
            elif x == 4 and y in (2, 3, 12, 13):
                rgb = (246, 98, 58)
            put(x, y, tuple(c * shade for c in rgb))
    # The ends, 8 by 8 at (16, 0): the paper folded over and pressed in
    for y in range(8):
        for x in range(8):
            far = math.hypot(x - 3.5, y - 3.5) / 4.0
            b = 0.7 + 0.25 * noise(x, y, 5) - 0.2 * (far < 0.35)
            put(16 + x, y, (150 * b, 30 * b, 24 * b))
    # The fuse, 8 by 8 at (16, 8): white cord with a black thread wound round it
    for y in range(8):
        for x in range(8):
            b = 0.82 + 0.18 * noise(x, y, 7)
            rgb = (214 * b, 206 * b, 186 * b)
            if (x + y) % 4 == 0:
                rgb = (60, 56, 52)
            put(16 + x, 8 + y, rgb)
    # The end of the fuse where it burns, 4 by 4 at (24, 0)
    for y in range(4):
        for x in range(4):
            hot = noise(x, y, 9)
            put(24 + x, y, (255, 120 + 120 * hot, 30 + 150 * hot * hot))
    # Two sparks, 8 by 8 each at (0, 16) and (8, 16): the same star, turned
    for which in range(2):
        for y in range(8):
            for x in range(8):
                ox, oy = x - 3.5, y - 3.5
                far = math.hypot(ox, oy) / 4.0
                rays = 0.55 + 0.45 * math.cos(4 * math.atan2(oy, ox) + which * math.pi / 2 + 0.3)
                heat = 1.25 * (1 - far / max(0.2, rays)) + 0.25 * noise(x, y, 11 + which) - 0.1
                if heat > 0.15:
                    t = min(1.0, heat)
                    put(which * 8 + x, 16 + y, (255, 170 + 85 * t, 60 + 190 * t * t), clamp(140 + 160 * t))
    return img


def uv(x0, y0, x1, y1):
    """Pixels of the sheet to the 0..16 a model counts in."""
    k = 16.0 / SHEET
    return [round(x0 * k, 4), round(y0 * k, 4), round(x1 * k, 4), round(y1 * k, 4)]


def stick():
    e = []
    cap = {"uv": uv(16, 0, 24, 8), "texture": "#0"}
    # Flats 0 and 4 are the ends of the slab that lies along x, 2 and 6 of the one along z, the rest of the two set askew
    for turn, flats, axis in ((0, (0, 4), "x"), (0, (2, 6), "z"), (45, (1, 5), "x"), (-45, (7, 3), "x")):
        a, b = (HALF, FLAT) if axis == "x" else (FLAT, HALF)
        sides = ("east", "west") if axis == "x" else ("south", "north")
        faces = {side: {"uv": uv(flat * 2, 0, flat * 2 + 2, 16), "texture": "#0"} for side, flat in zip(sides, flats)}
        faces["up"] = cap
        faces["down"] = cap
        el = {"from": [round(8 - a, 4), BOTTOM, round(8 - b, 4)], "to": [round(8 + a, 4), TOP, round(8 + b, 4)], "faces": faces}
        if turn:
            el["rotation"] = {"origin": [8, 8, 8], "axis": "y", "angle": turn}
        e.append(el)
    return e


def fuse(length, spark=None):
    """The fuse standing out of the top, leaning; with a spark, the end of it burning."""
    lean = {"origin": [8, TOP, 8], "axis": "z", "angle": -22.5}
    cord = {"uv": uv(16, 8, 18, 8 + min(8, length * 2.2)), "texture": "#0"}
    end = {"uv": uv(16, 8, 18, 10), "texture": "#0"}
    e = [{"from": [7.75, TOP - 0.2, 7.75], "to": [8.25, round(TOP + length, 3), 8.25], "rotation": lean,
          "faces": {"north": cord, "south": cord, "east": cord, "west": cord, "up": end}}]
    if spark is not None:
        tip = round(TOP + length, 3)
        hot = {"uv": uv(24, 0, 28, 4), "texture": "#0"}
        e.append({"from": [7.7, tip - 0.25, 7.7], "to": [8.3, tip + 0.3, 8.3], "rotation": lean, "shade": False,
                  "faces": {side: hot for side in ("north", "south", "east", "west", "up")}})
        star = {"uv": uv(spark * 8, 16, spark * 8 + 8, 24), "texture": "#0"}
        e.append({"from": [6.2, tip - 1.6, 8], "to": [9.8, tip + 2.0, 8], "rotation": lean, "shade": False, "faces": {"north": star, "south": star}})
        e.append({"from": [8, tip - 1.6, 6.2], "to": [8, tip + 2.0, 9.8], "rotation": lean, "shade": False, "faces": {"east": star, "west": star}})
    return e


DISPLAY = {
    "firstperson_righthand": {"rotation": [0, 0, -8], "translation": [0, 3.2, 0.5], "scale": [0.8, 0.8, 0.8]},
    "firstperson_lefthand": {"rotation": [0, 0, 8], "translation": [0, 3.2, 0.5], "scale": [0.8, 0.8, 0.8]},
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 1.2, 0.8], "scale": [0.7, 0.7, 0.7]},
    "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 1.2, 0.8], "scale": [0.7, 0.7, 0.7]},
    "gui": {"rotation": [20, 30, -40], "translation": [0.6, -0.8, 0], "scale": [1.15, 1.15, 1.15]},
    "ground": {"rotation": [0, 0, 90], "translation": [0, -1.5, 0], "scale": [0.6, 0.6, 0.6]},
    "fixed": {"rotation": [0, 0, -45], "translation": [0.6, -0.6, 0], "scale": [1.2, 1.2, 1.2]},
}


def write_json(path, data):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=1)
        f.write("\n")


def main():
    Image.fromarray(sheet(), "RGBA").save(os.path.join(ASSETS, "textures", "item", "dynamite.png"))
    models = os.path.join(ASSETS, "models", "item")
    base = {"credit": "tools/gen_dynamite.py", "texture_size": [SHEET, SHEET],
            "textures": {"0": "golfgti:item/dynamite", "particle": "golfgti:item/dynamite"}, "display": DISPLAY}
    overrides = []
    for stage in range(STAGES):
        length = FUSE - (FUSE - 0.5) * stage / (STAGES - 1)
        # golfgti:burn is 0 for a stick not lit, and from 0.05 to 1 as a lit one burns down
        at = round(0.05 + 0.95 * stage / STAGES, 4)
        for spark, letter in enumerate("ab"):
            name = "dynamite_lit%d%s" % (stage, letter)
            write_json(os.path.join(models, name + ".json"), dict(base, elements=stick() + fuse(length, spark)))
            predicate = {"golfgti:burn": at}
            if spark:
                predicate["golfgti:flicker"] = 1
            overrides.append({"predicate": predicate, "model": "golfgti:item/" + name})
    write_json(os.path.join(models, "dynamite.json"), dict(base, elements=stick() + fuse(FUSE), overrides=overrides))


if __name__ == "__main__":
    main()
