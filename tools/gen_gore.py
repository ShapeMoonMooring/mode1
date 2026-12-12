#!/usr/bin/env python3
"""Draws the blood that people carry: two overlays in the layout of a player's skin (the hands; then the arms, the body
and the face) and the two wound overlays. The blood on the weapons is painted by gen_melee.py, on sheets of its own.

Needs Pillow and numpy; run from the repository root.
"""
import os

import numpy as np
from PIL import Image

ASSETS = "src/main/resources/assets/golfgti"

FRESH = (150, 12, 16)
DARK = (88, 6, 10)


def noise(x, y, seed):
    """A number from 0 to 1 for each pixel, the same on every machine."""
    h = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def put(img, x, y, strength, seed):
    """One pixel of blood: darker where there is more of it."""
    if strength <= 0:
        return
    n = noise(x, y, seed + 99)
    t = min(1.0, strength) * (0.75 + 0.25 * n)
    colour = tuple(int(FRESH[i] + (DARK[i] - FRESH[i]) * min(1.0, strength * 0.8 + n * 0.3)) for i in range(3))
    img[y, x] = (*colour, int(70 + 170 * t))


def smear(img, box, seed, density, fade=None):
    """Spatter over a face of the skin. fade(x, y, w, h) scales how much there is at each place, 0 to 1."""
    x0, y0, w, h = box
    for y in range(h):
        for x in range(w):
            share = density * (fade(x, y, w, h) if fade else 1.0)
            n = noise(x0 + x, y0 + y, seed)
            if n < share:
                put(img, x0 + x, y0 + y, 0.35 + 0.65 * (1 - n / max(share, 1e-6)), seed)


# The faces of a limb four wide: outer, front, inner, back, at this corner of its block of the skin
def limb_faces(u, v):
    return [(u, v + 4, 4, 12), (u + 4, v + 4, 4, 12), (u + 8, v + 4, 4, 12), (u + 12, v + 4, 4, 12)]


RIGHT_ARM, RIGHT_SLEEVE = (40, 16), (40, 32)
LEFT_ARM, LEFT_SLEEVE = (32, 48), (48, 48)
RIGHT_LEG, RIGHT_TROUSER = (0, 16), (0, 32)
LEFT_LEG, LEFT_TROUSER = (16, 48), (0, 48)


def hands():
    """The hands and wrists: all but covered at the fingers, thinning out towards the elbow."""
    img = np.zeros((64, 64, 4), dtype=np.uint8)
    for seed, (u, v) in enumerate((RIGHT_ARM, LEFT_ARM, RIGHT_SLEEVE, LEFT_SLEEVE)):
        for face in limb_faces(u, v):
            smear(img, face, 11 + seed % 2, 1.0, lambda x, y, w, h: max(0.0, (y - 5) / 6.0) ** 1.4)
        # the underside of the fist
        smear(img, (u + 8, v, 4, 4), 13 + seed % 2, 0.9)
    return img


def body():
    """What comes with more of it: up the arms, down the front of the body and the legs, across the face."""
    img = np.zeros((64, 64, 4), dtype=np.uint8)
    for seed, (u, v) in enumerate((RIGHT_ARM, LEFT_ARM, RIGHT_SLEEVE, LEFT_SLEEVE)):
        for i, face in enumerate(limb_faces(u, v)):
            smear(img, face, 21 + seed % 2 + i, 0.5, lambda x, y, w, h: 0.35 + 0.65 * y / h)
        smear(img, (u + 4, v, 4, 4), 25 + seed % 2, 0.25)
    for u, v in ((16, 16), (16, 32)):
        # front of the body, most of it across the chest; a little on the sides and nothing on the back
        smear(img, (u + 4, v + 4, 8, 12), 31, 0.62, lambda x, y, w, h: 1.0 - 0.55 * y / h)
        smear(img, (u, v + 4, 4, 12), 32, 0.2)
        smear(img, (u + 12, v + 4, 4, 12), 33, 0.2)
    for u, v in ((0, 0), (32, 0)):
        # the face: spatter, with a run of it down one cheek
        smear(img, (u + 8, v + 8, 8, 8), 41, 0.42, lambda x, y, w, h: 1.0 if x in (1, 2) and y > 2 else 0.6)
        smear(img, (u, v + 8, 8, 8), 42, 0.12)
        smear(img, (u + 16, v + 8, 8, 8), 43, 0.12)
    for seed, (u, v) in enumerate((RIGHT_LEG, LEFT_LEG, RIGHT_TROUSER, LEFT_TROUSER)):
        smear(img, (u + 4, v + 4, 4, 12), 51 + seed % 2, 0.3, lambda x, y, w, h: 1.0 - 0.6 * y / h)
    return img


