"""32x32 item icons for the workshop and garage items, drawn with the shared pixel-art toolkit."""
import math

import numpy as np

from pixelart import (erode as erode_, INK, Sprite, WHITE, cyl, ellipse_mask, hexc, line_mask, lin, mix, poly_mask, ramp, rect_mask,
                      shift, sphere, tone)

S = 32

STEEL = ramp((150, 156, 168), 5)
DARKSTEEL = ramp((84, 90, 104), 5)
RUBBER = ramp((60, 66, 80), 5)
RED = ramp((196, 40, 36), 5)
BLACKP = ramp((44, 48, 60), 5)
BRASS = ramp((200, 160, 60), 5)


def car_key():
    sp = Sprite()
    X, Y = sp.X, sp.Y
    blade = poly_mask(S, S, [(15, 19), (19, 15), (30, 26), (30, 30), (26, 30)])
    sp.fill(blade, STEEL, 0.78 - np.clip((X - Y + 4) / 8.0, 0, 1) * 0.3 + (Y - X < 0) * 0.12)
    sp.paint(line_mask(S, S, [(20, 17), (29, 26)], 1) & blade, STEEL[1])
    sp.paint(line_mask(S, S, [(20, 16), (29, 25)], 1) & blade, STEEL[4])
    cuts = np.zeros_like(blade)
    for (x0, x1, d) in ((18, 19, 2), (21, 22, 3), (24, 25, 2)):
        for x in range(x0, x1 + 1):
            for y in range(x + 4 - d + 1, x + 6):
                if 0 <= y < S:
                    cuts[y, x] = True
    sp.a[blade & cuts] = 0
    collar = poly_mask(S, S, [(12, 15), (17, 11), (21, 16), (16, 21)])
    sp.fill(collar, BRASS, lin(sp, 13, 12, 21, 19) * 0.9 + 0.05)
    sp.paint(collar & (X + Y > 33), BRASS[1])
    plastic = ramp((70, 78, 102), 6)
    fob = rect_mask(S, S, (1, 1, 19, 19), 8)
    sp.fill(fob, plastic, 0.42 + 0.0 * X)
    bevel = fob & ~erode_(fob)
    sp.paint(bevel & (X + Y < 21), plastic[4])
    sp.paint(bevel & (X + Y >= 21), plastic[0])
    face = erode_(fob)
    sp.paint(face & ~erode_(face) & (X + Y > 21), plastic[1])
    sp.paint(face & ~erode_(face) & (X + Y <= 21), plastic[3])
    sp.fill(erode_(face), plastic, 0.46 - 0.18 * np.clip((X + Y - 14) / 20.0, 0, 1))
    # chrome trim ring
    sp.paint(ellipse_mask(S, S, (3, 3, 6, 6)), (20, 22, 28))
    sp.paint(ellipse_mask(S, S, (3, 3, 6, 6)) & (X + Y < 9), (46, 50, 64))
    sp.paint(ellipse_mask(S, S, (4, 4, 5, 5)), (10, 11, 14))
    btn = ellipse_mask(S, S, (6, 7, 15, 16))
    sp.fill(btn, STEEL, sphere(sp, 10.5, 11.5, 5.2) * 0.9 + 0.1)
    inner = ellipse_mask(S, S, (8, 9, 13, 14))
    sp.fill(inner, plastic, 0.2 + 0.25 * (X + Y < 21))
    sp.rect(9, 12, 12, 13, STEEL[3])
    sp.px(10, 11, STEEL[3]); sp.px(11, 11, STEEL[3])
    sp.rect(13, 3, 15, 4, (214, 54, 48)); sp.px(13, 3, (255, 160, 130))
    sp.rect(15, 5, 17, 6, (56, 124, 224)); sp.px(15, 5, (160, 208, 255))
    for (x, y, c) in ((3, 9, 5), (3, 10, 5), (3, 11, 4), (3, 12, 4), (4, 13, 3), (5, 14, 3)):
        sp.px(x, y, plastic[c])
    sp.outline()
    return sp


def _bar(sp, p0, p1, w, rmp, caps=True):
    m = line_mask(S, S, [p0, p1], w)
    sp.fill(m, rmp, cyl(sp, p0, p1, w))
    return m


