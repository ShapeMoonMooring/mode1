#!/usr/bin/env python3
"""
A city built by a command, like the race tracks: stand where its middle should be, on flat ground, and run

    /function golfgti:city

It is laid in tiles by the same marker and scheduled function as the tracks (see gen_tracks.py), and is made for
driving and living in:

  the Ring        a dual carriageway round the whole city, timed like a circuit: sweepers along the sea front, two
                  river bridges, long straights past the towers
  the pass        a mountain road over the hill in the north-west: hairpins up to a lookout at the top and down
                  into the centre, climbing in half-block steps (slabs), which the cars take without leaving the road
  the tunnel      straight through the same hill, lit
  the centre      a grid of two-lane streets between glass towers, with a roundabout, a park and zebra crossings
  the old town    lower houses south of the river, reached over five bridges, two of them humpbacked
  the harbour     sheds, containers and a lighthouse where the river meets the sea

A filling station, the car shop and the customs garage stand on one street in the centre, and cars are parked
about the place to be taken.

Roads are lines with rounded corners. Every block takes the nearest road, which gives it a surface, a height (in
half blocks) and its place across the road; where two roads cover a block there is a junction and no markings. The
ground beside a road is cut or banked to meet it, which makes the cuttings and embankments of the pass.

Run from the repository root: python3 tools/gen_city.py   (needs numpy and Pillow)
"""
import math
import os
import random
from collections import deque

import numpy as np
from PIL import Image

from gen_proving_ground import rectangles, rel

DATA = os.path.join("src", "main", "resources", "data", "golfgti")
NAME = "city"
TILE = 96
NX, NZ = 576, 576
HX, HZ = NX // 2, NZ // 2
TOP = 72            # air is cleared this far above the ground
STEP = 0.5
REACH = 34          # how far from a road the ground is still shaped to it
SLOPE = 3.0         # blocks of road to each half block of climb

AIR = "minecraft:air"
ROAD = "minecraft:gray_concrete"
WHITE = "minecraft:white_concrete"
PAVING = "minecraft:light_gray_concrete"
GRASS = "minecraft:grass_block"
STONE = "minecraft:stone"
SAND = "minecraft:sand"
WATER = "minecraft:water"
BED = "minecraft:clay"
BRICKS = "minecraft:stone_bricks"
WALL = "minecraft:stone_brick_wall"
WALK = "minecraft:smooth_stone"
LAMP = "minecraft:sea_lantern"
POST = "minecraft:polished_deepslate_wall"
FLOWERS = ["minecraft:red_tulip", "minecraft:oxeye_daisy", "minecraft:dandelion", "minecraft:cornflower", "minecraft:orange_tulip"]
LINE = "golfgti:timing_line"
SECTOR = "golfgti:timing_sector"
# What a surface is made of on the level, and on a slope or a bridge, where it needs a slab of its own
SURFACES = {
    "road": (ROAD, "minecraft:polished_deepslate"),
    "white": (WHITE, "minecraft:smooth_quartz"),
    "walk": (WALK, WALK),
    "verge": ("minecraft:andesite", "minecraft:andesite"),
}
HILL = (-140, -110)
CIRCUS = (84, -100)     # the roundabout
CARS = ["saloon", "estate", "coupe", "pickup", "crew_pickup", "rally_car"]
PAINT = [0xB8B8C0, 0x1E1E24, 0xA01C1C, 0x1F4E9E, 0xE8E8E0, 0x2E6B3A, 0xD9A21B, 0x6A1F7A, 0xD86A1C, 0x2A8C8C]


def polyline(points, radius, closed=False):
    """Samples a line through the points every STEP, its corners rounded to the radius (one for all or one each)."""
    # A whole number is the middle of a block, so that a road has a block down its centre
    pts = [np.array(p, float) + 0.5 for p in points]
    n = len(pts)
    radii = list(radius) if isinstance(radius, (list, tuple)) else [radius] * n
    corners = {}
    for i in (range(n) if closed else range(1, n - 1)):
        a, p, b = pts[i - 1], pts[i], pts[(i + 1) % n]
        u, v = p - a, b - p
        lu, lv = np.linalg.norm(u), np.linalg.norm(v)
        u, v = u / lu, v / lv
        phi = math.atan2(u[0] * v[1] - u[1] * v[0], float(np.clip(u @ v, -1, 1)))
        if abs(phi) < 1e-3:
            continue
        t = min(radii[i] * math.tan(abs(phi) / 2), 0.48 * min(lu, lv))
        corners[i] = (p - u * t, p + v * t, u, phi, t / math.tan(abs(phi) / 2))
    out = []

    def line(p, q):
        length = np.linalg.norm(q - p)
        m = max(1, round(length / STEP))
        th = math.atan2(q[1] - p[1], q[0] - p[0])
        for j in range(m):
            out.append((*(p + (q - p) * j / m), th))

    def arc(a, u, phi, r):
        side = 1 if phi > 0 else -1
        centre = a + side * r * np.array([-u[1], u[0]])
        a0 = math.atan2(a[1] - centre[1], a[0] - centre[0])
        th = math.atan2(u[1], u[0])
        m = max(1, round(r * abs(phi) / STEP))
        for j in range(m):
            out.append((centre[0] + r * math.cos(a0 + phi * j / m), centre[1] + r * math.sin(a0 + phi * j / m), th + phi * j / m))

    here = corners[0][1] if closed and 0 in corners else pts[0]
    for i in (list(range(1, n)) + [0] if closed else range(1, n)):
        if i in corners:
            a, b, u, phi, r = corners[i]
            line(here, a)
            arc(a, u, phi, r)
            here = b
        else:
            line(here, pts[i])
            here = pts[i]
    if not closed:
        out.append((here[0], here[1], out[-1][2]))
    return np.array(out)


class Road:
    #          half width, pavement or verge beside it, how steeply the ground is banked to it
    KINDS = {"avenue": (8.5, 3.0, 1.0), "street": (4.5, 3.0, 1.0), "pass": (4.5, 1.5, 1.5), "cutting": (4.5, 3.0, 2.5)}

    def __init__(self, name, kind, samples, closed=False):
        self.name, self.kind, self.closed = name, kind, closed
        self.X, self.Z, self.TH = samples[:, 0], samples[:, 1], samples[:, 2]
        self.n = len(samples)
        half, self.skirt, self.bank = self.KINDS[kind]
        self.hw = np.full(self.n, half)
        self.h = np.zeros(self.n, dtype=np.int32)

    def raster(self, reach=REACH):
        """For every block within reach: how far it is from the centre line and which sample is nearest."""
        dist = np.full((NX, NZ), 1e9)
        idx = np.zeros((NX, NZ), dtype=np.int32)
        for i in range(self.n):
            cx, cz = self.X[i] + HX, self.Z[i] + HZ
            x0, x1 = max(0, int(cx) - reach), min(NX, int(cx) + reach + 1)
            z0, z1 = max(0, int(cz) - reach), min(NZ, int(cz) + reach + 1)
            if x0 >= x1 or z0 >= z1:
                continue
            d = np.hypot((np.arange(x0, x1) + 0.5 - cx)[:, None], (np.arange(z0, z1) + 0.5 - cz)[None, :])
            window = dist[x0:x1, z0:z1]
            closer = d < window
            window[closer] = d[closer]
            idx[x0:x1, z0:z1][closer] = i
        return dist, idx

    def at(self, i, offset):
        """The block so far to the right of the centre line at a sample."""
        i = i % self.n if self.closed else min(max(i, 0), self.n - 1)
        return (int(math.floor(self.X[i] - math.sin(self.TH[i]) * offset)), int(math.floor(self.Z[i] + math.cos(self.TH[i]) * offset)))


