"""Traffic cone, tool chest, key cabinet, price board and roller shutter art."""
import numpy as np

from block_art import (BRASS, N, STEEL, brushed, el, frame_rect, new, painted, scuff, text, text_width)
from pixelart import fbm, mix, ramp, rand01, tone, vnoise, WHITE

ORANGE = ramp((240, 108, 24), 7)
RUBB = ramp((44, 48, 58), 5)
PAPER = ramp((238, 236, 226), 5)


# ---------------------------------------------------------------- traffic cone

def cone_textures():
    """The cone texture is painted by height: orange foot, a white reflective band, orange tip. Rows = (16 - y) * 2."""
    c = new(ORANGE[3])
    X, Y = c.X, c.Y
    u = (X - 2.0) / 28.0
    prof = np.clip(0.78 - np.abs(u - 0.32) * 0.9 - (u > 0.7) * 0.08, 0.12, 1)
    c.fill(np.ones((N, N), bool), ORANGE, prof)
    white = ramp((240, 240, 236), 6)
    # white band y 4..8 -> rows 16..23
    for y in range(16, 24):
        for x in range(32):
            t = prof[0, x] + 0.12
            c.px(x, y, white[int(np.clip(t * 6, 0, 5))])
    # micro-prismatic reflective grid
    for y in range(16, 24):
        for x in range(32):
            if (x + y) % 4 == 0:
                c.px(x, y, tone(c.a[y, x, :3], -0.12))
    c.hline(0, 31, 16, ORANGE[1]); c.hline(0, 31, 23, ORANGE[1])
    c.hline(0, 31, 15, ORANGE[5]) if False else None
    # light catching the upper edge of each section, scuffs and grime at the foot
    c.hline(0, 31, 24, ORANGE[5])
    c.hline(0, 31, 8, ORANGE[5])
    for y in (26, 27, 28, 29):
        for x in range(0, 32):
            if (x * 7 + y * 3) % 11 == 0:
                c.px(x, y, ORANGE[1])
    rnd = np.random.RandomState(4)
    for _ in range(14):
        c.px(rnd.randint(0, 32), rnd.randint(26, 31), (70, 56, 48))
    # foot: black rubber square with a lit bevel
    f = new(RUBB[2])
    n = fbm(N, 77)
    for y in range(32):
        for x in range(32):
            f.px(x, y, RUBB[1 if n[y, x] < 0.42 else 2])
    f.hline(0, 31, 0, RUBB[4]); f.vline(0, 0, 31, RUBB[4]); f.hline(0, 31, 31, RUBB[0]); f.vline(31, 0, 31, RUBB[0])
    f.hline(1, 30, 1, RUBB[3]); f.vline(1, 1, 30, RUBB[3])
    # the foot's top face carries the cone's footprint; its edge faces carry a reflector
    f.rect(10, 10, 21, 21, ORANGE[2])
    f.hline(10, 21, 10, ORANGE[4]); f.vline(10, 10, 21, ORANGE[4]); f.hline(10, 21, 21, ORANGE[0]); f.vline(21, 10, 21, ORANGE[1])
    for (x, y) in ((4, 4), (27, 4), (4, 27), (27, 27)):
        f.px(x, y, RUBB[4]); f.px(x + 1, y + 1, RUBB[0])
    return {"traffic_cone": c, "traffic_cone_foot": f}


def cone_model():
    cone = {"north": "cone", "south": "cone", "east": "cone", "west": "cone", "up": "cone", "down": "cone"}
    base = {"north": "foot", "south": "foot", "east": "foot", "west": "foot", "up": "foot", "down": "foot"}
    els = [
        el((3, 0, 3, 13, 1, 13), base),
        el((4, 1, 4, 12, 1.6, 12), base),
        el((5, 1.6, 5, 11, 4, 11), cone),
        el((5.4, 4, 5.4, 10.6, 6, 10.6), cone),
        el((5.9, 6, 5.9, 10.1, 8, 10.1), cone),
        el((6.4, 8, 6.4, 9.6, 10, 9.6), cone),
        el((6.9, 10, 6.9, 9.1, 12, 9.1), cone),
        el((7.3, 12, 7.3, 8.7, 14, 8.7), cone),
    ]
    return {"parent": "minecraft:block/block", "textures": {"cone": "golfgti:block/traffic_cone", "foot": "golfgti:block/traffic_cone_foot",
                                                          "particle": "golfgti:block/traffic_cone"}, "elements": els}


# ---------------------------------------------------------------- tool chest

CHEST = ramp((198, 34, 36), 7)
CHROME = ramp((170, 176, 188), 6)


