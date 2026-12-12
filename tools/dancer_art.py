"""The skins of the Vanilla Unicorn's dancers: six looks, three costumes each and those of the VIP room.

A sheet is 128x128 but DancerModel reads it as 64x64, so there are two pixels to a model unit: room for a
face, make-up and the cut of a costume. Boxes below are (u, v, width, height, depth) in model units and match
DancerModel.data(); a face of one is painted through a function of its own pixels.
"""
import numpy as np
from PIL import Image

from pixelart import tone

# name, skin, hair, eyes, colour of the costume, hairstyle, eye shadow, lips: in the order of DancerEntity.look()
LOOKS = (
    ("blonde", (238, 194, 160), (238, 206, 122), (70, 130, 180), (232, 76, 154), "long", (204, 120, 170), (214, 60, 96)),
    ("brunette", (216, 164, 124), (96, 58, 36), (92, 140, 70), (208, 44, 62), "ponytail", (150, 96, 70), (186, 44, 58)),
    ("raven", (246, 210, 186), (40, 32, 48), (120, 96, 170), (146, 84, 214), "bob", (120, 90, 170), (170, 36, 74)),
    ("red", (242, 198, 166), (196, 74, 38), (60, 150, 110), (38, 178, 168), "tails", (90, 160, 150), (222, 80, 84)),
    ("ebony", (134, 90, 64), (34, 24, 26), (150, 104, 60), (244, 160, 44), "curls", (190, 130, 60), (150, 50, 62)),
    ("silver", (228, 180, 146), (216, 208, 228), (96, 170, 200), (120, 150, 240), "braid", (150, 150, 204), (204, 84, 110)),
)
# In the order of DancerEntity.costume(); those from lingerie on are seen only in the VIP room, and only where the
# game rule allows. Topless is the lingerie without its bra; nude is nothing but her heels, and is not chosen but
# tipped for. The last is not the club's at all: it is what the women of the village streets wear.
COSTUMES = ("sequins", "bodysuit", "bikini", "lingerie", "topless", "nude", "street")
VIP_ONLY = ("lingerie", "topless", "nude")

HEAD, HAT = (0, 0, 8, 8, 8), (32, 0, 8, 8, 8)
CHEST, WAIST, HIPS = (0, 16, 8, 6, 3), (22, 16, 6, 3, 3), (40, 16, 8, 3, 4)
BUST = ((0, 25, 4, 4, 3), (14, 25, 4, 4, 3))          # right, left
BUTT = ((28, 25, 4, 4, 3), (42, 25, 4, 4, 3))
CLEFT = (56, 25, 1, 4, 2)                              # what shows between the two, set back from them
ARM, FOREARM = (0, 32, 3, 6, 3), (12, 32, 3, 6, 3)
THIGH, SHIN = (24, 32, 4, 6, 4), (40, 32, 4, 6, 4)
TOE, HEEL = (0, 41, 3, 1, 3), (14, 41, 1, 1, 1)
HAIR_ROWS = (92, 128)                                  # the hair boxes of the model take their strands from here

LIGHT = {"front": 0.0, "back": -0.1, "right": 0.05, "left": -0.12, "top": 0.16, "bottom": -0.28}
GOLD, NET, LASH = (250, 214, 100), (54, 36, 58), (46, 30, 54)


class Sheet:
    def __init__(self):
        self.a = np.zeros((128, 128, 4), dtype=np.uint8)

    def put(self, x, y, c):
        if 0 <= x < 128 and 0 <= y < 128:
            self.a[y, x] = tuple(int(v) for v in c[:3]) + (255,)

    @staticmethod
    def rects(box):
        u, v, w, h, d = (2 * n for n in box)
        return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
                "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}

    def paint(self, box, fn, faces=None):
        """fn(face, x, y, w, h) gives the colour of a pixel of a face, or None to leave it."""
        for name, (x0, y0, fw, fh) in self.rects(box).items():
            if faces and name not in faces:
                continue
            for y in range(fh):
                for x in range(fw):
                    c = fn(name, x, y, fw, fh)
                    if c is not None:
                        self.put(x0 + x, y0 + y, c)

    def image(self):
        return Image.fromarray(self.a, "RGBA")