def flood(barrier, seed):
    """The blocks that can be reached from the seed without crossing the barrier."""
    seen = np.zeros((NX, NZ), dtype=bool)
    queue = deque([(seed[0] + HX, seed[1] + HZ)])
    seen[queue[0]] = True
    while queue:
        x, z = queue.popleft()
        for a, b in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)):
            if 0 <= a < NX and 0 <= b < NZ and not seen[a, b] and not barrier[a, b]:
                seen[a, b] = True
                queue.append((a, b))
    return seen


class City:
    def __init__(self):
        self.world = {}
        self.entities = []
        self.lots = []
        self.districts = []
        self.rng = random.Random(1987)
        self.gx, self.gz = np.meshgrid(np.arange(NX) + 0.5 - HX, np.arange(NZ) + 0.5 - HZ, indexing="ij")
        self.land()
        self.lay_roads()
        self.raster()
        self.shape()
        self.surface()
        self.bore()
        self.furnish()
        self.reserved = np.zeros((NX, NZ), dtype=bool)
        self.landmarks()
        self.build()
        self.plant()
        self.park_cars()
        self.residences()

    # ------------------------------------------------------------ helpers
    def put(self, x, y, z, block):
        if -HX <= x < HX and -HZ <= z < HZ:
            self.world[(x, y, z)] = block

    def fill(self, x0, x1, y0, y1, z0, z1, block):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.put(x, y, z, block)

    def summon(self, kind, x, y, z, yaw, extra=""):
        self.entities.append((x, y, z, 'summon golfgti:%s %%s %%s %%s {Rotation:[%.1ff,0f],PersistenceRequired:1b,Tags:["golfgti_city"]%s}' % (kind, yaw, extra)))

    def car(self, kind, x, z, yaw, colour=None, y=0):
        colour = self.rng.choice(PAINT) if colour is None else colour
        if kind == "police_car":
            colour = 0xF2F2EE
        self.summon(kind, x, y, z, yaw, ",Color:%d" % colour)

    def top(self, x, z):
        """The highest block there is at a place."""
        y = 0
        while (x, y + 1, z) in self.world and self.world[(x, y + 1, z)] != AIR:
            y += 1
        return y

    # ------------------------------------------------------------ land and water
    def land(self):
        def bump(cx, cz, r, h):
            t = np.clip(np.hypot(self.gx - cx, self.gz - cz) / r, 0, 1)
            return h * (1 - t * t) ** 2
        g = bump(*HILL, 108, 24) + bump(-205, -150, 60, 9)
        self.G = g + 0.8 * np.sin(self.gx / 11) * np.cos(self.gz / 13) * np.clip(g / 6, 0, 1)
        river = Road("river", "street", polyline([(-288, 60), (-200, 60), (-120, 40), (-20, 70), (70, 60), (140, 105), (165, 150), (175, 240)], 60))
        self.river, _ = river.raster(14)
        self.coast = 214 + 6 * np.sin(self.gx / 60)
        self.sea = self.gz >= self.coast
        self.W = (self.river <= 8) | self.sea

    def height(self, x, z):
        return self.G[min(max(int(x + HX), 0), NX - 1), min(max(int(z + HZ), 0), NZ - 1)]

    # ------------------------------------------------------------ roads
    def lay_roads(self):
        self.roads = []

        def add(name, kind, points, radius=12, closed=False):
            road = Road(name, kind, polyline(points, radius, closed), closed)
            self.roads.append(road)
            return road

        self.ring = add("ring", "avenue", [(-262, -222), (262, -222), (262, 120), (215, 178), (90, 170), (-10, 188), (-130, 170), (-262, 180)],
                        [30, 45, 50, 40, 110, 110, 110, 36], closed=True)
        self.passroad = add("pass", "pass", [(-262, -70), (-215, -70), (-165, -40), (-100, -50), (-72, -92), (-125, -82), (-170, -95), (-175, -125),
                                             (-140, -112), (-100, -125), (-95, -165), (-50, -162), (0, -160)],
                            [0, 30, 25, 25, 11, 20, 14, 11, 16, 14, 16, 40, 0])
        add("tunnel west", "cutting", [(-262, -100), (-210, -100)])
        add("tunnel east", "cutting", [(-70, -100), (0, -100)])
        self.tunnel = Road("tunnel", "street", polyline([(-210, -100), (-70, -100)], 0))
        add("riverside", "street", [(-262, 20), (-190, 24), (-120, 6), (-50, 24), (0, 34)], 70)
        cx, cz = CIRCUS
        circle = np.array([(cx + 0.5 + 14 * math.cos(a), cz + 0.5 + 14 * math.sin(a), a + math.pi / 2) for a in np.arange(0, 2 * math.pi, STEP / 14)])
        self.roads.append(Road("circus", "street", circle, closed=True))
        for name, points in (
                ("hill street", [(0, -222), (0, 187)]),
                ("high street north", [(cx, -222), (cx, cz - 14)]), ("high street", [(cx, cz + 14), (cx, 171)]),
                ("east street", [(168, -222), (168, 34)]),
                ("first", [(0, -160), (262, -160)]),
                ("second west", [(0, -100), (cx - 14, cz)]), ("second", [(cx + 14, cz), (262, -100)]),
                ("third", [(0, -30), (262, -30)]),
                ("quay", [(0, 34), (262, 34)]),
                ("dock road", [(262, 90), (180, 90)]),
                ("south", [(-262, 112), (cx, 112)]),
                ("west bridge street", [(-88, 171), (-88, 14)]),
                ("mill lane", [(-176, 112), (-176, 176)])):
            add(name, "street", points)

        # The pass climbs with the hill, no faster than the cars take in half-block steps
        road = self.passroad
        want = np.array([2 * self.height(x, z) for x, z in zip(road.X, road.Z)])

        def ease():
            for i in range(1, road.n):
                want[i] = min(want[i], want[i - 1] + STEP / SLOPE)
            for i in range(road.n - 2, -1, -1):
                want[i] = min(want[i], want[i + 1] + STEP / SLOPE)
        ease()
        # The lookout at the top is a widening of the road, and level
        summit = int(np.argmax(want))
        near = np.hypot(road.X - road.X[summit], road.Z - road.Z[summit])
        want[near < 14] = 2 * math.floor(want[near < 14].min() / 2)
        ease()
        road.h = np.round(want).astype(np.int32)
        self.summit = (road.X[summit], road.Z[summit], int(road.h[summit]))
        # Room to swing round in the hairpins
        bend = np.abs((np.diff(road.TH, append=road.TH[-1]) + math.pi) % (2 * math.pi) - math.pi) / STEP > 1 / 16
        road.hw = 4.5 + 2.5 * np.convolve(bend, np.ones(25) / 25, mode="same")
        road.hw = np.maximum(road.hw, np.where(near < 13, 11.0, np.where(near < 19, 4.5 + (19 - near) * 6.5 / 6, 4.5)))
        # Bridges rise over the water
        for name, crown, run in (("ring", 2, 4.0), ("hill street", 5, SLOPE), ("west bridge street", 5, SLOPE), ("high street", 2, 4.0)):
            road = next(r for r in self.roads if r.name == name)
            wet = np.array([self.river[min(max(int(x + HX), 0), NX - 1), min(max(int(z + HZ), 0), NZ - 1)] <= 8 for x, z in zip(road.X, road.Z)])
            edges = np.flatnonzero(np.diff(np.concatenate([[0], wet.astype(int), [0]])))
            for a, b in zip(edges[::2], edges[1::2]):
                i = np.arange(road.n)
                beyond = np.maximum(0, np.maximum(a - i, i - (b - 1))) * STEP
                road.h = np.maximum(road.h, np.clip(np.round(crown - beyond / run), 0, crown).astype(np.int32))

    def raster(self):
        self.margin = np.full((NX, NZ), 1e9)
        self.rid = np.full((NX, NZ), -1, dtype=np.int32)
        self.idx = np.zeros((NX, NZ), dtype=np.int32)
        self.cover = np.zeros((NX, NZ), dtype=np.int8)
        for r, road in enumerate(self.roads):
            dist, idx = road.raster()
            m = dist - road.hw[idx]
            self.cover += (m <= 0)
            better = m < self.margin
            self.margin[better], self.rid[better], self.idx[better] = m[better], r, idx[better]
        self.lat = np.zeros((NX, NZ))
        self.h2 = np.zeros((NX, NZ), dtype=np.int32)
        self.skirt = np.zeros((NX, NZ))
        bank = np.ones((NX, NZ))
        for r, road in enumerate(self.roads):
            mine = self.rid == r
            i = self.idx[mine]
            self.lat[mine] = np.cos(road.TH[i]) * (self.gz[mine] - road.Z[i]) - np.sin(road.TH[i]) * (self.gx[mine] - road.X[i])
            self.h2[mine], self.skirt[mine], bank[mine] = road.h[i], road.skirt, road.bank
            # Where each road runs into another, for the crossings
            cells = self.cover[np.clip((road.X + HX).astype(int), 0, NX - 1), np.clip((road.Z + HZ).astype(int), 0, NZ - 1)] >= 2
            far = np.full(road.n, 1e9)
            where = np.flatnonzero(cells)
            if len(where):
                far = np.abs(np.arange(road.n)[:, None] - where[None, :]).min(axis=1) * STEP
            road.junction = far
        self.zone = self.margin <= self.skirt
        # Across a road on a bend the nearest points of its line lie far apart, and so would their heights: no block of
        # a road stands more than half a block above the next, or a car would be thrown by it
        changed = True
        while changed:
            changed = False
            for axis, shift in ((0, 1), (0, -1), (1, 1), (1, -1)):
                beside = np.roll(self.h2, shift, axis) + 1
                joined = self.zone & np.roll(self.zone, shift, axis) & (np.roll(self.rid, shift, axis) == self.rid) \
                    & (np.abs(np.roll(self.idx, shift, axis) - self.idx) < 80) & (beside < self.h2)
                if joined.any():
                    self.h2[joined] = beside[joined]
                    changed = True
        # The ground is cut or banked to meet the road
        beside = np.maximum(0, self.margin - self.skirt) * bank
        base = self.h2 / 2
        natural = np.round(self.G)
        self.T = np.clip(natural, np.floor(base - beside), np.ceil(base + beside)).astype(np.int32)
        self.T[self.margin > 1e8] = natural[self.margin > 1e8]
        self.cut = self.T < natural - 1

    def shape(self):
        ring = self.roads.index(self.ring)
        carriage = (self.rid == ring) & (self.margin <= 0)
        self.inside = flood(carriage, (40, -60))
        self.north = flood(carriage | self.W, (40, -60))
        self.south = flood(carriage | self.W, (-100, 130))
        self.hill = (self.G >= 0.5) | (self.T > 0)
        self.park = np.zeros((NX, NZ), dtype=bool)
        self.park[8 + HX:77 + HX, -152 + HZ:-107 + HZ] = True

    def district(self, ix, iz):
        x, z = ix - HX, iz - HZ
        if not self.inside[ix, iz]:
            return "belt"
        if self.hill[ix, iz]:
            return "hill"
        if self.park[ix, iz] or math.hypot(x - CIRCUS[0], z - CIRCUS[1]) < 9.5:
            return "park"
        if self.north[ix, iz]:
            if x < -8:
                return "park"
            if z > 41 and x >= 150:
                return "harbour"
            return "park" if z > 41 else "centre"
        return "old town"

    # ------------------------------------------------------------ surfaces
    def column(self, x, z, hs, name, hang):
        """A surface so many half blocks up: solid ground under it, or over water only a deck."""
        level, sloped = SURFACES[name]
        full = sloped if hs > (1 if name == "walk" else 0) or hang else level
        top = hs // 2
        if hang:
            if top > 0:
                self.world[(x, 0, z)] = AIR
            if top > 1:
                self.world[(x, top - 1, z)] = BRICKS
        else:
            for y in range(top):
                self.world[(x, y, z)] = STONE
        self.world[(x, top, z)] = full
        if hs % 2:
            self.world[(x, top + 1, z)] = full + "_slab"

    def surface(self):
        for ix in range(NX):
            for iz in range(NZ):
                x, z = ix - HX, iz - HZ
                wet = bool(self.W[ix, iz])
                if wet:
                    self.world[(x, 0, z)] = AIR
                    self.world[(x, -1, z)] = WATER
                    self.world[(x, -2, z)] = BED
                if self.zone[ix, iz]:
                    self.road_block(ix, iz, x, z, wet)
                    continue
                if wet:
                    continue
                t = int(self.T[ix, iz])
                for y in range(t):
                    self.world[(x, y, z)] = STONE
                self.world[(x, t, z)] = self.ground(ix, iz, x, z)

    def ground(self, ix, iz, x, z):
        if self.river[ix, iz] <= 10.5:
            return BRICKS
        where = self.district(ix, iz)
        if where == "hill":
            return STONE if self.cut[ix, iz] else GRASS
        if where == "belt":
            if z >= self.coast[ix, iz] - 16:
                return SAND
            return PAVING if x > 236 and z > 150 else GRASS
        return PAVING if where in ("centre", "harbour") else GRASS

    def road_block(self, ix, iz, x, z, wet):
        road = self.roads[self.rid[ix, iz]]
        i, m, a = int(self.idx[ix, iz]), self.margin[ix, iz], abs(self.lat[ix, iz])
        h, s = int(self.h2[ix, iz]), int(self.idx[ix, iz]) * STEP
        if m > 0:
            if road.kind == "pass":
                self.column(x, z, h, "verge", False)
                # A rail where the ground falls away from the road
                if 0.4 < m <= 1.5 and self.G[ix, iz] < h / 2 - 0.6:
                    self.world[(x, (h + 1) // 2 + 1, z)] = WALL
                    if h % 2:
                        self.world[(x, h // 2 + 1, z)] = "minecraft:andesite"
                return
            self.column(x, z, h + 1, "walk", wet)
            if wet and m > road.skirt - 1.1:
                # The parapet of a bridge
                self.world[(x, (h + 2) // 2, z)] = BRICKS
                self.world[(x, (h + 2) // 2 + 1, z)] = WALL
            return
        name = "road"
        if self.cover[ix, iz] < 2:
            dashed = int(s / 3) % 2 == 0
            if 2.5 <= road.junction[i] < 5.5 and road.kind != "pass" and not road.closed | (h > 0) or road is self.ring and 2.5 <= road.junction[i] < 5.5 and h == 0:
                name = "white" if int(math.floor(self.lat[ix, iz] + 64)) % 2 == 0 else "road"
            elif road.kind == "avenue":
                if a < 1.5:
                    if h == 0 and not wet:
                        # Grass with flowers in it, which a car that runs wide can cross
                        self.world[(x, 0, z)] = GRASS
                        if a < 0.6 and (x * 7 + z * 13) % 5 == 0:
                            self.world[(x, 1, z)] = FLOWERS[(x + z) % len(FLOWERS)]
                    else:
                        self.column(x, z, h + 1, "walk", wet)
                    return
                if 4.5 <= a < 5.5 and dashed:
                    name = "white"
            elif road.kind == "pass":
                if a < 0.5 or road.hw[i] - 1 <= a and road.hw[i] < 8:
                    name = "white"
            elif a < 0.5 and dashed:
                name = "white"
        self.column(x, z, h, name, wet)
        if wet and self.river[ix, iz] < 1.3 and h > 1:
            for y in range(-1, h // 2):
                self.world[(x, y, z)] = BRICKS

    def bore(self):
        """The tunnel: a road at the level of the ground, with the hill left standing over it."""
        road = self.tunnel
        dist, idx = road.raster(8)
        for ix, iz in zip(*np.nonzero(dist <= road.hw[0] + 1.3)):
            x, z, i, d = ix - HX, iz - HZ, int(idx[ix, iz]), dist[ix, iz]
            along = (x + 0.5 - road.X[i]) * math.cos(road.TH[i]) + (z + 0.5 - road.Z[i]) * math.sin(road.TH[i])
            if abs(along) > 0.6:
                continue
            lat = abs(z + 0.5 - road.Z[i])
            if d > road.hw[0]:
                for y in range(0, 6):
                    self.world[(x, y, z)] = LAMP if y == 3 and i % 12 == 0 else WALK
                continue
            self.world[(x, 0, z)] = WHITE if lat < 0.5 and int(i * STEP / 3) % 2 == 0 else ROAD
            for y in range(1, 5):
                self.world[(x, y, z)] = AIR
            self.world[(x, 5, z)] = LAMP if lat < 0.5 and i % 16 == 8 else WALK

    def furnish(self):
        """Street lamps on the pavements, timing blocks across the Ring."""
        for r, road in enumerate(self.roads):
            if road.kind == "pass":
                continue
            for n, i in enumerate(range(8, road.n - 8, int(18 / STEP))):
                if road.junction[i] < 7:
                    continue
                for side in ((-1, 1) if road.kind == "avenue" else (1 if n % 2 else -1,)):
                    x, z = road.at(i, side * (road.hw[i] + 2.5))
                    ix, iz = x + HX, z + HZ
                    if not (0 <= ix < NX and 0 <= iz < NZ) or self.rid[ix, iz] != r or self.margin[ix, iz] <= 0 or self.W[ix, iz]:
                        continue
                    y = (int(road.h[i]) + 2) // 2
                    self.put(x, y, z, WALK)
                    for up in range(1, 5):
                        self.put(x, y + up, z, POST)
                    self.put(x, y + 5, z, LAMP)
        ring = self.roads.index(self.ring)
        mine = (self.rid == ring) & (self.margin <= 0) & (np.abs(self.lat) >= 1.5)
        for block, (x0, x1, z0, z1) in ((LINE, (124, 127, -240, -200)), (SECTOR, (40, 43, 150, 210)), (SECTOR, (-280, -240, -182, -179))):
            for ix, iz in zip(*np.nonzero(mine[x0 + HX:x1 + 1 + HX, z0 + HZ:z1 + 1 + HZ])):
                self.put(x0 + ix, 0, z0 + iz, block)

    # ------------------------------------------------------------ buildings
    def claim(self, x0, x1, z0, z1):
        self.reserved[x0 + HX:x1 + 1 + HX, z0 + HZ:z1 + 1 + HZ] = True

    def curtain(self, x0, x1, z0, z1, y0, y1, frame, glass, lights, pilasters):
        """A storey-banded glass front with a dark wall behind it, in which some windows are lit."""
        self.fill(x0, x1, y1, y1, z0, z1, frame)
        for y in range(y0, y1):
            band = (y - y0) % 4 == 3
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    edge_x, edge_z = x in (x0, x1), z in (z0, z1)
                    if edge_x or edge_z:
                        along = (z - z0) if edge_x else (x - x0)
                        solid = band or (edge_x and edge_z) or (pilasters and along % pilasters == 0)
                        self.put(x, y, z, frame if solid else glass)
                    elif x in (x0 + 1, x1 - 1) or z in (z0 + 1, z1 - 1):
                        self.put(x, y, z, "minecraft:black_concrete")
        for y in range(y0 + 1, y1, 4):
            for face in range(4):
                length = (x1 - x0 if face < 2 else z1 - z0) - 3
                at = 2
                while at < length:
                    run = self.rng.randint(2, 5)
                    if self.rng.random() < 0.3:
                        for k in range(at, min(at + run, length + 1)):
                            self.put(*((x0 + k, y, z0 + 1), (x0 + k, y, z1 - 1), (x0 + 1, y, z0 + k), (x1 - 1, y, z0 + k))[face], lights)
                    at += run + 1

    def residences(self):
        # Replace complete lots only, keeping the original skyline RNG and tile boundaries.
        for x, z, w, d in sorted(self.lots, key=lambda lot: math.hypot(lot[0], lot[1])):
            name = ("apartments", "hotel", "plaza")[len(self.districts) % 3]
            width = 13 if name == "plaza" else 17
            if w < width or d < 13 or (x + HX) % TILE + width >= TILE:
                continue
            front = z + (d - 13) // 2
            if (front + HZ) % TILE + 13 >= TILE:
                continue
            if any(math.hypot(x - a, front - b) < 55 for a, b, _ in self.districts):
                continue
            for xx in range(x, x + w):
                for zz in range(z, z + d):
                    for y in range(1, TOP + 1):
                        self.world.pop((xx, y, zz), None)
                    self.put(xx, 0, zz, "minecraft:smooth_stone")
            self.districts.append((x, front, name))
            if len(self.districts) == 9:
                break
        print("City addresses (x, z, building):", self.districts)

    def tower(self, x0, z0, w, d, height):
        self.lots.append((x0, z0, w, d))
        frame = self.rng.choice(["minecraft:white_concrete", "minecraft:light_gray_concrete", "minecraft:gray_concrete", "minecraft:smooth_quartz",
                                 "minecraft:polished_andesite", "minecraft:cyan_terracotta"])
        glass = self.rng.choice(["minecraft:light_blue_stained_glass", "minecraft:cyan_stained_glass", "minecraft:blue_stained_glass",
                                 "minecraft:gray_stained_glass", "minecraft:light_gray_stained_glass", "minecraft:white_stained_glass"])
        lights = self.rng.choice(["minecraft:ochre_froglight", "minecraft:pearlescent_froglight", LAMP])
        pilasters = self.rng.choice([0, 0, 3, 4])
        x1, z1 = x0 + w - 1, z0 + d - 1
        self.fill(x0, x1, 0, 0, z0, z1, frame)
        height -= height % 4
        split = height if self.rng.random() < 0.45 or min(w, d) < 14 else 4 * round(height * self.rng.uniform(0.5, 0.75) / 4)
        self.curtain(x0, x1, z0, z1, 1, split, frame, glass, lights, pilasters)
        if split < height:
            inset = self.rng.choice([2, 3])
            x0, x1, z0, z1 = x0 + inset, x1 - inset, z0 + inset, z1 - inset
            self.curtain(x0, x1, z0, z1, split + 1, height, frame, glass, lights, pilasters)
        # Plant on the roof, and a mast on the tall ones
        self.fill(x0 + 2, x1 - 2, height + 1, height + 2, z0 + 2, z1 - 2, "minecraft:light_gray_concrete")
        if height >= 40:
            cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
            for y in range(height + 3, height + 9):
                self.put(cx, y, cz, "minecraft:iron_bars")
            self.put(cx, height + 9, cz, "minecraft:redstone_block")

    def house(self, x0, z0, w, d, height):
        wall = self.rng.choice(["minecraft:bricks", "minecraft:white_terracotta", "minecraft:yellow_terracotta", "minecraft:orange_terracotta",
                                "minecraft:light_gray_terracotta", "minecraft:pink_terracotta", "minecraft:smooth_sandstone", "minecraft:stone_bricks"])
        roof = self.rng.choice(["minecraft:red_terracotta", "minecraft:brown_terracotta", "minecraft:terracotta", "minecraft:deepslate_tiles"])
        x1, z1 = x0 + w - 1, z0 + d - 1
        height -= height % 4
        self.fill(x0, x1, 0, 0, z0, z1, "minecraft:stone_bricks")
        for y in range(1, height + 1):
            storey, level = (y - 1) // 4, (y - 1) % 4
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    edge_x, edge_z = x in (x0, x1), z in (z0, z1)
                    if not (edge_x or edge_z):
                        if level == 3:
                            lit = (x - x0) % 5 == 2 and (z - z0) % 5 == 2 and (x * 7 + z * 3 + storey) % 3 != 0
                            self.put(x, y, z, "minecraft:ochre_froglight" if lit else "minecraft:spruce_planks")
                        continue
                    along = (z - z0) if edge_x else (x - x0)
                    length = (d if edge_x else w) - 1
                    window = level in (1, 2) and 0 < along < length and not (edge_x and edge_z) and along % 3 != 0
                    if storey == 0:
                        self.put(x, y, z, "minecraft:glass" if level < 3 and 0 < along < length and along % 4 != 0 else "minecraft:stone_bricks")
                    else:
                        self.put(x, y, z, "minecraft:glass" if window else wall)
        # A hipped roof of shrinking courses
        for k in range(min(4, (min(w, d) + 1) // 2)):
            self.fill(x0 + k, x1 - k, height + 1 + k, height + 1 + k, z0 + k, z1 - k, roof)

    def shed(self, x0, z0, w, d, height):
        wall = self.rng.choice(["minecraft:light_gray_terracotta", "minecraft:cyan_terracotta", "minecraft:white_concrete", "minecraft:red_terracotta"])
        x1, z1 = x0 + w - 1, z0 + d - 1
        self.fill(x0, x1, 0, 0, z0, z1, "minecraft:smooth_stone")
        for y in range(1, height + 1):
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    if x in (x0, x1) or z in (z0, z1):
                        door = y <= 4 and z == z0 and abs(x - (x0 + x1) // 2) <= 2
                        self.put(x, y, z, "minecraft:gray_concrete" if door else wall)
        self.fill(x0, x1, height + 1, height + 1, z0, z1, "minecraft:gray_concrete")
        self.fill(x0 + 2, x1 - 2, height + 2, height + 2, z0 + 2, z1 - 2, "minecraft:light_gray_concrete")

    def build(self):
        """Fills what the roads, the water and the hill leave free with buildings, the largest that fit."""
        blocked = np.ones((NX, NZ), dtype=bool)
        kinds = {}
        for ix in range(4, NX - 4):
            for iz in range(4, NZ - 4):
                where = self.district(ix, iz)
                if where in ("centre", "old town", "harbour") and self.margin[ix, iz] > self.skirt[ix, iz] + 0.5 and self.T[ix, iz] == 0 \
                        and self.river[ix, iz] > 12 and not self.reserved[ix, iz]:
                    blocked[ix, iz] = False
                    kinds[(ix, iz)] = where
        sizes = {"centre": [(26, 26), (22, 26), (26, 20), (20, 20), (18, 22), (22, 16), (16, 16), (14, 14), (12, 12)],
                 "old town": [(18, 14), (14, 18), (16, 12), (12, 14), (12, 12), (10, 12), (10, 10)],
                 "harbour": [(30, 18), (18, 28), (22, 16), (16, 14), (12, 12)]}
        gap = {"centre": 3, "old town": 0, "harbour": 4}
        self.count = {"centre": 0, "old town": 0, "harbour": 0}
        for ix in range(4, NX - 4):
            for iz in range(4, NZ - 4):
                if blocked[ix, iz]:
                    continue
                where = kinds[(ix, iz)]
                options = sizes[where][:]
                head = options[:4]
                self.rng.shuffle(head)
                for w, d in head + options[4:]:
                    if ix + w > NX - 4 or iz + d > NZ - 4 or blocked[ix:ix + w, iz:iz + d].any():
                        continue
                    x, z = ix - HX, iz - HZ
                    if where == "centre":
                        near = math.hypot(x + w / 2 - CIRCUS[0], z + d / 2 - CIRCUS[1])
                        self.tower(x, z, w, d, min(56, int(16 + 44 * math.exp(-(near / 95) ** 2) * self.rng.uniform(0.55, 1.0) + self.rng.uniform(0, 8))))
                    elif where == "old town":
                        self.house(x, z, w, d, self.rng.choice([8, 12, 12, 16]))
                    elif self.rng.random() < 0.6:
                        self.shed(x, z, w, d, self.rng.choice([6, 7, 9]))
                    else:
                        self.containers(x, z, w, d)
                    self.count[where] += 1
                    g = gap[where]
                    blocked[max(0, ix - g):ix + w + g, max(0, iz - g):iz + d + g] = True
                    break
        self.free = ~blocked

    def containers(self, x0, z0, w, d):
        colours = ["red", "blue", "green", "orange", "white", "yellow", "cyan"]
        for x in range(x0, x0 + w - 5, 7):
            for z in range(z0, z0 + d - 1, 3):
                for level in range(self.rng.randint(0, 3)):
                    self.fill(x, x + 5, 1 + 2 * level, 2 + 2 * level, z, z + 1, "minecraft:%s_concrete" % self.rng.choice(colours))

    # ------------------------------------------------------------ landmarks
    def landmarks(self):
        self.station(10, -21)
        self.garage(48, -21)
        self.showroom(96, -21)
        self.car_park(108, -91)
        # The roundabout: an obelisk in a bed of flowers
        cx, cz = CIRCUS
        self.claim(cx - 9, cx + 9, cz - 9, cz + 9)
        for y in range(1, 14):
            self.put(cx, y, cz, "minecraft:smooth_quartz" if y < 13 else LAMP)
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            self.put(cx + dx, 1, cz + dz, "minecraft:smooth_quartz")
        for a in range(0, 360, 30):
            self.put(cx + round(4 * math.cos(math.radians(a))), 1, cz + round(4 * math.sin(math.radians(a))), "minecraft:red_tulip" if a % 60 else "minecraft:oxeye_daisy")
        # The park: paths that cross, a pond, lamps
        for x in range(8, 77):
            for z in range(-152, -107):
                u, v = (x - 8) / 68, (z + 152) / 44
                if math.hypot(x - 42, z + 130) < 6:
                    self.put(x, 0, z, WATER)
                    self.put(x, -1, z, BED)
                elif math.hypot(x - 42, z + 130) < 8 or abs(u - v) < 0.03 or abs(u + v - 1) < 0.03:
                    self.put(x, 0, z, "minecraft:gravel")
        for x, z in ((24, -142), (60, -142), (24, -118), (60, -118)):
            for y in range(1, 4):
                self.put(x, y, z, POST)
            self.put(x, 4, z, LAMP)
        # The lookout at the top of the pass: a rail round it and a mast
        sx, sz, sh = self.summit
        ground = sh // 2
        for a in range(0, 360, 2):
            x, z = int(math.floor(sx + 11.5 * math.cos(math.radians(a)))), int(math.floor(sz + 11.5 * math.sin(math.radians(a))))
            if self.G[x + HX, z + HZ] < ground - 1 and self.margin[x + HX, z + HZ] > 0.3:
                self.put(x, ground + 1, z, WALL)
        mx, mz = int(sx) + 8, int(sz) - 7
        for y in range(ground + 1, ground + 13):
            self.put(mx, y, mz, "minecraft:iron_bars")
        self.put(mx, ground + 13, mz, "minecraft:redstone_block")
        self.car("rally_car", sx - 2.5, sz - 9.0, 0, 0xD9A21B, ground)
        self.car("motorbike", sx + 2.5, sz - 9.5, 0, 0xA01C1C, ground)
        # The lighthouse on its mole
        for z in range(192, 236):
            for x in range(238, 243):
                self.put(x, 0, z, BRICKS)
                self.put(x, -1, z, BRICKS)
        for y in range(1, 19):
            for dx in range(-3, 4):
                for dz in range(-3, 4):
                    r = math.hypot(dx, dz)
                    if y < 15 and 2.2 <= r < 3.3:
                        self.put(240 + dx, y, 230 + dz, "minecraft:red_concrete" if (y - 1) // 3 % 2 else "minecraft:white_concrete")
                    elif y == 15 and r < 4.3:
                        self.put(240 + dx, y, 230 + dz, "minecraft:polished_andesite")
                    elif y in (16, 17) and r < 2.3:
                        self.put(240 + dx, y, 230 + dz, LAMP if r < 1 else "minecraft:glass")
                    elif y == 18 and r < 2.3:
                        self.put(240 + dx, y, 230 + dz, "minecraft:red_concrete")

    def station(self, x0, z0):
        """The filling station: two islands of pumps under a canopy, open to the street on its north side."""
        x1, z1 = x0 + 28, z0 + 18
        self.claim(x0, x1, z0, z1)
        self.fill(x0, x1, 0, 0, z0, z1, ROAD)
        for x in (x0 + 8, x0 + 20):
            self.fill(x, x, 1, 1, z0 + 3, z0 + 9, "minecraft:smooth_stone_slab")
            self.put(x, 1, z0 + 4, "golfgti:fuel_pump[facing=east]")
            self.put(x, 1, z0 + 8, "golfgti:fuel_pump[facing=west]")
            for z in (z0 + 2, z0 + 10):
                self.fill(x, x, 1, 5, z, z, "minecraft:white_concrete")
        self.fill(x0 + 4, x0 + 24, 6, 6, z0 + 1, z0 + 11, "minecraft:white_concrete")
        self.fill(x0 + 4, x0 + 24, 7, 7, z0 + 1, z0 + 11, "minecraft:red_concrete")
        self.fill(x0 + 5, x0 + 23, 7, 7, z0 + 2, z0 + 10, "minecraft:white_concrete")
        for x in (x0 + 8, x0 + 14, x0 + 20):
            for z in (z0 + 4, z0 + 8):
                self.put(x, 6, z, LAMP)
        # The shop behind
        self.fill(x0 + 6, x0 + 22, 0, 0, z0 + 13, z1, WALK)
        for y in range(1, 5):
            for x in range(x0 + 6, x0 + 23):
                for z in range(z0 + 13, z1 + 1):
                    if x in (x0 + 6, x0 + 22) or z in (z0 + 13, z1):
                        front = z == z0 + 13 and y < 4 and x0 + 7 < x < x0 + 21
                        self.put(x, y, z, AIR if front and x0 + 13 <= x <= x0 + 14 and y < 3 else "minecraft:glass" if front else "minecraft:white_concrete")
        self.fill(x0 + 6, x0 + 22, 5, 5, z0 + 13, z1, "minecraft:red_concrete")
        self.put(x0 + 14, 4, z0 + 15, LAMP)

    def garage(self, x0, z0):
        """The customs garage: a bay behind a roller shutter with the workbench, and the mechanic."""
        x1, z1 = x0 + 22, z0 + 18
        self.claim(x0, x1, z0, z1)
        self.fill(x0, x1, 0, 0, z0, z1, ROAD)
        bx0, bx1, bz0, bz1 = x0 + 4, x0 + 18, z0 + 6, z1
        self.fill(bx0, bx1, 0, 0, bz0, bz1, WALK)
        self.fill(bx0 + 5, bx0 + 9, 0, 0, bz0 + 3, bz0 + 7, "golfgti:customs_floor")
        for y in range(1, 6):
            for x in range(bx0, bx1 + 1):
                for z in range(bz0, bz1 + 1):
                    if x in (bx0, bx1) or z in (bz0, bz1):
                        opening = z == bz0 and bx0 + 4 <= x <= bx0 + 10 and y <= 4
                        self.put(x, y, z, ("golfgti:roller_shutter[facing=north]" if y == 4 else AIR) if opening else "minecraft:orange_terracotta" if y < 5 else "minecraft:black_concrete")
        self.fill(bx0, bx1, 6, 6, bz0, bz1, "minecraft:gray_concrete")
        self.put(bx0 + 7, 5, bz0 - 1, "golfgti:customs_sign[facing=north]")
        self.put(bx0 + 7, 1, bz1 - 1, "golfgti:customs_workbench[facing=north]")
        self.put(bx0 + 1, 1, bz1 - 1, "golfgti:tool_chest[facing=north]")
        self.put(bx0 + 2, 1, bz1 - 1, "golfgti:oil_drum[facing=north]")
        self.put(bx1 - 1, 1, bz1 - 1, "golfgti:tool_chest[facing=north]")
        self.put(bx1 - 1, 1, bz0 + 2, "golfgti:tyre_stack[tyres=3]")
        self.put(bx1 - 1, 1, bz0 + 3, "golfgti:tyre_stack[tyres=2]")
        for x, z in ((bx0 + 3, bz0 + 5), (bx0 + 11, bz0 + 5), (bx0 + 7, bz0 + 9)):
            self.put(x, 5, z, LAMP)
        for x in (bx0 + 3, bx0 + 11):
            self.put(x, 1, bz0 - 2, "golfgti:traffic_cone[facing=north]")
        self.put(x0 + 1, 1, z0 + 8, "golfgti:tyre_stack[tyres=3]")
        self.summon("garage_mechanic", bx0 + 12.5, 0, bz1 - 2.5, 180)

    def showroom(self, x0, z0):
        """The car shop: an empty glazed hall with the dealer at his desk; what is bought is put on the forecourt."""
        x1, z1 = x0 + 30, z0 + 18
        self.claim(x0, x1, z0, z1)
        self.fill(x0, x1, 0, 0, z0, z1, PAVING)
        bx0, bx1, bz0, bz1 = x0 + 3, x0 + 27, z0 + 7, z1
        self.fill(bx0, bx1, 0, 0, bz0, bz1, "minecraft:smooth_quartz")
        self.fill(bx0 + 1, bx1 - 1, 0, 0, bz0 + 1, bz1 - 1, "golfgti:showroom_tile")
        for y in range(1, 7):
            for x in range(bx0, bx1 + 1):
                for z in range(bz0, bz1 + 1):
                    if x in (bx0, bx1) or z in (bz0, bz1):
                        corner = x in (bx0, bx1) and z in (bz0, bz1)
                        door = z == bz0 and bx0 + 11 <= x <= bx0 + 13 and y <= 3
                        glazed = y < 5 and not corner and z != bz1
                        self.put(x, y, z, AIR if door else "minecraft:light_blue_stained_glass" if glazed else "minecraft:smooth_quartz")
        self.fill(bx0, bx1, 7, 7, bz0, bz1, "minecraft:smooth_quartz")
        for x in range(bx0 + 4, bx1 - 2, 6):
            self.put(x, 6, bz0 + 5, LAMP)
        self.put(bx0 + 12, 6, bz0 - 1, "golfgti:dealership_sign[facing=north]")
        self.put(bx0 + 12, 1, bz1 - 3, "golfgti:dealer_desk[facing=north]")
        self.put(bx0 + 14, 1, bz1 - 1, "golfgti:key_cabinet[facing=north]")
        self.summon("car_dealer", bx0 + 12.5, 0, bz1 - 1.5, 180)
        for x in (bx0 + 8, bx0 + 22):
            self.put(x, 1, bz0 + 2, "golfgti:price_board[facing=north]")
        # Three cars stood on the forecourt once; their paint is still drawn so that the rest of the city stays as it was
        for _ in range(3):
            self.rng.choice(PAINT)

    def car_park(self, x0, z0):
        """Where the city is entered: bays of cars that are anybody's."""
        x1, z1 = x0 + 36, z0 + 22
        self.claim(x0, x1, z0, z1)
        self.fill(x0, x1, 0, 0, z0, z1, ROAD)
        self.spawn = (x0 + 18, z0 + 11)
        kinds = ["coupe", "saloon", "rally_car", "estate", "pickup", "motorbike", "crew_pickup", "coupe", "police_car", "saloon"]
        for row, z in enumerate((z0 + 1, z1 - 6)):
            for bay in range(9):
                x = x0 + 2 + 4 * bay
                self.fill(x, x, 0, 0, z, z + 5, WHITE)
                if bay < 8 and (bay + row) % 2 == 0:
                    self.car(kinds[(bay + row * 5) % len(kinds)], x + 2.5, z + 3.0, 180 if row == 0 else 0)
        for x in (x0, x1):
            for z in (z0, z1):
                for y in range(1, 5):
                    self.put(x, y, z, POST)
                self.put(x, 5, z, LAMP)

    # ------------------------------------------------------------ trees and parked cars
    def tree(self, x, z, kind, tall=False):
        y = self.top(x, z)
        if self.world.get((x, y, z)) not in (GRASS, PAVING, SAND, WALK, WALK + "_slab"):
            return False
        if self.world[(x, y, z)] == WALK + "_slab":
            self.world[(x, y, z)] = GRASS
        if any((x + a, y + up, z + b) in self.world for a in (-1, 0, 1) for b in (-1, 0, 1) for up in (2, 3)):
            return False
        if kind == "palm":
            height = self.rng.randint(5, 7)
            for up in range(1, height + 1):
                self.put(x, y + up, z, "minecraft:jungle_log")
            for a, b in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1), (2, 0), (-2, 0), (0, 2), (0, -2)):
                self.put(x + a, y + height + (0 if abs(a) + abs(b) == 2 else 1), z + b, "minecraft:jungle_leaves[persistent=true]")
            return True
        spruce = kind == "spruce"
        log, leaves = ("minecraft:spruce_log", "minecraft:spruce_leaves[persistent=true]") if spruce else \
            ("minecraft:birch_log", "minecraft:birch_leaves[persistent=true]") if kind == "birch" else ("minecraft:oak_log", "minecraft:oak_leaves[persistent=true]")
        height = self.rng.randint(5, 8) if spruce else self.rng.randint(7, 8) if tall else self.rng.randint(4, 6)
        for up in range(1, height + 1):
            self.put(x, y + up, z, log)
        for up in range(3 if spruce else height - 2, height + 2):
            radius = (2 if (height + 1 - up) % 2 == 0 else 1) if spruce else (2 if up < height else 1)
            if spruce and up > height - 1:
                radius = 1 if up == height else 0
            for a in range(-radius, radius + 1):
                for b in range(-radius, radius + 1):
                    if ((a, b) != (0, 0) or up > height) and (abs(a) + abs(b) < 2 * radius or radius == 0 or (a + b + up) % 2 == 0):
                        self.put(x + a, y + up, z + b, leaves)
        return True

    def plant(self):
        planted = {"spruce": 0, "oak": 0, "birch": 0, "palm": 0}
        # Along the streets, between the lamps
        for r, road in enumerate(self.roads):
            if road.kind not in ("street", "avenue"):
                continue
            for n, i in enumerate(range(8 + int(9 / STEP), road.n - 8, int(18 / STEP))):
                if road.junction[i] < 9 or road.h[i] > 0:
                    continue
                side = -1 if n % 2 else 1
                x, z = road.at(i, side * (road.hw[i] + 1.5))
                ix, iz = x + HX, z + HZ
                if 2 <= ix < NX - 2 and 2 <= iz < NZ - 2 and self.rid[ix, iz] == r and self.margin[ix, iz] > 0 and not self.W[ix, iz] \
                        and not self.reserved[ix - 4:ix + 5, iz - 4:iz + 5].any():
                    # Tall ones, for a bus to pass under
                    planted["oak"] += self.tree(x, z, "birch" if road.kind == "avenue" else "oak", tall=True)
        # On the hill, in the parks, round the outside and along the sea front
        tries = 0
        while tries < 6200:
            tries += 1
            ix, iz = self.rng.randrange(3, NX - 3), self.rng.randrange(3, NZ - 3)
            x, z = ix - HX, iz - HZ
            if self.margin[ix, iz] < self.skirt[ix, iz] + 2.5 or self.W[ix - 2:ix + 3, iz - 2:iz + 3].any() or self.reserved[ix, iz]:
                continue
            where = self.district(ix, iz)
            if where == "hill":
                kind = "spruce" if self.rng.random() < 0.7 else "birch"
            elif where == "park":
                kind = self.rng.choice(["oak", "oak", "birch"])
            elif where == "belt":
                kind = "palm" if self.world.get((x, 0, z)) == SAND or z > 150 else self.rng.choice(["oak", "birch", "spruce"])
                if kind == "palm" and z >= self.coast[ix, iz] - 9:
                    continue
            elif where == "old town" and self.free[ix - 2:ix + 3, iz - 2:iz + 3].all() and tries % 2:
                kind = "oak"
            else:
                continue
            if self.tree(x, z, kind):
                planted[kind] += 1
        self.planted = planted

    def park_cars(self):
        """A bus at a stop, lorries in the harbour, a few cars left at the kerb."""
        for name, i, kind, side in (("second", 60, "bus", 1), ("dock road", 70, "dump_truck", 1), ("dock road", 120, "bulldozer", -1),
                                    ("quay", 150, "box_truck", -1), ("south", 180, "saloon", 1), ("south", 420, "estate", -1),
                                    ("first", 200, "coupe", 1), ("third", 330, "pickup", -1), ("mill lane", 50, "crew_pickup", 1),
                                    ("riverside", 260, "coupe", 1), ("high street", 440, "saloon", -1)):
            road = next(r for r in self.roads if r.name == name)
            x = road.X[i] - math.sin(road.TH[i]) * side * 3.2
            z = road.Z[i] + math.cos(road.TH[i]) * side * 3.2
            self.car(kind, x, z, math.degrees(road.TH[i]) - 90 + (0 if side > 0 else 180))

    # ------------------------------------------------------------ output
    def boxes(self, levels):
        """Rectangles of one block a level, joined upwards where the levels above repeat them."""
        runs = {}
        for y in sorted(levels):
            for box in rectangles(levels[y]):
                runs.setdefault(box, []).append(y)
        out = []
        for (x0, x1, z0, z1, block), ys in runs.items():
            limit = max(1, 32768 // ((x1 - x0 + 1) * (z1 - z0 + 1)))
            start = prev = ys[0]
            for y in ys[1:] + [None]:
                if y is None or y != prev + 1 or y - start >= limit:
                    out.append((start, x0, z0, x1, prev, z1, block))
                    start = y
                prev = y
        return sorted(out)

    def write(self):
        folder = os.path.join(DATA, "function", NAME)
        os.makedirs(folder, exist_ok=True)
        for old in os.listdir(folder):
            os.remove(os.path.join(folder, old))
        tag = "golfgti_" + NAME
        tiles = [(tx, tz) for tx in range(-HX, HX, TILE) for tz in range(-HZ, HZ, TILE)]
        levels = {}
        for (x, y, z), block in self.world.items():
            levels.setdefault(((x + HX) // TILE, (z + HZ) // TILE), {}).setdefault(y, {})[(x, z)] = block
        total = 0
        for n, (tx, tz) in enumerate(tiles):
            out = ["# Generated by tools/gen_city.py; edit that, not this.", "tag @s add gg_%d" % n, "tag @s add gg_busy",
                   "execute positioned %s ~-8 %s run kill @e[tag=golfgti_city,dx=%d,dy=%d,dz=%d]" % (rel(tx), rel(tz), TILE - 1, TOP + 8, TILE - 1)]
            for x in range(tx, tx + TILE, 32):
                for z in range(tz, tz + TILE, 32):
                    for y in range(0, TOP, 24):
                        out.append("fill %s %s %s %s %s %s minecraft:air" % (rel(x), rel(y), rel(z), rel(x + 31), rel(y + 23), rel(z + 31)))
            out.append("fill %s ~-2 %s %s ~-2 %s minecraft:stone" % (rel(tx), rel(tz), rel(tx + TILE - 1), rel(tz + TILE - 1)))
            for y0, x0, z0, x1, y1, z1, block in self.boxes(levels.get(((tx + HX) // TILE, (tz + HZ) // TILE), {})):
                if (x0, y0, z0) == (x1, y1, z1):
                    out.append("setblock %s %s %s %s" % (rel(x0), rel(y0 - 1), rel(z0), block))
                else:
                    out.append("fill %s %s %s %s %s %s %s" % (rel(x0), rel(y0 - 1), rel(z0), rel(x1), rel(y1 - 1), rel(z1), block))
            for x, z, building in self.districts:
                if tx <= x < tx + TILE and tz <= z < tz + TILE:
                    out.append("place template golfgti:village/plains/%s %s ~-1 %s" % (building, rel(x), rel(z)))
                    out.append("setblock %s ~ %s minecraft:air" % (rel(x), rel(z + 6)))
                    if building == "plaza":
                        for dz in (4, 6, 8):
                            out.append('summon minecraft:villager %s ~ %s {PersistenceRequired:1b,Tags:["golfgti_city"]}'
                                       % (rel(x + 2), rel(z + dz)))
            for x, y, z, command in self.entities:
                if tx <= x < tx + TILE and tz <= z < tz + TILE:
                    out.append(command % ("~%.1f" % x, "~%.1f" % y if y else "~", "~%.1f" % z))
            total += len(out)
            with open(os.path.join(folder, "tile_%d.mcfunction" % n), "w") as f:
                f.write("\n".join(out) + "\n")

        marker = "@e[type=minecraft:marker,tag=%s" % tag
        start = ["# Generated by tools/gen_city.py; edit that, not this.",
                 "# Builds the city around whoever runs it: /function golfgti:%s" % NAME,
                 "kill %s]" % marker,
                 'summon minecraft:marker ~ ~ ~ {Tags:["golfgti_site","%s"]}' % tag]
        tick = ["# Lays one tile of the city a turn, as soon as the ground it stands on is loaded",
                "tag %s] remove gg_busy" % marker]
        done = ['tellraw @a {"text":"The city is built. You are in the car park by the roundabout: take any car. The Ring round the city times your laps.","color":"gold"}']
        for n, (tx, tz) in enumerate(tiles):
            start.append("forceload add %s %s %s %s" % (rel(tx), rel(tz), rel(tx + TILE - 1), rel(tz + TILE - 1)))
            done.append("forceload remove %s %s %s %s" % (rel(tx), rel(tz), rel(tx + TILE - 1), rel(tz + TILE - 1)))
            corners = " ".join("if loaded %s ~ %s" % (rel(x), rel(z)) for x, z in
                               ((tx, tz), (tx + TILE - 1, tz), (tx, tz + TILE - 1), (tx + TILE - 1, tz + TILE - 1), (tx + TILE // 2, tz + TILE // 2)))
            tick.append("execute as %s,tag=!gg_%d,tag=!gg_busy] at @s %s run function golfgti:%s/tile_%d" % (marker, n, corners, NAME, n))
        start.append('tellraw @s {"text":"Building the city: %d by %d blocks, in %d parts. Stay where you are until it says it is built.","color":"gold"}'
                     % (NX, NZ, len(tiles)))
        start.append("schedule function golfgti:%s/tick 10t" % NAME)
        tick.append("execute as %s%s] at @s run function golfgti:%s/done" % (marker, "".join(",tag=gg_%d" % n for n in range(len(tiles))), NAME))
        tick.append("execute if entity %s] run schedule function golfgti:%s/tick 3t" % (marker, NAME))
        done.append("tp @a[distance=..48] %s ~ %s 0 0" % (rel(self.spawn[0]), rel(self.spawn[1])))
        done.append("kill @s")
        for path, lines in ((os.path.join(DATA, "function", NAME + ".mcfunction"), start), (os.path.join(folder, "tick.mcfunction"), tick),
                            (os.path.join(folder, "done.mcfunction"), done)):
            with open(path, "w") as f:
                f.write("\n".join(lines) + "\n")
        lengths = ", ".join("%s %d" % (road.name, round(road.n * STEP)) for road in self.roads[:2])
        print("%s: %d x %d blocks, %d blocks placed by %d commands in %d tiles; %s; %d towers, %d houses, %d in the harbour; trees %s; %d vehicles and shopkeepers"
              % (NAME, NX, NZ, len(self.world), total, len(tiles), lengths, self.count["centre"], self.count["old town"], self.count["harbour"],
                 self.planted, len(self.entities)))

    def plan(self, scale=2):
        colours = {ROAD: (88, 90, 94), WHITE: (232, 232, 228), PAVING: (176, 176, 170), GRASS: (96, 140, 62), STONE: (128, 128, 128), SAND: (222, 206, 160),
                   WATER: (64, 110, 190), BRICKS: (120, 120, 124), WALK: (160, 160, 160), LAMP: (240, 240, 200), LINE: (250, 250, 250), SECTOR: (240, 150, 30),
                   "minecraft:polished_deepslate": (70, 70, 74), "minecraft:smooth_quartz": (236, 232, 226), "minecraft:andesite": (136, 136, 138)}
        words = (("leaves", (52, 104, 48)), ("glass", (130, 180, 215)), ("red", (170, 52, 44)), ("brown", (120, 84, 60)), ("terracotta", (166, 110, 84)),
                 ("deepslate", (70, 70, 74)), ("gray", (120, 122, 126)), ("white", (228, 228, 224)), ("quartz", (236, 232, 226)), ("blue", (60, 90, 170)),
                 ("orange", (220, 130, 40)), ("yellow", (230, 200, 60)), ("green", (80, 130, 60)), ("cyan", (60, 140, 150)), ("log", (96, 72, 48)))
        tops = {}
        for (x, y, z), block in self.world.items():
            if block != AIR and y >= tops.get((x, z), (-9, None))[0]:
                tops[(x, z)] = (y, block)
        image = Image.new("RGB", (NX * scale, NZ * scale))
        px = image.load()
        for (x, z), (y, block) in tops.items():
            colour = colours.get(block.replace("_slab", ""))
            if colour is None:
                colour = next((c for word, c in words if word in block), (150, 150, 150))
            if y > 0 and block not in (WATER,):
                shade = min(1.25, 0.92 + y / 110)
                colour = tuple(min(255, int(c * shade)) for c in colour)
            for a in range(scale):
                for b in range(scale):
                    px[(x + HX) * scale + a, (z + HZ) * scale + b] = colour
        image.save(os.path.join("docs", "city.png"), optimize=True)


def main():
    city = City()
    city.write()
    city.plan()


if __name__ == "__main__":
    main()
