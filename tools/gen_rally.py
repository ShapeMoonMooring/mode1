#!/usr/bin/env python3
"""
Rally stages built by a command, like the race tracks: stand where the middle of the site should be and run

    /function golfgti:rally_stage     Pine Ridge, a gravel stage over a wooded hill
    /function golfgti:desert_stage    Dune Sea, a fast dirt stage over dunes

Where the circuits are flat, wide and paved, these are none of those: a seven-block loose road that climbs and
falls, with a jump or two, and nothing beside it but trees or sand. A stage is driven from its start arch to a
flying finish a little short of the arch again, against the clock: the car stops on the start blocks, is counted
down, and its time is taken when it crosses the finish blocks (see entity/Rally.java). Two sector bands give splits.

Pace notes. Every corner, jump and water splash has a marker in the road, numbered along the stage, which the game
reads out to the driver a few seconds before the car reaches it: "50 · RIGHT 3", "80 · HAIRPIN LEFT". Corners are
graded by their radius from 1 (tightest) to 6 (flat out), with a hairpin below 1.

The hill is made for the cars. A block-high step taken at speed throws a car (CarPhysics.vault), so the road never
rises by more than half a block at a time, and never sooner than four blocks after the last rise: slabs laid on the
road. A car reads the ground half a block under its feet, so on a slab it still finds the road's own surface
underneath and the whole stage is loose going. Downhill the road may drop as it likes, which is what a jump is.

Run from the repository root: python3 tools/gen_rally.py   (needs numpy and Pillow; reads gen_tracks.py)
"""
import json
import math
import os
import random
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import block_art
import gen_tracks
from gen_tracks import ASSETS, DATA, SECTOR, STEP, TILE, Site, trace

HW = 3.5            # half the width of the road
SHOULDER = 2.0      # the verge beside it, at the road's height
BLEND = 16.0        # over this distance the ground goes from the road's height to the hill's
RISE = 4.0          # blocks of road between one half-block rise and the next
FORD_HALF = 11      # how far the stream reaches to either side of the road
RUN_OUT = 44        # blocks of road between the flying finish and the start arch

START = "golfgti:stage_start"
FINISH = "golfgti:stage_finish"
GRAVEL = "minecraft:gravel"
DIRT = "minecraft:dirt"
STONE = "minecraft:stone"
WATER = "minecraft:water"
HAY = "minecraft:hay_block"
WHITE = "minecraft:white_concrete"
RED = "minecraft:red_concrete"

# The stage, driven clockwise from the start arch, heading west. A fourth entry names a corner; a fifth is what the
# road does there: ("climb", blocks) or ("fall", blocks) spread over the segment, "jump", "ford".
PINE_RIDGE = [
    ("s", 60, None, None),
    ("r", 34, 55, "FOREST"),
    ("s", 30, None, "ford"),
    ("l", 26, 50, None),
    ("s", 24, None, None),
    ("r", 22, 85, "QUARRY"),
    ("s", None, None, ("climb", 1.5)),
    ("r", 10, 172, "HAIRPIN 1", ("climb", 1.5)),
    ("s", 44, None, ("climb", 1.5)),
    ("l", 10, 172, "HAIRPIN 2", ("climb", 1.5)),
    ("s", 44, None, ("climb", 1.5)),
    ("r", 10, 172, "HAIRPIN 3", ("climb", 1.0)),
    ("s", 44, None, ("climb", 0.5)),
    ("l", 14, 82, "SUMMIT"),
    ("s", 76, None, "jump"),
    ("r", 38, 70, "RIDGE", ("fall", 2.0)),
    ("l", 24, 40, "ESSES", ("fall", 1.0)),
    ("s", 14, None, None),
    ("r", 24, 40, None, ("fall", 1.0)),
    ("s", None, None, ("fall", 2.0)),
    ("r", 26, 60, "LARCHES", ("fall", 1.5)),
    ("s", 30, None, None),
    ("r", 24, 50, "LAST"),
    ("s", 56, None, None),
]