def chest_textures():
    # front: four drawers (rows 6..27 of the body), chrome pull bars, a key lock
    f = new(CHEST[3])
    painted(f, 0, 0, 31, 31, CHEST, 0.5)
    # worktop front edge rows 2..5 (y 13..15)
    brushed(f, 2, 2, 29, 5, CHROME, 5, level=0.6)
    f.hline(2, 29, 2, CHROME[5]); f.hline(2, 29, 5, CHROME[0])
    # body face x 3..28
    painted(f, 3, 6, 28, 27, CHEST, 0.5)
    f.vline(3, 6, 27, CHEST[0]); f.vline(28, 6, 27, CHEST[0])
    drawers = [(6, 9), (11, 14), (16, 20), (22, 27)]
    for i, (y0, y1) in enumerate(drawers):
        painted(f, 4, y0, 27, y1, CHEST, 0.55)
        f.hline(4, 27, y0, CHEST[5]) if i else f.hline(4, 27, y0, CHEST[4])
        f.hline(4, 27, y1, CHEST[1])
        if i < 3:
            f.hline(3, 28, y1 + 1, CHEST[0])
        # chrome pull bar
        hy = (y0 + y1) // 2
        f.rect(9, hy, 22, hy + 1, CHROME[3]); f.hline(9, 22, hy, CHROME[5]); f.hline(9, 22, hy + 1, CHROME[1])
        f.px(8, hy, CHROME[0]); f.px(23, hy, CHROME[0]); f.px(8, hy + 1, CHEST[0]); f.px(23, hy + 1, CHEST[0])
    # key lock top right
    f.rect(25, 7, 26, 8, BRASS[3]); f.px(25, 7, BRASS[5]); f.px(26, 8, BRASS[0]); f.px(25, 8, (20, 20, 24))
    # label slot
    f.rect(5, 7, 7, 8, (232, 228, 214)); f.hline(5, 7, 8, (190, 184, 170))
    scuff(f, __import__("random").Random(3), CHEST, 5, (5, 7, 27, 27), -1)
    # side: panel with a recessed handle and bottom stiffener
    s = new(CHEST[3])
    painted(s, 0, 0, 31, 31, CHEST, 0.5)
    brushed(s, 2, 2, 29, 5, CHROME, 6, level=0.6)
    s.hline(2, 29, 2, CHROME[5]); s.hline(2, 29, 5, CHROME[0])
    painted(s, 3, 6, 28, 27, CHEST, 0.5)
    frame_rect(s, 6, 9, 25, 24, CHEST)
    s.hline(6, 25, 9, CHEST[0]); s.vline(6, 9, 24, CHEST[0]); s.hline(6, 25, 24, CHEST[5]); s.vline(25, 9, 24, CHEST[5])
    # handle bar mount
    s.rect(2, 13, 29, 14, CHEST[1]) if False else None
    for (x, y) in ((8, 11), (23, 11), (8, 22), (23, 22)):
        s.px(x, y, CHROME[4]); s.px(x + 1, y + 1, CHEST[0])
    # top: rubber mat with a spanner and a screwdriver laid on it
    t = new(RUBB[2])
    n = fbm(N, 91)
    for y in range(32):
        for x in range(32):
            t.px(x, y, RUBB[1] if n[y, x] < 0.4 else RUBB[2])
    for x in range(0, 32, 2):
        for y in range(0, 32, 2):
            t.px(x, y, RUBB[3])
    brushed(t, 0, 0, 31, 1, CHROME, 8, level=0.6); brushed(t, 0, 30, 31, 31, CHROME, 9, level=0.6)
    t.hline(0, 31, 0, CHROME[5]); t.vline(0, 0, 31, CHROME[4]); t.vline(31, 0, 31, CHROME[1]); t.hline(0, 31, 31, CHROME[0])
    # spanner
    for x in range(8, 22):
        t.px(x, 14, CHROME[4]); t.px(x, 15, CHROME[3]); t.px(x, 16, CHROME[1])
    t.rect(5, 12, 8, 18, CHROME[3])
    t.rect(6, 14, 7, 16, RUBB[0]) ; t.px(5, 12, CHROME[5]); t.px(8, 18, CHROME[0])
    t.rect(22, 12, 25, 18, CHROME[3]); t.rect(22, 14, 24, 16, RUBB[0]); t.px(22, 12, CHROME[5]); t.px(25, 18, CHROME[0])
    # screwdriver with a yellow handle
    for x in range(9, 20):
        t.px(x, 23, CHROME[3]); t.px(x, 24, CHROME[1])
    t.rect(20, 22, 27, 25, (234, 190, 40)); t.hline(20, 27, 22, (252, 228, 120)); t.hline(20, 27, 25, (160, 120, 24))
    t.px(23, 23, (160, 120, 24)); t.px(25, 23, (160, 120, 24))
    # castor / feet texture (dark rubber on steel)
    k = new(RUBB[1])
    k.rect(0, 0, 31, 31, RUBB[2]); k.hline(0, 31, 0, RUBB[4]); k.vline(0, 0, 31, RUBB[3]); k.vline(31, 0, 31, RUBB[0]); k.hline(0, 31, 31, RUBB[0])
    return {"tool_chest_front": f, "tool_chest_side": s, "tool_chest_top": t, "tool_chest_foot": k}


def chest_model():
    body = {"north": "front", "south": "side", "east": "side", "west": "side", "up": "top", "down": "side"}
    top = dict(body)
    foot = {k: "foot" for k in ("north", "south", "east", "west", "up", "down")}
    els = [
        el((1.5, 2, 3, 14.5, 13, 14), body),
        el((1, 13, 3, 15, 15, 14), {"north": "front", "south": "side", "east": "side", "west": "side", "up": "top", "down": "side"}),
        el((1, 1.5, 3.5, 15, 2, 13.5), {k: "foot" for k in ("north", "south", "east", "west", "up", "down")}),
    ]
    # castors
    for (x, z) in ((2, 4), (12, 4), (2, 11), (12, 11)):
        els.append(el((x, 0, z, x + 2, 1.6, z + 2), foot))
    # side pull handles
    h = {k: "foot" for k in ("north", "south", "east", "west", "up", "down")}
    els.append(el((1, 8, 6, 1.5, 9, 11), {k: ("front", (10, 3, 12, 5)) for k in ("north", "south", "east", "west", "up", "down")}))
    els.append(el((14.5, 8, 6, 15, 9, 11), {k: ("front", (10, 3, 12, 5)) for k in ("north", "south", "east", "west", "up", "down")}))
    return {"parent": "minecraft:block/block", "textures": {"front": "golfgti:block/tool_chest_front", "side": "golfgti:block/tool_chest_side",
                                                          "top": "golfgti:block/tool_chest_top", "foot": "golfgti:block/tool_chest_foot",
                                                          "particle": "golfgti:block/tool_chest_side"}, "elements": els}
