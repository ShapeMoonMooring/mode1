"""Textures for the village work: the dealer's desk block and the two villager outfits.

Needs Pillow and numpy; run it with  python tools/gen_village_art.py  (or through tools/regen_all.py).
Writes into src/main/resources/assets/golfgti/.
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import block_art
import skin_chars

ASSETS = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "golfgti")


def save(img, *path):
    p = os.path.join(ASSETS, "textures", *path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p)


def desk():
    for name, sprite in block_art.desk_textures().items():
        save(sprite.image(), "block", name + ".png")
    p = os.path.join(ASSETS, "models", "block", "dealer_desk.json")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(block_art.desk_model(), f, indent=2)
        f.write("\n")


def outfit(name, jacket, shirt, accent, legs=None):
    save(skin_chars.outfit(name, jacket, shirt, accent, legs), "entity", "villager", "profession", name + ".png")


if __name__ == "__main__":
    desk()
    outfit("dealer", (30, 40, 78), (240, 240, 240), (180, 30, 40))
    outfit("mechanic", (36, 84, 160), None, (240, 140, 30), legs=(36, 84, 160))