def lit(face, x, y, w, h):
    f = LIGHT[face]
    if face in ("front", "back"):
        f += 0.07 - 0.14 * (x / max(1, w - 1))
    if face not in ("top", "bottom"):
        f -= 0.06 * (y / max(1, h - 1))
    return f


class Palette:
    def __init__(self, look, costume):
        _, self.skin, self.hair, self.eye, colour, self.style, self.shadow, self.lips = LOOKS[look]
        self.costume = COSTUMES[costume]
        if self.costume == "sequins":
            self.cloth, self.accent, self.boot = colour, GOLD, (40, 24, 46)
        elif self.costume in ("bodysuit", "street") + VIP_ONLY:
            self.cloth, self.accent, self.boot = (40, 30, 52), colour, (26, 18, 32)
        else:
            self.cloth, self.accent, self.boot = (244, 240, 248), colour, colour

    def colour(self, material, face, x, y, w, h):
        f = lit(face, x, y, w, h)
        if material == "skin":
            return tone(self.skin, f)
        if material == "cloth":
            sparkle = 0.3 if self.costume == "sequins" and (x * 7 + y * 13) % 11 == 0 else 0.0
            return tone(self.cloth, f + sparkle + (0.03 if (x + y) % 2 == 0 else -0.02))
        if material == "accent":
            return tone(self.accent, f + (0.04 if (x + y) % 2 == 0 else -0.03))
        if material == "gold":
            return tone(GOLD, f + (0.15 if (x + y) % 3 == 0 else 0.0))
        if material == "boot":
            return tone(self.boot, f + (0.38 if x == 2 and 2 < y < h - 3 else 0.0))
        if material == "sole":
            return tone(self.boot, -0.5)
        if material == "nipple":                    # her own skin, deeper and rosier: never a colour of the costume
            r, g, b = self.skin
            return tone((int(r * 0.8), int(g * 0.58), int(b * 0.56)), f)
        if material == "areola":                    # between the two
            r, g, b = self.skin
            return tone((int(r * 0.9), int(g * 0.76), int(b * 0.74)), f)
        if material == "net":
            return tone(NET, f) if (x + y) % 4 == 0 or (x - y) % 4 == 0 else tone(self.skin, f - 0.05)
        raise ValueError(material)


# ---------------------------------------------------------------- what each costume puts where
# Each gives the material of a pixel: face is front/back/left/right/top/bottom, x and y run over that face.

def street(part, side, face, x, y, w, h):
    """What is worn on the street: a short top cut low, a skirt in her colour, fishnets and boots."""
    if part == "chest":
        if face in ("top", "bottom") or y >= 7:
            return "skin"                                                   # shoulders and midriff bare
        if y < 2:                                                           # two straps
            return "cloth" if face in ("front", "back") and (2 <= x <= 3 or w - 4 <= x <= w - 3) else "skin"
        if face == "front" and abs(x - (w - 1) / 2) < 4.5 - y:
            return "skin"                                                   # the neckline
        return "accent" if y == 6 else "cloth"
    if part == "bust":
        if face == "top" or face == "front" and y < 2:
            return "skin"
        return "accent" if face == "front" and y == 2 else "cloth"
    if part == "hips":
        return "gold" if y == 0 and face != "bottom" else "accent"          # a belt on the skirt
    if part == "butt":
        return "accent"
    if part == "forearm":
        return "gold" if y in (8, 9) else "skin"                            # bangles
    if part == "thigh":
        return "accent" if y < 4 else "net"
    if part == "shin":
        return "net" if y < 2 else "boot"
    return "skin"