def wheel_face(sp, cx, cy, R, tyre_rmp=None):
    """A front view of an alloy wheel with its tyre, drawn into sp."""
    tyre_rmp = tyre_rmp or RUBBER
    outer = ellipse_mask(S, S, (cx - R, cy - R, cx + R, cy + R))
    d = np.hypot(sp.X - cx + 0.0, sp.Y - cy + 0.0)
    ang = np.arctan2(sp.Y - cy, sp.X - cx)
    sp.fill(outer, tyre_rmp, np.clip(0.28 + 0.18 * (1 - np.abs(d - R * 0.82) / (R * 0.2)) +
                                     0.22 * np.clip(-(np.cos(ang + 2.4)), 0, 1), 0, 1), dither=0.2)
    tread = outer & (d > R - 1.8)
    seg = (np.floor((ang + np.pi) / (2 * np.pi) * 28) % 2 == 0)
    sp.fill(tread, tyre_rmp, np.where(seg, 0.1, 0.35))
    shoulder = outer & (d > R - 3.4) & (d <= R - 1.8)
    sp.fill(shoulder, tyre_rmp, 0.55 - 0.35 * np.clip(np.cos(ang + 2.4) * -1 + 0.2, 0, 1) * 0 + 0.0 + 0.2 * np.clip(-np.cos(ang + 2.4), 0, 1))
    # sidewall lettering ticks
    for k in range(10):
        a = math.radians(210 + k * 7)
        x = int(round(cx + math.cos(a) * (R * 0.80)))
        y = int(round(cy + math.sin(a) * (R * 0.80)))
        sp.px(x, y, tyre_rmp[3])
    rim_r = R * 0.64
    rim = ellipse_mask(S, S, (cx - rim_r, cy - rim_r, cx + rim_r, cy + rim_r))
    sp.fill(rim, ramp((30, 34, 44), 5), 0.15 + 0.2 * np.clip(d / rim_r, 0, 1))
    # brake disc glimpse
    disc = rim & (d > rim_r * 0.42) & (d < rim_r * 0.82)
    sp.fill(disc, DARKSTEEL, 0.25 + 0.25 * np.clip(-np.cos(ang + 2.4), 0, 1))
    # rim lip
    lip = rim & (d > rim_r - 1.6)
    sp.fill(lip, STEEL, 0.45 + 0.5 * np.clip(-np.cos(ang + 2.4), 0, 1) ** 0.8, dither=0.0)
    sp.paint(rim & (d > rim_r - 2.7) & (d <= rim_r - 1.6), DARKSTEEL[1])
    # five twin spokes
    for k in range(5):
        a = math.radians(-90 + k * 72)
        for off in (-0.16, 0.16):
            aa = a + off
            p0 = (cx + math.cos(aa) * 2.0, cy + math.sin(aa) * 2.0)
            p1 = (cx + math.cos(a + off * 1.6) * (rim_r - 1.2), cy + math.sin(a + off * 1.6) * (rim_r - 1.2))
            m = line_mask(S, S, [p0, p1], 2) & rim
            sp.fill(m, STEEL, cyl(sp, p0, p1, 2.4) * 0.8 + 0.12)
    hub = ellipse_mask(S, S, (cx - 3, cy - 3, cx + 3, cy + 3))
    sp.fill(hub, STEEL, sphere(sp, cx, cy, 3.6) * 0.9 + 0.1)
    sp.paint(ellipse_mask(S, S, (cx - 1, cy - 1, cx + 1, cy + 1)), (34, 80, 170))
    sp.px(cx - 1, cy - 1, (120, 170, 240))
    for k in range(5):
        a = math.radians(-54 + k * 72)
        sp.px(int(round(cx + math.cos(a) * 2.6 - 0.2)), int(round(cy + math.sin(a) * 2.6 - 0.2)), DARKSTEEL[0])
    return outer


def spare_wheel():
    sp = Sprite()
    wheel_face(sp, 15.5, 15.5, 14.0)
    sp.outline()
    return sp


def tyre_set():
    sp = Sprite()
    X, Y = sp.X, sp.Y
    tyre = ramp((74, 80, 98), 6)
    cx, rx, ey = 15.5, 13, 4
    centers = [6, 11, 16, 21]
    for k in range(3, -1, -1):
        yc = centers[k]
        bot = yc + 5
        lowedge = ellipse_mask(S, S, (cx - rx, bot - ey, cx + rx - 1, bot + ey))
        body = rect_mask(S, S, (cx - rx, yc, cx + rx - 1, bot)) | lowedge | ellipse_mask(S, S, (cx - rx, yc - ey, cx + rx - 1, yc + ey))
        u = (X - (cx - rx)) / (2 * rx)
        t = np.clip(0.66 - np.abs(u - 0.2) * 1.1 - (u > 0.65) * 0.12, 0.05, 1)
        sp.fill(body, tyre, t)
        phi = np.arcsin(np.clip((X - cx + 0.5) / rx, -1, 1))
        stripe = (np.floor((phi / np.pi + 0.5) * 12 + (k % 2) * 0.5) % 2 == 0)
        sp.fill(body & stripe & (Y > yc + 1) & ((Y <= bot) | lowedge), tyre, np.clip(t - 0.28, 0, 1))
        sp.fill(body & (Y == yc + 1), tyre, np.clip(t + 0.22, 0, 1))
        arc = lowedge & ~ellipse_mask(S, S, (cx - rx + 1, bot - ey, cx + rx - 2, bot + ey - 1)) & (Y >= bot)
        sp.paint(arc, tyre[0])
    yc = centers[0]
    top_e = ellipse_mask(S, S, (cx - rx, yc - ey, cx + rx - 1, yc + ey))
    sp.fill(top_e, tyre, np.clip(0.52 - ((X - cx) ** 2 / rx ** 2 + (Y - yc) ** 2 / ey ** 2) * 0.1 + 0.2 * (X < cx), 0.06, 1))
    ring_o = ellipse_mask(S, S, (cx - rx + 1, yc - ey + 1, cx + rx - 2, yc + ey - 1))
    sp.paint(top_e & ~ring_o & (Y < yc), tyre[3])
    sp.paint(top_e & ~ring_o & (Y < yc) & (X > cx + 3), tyre[2])
    hole = ellipse_mask(S, S, (cx - 6, yc - 2, cx + 5, yc + 2))
    sp.paint(hole, (12, 13, 18))
    sp.paint(hole & (Y <= yc) & (X > cx - 5) & (X < cx + 4), (28, 31, 42))
    bead = ellipse_mask(S, S, (cx - 8, yc - 3, cx + 7, yc + 3)) & ~ellipse_mask(S, S, (cx - 7, yc - 2, cx + 6, yc + 2))
    sp.paint(bead & (Y <= yc + 1), (122, 130, 152))
    sp.paint(bead & (Y <= yc) & (X < cx), (170, 178, 198))
    for x in range(6, 12, 2):
        sp.px(x, yc - 2, (140, 148, 170))
    sp.outline()
    return sp


