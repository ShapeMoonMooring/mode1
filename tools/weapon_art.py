"""Pixel finishes for the weapon sheets. Work within each patch, before padding or overlays."""
import numpy as np


def finish(patch, material):
    h, w = patch.shape[:2]
    y, x = np.indices((h, w))
    rgb = patch[:, :, :3].astype(float)
    # Broken rims, with a few nicks catching the light.
    chips = (x * 31 + y * 17 + x * y * 3) % 43
    rim = np.where((y == 0) | (x == 0), 28 + (chips < 6) * 36,
                   np.where((y == h - 1) | (x == w - 1), -21, 0))
    if material in ("wood", "woodg", "hickory", "peg"):
        u, v = (x, y) if material == "wood" and w > h else (y, x)
        grain = (v + np.rint(1.4 * np.sin(u / 7 + v / 5) + np.sin(u / 11))) % 9
        light = np.select([grain == 0, grain == 1, grain == 5], [-23, 18, -9])
        rgb = rgb * (1.19, 1.04, .86) + (light + rim * .65)[..., None] * (1.2, .9, .6)
    elif material in ("grip", "rubber", "cheek", "hand", "poly", "frame", "tape", "cord", "stock"):
        # A matte edge and a few polished ridges rather than a reflection.
        rgb = (rgb - 42) * 1.42 + (38, 42, 49) + (rim * .6)[..., None]
        if material == "stock":
            rgb += (10, 6, -14)
    elif material == "paint":
        rgb = rgb * (1.22, .89, .91) + (rim + np.where(y * 2 + x < w, 17, -6))[..., None]
        rgb[(chips < 5) & (rim != 0)] = (185, 182, 174)
    elif material in ("glass", "neckg", "base"):
        rgb = rgb * (.92, 1.12, 1.13)
        rgb[:, -3:] *= .65
        rgb[(x == 3) & (y % 17 < 11)] = (203, 255, 242)
        rgb[(x == 4) & (y % 17 < 7)] += (45, 58, 58)
        rgb[(x == w - 2) & (y > h // 2)] += (48, 64, 51)
        rgb[y == h - 2] += (35, 42, 30)
    elif material == "lens":
        rgb *= (.76, 1.52, 1.54)
        rgb[(x + y >= 8) & (x + y < 12)] += (42, 87, 93)
        rgb[(x + y == 9) & (x > 1) & (y > 1)] = (188, 243, 255)
    else:
        # Stepped sky reflection and a narrow, travelling glint.
        sweep = (x + y // 2 if w >= h else y + x * 2) % 37
        band = np.select([sweep < 2, sweep < 7, sweep < 11, sweep > 28], [26, 13, 6, -9])
        light = rim + band + np.where(y < h // 3, 10, -6)
        if material in ("brass", "stud", "rivet", "action"):
            rgb = rgb * (1.13, 1.01, .84) + light[..., None] * (1.3, 1.1, .85)
            rgb[sweep == 2] += (28, 32, 32)
        else:
            if material in ("blade", "spine", "face", "steel", "pick", "chrome", "bolt"):
                light += np.where(sweep < 3, 36, -4)
            if material in ("slide", "recv", "barrel", "scope", "cover", "lower", "serr"):
                light += np.select([y == 2, y == 3, y == 5], [19, 10, -15])
            rgb = (rgb - 75) * 1.16 + (62, 75, 89) + light[..., None] * (.86, 1, 1.09)
            rgb[(chips < 2) & (rim > 0)] += (47, 41, 30)
    patch[:, :, :3] = np.clip(rgb, 5, 255)


def gun_sheet(sheet, enamel):
    for name, (x, y, w, h) in sheet.slots.items():
        if name in ("dark", "bore", "star", "flame", "sight"):
            continue
        patch = sheet.img[y:y + h, x:x + w]
        finish(patch, name)
        if name in ("slide", "recv", "action"):
            # Twin enamel slashes inset into a small dark cartouche.
            for row in range(4):
                start = 15 - row // 2
                patch[row + 4, start - 2:start + 10, :3] = (24, 29, 36)
                for dx in (0, 5):
                    patch[row + 4, start + dx:start + dx + 3, :3] = enamel
            patch[8, 12:23, :3] = (134, 143, 144)
