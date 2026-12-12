"""Camera, tape, rope, lighter and Molotov of gen_looks.py, each drawn as the object it is. Every function returns (sheet, model, display)."""
import math

import weapon_art

from looks_core import (Model, Sheet, blend, brass, display, dot, flat, hemp, iron, leather, lerp, line, noise, paper, plastic, polished, put, rubber, satin,
                        steel, vnoise)
from looks_gear import flame_patch
from looks_text import scrawl, text, width

CHAR = (62, 64, 72)


# ---------------------------------------------------------------------------------------------------------------- camera

def matte(a, base=CHAR, seed=121):
    """Moulded plastic: a fine grain, a soft light along the top, a darker lower edge."""
    h, w = a.shape[:2]
    for y in range(h):
        t = y / max(1, h - 1)
        for x in range(w):
            put(a, x, y, base, (noise(x, y, seed) - 0.5) * 9 + 12 * (1 - t) - 8 * t + (vnoise(x, y, seed + 2, 5) - 0.5) * 6 + (10 if y == 0 else 0))


def cam_side(a):
    """The side of the camcorder: a row of vent slits, a silver trim line, a small model label and the tape-door seam."""
    matte(a, CHAR, 122)
    h, w = a.shape[:2]
    for k in range(5):
        for x in range(4, 14):
            put(a, x, 3 + k * 2, (16, 16, 20))
    for x in range(0, w):
        put(a, x, 15, (150, 154, 164), -10 + (noise(x, 15, 5) - 0.5) * 8)
    text(a, 17, 17, "VX8", (200, 204, 212))
    for y in range(3, 15):
        put(a, 24, y, (14, 14, 18))
        put(a, 25, y, CHAR, 14)


def cam_front(a):
    matte(a, CHAR, 123)
    h, w = a.shape[:2]
    for k in range(4):
        for x in range(3, 8):
            put(a, x, 3 + k * 2, (16, 16, 20))
    text(a, 14, 18, "REC", (190, 40, 40))


def lens_face(a, seed=124):
    """The front glass: black housing, a silver ring, coated glass going from violet to deep blue, two glints."""
    h, w = a.shape[:2]
    cx, cy = w / 2, h / 2
    for y in range(h):
        for x in range(w):
            r = math.hypot(x + 0.5 - cx, y + 0.5 - cy) / (w / 2)
            if r > 1.0:
                continue
            if r > 0.86:
                put(a, x, y, (22, 22, 26))
            elif r > 0.74:
                put(a, x, y, (170, 176, 188), (noise(x, y, seed) - 0.5) * 20 + 20 * (cx - x) / w)
            elif r > 0.66:
                put(a, x, y, (30, 32, 40))
            else:
                t = r / 0.66
                c = lerp((120, 70, 170), (14, 20, 64), min(1, t * 1.1))
                put(a, x, y, c, (noise(x, y, seed + 1) - 0.5) * 8)
    for (gx, gy, gr) in ((0.36, 0.34, 0.1), (0.62, 0.64, 0.05)):
        for y in range(h):
            for x in range(w):
                q = math.hypot(x + 0.5 - w * gx, y + 0.5 - h * gy)
                if q < gr * w:
                    blend(a, x, y, (255, 255, 255), 0.85 * (1 - q / (gr * w)))


def ridges(a, base=(34, 36, 40), seed=125):
    """A focus ring: fine vertical ridges that catch the light."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, base, (14 if x % 2 == 0 else -10) + (noise(x, y, seed) - 0.5) * 6 + (8 if y < 2 else 0))


def screen_panel(a, seed=126):
    """The flip-out screen: a black bezel and a bluish picture with a pale reflection across it and a record mark."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            inside = 1 < x < w - 2 and 1 < y < h - 2
            if not inside:
                put(a, x, y, (28, 30, 34), (noise(x, y, seed) - 0.5) * 6)
            else:
                t = y / h
                put(a, x, y, lerp((40, 78, 110), (14, 30, 50), t), (noise(x, y, seed + 1) - 0.5) * 10 + 22 * max(0.0, 1 - abs(x - y * 0.9 - w * 0.35) / 3))
    put(a, 3, 3, (230, 50, 50))
    put(a, 4, 3, (230, 50, 50))
    text(a, 7, 3, "REC", (210, 220, 235))