def brake_pads():
    sp = Sprite()

    def pad(ox, oy, front):
        w, h = 20, 13
        plate = poly_mask(S, S, [(ox + 1, oy + 3), (ox + 4, oy + 1), (ox + 16, oy + 1), (ox + 19, oy + 3), (ox + 19, oy + h), (ox + 1, oy + h)])
        sp.fill(plate, STEEL, np.clip(0.75 - (sp.Y - oy) * 0.035, 0, 1) - (sp.X > ox + 15) * 0.08)
        # ears with slotted holes
        for ex in (ox - 1, ox + 19):
            ear = rect_mask(S, S, (ex, oy + 4, ex + 1, oy + 8))
            sp.fill(ear, STEEL, 0.55)
        sp.px(ox, oy + 6, DARKSTEEL[0]); sp.px(ox + 20, oy + 6, DARKSTEEL[0])
        # friction material
        fr = poly_mask(S, S, [(ox + 3, oy + 5), (ox + 5, oy + 3), (ox + 15, oy + 3), (ox + 17, oy + 5), (ox + 17, oy + h - 2), (ox + 3, oy + h - 2)])
        sp.fill(fr, ramp((84, 78, 82), 5), 0.4 - 0.28 * (sp.Y - oy - 3) / 8.0 + 0.1 * (sp.X < ox + 10), dither=0.0)
        rnd = np.random.RandomState(ox * 31 + oy)
        for _ in range(7):
            x = ox + rnd.randint(4, 17)
            y = oy + rnd.randint(4, h - 2)
            if fr[y, x]:
                sp.px(x, y, (150, 144, 150))
        # centre groove and chamfer highlight
        sp.vline(ox + 10, oy + 3, oy + h - 2, (38, 30, 28))
        sp.hline(ox + 5, ox + 15, oy + 3, (160, 156, 164))
        sp.hline(ox + 3, ox + 17, oy + h - 2, (44, 36, 34))
        # steel edge below the friction
        sp.hline(ox + 1, ox + 19, oy + h, DARKSTEEL[2])
        return plate

    pad(9, 2, False)
    pad(2, 15, True)
    sp.outline()
    return sp


def coolant():
    sp = Sprite()
    liquid = ramp((30, 168, 214), 5)
    plastic = ramp((214, 226, 238), 5)
    # handle
    h = rect_mask(S, S, (22, 8, 29, 20), 3)
    hh = rect_mask(S, S, (24, 11, 27, 17), 1)
    sp.fill(h & ~hh, plastic, 0.35 + 0.3 * (sp.X < 25))
    # body
    body = poly_mask(S, S, [(5, 12), (10, 9), (13, 7), (19, 7), (22, 9), (26, 12), (26, 29), (5, 29)]) & ~rect_mask(S, S, (5, 29, 5, 29))
    body = rect_mask(S, S, (5, 10, 24, 29), 3) | poly_mask(S, S, [(7, 9), (11, 6), (18, 6), (22, 9), (22, 12), (7, 12)])
    u = (sp.X - 5) / 19.0
    level = 13
    fill = np.where(sp.Y >= level, 0.0, 1.0)
    cyl_t = np.clip(0.62 - np.abs(u - 0.22) * 1.0 - (u > 0.7) * 0.18, 0.05, 1)
    sp.fill(body & (sp.Y < level), plastic, cyl_t * 0.9 + 0.1)
    sp.fill(body & (sp.Y >= level), liquid, cyl_t * 0.95 + 0.05, dither=0.25)
    sp.hline(6, 23, level, liquid[4])
    sp.hline(6, 23, level - 1, plastic[4])
    # shoulder ridge
    sp.hline(8, 21, 11, plastic[1])
    # cap
    cap = rect_mask(S, S, (11, 1, 18, 6), 1)
    sp.fill(cap, ramp((200, 40, 40), 5), 0.3 + 0.5 * (sp.X < 14) - 0.1 * (sp.X > 16))
    for x in (12, 14, 16):
        sp.vline(x, 2, 5, tone((200, 40, 40), -0.5))
    sp.hline(10, 19, 6, STEEL[1])
    # label
    sp.rect(7, 17, 22, 27, (238, 240, 244))
    sp.hline(7, 22, 27, (170, 180, 196))
    sp.vline(22, 17, 27, (190, 198, 212))
    sp.rect(7, 17, 22, 19, (24, 96, 176))
    sp.hline(7, 22, 17, (60, 140, 220))
    for x in range(9, 21, 2):
        sp.px(x, 18, (210, 232, 250))
    # snowflake / thermometer glyph
    c = (22, 120, 190)
    for (x, y) in ((11, 22), (11, 23), (11, 24), (10, 23), (12, 23), (10, 22), (12, 24), (12, 22), (10, 24), (11, 21), (11, 25)):
        sp.px(x, y, c)
    sp.px(11, 23, (150, 214, 240))
    for x0, x1, y in ((14, 20, 21), (14, 19, 23), (14, 18, 25)):
        sp.hline(x0, x1, y, (88, 100, 120))
    # highlights on the glass of the plastic
    sp.vline(7, 14, 15, liquid[4]) if False else None
    sp.vline(6, 21, 27, liquid[3])
    sp.outline()
    return sp


def fuel_canister():
    sp = Sprite()
    red = ramp((192, 36, 32), 6)
    body = poly_mask(S, S, [(4, 11), (6, 9), (26, 9), (28, 11), (28, 29), (4, 29)])
    u = (sp.X - 4) / 24.0
    v = (sp.Y - 9) / 20.0
    sp.fill(body, red, np.clip(0.62 - u * 0.28 - v * 0.2, 0.04, 1), dither=0.0)
    # pressed top and bottom frames
    sp.hline(5, 27, 11, red[4])
    sp.hline(5, 27, 12, red[1])
    sp.hline(5, 27, 27, red[1])
    sp.hline(5, 27, 28, red[0])
    sp.vline(5, 12, 27, red[4]); sp.vline(6, 12, 27, red[3])
    sp.vline(27, 12, 28, red[0]); sp.vline(26, 12, 27, red[1])
    # the embossed X, a shadow line with a highlight beside it
    for k in range(0, 14):
        x1, y1 = 8 + k, 13 + k
        x2, y2 = 24 - k, 13 + k
        if 8 <= x1 <= 24 and y1 <= 26:
            sp.px(x1, y1, red[0]); sp.px(x1, y1 - 1, red[5])
            sp.px(x2, y2, red[0]); sp.px(x2, y2 - 1, red[5])
    # carrying handle with an opening
    handle = rect_mask(S, S, (6, 2, 17, 9), 1)
    open_ = rect_mask(S, S, (9, 4, 14, 8))
    sp.fill(handle & ~open_, red, np.clip(0.6 - v * 0 - (sp.Y - 2) * 0.04, 0, 1))
    sp.hline(7, 16, 2, red[5])
    sp.vline(6, 3, 8, red[4])
    sp.vline(17, 3, 9, red[1])
    # spout and cap
    spout = rect_mask(S, S, (20, 5, 26, 9))
    sp.fill(spout, ramp((60, 62, 70), 5), np.clip(0.7 - (sp.X - 20) * 0.1, 0.1, 1))
    cap = rect_mask(S, S, (20, 3, 26, 5), 1)
    sp.fill(cap, ramp((236, 190, 40), 5), np.clip(0.9 - (sp.X - 20) * 0.1, 0.1, 1))
    sp.hline(21, 25, 3, (255, 232, 140))
    # fuel drop label
    sp.rect(11, 17, 20, 23, (240, 232, 200))
    sp.hline(11, 20, 23, (196, 186, 150))
    sp.vline(20, 17, 23, (214, 204, 170))
    sp.px(15, 18, red[1]); sp.px(16, 18, red[1])
    sp.rect(15, 19, 16, 20, red[2])
    sp.px(14, 21, red[2]); sp.px(17, 21, red[2]); sp.rect(15, 21, 16, 22, red[1])
    sp.outline()
    return sp