# Dune Sea: long sweepers taken flat, two crests that are jumps, and one hairpin round a well.
DUNE_SEA = [
    ("s", 70, None, None),
    ("r", 60, 40, "DUNE 1"),
    ("s", 40, None, ("climb", 2.0)),
    ("l", 40, 50, "SWEEP", ("climb", 1.0)),
    ("s", 60, None, "jump"),
    ("r", 30, 100, "WELL"),
    ("s", None, None, ("climb", 2.0)),
    ("r", 12, 170, "CAMEL"),
    ("s", 50, None, ("climb", 1.0)),
    ("l", 26, 90, "ROCKS"),
    ("s", None, None, "jump"),
    ("r", 50, 130, "LONG"),
    ("s", 60, None, ("fall", 3.0)),
    ("r", 34, 60, "LAST"),
    ("s", 60, None, None),
]

FOREST = dict(
    road=GRAVEL, slab="minecraft:andesite_slab[type=bottom]", wet_slab="minecraft:andesite_slab[type=bottom,waterlogged=true]",
    verge="minecraft:coarse_dirt", ground="minecraft:grass_block", under=DIRT, park="minecraft:light_gray_concrete",
    bed=(GRAVEL, "minecraft:mossy_cobblestone"), hill=(2.2, 1.8, 1.4, 0.9), plants="spruces", colour=(96, 142, 72))
DESERT = dict(
    road="minecraft:coarse_dirt", slab="minecraft:mud_brick_slab[type=bottom]", wet_slab="minecraft:mud_brick_slab[type=bottom,waterlogged=true]",
    verge="minecraft:sand", ground="minecraft:sand", under="minecraft:sandstone", park="minecraft:smooth_sandstone",
    bed=("minecraft:sand", "minecraft:gravel"), hill=(3.0, 2.6, 2.0, 0.6), plants="desert", colour=(219, 207, 163))


def lengths(segments, solved):
    """The length of every segment, with the solved straights filled in in the order they come."""
    free = iter(solved.values())
    out = []
    for seg in segments:
        if seg[0] == "s":
            out.append(seg[1] if seg[1] is not None else next(free))
        else:
            out.append(math.radians(seg[2]) * seg[1])
    return out


def grade(radius):
    """A corner's number in the pace notes, from its radius: 0 is a hairpin, 6 is flat out."""
    for limit, number in ((12, 0), (16, 1), (22, 2), (26, 3), (34, 4), (45, 5)):
        if radius <= limit:
            return number
    return 6


def pace_notes(segments, bounds, jumps, ford, finish):
    """What the co-driver reads out, as (distance along the stage, code), in the order it comes."""
    notes = []
    for k, seg in enumerate(segments):
        if seg[0] != "s" and seg[2] >= 30:
            g = grade(seg[1])
            notes.append((bounds[k], ("hairpin_" if g == 0 else "") + ("right" if seg[0] == "r" else "left") + ("" if g == 0 else "_%d" % g)))
    notes += [(lip - 18, "jump") for lip in jumps]
    if ford:
        notes.append((ford[0] - 12, "water"))
    notes.append((finish - 25, "finish"))
    return sorted(n for n in notes if 6 < n[0] < finish)