def foam(a, seed=127):
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, (30, 30, 32), (noise(x, y, seed) - 0.5) * 30 + (vnoise(x, y, seed + 2, 2) - 0.5) * 26)


def webbing_grip(a, seed=128):
    """A padded hand strap: dark cloth with a quilted band, a stitched edge and a strip of hook-and-loop."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, (34, 36, 42), (noise(x, y, seed) - 0.5) * 12 + (6 if (x + y) % 3 == 0 else -2) + (-14 if x in (0, w - 1) else 0))
    for y in range(2, h - 2):
        put(a, 2, y, (170, 168, 160)) if y % 3 != 2 else None
        put(a, w - 3, y, (170, 168, 160)) if y % 3 != 2 else None
    for y in range(h - 9, h - 3):
        for x in range(4, w - 4):
            put(a, x, y, (70, 72, 80), (noise(x, y, seed + 4) - 0.5) * 20)


def camera(on=True):
    sh = Sheet()
    sh.add("body", 32, 32, matte)
    sh.add("side", 32, 24, cam_side)
    sh.add("front", 24, 24, cam_front)
    sh.add("lensf", 16, 16, lens_face)
    sh.add("ring", 16, 12, ridges)
    sh.add("barrel", 16, 12, matte, (30, 32, 36), 129)
    sh.add("silver", 16, 12, steel, (176, 182, 192), 130)
    sh.add("screen", 16, 16, screen_panel)
    sh.add("foam", 16, 12, foam)
    sh.add("grip", 16, 24, webbing_grip)
    sh.add("eye", 12, 12, rubber, 131, (22, 22, 24))
    sh.add("batt", 24, 16, matte, (60, 62, 70), 132)
    sh.add("led", 4, 4, flat, (255, 40, 40) if on else (84, 20, 22), 0, 133)
    sh.add("btn", 8, 8, matte, (190, 40, 44), 134)
    sh.add("steel", 8, 8, steel, (176, 182, 192), 135)
    m = Model(sh)
    side = {"east": "side", "west": "side", "south": "front", "north": "body"}
    # the housing, notched at its edges
    m.box((4.2, 5.8, 3.0), (10.2, 9.8, 10.6), "body", side)
    m.box((4.8, 5.2, 3.0), (9.6, 10.4, 10.6), "body", side)
    m.box((4.2, 5.3, 3.0), (5.0, 6.1, 10.6), "body", side, rot=("z", 45, (4.6, 5.7, 3.0)))
    m.box((9.4, 5.3, 3.0), (10.2, 6.1, 10.6), "body", side, rot=("z", 45, (9.8, 5.7, 3.0)))
    # rear: battery pack and the viewfinder with its rubber eyecup
    m.box((4.4, 5.0, 0.8), (9.8, 8.6, 3.0), "batt", {"north": "batt", "east": "batt", "west": "batt"})
    m.box((6.0, 6.0, 0.6), (8.2, 6.7, 0.9), "steel")
    m.box((4.5, 8.7, 1.2), (6.5, 10.9, 4.2), "body", {"north": "body", "east": "side", "west": "side"})
    m.box((4.3, 8.5, 0.5), (6.7, 11.1, 1.3), "eye")
    # lens barrel: a mount, the focus ring, the barrel and the glass in front
    m.octa_z(7.2, 7.8, 2.35, 10.6, 11.4, "barrel", {"south": "barrel", "north": "barrel"})
    m.octa_z(7.2, 7.8, 2.55, 11.4, 12.4, "ring", {"south": "ring", "north": "ring"})
    m.octa_z(7.2, 7.8, 2.2, 12.4, 13.6, "barrel", {"south": "barrel", "north": "barrel"})
    m.octa_z(7.2, 7.8, 2.45, 13.6, 14.0, "silver", {"south": "silver", "north": "silver"})
    m.box((5.5, 6.1, 14.0), (8.9, 9.5, 14.2), "lensf", {"south": "=lensf", "north": "=lensf", "east": "silver", "west": "silver", "up": "silver", "down": "silver"})
    # record light and a couple of buttons beside the lens
    m.box((9.2, 9.0, 10.6), (9.9, 9.7, 10.75), "led")
    m.box((4.5, 9.0, 10.6), (5.2, 9.7, 10.75), "steel")
    # the microphone on top, in its foam, on two arms
    m.box((5.4, 10.4, 5.0), (9.0, 11.9, 10.2), "foam", {"south": "foam", "north": "foam", "east": "foam", "west": "foam", "up": "foam", "down": "foam"})
    m.box((5.8, 10.3, 5.4), (6.2, 10.6, 9.8), "steel")
    m.box((8.2, 10.3, 5.4), (8.6, 10.6, 9.8), "steel")
    # controls along the top
    for i, x in enumerate((5.0, 6.2, 7.4)):
        m.box((x, 10.4, 3.2), (x + 0.8, 10.7, 4.2), "btn" if i == 0 else "steel")
    # the screen, swung out on the left side
    m.box((2.9, 5.9, 3.6), (4.2, 9.6, 9.6), "body", {"east": "body", "west": "screen", "south": "body", "north": "body", "up": "body", "down": "body"})
    m.box((3.3, 5.5, 3.2), (4.3, 6.2, 3.8), "steel")
    # hand strap on the right
    m.box((10.2, 5.7, 3.8), (11.0, 9.9, 10.0), "grip", {"east": "grip", "west": "grip", "south": "body", "north": "body", "up": "body", "down": "body"})
    m.box((10.9, 5.9, 3.8), (11.5, 9.7, 5.0), "grip", {"east": "grip", "west": "grip"})
    m.box((10.9, 5.9, 8.8), (11.5, 9.7, 10.0), "grip", {"east": "grip", "west": "grip"})
    m.box((10.0, 5.0, 7.0), (11.2, 5.6, 8.0), "steel")
    # tripod socket and the base plate
    m.box((6.2, 4.9, 6.0), (8.2, 5.2, 8.0), "steel")
    return sh, m, display(gui=(18, -32, 0))


# ---------------------------------------------------------------------------------------------------------------- tape

def cassette_top(a, seed=141):
    """The face of the cassette: black plastic with a moulded rim, a smoked window with two reels and the tape between them, a label stuck on the lower right with a scrawl on it."""
    h, w = a.shape[:2]
    matte(a, (24, 24, 28), seed)
    # moulded rim
    for x in range(w):
        for yy in (0, 1, h - 2, h - 1):
            put(a, x, yy, (24, 24, 28), 12 if yy < 2 else -8)
    # window
    wx0, wx1, wy0, wy1 = 12, 36, 5, 17
    for y in range(wy0, wy1):
        for x in range(wx0, wx1):
            put(a, x, y, (30, 34, 40), (noise(x, y, seed + 1) - 0.5) * 8)
    for y in range(wy0 - 1, wy1 + 1):
        put(a, wx0 - 1, y, (10, 10, 12))
        put(a, wx1, y, (10, 10, 12))
    for x in range(wx0 - 1, wx1 + 1):
        put(a, x, wy0 - 1, (10, 10, 12))
        put(a, x, wy1, (10, 10, 12))
    for rcx in (wx0 + 6, wx1 - 6):
        for y in range(h):
            for x in range(w):
                d = math.hypot(x + 0.5 - rcx, y + 0.5 - 11)
                if d < 5.2:
                    put(a, x, y, (92, 56, 38), (noise(x, y, seed + 2) - 0.5) * 14 + (10 if d > 4.2 else 0))
                if d < 2.4:
                    put(a, x, y, (210, 214, 222), (noise(x, y, seed + 3) - 0.5) * 10)
                if d < 1.0:
                    put(a, x, y, (30, 30, 34))
    for x in range(wx0 + 8, wx1 - 8):
        put(a, x, 15, (92, 56, 38))
    # label
    lx0, ly0, lx1, ly1 = 3, 22, 45, 40
    for y in range(ly0, ly1):
        for x in range(lx0, lx1):
            put(a, x, y, (236, 230, 212), (noise(x, y, seed + 4) - 0.5) * 8 + (vnoise(x, y, seed + 5, 6) - 0.5) * 12)
    for x in range(lx0, lx1):
        put(a, x, ly0 + 3, (190, 50, 50))
        put(a, x, ly0 + 4, (190, 50, 50))
    text(a, lx0 + 2, ly0 + 7, "VHS", (30, 30, 80), 1)
    scrawl(a, lx0 + 3, lx1 - 3, ly0 + 13, (34, 34, 90), seed + 6, 3)
    scrawl(a, lx0 + 3, lx1 - 14, ly0 + 17, (34, 34, 90), seed + 7, 3)


def cassette_edge(a, seed=142):
    matte(a, (22, 22, 26), seed)
    h, w = a.shape[:2]
    for x in range(0, w, 6):
        put(a, x, h // 2, (10, 10, 12))


def spine_label(a, seed=143):
    """The label on the spine of the cassette: paper with a coloured band and a few words in biro."""
    h, w = a.shape[:2]
    paper(a, (238, 232, 214), seed)
    for x in range(w):
        for y in range(2):
            put(a, x, y, (190, 50, 50))
    scrawl(a, 2, w - 2, h - 3, (30, 30, 90), seed + 1, 3)


def sleeve_art(a, seed=144):
    """The card sleeve: a worn off-white board with a title in marker, a rough drawing of a camera eye, a coloured stripe and a stain."""
    h, w = a.shape[:2]
    paper(a, (222, 212, 186), seed, aged=0.6)
    for y in range(h):
        for x in range(w):
            if y < 6:
                put(a, x, y, (176, 42, 46), (noise(x, y, seed + 1) - 0.5) * 10)
    text(a, 4, 8, "HOME VIDEO", (28, 28, 40), 2)
    scrawl(a, 5, w - 8, 28, (40, 40, 90), seed + 2, 4)
    scrawl(a, 5, w - 20, 36, (40, 40, 90), seed + 3, 4)
    cx, cy = w * 0.62, h * 0.72
    for y in range(h):
        for x in range(w):
            r = math.hypot((x - cx) / 1.5, y - cy)
            if 6.0 < r < 7.2 or r < 2.4:
                put(a, x, y, (30, 30, 36))
    for y in range(h):
        for x in range(w):
            q = math.hypot(x - 8, y - (h - 8))
            if 4.0 < q < 5.2:
                put(a, x, y, (110, 80, 50), 0, 180)


def sleeve_edge(a, seed=145):
    paper(a, (200, 190, 164), seed, aged=0.6)


def tape():
    sh = Sheet()
    sh.add("top", 48, 40, cassette_top)
    sh.add("edge", 48, 8, cassette_edge)
    sh.add("spine", 8, 32, lambda a: spine_label(a))
    sh.add("sleeve", 44, 40, sleeve_art)
    sh.add("sleeve_e", 44, 8, sleeve_edge)
    sh.add("back", 48, 40, matte, (22, 22, 26), 146)
    sh.add("steel", 8, 8, steel, (176, 182, 192), 147)
    sh.add("tab", 8, 4, flat, (190, 50, 50), 0, 148)
    m = Model(sh)
    # the sleeve behind: two cards and a spine, open at the top right so that the tape has been drawn out
    m.box((0.4, 4.6, 6.2), (10.8, 14.2, 6.5), "sleeve_e", {"north": "sleeve_e", "south": "sleeve_e"})
    m.box((0.4, 4.6, 7.0), (10.8, 14.2, 7.3), "sleeve", {"south": "=sleeve", "north": "sleeve_e"})
    m.box((0.4, 4.6, 6.2), (0.7, 14.2, 7.3), "sleeve_e")
    m.box((0.4, 4.6, 6.2), (10.8, 4.9, 7.3), "sleeve_e")
    m.box((10.5, 4.6, 6.2), (10.8, 14.2, 7.3), "sleeve_e")
    # the cassette in front: shell, face with its window and label, top lip, spine with its label, the write-protect tab, the screws
    m.box((3.8, 2.6, 7.6), (15.4, 9.0, 9.4), "edge", {"south": "=top", "north": "back"})
    m.box((3.8, 8.9, 7.6), (15.4, 9.2, 9.4), "edge")
    m.box((3.8, 2.4, 7.6), (15.4, 2.7, 9.4), "edge")
    m.box((15.4, 2.6, 7.7), (15.75, 9.0, 9.3), "spine", {"east": "=spine", "west": "spine", "north": "edge", "south": "edge", "up": "edge", "down": "edge"})
    m.box((3.5, 2.8, 7.7), (3.8, 8.8, 9.3), "edge")
    for sx, sy in ((4.3, 8.3), (14.5, 8.3), (4.3, 3.3), (14.5, 3.3)):
        m.box((sx - 0.25, sy - 0.25, 9.4), (sx + 0.25, sy + 0.25, 9.55), "steel")
    m.box((13.0, 8.9, 7.9), (14.2, 9.25, 9.1), "tab")
    m.box((5.0, 8.95, 9.35), (6.0, 9.15, 9.55), "steel")
    m.box((3.8, 5.6, 9.4), (4.1, 6.6, 9.6), "steel")
    m.box((0.4, 11.9, 7.3), (10.8, 14.2, 7.4), "sleeve_e", {"south": "sleeve_e"})
    m.box((9.4, 4.6, 7.3), (10.8, 6.0, 7.5), "sleeve_e", rot=("z", 45, (10.1, 5.3, 7.4)))
    m.box((1.2, 5.4, 7.3), (3.4, 6.2, 7.45), "tab")
    return sh, m, display(gui=(14, -26, 0))


# ---------------------------------------------------------------------------------------------------------------- rope

def rope():
    sh = Sheet()
    sh.add("hemp", 40, 12, hemp_twist, (190, 154, 100), 151)
    sh.add("hemp_d", 40, 12, hemp_twist, (160, 126, 80), 152)
    sh.add("whip", 24, 8, hemp, (96, 76, 52), 153)
    sh.add("fray", 16, 12, hemp_twist, (220, 190, 138), 154)
    m = Model(sh)
    t = 1.3
    for i, r in enumerate((1.9, 3.2, 4.5, 5.8)):
        m.loop((8, 1.5, 8), r, t, t, "hemp" if i % 2 == 0 else "hemp_d", "y")
    for i, r in enumerate((2.55, 3.85, 5.15)):
        m.loop((8, 2.7, 8), r, t, t, "hemp_d" if i % 2 == 0 else "hemp", "y")
    for i, r in enumerate((3.2, 4.5)):
        m.loop((8, 3.9, 8), r, t, t, "hemp" if i % 2 == 0 else "hemp_d", "y")
    # whipping round the coil, and the loose end hanging from it with its fraying tip
    m.box((7.0, 0.8, 12.9), (9.0, 4.6, 14.4), "whip", {"up": "whip", "south": "whip", "north": "whip", "east": "whip", "west": "whip", "down": "whip"})
    m.box((10.2, 0.8, 13.4), (12.0, 2.1, 15.2), "hemp", rot=("y", 22.5, (11.1, 1.45, 14.3)))
    m.box((11.6, 0.8, 14.6), (13.2, 2.1, 16.0), "hemp_d", rot=("y", 45, (12.4, 1.45, 15.3)))
    m.box((13.0, 0.8, 15.2), (14.4, 1.9, 16.1), "fray", rot=("y", 45, (13.7, 1.35, 15.6)))
    return sh, m, display(gui=(34, -24, 0))


def hemp_twist(a, base=(190, 154, 100), seed=151):
    """A laid rope seen on its side: three strands twisting round, each with a bright back and a dark groove between it and the next."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            ph = ((x * 0.8 + y * 1.4) % 8.0) / 8.0
            d = 34 * math.sin(ph * math.pi) - 18 + (vnoise(x, y, seed, 3) - 0.5) * 14
            if ph < 0.08 or ph > 0.94:
                d -= 40
            if noise(x, y, seed + 3) > 0.95:
                d += 24
            put(a, x, y, base, d + (noise(x, y, seed) - 0.5) * 8)