def tow_rope():
    sp = Sprite()
    rope = ramp((200, 158, 88), 6)
    X, Y = sp.X, sp.Y
    cx, cy = 11.5, 11.5
    d = np.hypot(X - cx, Y - cy)
    ang = np.arctan2(Y - cy, X - cx)
    light = np.clip(-np.cos(ang + 2.3), -1, 1)
    rings = [(7.9, 11.4), (4.6, 7.9), (2.4, 4.6)]
    for ri, (r0, r1) in enumerate(rings):
        m = (d >= r0) & (d < r1)
        mid = (r0 + r1) / 2
        across = np.clip((d - mid) / ((r1 - r0) / 2), -1, 1)
        twist = ((ang * mid + (d - mid) * 1.1) / 3.4 + ri * 0.3) % 1.0
        t = 0.66 - 0.16 * across ** 2 + 0.08 * light * (1 - np.abs(across))
        t = np.where(twist < 0.5, t + 0.22, t - 0.2)
        sp.fill(m, rope, np.clip(t, 0.04, 1))
        sp.fill(m & (d >= r1 - 1.0), rope, 0.06)
        if ri == 2:
            sp.fill(m & (d < r0 + 0.9), rope, 0.1)
    sp.a[d < 2.4] = 0
    tail = line_mask(S, S, [(17, 17), (21, 21)], 3)
    sp.fill(tail & (d > 10.0), rope, 0.6 + 0.2 * (((X + Y) % 4) < 2) - 0.2 * (X > 20))
    sp.fill(tail & (d > 10.0) & (Y - X > 1.5), rope, 0.18)
    eye = ellipse_mask(S, S, (19, 19, 25, 25))
    sp.fill(eye, STEEL, sphere(sp, 22, 22, 3.6) * 0.9 + 0.1)
    sp.a[ellipse_mask(S, S, (21, 21, 23, 23))] = 0
    shank = rect_mask(S, S, (21, 24, 23, 28))
    sp.fill(shank, STEEL, 0.85 - 0.4 * (X - 21) / 2.0)
    hook = line_mask(S, S, [(22, 27), (24, 29), (27, 29), (29, 27), (29, 24)], 3)
    sp.fill(hook, STEEL, 0.9 - 0.25 * (Y - 24) / 5.0 - 0.3 * (X > 27) - 0.1 * (X < 25) * 0)
    sp.px(29, 24, STEEL[4]); sp.px(28, 24, STEEL[3])
    sp.rect(20, 18, 21, 19, BRASS[2]); sp.px(20, 18, BRASS[4])
    sp.outline()
    return sp


def owners_manual():
    sp = Sprite()
    cover = ramp((40, 66, 128), 6)
    # page block shows to the right and below
    pages = poly_mask(S, S, [(24, 4), (28, 4), (28, 29), (7, 29), (7, 27), (24, 27)])
    sp.fill(pages, ramp((238, 232, 214), 5), 0.75)
    for y in range(5, 28, 2):
        sp.hline(25, 27, y, (206, 198, 178))
    for x in range(8, 24, 2):
        sp.px(x, 28, (206, 198, 178))
    sp.hline(25, 28, 4, (250, 246, 232))
    # cover
    body = rect_mask(S, S, (3, 1, 24, 27), 1)
    u = (sp.X - 3) / 21.0
    sp.fill(body, cover, np.clip(0.62 - u * 0.32, 0.06, 1) + 0.0)
    # spine
    sp.rect(3, 1, 6, 27, cover[1]); sp.vline(7, 2, 26, cover[4]); sp.vline(3, 2, 26, cover[2])
    sp.vline(6, 1, 27, cover[0])
    # stitching marks on the spine
    for y in (4, 8, 12, 16, 20, 24):
        sp.px(5, y, cover[3]); sp.px(5, y + 1, cover[3])
    # silver stripe and top badge
    sp.hline(9, 22, 4, mix((200, 204, 212), (120, 124, 140), 0.0)); sp.hline(9, 22, 5, (150, 156, 170))
    # car on the cover (hatchback profile)
    sil = ramp((200, 206, 216), 5)
    body_car = poly_mask(S, S, [(9, 15), (10, 13), (12, 11), (16, 10), (19, 11), (21, 14), (22, 15), (22, 17), (9, 17)])
    sp.fill(body_car, sil, np.clip(0.9 - (sp.Y - 10) * 0.1, 0.2, 1))
    sp.paint(poly_mask(S, S, [(13, 12), (16, 11), (18, 12), (19, 14), (13, 14)]), (96, 150, 200))
    sp.vline(16, 11, 14, sil[2])
    sp.px(14, 12, (170, 210, 240)) 
    for wx in (12, 19):
        sp.paint(ellipse_mask(S, S, (wx - 1, 16, wx + 1, 18)), (22, 24, 32))
        sp.px(wx, 17, (140, 144, 156))
    sp.hline(9, 22, 18, cover[0])
    # title lines
    sp.hline(10, 21, 21, (232, 234, 240)); sp.hline(12, 19, 23, (150, 164, 200))
    sp.hline(9, 22, 25, cover[1])
    # ribbon bookmark
    sp.vline(20, 27, 29, (200, 40, 40)); sp.vline(21, 27, 30, (150, 24, 30)); sp.px(20, 30, (200, 40, 40))
    sp.outline()
    return sp


