#!/usr/bin/env python3
"""Draws the crash-damage textures: shattered glass, scraped paint and road dirt, the blood a body leaves on
paint and glass, and the water and blood that the windscreen collects.

Run from the repository root:  python3 tools/gen_damage.py
The crack texture is stretched over each pane by the renderer, so it is one self-contained pane of cracks.
Scratches and dirt repeat seamlessly; drops and blood are 4x4 sheets of tiles, each tile made of four quarters
that the renderer picks independently, so nothing is drawn across a quarter's edge.
(The debris particles are drawn by gen_fx.py.)
"""
import math, os, random
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(ROOT, "src/main/resources/assets/golfgti/textures/entity")
SS = 4


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0.0, 1.0)
    return t * t * (3 - 2 * t)


def periodic_noise(n, seed, power=1.6, floor=1):
    """Seamlessly repeating noise in 0..1 with a 1/f^power spectrum."""
    rs = np.random.RandomState(seed)
    white = rs.standard_normal((n, n))
    spec = np.fft.fft2(white)
    fy = np.fft.fftfreq(n)[:, None] * n
    fx = np.fft.fftfreq(n)[None, :] * n
    f = np.sqrt(fx * fx + fy * fy)
    f[0, 0] = 1.0
    spec = spec / np.maximum(f, floor) ** power
    spec[0, 0] = 0
    out = np.real(np.fft.ifft2(spec))
    out = (out - out.min()) / (out.max() - out.min())
    return out.astype(np.float32)


def to_image(arr):
    return Image.fromarray(np.clip(arr * 255 + 0.5, 0, 255).astype(np.uint8), "RGBA")


# ---------------------------------------------------------------- cracks

def crack_line(draw, pts, width, fill, shadow, ss):
    """A crack drawn with a dark lower-right edge under a bright upper-left one, so that it reads as a cut in glass."""
    off = ss * 0.9
    for a, b in zip(pts, pts[1:]):
        draw.line([(a[0] + off, a[1] + off), (b[0] + off, b[1] + off)], fill=shadow, width=max(1, int(width * 1.2)))
    for a, b in zip(pts, pts[1:]):
        draw.line([a, b], fill=fill, width=max(1, int(width)))


