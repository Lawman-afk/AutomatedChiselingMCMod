"""Placeholder block textures for the Chiseling Machine (16 x 16), until its art round (DESIGN.md §10): a steel casing,
a stone-blue window on the front with a chisel behind it, lit while it works.

    python tools/block_placeholder.py
"""
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/automatedchiseling/textures/block"
STEEL = ["#2a2e33", "#3c4148", "#4f555d", "#646b73", "#7c838b", "#979ea6"]


def c(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def casing():
    im = Image.new("RGBA", (16, 16))
    p = im.load()
    for y in range(16):
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            p[x, y] = c(STEEL[1] if edge else STEEL[3] if (x + y) % 7 else STEEL[2])
    for x in range(1, 15):
        p[x, 1] = c(STEEL[4])
        p[x, 14] = c(STEEL[2])
    for (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        p[x, y] = c(STEEL[5])
    return im


def front(lit):
    im = casing()
    p = im.load()
    glass = ["#0d2236", "#173a5a", "#22547e"] if not lit else ["#22547e", "#4a8cc0", "#a9cdea"]
    for y in range(4, 12):
        for x in range(4, 12):
            p[x, y] = c(glass[1] if (x + y) % 3 else glass[0])
    for i in range(6):
        p[5 + i, 10 - i] = c(STEEL[5])
    p[10, 4] = c(glass[2])
    for x in range(3, 13):
        p[x, 3] = c(STEEL[0])
        p[x, 12] = c(STEEL[4])
    return im


OUT.mkdir(parents=True, exist_ok=True)
casing().save(OUT / "chiseling_machine_side.png")
casing().save(OUT / "chiseling_machine_top.png")
front(False).save(OUT / "chiseling_machine_front.png")
front(True).save(OUT / "chiseling_machine_front_active.png")
print("wrote", OUT)