def dealership_sign_icon():
    sp = Sprite()
    for x in (7, 24):
        for y in range(1, 8):
            sp.px(x, y, STEEL[3] if y % 2 else STEEL[1])
        sp.px(x + 1, 3, STEEL[1]); sp.px(x + 1, 5, STEEL[1])
    board = rect_mask(S, S, (2, 7, 29, 26), 1)
    u = (sp.Y - 7) / 19.0
    sp.fill(board, ramp((30, 80, 190), 6), np.clip(0.8 - u * 0.4 - (sp.X > 24) * 0.1, 0.05, 1))
    frame = board & ~rect_mask(S, S, (4, 9, 27, 24))
    sp.fill(frame, STEEL, np.clip(0.95 - u * 0.5, 0.1, 1) - (sp.X > 26) * 0.2)
    sp.hline(3, 28, 7, STEEL[4])
    font = {"C": ("111", "100", "100", "100", "111"), "A": ("111", "101", "111", "101", "101"),
            "R": ("110", "101", "110", "101", "101"), "S": ("111", "100", "111", "001", "111")}
    x = 14
    for ch in "CARS":
        for r, bits in enumerate(font[ch]):
            for c, b in enumerate(bits):
                if b == "1":
                    sp.px(x + c, 12 + r, (248, 248, 250))
                    sp.px(x + c + 1, 13 + r, (14, 40, 120)) if False else None
        x += 4
    # car silhouette to the left of the word
    for (x0, x1, y) in ((6, 7, 12), (6, 8, 13), (5, 10, 14), (5, 11, 15), (5, 11, 16)):
        sp.hline(x0, x1, y, (214, 44, 50))
    sp.px(7, 13, (170, 214, 244)); sp.px(8, 14, (170, 214, 244)); sp.px(7, 14, (170, 214, 244))
    sp.px(6, 17, (14, 16, 22)); sp.px(10, 17, (14, 16, 22)); sp.px(7, 17, (14, 16, 22)); sp.px(9, 17, (14, 16, 22))
    sp.hline(5, 26, 20, (232, 232, 238))
    sp.hline(5, 26, 21, (214, 40, 46))
    sp.hline(5, 26, 22, (150, 24, 36))
    sp.outline()
    return sp


CLOTH = ramp((226, 222, 208), 5)
LEATHER = ramp((92, 56, 36), 5)


PAPER = ramp((238, 236, 230), 5)
GAUZE = ramp((236, 230, 210), 6)
WEBBING = ramp((96, 108, 72), 5)
ORANGE = ramp((236, 120, 28), 5)
GREEN = ramp((44, 136, 76), 5)
GLASS = ramp((28, 96, 58), 6)
GOLD = ramp((236, 190, 70), 6)
PINK = ramp((236, 70, 150), 5)
LEAD = ramp((128, 134, 148), 5)
COPPER = ramp((184, 104, 58), 5)


def _tube(sp, p0, p1, width):
    """Fields of a straight tube from p0 to p1: u runs 0..1 along it, v -1..1 across it; and d, the unit axis."""
    x0, y0 = p0
    x1, y1 = p1
    length = math.hypot(x1 - x0, y1 - y0)
    dx, dy = (x1 - x0) / length, (y1 - y0) / length
    u = ((sp.X - x0) * dx + (sp.Y - y0) * dy) / length
    v = ((sp.X - x0) * -dy + (sp.Y - y0) * dx) / (width / 2.0)
    return u, v, length, (dx, dy)


def _round_light(v, axis, light=(-0.6, -0.8)):
    """Brightness 0..1 across a round tube, lit from the upper left, its glint a little inside the lit edge."""
    side = 1.0 if (-axis[1] * light[0] + axis[0] * light[1]) > 0 else -1.0
    w = v * side
    return np.clip(0.88 - 0.78 * ((w - 0.34) / 1.34) ** 2, 0, 1)


def _shell(sp, p0, hull, band, tip, slug=False):
    """A 12 gauge shell lying along the up-right diagonal: a brass head with its rim and primer, the plastic hull
    with a printed band, and the crimped mouth (or the slug showing, for a slug shell)."""
    p1 = (p0[0] + 14, p0[1] - 14)
    u, v, length, d = _tube(sp, p0, p1, 8.2)
    light = _round_light(v, d)
    tube = (u >= 0) & (u <= 1) & (np.abs(v) <= 1)
    head = tube & (u < 0.27)
    sp.fill(tube & ~head, hull, light)
    sp.fill(head, BRASS, light)
    # the rim, a little wider than the hull, and a dark groove above it
    u2, v2, _, _ = _tube(sp, p0, p1, 9.8)
    rim = (u2 >= 0) & (u2 <= 0.08) & (np.abs(v2) <= 1)
    sp.fill(rim, BRASS, np.clip(_round_light(v2, d) * 0.85, 0, 1))
    groove = tube & (u >= 0.085) & (u < 0.125)
    sp.fill(groove, BRASS, light * 0.35)
    # the brass ends where the plastic begins, with a bright seam
    seam = tube & (u >= 0.27) & (u < 0.31)
    sp.fill(seam, BRASS, light * 0.5 + 0.4)
    # the printed band
    stripe = tube & (u >= 0.50) & (u < 0.62)
    sp.fill(stripe, band, light * 0.8 + 0.12)
    edge = tube & (((u >= 0.485) & (u < 0.50)) | ((u >= 0.62) & (u < 0.635)))
    sp.fill(edge, hull, light * 0.35)
    # the mouth
    mouth = tube & (u >= 0.90)
    if slug:
        sp.fill(mouth & (u >= 0.90) & (u < 0.94), STEEL, light * 0.7 + 0.1)
        sp.fill(mouth & (u >= 0.94), LEAD, light * 0.9 + 0.1)
    else:
        sp.fill(mouth, tip, light * 0.9)
        for k in (0.935, 0.97):
            sp.fill(tube & (u >= k) & (u < k + 0.016), tip, light * 0.2)
    # the end of the head, seen a little from below: brass with the primer in its middle
    s = u * length
    cap = (((s + 0.4) / 1.9) ** 2 + v ** 2 <= 1.0) & (s < 0.5)
    sp.fill(cap, BRASS, light * 0.5 + 0.35)
    primer = (((s + 0.35) / 1.0) ** 2 + (v / 0.45) ** 2 <= 1.0) & (s < 0.5)
    sp.fill(primer, COPPER, 0.62 + 0.3 * (v < 0))
    return tube | rim | cap


