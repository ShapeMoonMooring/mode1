"""Block art of the Vanilla Unicorn: the PA speaker, the dance pole, the velvet rope, the stage curtain and the
stage lights. Each gives its textures (written to textures/block) and its model elements; gen_village_blocks.py
writes the models, blockstates, items, loot and recipes.

Models are drawn facing north. Round things are built from octagonal prisms (two crossed boxes and four boxes turned
45 degrees), and every layer of such a prism takes one flat patch of colour, so that where the parts overlap they agree
and nothing flickers. Faces whose texture must line up across parts take their uv from their position in the block.

Needs Pillow:  python3 tools/club_art.py   (writes nothing; gen_village_blocks.py is the entry point)
"""
import math
import os
import random

import numpy as np
from PIL import Image

from pixelart import mix

ASSETS = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "golfgti")
SIDES = ("north", "south", "east", "west")
NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


# ---------------------------------------------------------------- element helpers

def rot_matrix(axis, deg):
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    return {"x": np.array([[1, 0, 0], [0, c, -s], [0, s, c]]), "y": np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]]),
            "z": np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])}[axis]


def rnd(v):
    return round(float(v), 4)


def box(frm, to, faces, rot=None, shade=True):
    """faces: {side: uv [u0, v0, u1, v1] in 0..16 sheet units}; side textures are always #all."""
    e = {"from": [rnd(v) for v in frm], "to": [rnd(v) for v in to],
         "faces": {s: ({"uv": [rnd(v) for v in uv[0]], "texture": "#" + uv[1]} if isinstance(uv, tuple) else {"uv": [rnd(v) for v in uv], "texture": "#all"}) for s, uv in faces.items()}}
    if rot:
        axis, angle, origin = rot
        e["rotation"] = {"origin": [rnd(v) for v in origin], "axis": axis, "angle": angle}
    if not shade:
        e["shade"] = False
    return e


