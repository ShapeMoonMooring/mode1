"""A small civic square, with the same street connection as the shops."""
import os

import nbtio
from gen_village import OUT, PALETTES, Plan, SIZES

SIZES["plaza"] = (13, 8, 13)


def plaza(pal):
    p = Plan("plaza", pal)
    p.clear(0, 12, 1, 7, 0, 12)
    for x in range(13):
        for z in range(13):
            border = x in (0, 12) or z in (0, 12)
            tile = "polished_andesite" if border else "smooth_stone" if (x + z) % 4 else "polished_diorite"
            p.put(x, 0, z, "minecraft:" + tile)
    p.jigsaw()

    # Shallow fountain with a lit centre and a dry rim.
    p.fill(4, 8, 1, 1, 4, 8, "minecraft:stone_bricks")
    p.fill(5, 7, 1, 1, 5, 7, "minecraft:water", {"level": "0"})
    p.put(6, 1, 6, "minecraft:sea_lantern")
    p.put(6, 2, 6, "minecraft:chiseled_stone_bricks")
    p.put(6, 3, 6, "minecraft:water", {"level": "0"})
    for z, facing in [(2, "south"), (10, "north")]:
        for x in (4, 5, 7, 8):
            p.put(x, 1, z, "golfgti:city_chair", {"facing": facing})
        p.put(6, 1, z, "minecraft:flowering_azalea_leaves", {"persistent": "true"})
    for z in (1, 11):
        p.put(1, 1, z, "minecraft:polished_deepslate")
        p.fill(1, 1, 2, 4, z, z, "minecraft:iron_bars")
        p.put(1, 5, z, "minecraft:ochre_froglight")
        p.put(1, 6, z, "minecraft:polished_blackstone_slab", {"type": "bottom"})
        p.put(3, 1, z, "minecraft:grass_block")
        p.fill(3, 3, 2, 4, z, z, "minecraft:oak_log")
        for y, radius in ((4, 1), (5, 1), (6, 0)):
            p.fill(3 - radius, 3 + radius, y, y, z - radius, z + radius,
                   "minecraft:oak_leaves", {"persistent": "true"})
    for z, colour, station in [(1, "orange", "composter"), (8, "cyan", "loom")]:
        for end in (z, z + 3):
            p.fill(11, 11, 1, 3, end, end, "minecraft:dark_oak_fence")
        for k in range(4):
            p.fill(9, 12, 4, 4, z + k, z + k, "minecraft:" + (colour if k % 2 else "white") + "_wool")
        p.put(10, 1, z + 1, "minecraft:" + station)
        p.put(10, 1, z + 2, pal["counter"])
        p.lantern(10, 3, z + 2, True)
    p.put(11, 1, 6, "minecraft:polished_andesite")
    p.put(11, 2, 6, "minecraft:bell", {"attachment": "floor", "facing": "west"})
    return p


if __name__ == "__main__":
    for village, palette in PALETTES.items():
        with open(os.path.join(OUT, village, "plaza.nbt"), "wb") as out:
            out.write(nbtio.dumps(plaza(palette).to_nbt()))
