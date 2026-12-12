"""The furniture of gen_looks.py: St. Andrew's cross, stocks, interrogation chair and the buried cache. Every function returns (sheet, model).
Furniture faces south (+z); the block states turn it. The boxes stay inside the footprints the blocks' shapes have."""
import math

from looks_core import Model, Sheet, blend, brass, dot, earth, flat, hemp, iron, leather, lerp, noise, put, steel, vnoise, wood
from looks_gear import plush, strap_holes
from looks_text import scrawl, text

TIMBER = (104, 72, 44)
DARK_TIMBER = (82, 56, 36)
STITCH = (206, 176, 110)


def mats(sh, dark=False):
    """The patches nearly every piece of furniture uses: wood for beams in both grain directions, end grain, iron, bolt heads, leather, plush."""
    base = DARK_TIMBER if dark else TIMBER
    sh.add("wood", 48, 24, wood, base, 301, False)
    sh.add("woodv", 24, 48, wood, base, 302, True)
    sh.add("wood_d", 32, 16, wood, (68, 46, 30), 303, False, 0, 0.2)
    sh.add("end", 16, 16, wood, base, 304, True, 0, 0.35)
    sh.add("iron", 24, 24, iron, (64, 66, 74), 305, 0.15)
    sh.add("iron_l", 16, 16, iron, (96, 100, 110), 306, 0.0)
    sh.add("bolt", 8, 8, steel, (150, 154, 164), 307)
    sh.add("lea", 24, 16, leather, (60, 22, 26), 308, STITCH)
    sh.add("lea_e", 16, 16, leather, (40, 16, 18), 309, None, False)
    sh.add("band", 8, 12, leather, (96, 26, 32), 310, STITCH)
    sh.add("plush", 16, 16, plush, (214, 200, 184), 311)
    sh.add("steel", 16, 16, steel, (190, 196, 206), 312)
    sh.add("steel_d", 16, 16, steel, (116, 122, 134), 313)
    sh.add("brass", 16, 16, brass, 314)


def seg(m, a, b, s0, s1, thick, z0, z1, mat, faces=None):
    """The stretch s0..s1 (measured from a) of a 45 degree beam running from a to b in the view plane."""
    dx, dy = b[0] - a[0], b[1] - a[1]
    L = math.hypot(dx, dy)
    ux, uy = dx / L, dy / L
    cx, cy = a[0] + ux * (s0 + s1) / 2, a[1] + uy * (s0 + s1) / 2
    ang = 45 if dx * dy > 0 else -45
    m.box((cx - (s1 - s0) / 2, cy - thick / 2, z0), (cx + (s1 - s0) / 2, cy + thick / 2, z1), mat, faces, rot=("z", ang, (cx, cy, (z0 + z1) / 2)))
    return cx, cy


def bolt(m, x, y, z, face="south", r=0.28):
    h = 0.14
    if face == "south":
        m.box((x - r, y - r, z), (x + r, y + r, z + h), "bolt")
    elif face == "up":
        m.box((x - r, z, y - r), (x + r, z + h, y + r), "bolt")


def cuff(m, cx, cy, z, flip=False):
    """A leather wrist or ankle cuff hanging in front of the frame: a band with a plush lining, a steel buckle plate on its upper side."""
    m.loop((cx, cy, z), 1.5, 0.5, 1.5, "lea_e", "z", inner="plush", outer="lea")
    m.box((cx - 0.5, cy + 1.55, z - 0.7), (cx + 0.5, cy + 2.05, z + 0.7), "steel")
    m.box((cx - 0.15, cy + 1.2, z - 0.55), (cx + 0.15, cy + 2.2, z + 0.55), "steel_d")


def hanging_cuff(m, x, y, z):
    """An iron eye plate on the timber, a chain of two links, and a cuff on the end of it."""
    m.box((x - 0.8, y - 0.4, z), (x + 0.8, y + 0.8, z + 0.3), "iron_l")
    bolt(m, x - 0.45, y + 0.2, z + 0.3, r=0.2)
    bolt(m, x + 0.45, y + 0.2, z + 0.3, r=0.2)
    m.link((x, y - 0.8, z + 0.45), 0.7, 1.3, 0.34, "steel", "z")
    m.link((x, y - 1.9, z + 0.45), 0.7, 1.3, 0.34, "steel_d", "x")
    cuff(m, x, y - 4.3, z + 0.5)


