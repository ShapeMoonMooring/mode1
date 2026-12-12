#!/usr/bin/env python3
"""Builds the machete, the fire axe and the sledgehammer as models of their own, each with a sheet of its own and a
second sheet with blood on the working end, which the golfgti:bloody override picks.

Each weapon is built standing up, the grip at the foot and the head at the top, 2 texels to a unit, the cutting
edge towards -x and the flat of the blade (or the thickness of the haft) along z. The sheets are laid out by where a
thing is on the weapon, not box by box: a point on the weapon is the same pixel on every box that shows it, so the
bevel of the blade, the rivets and the wear are painted where they belong, and the boxes only say what is solid.

In a hand the weapons sit exactly where the flat icons they replace did: the display transforms are the vanilla
handheld ones turned a quarter of a right angle, because those icons ran from the lower left corner to the upper
right, and the weapon is built a quarter turn from that, standing. The grip is kept on the same line in space by
moving the translation along the weapon whenever a weapon is drawn at another scale.

Needs Pillow and numpy; run from the repository root.
"""
import json
import math
import os

import numpy as np
from PIL import Image

import weapon_art

ASSETS = "src/main/resources/assets/golfgti"
PX = 2  # texels to a unit
SIZE = 64
FRESH = (150, 12, 16)
DARK = (88, 6, 10)

FACES = ("north", "south", "east", "west", "up", "down")
LETTER = {"n": "north", "s": "south", "e": "east", "w": "west", "u": "up", "d": "down"}


# ---------------------------------------------------------------- numbers

def noise(x, y, seed):
    """A number from 0 to 1 for each pixel, the same on every machine."""
    h = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def tex(a):
    """The texel a coordinate falls in."""
    return int(math.floor(a * PX + 1e-6))


def smooth(a, b, seed, cell):
    """Noise that varies smoothly over `cell` units."""
    fa, fb = a / cell, b / cell
    ia, ib = int(math.floor(fa)), int(math.floor(fb))
    ta, tb = fa - ia, fb - ib
    ta, tb = ta * ta * (3 - 2 * ta), tb * tb * (3 - 2 * tb)
    n00, n10 = noise(ia, ib, seed), noise(ia + 1, ib, seed)
    n01, n11 = noise(ia, ib + 1, seed), noise(ia + 1, ib + 1, seed)
    return (n00 * (1 - ta) + n10 * ta) * (1 - tb) + (n01 * (1 - ta) + n11 * ta) * tb


