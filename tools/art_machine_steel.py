"""Second round of block concepts for the Chiseling Machine (DESIGN.md §10): machines, not workstations. All grow out of
the placeholder the user liked (tools/block_placeholder.py): a riveted steel casing with a window on the front through
which the work shows, lit while it works. Showpiece's docs/ART.md is the method (ramps, light from the top left).

    python tools/art_machine_steel.py   -> tools/out/concepts2/<concept>/{front,front_on,side,top}.png, tools/out/concepts2.png
"""
from __future__ import annotations

from pathlib import Path

from PIL import Image, ImageDraw

from art_machine import ART, T, cube, font, hx, materials, STONE, WOOD, stats  # noqa: F401

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "tools" / "out" / "concepts2"
PLACE = ROOT / "src/main/resources/assets/automatedchiseling/textures/block"

# Steel, dark to light: the placeholder's ramp, extended one step each way.
DSTEEL = [hx(c) for c in ("#1e2126", "#2a2e33", "#3c4148", "#4f555d", "#646b73", "#7c838b", "#979ea6", "#b4bac1")]
# Iron, lighter (vanilla's iron block and anvil sit here).
ISTEEL = [hx(c) for c in ("#3a3a3e", "#4c4c52", "#626268", "#78787e", "#8c8c92", "#a2a2a8", "#bebec4", "#dcdce0")]
GLASS = [hx(c) for c in ("#0a1a2a", "#0d2236", "#173a5a", "#22547e")]
GLASS_ON = [hx(c) for c in ("#173a5a", "#22547e", "#4a8cc0", "#a9cdea")]
WARM_ON = [hx(c) for c in ("#3a1c0a", "#6a3412", "#b05a1a", "#f09a30")]
SPARK = hx("#fff4c8")
LAMP_OFF, LAMP_ON = hx("#3a2020"), hx("#5cff5c")
LAMP_ON_D = hx("#1f9a2a")
HAZ = [hx("#1c1b1f"), hx("#d8a018"), hx("#f0c040")]


def plate(R, seed, t=None):
    """The casing: a 1 px dark rim, a bevel lit top left (light top row and left column, dark bottom row and right
    column), the plate a calm field in R[3..4], rivets in the corners."""
    t = t or T()
    g = materials.natural(w=16, h=16, n=2, seed=seed, roughness=1.2, kmax=4, dither=0.6)
    for y in range(16):
        for x in range(16):
            t.px(x, y, R[4 - materials.LET.index(g[y][x])])
    for i in range(16):
        t.px(i, 0, R[1]); t.px(i, 15, R[0]); t.px(0, i, R[1]); t.px(15, i, R[0])
    for i in range(1, 15):
        t.px(i, 1, R[5]); t.px(1, i, R[5]); t.px(i, 14, R[2]); t.px(14, i, R[2])
    t.px(1, 14, R[3]); t.px(14, 1, R[3])
    for (x, y) in ((3, 3), (12, 3), (3, 12), (12, 12)):
        rivet(t, x, y, R)
    return t


def rivet(t, x, y, R):
    t.px(x, y, R[6]); t.px(x + 1, y + 1, R[1]) if False else None
    t.px(x, y + 1, R[2]); t.px(x + 1, y, R[2]); t.px(x + 1, y + 1, R[1])
    t.px(x, y, R[7])


def recess(t, x, y, w, h, R):
    """A frame set into the plate: its top and left edges in shadow, its bottom and right edges catching light."""
    for i in range(x, x + w):
        t.px(i, y, R[0]); t.px(i, y + h - 1, R[5])
    for j in range(y, y + h):
        t.px(x, j, R[0]); t.px(x + w - 1, j, R[5])
    t.px(x + w - 1, y, R[2]); t.px(x, y + h - 1, R[2])


def glass(t, x, y, w, h, G, seed=3):
    """Glass seen into a dark machine: a calm gradient, darkest under the top edge (the frame's shadow), one glint."""
    for j in range(h):
        k = 0 if j < 2 else (1 if j < h - 2 else 2)
        for i in range(w):
            t.px(x + i, y + j, G[k + (1 if i == 0 and j > 1 else 0) if False else k])
    t.px(x + w - 2, y + 1, G[3]); t.px(x + w - 3, y + 1, G[2])


def head(t, cx, top, tip, R, wood=False):
    """The chisel head on its piston: a rod down from the top of the window, a collar, a wedge bit."""
    for j in range(top, tip - 2):
        t.px(cx, j, R[6]); t.px(cx + 1, j, R[3])
    t.px(cx - 1, tip - 3, R[5]); t.px(cx, tip - 3, R[7]); t.px(cx + 1, tip - 3, R[5]); t.px(cx + 2, tip - 3, R[2])
    if wood:
        t.px(cx - 1, tip - 3, WOOD[4]); t.px(cx + 2, tip - 3, WOOD[2])
    t.px(cx, tip - 2, R[7]); t.px(cx + 1, tip - 2, R[5])
    t.px(cx, tip - 1, R[7]); t.px(cx + 1, tip - 1, R[4])
    t.px(cx, tip, R[6])