def buckshot_shell():
    """Two red shells with a cream band, lying side by side."""
    sp = Sprite()
    _shell(sp, (13, 28), RED, PAPER, ramp((150, 26, 26), 5))
    _shell(sp, (4, 22), RED, PAPER, ramp((150, 26, 26), 5))
    sp.outline()
    return sp


def slug_shell():
    """Two green shells with the grey of the slug in the mouth."""
    sp = Sprite()
    _shell(sp, (13, 28), GREEN, PAPER, GREEN, slug=True)
    _shell(sp, (4, 22), GREEN, PAPER, GREEN, slug=True)
    sp.outline()
    return sp


def _round(sp, p0, jacket=LEAD):
    """A revolver cartridge along the up-right diagonal: a brass case with its rim, a bullet with a rounded nose."""
    p1 = (p0[0] + 15, p0[1] - 15)
    u, v, length, d = _tube(sp, p0, p1, 5.6)
    light = _round_light(v, d)
    case = (u >= 0) & (u < 0.60) & (np.abs(v) <= 1)
    sp.fill(case, BRASS, light)
    u2, v2, _, _ = _tube(sp, p0, p1, 7.6)
    rim = (u2 >= 0) & (u2 < 0.085) & (np.abs(v2) <= 1)
    sp.fill(rim, BRASS, np.clip(_round_light(v2, d) * 0.9, 0, 1))
    sp.fill(case & (u >= 0.10) & (u < 0.135), BRASS, light * 0.3)                   # the extractor groove
    # the bullet: a touch narrower than the case, with the nose rounded off
    nose = np.where(u > 0.82, np.sqrt(np.clip(1 - ((u - 0.82) / 0.18) ** 2, 0, 1)), 1.0)
    bullet = (u >= 0.60) & (u <= 1.0) & (np.abs(v) <= 0.86 * nose)
    sp.fill(bullet, jacket, np.clip(light * 0.95 + 0.05, 0, 1))
    sp.fill(bullet & (u >= 0.60) & (u < 0.635), BRASS, light * 0.25)                   # the crimp where the case closes on it
    sp.fill(bullet & (u >= 0.68) & (u < 0.70), jacket, light * 0.35)                   # a cannelure
    s = u * length
    cap = (((s + 0.4) / 1.7) ** 2 + (v / 1.0) ** 2 <= 1.0) & (s < 0.4)
    sp.fill(cap, BRASS, light * 0.5 + 0.35)
    primer = (((s + 0.3) / 0.9) ** 2 + (v / 0.5) ** 2 <= 1.0) & (s < 0.4)
    sp.fill(primer, COPPER, 0.7 + 0.2 * (v < 0))


def revolver_round():
    """Two .357 rounds, lead bullets in brass cases, side by side."""
    sp = Sprite()
    _round(sp, (11, 29))
    _round(sp, (3, 23))
    sp.outline()
    return sp


def bandage():
    """A roll of gauze on its side with a paper wrapper printed with a red cross, the loose end hanging with its clip."""
    sp = Sprite()
    # the loose end, hanging from the underside of the roll
    tail = poly_mask(S, S, [(19, 19), (25, 19), (29, 27), (23, 29)])
    tx = np.clip((sp.X - 19) / 10.0, 0, 1)
    sp.fill(tail, GAUZE, 0.78 - 0.4 * tx + 0.1 * ((sp.X + sp.Y) % 4 == 0), dither=0.0)
    sp.fill(tail & ((sp.X + sp.Y) % 4 == 0), GAUZE, 0.42)
    sp.fill(rect_mask(S, S, (24, 25, 28, 27)), STEEL, np.where(sp.Y < 26, 0.9, 0.45))              # the clip
    sp.px(26, 26, DARKSTEEL[1])
    # the roll: a body on its side, the end face a spiral of turns
    body = rect_mask(S, S, (9, 7, 24, 20), 3)
    t = np.clip(0.80 - 0.80 * (((sp.Y - 7) / 13.0 - 0.30) / 1.0) ** 2, 0.04, 1)
    sp.fill(body, GAUZE, t)
    sp.fill(body & ((sp.X + sp.Y) % 4 == 0) & (sp.X > 11), GAUZE, t * 0.55)                          # the weave
    for x in (11, 12):                                                                                  # a shadow where the wrapper stops
        sp.vline(x, 9, 18, GAUZE[1])
    end = ellipse_mask(S, S, (3, 6, 14, 21))
    r = np.hypot((sp.X - 8.5) / 5.5, (sp.Y - 13.5) / 7.5)
    sp.fill(end, GAUZE, np.clip(0.9 - r * 0.25 - 0.2 * ((r * 5.5).astype(int) % 2), 0, 1))
    sp.fill(ellipse_mask(S, S, (8, 12, 9, 15)), DARKSTEEL, 0.1)                                         # the core
    sp.px(8, 12, STEEL[2])
    # the wrapper: white paper round the middle with a red cross
    band = rect_mask(S, S, (14, 7, 20, 20))
    sp.fill(band, PAPER, np.clip(0.88 - 0.55 * (((sp.Y - 7) / 13.0 - 0.3)) ** 2 * 3, 0.1, 1))
    sp.vline(14, 7, 20, PAPER[1])
    sp.vline(20, 7, 20, PAPER[0])
    for x0, x1, y0, y1 in ((16, 18, 10, 17), (15, 19, 12, 15)):
        sp.rect(x0, y0, x1, y1, RED[2])
    sp.rect(16, 10, 17, 17, RED[3])
    sp.rect(15, 12, 19, 13, RED[3])
    sp.hline(15, 19, 15, RED[1])
    sp.outline()
    return sp


