"""
Shared finishing for the 64x64 vehicle inventory icons (imported by gen_assets, gen_fleet and gen_trailer; not a regen step).

finish(big) takes a large RGBA render with a transparent background and returns a 64x64 icon: cropped to the
silhouette and fitted to the same box for every vehicle, box-filtered in premultiplied alpha (no ringing), given a
1px outline tinted by the local colour, a rim light on the upper-left edges and shade on the lower-right ones, and a
soft contact shadow under the wheels.
"""
import numpy as np
from PIL import Image

SIZE = 64
BOX_W, BOX_H = 60, 54     # the silhouette is fitted into this box, leaving room for the outline and the shadow


def _premul_resize(img, size):
    a = np.asarray(img, float)
    al = a[..., 3:4] / 255.0
    pm = np.dstack([a[..., :3] * al, a[..., 3:4]]).astype(np.float32)
    chans = [Image.fromarray(pm[..., i], "F").resize(size, Image.BOX) for i in range(4)]
    out = np.dstack([np.asarray(c) for c in chans])
    al = out[..., 3:4] / 255.0
    rgb = np.where(al > 1e-4, out[..., :3] / np.maximum(al, 1e-4), 0)
    return rgb, al[..., 0]


def finish(big):
    big = big.convert("RGBA")
    box = big.getchannel("A").point(lambda v: 255 if v > 8 else 0).getbbox()
    crop = big.crop(box)
    s = min(BOX_W / crop.size[0], BOX_H / crop.size[1])
    w, h = max(1, round(crop.size[0] * s)), max(1, round(crop.size[1] * s))
    rgb, al = _premul_resize(crop, (w * 4, h * 4))
    # second reduction by exactly 4 keeps the box filter exact after the fractional fit
    rgb4 = rgb * al[..., None]
    rgb4 = rgb4.reshape(h, 4, w, 4, 3).mean((1, 3))
    al4 = al.reshape(h, 4, w, 4).mean((1, 3))
    rgb = np.where(al4[..., None] > 1e-4, rgb4 / np.maximum(al4[..., None], 1e-4), 0)

    canvas_rgb = np.zeros((SIZE, SIZE, 3))
    canvas_a = np.zeros((SIZE, SIZE))
    ox, oy = (SIZE - w) // 2, SIZE - 4 - h
    canvas_rgb[oy:oy + h, ox:ox + w] = rgb
    canvas_a[oy:oy + h, ox:ox + w] = al4
    solid = canvas_a >= 0.5

    # contact shadow: an ellipse under the lowest part of the silhouette
    ys, xs = np.where(solid)
    shadow = np.zeros((SIZE, SIZE))
    cy = ys.max() + 1
    x0, x1 = xs.min() + (xs.max() - xs.min()) * 0.06, xs.max() - (xs.max() - xs.min()) * 0.06
    gy, gx = np.mgrid[0:SIZE, 0:SIZE]
    ex = (gx + 0.5 - (x0 + x1) / 2) / ((x1 - x0) / 2 + 0.5)
    ey = (gy + 0.5 - (cy - 0.5)) / 2.6
    shadow = np.clip(1.0 - np.sqrt(ex ** 2 + ey ** 2), 0, 1)
    shadow = (shadow > 0.25) * np.clip(shadow * 1.2, 0, 1) * 0.55

    # contact darkening: body colour close to the dark masses (tyres, arches, bumpers, glass) falls into shade
    L = canvas_rgb @ np.array([0.30, 0.59, 0.11])
    dm = (solid & (L < 46)).astype(float)
    pd = np.pad(dm, 2)
    frac = sum(pd[i:i + SIZE, j:j + SIZE] for i in range(5) for j in range(5)) / 25.0
    ao = 1.0 - 0.34 * np.clip(frac * 1.6, 0, 1) * (L >= 46) * solid
    ao_c = np.array([0.94, 0.96, 1.0])
    canvas_rgb = np.where((L >= 46)[..., None] & solid[..., None], canvas_rgb * ao[..., None] * (1 - (1 - ao_c) * (1 - ao)[..., None] * 3), canvas_rgb)

    # edge light: pixels whose upper-left neighbour is empty catch light, lower-right ones fall into shade
    up = np.pad(solid, ((1, 0), (0, 0)))[:-1]
    left = np.pad(solid, ((0, 0), (1, 0)))[:, :-1]
    down = np.pad(solid, ((0, 1), (0, 0)))[1:]
    right = np.pad(solid, ((0, 0), (0, 1)))[:, 1:]
    rim = solid & (~up | ~left)
    low = solid & (~down | ~right) & ~rim
    warm = np.array([1.0, 0.99, 0.94])
    cool = np.array([0.80, 0.82, 0.92])
    rgb_out = canvas_rgb.copy()
    rgb_out[rim] = np.minimum(255, rgb_out[rim] * 1.10 * warm + 10)
    rgb_out[low] = rgb_out[low] * cool

    # outline around the silhouette, in a dark tone of the nearest colour
    pad = np.pad(solid, 1)
    neigh = np.zeros_like(solid)
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            if dy or dx:
                neigh |= pad[1 + dy:1 + dy + SIZE, 1 + dx:1 + dx + SIZE]
    ring = neigh & ~solid
    fill = np.zeros((SIZE, SIZE, 3))
    cnt = np.zeros((SIZE, SIZE, 1))
    pc = np.pad(rgb_out, ((1, 1), (1, 1), (0, 0)))
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            m = pad[1 + dy:1 + dy + SIZE, 1 + dx:1 + dx + SIZE][..., None]
            fill += pc[1 + dy:1 + dy + SIZE, 1 + dx:1 + dx + SIZE] * m
            cnt += m
    fill = fill / np.maximum(cnt, 1)
    dark = np.clip(fill * 0.28 + np.array([6, 8, 18]), 0, 255)

    out = np.zeros((SIZE, SIZE, 4))
    sh = (shadow > 0) & ~solid & ~ring
    out[sh] = np.dstack([np.full((SIZE, SIZE), 20), np.full((SIZE, SIZE), 22), np.full((SIZE, SIZE), 34), shadow * 255])[sh]
    out[ring] = np.dstack([dark[..., 0], dark[..., 1], dark[..., 2], np.full((SIZE, SIZE), 255)])[ring]
    out[solid, :3] = rgb_out[solid]
    out[solid, 3] = 255
    return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), "RGBA")