def chest(costume, face, x, y, w, h):
    if costume == "street":
        return street("chest", 0, face, x, y, w, h)
    mid = abs(x - (w - 1) / 2)
    if costume == "sequins":
        if face in ("top", "bottom"):
            return "skin"
        if y < 4:
            strap = face == "front" and x in (4, 5, 10, 11) or face == "back" and x in (7, 8)
            return "cloth" if strap else "skin"
        if face == "back":
            return "cloth" if 12 > y >= 8 else ("cloth" if x in (7, 8) and y < 8 else "skin")
        return "cloth"
    if costume == "bodysuit":
        if face == "top":
            return "skin"
        if face == "front":
            if y < 2:
                return "cloth" if x in (2, 3, 12, 13) else "skin"
            return "skin" if mid <= 3.2 - y * 0.3 else "cloth"
        if face == "back":
            if y < 2:
                return "cloth" if x in (2, 3, 12, 13) else "skin"
            return "skin" if (mid / 3.4) ** 2 + ((y - 6.5) / 3.6) ** 2 < 1 else "cloth"
        return "skin" if y < 2 else "cloth"
    if costume in VIP_ONLY:                         # bare but for a band under the bust
        if face not in ("top", "bottom") and y in (10, 11):
            return "accent"
        if costume == "lingerie":                   # the bra's straps over the shoulders and its band across the back
            if face == "front" and y < 6 and x in (4, 11):
                return "cloth"
            if face == "back" and (y in (5, 6) or y < 5 and x in (4, 11)):
                return "cloth"
            if face in ("left", "right") and y in (5, 6):
                return "cloth"
        return "skin"
    # bikini: only its strings show on the chest itself, the cups are the bust boxes
    if face in ("top", "bottom"):
        return "skin"
    if face == "front" and y < 6 and x in (4, 11):
        return "accent"
    if face == "back" and y < 6 and x in (7, 8):
        return "accent"
    return "accent" if y in (6, 7) else "skin"


def waist(costume, face, x, y, w, h):
    if costume == "street":
        return street("waist", 0, face, x, y, w, h)
    if costume == "bodysuit":
        if face in ("left", "right"):
            return "skin" if 0 < x < w - 1 and y < h - 1 else "cloth"
        if face == "front" and x in (5, 6) and y % 2 == 0:
            return "accent"
        return "cloth"
    if costume in VIP_ONLY:                       # a garter belt
        return "accent" if face not in ("top", "bottom") and y >= 4 else "skin"
    if costume == "bikini" and face not in ("top", "bottom") and y == (4 if face != "front" or abs(x - 5.5) > 2 else 5):
        return "gold"
    return "skin"


def hips(costume, face, x, y, w, h):
    if costume == "street":
        return street("hips", 0, face, x, y, w, h)
    mid = abs(x - (w - 1) / 2)
    if face in ("top", "bottom"):
        return "skin"
    if costume == "sequins":
        return "gold" if y < 2 else "cloth"
    if costume == "bodysuit":
        if face in ("left", "right"):
            return "cloth" if y < 2 else "skin"
        return "cloth" if mid <= 7.5 - y * 0.75 else "skin"
    if costume in VIP_ONLY:                       # a thong, the garters' straps either side of it
        if face in ("left", "right"):
            return "cloth" if y in (1, 2) else "skin"
        if face == "back":
            return "cloth" if y in (1, 2) or mid < 1 else "skin"
        if x in (2, 13):
            return "accent"
        return "cloth" if y >= 1 and mid <= 6.5 - (y - 1) * 1.3 else "skin"
    if face in ("left", "right"):
        return "accent" if y in (1, 2) else "skin"
    if y == 0:
        return "skin"
    return "cloth" if mid <= 7.5 - (y - 1) * 1.2 else ("accent" if y in (1, 2) else "skin")