def tourniquet():
    """A black webbing strap in a loop with a steel buckle, the windlass rod across it with its clip, and the orange pull tab."""
    sp = Sprite()
    ring = ellipse_mask(S, S, (3, 5, 28, 28)) & ~ellipse_mask(S, S, (9, 11, 22, 22))
    r = np.hypot((sp.X - 15.5) / 12.5, (sp.Y - 16.5) / 11.5)
    shade_ring = np.clip(0.75 - (r - 0.55) * 0.9 - 0.25 * ((sp.X + sp.Y) > 36) + 0.15 * ((sp.X + sp.Y) < 22), 0.05, 1)
    sp.fill(ring, WEBBING, shade_ring)
    for k in range(0, 60, 3):                                                                           # the weave and stitching
        sp.fill(ring & ((sp.X * 2 + sp.Y) % 7 == k % 7) & (sp.X + sp.Y > 0), WEBBING, shade_ring * 0.55)
    # the buckle at the left of the loop
    sp.rect(2, 14, 8, 22, STEEL[2])
    sp.rect(3, 15, 7, 21, DARKSTEEL[0])
    sp.hline(2, 8, 14, STEEL[4]); sp.vline(2, 14, 22, STEEL[3]); sp.hline(2, 8, 22, DARKSTEEL[2])
    sp.hline(3, 7, 18, STEEL[3])
    # the orange tab sewn across the strap at the bottom, with its dashes of print
    tab = rect_mask(S, S, (11, 23, 20, 27), 1)
    sp.fill(tab, ORANGE, np.clip(0.95 - (sp.Y - 23) * 0.18, 0, 1))
    sp.hline(12, 19, 23, ORANGE[4])
    sp.hline(13, 16, 25, ORANGE[1]); sp.hline(18, 19, 25, ORANGE[1])
    # the windlass: a light rod through the loop, a black clip holding its far end, a cap on its upper end
    u, v, length, d = _tube(sp, (6, 28), (27, 5), 4.2)
    rod = (u >= 0) & (u <= 1) & (np.abs(v) <= 1)
    sp.fill(rod, PAPER, _round_light(v, d) * 0.9 + 0.05)
    sp.fill(rod & (u >= 0.90), ORANGE, _round_light(v, d))
    sp.fill(rod & (u >= 0.0) & (u < 0.07), PAPER, _round_light(v, d) * 0.5)
    cx, cy = 22, 11
    clip = poly_mask(S, S, [(cx - 3, cy + 3), (cx + 2, cy + 6), (cx + 6, cy + 1), (cx + 1, cy - 2)])
    sp.fill(clip, BLACKP, np.clip(0.75 - lin(sp, cx - 3, cy + 3, cx + 6, cy + 1) * 0.5, 0, 1))
    sp.px(cx, cy + 1, STEEL[3])
    sp.outline()
    return sp


def champagne():
    """A dark green bottle with a gold foil neck, wire cage and cork, a cream label with a pink band."""
    sp = Sprite()
    outline = None
    body = rect_mask(S, S, (8, 14, 23, 30), 3)
    shoulder = poly_mask(S, S, [(8, 16), (13, 10), (18, 10), (23, 16)])
    neck = rect_mask(S, S, (13, 4, 18, 12))
    glass = body | shoulder | (neck & (sp.Y > 11))
    u = (sp.X - 8) / 15.0
    t = np.clip(0.8 - np.abs(u - 0.28) * 1.1 - 0.2 * (u > 0.75), 0.04, 1)
    sp.fill(glass, GLASS, t)
    sp.hline(9, 22, 29, GLASS[0])                                                                      # the base
    sp.hline(10, 21, 28, GLASS[1])
    # glints on the glass
    sp.vline(10, 18, 27, GLASS[5]); sp.vline(11, 19, 22, GLASS[4])
    sp.vline(21, 20, 26, GLASS[3])
    sp.px(14, 11, GLASS[5]); sp.px(14, 12, GLASS[4])
    # the foil: gold down the neck over the shoulder
    foil = poly_mask(S, S, [(13, 4), (18, 4), (19, 13), (21, 15), (10, 15), (12, 13)])
    ft = np.clip(0.85 - np.abs((sp.X - 12) / 7.0) * 0.8, 0.05, 1)
    sp.fill(foil, GOLD, ft)
    sp.hline(11, 20, 15, GOLD[1])
    sp.hline(10, 21, 14, GOLD[2]) if False else None
    for y in (7, 9, 11):
        sp.hline(14, 17, y, GOLD[1])
    # the cork and the wire cage
    sp.fill(rect_mask(S, S, (12, 1, 19, 5), 1), ramp((214, 178, 126), 5), np.clip(0.8 - np.abs((sp.X - 13) / 7.0) * 0.7, 0, 1))
    sp.hline(13, 18, 5, tone((214, 178, 126), -0.5))
    sp.hline(12, 19, 6, STEEL[3]); sp.hline(12, 19, 8, STEEL[2])
    sp.vline(15, 6, 8, STEEL[4]); sp.vline(18, 6, 8, STEEL[1])
    # the label
    sp.rect(10, 19, 21, 26, PAPER[3])
    sp.vline(10, 19, 26, PAPER[2]); sp.vline(21, 19, 26, PAPER[1]); sp.hline(10, 21, 26, PAPER[1])
    sp.hline(10, 21, 19, PAPER[4])
    sp.rect(10, 22, 21, 23, PINK[3])
    sp.hline(10, 21, 22, PINK[4]); sp.hline(10, 21, 23, PINK[2])
    sp.px(15, 20, GOLD[4]); sp.px(16, 20, GOLD[4]); sp.px(15, 21, GOLD[3]); sp.px(16, 21, GOLD[3])      # a crest above the band
    sp.hline(12, 19, 25, tone((120, 100, 90), 0.0))
    sp.hline(13, 18, 24, PAPER[1])
    sp.outline()
    return sp


