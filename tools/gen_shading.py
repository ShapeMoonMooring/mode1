#!/usr/bin/env python3
"""The strip of surroundings a vehicle's lacquer and glass mirror (textures/entity/sheen.png).

The renderer looks a reflected ray's height up in v: the zenith at the top, the horizon across the middle, the road
at the bottom. Alpha is how much of the reflection shows before the renderer's own glancing-angle factor.
"""
import os

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src/main/resources/assets/golfgti/textures/entity/sheen.png")
H = 256
W = 8

ZENITH = np.array([0.30, 0.52, 0.95])
HAZE = np.array([0.97, 0.98, 1.00])
TREES = np.array([0.13, 0.17, 0.14])
NEAR = np.array([0.40, 0.39, 0.37])
ROAD = np.array([0.10, 0.10, 0.12])


def mix(a, b, t):
    return a + (b - a) * t


def row(height):
    """Colour and alpha for a ray at this height, -1 (straight down) to 1 (straight up)."""
    if height >= 0.0:
        up = height ** 0.55
        # A band of bright haze sits on the horizon, which is what draws the line along a car's flank
        return mix(HAZE, ZENITH, up), mix(0.52, 0.20, up ** 0.8)
    down = -height
    if down < 0.035:
        return TREES, 0.58
    if down < 0.07:
        t = (down - 0.035) / 0.035
        return mix(TREES, NEAR, t), mix(0.58, 0.34, t)
    t = min(1.0, (down - 0.07) / 0.5)
    return mix(NEAR, ROAD, t ** 0.7), mix(0.34, 0.24, t)


def main():
    px = np.zeros((H, W, 4), np.uint8)
    for y in range(H):
        colour, alpha = row(1.0 - 2.0 * (y + 0.5) / H)
        px[y, :, :3] = np.round(np.clip(colour, 0, 1) * 255)
        px[y, :, 3] = round(alpha * 255)
    Image.fromarray(px, "RGBA").save(OUT)


if __name__ == "__main__":
    main()
