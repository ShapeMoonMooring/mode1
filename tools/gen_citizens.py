"""The people of the villages: a skin for every look of CitizenModel, the same person with nothing on, and what each trade wears.

A sheet is 128x128 and the model reads it as 64x64, two pixels to a model unit, as the dancers' sheets are. Heads are
painted as they always were and laid on the finer sheet with the eyes, the mouth and the nose worked over; bodies are
painted point by point on the body (tools/folk_art.py). Children have clothes and no other body.

Needs Pillow and numpy; run it with  python tools/gen_citizens.py  (or through tools/regen_all.py).
Writes into src/main/resources/assets/golfgti/textures/entity/citizen/.
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import folk_art as fa
import folk_art_v1 as fo
from pixelart import tone
from skin_art import BODY, HEAD, Skin, face, hair

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "golfgti", "textures", "entity", "citizen")

# The boxes of the first sheet, 64x64, on which the heads are still painted before they are laid on the new one
BUN, LONG = (24, 32, 4, 4, 2), (24, 40, 8, 5, 1)

PALE, FAIR, TAN, OLIVE, BROWN, DARK = (240, 204, 176), (228, 184, 148), (206, 156, 112), (186, 140, 100), (150, 100, 68), (104, 68, 48)
BLACK, CHESTNUT, BLOND, GINGER, GREY, WHITE, SAND = (34, 30, 30), (92, 56, 34), (212, 176, 96), (176, 88, 40), (150, 150, 152), (226, 226, 222), (160, 124, 78)


def look(skin, hair_c, eye, top, bottom, shoes, style="plain", accent=None, short=False, beard=False, bald=False,
         freckles=False, stocking=None):
    return dict(skin=skin, hair=hair_c, eye=eye, top=top, bottom=bottom, shoes=shoes, style=style, accent=accent or tone(top, 0.3),
                short=short, beard=beard, bald=bald, freckles=freckles, stocking=stocking)


# name: (female, age, has a skirt, the look). CitizenModel.LOOKS lists the same names and which boxes each shows.
PEOPLE = {
    "man_0": (False, "adult", False, look(FAIR, CHESTNUT, (70, 104, 150), (176, 62, 52), (58, 66, 96), (60, 44, 34), "shirt")),
    "man_1": (False, "adult", False, look(TAN, BLACK, (74, 52, 36), (84, 120, 76), (92, 76, 58), (44, 40, 40), "vest", (60, 52, 46), beard=True)),
    "man_2": (False, "adult", False, look(DARK, BLACK, (60, 40, 30), (232, 226, 210), (52, 60, 70), (70, 50, 36), "shirt", short=True)),
    "man_3": (False, "adult", False, look(PALE, BLOND, (80, 140, 120), (62, 96, 150), (112, 100, 84), (50, 40, 34), "stripes", (232, 232, 226))),
    "woman_0": (True, "adult", True, look(FAIR, BLOND, (80, 120, 170), (196, 72, 96), (196, 72, 96), (70, 44, 40), "dress", (244, 236, 220), short=True)),
    "woman_1": (True, "adult", False, look(OLIVE, BLACK, (70, 50, 36), (238, 232, 216), (70, 84, 120), (52, 42, 40), "shirt")),
    "woman_2": (True, "adult", True, look(BROWN, BLACK, (60, 42, 30), (232, 180, 60), (120, 60, 110), (60, 40, 34), "vest", (120, 60, 110), short=True)),
    "woman_3": (True, "adult", False, look(PALE, GINGER, (84, 140, 90), (70, 130, 120), (64, 60, 70), (60, 44, 36), "stripes", (230, 230, 220), freckles=True)),
    "elder_man_0": (False, "elder", False, look(FAIR, GREY, (90, 110, 130), (120, 100, 76), (74, 70, 66), (48, 40, 36), "vest", (84, 60, 44), bald=True, beard=True)),
    "elder_man_1": (False, "elder", False, look(BROWN, WHITE, (64, 44, 32), (78, 94, 120), (90, 84, 76), (44, 38, 36), "shirt", beard=True)),
    "elder_woman_0": (True, "elder", True, look(PALE, WHITE, (96, 120, 140), (110, 86, 130), (88, 76, 100), (56, 44, 40), "dress", (226, 220, 232), stocking=(170, 160, 150))),
    "elder_woman_1": (True, "elder", True, look(TAN, GREY, (70, 54, 40), (96, 124, 100), (70, 80, 72), (50, 42, 38), "vest", (200, 190, 160), stocking=(120, 110, 104))),
    "boy_0": (False, "child", False, look(FAIR, SAND, (74, 110, 150), (220, 150, 48), (70, 96, 140), (120, 60, 40), "stripes", (240, 236, 220), short=True, freckles=True)),
    "boy_1": (False, "child", False, look(BROWN, BLACK, (60, 42, 30), (70, 150, 110), (100, 86, 70), (60, 60, 64), "plain", short=True)),
    "girl_0": (True, "child", True, look(PALE, GINGER, (80, 140, 100), (110, 160, 210), (110, 160, 210), (150, 50, 60), "dress", (244, 244, 240), short=True, freckles=True, stocking=(240, 240, 236))),
    "girl_1": (True, "child", False, look(TAN, CHESTNUT, (74, 52, 36), (224, 110, 130), (86, 80, 120), (70, 50, 44), "plain", short=True)),
}


def head(s, p, female, age):
    skin, hr = p["skin"], p["hair"]
    face(s, skin, hr, p["eye"], mouth=(184, 76, 84) if female and age != "child" else (150, 80, 72))
    if p["bald"]:
        hair(s, hr, front_rows=0, back_rows=4)
        s.on(HEAD, "top", 1, 1, 6, 6, skin, 0.1)
        s.on(HEAD, "front", 0, 0, 7, 0, skin, 0.08)
    elif female:
        hair(s, hr, front_rows=2, back_rows=8)
        # down past the ears, clear of the face
        for side, x0, x1 in (("right", 0, 5), ("left", 2, 7)):
            s.on(HEAD, side, 0, 0, 7, 2, hr, 0.0, "cloth")
            s.on(HEAD, side, x0, 3, x1, 6, hr, -0.06, "cloth")
        s.on(HEAD, "front", 0, 2, 0, 5, hr, -0.05); s.on(HEAD, "front", 7, 2, 7, 5, hr, -0.12)
    else:
        hair(s, hr, front_rows=2 if age == "child" else 1, back_rows=5)
    if p["beard"]:
        s.on(HEAD, "front", 1, 6, 6, 7, hr, -0.04, "cloth")
        s.px(HEAD, "front", 0, 6, tone(hr, -0.1)); s.px(HEAD, "front", 7, 6, tone(hr, -0.2))
        s.on(HEAD, "front", 3, 6, 4, 6, (140, 76, 70), 0.0)
        for side in ("left", "right"):
            s.on(HEAD, side, 0, 6, 7, 7, hr, -0.08, "cloth")
    if age == "elder":
        # lines across the brow and under the eyes
        for x in (2, 3, 4, 5):
            s.px(HEAD, "front", x, 2, tone(skin, -0.1))
        s.px(HEAD, "front", 1, 5, tone(skin, -0.14)); s.px(HEAD, "front", 6, 5, tone(skin, -0.16))
    if p["freckles"]:
        s.px(HEAD, "front", 2, 5, tone(skin, -0.14)); s.px(HEAD, "front", 5, 5, tone(skin, -0.14))
    s.box(*BUN, hr)
    s.box(*LONG, hr)
    s.band(LONG, 4, 4, hr, -0.18)


# How one body is unlike another, by name: muscle, fat, hair on the body, and a farmhand's tan
BODIES = {
    "man_0": (0.5, 0.3, 0.4, False), "man_1": (0.85, 0.5, 1.0, True), "man_2": (0.95, 0.15, 0.3, False), "man_3": (0.3, 0.2, 0.15, False),
    "woman_0": (0.2, 0.55, 0.0, False), "woman_1": (0.3, 0.35, 0.0, False), "woman_2": (0.2, 0.8, 0.0, True), "woman_3": (0.35, 0.15, 0.0, False),
    "elder_man_0": (0.2, 0.75, 0.8, True), "elder_man_1": (0.35, 0.4, 0.6, True),
    "elder_woman_0": (0.1, 0.6, 0.0, False), "elder_woman_1": (0.15, 0.4, 0.0, True),
}


def seed_of(name):
    return sum((i + 1) * ord(c) for i, c in enumerate(name)) % 9973


def lay(sheet, old, src, dest):
    """Lays a block of the 64-pixel sheet on this one, each pixel as four."""
    ox, oy, ow, oh = src
    block = np.repeat(np.repeat(old.a[oy:oy + oh, ox:ox + ow], 2, axis=0), 2, axis=1)
    sheet.a[dest[1] * 2:dest[1] * 2 + oh * 2, dest[0] * 2:dest[0] * 2 + ow * 2] = block


def refine_face(sheet, p, female):
    """The eyes, the mouth and the nose of a head laid on the finer sheet, worked over at its pixels."""
    x0, y0, _, _ = fa.rects(fa.HEAD)["front"]
    skin, eye, hr = p["skin"], p["eye"], p["hair"]
    lips = (184, 76, 84) if female else (150, 80, 72)

    def put(x, y, c):
        sheet.put(x0 + x, y0 + y, c)

    for iris, white, lid in ((4, 2, range(2, 6)), (10, 12, range(10, 14))):
        # the lid above the eye, and for a woman the lash
        for x in lid:
            put(x, 7, tone(hr, -0.55) if female else tone(skin, -0.16))
            put(x, 10, tone(skin, -0.05))
        if female:
            put(2 if iris == 4 else 13, 6, tone(hr, -0.5))
        put(white, 8, (246, 247, 250))
        put(white, 9, tone((236, 238, 242), -0.1))
        put(iris, 8, tone(eye, 0.12))
        put(iris + 1, 8, tone(eye, 0.35))
        put(iris, 9, tone(eye, -0.55))
        put(iris + 1, 9, tone(eye, -0.35))
    put(5, 8, (252, 252, 255))
    put(11, 8, (252, 252, 255))
    # the bridge of the nose lit and the nostrils in shadow
    for y in (9, 10):
        put(7, y, tone(skin, 0.06))
        put(8, y, tone(skin, -0.02))
    put(6, 11, tone(skin, -0.2))
    put(9, 11, tone(skin, -0.22))
    put(7, 11, tone(skin, -0.12))
    put(8, 11, tone(skin, -0.16))
    # the mouth: the upper lip in shadow, the lower lit, the corners drawn in
    for x in range(6, 10):
        put(x, 12, tone(lips, -0.14))
        put(x, 13, tone(lips, 0.06))
    put(7, 13, tone(lips, 0.3))
    put(5, 12, tone(skin, -0.14))
    put(10, 12, tone(skin, -0.16))


class Old:
    """The painting calls of the first generator, a unit of its sheet to a cell, laid on this sheet two pixels to the unit."""

    VIRTUAL = {HEAD: ((fa.HEAD, 0),), BODY: ((fa.CHEST, 0), (fa.PELVIS, 8))}

    def __init__(self):
        self.sheet = fa.Sheet()

    def cells(self, box, face, x, y):
        pieces = self.VIRTUAL[box]
        if face in ("top", "bottom"):
            real, row = (pieces[0] if face == "top" else pieces[-1])[0], 0
        else:
            real, row = pieces[0][0], y
            for candidate, offset in pieces:
                if y >= offset:
                    real, row = candidate, y - offset
        fx0, fy0, fw, fh = fa.rects(real)[face]
        for dy in range(2):
            for dx in range(2):
                px, py = x * 2 + dx, row * 2 + dy
                if px < fw and py < fh:
                    yield fx0 + px, fy0 + py

    def put(self, box, face, x, y, c):
        for px, py in self.cells(box, face, x, y):
            self.sheet.put(px, py, c)

    def on(self, box, face, x0, y0, x1, y1, base, lit=0.0, texture=None):
        w, h, d = box[2], box[3], box[4]
        fw, fh = {"front": (w, h), "back": (w, h), "left": (d, h), "right": (d, h), "top": (w, d), "bottom": (w, d)}[face]
        for y in range(max(0, y0), min(fh - 1, y1) + 1):
            for x in range(max(0, x0), min(fw - 1, x1) + 1):
                f = lit
                if texture == "cloth":
                    f += 0.035 if (x + y) % 2 == 0 else -0.02
                if face in ("front", "back"):
                    f += 0.08 - 0.18 * (x / max(1, fw - 1))
                self.put(box, face, x, y, tone(base, f))

    def px(self, box, face, x, y, colour):
        self.put(box, face, x, y, colour)

    def band(self, box, y0, y1, base, lit=0.0, texture="cloth", faces=("front", "back", "left", "right")):
        for face in faces:
            self.on(box, face, 0, y0, 99, y1, base, lit, texture)

    def image(self):
        return self.sheet.image()


def bare_body_v1(sheet, name, p, female, age):
    """A woman bare as before 1.75.0 (folk_art_v1): the sheet of two pixels to the unit, her body hair painted in."""
    muscle, fat, hairy, tan = BODIES[name]
    paint_bare_v1(sheet, fo.Build(p["skin"], p["hair"], female, age == "elder", muscle, fat, hairy, tan, seed_of(name)))


def paint_bare_v1(sheet, b):
    old = fo.Sheet()
    old.a = sheet.a
    sheet = old
    for part in fo.PARTS:
        fo.paint(sheet, part, lambda *a, part=part: fo.skin_body(b, part, *a))
    fo.paint_box(sheet, fo.BUST, lambda *a: fo.bare_bust(b, *a))
    fo.paint_box(sheet, fo.CHEEK, lambda *a: fo.bare_cheek(b, *a))
    fo.paint_box(sheet, fo.CLEFT, lambda *a: fo.bare_cleft(b, *a))
    fo.paint_box(sheet, fo.SHAFT, lambda *a: fo.bare_shaft(b, *a))
    fo.paint_box(sheet, fo.SAC, lambda *a: fo.bare_sac(b, *a))


def player_v1(i):
    """The earlier body of a woman player."""
    sheet = fa.Sheet()
    paint_bare_v1(sheet, fo.Build(PLAYER_TONES[i], PLAYER_HAIR[i], True, False, 0.25, 0.45, 0.0, False, 700 + 17 * i + 101))
    return sheet.image()


def bare_body(sheet, name, p, female, age):
    muscle, fat, hairy, tan = BODIES[name]
    # Body hair is a sheet of its own now (hair_sheet), so that how much of it there is can be chosen for each person
    paint_bare(sheet, fa.Build(p["skin"], p["hair"], female, age == "elder", muscle, fat, 0.0, tan, seed_of(name)))


def paint_bare(sheet, b):
    """A bare body of this build over the whole of a sheet but its head, on the fine sheet (four pixels to the unit)."""
    for part in fa.PARTS:
        fa.paint(sheet, part, lambda *a, part=part: fa.skin_body(b, part, *a))
    fa.paint_box(sheet, fa.BUST, lambda *a: fa.bare_bust(b, *a))
    fa.paint_box(sheet, fa.CHEEK, lambda *a: fa.bare_cheek(b, *a))
    fa.soften(sheet, [box for box, _, _ in fa.PARTS.values()] + [fa.BUST, fa.CHEEK] + list(fa.EXTRAS.values()))
    # What is small and was drawn for the sheet of two pixels to the unit is laid as it was, each pixel as four
    fa.paint_box(sheet, fa.CLEFT, lambda *a: fa.bare_cleft(b, *a), coarse=True)
    fa.paint_box(sheet, fa.SHAFT, lambda *a: fa.bare_shaft(b, *a), coarse=True)
    fa.paint_box(sheet, fa.SAC, lambda *a: fa.bare_sac(b, *a), coarse=True)
    for kind, box in fa.EXTRAS.items():
        fa.paint_box(sheet, box, lambda *a, kind=kind: fa.bare_flesh(b, kind, *a))


def clothed_body(sheet, name, p, female, age, skirt):
    c = fa.Clothes(dict(p, skirt=skirt), female, age == "child", seed_of(name))
    for part in fa.PARTS:
        fa.paint(sheet, part, lambda *a, part=part: fa.cloth_body(c, part, *a))
    fa.paint_box(sheet, fa.BUST, lambda *a: fa.cloth_bust(c, *a))
    # Never seen on one dressed, and painted as what is over it
    fa.paint_box(sheet, fa.CHEEK, fa.cloth_plain(c.bottom))
    fa.paint_box(sheet, fa.CLEFT, fa.cloth_plain(c.bottom))
    fa.paint_box(sheet, fa.SHAFT, fa.cloth_plain(c.skin))
    fa.paint_box(sheet, fa.SAC, fa.cloth_plain(c.skin))
    fa.paint_box(sheet, fa.SKIRT, lambda *a: fa.cloth_skirt(c, *a))


def person(name, stripped=False):
    female, age, skirt, p = PEOPLE[name]
    old = Skin()
    head(old, p, female, age)
    sheet = fa.Sheet()
    lay(sheet, old, (0, 0, 32, 16), (0, 0))
    lay(sheet, old, (24, 32, 12, 6), (48, 36))
    lay(sheet, old, (24, 40, 18, 6), (0, 44))
    refine_face(sheet, p, female)
    if stripped and female:
        bare_body_v1(sheet, name, p, female, age)
    elif stripped:
        return fine_person(sheet, name, p, female, age)
    else:
        clothed_body(sheet, name, p, female, age, skirt)
    # A cane: a stick with its handle
    fa.paint_box(sheet, fa.CANE, lambda face, x, y, w, h: tone((116, 80, 46) if y > 3 else (70, 48, 30), fa.lit(face, x, y, w, h)))
    return sheet.image()


# Where the head, the bun and the long hair are on the sheet of two pixels to the unit: (x, y, width, height) in its pixels
HEAD_PARTS = ((0, 0, 128, 32), (96, 72, 24, 12), (0, 88, 36, 12))


def fine_person(coarse, name, p, female, age):
    """The same person bare, on a sheet of four pixels to the unit: the head of the coarse sheet, each pixel as four, and a body painted on this one."""
    fa.scale(4)
    try:
        sheet = fa.Sheet()
        for x, y, w, h in HEAD_PARTS:
            block = np.repeat(np.repeat(coarse.a[y:y + h, x:x + w], 2, axis=0), 2, axis=1)
            sheet.a[y * 2:(y + h) * 2, x * 2:(x + w) * 2] = block
        bare_body(sheet, name, p, female, age)
        fa.paint_box(sheet, fa.CANE, lambda face, x, y, w, h: tone((116, 80, 46) if y // 2 > 3 else (70, 48, 30), fa.lit(face, x, y, w, h)))
        return sheet.image()
    finally:
        fa.scale(2)


def hair_sheet(female, level):
    """The body hair of a level, as white strands on the bare body's layout (the game tints it to the hair of the one who wears it)."""
    fa.scale(4)
    try:
        sheet = fa.Sheet()
        seed = 301 + (17 if female else 0)
        for part in fa.PARTS:
            fa.paint(sheet, part, lambda face, X, Y, Z, n, fx, fy, fw, fh, part=part: fa.hair_dot(female, level, part, face, X, Y, Z, n, fx, fy, fw, fh, seed))
        return sheet.image()
    finally:
        fa.scale(2)


