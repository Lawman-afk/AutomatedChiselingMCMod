"""The Chiseling Machine's block textures (DESIGN.md §10): concept D of tools/art_machine_steel.py, chosen by the user, made
final. A riveted steel casing; behind a deep window a chisel head on a piston over a stone block; vents on the sides, a
grated intake on top. Working, the window lights and the head strikes the stone over and over: an animated texture
(chiseling_machine_front_active.png, a strip of frames, with its .mcmeta).

    python tools/art_block.py   -> the textures into src/main/resources/..., tools/out/block.png and tools/out/block.gif
"""
from __future__ import annotations

import json
from pathlib import Path

from PIL import Image, ImageDraw

from art_machine import T, cube, font, hx, STONE, stats
from art_machine_steel import DSTEEL as R, GLASS, GLASS_ON, SPARK, plate, recess, vents, grate_top

ROOT = Path(__file__).resolve().parents[1]
DEST = ROOT / "src/main/resources/assets/automatedchiseling/textures/block"
OUT = ROOT / "tools" / "out"

# The window's inside: x 4..11, y 4..11. The stone block sits on its floor, y 9..11; the head's tip may reach y 8.
WX, WY, WW, WH = 4, 4, 8, 8
CHIP = STONE[7]
FLASH = hx("#d4ecff")


def window(t, G, flash=False):
    """Glass into the lit or dark machine: a gradient, darkest under the frame's top edge, one glint top right."""
    for j in range(WH):
        k = 0 if j < 2 else (1 if j < 5 else 2)
        if flash and j >= 3:
            k = min(3, k + 1) if j >= 4 else k
        for i in range(WW):
            t.px(WX + i, WY + j, G[k])
    t.px(WX + WW - 2, WY + 1, G[3])
    t.px(WX + WW - 3, WY + 1, G[2])


def stone(t, worked):
    """The block being chiseled: lit top row, lit left column, shaded right column and foot; worked, a brick joint
    appears across it, the way the stone-brick variant would look."""
    x, y, w, h = 5, 9, 6, 3
    for j in range(h):
        for i in range(w):
            v = 7 if j == 0 else 5
            if i == 0 and j:
                v = 6
            if i == w - 1 or j == h - 1:
                v = 4 if j < h - 1 else 3
            t.px(x + i, y + j, STONE[v])
    if worked:
        t.px(x + 2, y + 1, STONE[2]); t.px(x + 3, y + 1, STONE[2])
        t.px(x + 2, y + 2, STONE[3])


def head(t, tip):
    """The piston and its chisel: a rod from the window's top, a collar, a wedge bit. Raised,
    the collar slides up under the frame (nothing above the window is drawn)."""
    cx = 7

    def px(x, y, c):
        if y >= WY:
            t.px(x, y, c)
    for j in range(WY, tip - 2):
        px(cx, j, R[6]); px(cx + 1, j, R[4])
    c = tip - 2  # the collar
    px(cx, c, R[7]); px(cx + 1, c, R[6])
    px(cx, tip - 1, R[7]); px(cx + 1, tip - 1, R[5])
    px(cx, tip, R[6]); px(cx + 1, tip, R[4])


def face(tip, lit, worked=False, burst=None, flash=False):
    t = plate(R, 10)
    recess(t, 3, 3, 10, 10, R)
    window(t, GLASS_ON if lit else GLASS, flash)
    stone(t, worked)
    head(t, tip)
    for (x, y, c) in burst or ():
        t.px(x, y, c)
    return t


def frames():
    """The working loop, as (image, ticks): raised, falling, the strike (sparks, the window flashing), chips flying,
    lifting back."""
    up = face(5, True, True)
    mid = face(7, True, True)
    strike = face(8, True, True, [(6, 8, SPARK), (9, 8, SPARK), (5, 7, SPARK), (10, 7, SPARK)], flash=True)
    after = face(8, True, True, [(4, 6, SPARK), (11, 6, SPARK)])
    lift = face(6, True, True)
    return [(up, 4), (mid, 1), (strike, 2), (after, 2), (lift, 2), (up, 1)]


def main():
    side = plate(R, 11)
    vents(side, 5, 5, 6, (0, 3, 6), R)
    top = grate_top(R, 12)
    idle = face(5, False)
    loop = frames()
    unique = []
    for im, _ in loop:
        if not any(im is u for u in unique):
            unique.append(im)
    strip = Image.new("RGBA", (16, 16 * len(unique)))
    for i, im in enumerate(unique):
        strip.paste(im.im, (0, 16 * i))
    meta = {"animation": {"frames": [{"index": unique.index(im), "time": n} for im, n in loop]}}

    DEST.mkdir(parents=True, exist_ok=True)
    side.im.save(DEST / "chiseling_machine_side.png")
    top.im.save(DEST / "chiseling_machine_top.png")
    idle.im.save(DEST / "chiseling_machine_front.png")
    strip.save(DEST / "chiseling_machine_front_active.png")
    (DEST / "chiseling_machine_front_active.png.mcmeta").write_text(json.dumps(meta, indent=2) + "\n")
    for name, im in (("side", side.im), ("top", top.im), ("front", idle.im), ("strike", unique[2].im)):
        print(stats.line(name, im))

    # The preview: the block idle and working (each frame), the faces large, and an animated GIF of the working block.
    OUT.mkdir(parents=True, exist_ok=True)
    f, small = font(24), font(18)
    sheet = Image.new("RGBA", (1300, 640), hx("#282a33"))
    d = ImageDraw.Draw(sheet)
    d.text((30, 10), "idle", font=f, fill="white")
    sheet.alpha_composite(cube(top.im, idle.im, side.im, 8), (30, 50))
    d.text((330, 10), "working: the frames", font=f, fill="white")
    for i, im in enumerate(unique):
        sheet.alpha_composite(cube(top.im, im.im, side.im, 4), (330 + i * 140, 70))
        sheet.alpha_composite(im.im.resize((128, 128), Image.NEAREST), (330 + i * 140, 230))
        d.text((330 + i * 140, 360), ("raised", "falling", "strike", "after", "lifting")[i], font=small, fill="#c8c8d0")
    for i, (name, im) in enumerate((("front", idle), ("side", side), ("top", top))):
        sheet.alpha_composite(im.im.resize((128, 128), Image.NEAREST), (30 + i * 150, 420))
        d.text((30 + i * 150, 552), name, font=small, fill="#c8c8d0")
    sheet.save(OUT / "block.png")

    gif = []
    for im, n in loop:
        c = Image.new("RGBA", (300, 300), hx("#282a33"))
        c.alpha_composite(cube(top.im, im.im, side.im, 9), (6, 6))
        gif += [c.convert("P", palette=Image.ADAPTIVE)] * n
    gif[0].save(OUT / "block.gif", save_all=True, append_images=gif[1:], duration=50, loop=0, disposal=2)
    print("wrote", DEST, OUT / "block.png")


if __name__ == "__main__":
    main()