def star(draw, rng, cx, cy, reach, rays, ss):
    """An impact point: radial cracks that fork, joined by rings of chords, around a crushed, frosted core."""
    angles = sorted(rng.uniform(0, math.tau) for _ in range(rays))
    spokes = []
    for a in angles:
        pts = [(cx, cy)]
        r, ang = 0.0, a
        length = reach * rng.uniform(0.5, 1.0)
        while r < length:
            r += reach * rng.uniform(0.05, 0.12)
            ang += rng.uniform(-0.14, 0.14)
            pts.append((cx + math.cos(ang) * r, cy + math.sin(ang) * r))
        spokes.append(pts)
        total = len(pts)
        for k in range(1, total):
            w = ss * (2.6 - 1.7 * k / total)
            crack_line(draw, pts[k - 1:k + 1], w, (240, 246, 250, int(236 - 80 * k / total)), (40, 52, 70, 120), ss)
        # a branch forking off part way out
        if total > 4 and rng.random() < 0.7:
            k = rng.randint(2, total - 2)
            bpts = [pts[k]]
            bang = ang + rng.choice([-1, 1]) * rng.uniform(0.35, 0.7)
            r2 = 0.0
            for _ in range(rng.randint(2, 4)):
                r2 += reach * rng.uniform(0.04, 0.08)
                bang += rng.uniform(-0.2, 0.2)
                bpts.append((pts[k][0] + math.cos(bang) * r2, pts[k][1] + math.sin(bang) * r2))
            crack_line(draw, bpts, ss * 1.1, (232, 240, 246, 170), (40, 52, 70, 90), ss)
    for ring in range(1, 6):
        for i, spoke in enumerate(spokes):
            other = spokes[(i + 1) % len(spokes)]
            k = ring * 2
            if k < len(spoke) and k < len(other) and rng.random() < 0.72:
                # a chord that sags a little, like a real ring fracture
                mid = ((spoke[k][0] + other[k][0]) / 2, (spoke[k][1] + other[k][1]) / 2)
                pull = rng.uniform(-0.04, 0.04) * reach
                mid = (mid[0] + (mid[0] - cx) * pull / max(1.0, reach), mid[1] + (mid[1] - cy) * pull / max(1.0, reach))
                crack_line(draw, [spoke[k], mid, other[k]], ss * 0.9, (226, 234, 240, 170), (40, 52, 70, 80), ss)
    core = reach * 0.07
    # the crushed core: crumbs of frosted glass packed round the point of impact
    for _ in range(34):
        ang = rng.uniform(0, math.tau)
        rr = core * rng.uniform(0.1, 1.5) * rng.uniform(0.4, 1.0)
        x, y = cx + math.cos(ang) * rr, cy + math.sin(ang) * rr
        s = ss * rng.uniform(1.0, 2.6)
        a0 = rng.uniform(0, math.tau)
        draw.polygon([(x + math.cos(a0 + k * 2.1) * s, y + math.sin(a0 + k * 2.1) * s) for k in range(3)], fill=(240, 246, 250, rng.randint(110, 200)))
    # crazing: a fine web of short cracks packed round the impact
    for _ in range(26):
        a = rng.uniform(0, math.tau)
        r0 = rng.uniform(core * 0.6, core * 4.0)
        pts = [(cx + math.cos(a) * r0, cy + math.sin(a) * r0)]
        for _ in range(3):
            a += rng.uniform(-0.9, 0.9)
            r0 += reach * rng.uniform(0.01, 0.03)
            pts.append((pts[-1][0] + math.cos(a) * reach * 0.025, pts[-1][1] + math.sin(a) * reach * 0.025))
        draw.line(pts, fill=(236, 243, 248, 150), width=max(1, int(ss * 0.6)))
    # little chips of glass lying loose at the edge of the break
    for _ in range(18):
        a = rng.uniform(0, math.tau)
        r0 = rng.uniform(core * 2.5, reach * 0.55)
        x, y = cx + math.cos(a) * r0, cy + math.sin(a) * r0
        s = ss * rng.uniform(1.2, 2.6)
        tri = [(x + math.cos(a + k * 2.1) * s, y + math.sin(a + k * 2.1) * s) for k in range(3)]
        draw.polygon(tri, fill=(214, 228, 238, 120))