def mix(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(c1[i] + (c2[i] - c1[i]) * t for i in range(3))


def mul(c, k):
    return tuple(v * k for v in c)


def add(c, d):
    return tuple(v + d for v in c)


def clamp(v):
    return int(max(0, min(255, round(v))))


# ---------------------------------------------------------------- the sheet

class Mat:
    """A material: something that says what colour any point of any face is, and where the weapon is bloody."""

    def __init__(self, name, paint, blood=None, share=False):
        self.name, self.paint, self.blood, self.share = name, paint, blood, share
        self.ext = {}
        self.region = {}

    def key(self, face):
        """With share, one side of the weapon is painted like the other, and the two use the same pixels."""
        pairs = {"north": "south", "west": "east"}
        if self.share == "nsud":
            pairs = {"north": "south", "down": "up"}
        elif self.share == "ns":
            pairs = {"north": "south"}
        return pairs.get(face, face) if self.share else face

    def use(self, face, a0, a1, b0, b1):
        face = self.key(face)
        old = self.ext.get(face)
        self.ext[face] = [a0, a1, b0, b1] if old is None else [min(old[0], a0), max(old[1], a1), min(old[2], b0), max(old[3], b1)]


def axes(face, f, t):
    """The two coordinates a face runs along: (a0, a1, b0, b1). b is height, except on the top and bottom, where it is z."""
    if face in ("north", "south"):
        return f[0], t[0], f[1], t[1]
    if face in ("east", "west"):
        return f[2], t[2], f[1], t[1]
    return f[0], t[0], f[2], t[2]


class Model:
    def __init__(self):
        self.boxes = []

    def box(self, f, t, mat, skip="", rot=None, mats=None):
        """A block from f to t. skip lists the faces nobody can see (n, s, e, w, u, d); mats gives a face another material."""
        self.boxes.append((tuple(f), tuple(t), mat, skip, rot, mats or {}))

    def build(self, blood):
        """The elements, and the sheet painted clean or bloody."""
        mats = []
        for f, t, mat, skip, rot, over in self.boxes:
            for letter, face in LETTER.items():
                if letter in skip:
                    continue
                m = over.get(letter, mat)
                m.use(face, *axes(face, f, t))
                if m not in mats:
                    mats.append(m)
        cells = []
        for m in mats:
            for face, (a0, a1, b0, b1) in m.ext.items():
                w, h = max(1, math.ceil((a1 - a0) * PX - 1e-6)), max(1, math.ceil((b1 - b0) * PX - 1e-6))
                cells.append((h, w, m, face))
        cells.sort(key=lambda c: (-c[0], -c[1], c[2].name, c[3]))
        # Each piece goes where the pieces already laid are lowest
        skyline = [0] * SIZE
        for h, w, m, face in cells:
            best = None
            for x in range(0, SIZE - w - 1):
                top = max(skyline[x:x + w + 2])
                if best is None or top < best[0]:
                    best = (top, x)
            if best is None or best[0] + h + 2 > SIZE:
                raise SystemExit("the sheet is too small for %s %s" % (m.name, face))
            top, x = best
            m.region[face] = (x + 1, top + 1, w, h)
            for i in range(x, x + w + 2):
                skyline[i] = top + h + 2

        img = np.zeros((SIZE, SIZE, 4), dtype=np.uint8)
        for h, w, m, face in cells:
            rx, ry, _, _ = m.region[face]
            a0, a1, b0, b1 = m.ext[face]
            for j in range(h):
                for i in range(w):
                    a = a0 + (i + 0.5) / PX
                    b = (b1 - (j + 0.5) / PX) if face not in ("up", "down") else (b0 + (j + 0.5) / PX)
                    rgb = m.paint(face, a, b)
                    img[ry + j, rx + i] = (clamp(rgb[0]), clamp(rgb[1]), clamp(rgb[2]), 255)
            patch = img[ry:ry + h, rx:rx + w]
            weapon_art.finish(patch, m.name)
            if blood and m.blood is not None:
                for j in range(h):
                    for i in range(w):
                        a = a0 + (i + 0.5) / PX
                        b = (b1 - (j + 0.5) / PX) if face not in ("up", "down") else (b0 + (j + 0.5) / PX)
                        rgb = m.blood(face, a, b, tuple(map(int, patch[j, i, :3])))
                        patch[j, i, :3] = tuple(map(clamp, rgb))
        # A border of its own pixels round each piece, so that nothing from the next one bleeds in at a distance
        for h, w, m, face in cells:
            rx, ry, _, _ = m.region[face]
            img[ry - 1, rx:rx + w] = img[ry, rx:rx + w]
            img[ry + h, rx:rx + w] = img[ry + h - 1, rx:rx + w]
            img[ry - 1:ry + h + 1, rx - 1] = img[ry - 1:ry + h + 1, rx]
            img[ry - 1:ry + h + 1, rx + w] = img[ry - 1:ry + h + 1, rx + w - 1]

        def px(m, face, a, b):
            face = m.key(face)
            rx, ry, w, h = m.region[face]
            a0, a1, b0, b1 = m.ext[face]
            col = rx + (a - a0) * PX
            row = ry + ((b1 - b) * PX if face not in ("up", "down") else (b - b0) * PX)
            return col, row

        elements = []
        k = 16.0 / SIZE
        for f, t, mat, skip, rot, over in self.boxes:
            faces = {}
            for letter, face in LETTER.items():
                if letter in skip:
                    continue
                m = over.get(letter, mat)
                if face == "south":
                    u0, v0 = px(m, face, f[0], t[1]); u1, v1 = px(m, face, t[0], f[1])
                elif face == "north":
                    u0, v0 = px(m, face, t[0], t[1]); u1, v1 = px(m, face, f[0], f[1])
                elif face == "west":
                    u0, v0 = px(m, face, f[2], t[1]); u1, v1 = px(m, face, t[2], f[1])
                elif face == "east":
                    u0, v0 = px(m, face, t[2], t[1]); u1, v1 = px(m, face, f[2], f[1])
                elif face == "up":
                    u0, v0 = px(m, face, f[0], f[2]); u1, v1 = px(m, face, t[0], t[2])
                else:
                    u0, v0 = px(m, face, f[0], t[2]); u1, v1 = px(m, face, t[0], f[2])
                faces[face] = {"uv": [round(u0 * k, 4), round(v0 * k, 4), round(u1 * k, 4), round(v1 * k, 4)], "texture": "#0"}
            el = {"from": [round(v, 4) for v in f], "to": [round(v, 4) for v in t]}
            if rot:
                el["rotation"] = {"angle": rot[1], "axis": rot[0], "origin": list(rot[2])}
            el["faces"] = faces
            elements.append(el)
        return elements, img


# ---------------------------------------------------------------- blood

def splash(a, b, chance, seed, cell=0.9):
    """Whether this pixel is under blood, given how likely the place is to be."""
    ragged = (noise(tex(a), tex(b), seed + 3) - 0.5) * 0.3
    return smooth(a, b, seed, cell) + ragged > 0.5 + (0.5 - chance) * 0.9


def red(a, b, seed, rgb):
    n = noise(tex(a), tex(b), seed + 5)
    base = mix(DARK, FRESH, n * 0.9 + 0.1 * smooth(a, b, seed + 9, 3.0))
    if n > 0.93:
        base = (196, 36, 38)
    return base


def bloodied(chance_of, seed):
    """A blood function from a function that says how likely each place is to be bloody, 0 to 1."""
    def blood(face, a, b, rgb):
        p = chance_of(face, a, b)
        if p <= 0:
            return rgb
        if splash(a, b, p, seed):
            return red(a, b, seed, rgb)
        # a darker stain round the splash
        if splash(a, b, p * 0.85, seed + 1) and noise(tex(a), tex(b), seed + 2) > 0.45:
            return mix(rgb, DARK, 0.55)
        return rgb
    return blood


# ---------------------------------------------------------------- machete

BLADE = [(5.5, 7.5, 6.7), (7.5, 9.5, 6.5), (9.5, 11.5, 6.3), (11.5, 13.5, 6.1), (13.5, 15.5, 5.9), (15.5, 17.5, 5.7),
         (17.5, 19.5, 5.5), (19.5, 20.7, 5.6), (20.7, 21.7, 6.2), (21.7, 22.5, 7.2), (22.5, 23.1, 8.3), (23.1, 23.5, 9.0)]
SPINE = 9.3
BEVEL = 0.9


def edge_at(b):
    for y0, y1, x in BLADE:
        if b <= y1:
            return x
    return BLADE[-1][2]


def machete_blade(face, a, b):
    ia, ib = tex(a), tex(b)
    if face in ("up", "down"):
        return mix((176, 182, 192), (138, 144, 156), noise(ia, ib, 3) * 0.7)
    if face in ("east", "west"):
        # the edge seen end on, and the thickness of the grind
        return (236, 240, 246) if (face == "west" and a > 7.9) else (188, 193, 202)
    xe = edge_at(b)
    t = a - xe
    side = 0 if face == "south" else -7
    if t < 0.4:
        c = (232, 236, 242)
        if noise(ia, ib // 2, 17) > 0.93:
            c = (150, 156, 166)  # a nick
        return add(c, side)
    if t < BEVEL:
        k = (t - 0.4) / (BEVEL - 0.4)
        c = mix((214, 219, 226), (172, 178, 188), k)
        c = add(c, (noise(ia, ib // 5, 21) - 0.5) * 12)
        return add(c, side)
    f = (t - BEVEL) / max(0.1, SPINE - xe - BEVEL)
    base = mix((176, 184, 198), (132, 140, 156), f ** 1.4)
    base = add(base, 22 * max(0.0, 1 - abs(f - 0.3) * 6))  # the band of light down the flat
    if abs(f - 0.62) < 0.045:
        base = add(base, -22)  # the fuller
    base = add(base, (noise(ia, ib // 6, 23) - 0.5) * 16)
    if noise(ia * 3 + ib // 5, ib // 3, 29) > 0.945:
        base = add(base, 24)  # a scratch
    # the rust that creeps up from the guard
    if b < 7.5 and smooth(a, b, 31, 0.9) + (7.5 - b) * 0.2 > 0.95:
        base = mix(base, (120, 82, 54), 0.5)
    return add(base, side)


def machete_spine(face, a, b):
    ia, ib = tex(a), tex(b)
    if face in ("up", "down"):
        return (96, 100, 110)
    base = (124, 130, 144) if face != "east" else (98, 104, 118)
    return add(base, (noise(ia, ib // 4, 41) - 0.5) * 12 + (10 if face == "south" and a < 9.5 else 0))


def wood_dark(face, a, b):
    ia, ib = tex(a), tex(b)
    if face in ("up", "down"):
        return (44, 28, 18)
    grain = noise(ia, ib // 5, 51) * 0.6 + noise(ia * 2, ib // 2, 52) * 0.4
    base = mix((52, 32, 21), (92, 58, 36), grain)
    if face in ("south", "north"):
        round_off = abs(a - 8.0)
        base = mul(base, 1.0 - max(0.0, round_off - 0.6) * 0.45 + 0.12)
        for ry in (-0.8, 1.2, 3.2):  # the pins show through as a ring of lighter wood and a dark seat
            d = math.hypot(a - 8.0, b - ry)
            if d < 0.55:
                base = (40, 26, 18)
            elif d < 0.8:
                base = add(base, 14)
    else:
        base = mul(base, 0.7)
    return base


def brass(face, a, b):
    ia, ib = tex(a), tex(b)
    base = (206, 164, 66) if (ia + ib) % 2 == 0 else (232, 192, 92)
    if face == "up":
        base = (246, 214, 120)
    return add(base, (noise(ia, ib, 61) - 0.5) * 14)


def iron(face, a, b):
    ia, ib = tex(a), tex(b)
    base = (68, 70, 80)
    if face == "up":
        base = (112, 116, 126)
    elif face in ("east", "west"):
        base = (54, 56, 64)
    base = add(base, (noise(ia, ib, 71) - 0.5) * 16)
    if face in ("south", "north") and b > 5.2 and b < 5.6:
        base = add(base, 18)
    if noise(ia, ib, 72) > 0.95:
        base = add(base, 28)
    return base


def cord(face, a, b):
    ia, ib = tex(a), tex(b)
    return mix((120, 94, 58), (176, 148, 98), 1.0 if (ib + (ia & 1)) % 2 == 0 else 0.0)


def machete_blood(face, a, b):
    if b < 8.0:
        return 0.0
    p = (b - 8.0) / 15.0
    if face in ("south", "north"):
        # runs down from the edge, and over the flat near the tip
        edge = max(0.0, 1.0 - (a - edge_at(b)) / 2.2)
        streak = 0.5 if noise(tex(a), tex(b) // 7, 81) > 0.7 else 0.0
        return min(1.0, p * 0.9 + edge * 0.45 * (p + 0.2) + streak * p)
    return p * 0.9


def handle_blood(face, a, b):
    return 0.45 if (b > 2.6 and face in ("south", "north", "up")) else 0.0


def machete():
    steel = Mat("blade", machete_blade, bloodied(machete_blood, 101))
    spine = Mat("spine", machete_spine, bloodied(lambda f, a, b: machete_blood(f, a, b) * 0.6, 102))
    wood = Mat("wood", wood_dark, bloodied(lambda f, a, b: 0.5 if b > 3.1 else 0.0, 103))
    rivet = Mat("rivet", brass)
    guard = Mat("guard", iron, bloodied(lambda f, a, b: 0.45 if f in ("up", "south", "north") else 0.0, 104), share=True)
    thread = Mat("cord", cord, share=True)
    m = Model()
    # lanyard cap with the hole through it, then the cord
    m.box((6.5, -3.0, 6.8), (7.6, -2.0, 9.2), guard, skip="u")
    m.box((8.4, -3.0, 6.8), (9.5, -2.0, 9.2), guard, skip="u")
    m.box((7.6, -3.0, 6.8), (8.4, -2.7, 9.2), guard, skip="u")
    m.box((7.6, -2.3, 6.8), (8.4, -2.0, 9.2), guard, skip="d")
    m.box((7.86, -4.7, 7.86), (8.14, -2.5, 8.14), thread, skip="u")
    m.box((7.7, -5.2, 7.7), (8.3, -4.6, 8.3), thread)
    # the tang between two scales, and the pins
    m.box((7.1, -2.0, 7.55), (8.9, 4.6, 8.45), guard, skip="sn")
    m.box((7.0, -2.0, 8.45), (9.0, 4.2, 9.3), wood)
    m.box((7.0, -2.0, 6.7), (9.0, 4.2, 7.55), wood)
    for y in (-0.8, 1.2, 3.2):
        m.box((7.65, y - 0.35, 9.3), (8.35, y + 0.35, 9.45), rivet, skip="d")
        m.box((7.65, y - 0.35, 6.55), (8.35, y + 0.35, 6.7), rivet, skip="d")
    # the guard, and the finger stop on the edge side
    m.box((6.5, 4.4, 7.3), (9.4, 5.3, 8.7), guard)
    m.box((5.9, 4.4, 7.55), (6.5, 5.6, 8.45), guard)
    # the blade: slabs, the bevel a thinner strip along the edge of each, and the spine on top
    for y0, y1, xe in BLADE:
        inner = xe + BEVEL
        if inner < SPINE - 0.3:
            m.box((inner, y0, 7.4), (SPINE - 0.2, y1, 8.6), steel, skip="e")
        m.box((xe, y0, 7.75), (min(inner, SPINE - 0.2), y1, 8.25), steel)
    m.box((SPINE - 0.4, 5.4, 7.25), (SPINE + 0.2, 23.2, 8.75), spine)
    return m


# ---------------------------------------------------------------- fire axe

def hickory(face, a, b):
    ia, ib = tex(a), tex(b)
    if face in ("up", "down"):
        # end grain: rings round the middle of the haft
        d = math.hypot(a - 9.0, b - 8.0) * 3.2
        ring = 0.5 + 0.5 * math.sin(d * 2.4 + smooth(a, b, 91, 0.8) * 2)
        return mix((150, 104, 60), (194, 146, 92), ring)
    grain = noise(ia, ib // 6, 92) * 0.55 + noise(ia * 2 + 1, ib // 3, 93) * 0.45
    base = mix((146, 100, 58), (200, 152, 96), grain)
    base = add(base, (smooth(a, b, 94, 4.0) - 0.5) * 22)
    if face in ("east", "west"):
        base = mul(base, 0.78)
    elif a < 8.2:
        base = mul(base, 1.0)
    if noise(ia, ib // 2, 95) > 0.95:
        base = mul(base, 0.78)  # a pore
    return base


def rubber(face, a, b):
    ia, ib = tex(a), tex(b)
    base = (36, 38, 46)
    if ib % 4 == 0:
        base = (58, 60, 70)  # the ribs
    if face in ("east", "west"):
        base = mul(base, 0.8)
    if face in ("up", "down"):
        base = (30, 32, 38)
    return add(base, (noise(ia, ib, 111) - 0.5) * 10)


def axe_red(face, a, b):
    ia, ib = tex(a), tex(b)
    if face in ("south", "north"):
        base = mix((152, 22, 22), (206, 44, 38), (b - 13.0) / 10.0 + (noise(ia, ib // 4, 121) - 0.5) * 0.3)
        if face == "north":
            base = mul(base, 0.9)
        if b > 20.6:
            base = add(base, 14)  # the light along the top
    elif face == "up":
        base = (222, 66, 56)
    elif face == "down":
        base = (118, 16, 18)
    else:
        base = (146, 20, 22) if face == "west" else (120, 16, 18)
    # worn paint: chips down to the steel, most where it has been struck
    chips = 0.965 - 0.07 * max(0.0, (6.5 - a) / 3.0) - 0.04 * max(0.0, (a - 12.0))
    if noise(ia, ib, 122) > chips:
        return (160, 164, 172) if noise(ia, ib, 123) > 0.4 else (104, 106, 114)
    if smooth(a, b, 124, 1.4) > 0.78 and noise(ia, ib, 125) > 0.5:
        base = add(base, 22)  # scuffed pale
    return add(base, (noise(ia, ib, 126) - 0.5) * 10)


def steel(face, a, b):
    ia, ib = tex(a), tex(b)
    base = mix((150, 156, 166), (206, 212, 220), noise(ia // 2, ib, 131))
    if face in ("up", "down"):
        base = (214, 220, 228)
    elif face in ("east", "west"):
        base = (226, 230, 238)
    elif a < 4.1 or a > 12.9:
        base = add(base, 22)
    if noise(ia, ib // 2, 132) > 0.93:
        base = add(base, -40)
    return add(base, (noise(ia, ib, 133) - 0.5) * 10)


def wedge(face, a, b):
    return add((52, 54, 62), (noise(tex(a), tex(b), 141) - 0.5) * 16)


def axe_blood(face, a, b):
    if face in ("east", "west", "up", "down") or True:
        # the bit and the cheek behind it, and the end of the pick
        near = max(0.0, 1.0 - (a - 3.4) / 3.6)
        pick = max(0.0, (a - 11.4) / 2.0)
        fall = 1.0 if face != "down" else 0.6
        return min(1.0, (near * 1.1 + pick * 0.9) * fall + (0.12 if noise(tex(a), tex(b) // 5, 151) > 0.8 else 0.0) * near)
    return 0.0


def fire_axe():
    wood = Mat("hickory", hickory, bloodied(lambda f, a, b: 0.4 if (b > 11 and a < 9.4) else 0.0, 161), share=True)
    grip = Mat("grip", rubber, share=True)
    paint = Mat("paint", axe_red, bloodied(axe_blood, 162))
    bare = Mat("steel", steel, bloodied(lambda f, a, b: min(1.0, axe_blood(f, a, b) * 1.3), 163))
    tip = Mat("pick", steel, bloodied(lambda f, a, b: min(1.0, axe_blood(f, a, b) * 1.3), 163))
    pin = Mat("wedge", wedge, share=True)
    m = Model()
    m.box((6.7, -4.2, 6.7), (9.3, -3.0, 9.3), wood)
    m.box((6.8, -3.0, 6.8), (9.2, 3.6, 9.2), grip)
    m.box((6.7, 3.6, 6.7), (9.3, 4.3, 9.3), grip)
    # the haft leans a little further to the back as it goes up, in steps of a quarter unit
    steps = [(3.4, 6.0, 8.0), (5.7, 8.4, 8.25), (8.1, 10.8, 8.5), (10.5, 13.2, 8.75), (12.9, 21.1, 9.0)]
    for y0, y1, xc in steps:
        m.box((xc - 1.0, y0, 7.05), (xc + 1.0, y1, 8.95), wood)
    m.box((8.0, 21.0, 7.1), (10.0, 21.8, 8.9), wood)
    m.box((8.7, 21.8, 7.0), (9.3, 22.05, 9.0), pin)
    # the head: eye, then the bit fanning out to the front and the pick curving down to the back
    m.box((7.5, 14.6, 6.65), (10.5, 21.0, 9.35), paint)
    m.box((7.3, 14.0, 6.45), (10.7, 14.6, 9.55), paint)
    for x0, x1, y0, y1, hz, mat in [(6.3, 7.5, 14.2, 21.4, 1.15, paint), (5.2, 6.3, 13.7, 21.9, 0.9, paint),
                                    (4.4, 5.2, 13.3, 22.3, 0.75, paint), (3.7, 4.4, 13.0, 22.6, 0.5, bare),
                                    (3.4, 3.7, 12.9, 22.7, 0.25, bare)]:
        m.box((x0, y0, 8.0 - hz), (x1, y1, 8.0 + hz), mat)
    for x0, x1, y0, y1, hz, mat in [(10.5, 11.6, 15.4, 19.6, 1.2, paint), (11.6, 12.6, 14.6, 18.4, 0.9, paint),
                                    (12.6, 13.4, 13.9, 16.6, 0.6, tip), (13.4, 13.9, 13.4, 15.0, 0.35, tip)]:
        m.box((x0, y0, 8.0 - hz), (x1, y1, 8.0 + hz), mat)
    return m


# ---------------------------------------------------------------- sledgehammer

def tape(face, a, b):
    ia, ib = tex(a), tex(b)
    if face in ("up", "down"):
        return (44, 44, 50)
    # electrician's tape wound on at a slant, in a dark and a lighter turn
    turn = ((ia * 1 + ib * 1) // 3) % 2 if face in ("south", "north") else ((ia + ib) // 3) % 2
    base = (40, 42, 50) if turn == 0 else (62, 64, 74)
    if face in ("east", "west"):
        base = mul(base, 0.85)
    return add(base, (noise(ia, ib, 171) - 0.5) * 8)


def head_steel(face, a, b):
    ia, ib = tex(a), tex(b)
    base = mix((64, 68, 78), (96, 100, 112), noise(ia, ib // 3, 181) * 0.7)
    if face == "up":
        base = (130, 134, 146)
    elif face == "down":
        base = (46, 48, 56)
    elif face in ("east", "west"):
        base = (86, 90, 102) if face == "west" else (78, 82, 94)
    elif face == "north":
        base = mul(base, 0.9)
    if face in ("south", "north", "up", "down") and 6.9 < a < 9.1:
        # the painted band round the eye, rubbed through in places
        band = (214, 168, 38) if face in ("south", "north") else (232, 192, 70)
        if noise(ia, ib, 182) > 0.93:
            return (150, 140, 96)
        base = band
    if noise(ia, ib, 184) > 0.96:
        base = add(base, 40)
    if face in ("south", "north") and b > 23.2:
        base = add(base, 16)
    return add(base, (noise(ia, ib, 185) - 0.5) * 12)


def plate(face, a, b):
    ia, ib = tex(a), tex(b)
    if face in ("up", "down", "south", "north"):
        return head_steel(face, 8.0, b) if face != "up" else (176, 180, 190)
    # the striking face: bright, ringed by the blows
    d = math.hypot(b - 21.3, a - 8.0)
    base = mix((158, 164, 174), (222, 228, 236), 1.0 - d / 2.8)
    if int(d * 2.3) % 2 == 0:
        base = add(base, -10)
    if noise(ia, ib, 191) > 0.9:
        base = add(base, -48)
    return add(base, (noise(ia, ib, 192) - 0.5) * 12)


def sledge_blood(face, a, b):
    if face in ("east", "west"):
        return 0.8 if face == "west" else 0.4
    if face == "up":
        return 0.3
    return max(0.0, 0.6 - abs(a - 5.0) * 0.2) if a < 8.0 else max(0.0, 0.3 - (a - 8.0) * 0.15)


def sledgehammer():
    wood = Mat("hickory", hickory, bloodied(lambda f, a, b: 0.45 if b > 12 else 0.0, 201), share=True)
    wrap = Mat("tape", tape, share=True)
    peg = Mat("peg", hickory, share=True)
    pin = Mat("pin", iron, share=True)
    body = Mat("head", head_steel, bloodied(sledge_blood, 202), share="nsud")
    face = Mat("face", plate, bloodied(sledge_blood, 203), share="nsud")
    collar = Mat("collar", iron, bloodied(lambda f, a, b: 0.35 if f in ("up", "south", "north") else 0.0, 204), share=True)
    m = Model()
    m.box((6.5, -4.9, 6.5), (9.5, -4.0, 9.5), wrap)
    m.box((6.75, -4.0, 6.75), (9.25, 3.2, 9.25), wrap)
    m.box((7.0, 3.2, 7.0), (9.0, 17.6, 9.0), wood)
    m.box((6.9, 8.0, 6.9), (9.1, 14.0, 9.1), wood)
    # the eye reinforcement where the haft goes into the head, with its lip and its two bolts
    m.box((6.2, 16.6, 6.2), (9.8, 17.3, 9.8), collar)
    m.box((6.5, 17.3, 6.5), (9.5, 18.9, 9.5), collar)
    m.box((7.7, 17.6, 9.5), (8.3, 18.2, 9.7), collar, skip="d")
    m.box((7.7, 17.6, 6.3), (8.3, 18.2, 6.5), collar, skip="d")
    # the head, from the middle out: body, shoulder, chamfer, face, the same each way
    m.box((5.0, 19.0, 5.8), (11.0, 23.5, 10.2), body)
    m.box((7.0, 23.5, 7.0), (9.0, 23.8, 9.0), peg)
    m.box((7.8, 23.8, 6.8), (8.2, 24.0, 9.2), pin)
    for side in (-1, 1):
        def x(v):
            return round(8.0 + side * v, 4)
        def span(v0, v1):
            return (min(x(v0), x(v1)), max(x(v0), x(v1)))
        for v0, v1, y0, y1, hz, mat in [(3.0, 4.0, 18.8, 23.7, 2.4, body), (4.0, 4.6, 19.1, 23.4, 2.1, body), (4.6, 4.9, 19.5, 23.0, 1.7, face)]:
            a0, a1 = span(v0, v1)
            m.box((a0, y0, 8.0 - hz), (a1, y1, 8.0 + hz), mat)
    return m


# ---------------------------------------------------------------- brass knuckles

def cast_brass(face, a, b):
    ia, ib = tex(a), tex(b)
    base = mix((146, 104, 40), (222, 176, 74), smooth(a, b, 211, 2.2) * 0.55 + noise(ia, ib, 212) * 0.45)
    base = add(base, {"up": 26, "down": -34, "north": -10, "south": 6}.get(face, -18))
    if noise(ia, ib, 213) > 0.96:
        base = (92, 62, 26)  # a pit in the casting
    elif noise(ia, ib, 214) > 0.95:
        base = (250, 220, 130)
    return base


def knuckle_blood(face, a, b):
    return 0.55 if face in ("up", "south", "north") else 0.3


def brass_knuckles():
    """The band the fist goes through, with its four studs along the knuckles, as the worn ones are drawn on a hand."""
    band = Mat("brass", cast_brass, bloodied(knuckle_blood, 221), share=True)
    stud = Mat("stud", cast_brass, bloodied(lambda f, a, b: 0.85 if f != "down" else 0.0, 222), share=True)
    m = Model()
    m.box((3.0, 5.5, 6.2), (4.2, 10.5, 9.8), band)
    m.box((11.8, 5.5, 6.2), (13.0, 10.5, 9.8), band)
    m.box((4.2, 9.4, 6.2), (11.8, 10.5, 9.8), band)
    m.box((4.2, 5.5, 6.2), (11.8, 6.6, 9.8), band)
    for k in range(4):
        x = 5.0 + k * 2.0
        m.box((x - 0.8, 10.5, 7.2), (x + 0.8, 11.1, 8.8), stud)
        m.box((x - 0.5, 11.1, 7.5), (x + 0.5, 11.9, 8.5), stud)
    return m


# ---------------------------------------------------------------- display

def rot_matrix(r):
    """The turn the game makes of a display rotation: x, y and z in degrees, z applied first."""
    def one(axis, deg):
        a = math.radians(deg)
        c, s = math.cos(a), math.sin(a)
        return np.array({"x": [[1, 0, 0], [0, c, -s], [0, s, c]], "y": [[c, 0, s], [0, 1, 0], [-s, 0, c]], "z": [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis])
    return one("x", r[0]) @ one("y", r[1]) @ one("z", r[2])


# What the vanilla handheld model does to its 16x16 icon, which ran from the lower left to the upper right corner and
# was gripped three pixels in from it: (rotation, translation, scale)
VANILLA = {"third": ([0, -90, 55], [0, 4, 0.5], 0.85), "first": ([0, -90, 25], [1.13, 3.2, 1.13], 0.68)}
ICON_GRIP = -math.hypot(5.0, 5.0)  # along the icon from its middle


def held(view, grip_y, scale):
    """The display of a weapon built standing up, with its grip at height grip_y, drawn at `scale` times the vanilla
    size. The weapon stands a quarter turn from the icon's diagonal, so the z turn is 45 degrees less, and the
    translation is moved along the weapon so that the grip stays where the icon's grip was."""
    rot, tr, sc = VANILLA[view]
    mine = [rot[0], rot[1], rot[2] - 45]
    up = rot_matrix(mine) @ np.array([0.0, 1.0, 0.0])
    s = sc * scale
    t = np.array(tr, float) + (sc * ICON_GRIP - s * (grip_y - 8.0)) * up
    return mine, [round(float(v), 3) for v in t], round(s, 4)


def display(grip_y, third, first, gui, ground, fixed, head):
    """third and first are scale factors on the vanilla handheld size; the rest are (rotation, translation, scale)."""
    out = {}
    for name, view, k in (("thirdperson", "third", third), ("firstperson", "first", first)):
        rot, tr, s = held(view, grip_y, k)
        out[name + "_righthand"] = {"rotation": rot, "translation": tr, "scale": [s, s, s]}
        out[name + "_lefthand"] = {"rotation": [rot[0], -rot[1], -rot[2]], "translation": tr, "scale": [s, s, s]}
    for name, (r, t, s) in (("gui", gui), ("ground", ground), ("fixed", fixed), ("head", head)):
        out[name] = {"rotation": r, "translation": t, "scale": [s, s, s]}
    return out


DISPLAYS = {
    "machete": display(1.0, 0.82, 0.8, ([15, -30, -45], [-0.86, -0.57, 0], 0.789), ([90, 0, 0], [0, 0, 0], 0.6),
                       ([0, 180, -45], [0, 0, 0], 0.72), ([0, 180, -45], [0, 13, 7], 0.75)),
    "fire_axe": display(1.0, 0.88, 0.72, ([15, -30, -45], [-0.45, -1.37, 0], 0.72), ([90, 0, 0], [0, 0, 0], 0.55),
                        ([0, 180, -45], [0, 0, 0], 0.68), ([0, 180, -45], [0, 13, 7], 0.75)),
    "sledgehammer": display(1.0, 0.88, 0.7, ([15, -30, -45], [-1.22, -1.32, 0], 0.656), ([90, 0, 0], [0, 0, 0], 0.55),
                            ([0, 180, -45], [0, 0, 0], 0.6), ([0, 180, -45], [0, 13, 7], 0.62)),
    # Not held but worn: in a hand the game draws the hand itself with them on it (client/render/KnucklesModel)
    "brass_knuckles": {"gui": {"rotation": [30, -30, 0], "translation": [0, -0.2, 0], "scale": [1.3, 1.3, 1.3]},
                       "ground": {"rotation": [0, 0, 0], "translation": [0, 1, 0], "scale": [0.8, 0.8, 0.8]},
                       "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]},
                       "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1.0, 1.0, 1.0]},
                       **{view: {"scale": [0, 0, 0]} for view in ("thirdperson_righthand", "thirdperson_lefthand", "firstperson_righthand", "firstperson_lefthand")}},
}


# ---------------------------------------------------------------- output

def write_json(path, data):
    """Indented at the top, one line for each element."""
    lines = ["{"]
    keys = list(data)
    for n, key in enumerate(keys):
        tail = "," if n < len(keys) - 1 else ""
        if key == "elements":
            lines.append(' "elements": [')
            lines.extend("  " + json.dumps(e, separators=(", ", ": ")) + ("," if i < len(data[key]) - 1 else "") for i, e in enumerate(data[key]))
            lines.append(" ]" + tail)
        else:
            lines.append(" %s: %s%s" % (json.dumps(key), json.dumps(data[key], separators=(", ", ": ")), tail))
    lines.append("}")
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines) + "\n")


def write_weapon(name, model, display_):
    models = os.path.join(ASSETS, "models", "item")
    sheets = os.path.join(ASSETS, "textures", "item")
    for bloody in (False, True):
        elements, img = model.build(bloody)
        stem = name + ("_bloody" if bloody else "")
        Image.fromarray(img, "RGBA").save(os.path.join(sheets, stem + ".png"))
        data = {"credit": "tools/gen_melee.py", "texture_size": [SIZE, SIZE],
                "textures": {"0": "golfgti:item/" + stem, "particle": "golfgti:item/" + stem},
                "elements": elements, "display": display_}
        if not bloody:
            data["overrides"] = [{"predicate": {"golfgti:bloody": 1}, "model": "golfgti:item/%s_bloody" % name}]
        write_json(os.path.join(models, stem + ".json"), data)


def main():
    os.makedirs(os.path.join(ASSETS, "textures", "item"), exist_ok=True)
    for name, make in (("machete", machete), ("fire_axe", fire_axe), ("sledgehammer", sledgehammer), ("brass_knuckles", brass_knuckles)):
        write_weapon(name, make(), DISPLAYS[name])


if __name__ == "__main__":
    main()
