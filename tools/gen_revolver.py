#!/usr/bin/env python3
"""Builds the revolver: its model, one more with the flash at the muzzle, and the icon of its round.

It is cut from the shotgun's sheet (blued steel, walnut) and built in the shotgun's own space, with its sights on the
line of the shotgun's bead and its grip where the shotgun's wrist is: so it is held, brought up to the eye and shown
in another's hands by the same poses, and only the views that show the whole of it are laid out afresh.

Needs Pillow and numpy; run from the repository root, after gen_shotgun.py.
"""
import math
import os

import numpy as np
from PIL import Image

import item_icons

from gen_shotgun import ASSETS, BRASS, DARK, DISPLAY, SHEET, SHRINK, STEEL, WOOD, box, flash, write_json

MUZZLE = 3.0


def gun():
    e = []
    # The barrel, crossed to read as round, the shroud of the ejector rod under it and the blade of the foresight
    e.append(box(7.55, 9.35, MUZZLE, 8.45, 10.45, 11, STEEL))
    e.append(box(7.42, 9.5, MUZZLE, 8.58, 10.3, 11, STEEL))
    e.append(box(7.75, 9.65, MUZZLE - 0.03, 8.25, 10.15, MUZZLE, DARK, faces="n"))
    e.append(box(7.68, 8.6, 5.6, 8.32, 9.35, 11, STEEL))
    e.append(box(7.85, 10.45, MUZZLE + 0.3, 8.15, 10.8, MUZZLE + 1.4, BRASS))

    # The frame round the cylinder: top strap, the bridge in front, the recoil shield behind, and the bottom
    e.append(box(7.5, 10.25, 11, 8.5, 10.6, 16.4, STEEL))
    e.append(box(7.5, 7.9, 11, 8.5, 10.25, 11.5, STEEL))
    e.append(box(7.35, 7.9, 15.2, 8.65, 10.25, 16.4, STEEL))
    e.append(box(7.6, 7.7, 11.5, 8.4, 8.05, 15.2, STEEL))
    # The notch of the backsight, either side of the line to the blade
    e.append(box(7.55, 10.6, 15.7, 7.85, 10.85, 16.3, STEEL))
    e.append(box(8.15, 10.6, 15.7, 8.45, 10.85, 16.3, STEEL))

    # The cylinder, crossed, with its flutes
    e.append(box(7.05, 8.45, 11.6, 8.95, 9.9, 15.1, STEEL))
    e.append(box(7.4, 8.1, 11.6, 8.6, 10.22, 15.1, STEEL))
    e.append(box(7.03, 8.95, 12.1, 7.05, 9.4, 14.3, DARK, faces="w"))
    e.append(box(8.95, 8.95, 12.1, 8.97, 9.4, 14.3, DARK, faces="e"))

    # Hammer, trigger guard and trigger
    e.append(box(7.82, 9.7, 16.4, 8.18, 10.5, 17.1, STEEL))
    e.append(box(7.8, 6.55, 12.5, 8.2, 7.7, 12.8, STEEL))
    e.append(box(7.8, 6.55, 12.8, 8.2, 6.75, 15.3, STEEL))
    e.append(box(7.8, 6.55, 15.3, 8.2, 7.9, 15.6, STEEL))
    e.append(box(7.9, 6.95, 14.2, 8.1, 7.7, 14.45, STEEL))

    # The grip: walnut on a steel strap, raked back and widening to the butt
    e.append(box(7.55, 8.4, 16.4, 8.45, 9.7, 17.3, STEEL))
    e.append(box(7.32, 7.0, 15.6, 8.68, 8.4, 18.0, WOOD))
    e.append(box(7.32, 5.7, 16.2, 8.68, 7.0, 18.8, WOOD))
    e.append(box(7.3, 4.5, 16.9, 8.7, 5.7, 19.7, WOOD))
    e.append(box(7.26, 3.9, 17.3, 8.74, 4.5, 20.2, WOOD))
    return e


def turn(rx, ry, rz):
    """The turn the game gives a model for these three angles: about z first, then y, then x."""
    x, y, z = (math.radians(a) for a in (rx, ry, rz))
    mx = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
    my = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    mz = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return mx @ my @ mz


def centred(elements, rotation, scale):
    """A view of the whole gun at this scale, with the middle of it in the middle of the view."""
    lo = np.min([el["from"] for el in elements], axis=0)
    hi = np.max([el["to"] for el in elements], axis=0)
    middle = turn(*rotation) @ ((lo + hi) / 2 - 8.0) * scale
    return {"rotation": list(rotation), "translation": [round(float(-v), 2) for v in middle], "scale": [scale] * 3}


def cartridge():
    """A revolver round standing on its rim: the brass case and the jacketed bullet with its lead nose."""
    img = np.zeros((16, 16, 4), dtype=np.uint8)
    brass = ((236, 202, 110), (204, 164, 72), (150, 114, 42))
    copper = ((224, 140, 96), (184, 104, 66), (128, 68, 42))
    lead = ((150, 152, 158), (112, 114, 120), (78, 80, 86))
    for y in range(2, 14):
        wide = 6 if y == 13 else 2 if y == 2 else 4
        x0 = 8 - wide // 2
        for x in range(x0, x0 + wide):
            k = (x - x0) / max(1, wide - 1)
            shade = 0 if k < 0.3 else 1 if k < 0.75 else 2
            rgb = (lead if y < 4 else copper if y < 7 else brass)[shade]
            if y in (7, 12):
                rgb = tuple(int(c * 0.8) for c in rgb)
            img[y, x] = (*rgb, 255)
    return img


def main():
    item_icons.revolver_round().image().save(os.path.join(ASSETS, "textures", "item", "revolver_round.png"))
    models = os.path.join(ASSETS, "models", "item")
    elements = gun()
    display = dict(DISPLAY, gui=centred(elements, (90, -45, 90), 1.3), ground=centred(elements, (0, 0, 90), 0.8),
                   fixed=centred(elements, (0, 90, 0), 1.6))
    model = {"credit": "tools/gen_revolver.py", "texture_size": [SHEET, SHEET],
             "textures": {"0": "golfgti:item/shotgun", "particle": "golfgti:item/shotgun"},
             "elements": elements, "display": display}
    write_json(os.path.join(models, "revolver_flash.json"), dict(model, elements=elements + flash(MUZZLE + 15.0)))
    write_json(os.path.join(models, "revolver.json"), dict(model, overrides=[{"predicate": {"golfgti:flash": 1}, "model": "golfgti:item/revolver_flash"}]))
    write_json(os.path.join(models, "revolver_round.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "golfgti:item/revolver_round"}})


if __name__ == "__main__":
    main()
