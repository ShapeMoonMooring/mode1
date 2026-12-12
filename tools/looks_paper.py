"""Ledger, warning placard and ransom note of gen_looks.py. Every function returns (sheet, model, display)."""
import math

from looks_core import Model, Sheet, blend, cloth, display, dot, flat, hemp, iron, leather, lerp, line, noise, paper, put, steel, vnoise, wood
from looks_text import scrawl, text, width

OX = (112, 30, 36)


# ---------------------------------------------------------------------------------------------------------------- ledger

def book_cloth(a, base=(30, 36, 34), seed=181):
    """Binding cloth: a weave, worn pale along the edges and corners, a few stains."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            wear = max(0.0, 1.0 - min(x, w - 1 - x, y, h - 1 - y) / 4.0)
            thread = (7 if x % 2 == 0 else -5) + (5 if y % 2 == 0 else -3)
            put(a, x, y, base, thread + (noise(x, y, seed) - 0.5) * 8 + (vnoise(x, y, seed + 1, 8) - 0.5) * 22 + wear * 26)
    for k in range(3):
        cx, cy = noise(k, 1, seed + 6) * w, noise(k, 2, seed + 6) * h
        for y in range(h):
            for x in range(w):
                d = math.hypot(x - cx, (y - cy) * 1.2)
                if 5 < d < 7:
                    blend(a, x, y, (70, 56, 40), 0.35)


def ledger_front(a, seed=182):
    """The front board: cloth with a blind-stamped frame, a paper label with the word LEDGER and a ruled box, a few figures written under it."""
    book_cloth(a, (26, 34, 32), seed)
    h, w = a.shape[:2]
    for x in range(5, w - 5):
        put(a, x, 5, (60, 78, 70))
        put(a, x, h - 6, (60, 78, 70))
    for y in range(5, h - 5):
        put(a, 5, y, (60, 78, 70))
        put(a, w - 6, y, (60, 78, 70))
    lx0, ly0, lx1, ly1 = 6, 14, w - 6, 36
    for y in range(ly0, ly1):
        for x in range(lx0, lx1):
            put(a, x, y, (232, 222, 190), (noise(x, y, seed + 2) - 0.5) * 8 + (vnoise(x, y, seed + 3, 5) - 0.5) * 14)
    for x in range(lx0, lx1):
        put(a, x, ly0, (60, 50, 40))
        put(a, x, ly1 - 1, (60, 50, 40))
    for y in range(ly0, ly1):
        put(a, lx0, y, (60, 50, 40))
        put(a, lx1 - 1, y, (60, 50, 40))
    text(a, lx0 + 3, ly0 + 3, "LEDGER", (150, 30, 34), 1)
    scrawl(a, lx0 + 3, lx1 - 3, ly0 + 13, (30, 30, 70), seed + 4, 3)
    scrawl(a, lx0 + 3, lx1 - 10, ly0 + 18, (30, 30, 70), seed + 5, 3)
    for k in range(3):
        put(a, w - 8 - k * 3, h - 10, (190, 150, 60))


def spine_leather(a, seed=183):
    """A spine of red-brown leather with its raised bands, a gilt title panel, rubbed pale at the head and foot."""
    leather(a, (104, 44, 38), seed, None)
    h, w = a.shape[:2]
    for by in (6, 22, 38, 54):
        if by + 3 < h:
            for x in range(w):
                for k in range(4):
                    put(a, x, by + k, (104, 44, 38), 16 - k * 9)
                put(a, x, by + 4, (30, 14, 12))
    for x in range(2, w - 2):
        for y in range(27, 33):
            put(a, x, y, (176, 140, 62), (noise(x, y, seed + 2) - 0.5) * 10)
    text(a, 3, 28, "L", (60, 40, 20))


def page_edge(a, seed=184, vertical=False):
    """The cut edge of the page block: hundreds of leaves, shown as fine lines, browned with age and soil."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            u = x if vertical else y
            put(a, x, y, (222, 208, 170), (6 if u % 2 == 0 else -6) + (noise(x, y, seed) - 0.5) * 8 - 16 * (vnoise(x, y, seed + 1, 7) - 0.3))