def cracks(rng):
    size = 512
    n = size * SS
    img = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    star(draw, rng, n * 0.34, n * 0.42, n * 0.62, 17, SS)
    star(draw, rng, n * 0.76, n * 0.66, n * 0.36, 11, SS)
    star(draw, rng, n * 0.12, n * 0.82, n * 0.2, 7, SS)
    haze = img.filter(ImageFilter.GaussianBlur(SS * 3.0))
    haze.putalpha(haze.getchannel("A").point(lambda a: a // 3))
    img = Image.alpha_composite(haze, img).resize((size, size), Image.LANCZOS)
    img.save(os.path.join(TEX, "cracks.png"))
    print("wrote cracks.png")


# ---------------------------------------------------------------- scratches

def scratches(rng):
    """Paint scraped off by sliding along the road: bundles of fine streaks down to primer and bare steel, running along u."""
    size = 512
    n = size * SS
    marks = []

    def add(x, y, length, drift, width, colour, edge):
        marks.append((x, y, length, drift, width, colour, edge))

    for _ in range(70):
        # a bundle of near-parallel scratches, as one sharp edge drags across the paint
        x, y = rng.uniform(0, n), rng.uniform(0, n)
        length = n * rng.choice([0.08, 0.15, 0.3, 0.5, 0.8])
        drift = rng.uniform(-0.025, 0.025) * length
        steel = rng.random() < 0.65
        for _ in range(rng.randint(2, 6)):
            off = rng.uniform(-n * 0.01, n * 0.01)
            tone = rng.randint(170, 215) if steel else rng.randint(90, 120)
            colour = (tone, tone + 2, tone + 8, rng.randint(190, 250)) if steel else (tone + 40, tone + 12, tone, rng.randint(170, 230))
            add(x + rng.uniform(-length * 0.1, length * 0.1), y + off, length * rng.uniform(0.4, 1.0), drift, SS * rng.choice([1, 1, 2, 2, 3]), colour, steel)
    for _ in range(24):
        # a gouge to the primer with bare steel at its heart
        x, y = rng.uniform(0, n), rng.uniform(0, n)
        length = n * rng.choice([0.04, 0.08, 0.16])
        add(x, y, length, rng.uniform(-0.02, 0.02) * length, SS * rng.choice([3, 4, 5]), (116, 64, 54, 215), False)
        add(x + length * 0.05, y, length * 0.9, 0, SS * 2, (200, 204, 212, 240), True)

    def paint(draw, dx, dy):
        for x, y, length, drift, width, colour, edge in marks:
            a = (x + dx, y + dy)
            b = (x + dx + length, y + dy + drift)
            if width > SS * 3:
                # a dark lip under the gouge
                draw.line([(a[0], a[1] + SS * 1.5), (b[0], b[1] + SS * 1.5)], fill=(40, 26, 24, 150), width=width)
            draw.line([a, b], fill=colour, width=width)
            if edge and width >= SS * 2:
                draw.line([(a[0], a[1] - SS * 0.8), (b[0], b[1] - SS * 0.8)], fill=(246, 248, 252, 190), width=SS)

    img = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for dx in (-n, 0, n):
        for dy in (-n, 0, n):
            paint(d, dx, dy)
    img = img.resize((size, size), Image.LANCZOS)
    img.save(os.path.join(TEX, "scratches.png"))
    print("wrote scratches.png")


# ---------------------------------------------------------------- dirt

def dirt(rng):
    """Road dirt thrown up by the wheels: dusty film, wet dark mud where it is thick, spray streaked upwards and clean specks."""
    size = 256
    n = size * SS
    big = periodic_noise(size, 31, 1.7)
    mid = periodic_noise(size, 32, 1.1)
    thick = smooth(0.35, 0.8, big * 0.8 + mid * 0.3)
    r = 150 - 88 * thick
    g = 120 - 76 * thick
    b = 88 - 58 * thick
    a = 105 + 120 * thick
    base = np.dstack([r / 255, g / 255, b / 255, a / 255])
    img = to_image(base)

    blobs = []
    for _ in range(850):
        rr = SS * rng.choice([1, 1, 1, 2, 2, 3, 4, 7])
        stretch = rng.choice([1.0, 1.0, 1.6, 2.4])
        tone = rng.uniform(0.7, 1.15)
        colour = (int(86 * tone), int(64 * tone), int(44 * tone), rng.randint(130, 240))
        blobs.append((rng.uniform(0, n), rng.uniform(0, n), rr, rr * stretch, colour))

    def paint(draw, dx, dy):
        for x, y, rx, ry, colour in blobs:
            draw.ellipse([x + dx - rx, y + dy - ry, x + dx + rx, y + dy + ry], fill=colour)

    layer = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for dx in (-n, 0, n):
        for dy in (-n, 0, n):
            paint(d, dx, dy)
    layer = layer.filter(ImageFilter.GaussianBlur(SS * 0.5)).resize((size, size), Image.LANCZOS)
    out = Image.alpha_composite(img, layer)
    arr = np.asarray(out, np.float32) / 255
    # dry, pale crust cracks where the film is thick
    crust = smooth(0.78, 0.84, np.abs(mid - 0.5) * 0.0 + periodic_noise(size, 33, 0.9)) * thick
    arr[..., :3] += crust[..., None] * 0.12
    # a few clean specks where the dirt has been knocked off
    holes = smooth(0.93, 0.96, periodic_noise(size, 34, 0.7))
    arr[..., 3] *= 1.0 - holes * 0.8
    to_image(np.clip(arr, 0, 1)).save(os.path.join(TEX, "dirt.png"))
    print("wrote dirt.png")


# ---------------------------------------------------------------- windscreen water and blood

def quarters(tiles, size):
    """Yields the origin of every quarter of every tile of the sheet."""
    half = size // 2
    for ty in range(tiles):
        for tx in range(tiles):
            for qy in range(2):
                for qx in range(2):
                    yield tx * size + qx * half, ty * size + qy * half


def drops(rng):
    """Raindrops on glass: a sheet of sixteen tiles of four quarters. Each drop bends the light, so it holds a dark
    rim, a bright caustic at its foot and a sharp glint, and refracts a little of the sky."""
    tiles, size, ss = 4, 64, 4
    full = tiles * size * ss
    img = Image.new("RGBA", (full, full), (176, 190, 206, 56))        # the film of water between the drops
    d = ImageDraw.Draw(img)
    half = size // 2 * ss
    for ox, oy in quarters(tiles, size):
        ox, oy = ox * ss, oy * ss
        for _ in range(rng.randint(1, 3)):
            r = rng.uniform(2.2, 5.6) * ss
            tall = rng.uniform(1.0, 1.4)
            cx = ox + rng.uniform(r + ss, half - r - ss)
            cy = oy + rng.uniform(r * tall + ss, half - r * tall - ss)
            # the thin trail a running drop leaves behind it
            if rng.random() < 0.3:
                d.rectangle([cx - r * 0.18, cy - r * tall - rng.uniform(2, 7) * ss, cx + r * 0.18, cy - r * tall * 0.5], fill=(190, 204, 220, 70))
            d.ellipse([cx - r, cy - r * tall, cx + r, cy + r * tall], fill=(46, 56, 72, 168))                                    # dark rim
            d.ellipse([cx - r * 0.84, cy - r * tall * 0.88, cx + r * 0.84, cy + r * tall * 0.80], fill=(132, 156, 182, 130))   # body of the drop
            d.ellipse([cx - r * 0.6, cy - r * tall * 0.5, cx + r * 0.6, cy + r * tall * 0.78], fill=(94, 124, 156, 120))        # the inverted view through it
            d.ellipse([cx - r * 0.55, cy + r * tall * 0.15, cx + r * 0.55, cy + r * tall * 0.78], fill=(222, 234, 246, 176))   # light gathered at the foot
            d.ellipse([cx - r * 0.55, cy - r * tall * 0.66, cx - r * 0.08, cy - r * tall * 0.24], fill=(255, 255, 255, 240))    # glint
            d.ellipse([cx + r * 0.3, cy + r * tall * 0.4, cx + r * 0.52, cy + r * tall * 0.58], fill=(255, 255, 255, 170))      # small second glint
        for _ in range(rng.randint(3, 6)):
            r = rng.uniform(0.5, 1.2) * ss
            cx = ox + rng.uniform(r + ss, half - r - ss)
            cy = oy + rng.uniform(r + ss, half - r - ss)
            d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(60, 72, 90, 110))
            d.ellipse([cx - r * 0.7, cy - r * 0.7, cx + r * 0.2, cy + r * 0.2], fill=(240, 246, 252, 210))
    img = img.resize((tiles * size, tiles * size), Image.LANCZOS)
    img.save(os.path.join(TEX, "drops.png"))
    print("wrote drops.png")


# ---------------------------------------------------------------- blood

def blood_colour(h, noise):
    """Blood by its depth: thin and bright at a drop's edge, nearly black where it stands thick, with a wet glint
    on the side of each bead that faces the light."""
    deep = smooth(0.15, 0.9, h)
    r = 0.70 - 0.42 * deep + 0.06 * (noise - 0.5)
    g = 0.07 - 0.05 * deep
    b = 0.06 - 0.03 * deep
    gy, gx = np.gradient(h)
    glint = np.clip(-(gx + gy) * 2.2 - 0.25, 0, 1) * smooth(0.2, 0.5, h)
    return np.dstack([r + glint * 0.5, g + glint * 0.45, b + glint * 0.4])


def blood_field(n, rs, edge, drops_n, splats, runs):
    """A seamless height field of blood on a panel: fine spatter, splashes with fingers thrown out of them and
    beads that have run down (towards +y) from the larger ones."""
    ys, xs = np.mgrid[0:n, 0:n].astype(np.float32)
    h = np.zeros((n, n), np.float32)

    def wrap(d):
        return (d + n / 2) % n - n / 2

    def blob(cx, cy, rx, ry, top=1.0):
        d = np.sqrt((wrap(xs - cx) / rx) ** 2 + (wrap(ys - cy) / ry) ** 2)
        np.maximum(h, np.clip(1.25 - d + (edge - 0.5) * 0.7, 0, 1) * top * (d < 1.6), out=h)

    def run(cx, cy, width, length):
        dy = (ys - cy) % n
        dx = np.abs(wrap(xs - cx))
        along = np.clip(dy / length, 0, 1)
        w = width * (1.0 - 0.6 * along)
        body = np.clip(1.1 - dx / w, 0, 1) * (dy < length) * (0.55 + 0.2 * along)
        np.maximum(h, body, out=h)
        blob(cx, cy + length, width * 1.25, width * 1.7, 0.95)        # the bead at the foot of the run

    for _ in range(drops_n):
        r = rs.choice([1.3, 1.6, 2.0, 2.0, 2.6, 3.4, 4.5, 6.0])
        blob(rs.uniform(0, n), rs.uniform(0, n), r, r * rs.choice([1.0, 1.0, 1.3, 1.8]), rs.uniform(0.6, 1.0))
    for _ in range(splats):
        cx, cy, r = rs.uniform(0, n), rs.uniform(0, n), rs.uniform(11, 26)
        blob(cx, cy, r, r * rs.uniform(0.8, 1.15))
        for _ in range(rs.randint(7, 14)):                              # fingers, each ending in thrown drops
            a = rs.uniform(0, math.tau)
            reach = r * rs.uniform(1.2, 2.6)
            for t in np.linspace(0.3, 1.0, 16):
                size = r * 0.2 * (1.2 - t)
                blob(cx + math.cos(a) * reach * t, cy + math.sin(a) * reach * t, size + 1.0, size + 1.0, 0.8)
            blob(cx + math.cos(a) * reach * 1.15, cy + math.sin(a) * reach * 1.15, 2.2, 2.2, 0.9)
        if rs.uniform() < runs:
            for _ in range(rs.randint(1, 3)):
                run(cx + rs.uniform(-0.6, 0.6) * r, cy + r * 0.5, rs.uniform(1.8, 3.2), rs.uniform(25, 110))
    return h


def blood(seed):
    """Blood on paint and glass, both repeating seamlessly: the spatter of a light blow, and what a heavy one
    leaves, smeared thick with streaks dragged through it and runs below."""
    n = 512
    rs = np.random.RandomState(seed)
    edge = periodic_noise(n, seed + 1, 1.8, 4)
    tone = periodic_noise(n, seed + 2, 1.4)

    h = blood_field(n, rs, edge, 260, 9, 0.7)
    arr = np.dstack([blood_colour(h, tone), smooth(0.02, 0.3, h) * (0.82 + 0.16 * smooth(0.2, 0.8, h))])
    to_image(np.clip(arr, 0, 1)).save(os.path.join(TEX, "blood_spatter.png"))
    print("wrote blood_spatter.png")

    # the smear: patches joined up, torn by streaks that run down the panel
    patches = periodic_noise(n, seed + 3, 1.9)
    streak = periodic_noise(n, seed + 4, 0.9, 3)
    streak = sum(np.roll(streak, k, axis=0) for k in range(-28, 29)) / 57.0
    streak = (streak - streak.min()) / (streak.max() - streak.min())
    film = smooth(0.38, 0.62, patches * 0.75 + streak * 0.45 + (edge - 0.5) * 0.25)
    thick = smooth(0.5, 0.85, patches * 0.6 + streak * 0.5)
    clots = blood_field(n, rs, edge, 170, 6, 1.0)
    depth = np.maximum(clots, film * (0.3 + 0.45 * thick))
    rgb = blood_colour(depth, tone)
    # where the smear has dried thin it is a browner red than the wet beads lying in it
    dry = (film * (1 - smooth(0.1, 0.4, clots)) * (1 - thick))[..., None]
    rgb = rgb * (1 - 0.35 * dry) + np.array([0.33, 0.07, 0.05]) * 0.35 * dry
    alpha = np.maximum(smooth(0.02, 0.3, clots) * 0.95, film * (0.62 + 0.33 * thick))
    to_image(np.clip(np.dstack([rgb, alpha]), 0, 1)).save(os.path.join(TEX, "blood_soak.png"))
    print("wrote blood_soak.png")


def screen_blood(rng):
    """Blood on glass: an uneven film the light comes through, dark clots with a wet glint and a run below them,
    and spatter. Every quarter of a tile has the same film under it, which repeats, so any two lie together."""
    tiles, size = 4, 128
    half = size // 2
    full = tiles * size
    rs = np.random.RandomState(rng.randint(0, 1 << 30))
    ys, xs = np.mgrid[0:half, 0:half].astype(np.float32)
    cloud = periodic_noise(half, rs.randint(0, 1 << 30), 2.2)
    vary = (cloud - 0.5) * 2.0
    out = np.zeros((full, full, 4), np.float32)
    for ox, oy in quarters(tiles, size):
        seed = rs.randint(0, 1 << 30)
        edge = periodic_noise(half, seed, 1.8, 2)
        h = np.zeros((half, half), np.float32)

        def blob(cx, cy, rx, ry, top=1.0):
            d = np.sqrt(((xs - cx) / rx) ** 2 + ((ys - cy) / ry) ** 2)
            np.maximum(h, np.clip(1.25 - d + (edge - 0.5) * 0.7, 0, 1) * top * (d < 1.6), out=h)

        for _ in range(rs.randint(1, 4)):                          # clots, some with a run below
            r = rs.uniform(3.0, 8.0)
            cx, cy = rs.uniform(14, half - 14), rs.uniform(18, half - 22)
            blob(cx, cy, r, r * rs.uniform(1.0, 1.35))
            if rs.uniform() < 0.6:
                length = min(rs.uniform(6, 22), half - 9 - cy)
                dy, dx = ys - cy, np.abs(xs - cx)
                w = r * 0.38 * (1.0 - 0.5 * np.clip(dy / length, 0, 1))
                np.maximum(h, np.clip(1.1 - dx / w, 0, 1) * ((dy > 0) & (dy < length)) * 0.7, out=h)
                blob(cx, cy + length, r * 0.45, r * 0.6, 0.9)
        for _ in range(rs.randint(4, 10)):                         # spatter
            r = rs.choice([0.9, 1.2, 1.2, 1.6, 2.2, 3.0])
            blob(rs.uniform(8, half - 8), rs.uniform(8, half - 8), r, r * rs.choice([1.0, 1.0, 1.5]), rs.uniform(0.6, 1.0))
        # the film: thin and bright in places, thicker and darker in others
        film_rgb = np.dstack([0.52 + 0.07 * vary, 0.035 + 0.05 * np.clip(vary, 0, 1), 0.04 + 0.03 * np.clip(vary, 0, 1)])
        film_a = 0.80 - 0.16 * vary
        cover = smooth(0.02, 0.3, h)[..., None]
        rgb = film_rgb * (1 - cover) + blood_colour(h, cloud) * cover
        alpha = film_a * (1 - cover[..., 0]) + 0.97 * cover[..., 0]
        out[oy:oy + half, ox:ox + half] = np.dstack([rgb, alpha])
    to_image(np.clip(out, 0, 1)).save(os.path.join(TEX, "screen_blood.png"))
    print("wrote screen_blood.png")


def main():
    rng = random.Random(1987)
    cracks(rng)
    scratches(rng)
    dirt(rng)
    # their own dice, so that adding one never changes the others
    drops(random.Random(7))
    screen_blood(random.Random(11))
    blood(53)


if __name__ == "__main__":
    main()