def st_andrews_cross():
    sh = Sheet()
    mats(sh)
    m = Model(sh)
    Z0, Z1 = 5.2, 7.6
    # the plinth: a heavy sleeper with two feet across it, iron corner plates and bolts
    m.box((0.6, 0.0, 3.6), (15.4, 2.2, 9.4), "wood", {"south": "wood", "north": "wood", "up": "wood", "down": "wood", "east": "end", "west": "end"})
    for fx in (1.0, 11.8):
        m.box((fx, 0.0, 2.4), (fx + 3.2, 1.6, 10.8), "woodv", {"up": "wood", "south": "end", "north": "end", "east": "wood", "west": "wood"})
    for bx in (1.3, 14.7):
        m.box((bx - 1.1, 2.2, 3.5), (bx + 1.1, 2.55, 9.5), "iron")
        bolt(m, bx, 3.3, 2.55, "up")
        bolt(m, bx, 8.7, 2.55, "up")
    # the upright and its two braces, behind the beams
    m.box((6.8, 2.2, 4.0), (9.2, 13.6, 5.4), "woodv", {"south": "woodv", "north": "woodv", "east": "wood", "west": "wood", "up": "end"})
    seg(m, (7.0, 3.2), (2.2, 8.0), 0.0, 6.8, 1.7, 4.0, 5.4, "wood")
    seg(m, (9.0, 3.2), (13.8, 8.0), 0.0, 6.8, 1.7, 4.0, 5.4, "wood")
    # the two beams of the cross, one lapped over the other, each bound in iron at both ends
    A0, A1 = (1.7, 6.0), (14.3, 18.6)
    B0, B1 = (14.3, 6.0), (1.7, 18.6)
    L = math.hypot(A1[0] - A0[0], A1[1] - A0[1])
    seg(m, A0, A1, 0.0, L, 2.6, Z0, Z0 + 1.55, "wood", {"south": "wood", "north": "wood", "up": "end", "down": "end", "east": "end", "west": "end"})
    seg(m, B0, B1, 0.0, L, 2.6, Z0 + 1.4, Z1, "wood", {"south": "wood", "north": "wood", "up": "end", "down": "end", "east": "end", "west": "end"})
    for (p, q, zz0, zz1) in ((A0, A1, Z0 - 0.1, Z0 + 1.65), (B0, B1, Z0 + 1.3, Z1 + 0.1)):
        for s0 in (0.5, L - 1.6):
            seg(m, p, q, s0, s0 + 1.1, 2.95, zz0, zz1, "iron")
        seg(m, p, q, -0.25, 0.1, 2.95, zz0, zz1, "iron")
        seg(m, p, q, L - 0.1, L + 0.25, 2.95, zz0, zz1, "iron")
    # a diamond plate at the crossing and its four bolts
    m.box((6.1, 10.9, Z1), (9.9, 14.7, Z1 + 0.3), "iron", rot=("z", 45, (8.0, 12.8, Z1)))
    for dx, dy in ((0, 1.55), (0, -1.55), (1.55, 0), (-1.55, 0)):
        bolt(m, 8.0 + dx, 12.8 + dy, Z1 + 0.3, r=0.3)
    # eye plates, chains and cuffs: wrists at the upper ends, ankles at the lower
    z = Z1 + 0.15
    hanging_cuff(m, 2.7, 18.3, z)
    hanging_cuff(m, 13.3, 18.3, z)
    hanging_cuff(m, 2.7, 8.4, z)
    hanging_cuff(m, 13.3, 8.4, z)
    return sh, m