def ledger_page(a, left, seed=185):
    """An open page: faint ruled lines, a margin, columns of names and sums in ink, a rubbed ink thumb-print, brown at the edges."""
    h, w = a.shape[:2]
    paper(a, (234, 222, 186), seed + (0 if left else 7), aged=0.9)
    for y in range(8, h - 3, 6):
        for x in range(2, w - 2):
            put(a, x, y, (150, 170, 190), 0)
    margin = 8 if left else w - 9
    for y in range(2, h - 2):
        put(a, margin, y, (200, 90, 90))
    cols = (w - 30, w - 20, w - 10) if True else ()
    names = ("DAVEY", "MARTA", "OLD ELM", "THE ROSE", "KIEL", "ALDER", "FINCH", "MOSS")
    for i, y in enumerate(range(3, h - 6, 6)):
        text(a, 11 if left else 3, y + 1, names[i % len(names)], (30, 30, 80), 1)
        scrawl(a, w - 26 if left else w - 22, w - 5 if left else w - 3, y + 4, (30, 30, 80), seed + 30 + i, 2)
    cx, cy = (w * 0.3, h * 0.8) if left else (w * 0.7, h * 0.3)
    for y in range(h):
        for x in range(w):
            d = math.hypot(x - cx, y - cy)
            if 3.0 < d < 5.0:
                blend(a, x, y, (110, 84, 52), 0.3)


def protection_ledger(open_=False):
    sh = Sheet()
    sh.add("front", 40, 56, ledger_front)
    sh.add("cloth", 24, 24, book_cloth, (24, 30, 28), 186)
    sh.add("spine", 20, 56, spine_leather)
    sh.add("edge_h", 40, 16, page_edge)
    sh.add("edge_v", 16, 56, page_edge, 187, True)
    sh.add("corner", 16, 16, leather, (96, 40, 34), 188, None, False)
    sh.add("ribbon", 8, 24, lambda a: _ribbon(a))
    sh.add("brass", 8, 8, steel, (196, 158, 70), 189)
    sh.add("pgl", 40, 56, ledger_page, True)
    sh.add("pgr", 40, 56, ledger_page, False)
    sh.add("ink", 8, 8, flat, (30, 30, 36), 0, 190)
    m = Model(sh)
    if not open_:
        # the boards, the spine with its bands, the block of leaves between them, four leather corners, a ribbon hanging from the foot
        m.box((3.0, 1.0, 5.6), (13.0, 15.0, 6.0), "cloth")
        m.box((3.0, 1.0, 10.0), (13.0, 15.0, 10.4), "cloth", {"south": "=front"})
        m.box((2.8, 1.0, 5.6), (3.8, 15.0, 10.4), "spine", {"west": "=spine", "south": "spine", "north": "spine", "up": "spine", "down": "spine"})
        for y in (3.6, 6.6, 9.6, 12.4):
            m.box((2.6, y - 0.3, 5.5), (3.0, y + 0.3, 10.5), "spine")
        m.box((3.8, 1.3, 6.0), (12.7, 14.7, 10.0), "edge_h", {"east": "=edge_v", "up": "edge_h", "down": "edge_h", "south": "edge_h", "north": "edge_h", "west": "edge_h"})
        for (cx, cy) in ((12.0, 14.0), (12.0, 1.0)):
            m.box((cx - 1.4, cy - (1.4 if cy > 7 else 0.0) , 9.8), (cx + 1.2, cy + (0.0 if cy > 7 else 1.4), 10.6), "corner", {"south": "corner", "up": "corner", "down": "corner", "east": "corner"})
        m.trail((8.4, 1.4), [(2.4, 270)], 1.0, (6.4, 6.8), "ribbon")
        m.box((7.9, -1.3, 6.4), (8.4, -0.4, 6.8), "ribbon", rot=("z", 22.5, (8.4, -0.4, 6.6)))
        m.box((8.4, -1.3, 6.4), (8.9, -0.4, 6.8), "ribbon", rot=("z", -22.5, (8.4, -0.4, 6.6)))
        return sh, m, display(gui=(15, -35, 0))
    # open: both boards flat, the left and right leaves with their writing, the ribbon down the gutter
    m.box((0.6, 1.4, 6.2), (8.0, 14.6, 6.7), "cloth")
    m.box((8.0, 1.4, 6.2), (15.4, 14.6, 6.7), "cloth")
    m.box((1.2, 1.9, 6.7), (8.0, 14.1, 7.9), "edge_h", {"south": "=pgl", "west": "edge_v", "up": "edge_h", "down": "edge_h", "north": "edge_h", "east": "edge_h"})
    m.box((8.0, 1.9, 6.7), (14.8, 14.1, 7.9), "edge_h", {"south": "=pgr", "east": "edge_v", "up": "edge_h", "down": "edge_h", "north": "edge_h", "west": "edge_h"})
    m.box((7.6, 1.9, 7.8), (8.4, 14.1, 8.1), "edge_h", {"south": "edge_h"})
    m.box((12.6, 1.9, 7.9), (14.8, 3.8, 8.3), "edge_h", {"south": "pgr"}, rot=("z", 22.5, (14.8, 1.9, 8.1)))
    m.box((1.2, 1.9, 7.9), (8.0, 14.1, 8.1), "edge_h", {"south": "=pgl"})
    m.box((0.6, 1.4, 6.7), (1.0, 14.6, 7.9), "cloth")
    m.box((15.0, 1.4, 6.7), (15.4, 14.6, 7.9), "cloth")
    m.box((0.6, 1.2, 6.2), (15.4, 1.6, 7.9), "cloth")
    m.box((0.6, 14.4, 6.2), (15.4, 14.8, 7.9), "cloth")
    m.box((7.9, 0.2, 8.1), (8.5, 14.1, 8.3), "ribbon")
    m.box((7.9, -1.0, 8.1), (8.5, 0.5, 8.3), "ribbon")
    return sh, m, display(gui=(15, -30, 0))


