"""Oil drum, traffic cone, tool chest, key cabinet, price board and roller shutter art (continues block_art)."""
import math
import random

import numpy as np

from block_art import (BRASS, N, STEEL, WALNUT, brushed, el, frame_rect, new, painted, scuff, text, text_width,
                       wood, concrete)
from pixelart import fbm, mix, ramp, rand01, tone, vnoise, WHITE

DRUM = ramp((40, 96, 176), 7)


def _drum_boxes(r, y0, y1, side):
    """The stepped octagon cross-section of radius r (6 = full) around (8, 8) as boxes of height y0..y1."""
    rows = [(5.5, 10.5, 2, 3), (4, 12, 3, 4), (3, 13, 4, 5), (2.5, 13.5, 5, 6)]
    k = r / 6.0
    out = []
    for (x0, x1, z0, z1) in rows:
        x0 = 8 - (8 - x0) * k
        x1 = 8 + (x1 - 8) * k
        za = 8 - (8 - z0) * k
        zb = 8 - (8 - z1) * k
        out.append(el((x0, y0, za, x1, y1, zb), side))
        out.append(el((x0, y0, 16 - zb, x1, y1, 16 - za), side))
    out.append(el((8 - 6 * k, y0, 8 - 2 * k, 8 + 6 * k, y1, 8 + 2 * k), side))
    return out


def oil_drum_textures():
    s = new(DRUM[3])
    X, Y = s.X, s.Y
    u = (X - 2.0) / 28.0
    prof = np.clip(0.74 - np.abs(u - 0.34) * 0.55 - (u > 0.7) * 0.04, 0.1, 1)
    s.fill(np.ones((N, N), bool), DRUM, prof)
    for y0, ln in ((0, 3), (10, 2), (14, 2), (22, 2), (29, 3)):
        for dy in range(ln):
            for x in range(32):
                idx = int(np.clip(prof[0, x] * 7 + (1.6 if dy == 0 else (-1.4 if dy == ln - 1 else 0.4)), 0, 6))
                s.px(x, y0 + dy, DRUM[idx])
    # yellow label with a drop pictogram
    base = (240, 200, 48)
    for x in range(6, 26):
        sh = prof[0, x]
        s.px(x, 12, tone(base, 0.55))
        s.px(x, 21, tone(base, -0.55))
        for y in range(13, 21):
            s.px(x, y, tone(base, (sh - 0.55) * 1.1))
    ink = (34, 36, 46)
    text(s, 12, 14, "OIL", ink)
    s.hline(10, 21, 19, ink)
    s.rect(7, 14, 8, 19, tone(base, -0.35)); s.rect(23, 14, 24, 19, tone(base, -0.35))
    # rust running down from the hoops
    for (x0, yy, ln) in ((4, 14, 6), (11, 10, 5), (27, 22, 6), (19, 22, 4), (2, 22, 5)):
        for i in range(ln):
            s.px(x0, yy + 1 + i, (150, 78, 40) if i < ln - 1 else (110, 58, 34))
            if i % 2 == 0:
                s.px(x0 + 1, yy + 1 + i, (170, 96, 52))
    for (x, y) in ((9, 26), (21, 4), (28, 18), (3, 7)):
        s.px(x, y, (180, 150, 120)); s.px(x + 1, y, (150, 78, 40))
    # top
    t = new(DRUM[1])
    d = np.hypot(X - 15.5, Y - 15.5)
    ang = np.arctan2(Y - 15.5, X - 15.5)
    lg = np.clip(-np.cos(ang + 2.3), 0, 1)
    t.fill(np.ones((N, N), bool), DRUM, 0.3)
    t.fill(d <= 16.0, DRUM, 0.3 + 0.18 * lg)
    t.fill((d > 13.4) & (d <= 15.0), DRUM, 0.8)
    t.fill((d > 15.0) & (d <= 16.5), DRUM, 0.12)
    t.fill((d > 12.2) & (d <= 13.4), DRUM, 0.1)
    t.fill(d <= 12.2, DRUM, 0.44 + 0.2 * lg)
    t.fill((d > 8.6) & (d <= 9.6), DRUM, 0.7)
    t.fill((d > 9.6) & (d <= 10.6), DRUM, 0.2)
    for (cx, cy, r) in ((11.5, 11.5, 3.2), (21.5, 20.5, 2.0)):
        dd = np.hypot(X - cx, Y - cy)
        t.fill(dd <= r + 1.0, ramp((60, 64, 74), 5), 0.1)
        t.fill(dd <= r, ramp((170, 176, 188), 6), np.clip(0.8 - (dd / r) * 0.35 - 0.05 * (X - cx) / r, 0.1, 1))
        t.fill(dd <= r - 1.4, ramp((90, 96, 108), 5), 0.4 + 0.2 * (1 - dd / r))
    t.px(11, 10, (230, 232, 238)); t.px(10, 11, (210, 214, 224))
    for (x, y) in ((8, 20), (24, 9)):
        t.px(x, y, (150, 78, 40))
    return {"oil_drum_side": s, "oil_drum_top": t}


def oil_drum_model():
    side = {"north": "side", "south": "side", "east": "side", "west": "side", "up": "top", "down": "top"}
    els = _drum_boxes(5.7, 0.0, 16.0, side)
    for (a, b) in ((0, 1.5), (14.5, 16), (7.2, 8.8)):
        els += _drum_boxes(6.0, a, b, side)
    return {"parent": "minecraft:block/block", "textures": {"side": "golfgti:block/oil_drum_side", "top": "golfgti:block/oil_drum_top",
                                                          "particle": "golfgti:block/oil_drum_side"}, "elements": els}