def bust(costume, side, face, x, y, w, h):
    if costume == "street":
        return street("bust", side, face, x, y, w, h)
    inner = x == (w - 1 if side == 0 else 0) or x == (w - 2 if side == 0 else 1)
    if costume == "sequins":
        if face == "top":
            return "skin" if y < 2 or inner else "cloth"
        return "cloth"
    if costume == "bodysuit":
        if face == "top":
            return "skin" if y < 3 or inner else "cloth"
        if face == "front":
            return "skin" if inner and y < 5 else ("accent" if y == 0 else "cloth")
        return "cloth"
    if costume == "lingerie":                       # a lace bra: dark cups edged in her colour, a gold bead between
        if face == "top":
            return "skin" if y < 3 or inner else "cloth"
        if face == "front":
            if inner:
                return "gold" if y == h - 2 and x == (w - 1 if side == 0 else 0) else "skin"
            if y == 0 or (x + y) % 4 == 0 and 0 < y < h - 1:
                return "accent"
            return "cloth"
        return "cloth"
    if costume in ("topless", "nude"):              # bare
        if face == "front" and x in (3, 4) and y in (4, 5):
            return "nipple"
        if face == "front" and (x in (3, 4) and y in (3, 6) or x in (2, 5) and y in (4, 5)):
            return "areola"
        return "skin"
    if face == "front":
        if abs(x - 3.5) <= y * 0.7 + 0.5:
            return "accent" if abs(x - 3.5) > y * 0.7 - 0.5 or y == h - 1 else "cloth"
        return "skin"
    if face == "bottom":
        return "cloth"
    return "skin"


def butt(costume, side, face, x, y, w, h):
    if costume == "street":
        return street("butt", side, face, x, y, w, h)
    outer = x if side == 0 else w - 1 - x          # 0 at the outer edge, on the back face
    if face != "back":
        return "skin" if face == "bottom" or costume in ("bikini",) + VIP_ONLY else "cloth"
    if costume == "sequins":
        return "skin" if y >= 6 and outer < 2 else "cloth"
    if costume == "bodysuit":
        return "skin" if outer < y * 0.7 else "cloth"
    if costume in VIP_ONLY:                       # no more than the string between them
        return "cloth" if outer == w - 1 and y < 4 else "skin"
    return "cloth" if outer >= 3 + y * 0.45 else "skin"


def arm(costume, face, x, y, w, h):
    if costume == "street":
        return street("arm", 0, face, x, y, w, h)
    return "skin"


def forearm(costume, face, x, y, w, h):
    if costume == "street":
        return street("forearm", 0, face, x, y, w, h)
    if costume == "sequins":
        return "gold" if y in (2, 3) else ("cloth" if y > 3 or face == "bottom" else "skin")
    if costume == "bodysuit":
        return "accent" if y in (7, 8) and face not in ("top", "bottom") else "skin"
    if costume in VIP_ONLY:                       # long gloves
        return "accent" if y == 2 and face not in ("top", "bottom") else ("cloth" if y > 2 or face == "bottom" else "skin")
    return "accent" if y >= 3 or face == "bottom" else "skin"


def thigh(costume, face, x, y, w, h):
    if costume == "street":
        return street("thigh", 0, face, x, y, w, h)
    if face in ("top", "bottom"):
        return "skin"
    if costume == "sequins":
        return "cloth" if y < 2 or y in (6, 7) else "skin"
    if costume == "bodysuit":
        return "accent" if y in (1, 2) else ("skin" if y < 1 else "net")
    if costume in VIP_ONLY:                       # stockings held by the garters
        if y < 5:
            return "accent" if face == "front" and x in (3, 4) else "skin"
        return "accent" if y in (5, 6) else "net"
    return "skin" if y < 4 else ("gold" if y == 4 else "boot")