def _ribbon(a, seed=191):
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, (156, 26, 38), 10 * math.sin(x * 1.6) + (noise(x, y, seed) - 0.5) * 8 + (-14 if x in (0, w - 1) else 0))


# ---------------------------------------------------------------------------------------------------------------- placard

def painted_board(a, seed=201):
    """Three rough planks, the paint of a warning across them in red with runs below the letters, nail heads, splits and stains."""
    h, w = a.shape[:2]
    wood(a, (120, 92, 60), seed, vertical=False, planks=0, dark=0.15)
    for y in (10, 20):
        for x in range(w):
            put(a, x, y, (50, 34, 22), 0)
            put(a, x, y + 1, (140, 108, 70), 0)
    for y in range(h):
        put(a, 0, y, (60, 42, 26))
        put(a, w - 1, y, (60, 42, 26))
    ink = (176, 24, 28)
    x = (w - width("THIEF", 2, 1)) // 2
    text(a, x, 2, "THIEF", ink, 2, 1)
    x = (w - width("PAY UP", 1, 1)) // 2
    text(a, (w - width("PAY UP", 1, 1)) // 2, 23, "PAY UP", (170, 30, 30), 1, 1)
    for k in range(6):
        px = 4 + int(noise(k, 2, seed) * (w - 8))
        for y in range(12, 12 + 2 + int(noise(k, 3, seed) * 4)):
            put(a, px, y, ink, -10)
    for (nx, ny) in ((3, 4), (w - 4, 4), (3, h - 5), (w - 4, h - 5)):
        dot(a, nx, ny, 1.6, (70, 74, 84))


def warning_placard():
    sh = Sheet()
    sh.add("board", 48, 32, painted_board)
    for i in range(3):
        sh.alias("p%d" % i, "board", 0, i * 10 if i < 2 else 20, 48, 10 if i < 2 else 12)
    sh.add("end", 16, 12, wood, (96, 72, 46), 202, False, 0, 0.3)
    sh.add("back", 24, 24, wood, (92, 68, 42), 203, False, 0, 0.3)
    sh.add("cord", 24, 4, hemp, (176, 140, 90), 204)
    sh.add("nail", 8, 8, steel, (120, 124, 134), 205)
    m = Model(sh)
    E = {"east": "end", "west": "end", "up": "end", "down": "end", "north": "back"}
    m.box((2.1, 5.3, 7.5), (13.9, 8.9, 8.7), "p0", dict(E, south="=p0"))
    m.box((2.4, 2.8, 7.6), (13.6, 5.4, 8.8), "p1", dict(E, south="=p1"))
    m.box((2.2, 0.9, 7.5), (13.8, 2.9, 8.7), "p2", dict(E, south="=p2"))
    m.box((3.6, 1.1, 6.8), (4.8, 8.7, 7.5), "back")
    m.box((11.2, 1.1, 6.8), (12.4, 8.7, 7.5), "back")
    for (nx, ny) in ((3.2, 7.9), (12.8, 7.9), (3.2, 1.9), (12.8, 1.9)):
        m.box((nx - 0.3, ny - 0.3, 8.7), (nx + 0.3, ny + 0.3, 8.95), "nail")
    m.box((3.3, 9.1, 7.6), (4.3, 9.3, 8.4), "cord")
    m.box((11.7, 9.1, 7.6), (12.7, 9.3, 8.4), "cord")
    m.box((7.1, 12.0, 7.6), (7.5, 13.2, 8.4), "cord", rot=("z", -22.5, (7.3, 12.6, 8.0)))
    m.box((8.5, 12.0, 7.6), (8.9, 13.2, 8.4), "cord", rot=("z", 22.5, (8.7, 12.6, 8.0)))
    m.trail((3.3, 8.7), [(6.5, 45)], 0.6, (7.7, 8.3), "cord")
    m.trail((12.7, 8.7), [(6.5, 135)], 0.6, (7.7, 8.3), "cord")
    m.box((7.4, 13.0, 7.5), (8.6, 14.2, 8.5), "cord")
    m.box((7.0, 14.0, 7.7), (9.0, 14.5, 8.3), "cord", rot=("z", 22.5, (8, 14.2, 8)))
    m.box((6.9, 14.1, 7.7), (9.1, 14.6, 8.3), "cord", rot=("z", -22.5, (8, 14.2, 8)))
    for x in (3.3, 12.7):
        m.box((x - 0.6, 8.1, 7.3), (x + 0.6, 9.3, 8.9), "cord")
    return sh, m, display(gui=(12, -24, 0))


# ---------------------------------------------------------------------------------------------------------------- ransom note

def note_sheet(a, seed=211):
    """A sheet torn from a pad with letters cut out of magazines, each pasted on a scrap of its own colour a little crooked, with glue shining at the edges, a crease and a coffee ring."""
    h, w = a.shape[:2]
    paper(a, (238, 230, 208), seed, aged=0.5)
    tiles = [((214, 48, 44), (250, 240, 230)), ((26, 26, 32), (244, 222, 120)), ((240, 214, 90), (40, 30, 60)), ((52, 104, 172), (250, 250, 250)),
             ((238, 238, 232), (170, 30, 40)), ((70, 140, 84), (250, 244, 214)), ((200, 160, 120), (40, 26, 20))]
    rows = ["PAY", "NOW", "5000"]
    from looks_text import GLYPHS
    for r, word in enumerate(rows):
        for i, ch in enumerate(word):
            bg, fg = tiles[(r * 3 + i * 2 + 1) % len(tiles)]
            x0 = 3 + i * 10 + (r % 2) * 3 + int(noise(i, r, seed + 1) * 3)
            y0 = 6 + r * 14
            tw, th = 9, 13
            for yy in range(th):
                for xx in range(tw):
                    jag = noise(xx + i * 11, yy + r * 7, seed + 3) < 0.16 and (xx in (0, tw - 1) or yy in (0, th - 1))
                    if not jag:
                        put(a, x0 + xx, y0 + yy, bg, (noise(x0 + xx, y0 + yy, seed + 4) - 0.5) * 8 + (-12 if yy == th - 1 or xx == tw - 1 else 0))
            for gy, rowg in enumerate(GLYPHS[ch]):
                for gx, bit in enumerate(rowg):
                    if bit == "1":
                        for sy in range(2):
                            for sx in range(2):
                                put(a, x0 + 1 + gx * 2 + sx, y0 + 1 + gy * 2 + sy, fg)
        cx, cy = w - 11, h - 12
    for y in range(h):
        for x in range(w):
            r = math.hypot(x - cx, y - cy)
            if 6.0 < r < 8.0:
                blend(a, x, y, (96, 72, 42), 0.5)


def ransom_note():
    sh = Sheet()
    sh.add("note", 48, 48, note_sheet)
    sh.add("back", 24, 24, paper, (226, 216, 190), 212)
    sh.add("fold", 16, 16, paper, (212, 202, 176), 213)
    sh.add("tape", 16, 8, flat, (236, 222, 150), 0, 214)
    sh.add("pin", 8, 8, flat, (190, 40, 44), 0, 215)
    sh.add("steel", 8, 8, steel, (176, 182, 192), 216)
    m = Model(sh)
    m.box((2.2, 3.6, 7.6), (14.0, 15.2, 7.95), "back", {"south": "=note"})
    m.box((2.2, 0.2, 7.6), (14.0, 3.8, 7.95), "back", {"south": "back"}, rot=("x", -22.5, (8, 3.7, 7.8)))
    m.box((11.2, 12.4, 7.95), (14.2, 15.4, 8.25), "fold", rot=("z", -45, (14.0, 15.2, 8.1)))
    m.box((1.6, 12.4, 7.9), (3.8, 13.2, 8.1), "tape", rot=("z", 22.5, (2.7, 12.8, 8.0)))
    m.box((12.0, 3.6, 7.9), (14.4, 4.4, 8.1), "tape", rot=("z", -22.5, (13.2, 4.0, 8.0)))
    m.box((10.0, 6.0, 7.95), (10.4, 9.6, 8.1), "steel")
    m.box((11.0, 6.4, 7.95), (11.4, 9.6, 8.1), "steel")
    m.box((10.0, 5.8, 7.95), (11.4, 6.2, 8.1), "steel")
    m.box((2.2, 3.7, 7.95), (3.4, 4.9, 8.05), "fold", rot=("z", 45, (2.8, 4.3, 8.0)))
    m.box((2.4, 9.3, 7.95), (13.8, 9.45, 8.05), "back")
    m.box((7.5, 13.9, 7.95), (8.5, 14.7, 8.5), "steel")
    m.box((7.2, 13.7, 8.5), (8.8, 15.0, 9.0), "pin")
    return sh, m, display(gui=(10, -25, 0))