def stone_piece(t, x, y, w, h, cut=False):
    for j in range(h):
        for i in range(w):
            v = 6 if j == 0 else (3 if j == h - 1 or i == w - 1 else 5)
            if i == 0 and j:
                v = 6
            t.px(x + i, y + j, STONE[v])
    if cut:  # brick lines appearing where it has been worked
        mid = x + w // 2
        for i in range(w):
            t.px(x + i, y + h // 2, STONE[2])
        t.px(mid, y + 1, STONE[2]); t.px(x + 1, y + h - 1 if h > 2 else y, STONE[2])


def sparks(t, pts):
    for p in pts:
        t.px(*p, SPARK)


def vents(t, x, y, w, rows, R):
    for r in rows:
        for i in range(x, x + w):
            t.px(i, y + r, R[0]); t.px(i, y + r + 1, R[5])
        t.px(x - 1, y + r, R[2]); t.px(x + w, y + r + 1, R[4])


def grate_top(R, seed):
    t = plate(R, seed)
    recess(t, 4, 4, 8, 8, R)
    for j in range(5, 11):
        for i in range(5, 11):
            t.px(i, j, R[0] if j % 2 else R[4])
    return t


# --- the concepts --------------------------------------------------------------------------------------------------------
def concept_d():
    """The placeholder, made a machine: steel, a deep window, a chisel head on a piston over a stone block; side vents,
    a grated intake on top. Working: the glass lights blue-white, the head strikes, sparks."""
    R = DSTEEL
    side = plate(R, 11); vents(side, 5, 5, 6, (0, 3, 6), R)
    top = grate_top(R, 12)
    faces = {"side": side, "top": top}
    for on in (False, True):
        t = plate(R, 10)
        recess(t, 3, 3, 10, 10, R)
        glass(t, 4, 4, 8, 8, GLASS_ON if on else GLASS)
        stone_piece(t, 5, 9, 6, 3, cut=on)
        head(t, 7, 4, 9 if on else 7, R)
        if on:
            sparks(t, ((5, 8), (10, 7), (11, 9)))
        faces["front_on" if on else "front"] = t
    return faces


def concept_e():
    """A control-panel front: a window on the left, a strip on the right with a status lamp, a gauge and a vent;
    a hazard band along the foot on every side."""
    R = DSTEEL

    def band(t):
        for i in range(1, 15):
            for j in (12, 13):
                t.px(i, j, HAZ[1] if ((i + j) // 2) % 2 else HAZ[0])
            t.px(i, 11, R[0]); t.px(i, 14, R[2])

    side = plate(R, 21); band(side); vents(side, 5, 4, 6, (0, 3), R)
    top = grate_top(R, 22)
    faces = {"side": side, "top": top}
    for on in (False, True):
        t = plate(R, 20)
        band(t)
        recess(t, 2, 2, 8, 9, R)
        glass(t, 3, 3, 6, 7, GLASS_ON if on else GLASS, seed=5)
        stone_piece(t, 3, 8, 6, 2, cut=on)
        head(t, 5, 3, 7 if on else 5, R)
        if on:
            sparks(t, ((3, 7), (8, 6)))
        # the strip: lamp, gauge, vent
        recess(t, 11, 2, 3, 3, R)
        t.px(12, 3, LAMP_ON if on else LAMP_OFF)
        recess(t, 11, 6, 3, 3, R)
        t.px(12, 7, R[7]); t.px(13 if on else 11, 6 if on else 6, hx("#d83a2a")) if False else t.px(12 if not on else 13, 7 if not on else 7, hx("#d83a2a"))
        t.px(11, 9, R[0]); t.px(12, 9, R[0]); t.px(13, 9, R[0])
        faces["front_on" if on else "front"] = t
    return faces


def concept_f():
    """A porthole: a round window with a ring of rivets; inside, a cutter head turning against stone, lit orange while
    it works (the warm light of cut stone). Side panels with a seam, a grated top."""
    R = DSTEEL
    side = plate(R, 31)
    for j in range(2, 14):
        side.px(8, j, R[1]); side.px(9, j, R[5])
    top = grate_top(R, 32)
    faces = {"side": side, "top": top}
    ring = ["....xxxx....",
            "..xx....xx..",
            ".x........x.",
            ".x........x.",
            "x..........x",
            "x..........x",
            "x..........x",
            "x..........x",
            ".x........x.",
            ".x........x.",
            "..xx....xx..",
            "....xxxx...."]
    for on in (False, True):
        t = plate(R, 30)
        G = WARM_ON if on else GLASS
        for j, r in enumerate(ring):
            inside = [i for i, ch in enumerate(r)]
            xs = [i for i, ch in enumerate(r) if ch == "x"]
            for i in range(min(xs), max(xs) + 1):
                if r[i] == "x":
                    t.px(2 + i, 2 + j, R[0] if (i + j) < 11 else R[5])
                elif min(xs) < i < max(xs):
                    t.px(2 + i, 2 + j, G[0] if j < 3 else (G[1] if j < 9 else G[2]))
        # reflection
        t.px(10, 4, G[3]); t.px(9, 4, G[2])
        stone_piece(t, 5, 9, 6, 3, cut=on)
        # a cutter disc (side view): a bar with teeth
        y = 8 if on else 7
        for i in range(5, 11):
            t.px(i, y, R[6] if i % 2 else R[4])
        for j in range(3, y):
            t.px(8, j, R[5]); t.px(7, j, R[6])
        if on:
            sparks(t, ((4, 8), (11, 7), (11, 9)))
        for (x, y2) in ((7, 1), (1, 7), (13, 7), (7, 13)):
            pass
        faces["front_on" if on else "front"] = t
    return faces


def concept_g():
    """Lighter iron, wide: a broad window across the front over a conveyor, stone going in on the left and bricks
    coming out on the right under the head; a lamp over the window; working, the inside lights warm."""
    R = ISTEEL
    side = plate(R, 41); vents(side, 4, 6, 8, (0, 3), R)
    top = grate_top(R, 42)
    faces = {"side": side, "top": top}
    for on in (False, True):
        t = plate(R, 40)
        recess(t, 2, 5, 12, 8, R)
        glass(t, 3, 6, 10, 6, WARM_ON if on else GLASS, seed=7)
        # conveyor
        for i in range(3, 13):
            t.px(i, 11, R[1] if i % 2 else R[3])
        stone_piece(t, 3, 9, 3, 2)
        stone_piece(t, 10, 9, 3, 2, cut=True)
        head(t, 7, 6, 10 if on else 8, R)
        if on:
            sparks(t, ((6, 9), (9, 8)))
        # status lamp over the window
        recess(t, 7, 2, 2, 2, R) if False else None
        t.px(7, 3, R[0]); t.px(8, 3, R[0])
        t.px(7, 2, LAMP_ON if on else LAMP_OFF); t.px(8, 2, LAMP_ON_D if on else LAMP_OFF)
        faces["front_on" if on else "front"] = t
    return faces


CONCEPTS = [("D steel, window and piston", concept_d), ("E control panel, hazard band", concept_e),
            ("F porthole", concept_f), ("G light iron, conveyor", concept_g)]


def sheet(made):
    f, small = font(26), font(18)
    W = 1240
    H = 70 + len(made) * 340
    im = Image.new("RGBA", (W, H), hx("#282a33"))
    d = ImageDraw.Draw(im)
    # the placeholder, for reference
    pl = {k: Image.open(PLACE / f"chiseling_machine_{k}.png").convert("RGBA") for k in ("front", "side", "top")}
    d.text((900, 10), "earlier placeholder", font=small, fill="white")
    im.alpha_composite(cube(pl["top"], pl["front"], pl["side"], 6), (920, 40))
    y = 30
    for (name, faces) in made:
        d.text((30, y - 8), name, font=f, fill="white")
        d.text((30, y + 22), "idle", font=small, fill="#c8c8d0")
        d.text((330, y + 22), "working", font=small, fill="#c8c8d0")
        im.alpha_composite(cube(faces["top"].im, faces["front"].im, faces["side"].im, 8), (30, y + 40))
        im.alpha_composite(cube(faces["top"].im, faces["front_on"].im, faces["side"].im, 8), (330, y + 40))
        for k, key in enumerate(("front", "front_on", "side", "top")):
            x0 = 630 + (k % 2) * 140
            y0 = y + 40 + (k // 2) * 150
            if k >= 2 and y == 30:
                x0 += 0
            im.alpha_composite(faces[key].im.resize((128, 128), Image.NEAREST), (x0, y0))
            d.text((x0, y0 + 128), key, font=small, fill="#c8c8d0")
        y += 340
    return im


if __name__ == "__main__":
    made = []
    for name, fn in CONCEPTS:
        faces = fn()
        key = name.split()[0]
        (OUT / key).mkdir(parents=True, exist_ok=True)
        for k, t in faces.items():
            t.im.save(OUT / key / f"{k}.png")
            print(key, k, stats.line(k, t.im))
        made.append((name, faces))
    sheet(made).save(ROOT / "tools" / "out" / "concepts2.png")
    print("wrote", ROOT / "tools" / "out" / "concepts2.png")
