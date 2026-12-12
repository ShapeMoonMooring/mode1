"""Key cabinet, price board and roller shutter art."""
import random

import numpy as np

from block_art import BRASS, N, STEEL, brushed, el, frame_rect, new, scuff, text, text_width
from pixelart import fbm, ramp, rand01, tone, vnoise, WHITE

GREY = ramp((126, 134, 148), 7)
DARK = ramp((44, 48, 58), 6)
PAPER = ramp((238, 236, 226), 5)
RED = ramp((200, 36, 40), 6)
EMERALD = ramp((40, 190, 100), 6)


# ---------------------------------------------------------------- key cabinet

def key_cabinet_textures():
    """The cabinet is an open steel box on the wall: the 'back' texture is its inside with rows of hooks and keys."""
    rnd = random.Random(12)
    # inner back panel seen through the opening, painted where it stands (x 3..13, y 3..13 -> px 6..26)
    b = new(GREY[3])
    brushed(b, 0, 0, 31, 31, GREY, 21, horizontal=True, level=0.55)
    b.rect(6, 6, 25, 25, DARK[2])
    # felt-like inner panel with subtle shadow near the top
    n = fbm(N, 22)
    for y in range(6, 26):
        for x in range(6, 26):
            b.px(x, y, DARK[2 if n[y, x] > 0.45 else 1])
    b.hline(6, 25, 6, DARK[0]); b.hline(6, 25, 7, DARK[0]); b.vline(6, 6, 25, DARK[0]); b.vline(25, 6, 25, DARK[1])
    tags = [(210, 40, 44), (244, 200, 48), (50, 120, 220), (52, 170, 90), (230, 230, 230)]
    for row, y in enumerate((8, 14, 20)):
        # hook rail
        b.hline(7, 24, y, STEEL[4]); b.hline(7, 24, y + 1, STEEL[1])
        for i, x in enumerate(range(8, 24, 3)):
            tag = tags[(i + row * 2) % len(tags)]
            if (i + row) % 5 == 4:
                continue
            b.vline(x, y + 2, y + 3, BRASS[4])                       # key
            b.px(x, y + 2, BRASS[5]); b.px(x + 1, y + 3, BRASS[1])
            b.rect(x - 0, y + 4, x + 1, y + 5, tag)                  # tag
            b.px(x, y + 4, tone(tag, 0.6)); b.px(x + 1, y + 5, tone(tag, -0.5))
            b.px(x + 2, y + 2, DARK[0])                               # shadow of the key on the felt
    # front (the north face of the frame's rim): painted steel edge
    f = new(GREY[3])
    brushed(f, 0, 0, 31, 31, GREY, 23)
    # side faces of the frame: plain steel with a seam
    s = new(GREY[3])
    brushed(s, 0, 0, 31, 31, GREY, 24, horizontal=False, level=0.55)
    s.hline(0, 31, 0, GREY[5]); s.hline(0, 31, 31, GREY[1])
    for (x, y) in ((3, 3), (28, 3), (3, 28), (28, 28)):
        s.px(x, y, STEEL[5]); s.px(x + 1, y + 1, GREY[0])
    # frame front: a painted grey rim with rivets and a "KEYS" plate
    r = new(GREY[3])
    brushed(r, 0, 0, 31, 31, GREY, 25, level=0.58)
    r.hline(0, 31, 0, GREY[6]); r.vline(0, 0, 31, GREY[5]); r.hline(0, 31, 31, GREY[0]); r.vline(31, 0, 31, GREY[0])
    return {"key_cabinet_front": r, "key_cabinet_side": s, "key_cabinet_back": b}


