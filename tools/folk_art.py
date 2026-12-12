"""The bodies of the villagers: the sheet they are drawn on, and how skin and clothes are painted over it.

A sheet is 128x128 and CitizenModel reads it as 64x64, so there are two pixels to a model unit, as on the dancers'
sheets. Boxes below are (u, v, width, height, depth) in model units and match CitizenModel.data(); a face of one is
painted through a function of the point of the body it lies on, so that a shadow or a seam runs on from one part
to the next as it does on a body, and the left arm and leg, which share the right's pixels, are its mirror image.
"""
import math

import numpy as np
from PIL import Image

from pixelart import mix, tone

SIZE, PPU, K = 128, 2, 1


def scale(ppu):
    """Paints on a sheet of this many pixels to the model unit from here on (2 is the clothed sheets', 4 the bare ones'); K is how many
    of its pixels are one of the two-to-the-unit grid that the pixel-pattern details were drawn on."""
    global SIZE, PPU, K
    SIZE, PPU, K = 64 * ppu, ppu, max(1, ppu // 2)

HEAD, HAT = (0, 0, 8, 8, 8), (32, 0, 8, 8, 8)
CHEST, PELVIS = (16, 16, 8, 8, 4), (16, 28, 8, 4, 4)
ARM, FOREARM = (40, 16, 4, 7, 4), (40, 27, 4, 5, 4)
THIGH, SHIN = (0, 16, 4, 6, 4), (0, 26, 4, 6, 4)
BUST, CHEEK = (0, 36, 4, 4, 3), (14, 36, 4, 4, 3)
SHAFT, SAC = (30, 36, 2, 4, 2), (38, 36, 3, 2, 2)
BUN, CLEFT, LONG, SKIRT, CANE = (48, 36, 4, 4, 2), (60, 36, 1, 3, 1), (0, 44, 8, 5, 1), (20, 44, 8, 7, 4), (56, 16, 1, 13, 1)

# The small curves the bare body has besides: (u, v, width, height, depth), laid in the foot and the right of the sheet that
# nothing else uses. CitizenModel.data() has the same boxes; they are shown on a bare grown body only, so no clothed sheet has them.
EXTRAS = {
    "belly": (44, 42, 6, 3, 3), "delt": (44, 48, 4, 3, 4), "bust_top": (0, 56, 4, 2, 3), "bust_side": (14, 56, 2, 3, 3),
    "cheek_low": (24, 56, 4, 2, 3), "lumbar": (38, 56, 4, 3, 2), "pec": (50, 56, 4, 3, 2),
}

# Where the corner of each box is in its own part, and where that part's joint is in the body, neck at the top
# and the soles at 24 (the right side only: the left is its mirror image)
PARTS = {
    "chest": (CHEST, (-4, 0, -2), (0, 0, 0)),
    "pelvis": (PELVIS, (-4, 0, -2), (0, 8, 0)),
    "arm": (ARM, (-3, -2, -2), (-5, 2, 0)),
    "forearm": (FOREARM, (-2, 0, -2), (-6, 7, 0)),
    "thigh": (THIGH, (-2, 0, -2), (-1.9, 12, 0)),
    "shin": (SHIN, (-2, 0, -2), (-1.9, 18, 0)),
}

LIGHT = {"front": 0.0, "back": -0.1, "right": 0.05, "left": -0.12, "top": 0.16, "bottom": -0.28}


class Sheet:
    def __init__(self):
        self.a = np.zeros((SIZE, SIZE, 4), dtype=np.uint8)

    def put(self, x, y, c):
        if 0 <= x < SIZE and 0 <= y < SIZE:
            self.a[y, x] = tuple(int(v) for v in c[:3]) + (int(c[3]) if len(c) > 3 else 255,)

    def image(self):
        return Image.fromarray(self.a, "RGBA")


def soften(sheet, boxes):
    """Rounds off the one-pixel stripes of a fine sheet: each face is blurred by itself (3x3, edges held), so that no colour runs from a
    face over its border into the neighbour on the sheet that is not its neighbour on the body."""
    k = np.array([1.0, 2.0, 1.0]) / 4.0
    for box in boxes:
        for x0, y0, fw, fh in rects(box).values():
            block = sheet.a[y0:y0 + fh, x0:x0 + fw]
            live = block[:, :, 3] > 0
            if not live.any() or fw < 3 or fh < 3:
                continue
            rgb = block[:, :, :3].astype(np.float64)
            for axis in (0, 1):
                padded = np.pad(rgb, [(1, 1) if a == axis else (0, 0) for a in (0, 1, 2)], mode="edge")
                n = rgb.shape[axis]
                parts = [padded.take(range(i, i + n), axis=axis) for i in range(3)]
                rgb = k[0] * parts[0] + k[1] * parts[1] + k[2] * parts[2]
            block[:, :, :3] = np.where(live[:, :, None], np.clip(np.rint(rgb), 0, 255), block[:, :, :3]).astype(np.uint8)


def rects(box):
    u, v, w, h, d = (PPU * n for n in box)
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


def surface(origin, box, face, fx, fy):
    """The point, in its part, of a pixel of a face of a box, and the way the face looks."""
    x0, y0, z0 = origin
    w, h, d = box[2], box[3], box[4]
    cx, cy = (fx + 0.5) / PPU, (fy + 0.5) / PPU
    if face == "front":
        return (x0 + cx, y0 + cy, z0), (0, 0, -1)
    if face == "back":
        return (x0 + w - cx, y0 + cy, z0 + d), (0, 0, 1)
    if face == "right":
        return (x0, y0 + cy, z0 + d - cx), (-1, 0, 0)
    if face == "left":
        return (x0 + w, y0 + cy, z0 + cx), (1, 0, 0)
    if face == "top":
        return (x0 + cx, y0, z0 + d - cy), (0, -1, 0)
    return (x0 + cx, y0 + h, z0 + cy), (0, 1, 0)


def paint(sheet, name, fn, faces=None):
    """fn(face, X, Y, Z, normal, fx, fy, face_w, face_h) gives a colour for a pixel of a part, from where it is on the body."""
    box, origin, joint = PARTS[name]
    for face, (x0, y0, fw, fh) in rects(box).items():
        if faces and face not in faces:
            continue
        for fy in range(fh):
            for fx in range(fw):
                (lx, ly, lz), n = surface(origin, box, face, fx, fy)
                c = fn(face, joint[0] + lx, joint[1] + ly, joint[2] + lz, n, fx, fy, fw, fh)
                if c is not None:
                    sheet.put(x0 + fx, y0 + fy, c)


def paint_box(sheet, box, fn, faces=None, coarse=False):
    """For the boxes that are not of the body: fn(face, fx, fy, face_w, face_h) as the dancers' sheets have it.
    With coarse, fn is the one drawn for a sheet at two pixels to the unit, each of its pixels laid as K by K."""
    for face, (x0, y0, fw, fh) in rects(box).items():
        if faces and face not in faces:
            continue
        for fy in range(fh):
            for fx in range(fw):
                c = fn(face, fx // K, fy // K, fw // K, fh // K) if coarse else fn(face, fx, fy, fw, fh)
                if c is not None:
                    sheet.put(x0 + fx, y0 + fy, c)


def lit(face, x, y, w, h):
    f = LIGHT[face]
    if face in ("front", "back"):
        f += 0.07 - 0.14 * (x / max(1, w - 1))
    if face not in ("top", "bottom"):
        f -= 0.06 * (y / max(1, h - 1))
    return f


def hash01(x, y, seed):
    """A repeatable number from 0 to 1 for a place: pure integer sums, so every machine paints the same."""
    n = (x * 374761393 + y * 668265263 + seed * 1274126177) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1103515245) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def blotch(x, y, seed, cell=7):
    """Smooth slow variation, as blood and sun make in skin and wear makes in cloth."""
    gx, gy = x / cell, y / cell
    ix, iy = math.floor(gx), math.floor(gy)
    fx, fy = gx - ix, gy - iy
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a = hash01(ix, iy, seed) * (1 - fx) + hash01(ix + 1, iy, seed) * fx
    b = hash01(ix, iy + 1, seed) * (1 - fx) + hash01(ix + 1, iy + 1, seed) * fx
    return a * (1 - fy) + b * fy - 0.5


def ell(x, y, cx, cy, rx, ry):
    """1 at the middle of an ellipse, 0 at its rim and beyond."""
    d = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2
    return max(0.0, 1.0 - d)


def near(v, at, width):
    """1 on a line, falling to 0 a width from it."""
    return max(0.0, 1.0 - abs(v - at) / width)


# ---------------------------------------------------------------- body hair and age, as sheets of their own
# Drawn over the bare skin by the same model: hair is white strands (the game tints it to the hair), age is soft shadow in
# creases. Each is painted at a place of the body as the skin is, so it lies on the right part whatever the skin under it.
HAIR_DENSITY = {False: (0.0, 0.3, 0.55, 0.85), True: (0.0, 0.12, 0.26)}


def hair_dot(female, level, name, face, X, Y, Z, n, fx, fy, fw, fh, seed):
    """White where a strand lies on the body at this point, for a level of hair; None elsewhere."""
    d = HAIR_DENSITY[female][min(level, len(HAIR_DENSITY[female]) - 1)]
    if d <= 0:
        return None
    x = abs(X)
    front, back = n[2] < 0, n[2] > 0
    w = 0.0
    if name in ("chest", "pelvis"):
        if front and not female:
            w = max(0.9 * ell(x, Y, 0.0, 3.0, 3.2, 2.4), 0.8 * near(x, 0.0, 0.7) * (Y > 3.0))
            w = max(w, 0.9 * near(x, 0.0, 0.9) * (Y > 7.4), 0.6 * ell(x, Y, 0.0, 11.4, 2.6, 1.3))
        elif front:
            w = 0.7 * ell(x, Y, 0.0, 11.5, 2.4, 1.2) + 0.3 * near(x, 0.0, 0.4) * (Y > 9.0)
        elif back and not female and name == "chest":
            w = 0.35 * ell(x, Y, 0.0, 2.0, 3.0, 1.5)
    elif name == "arm":
        w = 0.25 if not female else 0.15
    elif name == "forearm":
        w = 0.85 if Y < 10.0 else 0.0
    elif name == "thigh":
        w = 0.7 if (front or face in ("left", "right")) else 0.3
    elif name == "shin":
        w = 0.8 if (front or face in ("left", "right")) else 0.4
        if Y > 23.0:
            w = 0.0
    if w <= 0 or hash01(fx, fy, seed + 61) >= d * w:
        return None
    return 255, 255, 255, 255


AGE_SHADOW = (70, 44, 32)


def age_line(female, name, face, X, Y, Z, n, fx, fy, fw, fh, seed):
    """A fine crease or a spot of age, as a translucent colour; None where the skin is smooth. Never the face or the hands."""
    x = abs(X)
    front, back = n[2] < 0, n[2] > 0
    a = 0.0
    if name in ("chest", "pelvis") and front:
        # the fold under the collarbone, the lines under a heavier bust or across the belly, the crease at the groin
        a = max(0.5 * near(Y, 1.5, 0.3) * (x < 3.2), 0.4 * near(Y, 4.4 + (0.0 if female else 0.4), 0.3) * (x < 3.2 and x > 0.4),
                0.45 * near(Y, 9.6, 0.3) * (x < 3.2), 0.35 * near(Y, 10.6, 0.3) * (x < 3.4), 0.4 * near(x, 3.4, 0.25) * (3.0 < Y < 7.0))
    elif name in ("chest", "pelvis") and back:
        a = 0.4 * near(Y, 2.2, 0.3) * (x < 3.6) + 0.35 * near(Y, 6.0, 0.3) * (x < 3.4)
    elif name == "arm":
        a = 0.4 * near(Y, 4.4, 0.3) * (front or back) * (n[0] == 0)
    elif name == "forearm":
        a = 0.5 * max(near(Y, 6.6, 0.3), near(Y, 7.4, 0.3)) * (front or back or face in ("left", "right"))
    elif name == "thigh":
        a = 0.35 * near(Y, 16.4, 0.3) * front
    elif name == "shin":
        a = 0.5 * max(near(Y, 18.0, 0.3), near(Y, 18.7, 0.3)) * front
    if name in ("forearm", "arm") and Y > 9.8:
        a = 0.0
    # age spots on the backs of the arms and the shoulders, a few
    if name in ("arm", "forearm", "chest") and (back or face in ("top",)) and hash01(fx // 2, fy // 2, seed + 71) < 0.03:
        a = max(a, 0.55)
    if a <= 0:
        return None
    return AGE_SHADOW + (int(255 * min(1.0, a)),)


# ---------------------------------------------------------------- bare skin
class Build:
    """What makes one body unlike another: how muscled and how full, how hairy, how weathered."""

    def __init__(self, skin, hair, female, elder, muscle, fat, hairy, tan, seed):
        self.skin, self.hair, self.female, self.elder = skin, hair, female, elder
        self.muscle, self.fat, self.hairy, self.tan, self.seed = muscle, fat, hairy, tan, seed
        self.areola = (max(0, min(255, skin[0] - 30)), int(skin[1] * 0.60), int(skin[2] * 0.62))
        self.flesh = (max(0, skin[0] - 14), int(skin[1] * 0.80), int(skin[2] * 0.82))
        self.pubic = tone(hair, 0.05)


def skin_body(b, name, face, X, Y, Z, n, fx, fy, fw, fh):
    """Bare skin at a point of the body: its colour, with the form under it shown in light and shade."""
    x = abs(X)
    f = lit(face, fx, fy, fw, fh)
    cfx, cfy = fx // K, fy // K
    f0 = f
    front, back = n[2] < 0, n[2] > 0
    muscle, fat = b.muscle, b.fat
    colour = None
    # How much a grown body of this sort shows of what lies under the skin
    m = 0.55 * muscle * (1 - 0.5 * fat)
    if name in ("chest", "pelvis"):
        if front:
            # collarbones, the breastbone and the ribs
            f += -0.10 * near(Y, 0.9, 0.35) * (x < 3.4) + 0.05 * near(Y, 1.6, 0.4) * (x < 3.2)
            f += -0.06 * near(x, 0.0, 0.3) * (1.0 < Y < 5.0)
            f += -0.05 * near(x, 3.6, 0.5) * (1.5 < Y < 8.0)
            if not b.female:
                for side in (-1, 1):
                    # the pectorals: lit above, a line under
                    e = ell(X, Y, side * 2.1, 2.7, 2.3, 1.8)
                    f += (0.07 + 0.05 * m) * e * (1 if Y < 3.2 else 0.3)
                f += -(0.07 + 0.09 * m) * near(Y, 4.4, 0.45) * (x > 0.35)
                for side in (-1, 1):
                    if ell(X, Y, side * 2.35, 3.5, 0.55, 0.5) > 0.05:
                        colour = tone(b.areola, 0.0)
                # the abdomen: a groove down the middle and across it
                if 5.0 < Y < 10.4 and x < 2.2:
                    f += -(0.045 + 0.05 * m) * near(x, 0.0, 0.3)
                    for row in (6.0, 7.5, 9.0):
                        f += -(0.04 + 0.07 * m) * near(Y, row, 0.3) * (x > 0.3)
                    f += (0.02 + 0.035 * m) * (near(x, 1.0, 0.7) * near(Y, 7.2, 2.4))
                f += -0.05 * near(x, 3.5, 0.6) * (5.0 < Y < 10.0)
            else:
                # under the bust, a rounded belly and the waist
                f += -0.055 * near(x, 3.4, 0.7) * (4.0 < Y < 9.0)
                f += 0.04 * ell(X, Y, 0, 9.2, 2.6, 1.9) * (1 + fat)
                f += -0.08 * near(Y, 4.6, 0.5) * (x < 3.4)
            # the navel
            if ell(X, Y, 0, 9.0, 0.75, 0.6) > 0.05:
                f += -0.24
            f += 0.05 * near(Y, 9.55, 0.35) * (x < 0.9)
            # the hip bones, and the creases that run down from them to the groin
            f += 0.06 * ell(X, Y, 0, 0, 1, 1) + 0.06 * (ell(x, Y, 3.4, 9.6, 1.0, 0.9))
            for side in (-1, 1):
                line = abs((Y - 9.7) - (2.9 - x) * 0.85) if x < 3.0 else 9
                if 9.4 < Y < 12.0 and line < 0.3:
                    f += -0.10 * (1 - line / 0.3)
            # hair, as a patch above the groin that narrows to a point; a man's goes on up the belly in a line
            low = Y - 10.0
            width = 2.1 - 0.85 * low if b.female else 2.3 - 0.9 * low
            cell = (int(fx), int(fy))
            if low > 0.05 and x < width and hash01(cell[0], cell[1], b.seed + 11) < 0.8 - 0.2 * low:
                colour = mix(tone(b.pubic, 0.22 * (hash01(cell[0], cell[1], b.seed + 5) - 0.5) * 2), b.skin, 0.12 + 0.2 * hash01(cell[0], cell[1], b.seed + 6))
            elif not b.female and b.hairy and 3.0 < Y < 10.0 and x < 0.5 + 0.1 * (10.0 - Y) and hash01(cell[0], cell[1], b.seed + 3) < 0.5 * b.hairy:
                colour = mix(b.skin, b.hair, 0.45)
            elif not b.female and b.hairy > 0.6 and Y < 4.4 and x < 3.4 and ell(x, Y, 2.1, 2.7, 2.3, 1.8) > 0.05 and hash01(cell[0], cell[1], b.seed + 4) < 0.3 * b.hairy:
                colour = mix(b.skin, b.hair, 0.4)
            if b.elder:
                f += -0.05 * near(Y, 9.2, 0.35) * (x < 3.0) + 0.03 * ell(X, Y, 0, 8.4, 3.0, 2.0)
        elif back:
            f += -0.10 * near(x, 0.0, 0.3) * (0.3 < Y < 10.0)
            f += 0.04 * near(x, 0.8, 0.5) * (1.0 < Y < 9.0)
            for side in (-1, 1):
                f += (-0.07 if 1.4 < Y < 5.4 else 0) * near(x, 2.4, 0.45)
                f += 0.04 * ell(X, Y, side * 2.4, 3.2, 1.2, 1.7)
            f += -0.12 * (ell(x, Y, 1.5, 9.9, 0.5, 0.5))
            f += -0.05 * near(x, 3.6, 0.5) * (2.0 < Y < 9.0)
            f += 0.05 * near(Y, 11.7, 0.5)
        else:
            f += -0.1 * near(Y, 1.0, 0.8) * (name == "chest") + 0.04 * near(Y, 6.0, 1.5) * (b.muscle > 0.5)
            if name == "pelvis":
                f += 0.05 * ell(Z, Y, 0, 9.4, 1.4, 1.4)
        if face == "bottom":
            # Between the legs it is in shadow, deepest along the middle
            f += -0.1 - 0.14 * (x < 1.0) - 0.05 * (x < 2.0)
            if not b.female and x < 0.8:
                colour = tone(b.flesh, -0.16)
    elif name in ("arm", "forearm"):
        rel = X + 5.0  # across the arm, from its middle
        f += -0.06 * (Z > 0.6)
        if name == "arm":
            # the shoulder's round, the biceps lit on the front, the triceps behind
            f += 0.07 * ell(X, Y, -6.0, 2.6, 2.4, 1.6) + (0.04 + 0.06 * m) * ell(Z, Y, -1.0, 4.4, 1.4, 1.3) * front
            f += -0.05 * near(Y, 1.7, 0.4) * (X > -6.0)
            f += -0.07 * ell(X, Y, -3.9, 2.2, 0.8, 1.6) * (face == "left")
        else:
            f += -0.10 * near(Y, 7.0, 0.35)
            f += (0.03 + 0.05 * m) * ell(X, Y, -6.0, 8.2, 1.8, 1.0)
            if m > 0.2 and back and 0.3 < abs(rel - 1) < 0.8 and 8.0 < Y < 10.8:
                f += -0.05 * m
            if b.elder or m > 0.3:
                # veins on the back of the hand and the forearm
                if front is False and 9.5 < Y < 11.8 and abs(((Z + 2) * 3.0 + Y * 0.8) % 2.4 - 1.2) < 0.2:
                    f += -0.045
        # the hand: the fingers are told apart, and the nails lie across their ends
        if Y > 10.0:
            f += 0.03
            if abs(((cfx % 2)) - 0.5) < 0.6 and face in ("front", "back", "left", "right") and Y > 10.4:
                f += -0.06 * (cfx % 2 == 0)
            if Y > 11.5:
                colour = tone(b.skin, 0.1 + 0.05 * (cfx % 2 == 0)) if face in ("front", "back") else None
        if face == "bottom":
            f += -0.08 * (cfx % 2 == 0)
        if b.tan and name == "forearm":
            f += -0.06
    elif name in ("thigh", "shin"):
        rel = X + 1.9
        if name == "thigh":
            f += (0.04 + 0.05 * m) * ell(rel, Y, 0, 14.6, 1.4, 2.3) * front
            f += -0.08 * (Y > 16.2) * back * near(rel, 0, 1.5)
            f += -0.1 * (X > -2.2) * (face == "left") * near(Y, 14.0, 4.0)
            f += 0.05 * ell(rel, Y, 0, 14.0, 1.0, 2.8) * (face in ("front",))
            f += 0.03 * (Y > 16.5)
            if b.female:
                f += 0.05 * (1 + fat) * ell(rel, Y, 0, 13.6, 1.8, 2.4) * back
        else:
            f += (0.06 + 0.04 * m) * ell(rel, Y, 0, 18.4, 1.0, 0.9) * front
            f += -0.1 * near(Y, 17.9, 0.35) * back
            f += (0.05 + 0.05 * m) * ell(rel, Y, 0, 19.6, 1.5, 1.7) * back
            f += -0.05 * near(rel, 0.0, 0.3) * front * (19.0 < Y < 22.0)
            f += 0.07 * (ell(Y, abs(rel), 21.8, 1.3, 0.6, 0.5)) * (face in ("left", "right"))
        if Y > 23.0:
            f += -0.04
        if face == "bottom":
            # the sole of a bare foot, with the toes along its front
            f = -0.22 + 0.04 * (Z < -0.6 and cfx % 2 == 0)
            if Z > 1.0:
                f += 0.05
        if Y > 22.6 and front:
            f += -0.05 * (cfx % 2 == 0)
            if Y > 23.3:
                colour = tone(b.skin, 0.12)
        if b.tan and name == "shin":
            f += -0.05
    # skin is warmer where it is thin or often rubbed: elbows, knees, knuckles and the tops of the shoulders
    warm = 0.0
    if name == "forearm":
        warm = max(near(Y, 7.1, 0.9), 0.8 * near(Y, 10.7, 0.4) * back)
    elif name == "arm":
        warm = 0.6 * near(Y, 0.4, 0.8) * (face == "top")
    elif name == "thigh":
        warm = 0.7 * near(Y, 16.9, 0.9) * front
    elif name == "shin":
        warm = 0.8 * near(Y, 18.0, 1.0) * front
    if warm > 0.05:
        colour = mix(colour if colour is not None else b.skin, b.areola, 0.2 * warm)
    # the fine grain of skin, the blotches of a life outdoors, and hair on the legs and arms of some
    # the form under the skin shown a good deal plainer than the sheet of two pixels to the unit had it
    f = f0 + 1.7 * (f - f0)
    f += 0.012 * (hash01(int(fx), int(fy), b.seed) - 0.5) * 2 + 0.03 * blotch(int(X * 3 + 90 * (n[0] != 0)), int(Y * 3 + 40 * (n[2] > 0)), b.seed)
    if colour is None and b.hairy and not b.female and name in ("forearm", "thigh", "shin", "arm") and hash01(int(fx), int(fy), b.seed + 9) < 0.16 * b.hairy:
        colour = mix(b.skin, b.hair, 0.3)
    if colour is None:
        return tone(b.skin, f)
    return tone(colour, f * 0.5)


def bare_bust(b, face, fx, fy, fw, fh):
    """A breast: lit from above and outside, shadowed under, an areola and a nipple at the point."""
    x, y = fx / PPU, fy / PPU
    f = lit(face, fx, fy, fw, fh)
    w = fw / PPU
    if face == "front":
        # round it: the middle of it nearest, the rim away from the light
        e = ell(x, y, w / 2, 1.9, w / 2 + 0.3, 2.3)
        f += 0.08 * e - 0.1 * near(y, 3.7, 0.7) - 0.08 * (x < 0.4 or x > w - 0.4)
        f += 0.05 * ell(x, y, w * 0.38, 0.9, 1.1, 0.8)
        rim = ell(x, y, w / 2, 2.3, 1.15, 1.05)
        if rim > 0.0:
            c = tone(b.areola, 0.02 + 0.1 * (1 - rim))
            if ell(x, y, w / 2, 2.3, 0.45, 0.45) > 0.0:
                c = tone(b.areola, -0.22)
            return tone(c, f * 0.45)
    elif face == "bottom":
        f += -0.14
    elif face in ("left", "right"):
        f += -0.04 * (y < 0.6)
    f += 0.012 * (hash01(fx, fy, b.seed + 21) - 0.5) * 2 + 0.03 * blotch(fx + 50, fy, b.seed)
    if b.elder:
        f += -0.05 * near(y, 3.2, 0.9)
    return tone(b.skin, f)


def bare_cheek(b, face, fx, fy, fw, fh):
    """A buttock: round, lit on the swell, a shadow where it meets the thigh and in the cleft."""
    x, y = fx / PPU, fy / PPU
    f = lit(face, fx, fy, fw, fh)
    w = fw / PPU
    if face == "back":
        f += 0.09 * ell(x, y, 1.3, 1.5, 1.8, 1.8) - 0.12 * near(y, 3.9, 0.7)
        f += -0.1 * (x > w - 0.55)
        f += 0.04 * ell(x, y, 1.0, 1.0, 0.8, 0.8)
    elif face in ("left", "right"):
        f += -0.04 * (y > 3.2) + 0.03 * (y < 1.2)
    elif face == "bottom":
        f += -0.14
    f += 0.012 * (hash01(fx, fy, b.seed + 31) - 0.5) * 2 + 0.025 * blotch(fx + 90, fy + 20, b.seed)
    if b.elder or b.fat > 0.6:
        f += -0.03 * near(y, 3.6, 0.5)
    return tone(b.skin, f)


def bare_flesh(b, kind, face, fx, fy, fw, fh):
    """A small extra curve of the bare body: plain skin lit by its face, a little rounder at its middle, with the grain of the rest."""
    x, y = fx / PPU, fy / PPU
    f = lit(face, fx, fy, fw, fh)
    f += 0.05 * ell(x, y, fw / PPU / 2, fh / PPU / 2, fw / PPU / 2 + 0.4, fh / PPU / 2 + 0.4)
    if kind in ("bust_top", "bust_side") and face in ("bottom", "right", "left"):
        f -= 0.06
    if kind == "belly" and face == "front":
        # a navel-height fold under a full belly
        f += -0.08 * near(y, fh / PPU * 0.78, 0.35) * b.fat
    f += 0.012 * (hash01(fx, fy, b.seed + 41) - 0.5) * 2 + 0.03 * blotch(fx + 70, fy + 10, b.seed)
    return tone(b.skin, f)


def bare_cleft(b, face, fx, fy, fw, fh):
    """What is seen between the cheeks: the cleft, in shadow, and at the foot of it the anus, a little darker and redder."""
    x, y = fx / PPU, fy / PPU
    f = -0.2 + 0.03 * (hash01(fx, fy, b.seed + 41) - 0.5) * 2
    colour = tone(b.skin, f)
    if face == "back":
        if y > fh / PPU - 1.2:
            ring = tone((max(0, b.skin[0] - 40), int(b.skin[1] * 0.52), int(b.skin[2] * 0.54)), -0.1)
            colour = ring if (fx // K + fy // K) % 2 == 0 or y > fh / PPU - 0.6 else tone(ring, 0.1)
        elif y > fh / PPU - 1.8:
            colour = tone(b.skin, -0.3)
    elif face == "bottom":
        colour = tone(b.flesh, -0.25)
    return colour


def bare_shaft(b, face, fx, fy, fw, fh):
    """A man's sex, drawn on a sheet twice as fine as the body's: the shaft with its vein, the fold under the glans."""
    flesh = b.flesh
    tip = (min(255, flesh[0] + 6), int(flesh[1] * 0.8), int(flesh[2] * 0.86))
    f = lit(face, fx, fy, fw, fh)
    y = fy / (fh - 1) if fh > 1 else 0
    if face in ("front", "back", "left", "right"):
        if fy < 2:
            return tone(flesh, f - 0.14)
        if fy >= fh - 3:
            c = tip
            if fy == fh - 3:
                return tone(flesh, f - 0.18)
            return tone(c, f + 0.03 * (fx // K % 2 == 0))
        if face == "left" and fx == fw // 2:
            return tone(flesh, f - 0.2)
        if face == "front" and fx < K and fy // K % 3 == 0:
            return tone(flesh, f + 0.1)
        return tone(flesh, f + 0.02 * blotch(fx * 3, fy * 3, b.seed + 51) * 4)
    if face == "bottom":
        return tone(tip, f - 0.08 - (0.22 if fx == 0 and fy == 0 else 0))
    return tone(flesh, f - 0.1)


def bare_sac(b, face, fx, fy, fw, fh):
    sac = tone(b.flesh, -0.1)
    f = lit(face, fx, fy, fw, fh)
    if face in ("front", "back"):
        mid = fw // 2
        if fx == mid or fx == mid - 1 and fy > 1:
            f += -0.2
        if fx in (0, fw - 1):
            f += -0.06
        f += 0.08 * near(fy, 1, 1.5)
    if face == "bottom":
        f += -0.2
    colour = tone(sac, f + 0.02 * (hash01(fx, fy, b.seed + 61) - 0.5) * 2)
    if face == "front" and fy == fh - 1 and hash01(fx, fy, b.seed + 62) < 0.5:
        colour = tone(b.hair, 0.2)
    return colour


# ---------------------------------------------------------------- clothes
class Clothes:
    """What a villager wears: a top of one of four cuts, trousers or a skirt, shoes."""

    def __init__(self, p, female, child, seed):
        self.p, self.female, self.child, self.seed = p, female, child, seed
        self.skin = p["skin"]
        self.top, self.bottom, self.shoes, self.accent = p["top"], p["bottom"], p["shoes"], p["accent"]
        self.style = p["style"]
        self.skirt = p["skirt"]
        self.short = p["short"]
        self.stocking = p["stocking"]
        self.skirt_style = self.style == "dress"


def weave(c, fx, fy, face):
    """The thread of cloth: a fine check, and a slow unevenness."""
    return (0.03 if (fx + fy) % 2 == 0 else -0.02) * (1 if face not in ("top", "bottom") else 0.5)


def cloth_body(c, name, face, X, Y, Z, n, fx, fy, fw, fh):
    """The clothes at a point of the body, or the skin where there are none."""
    x = abs(X)
    f = lit(face, fx, fy, fw, fh)
    front, back = n[2] < 0, n[2] > 0
    skin = tone(c.skin, f + 0.02 * (hash01(fx, fy, c.seed) - 0.5) * 2)
    wave = 0.03 * math.sin(Y * 2.3 + x * 1.1 + c.seed) + 0.012 * blotch(fx + 20, fy + 20, c.seed + 2, 4)
    if name in ("chest", "pelvis"):
        dress = c.style == "dress"
        if Y >= 12.0:
            return tone(c.bottom, f)
        if not dress and not c.skirt and Y >= 9.4:
            if Y < 10.4:
                # the belt, and its buckle
                belt = (40, 32, 28)
                if front and x < 0.9:
                    return tone((214, 180, 80), f + 0.1 * (hash01(fx, fy, 3) - 0.5)) if x > 0.2 or Y < 10.0 else tone((150, 116, 50), f)
                return tone(belt, f + weave(c, fx, fy, face))
            col = c.bottom
            f += wave - 0.03
            if front and x < 0.12:
                f += -0.12
            return tone(col, f + weave(c, fx, fy, face))
        top = c.top
        # the neck: bare skin to a hem
        if front and Y < 1.5 and x < (1.9 - 0.45 * Y if not dress else 1.5 - 0.5 * Y):
            return skin
        if back and Y < 0.8 and x < 1.4:
            return skin
        if c.style == "vest":
            outer = x > 2.0 or back and x > 1.2
            col = c.accent if outer else top
            f += wave + (0.0 if not outer else -0.02)
            if front and 1.9 < x < 2.15 and Y > 1.0:
                f += -0.12
            if front and abs(x - 1.0) < 0.2 and int(Y * 2) % 3 == 0 and 2.0 < Y < 9:
                return (222, 184, 70)
            return tone(col, f + weave(c, fx, fy, face))
        if c.style == "stripes":
            band = int(Y * 1.0) % 2 == 1 and 1.0 < Y < 9.4
            return tone(c.accent if band else top, f + wave * 0.6 + weave(c, fx, fy, face))
        if dress:
            f += wave
            if Y > 8.6 and Y < 9.2:
                return tone(c.accent, f)
            if front and Y > 1.3 and Y < 2.0 and x < 2.6:
                return tone(c.accent, f)
            return tone(top, f + weave(c, fx, fy, face))
        # a shirt: buttons down the front, a collar, a pocket and creases
        f += wave
        if front and x < 0.14 and Y > 1.5:
            f += -0.14
        if front and abs(x) < 0.5 and int(Y + 0.5) % 2 == 0 and 1.8 < Y < 9:
            return tone(top, f - 0.3)
        if front and Y < 2.3 and x > 1.4 and x < 3.2:
            f += 0.1 * (Y < 2.0)
        if front and 2.6 < X < 4.0 and 3.2 < Y < 5.2 and (abs(Y - 3.2) < 0.3 or abs(Y - 5.1) < 0.3 or abs(X - 2.7) < 0.3):
            f += -0.1
        return tone(top, f + weave(c, fx, fy, face))
    if name in ("arm", "forearm"):
        end = 5.0 if c.short else 10.0
        cuff = end - 1.0
        if Y > 2.0 + end:
            hand = tone(c.skin, f + 0.03 * (Y > 11.5) + 0.02 * (hash01(fx, fy, c.seed) - 0.5) * 2)
            return hand
        top = c.top
        f += 0.03 * math.sin(Y * 2.0 + c.seed) + 0.012 * blotch(fx + 5, fy + 5, c.seed + 4, 4)
        if Y > 2.0 + cuff:
            f += -0.1
        if c.style == "stripes" and int(Y) % 2 == 1 and Y > 2.5:
            return tone(c.accent, f)
        # the sleeve wrinkles at the elbow
        if abs(Y - 7.0) < 0.5:
            f += -0.08 * (back or face in ("left", "right"))
        return tone(top, f + weave(c, fx, fy, face))
    # the legs: trousers, or skin and stockings under a skirt, and shoes
    rel = X + 1.9
    if Y >= 22.0:
        shoe = c.shoes
        sole = Y > 23.35
        if sole or face == "bottom":
            return tone(shoe, -0.35)
        f += 0.25 * (front and Y < 23.0 and Y > 22.2) - 0.05 * (face == "back") + 0.02 * (hash01(fx, fy, c.seed + 3) - 0.5) * 2
        return tone(shoe, f)
    if c.skirt or c.style == "dress":
        col = c.stocking or c.skin
        if c.stocking:
            return tone(col, f + 0.02 * math.sin(Y * 3.0) + weave(c, fx, fy, face) * 0.5)
        return tone(col, f + 0.02 * (hash01(fx, fy, c.seed) - 0.5) * 2 + 0.02 * blotch(fx, fy, c.seed + 6))
    f += 0.03 * math.sin(Y * 1.7 + x + c.seed) + 0.012 * blotch(fx + 9, fy + 9, c.seed + 7, 4)
    if abs(rel) < 0.15 and face in ("front", "back"):
        f += -0.05
    if face in ("left", "right") and abs(Z) < 0.2:
        f += -0.08
    if Y > 17.2 and Y < 18.9 and front:
        f += 0.06
    if abs(Y - 18.0) < 0.35 and back:
        f += -0.12
    if Y > 21.0:
        f += -0.1
    return tone(c.bottom, f + weave(c, fx, fy, face))


def cloth_bust(c, face, fx, fy, fw, fh):
    f = lit(face, fx, fy, fw, fh)
    x, y = fx / PPU, fy / PPU
    if face == "front":
        f += 0.06 * ell(x, y, fw / PPU / 2, 1.8, 2.2, 2.2) - 0.08 * near(y, 3.7, 0.6)
    if c.style == "dress" and face == "front" and y < 0.7:
        return tone(c.accent, f)
    return tone(c.top, f + weave(c, fx, fy, face))


def cloth_skirt(c, face, fx, fy, fw, fh):
    x, y = fx / PPU, fy / PPU
    f = lit(face, fx, fy, fw, fh)
    h = fh / PPU
    f += 0.05 * math.sin(x * 2.4 + (c.seed % 5)) + 0.012 * blotch(fx + 7, fy, c.seed + 8, 4)
    if y > h - 1.0:
        return tone(c.accent if c.style == "dress" else c.bottom, f - 0.12 + weave(c, fx, fy, face))
    if face in ("front", "back") and int(x * 1.5) % 3 == 0:
        f += -0.1
    return tone(c.bottom, f + weave(c, fx, fy, face))


def cloth_plain(base):
    """Boxes of the body that are never seen when it is dressed: painted as the clothes are."""
    def fn(face, fx, fy, fw, fh):
        return tone(base, lit(face, fx, fy, fw, fh))
    return fn