# ---------------------------------------------------------------------------------------------------------------- lighter

def case_steel(a, seed=161, base=(176, 182, 190)):
    """Brushed steel gone dull with use: long streaks, a few deep scratches, a darker patch where a thumb rests."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, base, (noise(0, y, seed) - 0.5) * 22 + (noise(x, y, seed + 1) - 0.5) * 8 - 12 * (vnoise(x, y, seed + 2, 12) - 0.3))
    for k in range(5):
        x0 = int(noise(k, 3, seed + 4) * w)
        y0 = int(noise(k, 4, seed + 4) * h)
        line(a, x0, y0, x0 + 3 + k, y0 + 1, base, 38 if k % 2 else -34)


def case_front(a, seed=162):
    case_steel(a, seed=seed)
    h, w = a.shape[:2]
    text(a, 6, 8, "J.D.", (44, 48, 58), 2)
    text(a, 6, 7, "J.D.", (230, 234, 242), 2)
    for x in range(4, w - 4):
        put(a, x, 4, (70, 74, 84))
        put(a, x, h - 6, (70, 74, 84))


def chimney(a):
    polished(a, 163)
    h, w = a.shape[:2]
    for y in range(3, h - 2, 3):
        for x in range(2, w - 2, 3):
            put(a, x, y, (16, 16, 20))
            put(a, x + 1, y, (60, 64, 72))


def knurl(a):
    steel(a, (150, 156, 166), 164)
    h, w = a.shape[:2]
    for x in range(0, w, 2):
        for y in range(h):
            put(a, x, y, (70, 76, 86))


def lighter(flame=None):
    sh = Sheet()
    sh.add("case", 24, 40, case_steel)
    sh.add("front", 24, 40, case_front)
    sh.add("lid", 24, 20, case_steel, 165, (162, 168, 178))
    sh.add("chim", 24, 16, chimney)
    sh.add("wheel", 8, 8, knurl)
    sh.add("wick", 4, 8, paper, (236, 226, 200), 166)
    sh.add("brass", 16, 8, brass, 167)
    sh.add("dark", 8, 8, iron, (40, 42, 48), 168)
    sh.add("steel", 8, 8, steel, (176, 182, 192), 169)
    sh.add("flame", 12, 20, flame_patch, 1 if flame else 0) if flame is not None else None
    m = Model(sh)
    S = {"south": "=front", "north": "case", "east": "case", "west": "case", "up": "brass", "down": "brass"}
    m.box((5.2, 1.1, 6.6), (10.8, 9.4, 9.4), "case", S)
    m.box((5.6, 1.1, 6.2), (10.4, 9.4, 9.8), "case", {"south": "case", "north": "case", "east": "case", "west": "case"})
    m.box((5.0, 0.5, 6.4), (11.0, 1.3, 9.6), "brass", {"south": "brass", "north": "brass", "east": "brass", "west": "brass", "up": "brass", "down": "brass"})
    m.box((5.3, 9.3, 6.7), (10.7, 9.7, 9.3), "brass")
    # the insert: a chimney pierced with holes, a flint wheel in a frame, a wick, and the hinge barrel at the back
    m.box((5.7, 9.6, 6.9), (10.3, 12.7, 9.1), "chim", {"south": "=chim", "north": "=chim", "east": "chim", "west": "chim", "up": "brass"})
    m.box((10.0, 9.8, 7.0), (11.3, 11.4, 9.0), "wheel", {"east": "wheel", "up": "wheel", "down": "wheel", "south": "wheel", "north": "wheel", "west": "wheel"})
    m.box((9.4, 9.6, 7.3), (10.0, 11.0, 8.7), "dark")
    m.box((7.5, 9.6, 7.5), (8.5, 11.2, 8.5), "wick")
    m.octa(8, 6.4, 0.45, 8.0, 12.2, "brass")
    # the lid, thrown back on its hinge
    m.box((5.4, 9.5, 6.0), (10.6, 12.9, 6.8), "lid", {"north": "lid", "south": "lid", "east": "lid", "west": "lid", "up": "lid", "down": "lid"}, rot=("x", -22.5, (8, 9.6, 6.4)))
    m.box((5.3, 9.5, 5.9), (5.7, 12.9, 6.9), "brass", rot=("x", -22.5, (8, 9.6, 6.4)))
    m.box((10.3, 9.5, 5.9), (10.7, 12.9, 6.9), "brass", rot=("x", -22.5, (8, 9.6, 6.4)))
    m.box((5.5, 12.6, 5.9), (10.5, 12.95, 6.9), "brass", rot=("x", -22.5, (8, 9.6, 6.4)))
    m.box((5.5, 9.7, 6.9), (10.5, 10.0, 9.1), "brass")
    m.box((5.9, 12.4, 7.1), (10.1, 12.75, 8.9), "brass")
    m.box((9.2, 9.7, 6.9), (9.6, 11.6, 7.3), "steel")
    if flame is not None:
        lean = (-0.4, 0.4)[flame]
        m.box((7.0 + lean, 12.6, 7.94), (9.0 + lean, 16.0, 8.06), "flame", {"north": "=flame", "south": "=flame"})
        m.box((7.94 + lean, 12.6, 7.0), (8.06 + lean, 16.0, 9.0), "flame", {"east": "=flame", "west": "=flame"})
    return sh, m, display(gui=(15, -30, 0))


# ---------------------------------------------------------------------------------------------------------------- Molotov

def bottle_glass(a, seed=171, fuel=0.62, label=False):
    """A glass bottle seen from the side: green glass, amber fuel in the lower part with its surface line and bubbles, bright streaks."""
    h, w = a.shape[:2]
    for y in range(h):
        t = y / max(1, h - 1)
        for x in range(w):
            u = x / max(1, w - 1)
            glass = lerp((42, 96, 68), (30, 70, 52), u)
            c = glass
            if t > 1 - fuel:
                c = lerp((214, 134, 34), (150, 84, 20), u * 0.9 + (t - (1 - fuel)) * 0.3)
            d = (noise(x, y, seed) - 0.5) * 8 + 34 * math.exp(-((u - 0.22) / 0.07) ** 2) - 18 * max(0.0, u - 0.8)
            if abs(t - (1 - fuel)) < 0.025:
                d += 40
            put(a, x, y, c, d)
    for k in range(5):
        put(a, int(noise(k, 1, seed + 3) * (w - 4)) + 2, int((1 - fuel * noise(k, 2, seed + 3)) * h) - 1, (250, 214, 150))


def bottle_label(a, seed=172):
    paper(a, (232, 222, 190), seed, aged=0.8)
    h, w = a.shape[:2]
    text(a, 2, 3, "PETROL", (170, 30, 30), 1)
    for x in range(2, w - 2):
        put(a, x, 10, (170, 30, 30))
    scrawl(a, 3, w - 3, 16, (36, 36, 60), seed + 1, 3)


def rag(a, seed=173, burnt=False):
    """A strip of old shirt: faded check, stained, frayed, scorched when it burns."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            chk = 12 if (x // 2 + y // 2) % 2 == 0 else -6
            c = (214, 206, 180)
            if burnt:
                c = lerp(c, (40, 30, 22), min(1.0, 0.25 + y / h * 0.9))
            put(a, x, y, c, chk + (noise(x, y, seed) - 0.5) * 14 + (vnoise(x, y, seed + 1, 4) - 0.5) * 24)