def age_sheet(female):
    """The creases and spots of a body that has lived, as translucent shadow on the bare body's layout."""
    fa.scale(4)
    try:
        sheet = fa.Sheet()
        seed = 401 + (23 if female else 0)
        for part in fa.PARTS:
            fa.paint(sheet, part, lambda face, X, Y, Z, n, fx, fy, fw, fh, part=part: fa.age_line(female, part, face, X, Y, Z, n, fx, fy, fw, fh, seed))
        return sheet.image()
    finally:
        fa.scale(2)


# The skins of the player's own body, one to each of these tones; village.SkinTone has the same, and picks the nearest to the skin of
# the player's face and tints what is left over
PLAYER_TONES = [(250, 220, 196), PALE, FAIR, (216, 168, 128), TAN, OLIVE, BROWN, DARK]
PLAYER_HAIR = [BLOND, CHESTNUT, CHESTNUT, CHESTNUT, BLACK, BLACK, BLACK, BLACK]


def player(female, i):
    if female:
        return player_v1(i)
    """The body of a grown player, undressed: leaner than a villager's, in the tone that is the closest to their own, on the fine sheet."""
    fa.scale(4)
    try:
        sheet = fa.Sheet()
        muscle, fat = (0.25, 0.45) if female else (0.6, 0.25)
        paint_bare(sheet, fa.Build(PLAYER_TONES[i], PLAYER_HAIR[i], female, False, muscle, fat, 0.0, False, 700 + 17 * i + (101 if female else 0)))
        return sheet.image()
    finally:
        fa.scale(2)


