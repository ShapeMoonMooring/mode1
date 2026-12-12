"""The two shopkeeper skins (64x64 biped layout plus the extra boxes of ShopNpcModel) and the villager outfit layers."""
import numpy as np
from PIL import Image

from pixelart import tone

HEAD, LEG, BODY, ARM = (0, 0, 8, 8, 8), (0, 16, 4, 12, 4), (16, 16, 8, 12, 4), (40, 16, 4, 12, 4)
SIDE_LIGHT = {"front": 0.0, "back": -0.1, "right": 0.05, "left": -0.12, "top": 0.18, "bottom": -0.3}


class Skin:
    def __init__(self):
        self.a = np.zeros((64, 64, 4), dtype=np.uint8)

    @staticmethod
    def face_rects(u, v, w, h, d):
        return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
                "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}

    def put(self, x, y, c):
        if 0 <= x < 64 and 0 <= y < 64:
            self.a[y, x] = tuple(c[:3]) + (255,)

    def clear(self, x, y):
        self.a[y, x] = 0

    def box(self, u, v, w, h, d, base, texture="cloth", light=True, faces=None):
        """Fills every face of a box: a gentle left-to-right and top-to-bottom shading plus a woven micro texture."""
        for name, (x0, y0, fw, fh) in self.face_rects(u, v, w, h, d).items():
            if faces and name not in faces:
                continue
            for y in range(fh):
                for x in range(fw):
                    f = SIDE_LIGHT[name]
                    if name in ("front", "back"):
                        f += 0.1 - 0.22 * (x / max(1, fw - 1))
                    if name not in ("top", "bottom"):
                        f -= 0.07 * (y / max(1, fh - 1))
                    if texture == "cloth":
                        f += 0.035 if (x + y) % 2 == 0 else -0.02
                    elif texture == "skin":
                        f += 0.0
                    self.put(x0 + x, y0 + y, tone(base, f if light else 0))

    def on(self, box, face, x0, y0, x1, y1, base, lit=0.0, texture=None):
        """Paints columns x0..x1, rows y0..y1 of one face (from its top-left); base None erases."""
        u, v, w, h, d = box
        fx, fy, fw, fh = self.face_rects(u, v, w, h, d)[face]
        for y in range(max(0, y0), min(fh - 1, y1) + 1):
            for x in range(max(0, x0), min(fw - 1, x1) + 1):
                if base is None:
                    self.clear(fx + x, fy + y)
                    continue
                f = lit
                if texture == "cloth":
                    f += 0.035 if (x + y) % 2 == 0 else -0.02
                if face in ("front", "back"):
                    f += 0.08 - 0.18 * (x / max(1, fw - 1))
                self.put(fx + x, fy + y, tone(base, f))

    def px(self, box, face, x, y, colour):
        u, v, w, h, d = box
        fx, fy, fw, fh = self.face_rects(u, v, w, h, d)[face]
        if 0 <= x < fw and 0 <= y < fh:
            self.put(fx + x, fy + y, colour)

    def band(self, box, y0, y1, base, lit=0.0, texture="cloth", faces=("front", "back", "left", "right")):
        for f in faces:
            self.on(box, f, 0, y0, 99, y1, base, lit, texture)

    def image(self):
        return Image.fromarray(self.a, "RGBA")


def face(s, skin, hair, eye, brow=None, mouth=(150, 80, 72), cheek=True, nose_shade=-0.18):
    """The head's front: skin with a lit forehead, brows, whites with iris and pupil, nose, mouth and a shaded jaw."""
    s.box(*HEAD, skin, "skin")
    fr = s.face_rects(*HEAD)["front"]
    # forehead catch-light and jaw shadow
    s.on(HEAD, "front", 1, 1, 6, 1, skin, 0.1)
    s.on(HEAD, "front", 0, 7, 7, 7, skin, -0.16)
    s.on(HEAD, "front", 0, 5, 0, 7, skin, -0.05); s.on(HEAD, "front", 7, 4, 7, 7, skin, -0.14)
    if cheek:
        s.px(HEAD, "front", 1, 5, tone(skin, -0.02)); s.px(HEAD, "front", 6, 5, tone(tone(skin, -0.02), 0.0))
        s.px(HEAD, "front", 1, 5, (min(255, skin[0] + 8), skin[1] - 8, skin[2] - 6))
        s.px(HEAD, "front", 6, 5, (min(255, skin[0] + 6), skin[1] - 10, skin[2] - 8))
    brow = brow or hair
    for x0 in (1, 5):
        s.on(HEAD, "front", x0, 3, x0 + 1, 3, brow, 0.0)
        s.on(HEAD, "front", x0, 4, x0 + 1, 4, (250, 250, 250), 0.0)
    # whites, iris, pupil, with a catch-light
    for x0 in (1, 5):
        s.px(HEAD, "front", x0, 4, (236, 238, 242)); s.px(HEAD, "front", x0 + 1, 4, (246, 248, 250))
    s.px(HEAD, "front", 2, 4, eye); s.px(HEAD, "front", 5, 4, eye)
    s.px(HEAD, "front", 2, 4, tone(eye, -0.3)); s.px(HEAD, "front", 5, 4, tone(eye, -0.3))
    s.px(HEAD, "front", 1, 4, tone((236, 238, 242), -0.1)); s.px(HEAD, "front", 6, 4, tone((236, 238, 242), -0.12))
    # lids
    s.px(HEAD, "front", 1, 5 - 1, (236, 238, 242)); 
    s.on(HEAD, "front", 3, 5, 4, 5, skin, nose_shade)
    s.px(HEAD, "front", 3, 5, tone(skin, nose_shade * 0.7)); s.px(HEAD, "front", 4, 5, tone(skin, nose_shade))
    s.on(HEAD, "front", 3, 6, 4, 6, mouth, 0.0)
    s.px(HEAD, "front", 2, 6, tone(skin, -0.12)); s.px(HEAD, "front", 5, 6, tone(skin, -0.14))


def hair(s, colour, front_rows=1, sides=True, back_rows=5, part_left=True):
    s.on(HEAD, "top", 0, 0, 7, 7, colour, 0.0, "cloth")
    for x in range(8):
        for y in range(8):
            if (x * 3 + y * 5) % 7 == 0:
                s.px(HEAD, "top", x, y, tone(colour, 0.25))
    s.on(HEAD, "back", 0, 0, 7, back_rows - 1, colour, 0.0, "cloth")
    s.on(HEAD, "back", 0, back_rows, 7, back_rows, colour, -0.2)
    s.on(HEAD, "front", 0, 0, 7, front_rows - 1, colour, 0.05, "cloth")
    s.px(HEAD, "front", 0, front_rows, colour); s.px(HEAD, "front", 7, front_rows, colour)
    s.px(HEAD, "front", 1, front_rows, tone(colour, 0.2))
    if sides:
        for side in ("left", "right"):
            s.on(HEAD, side, 0, 0, 7, 2, colour, 0.0, "cloth")
            s.on(HEAD, side, 4, 3, 7, 4, colour, -0.05, "cloth")