def key_cabinet_model():
    """Open cabinet, 10 wide, 10 tall, 4 deep; the frame is 1 thick, the inside is 'back'."""
    frame = {k: "side" for k in ("north", "south", "east", "west", "up", "down")}
    rim = dict(frame)
    rim["north"] = "front"
    els = [
        el((3, 3, 15, 13, 13, 16), {"north": "back", "south": "side", "east": "side", "west": "side", "up": "side", "down": "side"}),
        el((3, 12, 12, 13, 13, 15), dict(rim, south="side")),
        el((3, 3, 12, 13, 4, 15), dict(rim)),
        el((3, 4, 12, 4, 12, 15), dict(rim)),
        el((12, 4, 12, 13, 12, 15), dict(rim)),
    ]
    # inner faces of the box are painted with the back texture's felt so the sides are not bare steel
    els[1]["faces"]["down"] = {"texture": "#back", "uv": [3, 3, 13, 5]}
    els[2]["faces"]["up"] = {"texture": "#back", "uv": [3, 3, 13, 5]}
    els[3]["faces"]["east"] = {"texture": "#back", "uv": [3, 3, 5, 13]}
    els[4]["faces"]["west"] = {"texture": "#back", "uv": [3, 3, 5, 13]}
    return {"parent": "minecraft:block/block", "textures": {"front": "golfgti:block/key_cabinet_front", "side": "golfgti:block/key_cabinet_side",
                                                          "back": "golfgti:block/key_cabinet_back", "particle": "golfgti:block/key_cabinet_side"},
            "elements": els}


# ---------------------------------------------------------------- price board

def price_board_textures():
    # card face: x 2..14 -> px 4..28, y 4..15 -> rows 2..24 (north uv)
    c = new(DARK[3])
    brushed(c, 0, 0, 31, 31, ramp((70, 76, 90), 6), 31, level=0.5)
    # steel frame 2px, paper inside
    c.rect(4, 2, 27, 24, GREY[2])
    c.hline(4, 27, 2, GREY[6]); c.hline(4, 27, 3, GREY[5]); c.vline(4, 2, 24, GREY[5]); c.vline(5, 3, 24, GREY[4])
    c.hline(4, 27, 24, GREY[0]); c.hline(5, 27, 23, GREY[1]); c.vline(27, 2, 24, GREY[0]); c.vline(26, 3, 23, GREY[1])
    for y in range(4, 23):
        for x in range(6, 26):
            c.px(x, y, PAPER[3] if (x + y) % 9 else PAPER[2]) if False else c.px(x, y, PAPER[3])
    c.hline(6, 25, 22, PAPER[1]); c.vline(25, 4, 22, PAPER[2])
    # red header with "SALE"
    c.rect(6, 4, 25, 9, RED[3]); c.hline(6, 25, 4, RED[5]); c.hline(6, 25, 9, RED[1])
    text(c, 8, 5, "SALE", (250, 244, 236))
    c.px(21, 6, (250, 244, 236)); c.px(22, 7, (250, 244, 236)); c.px(23, 6, (250, 244, 236)) if False else None
    # an emerald and a big price in 2x digits
    e = [(2, 0), (1, 1), (2, 1), (3, 1), (0, 2), (1, 2), (2, 2), (3, 2), (4, 2), (1, 3), (2, 3), (3, 3), (2, 4)]
    for (dx, dy) in e:
        shade = EMERALD[4] if dy < 2 else (EMERALD[3] if dx < 2 else EMERALD[1])
        c.px(7 + dx, 13 + dy, shade)
    c.px(8, 14, EMERALD[5])
    big = {"4": ("101", "101", "111", "001", "001"), "2": ("111", "001", "111", "100", "111"),
           "8": ("111", "101", "111", "101", "111"), "5": ("111", "100", "111", "001", "111")}
    x0 = 13
    for ch in "28":
        g = big[ch]
        for r, bits in enumerate(g):
            for k, bit in enumerate(bits):
                if bit == "1":
                    c.rect(x0 + k * 2, 12 + r * 2, x0 + k * 2 + 1, 13 + r * 2, (36, 40, 52))
                    c.px(x0 + k * 2, 12 + r * 2, (70, 76, 92))
        x0 += 7
    c.hline(6, 25, 11, (190, 188, 178))
    c.hline(7, 24, 21, (170, 176, 188)); c.hline(7, 16, 20, (120, 126, 140)) if False else None
    # back of the card: brushed steel with a bracket
    b = new(GREY[3])
    brushed(b, 0, 0, 31, 31, GREY, 32)
    b.rect(4, 2, 27, 24, GREY[3])
    brushed(b, 4, 2, 27, 24, GREY, 33, level=0.5)
    b.hline(4, 27, 2, GREY[6]); b.vline(4, 2, 24, GREY[5]); b.hline(4, 27, 24, GREY[0]); b.vline(27, 2, 24, GREY[0])
    for (x, y) in ((6, 4), (25, 4), (6, 22), (25, 22)):
        b.px(x, y, STEEL[5]); b.px(x + 1, y + 1, GREY[0])
    b.rect(10, 9, 21, 16, GREY[2]); b.hline(10, 21, 9, GREY[5]); b.vline(10, 9, 16, GREY[4]); b.hline(10, 21, 16, GREY[0]); b.vline(21, 9, 16, GREY[1])
    text(b, 12, 11, "GTI", GREY[0]) if False else None
    # stand metal
    s = new(DARK[3])
    brushed(s, 0, 0, 31, 31, ramp((70, 76, 90), 6), 34, level=0.5)
    s.hline(0, 31, 0, GREY[5]); s.hline(0, 31, 31, DARK[0])
    return {"price_board": c, "price_board_back": b, "price_board_stand": s}