def default_uv(face, a, b):
    x0, y0, z0 = a
    x1, y1, z1 = b
    return {"north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0],
            "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0], "west": [z0, 16 - y1, z1, 16 - y0],
            "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0]}[face]


def tile_uv(face, a, b, origin, texels):
    """uv by the position of the face in the block, into a 16-pixel tile whose corner is `origin` (pixels) of a
    sheet `texels` wide, so coplanar faces of different boxes read the same pixels."""
    k = 16.0 / texels
    u = default_uv(face, a, b)
    ox, oy = origin
    return [ox * k + u[0] * k, oy * k + u[1] * k, ox * k + u[2] * k, oy * k + u[3] * k]


def patch(x, y, w, h, texels):
    k = 16.0 / texels
    return [x * k, y * k, (x + w) * k, (y + h) * k]


def tiled_box(frm, to, origin, texels, skip=()):
    faces = {f: tile_uv(f, frm, to, origin, texels) for f in NORMALS if f not in skip}
    return box(frm, to, faces)


def octagon(axis, c1, c2, w, lo, hi, cap_lo, cap_hi, side):
    """An octagonal prism along `axis` (y or z), flat to flat `w`, from `lo` to `hi` along it. (c1, c2) is the centre
    in the plane across (x, z for y; x, y for z). cap_lo/cap_hi/side are uv patches; cap_lo is the face towards the
    lower end (down or north)."""
    a = w / (1 + math.sqrt(2))
    # the notch of the cross is (w - a) / 2 on a side; the turned boards are as thick as its height over the diagonal
    t = ((w - a) / 2) / math.sqrt(2)

    def at(p, q, n):
        return (p, n, q) if axis == "y" else (p, q, n)

    cap = ("down", "up") if axis == "y" else ("north", "south")
    ends = {"a+": "east", "a-": "west"}
    ends.update({"b+": "south", "b-": "north"} if axis == "y" else {"b+": "up", "b-": "down"})
    out = []
    caps = {cap[0]: cap_lo, cap[1]: cap_hi}
    sd = side if callable(side) else (lambda v: side)
    # the cross
    out.append(box(at(c1 - w / 2, c2 - a / 2, lo), at(c1 + w / 2, c2 + a / 2, hi),
                   dict(caps, **{ends["a+"]: sd((1, 0)), ends["a-"]: sd((-1, 0))})))
    out.append(box(at(c1 - a / 2, c2 - w / 2, lo), at(c1 + a / 2, c2 + w / 2, hi),
                   dict(caps, **{ends["b+"]: sd((0, 1)), ends["b-"]: sd((0, -1))})))
    # the four boards over the corners, each turned so that one broad face looks straight outward
    rot_axis = "y" if axis == "y" else "z"
    mid = (w + a) / (2 * math.sqrt(2))              # distance of the diagonal faces from the centre
    for sa in (1, -1):
        for sb in (1, -1):
            out_dir = np.array((sa, sb), float) / math.sqrt(2)
            centre = (c1 + (mid - t / 2) * out_dir[0], c2 + (mid - t / 2) * out_dir[1])
            for face_name in ("east", "west", "south", "north") if axis == "y" else ("east", "west", "up", "down"):
                done = False
                for angle in (45, -45):
                    n = rot_matrix(rot_axis, angle) @ np.array(NORMALS[face_name], float)
                    plane = (n[0], n[2]) if axis == "y" else (n[0], n[1])
                    if abs(plane[0] - out_dir[0]) < 1e-6 and abs(plane[1] - out_dir[1]) < 1e-6:
                        radial_is_a = face_name in ("east", "west")
                        da, db = (t, a) if radial_is_a else (a, t)
                        frm = at(centre[0] - da / 2, centre[1] - db / 2, lo)
                        to = at(centre[0] + da / 2, centre[1] + db / 2, hi)
                        origin = at(centre[0], centre[1], (lo + hi) / 2)
                        out.append(box(frm, to, dict(caps, **{face_name: sd((sa, sb))}), rot=(rot_axis, angle, origin)))
                        done = True
                        break
                if done:
                    break
    return out


def savepng(img, *path):
    p = os.path.join(ASSETS, "textures", *path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p)


def put(img, x, y, c):
    img.putpixel((x, y), tuple(c[:3]) + (255,))


def fill(img, x0, y0, x1, y1, c):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            put(img, x, y, c)


def lit(c, f):
    return tuple(max(0, min(255, int(v + f))) for v in c[:3])


# ---------------------------------------------------------------- the speaker

SHEET = 32
# palette cells (4x4 texels each) in the lower right quarter of the sheet
CELLS = {"surround": (0, 0), "cone_outer": (1, 0), "cone_mid": (2, 0), "cone_inner": (3, 0),
         "cap": (0, 1), "cap_hi": (1, 1), "flange": (2, 1), "mouth": (3, 1),
         "throat": (0, 2), "led": (1, 2), "pocket": (2, 2), "handle": (3, 2), "rail": (0, 3), "driver": (1, 3)}


def cell(name):
    i, j = CELLS[name]
    return patch(16 + i * 4 + 1, 16 + j * 4 + 1, 2, 2, SHEET)


# how far the cone is thrown towards the listener, per frame of the beat: rest, hit, and two stages of decay
PUMP = (0.0, 1.0, 0.62, 0.3)
REST = {"surround": (44, 42, 50), "cone_outer": (92, 94, 108), "cone_mid": (66, 68, 80), "cone_inner": (46, 48, 58),
        "cap": (30, 30, 38), "cap_hi": (122, 126, 140), "flange": (148, 150, 160), "mouth": (62, 64, 76),
        "throat": (22, 22, 30), "pocket": (10, 9, 12), "handle": (122, 124, 134), "rail": (72, 74, 84), "driver": (40, 38, 52)}
HIT = {"cone_outer": (176, 182, 208), "cone_mid": (130, 136, 164), "cone_inner": (92, 98, 128), "cap_hi": (244, 246, 255),
       "mouth": (120, 130, 170), "throat": (64, 72, 110), "driver": (150, 100, 220), "surround": (66, 62, 78)}


def speaker_palette(pump, led):
    pal = dict(REST)
    for k, c in HIT.items():
        pal[k] = mix(REST[k], c, pump)
    pal["led"] = led
    return pal


def tolex_tile(seed=3):
    rnd_ = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            put(img, x, y, lit((27, 25, 32), rnd_.choice((-4, -2, 0, 0, 2, 4))))
    for _ in range(26):                                   # leather pebbles, wrapped so the tile repeats
        x, y = rnd_.randrange(16), rnd_.randrange(16)
        put(img, x, y, (38, 36, 44))
        put(img, (x + 1) % 16, y, (20, 18, 24))
    return img


def steel_tile():
    img = Image.new("RGBA", (16, 16))
    rnd_ = random.Random(8)
    for y in range(16):
        base = 138 + (6 if y % 3 == 0 else -2)             # brushed along x
        for x in range(16):
            put(img, x, y, (base + rnd_.randint(-5, 5), base + 2 + rnd_.randint(-5, 5), base + 12 + rnd_.randint(-5, 5)))
    for i in range(16):                                   # bevels on the tile's edge: light above and left, dark below and right
        put(img, i, 0, (206, 210, 222)); put(img, 0, i, (188, 192, 204))
        put(img, i, 15, (66, 68, 80)); put(img, 15, i, (78, 80, 92))
    return img


def gunmetal_tile():
    img = Image.new("RGBA", (16, 16))
    rnd_ = random.Random(9)
    for y in range(16):
        base = 52 + (5 if y % 3 == 0 else 0)
        for x in range(16):
            put(img, x, y, (base + rnd_.randint(-3, 3), base + 2 + rnd_.randint(-3, 3), base + 14 + rnd_.randint(-3, 3)))
    for i in range(16):
        put(img, i, 0, (122, 126, 146)); put(img, 0, i, (100, 104, 124))
        put(img, i, 15, (24, 24, 34)); put(img, 15, i, (30, 30, 42))
    return img


def grille_tile():
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            hole = (x + (y % 2)) % 2 == 0 and y % 2 == 0
            c = (36, 34, 44) if hole else (16, 15, 20)
            if (x + y) % 4 == 1 and not hole:
                c = (22, 21, 28)
            put(img, x, y, c)
    return img


def speaker_sheet(pump, led):
    img = Image.new("RGBA", (SHEET, SHEET))
    img.paste(grille_tile(), (0, 0))
    img.paste(tolex_tile(), (16, 0))
    img.paste(steel_tile(), (0, 16))
    pal = speaker_palette(pump, led)
    for name, (i, j) in CELLS.items():
        if name == "led":
            c = led
        else:
            c = pal[name]
        fill(img, 16 + i * 4, 16 + j * 4, 16 + i * 4 + 3, 16 + j * 4 + 3, c)
    return img


LED_ON = ((255, 84, 178), (255, 214, 240), (255, 130, 204), (255, 96, 186))
LED_OFF = (74, 30, 56)


def speaker_textures():
    on = [speaker_sheet(PUMP[i], LED_ON[i]) for i in range(4)]
    strip = Image.new("RGBA", (SHEET, SHEET * 4))
    for i, im in enumerate(on):
        strip.paste(im, (0, i * SHEET))
    savepng(strip, "block", "club_speaker.png")
    savepng(speaker_sheet(0.0, LED_OFF), "block", "club_speaker_off.png")
    # two beats of the 96 BPM tune: 12.5 ticks each, so 12 and 13 ticks
    frames = [{"index": 1, "time": 2}, {"index": 2, "time": 3}, {"index": 3, "time": 3}, {"index": 0, "time": 4},
              {"index": 1, "time": 2}, {"index": 2, "time": 3}, {"index": 3, "time": 3}, {"index": 0, "time": 5}]
    return {"animation": {"frametime": 1, "frames": frames}}


def speaker_elements():
    S = SHEET
    steel = (0, 16)
    tolex = (16, 0)
    E = []

    def tb(frm, to, origin, skip=()):
        E.append(tiled_box(frm, to, origin, S, skip))

    # the cabinet: a core, two walls with a carrying pocket in each, steel rails round the baffle and caps on the corners
    tb((2.5, 0.5, 2.5), (13.5, 15.5, 15.5), tolex, skip=("east", "west", "north"))
    E.append(box((2.5, 0.5, 2.5), (13.5, 15.5, 15.5), {"north": patch(0.5, 0.5, 15, 15, S)}))
    for side in (0, 1):
        x0, x1 = (0.5, 2.5) if side == 0 else (13.5, 15.5)
        out_face, in_face = ("west", "east") if side == 0 else ("east", "west")
        # core side face seen through the pocket
        E.append(box((2.5, 8, 5), (13.5, 12, 11), {out_face: cell("pocket")}))
        parts = (((x0, 0.5, 2.5), (x1, 8, 15.5)), ((x0, 12, 2.5), (x1, 15.5, 15.5)),
                 ((x0, 8, 2.5), (x1, 12, 5)), ((x0, 8, 11), (x1, 12, 15.5)))
        for frm, to in parts:
            faces = {f: tile_uv(f, frm, to, tolex, S) for f in ("up", "down", "north", "south", out_face)}
            for f in ("up", "down", "north", "south"):
                # faces that look into the pocket are dark
                if (f == "down" and frm[1] == 12) or (f == "up" and to[1] == 8) or (f == "south" and to[2] == 5) or (f == "north" and frm[2] == 11):
                    faces[f] = cell("pocket")
            E.append(box(frm, to, faces))
        # the grip: a bar held off the back of the pocket by two posts
        hx0, hx1 = (1.05, 1.9) if side == 0 else (14.1, 14.95)
        px0, px1 = (1.9, 2.5) if side == 0 else (13.5, 14.1)
        grip = {f: cell("handle") for f in NORMALS}
        E.append(box((hx0, 9.2, 5.6), (hx1, 10.8, 10.4), grip))
        E.append(box((px0, 9.2, 5.6), (px1, 10.8, 6.6), {f: cell("rail") for f in NORMALS}))
        E.append(box((px0, 9.2, 9.4), (px1, 10.8, 10.4), {f: cell("rail") for f in NORMALS}))
    # the steel frame of the baffle
    tb((0, 0, 0), (16, 1.5, 2.5), steel, skip=("south",))
    tb((0, 14.5, 0), (16, 16, 2.5), steel, skip=("south",))
    tb((0, 1.5, 0), (1.5, 14.5, 2.5), steel, skip=("south",))
    tb((14.5, 1.5, 0), (16, 14.5, 2.5), steel, skip=("south",))
    # corner caps; those at the back stand proud of the cabinet
    for x in (0, 13.5):
        for y in (0, 13.5):
            for z in (0, 13.5):
                tb((x, y, z), (x + 2.5, y + 2.5, z + 2.5), steel)
    # grille bar under the caps at the back: a plain steel strip along the top and bottom
    tb((2.5, 0, 13.5), (13.5, 0.5, 16), steel, skip=("south",))
    tb((2.5, 15.5, 13.5), (13.5, 16, 16), steel, skip=("south",))
    # the woofer: stacked octagons that step out towards the listener
    cx, cy = 8, 6.4
    layers = (("surround", 9.8, 1.9), ("cone_outer", 8.2, 1.35), ("cone_mid", 6.6, 0.95), ("cone_inner", 5.0, 0.65),
              ("cap", 3.2, 0.42), ("cap_hi", 1.3, 0.28))
    backs = [2.5] + [z0 for _, _, z0 in layers[:-1]]
    for (name, w, z0), z1 in zip(layers, backs):
        side_name = "rail" if name == "surround" else name
        E.extend(octagon("z", cx, cy, w, z0, z1, cell(name), cell("surround"), cell(side_name)))
    # the horn tweeter over it: a rectangular flange stepping in to the driver
    horn = (("flange", (4.2, 11.3, 1.9), (11.8, 14.5, 2.5)), ("mouth", (5.1, 11.9, 1.45), (10.9, 13.9, 1.9)),
            ("throat", (6.3, 12.4, 1.1), (9.7, 13.4, 1.45)), ("driver", (7.3, 12.75, 0.85), (8.7, 13.05, 1.1)))
    for name, frm, to in horn:
        E.append(box(frm, to, {f: cell(name) for f in ("north", "up", "down", "east", "west")}))
    # four screws on the flange and the power lamp
    for x, y in ((4.7, 11.7), (11.0, 11.7), (4.7, 13.7), (11.0, 13.7)):
        E.append(box((x, y, 1.7), (x + 0.5, y + 0.5, 1.9), {f: cell("rail") for f in ("north", "up", "down", "east", "west")}))
    E.append(box((11.9, 11.7, 2.0), (13.7, 13.5, 2.5), {f: cell("pocket") for f in ("north", "up", "down", "east", "west")}))
    E.append(box((12.4, 12.2, 1.7), (13.2, 13.0, 2.0), {f: cell("led") for f in ("north", "up", "down", "east", "west")}))
    return E


# ---------------------------------------------------------------- brass, for the pole and the rope stands

BRASS = {"hi": (255, 238, 150), "lit": (244, 198, 78), "mid": (206, 144, 40), "dark": (140, 88, 22), "deep": (84, 52, 14)}
BRASS_AT = {"hi": 4, "lit": 6, "mid": 8, "dark": 10, "deep": 12}


def brass_patch(name):
    return patch(BRASS_AT[name], 0, 2, 2, 16)


def brass_faces(up="hi", sides="mid", down="dark", skip=()):
    f = {s: brass_patch(sides) for s in SIDES}
    f["up"] = brass_patch(up)
    f["down"] = brass_patch(down)
    return {k: v for k, v in f.items() if k not in skip}


def brass_sheet():
    """16x16: columns 0..3 a shaft strip (glint, light, shade, edge); patches of flat brass at y 0..1 from x 4."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
    cols = (BRASS["hi"], BRASS["lit"], BRASS["mid"], BRASS["dark"])
    for y in range(16):
        for x, c in enumerate(cols):
            if x == 0 and y in (4, 5, 11):
                c = BRASS["lit"]                                    # the glint breaks up along the shaft
            put(img, x, y, c)
    for name, x in BRASS_AT.items():
        fill(img, x, 0, x + 1, 1, BRASS[name])
    return img


def shaft_faces(skip=()):
    """Faces of a shaft two (or one) pixels wide: glint on the faces towards the viewer."""
    f = {"north": [0, 0, 2, 16], "east": [2, 0, 4, 16], "south": [1, 0, 3, 16], "west": [1, 0, 3, 16],
         "up": brass_patch("lit"), "down": brass_patch("dark")}
    return {k: v for k, v in f.items() if k not in skip}


def pole_elements():
    E = [box((7, 0, 7), (9, 16, 9), shaft_faces())]
    E.append(box((5.5, 0, 5.5), (10.5, 0.7, 10.5), brass_faces("hi", "lit", "deep")))             # foot plate, or the flange of a joint
    E.append(box((6.3, 0.7, 6.3), (9.7, 1.5, 9.7), brass_faces("lit", "mid", "dark")))
    E.append(box((6.6, 7.4, 6.6), (9.4, 8.6, 9.4), brass_faces("hi", "lit", "deep")))             # a band half way up
    E.append(box((6.6, 15.2, 6.6), (9.4, 16, 9.4), brass_faces("hi", "lit", "dark")))              # the collar under the next joint
    E.append(box((7.5, 14.5, 7.5), (8.5, 15.2, 8.5), brass_faces("lit", "mid", "dark")))
    return E


# ---------------------------------------------------------------- the velvet rope

RED = {"hi": (232, 74, 90), "mid": (176, 26, 46), "dark": (112, 12, 30)}


def rope_sheet():
    img = brass_sheet()
    rnd_ = random.Random(21)
    for x in range(4, 16):                                          # the cord at y 2..3: a twist, light on the upper row
        for y in (2, 3):
            c = RED["hi"] if (y == 2 and (x + 1) % 3 == 0) else RED["mid"] if y == 2 else RED["dark"]
            if y == 3 and (x % 3 == 0):
                c = RED["mid"]
            put(img, x, y, c)
    for i, name in enumerate(("hi", "mid", "dark")):
        fill(img, 4 + i * 2, 4, 5 + i * 2, 5, RED[name])
    return img


def rope_elements():
    E = []
    for x0 in (0, 14):
        o = x0
        E.append(box((o, 0, 6.5), (o + 2, 0.7, 9.5), brass_faces("hi", "lit", "deep")))                 # base
        E.append(box((o + 0.3, 0.7, 7), (o + 1.7, 1.6, 9), brass_faces("lit", "mid", "dark")))           # collar
        E.append(box((o + 0.5, 1.6, 7.5), (o + 1.5, 11.6, 8.5), shaft_faces()))                          # shaft
        E.append(box((o + 0.15, 5.0, 7.15), (o + 1.85, 5.8, 8.85), brass_faces("hi", "lit", "deep")))   # a ring on the shaft
        E.append(box((o + 0.1, 11.8, 7.2), (o + 1.9, 12.9, 8.8), brass_faces("lit", "mid", "dark")))     # the ball, from three boxes
        E.append(box((o + 0.4, 11.6, 7.2), (o + 1.6, 13.1, 8.8), brass_faces("hi", "lit", "dark")))
        E.append(box((o + 0.4, 11.8, 7.0), (o + 1.6, 12.9, 9.0), brass_faces("hi", "lit", "dark")))
        E.append(box((o + 0.7, 13.1, 7.7), (o + 1.3, 13.8, 8.3), brass_faces("hi", "lit", "mid")))       # finial
    # the rope hangs from the two balls in a sag, six straight lengths
    x, y, n = 1.9, 10.7, 6
    h = (14.1 - 1.9) / n
    for angle in (-22.5, -22.5, 0, 0, 22.5, 22.5):
        t = math.tan(math.radians(angle))
        length = h / math.cos(math.radians(angle)) + 0.16
        cx, cy = x + h / 2, y + h / 2 * t
        faces = {f: [4, 2, 4 + length, 3.4] for f in ("north", "south", "up", "down")}
        faces.update({f: patch(8, 4, 2, 2, 16) for f in ("east", "west")})
        E.append(box((cx - length / 2, cy - 0.7, 7.3), (cx + length / 2, cy + 0.7, 8.7), faces, rot=("z", angle, (cx, cy, 8))))
        x, y = x + h, y + h * t
    return E


# ---------------------------------------------------------------- the stage curtain

def curtain_sheet():
    """32x32: the velvet in the upper left 16x16; flat patches (the edges, the back) to its right."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
    rnd_ = random.Random(33)
    for x in range(16):
        k = x // 2                                           # 8 slabs
        phase = x % 2
        lit_slab = k % 2 == 0
        strong = (k // 2) % 2 == 0
        for y in range(16):
            sheen = 1 + 0.07 * math.sin(2 * math.pi * y / 16)
            if lit_slab:
                base = (178 if strong else 160, 28, 46) if phase == 0 else (150 if strong else 138, 20, 38)
            else:
                base = (104 if strong else 116, 10, 28) if phase == 0 else (86, 8, 24)
            c = tuple(int(v * sheen) + rnd_.choice((-2, 0, 0, 2)) for v in base)
            put(img, x, y, tuple(max(0, min(255, v)) for v in c))
    for y in range(16):                                      # the fold lines, sharp, with a light ridge on the lit side
        put(img, 0, y, (190, 50, 66) if y % 5 else (170, 36, 54))
    for x, name in ((16, (120, 14, 34)), (18, (80, 8, 22)), (20, (150, 24, 44))):
        fill(img, x, 0, x + 1, 1, name)
    return img


def curtain_elements():
    E = []
    S = 32
    edge = patch(16, 0, 2, 2, S)
    dark = patch(18, 0, 2, 2, S)
    E.append(box((0, 0, 15), (16, 16, 16), {"north": dark, "south": dark, "east": edge, "west": edge, "up": edge, "down": edge}))
    thick = 1.2
    for k in range(8):
        theta = -22.5 if k % 2 == 0 else 22.5
        z_start = 14.0 if k % 2 == 0 else 14.83
        z_end = 14.83 if k % 2 == 0 else 14.0
        mid = ((2 * k + 1), (z_start + z_end) / 2)
        n_front = rot_matrix("y", theta) @ np.array((0, 0, -1.0))
        cx = mid[0] - thick / 2 * n_front[0]
        cz = mid[1] - thick / 2 * n_front[2]
        length = 2 / math.cos(math.radians(theta))
        faces = {"north": patch(k * 2, 0, 2, 16, S), "up": edge, "down": edge, "east": edge, "west": edge}
        E.append(box((cx - length / 2, 0, cz - thick / 2), (cx + length / 2, 16, cz + thick / 2), faces, rot=("y", theta, (cx, 8, cz))))
    return E


# ---------------------------------------------------------------- the stage lights

LIGHT_SIZE = 32


def light_sheet(colour):
    """32x32: the can's side in the upper left (rows are heights, columns light to dark across the faces), steel to its
    right, the lens below, and flat patches beside that."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
    dark, bright = (34, 34, 46), (132, 134, 152)
    for x in range(16):
        b = x / 15.0
        for y in range(16):                                  # y is the row, 16 - y of the height
            row = 1.0
            if y in (4, 5):
                row = 1.12                                   # the cap's edge
            if y == 9:
                row = 0.0                                    # the glow line round the hood
            c = mix(dark, bright, b ** 1.2)
            c = tuple(int(v * row) for v in c)
            if y == 9:
                c = mix(colour, (0, 0, 0), 0.45) if x % 2 else colour
            put(img, x, y, c)
    img.paste(gunmetal_tile(), (16, 0))
    # the lens, painted: dark steel at the corners, then the colour from deep to white
    deep = tuple(int(v * 0.35) for v in colour)
    mid = tuple(int(v * 0.75) for v in colour)
    light_c = mix(colour, (255, 255, 255), 0.45)
    for x in range(10):
        for y in range(10):
            d = math.hypot(x - 4.5, y - 4.5)
            c = (46, 46, 58) if d > 5.0 else deep if d > 4.0 else mid if d > 2.9 else colour if d > 1.8 else light_c if d > 0.9 else (255, 255, 255)
            put(img, x, 16 + y, c)
    cells = {"hood": (46, 46, 58), "barrel": deep, "glow": colour, "cap": (28, 28, 38), "lamp": light_c}
    for name, c in cells.items():
        x, y = LIGHT_CELL[name]
        fill(img, x, y, x + 1, y + 1, c)
    return img


LIGHT_CELL = {"hood": (12, 16), "barrel": (14, 16), "glow": (12, 18), "cap": (14, 18), "lamp": (12, 20)}


def lcell(name):
    x, y = LIGHT_CELL[name]
    return patch(x, y, 2, 2, LIGHT_SIZE)


def light_side(y0, y1):
    """uv of a can side between heights y0 and y1, picked by the way the face looks."""
    def pick(v):
        n = math.hypot(*v)
        da, db = v[0] / n, v[1] / n
        b = 0.5 + 0.5 * (0.6 * da - 0.8 * db)
        col = int(round(b * 14))
        k = 16.0 / LIGHT_SIZE
        return [col * k, (16 - y1) * k, (col + 2) * k, (16 - y0) * k]
    return pick


def light_elements():
    S = LIGHT_SIZE
    E = []
    steel = (16, 0)
    E.append(tiled_box((5.5, 15, 5.5), (10.5, 16, 10.5), steel, S))                    # ceiling plate
    E.append(tiled_box((7, 13.2, 7), (9, 15, 9), steel, S))                                          # stem
    E.append(tiled_box((5.0, 12.2, 6.8), (11.0, 13.4, 9.2), steel, S))                               # the yoke's bar
    for x0, x1 in ((4.8, 5.8), (10.2, 11.2)):                                                        # its arms
        E.append(tiled_box((x0, 7.4, 7), (x1, 12.2, 9), steel, S))
    for x0, x1 in ((4.5, 4.8), (11.2, 11.5)):                                                        # pivots
        E.append(box((x0, 9.2, 7.4), (x1, 10.4, 8.6), {f: lcell("glow") for f in NORMALS}))
    dark_cap = lcell("cap")
    # the can: a cap, the body, three cooling fins and the hood
    E.extend(octagon("y", 8, 8, 3.4, 11.6, 12.0, dark_cap, dark_cap, light_side(11.6, 12.0)))
    E.extend(octagon("y", 8, 8, 3.2, 7.0, 11.6, lcell("hood"), dark_cap, light_side(7.0, 11.6)))
    for y0 in (10.6, 9.7, 8.8):
        E.extend(octagon("y", 8, 8, 4.0, y0, y0 + 0.5, lcell("hood"), dark_cap, light_side(y0, y0 + 0.5)))
    E.extend(octagon("y", 8, 8, 4.5, 6.4, 7.5, lcell("hood"), lcell("hood"), light_side(6.4, 7.5)))
    # the lens
    E.append(box((5.5, 6.0, 5.5), (10.5, 6.4, 10.5), {"down": patch(0, 16, 10, 10, S), "north": lcell("barrel"), "south": lcell("barrel"),
                                             "east": lcell("barrel"), "west": lcell("barrel")}))
    return E


# ---------------------------------------------------------------- the oil drum

def drum_elements():
    """A drum as a true octagonal prism: hoops and beads rolled round it, a lid with two bungs. Its two textures are the
    ones of block_art2: the side sheet (rows are heights, the label on the north facets) and the lid."""
    side_t, top_t = "side", "top"

    def facet(v0, v1):
        """uv of a facet between sheet heights; the label runs over the north facet and its two neighbours."""
        def pick(v):
            u = {(1, -1): (1.1, 5.7), (0, -1): (5.7, 10.3), (-1, -1): (10.3, 14.9)}.get(v, (12.8, 15.9))
            return ([u[0], v0, u[1], v1], side_t)
        return pick

    def tile(x, y, w=0.5):
        return ([x, y, x + w, y + w], top_t)

    lid_body, lid_ring, steel = tile(0, 0), tile(7.5, 0.5), tile(5.5, 6.0)
    E = []
    E += octagon("y", 8, 8, 11.0, 1.0, 14.4, lid_body, lid_body, facet(16 - 14.4, 16 - 1.0))
    E += octagon("y", 8, 8, 12.0, 0.0, 1.4, lid_ring, lid_body, facet(14.5, 16.0))                  # bottom chime
    E += octagon("y", 8, 8, 12.0, 13.8, 14.8, lid_body, lid_ring, facet(0.0, 1.0))                 # top chime
    for y0, y1, rows in ((10.5, 11.0, (5.0, 5.5)), (4.5, 5.0, (11.0, 11.5))):                       # the beads rolled into the body
        E += octagon("y", 8, 8, 11.8, y0, y1, lid_body, lid_body, facet(*rows))
    # the lid stands a little proud of the chime; the bungs on it
    E.append(box((3.9, 14.8, 3.9), (12.1, 15.2, 12.1), {"up": ([3.9, 3.9, 12.1, 12.1], top_t), "north": tile(0, 0), "south": tile(0, 0),
                                                         "east": tile(0, 0), "west": tile(0, 0)}))
    for cx, cz, w in ((5.75, 5.75, 3.0), (10.75, 10.25, 2.2)):
        E += octagon("y", cx, cz, w, 15.2, 16.0, steel, steel, lambda v: steel)
    return E


# ---------------------------------------------------------------- the stall panel

def gloryhole_sheet():
    """16x16: dark laminate with a worn brass-less rim of lighter wear about where the hole is."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
    rnd_ = random.Random(61)
    for x in range(16):
        for y in range(16):
            v = rnd_.choice((-4, -2, 0, 0, 2, 4))
            base = (62, 46, 56) if (x // 4 + y // 8) % 2 == 0 else (56, 41, 51)
            put(img, x, y, tuple(max(0, min(255, c + v)) for c in base))
    for x in range(16):                                      # the seams between boards
        put(img, x, 7, (34, 24, 32))
        put(img, x, 15, (34, 24, 32))
    for y in range(16):
        put(img, 0, y, (74, 56, 66))
    return img


def gloryhole_elements():
    """A panel four pixels thick against the back of the block, with a hole 6 wide and 6 high at the height of the hips."""
    back = 12
    parts = (((0, 0, back), (16, 6, 16)), ((0, 12, back), (16, 16, 16)), ((0, 6, back), (5, 12, 16)), ((11, 6, back), (16, 12, 16)))
    return [tiled_box(a, b, (0, 0), 16) for a, b in parts]


# ---------------------------------------------------------------- the stall window and the toilet

def stall_window_elements():
    """A panel two pixels thick flush with the front of the block (the player's side), with a window 12.8 pixels across from the floor to the
    fifteenth pixel up, and at the back a ledge three quarters of a block high for the one on the far side to lean on."""
    parts = (((0, 15, 0), (16, 16, 2)), ((0, 0, 0), (1.6, 15, 2)), ((14.4, 0, 0), (16, 15, 2)), ((0, 0, 10), (16, 12, 16)))
    return [tiled_box(a, b, (0, 0), 16) for a, b in parts]


def stall_hole_elements():
    """The glory stall's wall: a panel two pixels thick flush with the front of the block, with an opening 10 pixels across from the ninth pixel
    to the fifteenth. The rest of the block is open: the closed, dark space she is bent over into."""
    parts = (((0, 0, 0), (16, 9, 2)), ((0, 15, 0), (16, 16, 2)), ((0, 9, 0), (3, 15, 2)), ((13, 9, 0), (16, 15, 2)))
    return [tiled_box(a, b, (0, 0), 16) for a, b in parts]


def stall_ledge_elements():
    """The ledge alone, three quarters of a block high."""
    return [tiled_box((0, 0, 0), (16, 12, 16), (0, 0), 16)]


def toilet_sheet():
    """16x16: porcelain (top left), the seat (top right), the water in the bowl (bottom left), a steel flush plate (bottom right)."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
    rnd_ = random.Random(77)
    for x in range(16):
        for y in range(16):
            v = rnd_.choice((-2, -1, 0, 0, 0, 1, 2))
            if y < 8:
                base = (236, 238, 240) if x < 8 else (96, 70, 52)
            else:
                base = (58, 98, 140) if x < 8 else (168, 172, 178)
            put(img, x, y, tuple(max(0, min(255, c + v)) for c in base))
    return img


def toilet_elements():
    """A bowl on a pedestal, a seat about it, a cistern with a lid behind it. Drawn facing north: the cistern is at the back (south)."""
    def solid(frm, to, uv):
        return box(frm, to, {s: uv for s in NORMALS})

    porcelain, seat, water, steel = [0, 0, 8, 8], [8, 0, 16, 8], [0, 8, 8, 16], [8, 8, 16, 16]
    E = [solid((5, 0, 4), (11, 5, 12), porcelain),                         # pedestal
         solid((4, 5, 2), (12, 9, 12), porcelain),                         # the bowl
         solid((5.5, 8.6, 3.5), (10.5, 9.1, 10), water)]                   # the water, a hair under the rim
    for frm, to in (((3.5, 9, 1.5), (5.5, 10, 11.5)), ((10.5, 9, 1.5), (12.5, 10, 11.5)), ((5.5, 9, 1.5), (10.5, 10, 3.5)), ((5.5, 9, 10), (10.5, 10, 11.5))):
        E.append(solid(frm, to, seat))                                     # the seat is a ring of four
    E += [solid((4, 6, 11.5), (12, 15, 16), porcelain),                    # the cistern
          solid((3.5, 15, 11), (12.5, 16, 16), porcelain),                 # its lid
          solid((7, 12, 10.9), (9, 14, 11.5), steel)]                      # the flush plate on its front
    return E