def shin(costume, face, x, y, w, h):
    if costume == "street":
        return street("shin", 0, face, x, y, w, h)
    if costume == "sequins":
        return "cloth" if y < 2 and face not in ("top", "bottom") else "boot"
    if costume in ("bodysuit",) + VIP_ONLY:
        if face == "top":
            return "net"
        return "boot" if y > 5 or face == "bottom" else ("accent" if y == 5 and costume == "bodysuit" else "net")
    return "boot"


# ---------------------------------------------------------------- the head

def strand(hair, x, y):
    return tone(hair, (0.14, -0.04, -0.16, 0.04)[x % 4] - 0.004 * y + (0.12 if (x * 5 + y * 3) % 11 == 0 else 0.0))


FRINGE = {
    "long": ["XXXXXXXX", "XXXXX..X", "XX.....X", "X......X", "X......X", "X......X", "X......X"],     # swept to one side
    "bob": ["XXXXXXXX", "XXXXXXXX", "XXXXXXXX", "X......X", "X......X", "X......X", "X......X"],      # a full fringe
    "ponytail": ["XXXXXXXX", "X......X", "X......X", "X......."],                                     # drawn back, a loose strand
    "tails": ["XXXXXXXX", "XXX..XXX", "X......X", "X......X", "X......X"],                            # parted in the middle
    "curls": ["XXXXXXXX", "XXXXXXXX", "XXX..XXX", "X......X", "X......X", "X......X"],                # a cloud of it
    "braid": ["XXXXXXXX", "XXXXXX.X", "XX.....X", "X......."],                                        # combed across
}
SIDE_ROWS = {"long": 16, "bob": 16, "ponytail": 7, "tails": 9, "curls": 16, "braid": 8}