def holed_board(m, x0, x1, y0, y1, z0, z1, seam, holes, upper):
    """A board along x from y0 to y1 with half round holes (centre x, apothem) cut into its edge at seam: below the seam (the lower board) or above it."""
    faces = {"south": "wood", "north": "wood", "up": "wood", "down": "wood", "east": "end", "west": "end"}
    holes = sorted(holes)
    edges = [x0] + [v for hx, a in holes for v in (hx - a, hx + a)] + [x1]
    for i in range(0, len(edges), 2):
        if edges[i + 1] - edges[i] > 0.01:
            m.box((edges[i], y0, z0), (edges[i + 1], y1, z1), "wood", faces)
    for hx, a in holes:
        if upper:
            m.box((hx - a, seam + a, z0), (hx + a, y1, z1), "wood", faces)
        else:
            m.box((hx - a, y0, z0), (hx + a, seam - a, z1), "wood", faces)
        c = a * math.tan(math.pi / 8) * 1.6
        for sx in (-1, 1):
            cx, cy = hx + sx * a, seam + (a if upper else -a)
            s = c * 0.5 * math.sqrt(2) * 2 * 0.5
            m.box((cx - c / math.sqrt(2) * 1.0, cy - c / math.sqrt(2) * 1.0, z0), (cx + c / math.sqrt(2) * 1.0, cy + c / math.sqrt(2) * 1.0, z1), "wood", faces,
                  rot=("z", 45, (cx, cy, (z0 + z1) / 2)))


def stocks():
    sh = Sheet()
    mats(sh, dark=True)
    m = Model(sh)
    Z0, Z1 = 5.0, 9.0
    # two stout posts with iron-capped tops, standing on sleepers
    for px in (0.4, 12.4):
        m.box((px, 0.8, Z0), (px + 3.2, 21.4, Z1), "woodv", {"south": "woodv", "north": "woodv", "east": "wood", "west": "wood", "up": "end", "down": "end"})
        m.box((px - 0.2, 21.4, Z0 - 0.2), (px + 3.4, 22.2, Z1 + 0.2), "iron")
        bolt(m, px + 1.6, 21.8, Z1 + 0.2, r=0.3)
        for yy in (3.6, 17.6):
            m.box((px - 0.15, yy, Z0 - 0.15), (px + 3.35, yy + 0.8, Z1 + 0.15), "iron")
            bolt(m, px + 0.5, yy + 0.4, Z1 + 0.15)
            bolt(m, px + 2.7, yy + 0.4, Z1 + 0.15)
        m.box((px - 0.6, 0.0, Z0 - 1.8), (px + 3.8, 0.9, Z1 + 1.8), "woodv", {"up": "wood", "south": "end", "north": "end", "east": "wood", "west": "wood"})
    # the two boards, with their holes: lower board below the seam, upper board above it
    seam = 13.4
    holes = [(5.0, 1.0), (8.0, 1.5), (11.0, 1.0)]
    holed_board(m, 3.6, 12.4, 8.6, seam, Z0 + 0.4, Z1 - 0.4, seam, holes, False)
    holed_board(m, 3.6, 12.4, seam, 18.2, Z0 + 0.4, Z1 - 0.4, seam, holes, True)
    # the hinge on the left: knuckle and straps front and back
    m.octa_z(3.4, seam + 0.4, 0.55, Z0 - 0.1, Z1 + 0.1, "iron_l", {"south": "iron_l", "north": "iron_l"})
    for zz in (Z1 - 0.4, Z0 + 0.1):
        m.box((2.2, seam - 0.3, zz), (7.0, seam + 1.1, zz + 0.3), "iron")
        bolt(m, 3.0, seam + 0.4, zz + 0.3 if zz > 7 else zz - 0.14)
        bolt(m, 6.2, seam + 0.4, zz + 0.3 if zz > 7 else zz - 0.14)
    # a hasp on the right and the padlock hanging from its staple
    m.box((9.4, seam - 0.7, Z1 - 0.4), (13.2, seam + 0.7, Z1 - 0.1), "iron")
    m.box((12.6, seam - 1.2, Z1 - 0.1), (13.0, seam + 1.2, Z1 + 0.4), "iron_l")
    bolt(m, 10.0, seam, Z1 - 0.1)
    bolt(m, 12.0, seam, Z1 - 0.1)
    m.box((11.9, seam - 2.7, Z1 + 0.3), (14.1, seam - 0.9, Z1 + 1.1), "brass", {"south": "brass", "north": "brass", "east": "brass", "west": "brass", "up": "brass", "down": "brass"})
    m.loop((13.0, seam - 0.9, Z1 + 0.7), 0.7, 0.36, 0.5, "steel", "z", arc=(0, 180), n=8)
    m.box((12.8, seam - 2.0, Z1 + 1.1), (13.2, seam - 1.4, Z1 + 1.2), "iron")
    return sh, m