def molotov(flame=None):
    sh = Sheet()
    sh.add("glass", 16, 40, bottle_glass)
    sh.add("neckg", 16, 16, bottle_glass, 173, 0.0)
    sh.add("rag", 16, 16, rag, 174, flame is not None)
    sh.add("label", 28, 24, bottle_label)
    sh.add("twine", 16, 4, hemp, (150, 120, 80), 175)
    sh.add("base", 16, 8, bottle_glass, 176, 1.0)
    sh.add("flame", 16, 24, flame_patch, 1 if flame else 0)
    m = Model(sh)
    for name in ("glass", "neckg", "base"):
        x, y, w, h = sh.slots[name]
        weapon_art.finish(sh.img[y:y + h, x:x + w], name)
    x, y, w, h = sh.slots["label"]
    label = sh.img[y:y + h, x:x + w, :3]
    label[[0, 1, -2, -1]] = (123, 32, 28)
    label[11:13, 2:-2] = (210, 147, 54)
    g = {"south": "glass", "north": "glass", "east": "glass", "west": "glass", "up": "neckg", "down": "base"}
    m.octa(8, 8, 2.9, 0.9, 7.6, "glass", g)
    m.octa(8, 8, 2.9, 0.5, 0.9, "base", {"south": "base", "north": "base", "east": "base", "west": "base", "up": "base", "down": "base"})
    m.octa(8, 8, 2.45, 7.6, 8.8, "neckg", {"south": "neckg", "north": "neckg", "east": "neckg", "west": "neckg", "up": "neckg", "down": "neckg"})
    m.octa(8, 8, 1.6, 8.8, 9.9, "neckg", {"south": "neckg", "north": "neckg", "east": "neckg", "west": "neckg", "up": "neckg", "down": "neckg"})
    m.octa(8, 8, 1.05, 9.9, 13.0, "neckg", {"south": "neckg", "north": "neckg", "east": "neckg", "west": "neckg", "up": "neckg", "down": "neckg"})
    m.octa(8, 8, 1.3, 13.0, 13.9, "neckg", {"south": "neckg", "north": "neckg", "east": "neckg", "west": "neckg", "up": "neckg", "down": "neckg"})
    m.box((4.7, 2.2, 10.85), (11.3, 6.6, 11.0), "label", {"south": "=label", "north": "label", "up": "label", "down": "label", "east": "label", "west": "label"})
    m.box((6.8, 12.7, 6.8), (9.2, 13.1, 9.2), "twine")
    m.box((6.8, 11.1, 6.8), (9.2, 11.5, 9.2), "twine")
    # the rag stuffed into the neck, bunched at the mouth, with a tail hanging down the side
    m.box((7.0, 13.5, 7.0), (9.0, 15.4, 9.0), "rag", {"up": "rag", "south": "rag", "north": "rag", "east": "rag", "west": "rag"})
    m.box((6.6, 13.9, 6.6), (9.4, 14.5, 9.4), "rag")
    m.box((9.2, 9.6, 7.3), (9.9, 14.0, 8.7), "rag", rot=("z", -22.5, (9.4, 14.0, 8.0)))
    if flame is not None:
        lean = (-0.5, 0.5)[flame]
        fl = {"north": "=flame", "south": "=flame"}
        m.box((6.6 + lean, 15.0, 7.94), (9.4 + lean, 19.0, 8.06), "flame", fl)
        m.box((7.94 + lean, 15.0, 6.6), (8.06 + lean, 19.0, 9.4), "flame", {"east": "=flame", "west": "=flame"})
    return sh, m, None