# trade: (hat, apron, sash). CitizenRenderer.JOBS lists the same names.
JOBS = {
    "armorer": (None, (58, 58, 66), None),
    "butcher": ((240, 240, 240), (232, 228, 220), None),
    "cartographer": (None, None, (212, 170, 60)),
    "cleric": ((122, 58, 150), None, (150, 84, 176)),
    "farmer": ((222, 190, 96), (120, 84, 48), None),
    "fisherman": ((60, 120, 130), None, (150, 110, 70)),
    "fletcher": ((74, 120, 56), None, (120, 84, 48)),
    "leatherworker": (None, (134, 88, 50), None),
    "librarian": ((150, 40, 40), None, None),
    "mason": (None, (96, 98, 104), None),
    "shepherd": ((134, 98, 62), None, (230, 222, 200)),
    "toolsmith": (None, (40, 40, 44), None),
    "weaponsmith": (None, (70, 52, 44), None),
    "dealer": (None, None, None),
    "mechanic": ((240, 140, 30), (36, 84, 160), None),
}


def job(name):
    hat, apron, sash = JOBS[name]
    s = Old()
    if hat:
        s.on(HEAD, "top", 0, 0, 7, 7, hat, 0.05, "cloth")
        for side in ("front", "back", "left", "right"):
            s.on(HEAD, side, 0, 0, 7, 0, hat, -0.06, "cloth")
        s.on(HEAD, "front", 0, 1, 7, 1, hat, -0.28)
    if apron:
        s.on(BODY, "front", 1, 2, 6, 10, apron, 0.0, "cloth")
        s.on(BODY, "front", 2, 0, 2, 1, apron, -0.15); s.on(BODY, "front", 5, 0, 5, 1, apron, -0.2)
        s.on(BODY, "front", 3, 7, 4, 8, apron, -0.22)
        s.on(BODY, "back", 0, 5, 7, 5, apron, -0.15)
        s.band(BODY, 5, 5, apron, -0.15, None, ("left", "right"))
    if sash:
        for i in range(8):
            for face_name in ("front", "back"):
                s.px(BODY, face_name, i, 1 + i, sash); s.px(BODY, face_name, i, 2 + i, tone(sash, -0.2))
    if name == "butcher":
        s.px(BODY, "front", 2, 5, (170, 40, 40)); s.px(BODY, "front", 5, 8, (150, 34, 36)); s.px(BODY, "front", 4, 4, (186, 60, 56))
    elif name == "librarian":
        for x in (1, 2, 5, 6):
            s.px(HEAD, "front", x, 5, (60, 50, 44))
        s.px(HEAD, "front", 3, 4, (60, 50, 44)); s.px(HEAD, "front", 4, 4, (60, 50, 44))
    elif name == "weaponsmith":
        s.on(HEAD, "front", 0, 3, 7, 3, (30, 28, 28), 0.0); s.on(HEAD, "front", 5, 4, 6, 4, (30, 28, 28), 0.0)
        for side in ("back", "left", "right"):
            s.on(HEAD, side, 0, 3, 7, 3, (30, 28, 28), -0.05)
    elif name == "fletcher":
        s.px(HEAD, "right", 6, 0, (230, 60, 50)); s.px(HEAD, "top", 0, 5, (230, 60, 50))
    elif name == "dealer":
        s.on(BODY, "front", 3, 0, 4, 6, (240, 240, 240), 0.0)
        s.on(BODY, "front", 3, 1, 4, 5, (180, 30, 40), 0.0, "cloth"); s.px(BODY, "front", 3, 6, (140, 22, 32)); s.px(BODY, "front", 4, 6, (240, 240, 240))
        s.on(BODY, "front", 0, 0, 2, 9, (30, 40, 78), 0.0, "cloth"); s.on(BODY, "front", 5, 0, 7, 9, (30, 40, 78), -0.05, "cloth")
        s.on(BODY, "back", 0, 0, 7, 9, (30, 40, 78), -0.04, "cloth")
        s.band(BODY, 0, 9, (30, 40, 78), -0.05, "cloth", ("left", "right"))
    return s.image()


def main():
    os.makedirs(os.path.join(OUT, "job"), exist_ok=True)
    for name, (female, age, skirt, p) in PEOPLE.items():
        person(name).save(os.path.join(OUT, name + ".png"))
        # Children are never undressed
        if age != "child":
            person(name, stripped=True).save(os.path.join(OUT, name + "_bare.png"))
    for i in range(len(PLAYER_TONES)):
        player(False, i).save(os.path.join(OUT, "player_man_%d.png" % i))
        player(True, i).save(os.path.join(OUT, "player_woman_%d.png" % i))
    for level in range(1, len(fa.HAIR_DENSITY[False])):
        hair_sheet(False, level).save(os.path.join(OUT, "hair_man_%d.png" % level))
    age_sheet(False).save(os.path.join(OUT, "age_man.png"))
    for name in JOBS:
        job(name).save(os.path.join(OUT, "job", name + ".png"))
    print("wrote %d citizens and %d trades" % (len(PEOPLE), len(JOBS)))


if __name__ == "__main__":
    main()