def head(s, p):
    skin, hair = p.skin, p.hair

    def base(face, x, y, w, h):
        if face == "front" or face == "bottom":
            return tone(skin, lit(face, x, y, w, h))
        return strand(hair, x, y)
    s.paint(HEAD, base)
    fx, fy, _, _ = s.rects(HEAD)["front"]

    def px(x, y, c):
        s.put(fx + x, fy + y, c)
    for x in range(16):                                                # hairline, a lit brow, a shaded jaw
        px(x, 0, strand(hair, x, 0)); px(x, 1, strand(hair, x, 1))
        px(x, 15, tone(skin, -0.2)); px(x, 14, tone(skin, -0.1))
    for x in range(3, 13):
        px(x, 3, tone(skin, 0.1))
    for left in (False, True):
        m = (lambda x: 15 - x) if left else (lambda x: x)              # the left eye is the right one mirrored
        for x in (2, 3, 4, 5):
            px(m(x), 5, tone(hair, -0.45) if x > 2 else tone(skin, -0.05))                            # brow, arched
            px(m(x), 6, p.shadow)                                                                     # eye shadow
            px(m(x), 7, LASH)                                                                         # upper lashes
        px(m(1), 6, LASH)                                                                             # and their wing
        px(m(2), 8, (238, 240, 244)); px(m(5), 8, (246, 248, 250))
        px(m(2), 9, (224, 226, 232)); px(m(5), 9, (236, 238, 242))
        for x in (3, 4):
            px(m(x), 8, tone(p.eye, -0.1)); px(m(x), 9, tone(p.eye, 0.2))
        px(m(4), 8, (24, 18, 30)); px(m(3), 8, (255, 255, 255))                                       # pupil, catch-light
        px(m(2), 10, tone(skin, -0.14)); px(m(3), 10, tone(skin, -0.1)); px(m(4), 10, tone(skin, -0.1))
        for x, y in ((2, 11), (3, 11), (4, 11), (3, 12)):                                             # blush
            px(m(x), y, (min(255, skin[0] + 10), skin[1] - 26, skin[2] - 10))
    px(7, 10, tone(skin, -0.12)); px(8, 10, tone(skin, -0.2)); px(7, 9, tone(skin, 0.08))            # nose
    for x in (6, 7, 8, 9):
        px(x, 12, tone(p.lips, -0.15)); px(x, 13, p.lips)
    px(7, 12, tone(p.lips, -0.3)); px(8, 12, tone(p.lips, -0.3))                                      # the bow of the lip
    px(7, 13, tone(p.lips, 0.35)); px(5, 12, tone(skin, -0.12)); px(10, 12, tone(skin, -0.12))
    # the hair proper is the outer layer of the head, so it stands off the face
    rows = SIDE_ROWS[p.style]
    fringe = FRINGE[p.style]

    def over(face, x, y, w, h):
        if face == "top":
            return strand(hair, x, y)
        if face == "back":
            if p.style == "ponytail":
                if 6 <= x <= 9 and 2 <= y <= 5:
                    return tone(p.accent if p.costume != "sequins" else p.cloth, 0.1)                 # the tie
                if y >= 12:
                    return None
            return strand(hair, x, y)
        if face in ("left", "right"):
            return strand(hair, x, y) if y < rows - (x % 3 == 1) else None
        if face == "front":
            row = fringe[y // 2] if y // 2 < len(fringe) else None
            if row and row[x // 2] == "X":
                last = y // 2 + 1 >= len(fringe) or fringe[y // 2 + 1][x // 2] != "X"
                if last and y % 2 == 1 and x % 2 == 1 and y > 3:
                    return None                                                                       # a ragged edge
                return strand(hair, x, y)
        return None
    s.paint(HAT, over)
    for x in range(128):
        for y in range(*HAIR_ROWS):
            s.put(x, y, strand(hair, x, y - HAIR_ROWS[0]))


# ---------------------------------------------------------------- the body under the costume
# Bare skin is not one flat colour: each gives how much lighter or darker a pixel of skin is for what lies
# under it. They are laid over the parts of the nude sheet, and over the chest of the topless one.
def body_chest(face, x, y, w, h):
    m = min(x, w - 1 - x)                           # from the nearer side
    if face == "front":
        if y == 1 and 2 <= m <= 6:
            return -0.10                            # the collarbones, and the light on them
        if y == 2 and 2 <= m <= 6:
            return 0.06
        if m == 7:
            return -0.09 if y <= 2 else -0.05       # the notch of the throat, the breastbone
        if y >= h - 2 and 1 <= m <= 3:
            return -0.06 if (x + y) % 2 == 0 else -0.02                 # ribs under the bust
        if m == 0:
            return -0.08
    if face == "back":
        if m == 7:
            return -0.10                            # the spine
        if 2 <= y <= 6 and m == 3:
            return -0.07                            # the shoulder blades
        if 2 <= y <= 6 and m == 4:
            return 0.05
        if y == 0 and 1 <= m <= 5:
            return 0.05
    return 0.0


def body_waist(face, x, y, w, h):
    m = min(x, w - 1 - x)
    if face == "front":
        if m == 1:
            return -0.07                            # the flanks
        if m == 3 and 1 <= y <= 4:
            return -0.035                           # a trace of muscle either side of the middle
        if y == h - 1 and 2 <= m <= 4:
            return 0.04                             # the swell of the belly below the navel
    if face == "back":
        if m == w // 2 - 1:
            return -0.10                            # the spine, and the hollow either side of it
        if m == w // 2 - 2:
            return 0.05
        if y == h - 1 and m == 2:
            return -0.13                            # the two dimples above the hips
    return 0.0


def body_hips(face, x, y, w, h):
    m = min(x, w - 1 - x)
    if face == "front":
        if y in (0, 1) and m in (2, 3):
            return 0.08                             # the hip bones
        if y >= 2 and m == y + 1:
            return -0.09                            # the creases running down and in from them
        if y >= 2 and m == y + 2:
            return 0.04
    if face == "back":
        if m == w // 2 - 1 and y >= h // 2:
            return -0.13                            # where the cheeks part
        if y == 0 and m == 5:
            return -0.08
    if face in ("left", "right") and y >= 2 and x in (1, 2):
        return 0.05                                 # the round of the hip
    if face == "bottom":
        # Between the legs it is in shadow, deepest along the middle and towards the back
        return -0.1 - (0.12 if m >= w // 2 - 1 else 0.05 if m == w // 2 - 2 else 0.0) - 0.02 * y
    return 0.0


def body_arm(face, x, y, w, h):
    if face in ("front", "left", "right") and y <= 1:
        return 0.06                                 # the shoulder
    if face == "front" and y == h - 1:
        return -0.06                                # the crook of the elbow
    if face == "back" and y >= h - 2:
        return -0.05 if y == h - 1 else 0.05        # the point of it
    return 0.0


def body_forearm(face, x, y, w, h):
    if y == h - 3:
        return -0.05                                # the wrist
    if face == "front" and x == w // 2 and y < h - 4:
        return 0.04
    return 0.0


def body_thigh(face, x, y, w, h):
    m = min(x, w - 1 - x)
    if face == "front":
        if y >= h - 3 and m >= w // 2 - 2:
            return 0.07 if y < h - 1 else -0.05     # the knee
        if m == w // 2 - 1 and y < h - 4:
            return 0.04                             # the long muscle of the thigh
        if m == 0:
            return -0.05
    if face == "back":
        if y == 0:
            return -0.10                            # the fold under the cheek
        if y == h - 1:
            return -0.08                            # the back of the knee
        if m >= w // 2 - 1 and 2 <= y <= h - 4:
            return 0.04
    return 0.0


def body_shin(face, x, y, w, h):
    m = min(x, w - 1 - x)
    if face == "front":
        if y <= 1 and m >= w // 2 - 1:
            return 0.08                             # the kneecap
        if y == 2:
            return -0.04
        if m == w // 2 - 1 and y > 2:
            return 0.05                             # the shin bone
    if face == "back":
        if 2 <= y <= h // 2 and m >= w // 2 - 1:
            return 0.07                             # the calf
        if y == h // 2 + 1:
            return -0.04
    if y >= h - 4 and m == 0:
        return -0.05                                # the ankle narrows
    return 0.0


def skin(look, costume):
    """The sheet of one dancer in one costume."""
    p = Palette(look, costume)
    s = Sheet()
    head(s, p)
    c = p.costume

    def part(box, fn, extra=None, bare=True, body=None):
        def colour(face, x, y, w, h):
            # Nude, every part is skin whatever its costume would put there; the bust says for itself
            material = "skin" if c == "nude" and bare else fn(c, face, x, y, w, h)
            col = p.colour(material, face, x, y, w, h)
            if body and material == "skin" and (c == "nude" or c == "topless" and box is CHEST):
                col = tone(col, body(face, x, y, w, h))
            return extra(face, x, y, w, h, col) if extra else col
        s.paint(box, colour)
    part(CHEST, chest, body=body_chest)

    def belly(face, x, y, w, h, col):
        if face == "front" and (c == "nude" or waist(c, face, x, y, w, h) == "skin"):
            if (x, y) in ((5, 3), (6, 3)):
                return tone(p.skin, -0.28)                                                            # navel
            if c == "nude" and (x, y) in ((5, 2), (6, 2)):
                return tone(p.skin, -0.1)                                                             # the hood of it
            if c == "nude" and (x, y) in ((5, 4), (6, 4)):
                return tone(p.skin, 0.1)
            if x in (0, w - 1):
                return tone(p.skin, -0.2)                                                             # the waist turns away
            if x in (5, 6) and y < 3:
                return tone(p.skin, 0.06)
        return col
    part(WAIST, waist, belly, body=body_waist)

    def groin(face, x, y, w, h, col):
        m = min(x, w - 1 - x)
        if c == "nude" and face == "front" and (y == h - 2 and m >= w // 2 - 2 or y == h - 1 and m == w // 2 - 1):
            return tone(p.hair, -0.15 if (x + y) % 2 == 0 else -0.28)                                 # a trimmed patch of hair
        return col
    part(HIPS, hips, groin, body=body_hips)
    for side in (0, 1):
        def cup(face, x, y, w, h, col, side=side):
            if face == "front":
                inner = x == (w - 1 if side == 0 else 0)
                if bust(c, side, face, x, y, w, h) == "gold":
                    return col
                if bust(c, side, face, x, y, w, h) == "skin" or inner:
                    if c in ("topless", "nude") and not inner:
                        # Bare, it is round: light on the upper slope, shade at the outer edge and underneath
                        outer = x == (0 if side == 0 else w - 1)
                        return tone(p.skin, (0.09 if y in (1, 2) and 2 <= x <= 5 else 0.02) - (0.08 if outer else 0.0) - (0.14 if y == h - 1 else 0.0))
                    return tone(p.skin, -0.18 if inner else 0.04 - 0.02 * y)                          # cleavage
                if y == h - 1:
                    return tone(col, -0.2)
                if (x, y) in ((3, 2), (4, 2), (3, 3)):
                    return tone(col, 0.18)                                                            # a highlight
            return col
        part(BUST[side], lambda cc, face, x, y, w, h, side=side: bust(cc, side, face, x, y, w, h), cup, bare=False)

        def cheek(face, x, y, w, h, col, side=side):
            if face == "back":
                inner = x == (w - 1 if side == 0 else 0)
                round_light = 0.14 - 0.035 * (abs(x - 3.5) + abs(y - 2.5))                            # the roundness of it
                return tone(col, round_light - (0.22 if inner else 0.0) - (0.14 if y == h - 1 else 0.0))
            if face == "bottom":
                return tone(col, -0.12)
            if c == "nude" and face == ("left" if side == 0 else "right"):
                # The side that faces the other cheek: in shadow, deeper further in and lower down
                # Of the sheet, the edge of this face next the front one is the edge next her body
                deep = w - 1 - x if side == 0 else x
                if deep >= w - 2 and y in (4, 5):
                    # Her anus, deep in the cleft: a small dark pucker, half of it on each cheek
                    return tuple((3 * a + b) // 4 for a, b in zip(tone(col, -0.62), (120, 50, 55)))
                if deep >= w - 2 and y in (3, 6) or deep == w - 3 and y in (4, 5):
                    return tone(col, -0.34 - 0.04 * deep - 0.02 * y)                                  # the skin drawn in about it
                return tone(col, -0.2 - 0.04 * deep - 0.02 * y)
            return col
        part(BUTT[side], lambda cc, face, x, y, w, h, side=side: butt(cc, side, face, x, y, w, h), cheek)

    def crease(face, x, y, w, h, col):
        # Between her cheeks: in their shadow, and bare, her anus low in it where it can be seen
        if c == "nude" and face == "back":
            if y in (5, 6):
                return tuple((3 * a + b) // 4 for a, b in zip(tone(col, -0.62), (120, 50, 55)))
            if y in (4, 7):
                return tone(col, -0.44)                                                               # the skin drawn in about it
            return tone(col, -0.3 - 0.01 * y)
        return tone(col, -0.3)
    # Dressed, it wears what the inner edge of a cheek wears at that height: the string, or the cloth
    part(CLEFT, lambda cc, face, x, y, w, h: butt(cc, 0, "back", 7, min(y, 7), 8, 8), crease)
    part(ARM, arm, body=body_arm)
    part(FOREARM, forearm, body=body_forearm)
    part(THIGH, thigh, body=body_thigh)
    part(SHIN, shin, body=body_shin)
    s.paint(TOE, lambda face, x, y, w, h: p.colour("sole" if face == "bottom" else "boot", face, 9, y, w, h))
    s.paint(HEEL, lambda face, x, y, w, h: p.colour("sole", face, x, y, w, h))
    return s.image()