def lattice(x, y, cell, seed):
    """Noise that hangs together over about a cell's width, 0 to 1."""
    gx, gy = x / cell, y / cell
    x0, y0 = int(gx), int(gy)
    fx, fy = gx - x0, gy - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    top = noise(x0, y0, seed) * (1 - fx) + noise(x0 + 1, y0, seed) * fx
    bottom = noise(x0, y0 + 1, seed) * (1 - fx) + noise(x0 + 1, y0 + 1, seed) * fx
    return top * (1 - fy) + bottom * fy


def wound_shot():
    """Where shot has gone in: holes, each with a ring of blood round it and a run of it below. It is laid over the
    skin of whatever creature was hit, whose layout is not known, so it is the same all over."""
    img = np.zeros((64, 64, 4), dtype=np.uint8)
    for cy in range(0, 64, 4):
        for cx in range(0, 64, 4):
            if noise(cx, cy, 71) > 0.5:
                continue
            x = cx + int(noise(cx, cy, 72) * 3)
            y = cy + int(noise(cx, cy, 73) * 2)
            for dx, dy in ((-1, 0), (1, 0), (0, -1)):
                if 0 <= x + dx < 64 and 0 <= y + dy < 64 and noise(x + dx, y + dy, 74) > 0.3:
                    img[y + dy, x + dx] = (*FRESH, 190)
            for run in range(1, 2 + int(noise(cx, cy, 75) * 4)):
                if y + run < 64:
                    img[y + run, x] = (*(FRESH if run < 2 else DARK), 215 - run * 28)
            img[y, x] = (28, 2, 4, 255)
    return img


def wound_open():
    """Where it has been laid open: torn flesh, wet and dark, deepest in the middle, with bone showing here and there."""
    img = np.zeros((64, 64, 4), dtype=np.uint8)
    for y in range(64):
        for x in range(64):
            depth = lattice(x, y, 3.0, 81) * 0.75 + noise(x, y, 82) * 0.25
            if depth < 0.42:
                continue
            t = min(1.0, (depth - 0.42) / 0.36)
            wet = noise(x, y, 83)
            if t > 0.75 and wet > 0.9:
                rgb = (222, 206, 186)
            elif t > 0.55:
                rgb = (58 + 30 * wet, 4, 8)
            else:
                rgb = tuple(FRESH[i] + (DARK[i] - FRESH[i]) * t + (26 * wet if i == 0 else 0) for i in range(3))
            img[y, x] = (int(min(255, rgb[0])), int(rgb[1]), int(rgb[2]), int(150 + 105 * t))
    return img


def save(img, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray(img, "RGBA").save(path)


if __name__ == "__main__":
    save(hands(), "%s/textures/entity/blood_hands.png" % ASSETS)
    save(body(), "%s/textures/entity/blood_body.png" % ASSETS)
    save(wound_shot(), "%s/textures/entity/wound_shot.png" % ASSETS)
    save(wound_open(), "%s/textures/entity/wound_open.png" % ASSETS)
    print("gore textures written")