def chair_strap(m, x0, y, z0, z1, wide, vertical=False):
    """A leather strap round an arm rest or a leg: top and bottom runs, two sides, a steel buckle on the outer side."""
    m.box((x0 - 0.15, y + 1.0, z0), (x0 + wide + 0.15, y + 1.45, z1), "lea")
    m.box((x0 - 0.15, y - 0.45, z0), (x0 + wide + 0.15, y, z1), "lea_e")
    m.box((x0 - 0.15, y, z0), (x0 + 0.2, y + 1.0, z1), "lea_e")
    m.box((x0 + wide - 0.2, y, z0), (x0 + wide + 0.15, y + 1.0, z1), "lea_e")
    m.box((x0 + wide + 0.15, y + 0.1, (z0 + z1) / 2 - 0.5), (x0 + wide + 0.45, y + 0.9, (z0 + z1) / 2 + 0.5), "steel")


def interrogation_chair():
    sh = Sheet()
    mats(sh)
    m = Model(sh)
    W = {"south": "wood", "north": "wood", "up": "wood", "down": "wood", "east": "end", "west": "end"}
    V = {"south": "woodv", "north": "woodv", "east": "wood", "west": "wood", "up": "end", "down": "end"}
    # four legs on iron floor plates, bolted down, joined low by stretchers
    for lx in (2.0, 12.0):
        for lz, h in ((3.8, 9.0), (10.2, 9.0)):
            m.box((lx - 0.4, 0.0, lz - 0.4), (lx + 2.4, 0.35, lz + 2.4), "iron")
            bolt(m, lx, lz, 0.35, "up")
            bolt(m, lx + 2.0, lz + 2.0, 0.35, "up")
            m.box((lx, 0.35, lz), (lx + 2.0, h, lz + 2.0), "woodv", V)
    m.box((4.0, 3.2, 4.2), (12.0, 4.2, 5.4), "wood", W)
    m.box((4.0, 3.2, 10.6), (12.0, 4.2, 11.8), "wood", W)
    m.box((2.5, 3.2, 5.8), (3.7, 4.2, 10.2), "wood", W)
    m.box((12.3, 3.2, 5.8), (13.5, 4.2, 10.2), "wood", W)
    # the seat of planks, with a rail across its front edge and iron brackets under it
    for i in range(4):
        z0 = 3.4 + i * 2.35
        m.box((1.4, 9.0, z0), (14.6, 10.3, z0 + 2.25), "wood", {"up": "wood", "south": "wood", "north": "wood", "down": "wood", "east": "end", "west": "end"})
    for bx in (3.2, 12.8):
        m.box((bx - 0.8, 8.2, 3.9), (bx + 0.8, 9.0, 12.1), "iron")
    # backrest: posts, three slats and a capped top rail, with iron straps and bolts
    for px in (2.0, 12.0):
        m.box((px, 10.3, 3.4), (px + 2.0, 21.6, 5.6), "woodv", V)
        m.box((px - 0.1, 14.0, 3.3), (px + 2.1, 14.8, 5.7), "iron")
        bolt(m, px + 1.0, 14.4, 5.7)
    for y in (11.4, 14.6, 17.8):
        m.box((4.0, y, 3.9), (12.0, y + 1.7, 5.1), "wood", W)
    m.box((1.6, 19.8, 3.2), (14.4, 22.0, 5.8), "wood", W)
    # arm rests on front posts, each strapped twice
    for ax in (0.8, 13.2):
        m.box((ax, 15.2, 3.8), (ax + 2.0, 16.2, 11.8), "wood", W)
        m.box((ax + 0.4, 9.6, 10.0), (ax + 1.6, 15.2, 11.4), "woodv", V)
        chair_strap(m, ax, 15.2, 6.2, 7.6, 2.0)
        chair_strap(m, ax, 15.2, 9.6, 11.0, 2.0)
    # leg straps and a belt across the thighs
    for lx in (2.0, 12.0):
        chair_strap(m, lx, 5.4, 10.2, 12.2, 2.0)
    return sh, m