def price_board_model():
    st = {k: "stand" for k in ("north", "south", "east", "west", "up", "down")}
    board = {"north": "board", "south": "back", "east": "stand", "west": "stand", "up": "stand", "down": "stand"}
    els = [
        el((3, 0, 6, 13, 1, 10), st),
        el((4, 1, 7, 6, 4, 9), st),
        el((10, 1, 7, 12, 4, 9), st),
        el((2, 4, 7, 14, 15, 9), board),
        el((6, 3.5, 7.5, 10, 4, 8.5), st),
    ]
    return {"parent": "minecraft:block/block", "textures": {"board": "golfgti:block/price_board", "back": "golfgti:block/price_board_back",
                                                          "stand": "golfgti:block/price_board_stand", "particle": "golfgti:block/price_board_stand"},
            "elements": els}


# ---------------------------------------------------------------- roller shutter

def roller_shutter_textures():
    """Rows 0..3 hold two slat profiles (2 px high each, used through explicit uv); the rest is the guide rail."""
    s = new(GREY[3])
    slat = ramp((176, 182, 194), 7)
    # slat A: plain rolled profile - a bright crest, flat body, dark lower lip
    rows_a = (slat[6], slat[4])
    rows_b = (slat[5], slat[3])
    for y, c in ((0, slat[6]), (1, slat[3])):
        s.hline(0, 31, y, c)
    for y, c in ((2, slat[5]), (3, slat[2])):
        s.hline(0, 31, y, c)
    # slat B carries the vent slots
    for x in range(3, 29, 6):
        s.hline(x, x + 3, 3, DARK[1])
    # edge shading so the slat ends do not look cut
    for y in range(0, 4):
        s.px(0, y, tone(tuple(s.a[y, 5, :3]), -0.3)); s.px(31, y, tone(tuple(s.a[y, 5, :3]), -0.4))
    # rail (rows 4..31): dark painted steel with a groove
    rail = ramp((62, 68, 80), 6)
    for y in range(4, 32):
        for x in range(32):
            s.px(x, y, rail[3])
    s.vline(0, 4, 31, rail[5]); s.vline(1, 4, 31, rail[4]); s.vline(30, 4, 31, rail[1]); s.vline(31, 4, 31, rail[0])
    s.vline(5, 4, 31, rail[1]); s.vline(6, 4, 31, rail[2])
    for y in range(6, 32, 8):
        s.px(2, y, STEEL[4]); s.px(3, y + 1, rail[0])
    # bottom bar: rows 28..31 painted yellow-black hazard stripe with a handle slot
    for y in range(28, 32):
        for x in range(32):
            hz = ((x + y) // 4) % 2 == 0
            s.px(x, y, (236, 196, 40) if hz else (36, 38, 46))
    s.hline(0, 31, 28, (252, 228, 120)); s.hline(0, 31, 31, (24, 24, 30))
    s.rect(12, 29, 19, 30, DARK[0]); s.hline(12, 19, 29, DARK[2])
    return {"roller_shutter": s}


def roller_shutter_model():
    allf = lambda tx, uv=None: {k: ("sheet", uv) if uv else "sheet" for k in ("north", "south", "east", "west", "up", "down")}
    els = []
    rail_uv = (2, 6, 4, 26)
    for x0, x1 in ((0, 1.5), (14.5, 16)):
        faces = {k: ("sheet", (0, 4, 4, 24)) for k in ("north", "south")}
        faces.update({k: ("sheet", (0, 4, 4, 8)) for k in ("east", "west", "up", "down")})
        els.append(el((x0, 0, 6.5, x1, 16, 9.5), faces))
    for i in range(14):
        y = 1.2 + i
        uv = (0, 2, 32, 4) if i % 3 == 2 else (0, 0, 32, 2)
        f = {"north": ("sheet", uv), "south": ("sheet", uv), "up": ("sheet", (0, 0, 32, 1)), "down": ("sheet", (0, 3, 32, 4)),
             "east": ("sheet", (0, 0, 2, 2)), "west": ("sheet", (0, 0, 2, 2))}
        els.append(el((1.5, y, 7.1, 14.5, y + 1, 8.9), f))
    bar = {"north": ("sheet", (0, 28, 26, 32)), "south": ("sheet", (0, 28, 26, 32)), "up": ("sheet", (0, 28, 26, 29)),
           "down": ("sheet", (0, 31, 26, 32)), "east": ("sheet", (0, 28, 2, 32)), "west": ("sheet", (0, 28, 2, 32))}
    els.append(el((1.5, 0, 6.8, 14.5, 1.2, 9.2), bar))
    return {"parent": "minecraft:block/block", "textures": {"sheet": "golfgti:block/roller_shutter", "particle": "golfgti:block/roller_shutter"},
            "elements": els}


# ---------------------------------------------------------------- dealership sign

def sign_sheet():
    """256x256 sheet at 4 px a model unit: the lit board in the top left 192x40, the casing strip below at y 48..68."""
    from pixelart import Sprite, poly_mask, rect_mask, ellipse_mask, line_mask
    W = 256
    sp = Sprite(W, W)
    sp.a[:, :, :3] = (16, 20, 34)
    sp.a[:, :, 3] = 255
    X, Y = sp.X, sp.Y
    blue = ramp((26, 74, 176), 8)
    board = (X < 192) & (Y < 40)
    t = np.clip(0.82 - (Y / 40.0) * 0.5 + 0.06 * np.sin(X / 18.0 + Y / 9.0), 0.05, 1)
    sp.fill(board, blue, t)
    # diagonal sheen
    sheen = board & (np.abs((X - Y * 1.6) % 70 - 6) < 4) & (Y > 4) & (Y < 36)
    sp.fill(sheen, blue, np.clip(t + 0.1, 0, 1))
    # chrome frame with a red inner line
    chrome = ramp((176, 184, 198), 7)
    frame = board & ((X < 3) | (X >= 189) | (Y < 3) | (Y >= 37))
    sp.fill(frame, chrome, np.clip(0.9 - (Y / 40.0) * 0.45 - (X > 186) * 0.2, 0.05, 1))
    sp.hline(0, 191, 0, chrome[6]); sp.hline(0, 191, 39, chrome[0]); sp.vline(191, 0, 39, chrome[0]); sp.vline(0, 0, 39, chrome[6])
    sp.hline(3, 188, 3, (214, 40, 46)); sp.hline(3, 188, 36, (150, 24, 36)); sp.vline(3, 3, 36, (214, 40, 46)); sp.vline(188, 3, 36, (150, 24, 36))
    # neon letters: 5x7 cells of 4 px, each lit pixel an inset tube with a glow
    font = {"C": ["01110", "10001", "10000", "10000", "10000", "10001", "01110"],
            "A": ["01110", "10001", "10001", "11111", "10001", "10001", "10001"],
            "R": ["11110", "10001", "10001", "11110", "10100", "10010", "10001"],
            "S": ["01111", "10000", "10000", "01110", "00001", "00001", "11110"]}
    x0 = 44
    for ch in "CARS":
        for r, bits in enumerate(font[ch]):
            for c, b in enumerate(bits):
                if b != "1":
                    continue
                px, py = x0 + c * 4, 6 + r * 4
                sp.rect(px, py, px + 3, py + 3, (120, 170, 255))          # glow
                sp.rect(px + 1, py + 1, px + 3, py + 3, (250, 252, 255))  # tube
                sp.rect(px + 3, py + 3, px + 3, py + 3, (170, 196, 240))
                sp.rect(px + 1, py + 1, px + 1, py + 2, (255, 255, 255))
        x0 += 28
    # a small red car either side of the word, side view
    for ox in (10, 158):
        body = poly_mask(W, W, [(ox, 25), (ox + 2, 20), (ox + 8, 18), (ox + 12, 12), (ox + 20, 12), (ox + 25, 18), (ox + 30, 20), (ox + 30, 26), (ox, 26)])
        sp.fill(body, ramp((214, 36, 44), 6), np.clip(0.85 - (Y - 12) / 18.0 * 0.6, 0.05, 1))
        win = poly_mask(W, W, [(ox + 9, 18), (ox + 13, 13), (ox + 19, 13), (ox + 23, 18)])
        sp.fill(win, ramp((100, 150, 205), 5), np.clip(0.8 - (Y - 13) / 6.0 * 0.4, 0.1, 1))
        sp.vline(ox + 16, 13, 17, (60, 80, 120))
        for wx in (ox + 7, ox + 23):
            wheel = ellipse_mask(W, W, (wx - 4, 22, wx + 4, 30))
            sp.paint(wheel, (14, 16, 22))
            sp.paint(ellipse_mask(W, W, (wx - 2, 24, wx + 2, 28)), (170, 176, 190))
            sp.px(wx, 26, (60, 66, 80))
        sp.hline(ox + 1, ox + 29, 22, (150, 24, 36))
        sp.px(ox + 29, 22, (255, 230, 150)); sp.px(ox + 1, 23, (255, 60, 50))
    # casing strip: dark brushed steel with rivets and vents (y 48..68)
    steel = ramp((52, 58, 72), 7)
    cas = (X < 192) & (Y >= 48) & (Y < 68)
    rnd = np.random.RandomState(5)
    lines = rnd.rand(W)
    sp.fill(cas, steel, np.clip(0.5 + lines[Y.astype(int)] * 0.12 - 0.06 + 0.0 * X, 0, 1))
    sp.hline(0, 191, 48, steel[6]); sp.hline(0, 191, 49, steel[5]); sp.hline(0, 191, 67, steel[0]); sp.hline(0, 191, 66, steel[1])
    for x in range(8, 190, 24):
        sp.rect(x, 54, x + 3, 55, steel[6]); sp.rect(x, 54, x + 1, 54, steel[6])
        sp.rect(x, 57, x + 3, 57, steel[0]) if False else None
    for x in range(14, 184, 24):
        for k in range(4):
            sp.hline(x, x + 8, 53 + k * 3, steel[0]); sp.hline(x, x + 8, 54 + k * 3, steel[5])
    for x in (4, 187):
        for y in (51, 63):
            sp.rect(x, y, x + 2, y + 2, steel[5]); sp.px(x, y, steel[6]); sp.px(x + 2, y + 2, steel[0])
    return sp
