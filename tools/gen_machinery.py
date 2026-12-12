#!/usr/bin/env python3
"""Textures for the machinery items: the tow rope icon. The car trailer's mesh, texture and icon come from gen_trailer.py.

Needs Pillow and numpy; run from the repository root.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import item_icons

ITEM = "src/main/resources/assets/golfgti/textures/item"


if __name__ == "__main__":
    os.makedirs(ITEM, exist_ok=True)
    item_icons.tow_rope().save(f"{ITEM}/tow_rope.png")
    print("machinery textures written")
