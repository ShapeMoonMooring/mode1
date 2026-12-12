#!/usr/bin/env python3
"""Draws what the crime content needs that is not a model: the scar overlay that survivors carry, the interrogation chair's item
model and loot table and the buried cache's blockstate. The rope, ransom note, ledger, placard, chair and cache themselves are
drawn by gen_looks.py.

Needs Pillow and numpy; run from the repository root.
"""
import json
import os

import numpy as np
from PIL import Image

ASSETS = "src/main/resources/assets/golfgti"
DATA = "src/main/resources/data/golfgti"
SIDES = ("north", "south", "east", "west", "up", "down")


def noise(x, y, seed):
    """A number from 0 to 1 for each pixel, the same on every machine."""
    h = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def clamp(v):
    return int(max(0, min(255, round(v))))


def canvas(size=16):
    return np.zeros((size, size, 4), dtype=np.uint8)


def put(img, x, y, rgb, shade=0.0, alpha=255):
    if 0 <= x < img.shape[1] and 0 <= y < img.shape[0]:
        img[y, x] = [clamp(rgb[0] + shade), clamp(rgb[1] + shade), clamp(rgb[2] + shade), alpha]


def save(img, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray(img, "RGBA").save(path)


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as out:
        json.dump(data, out, indent=2)
        out.write("\n")


# ---------------------------------------------------------------- the scar overlay

def scar():
    """Pale thin lines and dots laid over the skin of whatever creature carries them; the same all over."""
    img = np.zeros((64, 64, 4), dtype=np.uint8)
    for cy in range(0, 64, 5):
        for cx in range(0, 64, 5):
            if noise(cx, cy, 91) > 0.55:
                continue
            x, y = cx + int(noise(cx, cy, 92) * 3), cy + int(noise(cx, cy, 93) * 3)
            run = 3 + int(noise(cx, cy, 94) * 4)
            for i in range(run):
                put(img, x + i, y + i // 2, (206, 150, 140), 0, 150 - i * 12)
    return img


def main():
    save(scar(), "%s/textures/entity/wound_scar.png" % ASSETS)
    write_json("%s/models/item/interrogation_chair.json" % ASSETS, {"parent": "golfgti:block/interrogation_chair"})
    write_json("%s/loot_table/blocks/interrogation_chair.json" % DATA, {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
        {"type": "minecraft:item", "name": "golfgti:interrogation_chair"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    write_json("%s/blockstates/stash.json" % ASSETS, {"variants": {"": {"model": "golfgti:block/stash"}}})
    print("crime assets written (the items and blocks are drawn by gen_looks.py)")


if __name__ == "__main__":
    main()