class Stage(Site):
    def __init__(self, name, key, title, segments, theme, plants, seed):
        self.name, self.key, self.title, self.t = name, key, title, theme
        self.world = {}
        self.segments = segments
        samples, self.names, self.solved = trace([s[:4] if s[0] != "s" else s[:2] for s in segments])
        lo, hi = samples[:, :2].min(0), samples[:, :2].max(0)
        margin = 40
        self.nx = int(math.ceil((hi[0] - lo[0] + 2 * margin) / TILE)) * TILE
        self.nz = int(math.ceil((hi[1] - lo[1] + 2 * margin) / TILE)) * TILE
        self.hx, self.hz = self.nx // 2, self.nz // 2
        shift = -(lo + hi) / 2
        shift[1] = round(shift[1]) + 0.5
        shift[0] = round(shift[0])
        self.X, self.Z = samples[:, 0] + shift[0], samples[:, 1] + shift[1]
        self.TH, self.K = samples[:, 2], samples[:, 3]
        self.n = len(samples)
        self.length = self.n * STEP
        self.finish = self.length - RUN_OUT
        self.rng = random.Random(seed)
        self.reserved = set()
        self.arrival = "You are beside the start arch. Stop on the start line: you are counted down, and timed to the flying finish."
        self.raster()
        self.profile()
        self.ground()
        self.road()
        self.timing()
        self.furniture()
        getattr(self, self.t["plants"])(plants)
        self.markers()
        i = self.n - int(14 / STEP)
        self.spawn = self.at(i, 9)

    # ------------------------------------------------------------ heights
    def profile(self):
        """The road's height at every sample, in half blocks: what the segments ask for, made into steps the cars can take."""
        self.bounds = bounds = np.concatenate([[0.0], np.cumsum(lengths(self.segments, self.solved))])
        s = np.arange(self.n) * STEP
        h = np.zeros(self.n)
        level = 0.0
        self.ford, self.jumps = None, []
        for k, seg in enumerate(self.segments):
            what = seg[4] if len(seg) > 4 else seg[3] if seg[0] == "s" else None
            a, b = bounds[k], bounds[k + 1]
            inside = (s >= a) & (s < b)
            t = (s[inside] - a) / max(1e-6, b - a)
            if isinstance(what, tuple):
                change = what[1] if what[0] == "climb" else -what[1]
                assert what[0] != "climb" or change <= (b - a) / RISE * 0.5 + 1e-6, "segment %d is too short to climb %.1f" % (k, change)
                h[inside] = level + change * t
                level += change
                continue
            h[inside] = level
            if what == "jump":
                # A ramp of a block, then nothing under the wheels: the road beyond lies a block and a half lower
                lip = a + (b - a) * 0.45
                ramp = (s >= lip - 2 * RISE) & (s < lip)
                h[ramp] = level + 1.0 * (s[ramp] - (lip - 2 * RISE)) / (2 * RISE)
                after = (s >= lip) & (s < b)
                h[after] = level - 1.5
                level -= 1.5
                self.jumps.append(lip)
            elif what == "ford":
                mid = (a + b) / 2
                self.ford = (mid - 5, mid + 5)
        assert abs(level) < 1e-6, "the stage must come back down to where it started (it ends %.1f up)" % level
        h2 = np.round(h * 2).astype(int)
        if self.ford:
            lo, hi = self.ford
            h2[(s >= lo - RISE) & (s < hi + RISE)] -= 1
            h2[(s >= lo) & (s < hi)] -= 1
        # Going up, one half block at a time and four blocks of road between them
        last = -1e9
        for i in range(1, self.n):
            if h2[i] > h2[i - 1]:
                if h2[i] - h2[i - 1] > 1 or s[i] - last < RISE - 1e-6:
                    h2[i] = h2[i - 1] if s[i] - last < RISE - 1e-6 else h2[i - 1] + 1
                if h2[i] > h2[i - 1]:
                    last = s[i]
        assert h2[-1] == h2[0] == 0
        self.h2 = h2
        self.top = int(h2.max()) // 2

    def hill(self, gx, gz):
        """The shape of the land away from the road, in blocks."""
        x, z = gx - self.hx, gz - self.hz
        base, a, b, c = self.t["hill"]
        return base + a * np.sin(x / 31.0 + 1.0) * np.cos(z / 23.0) + b * np.sin((x + z) / 47.0) + c * np.cos((x - 2 * z) / 19.0)

    def ground(self):
        """How high the ground stands in every column, in blocks, and which columns are the stream."""
        gx, gz = np.meshgrid(np.arange(self.nx), np.arange(self.nz), indexing="ij")
        near = self.h2[self.idx] // 2
        hill = np.clip(self.hill(gx, gz), 0, None)
        # The land carries the road: under and beside it the ground is the road's, further out the hill's own
        w = np.clip((self.dist - (HW + SHOULDER)) / BLEND, 0, 1)
        w = w * w * (3 - 2 * w)
        self.T = np.round((1 - w) * near + w * hill).astype(int)
        s = self.idx * STEP
        self.stream = np.zeros((self.nx, self.nz), dtype=bool)
        if self.ford:
            lo, hi = self.ford
            self.stream = (s >= lo) & (s < hi) & (self.dist <= FORD_HALF)
            self.T[self.stream] = -1
        # Nothing but the stream lies below the level the site is built on
        self.T[~self.stream & (self.T < 0) & (self.dist > HW)] = 0
        # Level ground beside the start for the service park
        right = self.right & ((self.idx > self.n - int(34 / STEP)) | (self.idx < int(6 / STEP))) & (self.dist < 26)
        self.T[right] = 0
        self.park = right & (self.dist > HW + SHOULDER + 1) & (self.dist < 22)

    def column(self, x, z, top, surface):
        if top < 0:
            # The stream bed lies below what the site is built on: stone under it, or its gravel falls into any cave
            self.world[(x, top - 1, z)] = STONE
        for y in range(min(0, top), top + 1):
            self.world[(x, y, z)] = surface if y == top else self.t["under"] if y >= top - 3 else STONE

    def road(self):
        t = self.t
        for gx in range(self.nx):
            for gz in range(self.nz):
                d, i = self.dist[gx, gz], self.idx[gx, gz]
                x, z = gx - self.hx, gz - self.hz
                top = int(self.T[gx, gz])
                if d <= HW:
                    h2 = int(self.h2[i])
                    top = h2 // 2
                    self.T[gx, gz] = top
                    self.column(x, z, top, t["road"])
                    if h2 % 2:
                        self.world[(x, top + 1, z)] = t["wet_slab"] if top < 0 else t["slab"]
                    elif top < 0:
                        self.world[(x, 0, z)] = WATER
                    self.reserved.add((x, z))
                elif self.stream[gx, gz]:
                    self.column(x, z, -1, t["bed"][0] if (gx * 7 + gz * 13) % 5 else t["bed"][1])
                    self.world[(x, 0, z)] = WATER
                    self.reserved.add((x, z))
                elif d <= HW + SHOULDER:
                    self.column(x, z, top, t["verge"])
                    self.reserved.add((x, z))
                elif self.park[gx, gz]:
                    self.column(x, z, top, t["park"])
                    self.reserved.add((x, z))
                else:
                    self.column(x, z, top, t["ground"])

    def level(self, i0):
        """The nearest place where the road is flat, dry and has no slab on it for six blocks."""
        for off in sorted(range(-400, 400), key=abs):
            run = self.h2[np.arange(i0 + off - int(3 / STEP), i0 + off + int(3 / STEP)) % self.n]
            if run.min() == run.max() and run[0] % 2 == 0 and run[0] >= 0:
                return (i0 + off) % self.n
        raise AssertionError("no level road for a timing band")

    def timing(self):
        """The start under the arch, the flying finish short of it, and two sector bands: each four blocks deep."""
        def band(i0, block):
            for gx in range(self.nx):
                for gz in range(self.nz):
                    i = self.idx[gx, gz]
                    if self.dist[gx, gz] <= HW and min((i - i0) % self.n, (i0 - i) % self.n) < 2 / STEP:
                        self.world[(gx - self.hx, int(self.T[gx, gz]), gz - self.hz)] = block

        self.i_finish = self.level(int(self.finish / STEP))
        self.finish = self.i_finish * STEP
        band(0, START)
        band(self.i_finish, FINISH)
        run = self.i_finish
        self.sectors = [self.level(run // 3), self.level(2 * run // 3)]
        for i in self.sectors:
            band(i, SECTOR)

    def arch(self, i, a, b):
        """Two posts and a banner across the road."""
        for side in (-1, 1):
            x, z = self.at(i, side * (HW + 1.2))
            for y in range(1, 6):
                self.world[(x, y, z)] = a if y % 2 else b
            self.reserved.add((x, z))
        for k in range(-int(HW + 1), int(HW + 2)):
            x, z = self.at(i, k)
            for y in (6, 7):
                self.world[(x, y, z)] = b if (k + y) % 2 else a

    def furniture(self):
        self.arch(0, WHITE, RED)
        self.arch(self.i_finish, "minecraft:yellow_concrete", "minecraft:black_concrete")
        # Service tents on the paved park: a striped roof on four posts
        for n in range(3):
            i = self.n - int((8 + n * 9) / STEP)
            cx, cz = self.at(i, 14)
            for dx in (-2, 2):
                for dz in (-2, 2):
                    for y in (1, 2, 3):
                        self.world[(cx + dx, y, cz + dz)] = "minecraft:oak_fence"
            for dx in range(-3, 4):
                for dz in range(-3, 4):
                    self.world[(cx + dx, 4, cz + dz)] = "minecraft:white_wool" if (n + dx // 2) % 2 else "minecraft:red_wool"
                    self.reserved.add((cx + dx, cz + dz))
        # Straw bales round the outside of the tight corners
        for i in range(0, self.n, int(2 / STEP)):
            k = self.K[i]
            if abs(k) < 1 / 16.0:
                continue
            x, z = self.at(i, -(HW + SHOULDER + 0.6) if k > 0 else HW + SHOULDER + 0.6)
            gx, gz = x + self.hx, z + self.hz
            if 0 <= gx < self.nx and 0 <= gz < self.nz and (x, 0, z) in self.world and not self.stream[gx, gz]:
                self.world[(x, int(self.T[gx, gz]) + 1, z)] = HAY + ("[axis=x]" if (i // 4) % 2 else "[axis=z]")
                self.reserved.add((x, z))

    def markers(self):
        """The stage's name at its start and its pace notes along it, as markers the game finds from a passing car."""
        def summon(s, tags):
            i = int(s / STEP) % self.n
            x, z = self.at(i, 0)
            y = self.h2[i] // 2 + 1
            return "summon minecraft:marker %s %s %s {Tags:[%s]}" % (gen_tracks.rel(x), gen_tracks.rel(y), gen_tracks.rel(z), ",".join('"%s"' % t for t in tags))

        self.notes = pace_notes(self.segments, self.bounds, self.jumps, self.ford, self.finish)
        reach = int(math.hypot(self.hx, self.hz)) + 16
        self.summons = ["kill @e[type=minecraft:marker,tag=golfgti_rally,distance=..%d]" % reach,
                        summon(0, ["golfgti_rally", "golfgti_stage", "gs:" + self.key])]
        for n, (s, code) in enumerate(self.notes):
            self.summons.append(summon(s, ["golfgti_rally", "golfgti_note", "gn:%d:%s" % (n, code)]))

    # ------------------------------------------------------------ what grows
    def free(self, gx, gz, clear=2):
        x, z = gx - self.hx, gz - self.hz
        if self.dist[gx, gz] < HW + SHOULDER + 1.5 or self.stream[gx, gz] or self.park[gx, gz]:
            return False
        return not any((x + a, z + b) in self.reserved for a in range(-clear, clear + 1) for b in range(-clear, clear + 1))

    def spruces(self, count):
        """Spruces, right up to the road's edge."""
        log, leaves = "minecraft:spruce_log", "minecraft:spruce_leaves[persistent=true]"
        planted = 0
        for _ in range(count * 6):
            if planted == count:
                break
            gx, gz = self.rng.randrange(3, self.nx - 3), self.rng.randrange(3, self.nz - 3)
            x, z = gx - self.hx, gz - self.hz
            if not self.free(gx, gz):
                continue
            top = int(self.T[gx, gz])
            tall = self.rng.randint(5, 8)
            if top + tall + 2 >= gen_tracks.TOP - 1:
                continue
            for y in range(1, tall + 1):
                self.world[(x, top + y, z)] = log
            for y in range(2, tall + 2):
                r = 2 if (tall + 1 - y) % 2 == 0 and y < tall else 1 if y <= tall else 0
                for a in range(-r, r + 1):
                    for b in range(-r, r + 1):
                        if (a or b or y > tall) and abs(a) + abs(b) <= r + (1 if r == 2 else 0) and (x + a, top + y, z + b) not in self.world:
                            self.world[(x + a, top + y, z + b)] = leaves
            self.world[(x, top + tall + 1, z)] = leaves
            self.reserved.add((x, z))
            planted += 1
        self.planted = planted

    def desert(self, count):
        """Cacti, dead bushes and sandstone outcrops; a well with palms inside the hairpin."""
        planted = 0
        for _ in range(count * 6):
            if planted == count:
                break
            gx, gz = self.rng.randrange(3, self.nx - 3), self.rng.randrange(3, self.nz - 3)
            x, z = gx - self.hx, gz - self.hz
            if not self.free(gx, gz, 1):
                continue
            top = int(self.T[gx, gz])
            kind = self.rng.random()
            if kind < 0.45:
                self.world[(x, top + 1, z)] = "minecraft:dead_bush"
            elif kind < 0.80 and all(self.T[gx + a, gz + b] <= top for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                # A cactus stands only where nothing touches its sides
                for y in range(1, self.rng.randint(2, 4)):
                    self.world[(x, top + y, z)] = "minecraft:cactus"
                for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    self.reserved.add((x + a, z + b))
            else:
                # An outcrop: a few blocks of sandstone and terracotta heaped up
                for a in range(-1, 2):
                    for b in range(-1, 2):
                        tall = self.rng.randint(0, 2) + (1 if a == 0 and b == 0 else 0)
                        if not (0 <= gx + a < self.nx and 0 <= gz + b < self.nz) or self.dist[gx + a, gz + b] < HW + SHOULDER + 1:
                            continue
                        for y in range(1, tall + 1):
                            self.world[(x + a, int(self.T[gx + a, gz + b]) + y, z + b)] = self.rng.choice(
                                ["minecraft:sandstone", "minecraft:smooth_sandstone", "minecraft:terracotta", "minecraft:orange_terracotta"])
                        self.reserved.add((x + a, z + b))
            self.reserved.add((x, z))
            planted += 1
        self.planted = planted

    def plan(self, scale=2):
        """The stage from above: the highest block of every column, lighter the higher it stands."""
        t = self.t
        colours = {t["road"]: (150, 144, 138) if t["road"] == GRAVEL else (134, 96, 67), t["slab"]: (166, 162, 158) if t["road"] == GRAVEL else (150, 112, 82),
                   t["wet_slab"]: (120, 150, 190), t["verge"]: (120, 92, 62) if t["verge"] != t["ground"] else t["colour"], t["ground"]: t["colour"],
                   WATER: (60, 110, 200), HAY: (214, 180, 40), "minecraft:spruce_log": (30, 74, 44), "minecraft:spruce_leaves[persistent=true]": (30, 74, 44),
                   "minecraft:cactus": (60, 120, 50), "minecraft:dead_bush": (150, 120, 70), WHITE: (236, 236, 236), RED: (200, 40, 40),
                   t["park"]: (170, 170, 164), START: (60, 200, 80), FINISH: (240, 210, 40), SECTOR: (240, 150, 40)}
        tops = {}
        for (x, y, z), block in self.world.items():
            if (x, z) not in tops or y > tops[(x, z)][0]:
                tops[(x, z)] = (y, block)
        img = Image.new("RGB", (self.nx, self.nz), t["colour"])
        px = img.load()
        for (x, z), (y, block) in tops.items():
            base = colours.get(block, (176, 140, 110))
            ground = int(self.T[x + self.hx, z + self.hz])
            f = 0.78 + 0.05 * max(-1, min(9, ground))
            px[x + self.hx, z + self.hz] = tuple(min(255, int(c * f)) for c in base)
        img = img.resize((self.nx * scale, self.nz * scale), Image.NEAREST)
        os.makedirs("docs", exist_ok=True)
        img.save(os.path.join("docs", "track_%s.png" % self.name))


NOTES = {
    "en_us": {"hairpin_left": "HAIRPIN LEFT", "hairpin_right": "HAIRPIN RIGHT", "jump": "JUMP", "water": "WATER", "finish": "FLYING FINISH",
              **{"%s_%d" % (side, g): "%s %d" % (side.upper(), g) for side in ("left", "right") for g in range(1, 7)}},
    "ru_ru": {"hairpin_left": "ШПИЛЬКА ВЛЕВО", "hairpin_right": "ШПИЛЬКА ВПРАВО", "jump": "ТРАМПЛИН", "water": "ВОДА", "finish": "ФИНИШ С ХОДУ",
              **{"%s_%d" % (side, g): "%s %d" % (word, g) for side, word in (("left", "ЛЕВЫЙ"), ("right", "ПРАВЫЙ")) for g in range(1, 7)}},
}


def block_assets():
    """Textures, models, loot, recipes and names of the stage's start and finish blocks, and everything the game says on a stage."""
    start = block_art.stage_start().image()
    finish = block_art.stage_finish().image()
    for name, image, dye in (("stage_start", start, "lime_dye"), ("stage_finish", finish, "yellow_dye")):
        image.save(os.path.join(ASSETS, "textures", "block", name + ".png"))
        files = {
            os.path.join(ASSETS, "blockstates", name + ".json"): {"variants": {"": {"model": "golfgti:block/" + name}}},
            os.path.join(ASSETS, "models", "block", name + ".json"): {"parent": "minecraft:block/cube_all", "textures": {"all": "golfgti:block/" + name}},
            os.path.join(ASSETS, "models", "item", name + ".json"): {"parent": "golfgti:block/" + name},
            os.path.join(DATA, "loot_table", "blocks", name + ".json"): {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
                {"type": "minecraft:item", "name": "golfgti:" + name}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]},
            os.path.join(DATA, "recipe", name + ".json"): {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["CDC", "CRC"], "key": {
                "C": {"item": "minecraft:gray_concrete"}, "D": {"item": "minecraft:" + dye}, "R": {"item": "minecraft:redstone"}},
                "result": {"id": "golfgti:" + name, "count": 4}},
        }
        for path, content in files.items():
            with open(path, "w") as f:
                json.dump(content, f, indent=2)
                f.write("\n")
    words = {
        "en_us": {"block.golfgti.stage_start": "Stage Start", "block.golfgti.stage_finish": "Stage Finish",
                  "golfgti.stage.pine_ridge": "Pine Ridge", "golfgti.stage.dune_sea": "Dune Sea",
                  "golfgti.msg.stage_stop": "Stop on the start line to be counted down",
                  "golfgti.msg.stage_ready": "Get ready", "golfgti.msg.stage_record": "Record %s by %s", "golfgti.msg.stage_go": "GO!",
                  "golfgti.msg.stage_jump": "Jump start: ten seconds are added to your time",
                  "golfgti.msg.stage_penalty": "Includes ten seconds for the jump start",
                  "golfgti.msg.stage_split": "Split %s: %s  (stage so far %s)",
                  "golfgti.msg.stage_time": "%s: %s  (your best %s, record %s by %s)",
                  "golfgti.msg.stage_best": "%s: %s, your best yet  (record %s by %s)",
                  "golfgti.msg.stage_new_record": "%s sets the record on %s: %s",
                  "golfgti.msg.note": "%s · %s", "golfgti.msg.note_into": "%s · %s → %s"},
        "ru_ru": {"block.golfgti.stage_start": "Старт спецучастка", "block.golfgti.stage_finish": "Финиш спецучастка",
                  "golfgti.stage.pine_ridge": "Сосновый хребет", "golfgti.stage.dune_sea": "Море дюн",
                  "golfgti.msg.stage_stop": "Остановитесь на линии старта для обратного отсчёта",
                  "golfgti.msg.stage_ready": "Приготовиться", "golfgti.msg.stage_record": "Рекорд %s, %s", "golfgti.msg.stage_go": "СТАРТ!",
                  "golfgti.msg.stage_jump": "Фальстарт: к времени добавлено десять секунд",
                  "golfgti.msg.stage_penalty": "С учётом десяти секунд за фальстарт",
                  "golfgti.msg.stage_split": "Отсечка %s: %s  (участок пока %s)",
                  "golfgti.msg.stage_time": "%s: %s  (ваш лучший %s, рекорд %s, %s)",
                  "golfgti.msg.stage_best": "%s: %s, ваш лучший результат  (рекорд %s, %s)",
                  "golfgti.msg.stage_new_record": "%s устанавливает рекорд на участке %s: %s",
                  "golfgti.msg.note": "%s · %s", "golfgti.msg.note_into": "%s · %s → %s"},
    }
    for lang, extra in words.items():
        extra.update({"golfgti.note." + code: text for code, text in NOTES[lang].items()})
        path = os.path.join(ASSETS, "lang", lang + ".json")
        with open(path, encoding="utf-8") as f:
            table = json.load(f)
        table.update(extra)
        with open(path, "w", encoding="utf-8") as f:
            json.dump(table, f, ensure_ascii=False, indent=2)
            f.write("\n")


def main():
    block_assets()
    for name, key, title, segments, theme, plants, seed in (
            ("rally_stage", "pine_ridge", "Pine Ridge rally stage", PINE_RIDGE, FOREST, 1500, 11),
            ("desert_stage", "dune_sea", "Dune Sea rally stage", DUNE_SEA, DESERT, 900, 23)):
        stage = Stage(name, key, title, segments, theme, plants, seed)
        stage.write()
        stage.plan()
        for _, code in stage.notes:
            assert code in NOTES["en_us"], code
        print("%s: %d blocks from start to finish, road from %d to %d blocks up, %d half-block rises, %d jumps, ford %s, sectors at %s, %d plants"
              % (name, stage.finish, stage.h2.min() // 2, stage.top, int((np.diff(stage.h2) > 0).sum()), len(stage.jumps),
                 "at %d" % stage.ford[0] if stage.ford else "none", [int(i * STEP) for i in stage.sectors], stage.planted))
        print("  notes: " + ", ".join("%d %s" % (s, code) for s, code in stage.notes))


if __name__ == "__main__":
    main()