def _vip_glyphs():
    return {"V": ("1001", "1001", "1001", "0110", "0110"), "I": ("111", "010", "010", "010", "111"), "P": ("1110", "1001", "1110", "1000", "1000")}


def vip_pass():
    """A laminated card in black and gold that says VIP, on a pink lanyard with a clip."""
    sp = Sprite()
    # the lanyard: two straps that meet in a clip
    for (x0, y0), (x1, y1) in (((7, 0), (14, 9)), ((24, 0), (17, 9))):
        m = line_mask(S, S, [(x0, y0), (x1, y1)], 3)
        sp.fill(m, PINK, 0.4 + 0.3 * (sp.X < 15))
        for k in range(0, 12, 3):
            sp.fill(m & ((sp.X + sp.Y * 2) % 6 == k % 6), PINK, 0.85)
    sp.rect(14, 8, 17, 11, STEEL[3])
    sp.rect(15, 9, 16, 10, DARKSTEEL[1])
    sp.hline(14, 17, 8, STEEL[4])
    # the card
    card = rect_mask(S, S, (6, 11, 25, 30), 3)
    sp.fill(card, ramp((46, 28, 66), 5), np.clip(0.55 - lin(sp, 6, 11, 25, 30) * 0.35, 0.05, 1))
    border = card & ~rect_mask(S, S, (8, 13, 23, 28), 1)
    sp.fill(border, GOLD, np.clip(0.9 - lin(sp, 6, 11, 25, 30) * 0.8, 0.05, 1))
    sp.rect(13, 12, 18, 12, ramp((20, 12, 30), 5)[0])                                                  # the slot the clip goes through
    # VIP in pink neon, each letter five rows doubled to make it bold
    glyphs = _vip_glyphs()
    for ch, x0 in (("V", 9), ("I", 14), ("P", 18)):
        for r, row in enumerate(glyphs[ch]):
            for c, bit in enumerate(row):
                if bit == "1":
                    sp.rect(x0 + c, 14 + r * 2, x0 + c, 15 + r * 2, PINK[4] if r < 2 else PINK[3])
    sp.hline(9, 22, 25, GOLD[3])                                                                        # a gold rule under the word
    for x in range(9, 23, 2):                                                                           # a strip of bars
        sp.vline(x, 26, 27, GOLD[2])
    for k in range(3):                                                                                  # the shine of the lamination
        sp.px(22 - k, 13 + k, (206, 196, 236))
    sp.outline()
    return sp


COLLAR_LEATHER = ramp((52, 40, 56), 5)
COLLAR_RED = ramp((176, 36, 52), 5)


def collar():
    """A band of dark leather in a loop, a red stripe along it, a steel ring at the front and a buckle at the side."""
    sp = Sprite()
    ring = ellipse_mask(S, S, (3, 8, 28, 28)) & ~ellipse_mask(S, S, (8, 12, 23, 22))
    r = np.hypot((sp.X - 15.5) / 12.5, (sp.Y - 18.0) / 10.0)
    shade = np.clip(0.8 - (r - 0.5) * 0.9 - 0.25 * ((sp.X + sp.Y) > 40) + 0.15 * ((sp.X + sp.Y) < 24), 0.05, 1)
    sp.fill(ring, COLLAR_LEATHER, shade)
    stripe = ring & (np.hypot((sp.X - 15.5) / 11.0, (sp.Y - 18.0) / 8.7) < 1.0) & (np.hypot((sp.X - 15.5) / 11.0, (sp.Y - 18.0) / 8.7) > 0.8)
    sp.fill(stripe, COLLAR_RED, shade)
    for k in range(0, 60, 3):
        sp.fill(ring & ((sp.X * 2 + sp.Y) % 7 == k % 7) & ~stripe, COLLAR_LEATHER, shade * 0.6)
    # the steel ring hanging at the front, and the buckle at the left
    hang = ellipse_mask(S, S, (12, 22, 20, 30)) & ~ellipse_mask(S, S, (14, 24, 18, 28))
    sp.fill(hang, STEEL, np.clip(0.9 - (sp.Y - 22) * 0.08, 0.2, 1))
    sp.rect(3, 16, 8, 22, STEEL[2])
    sp.rect(4, 17, 7, 21, DARKSTEEL[0])
    sp.hline(3, 8, 16, STEEL[4])
    sp.outline()
    return sp


def leash():
    """A leather strap in a long curve, a loop for the hand at one end and a steel clip at the other."""
    sp = Sprite()
    strap = line_mask(S, S, [(9, 7), (14, 15), (18, 20), (23, 24), (26, 26)], 3)
    sp.fill(strap, COLLAR_LEATHER, np.clip(0.85 - lin(sp, 6, 4, 28, 28) * 0.35 + 0.1 * ((sp.X + sp.Y) % 5 == 0), 0.1, 1))
    loop = ellipse_mask(S, S, (3, 3, 15, 13)) & ~ellipse_mask(S, S, (6, 6, 12, 10))
    sp.fill(loop, COLLAR_LEATHER, np.clip(0.9 - lin(sp, 3, 3, 15, 13) * 0.4, 0.1, 1))
    sp.fill(loop & (sp.X + sp.Y < 14), COLLAR_RED, np.clip(0.9 - lin(sp, 3, 3, 15, 13) * 0.4, 0.1, 1))
    clip = poly_mask(S, S, [(24, 24), (29, 23), (30, 28), (26, 30)])
    sp.fill(clip, STEEL, np.clip(0.95 - lin(sp, 24, 23, 30, 30) * 0.5, 0.1, 1))
    sp.px(28, 26, DARKSTEEL[1])
    sp.outline()
    return sp