def stash_sack(a, seed=331):
    """Burlap: a coarse open weave in pale brown, dirty."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            wv = 18 if (x // 2 + y // 2) % 2 == 0 else -10
            put(a, x, y, (170, 142, 98), wv + (noise(x, y, seed) - 0.5) * 18 + (vnoise(x, y, seed + 1, 6) - 0.5) * 30)


def buried_cache():
    sh = Sheet()
    mats(sh)
    sh.add("dirt", 32, 32, earth, (108, 80, 54), 321)
    sh.add("dirt_d", 32, 32, earth, (84, 60, 40), 322)
    sh.add("sack", 24, 24, stash_sack)
    sh.add("coin", 8, 8, brass, 324)
    sh.add("stone", 16, 16, earth, (128, 126, 120), 325)
    sh.add("chest", 32, 24, wood, (96, 66, 40), 326, False, 0, 0.2)
    m = Model(sh)
    D = {"south": "dirt", "north": "dirt", "east": "dirt", "west": "dirt", "up": "dirt", "down": "dirt"}
    m.box((0, 0, 0), (16, 10.4, 16), "dirt", D)
    # the earth heaped over and thrown aside where it was dug
    m.box((0.6, 10.4, 0.6), (15.4, 11.8, 15.4), "dirt_d", {"up": "dirt_d", "south": "dirt_d", "north": "dirt_d", "east": "dirt_d", "west": "dirt_d"})
    m.box((1.2, 11.8, 1.4), (7.0, 12.9, 6.6), "dirt", {"up": "dirt", "south": "dirt", "north": "dirt", "east": "dirt", "west": "dirt"})
    m.box((9.4, 11.8, 10.0), (14.8, 12.6, 15.0), "dirt", {"up": "dirt", "south": "dirt", "north": "dirt", "east": "dirt", "west": "dirt"})
    m.box((10.6, 11.8, 1.0), (14.6, 12.4, 5.2), "dirt_d", {"up": "dirt_d", "south": "dirt_d", "north": "dirt_d", "east": "dirt_d", "west": "dirt_d"}, rot=("y", 22.5, (12.6, 11.8, 3.1)))
    for (sx, sz, ss) in ((3.0, 9.6, 1.3), (12.0, 7.0, 1.0), (7.2, 14.0, 1.1)):
        m.box((sx, 11.8, sz), (sx + ss, 11.8 + ss * 0.8, sz + ss), "stone", {"up": "stone", "south": "stone", "north": "stone", "east": "stone", "west": "stone"}, rot=("y", 22.5, (sx, 11.8, sz)))
    # the strongbox, half in the ground and tilted: a body of planks, an iron-banded lid, a lock plate with its hasp
    O = (8.0, 12.0, 8.0)
    C = {"south": "chest", "north": "chest", "east": "end", "west": "end", "up": "chest", "down": "chest"}
    m.box((4.6, 10.8, 5.4), (11.8, 15.4, 10.6), "chest", C, rot=("z", -22.5, O))
    m.box((4.5, 14.6, 5.3), (11.9, 16.4, 10.7), "chest", C, rot=("z", -22.5, O))
    for bx in (5.2, 10.6):
        m.box((bx - 0.45, 10.7, 5.2), (bx + 0.45, 16.5, 10.8), "iron", rot=("z", -22.5, O))
    m.box((7.4, 12.5, 10.7), (9.4, 15.0, 11.0), "iron", rot=("z", -22.5, O))
    m.box((7.9, 12.9, 11.0), (8.9, 14.0, 11.25), "brass", rot=("z", -22.5, O))
    # a burlap sack tipped against it, tied at the neck, with coins spilled
    m.box((10.2, 11.6, 9.6), (14.4, 15.2, 13.2), "sack", {"south": "sack", "north": "sack", "east": "sack", "west": "sack", "up": "sack"}, rot=("y", 22.5, (12.3, 11.6, 11.4)))
    m.box((11.2, 15.2, 10.6), (13.4, 16.4, 12.2), "sack", rot=("y", 22.5, (12.3, 15.2, 11.4)))
    m.box((11.0, 14.9, 10.4), (13.6, 15.4, 12.4), "lea_e", rot=("y", 22.5, (12.3, 15.0, 11.4)))
    for (cx, cz) in ((3.4, 12.2), (4.6, 13.2), (5.4, 11.4)):
        m.box((cx - 0.55, 11.8, cz - 0.55), (cx + 0.55, 12.15, cz + 0.55), "coin", rot=("y", 22.5, (cx, 11.8, cz)))
    # hinges and corner brackets on the strongbox, a sack tie, clods and roots in the heap
    for hx in (5.9, 9.9):
        m.box((hx - 0.5, 14.3, 10.7), (hx + 0.5, 15.2, 11.05), "iron_l", rot=("z", -22.5, O))
    for (bx, by) in ((4.7, 11.0), (11.5, 11.0), (4.7, 16.1), (11.5, 16.1)):
        m.box((bx - 0.25, by - 0.5, 10.7), (bx + 0.25, by + 0.5, 11.0), "iron", rot=("z", -22.5, O))
    for (cx, cz, s) in ((6.2, 3.0, 1.0), (13.2, 5.4, 0.9), (1.6, 9.4, 1.1), (6.0, 12.6, 0.8), (9.0, 2.4, 0.9)):
        m.box((cx, 11.8, cz), (cx + s * 1.5, 11.8 + s * 0.9, cz + s), "dirt_d", {"up": "dirt", "south": "dirt_d", "north": "dirt_d", "east": "dirt_d", "west": "dirt_d"}, rot=("y", 22.5, (cx, 11.8, cz)))
    for (rx, rz, rl) in ((4.2, 1.6, 3.0), (10.6, 15.0, 2.6), (14.9, 9.0, 2.2)):
        m.box((rx, 11.8, rz), (rx + rl, 12.15, rz + 0.45), "wood_d", rot=("y", 45, (rx, 11.8, rz)))
    m.box((12.0, 11.8, 12.6), (14.2, 12.6, 14.4), "sack", {"up": "sack", "south": "sack", "north": "sack", "east": "sack", "west": "sack"}, rot=("y", 45, (13.1, 11.8, 13.5)))
    for (cx, cz) in ((2.8, 13.8), (6.6, 12.0), (4.0, 10.6)):
        m.box((cx - 0.55, 11.8, cz - 0.55), (cx + 0.55, 12.15, cz + 0.55), "coin", rot=("y", 45, (cx, 11.8, cz)))
    m.box((1.6, 18.6, 2.1), (3.6, 19.0, 3.1), "wood")
    m.box((1.4, 15.0, 1.7), (3.8, 15.4, 3.5), "iron_l")
    # a shovel left standing in the earth: a shaft and handle and an iron blade
    m.box((2.2, 12.0, 2.2), (3.0, 21.0, 3.0), "woodv", {"south": "woodv", "north": "woodv", "east": "woodv", "west": "woodv", "up": "end"})
    m.box((1.6, 20.4, 2.0), (3.6, 21.4, 3.2), "wood")
    m.box((1.6, 11.8, 1.9), (3.6, 15.2, 3.3), "iron_l", {"south": "iron_l", "north": "iron_l", "east": "iron_l", "west": "iron_l", "up": "iron_l"})
    return sh, m
