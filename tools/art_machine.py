"""Concepts for the Chiseling Machine's block (DESIGN.md §10), drawn the way vanilla draws its machine blocks (the crafter,
the blast furnace, the stonecutter): a bevelled grey casing lit from the top left round an inset face with one feature,
wood and iron as accents, vanilla's own palettes. Uses Showpiece's art toolkit (its docs/ART.md is the method).

    python tools/art_machine.py     -> tools/out/concepts/<concept>/{front,front_on,side,top}.png and tools/out/concepts.png
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ART = ROOT.parent / "Showpiece" / "tools" / "art"
sys.path.insert(0, str(ART))
import materials  # noqa: E402
import stats  # noqa: E402

VANILLA = ROOT.parent / "Showpiece" / "build" / "mcsrc" / "assets" / "minecraft" / "textures" / "block"
OUT = ROOT / "tools" / "out" / "concepts"


def hx(h):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


# Vanilla's ramps, dark to light (read off stonecutter, blast furnace, crafter, lantern; tools/art/vanilla_ramps.py).
STONE = [hx(c) for c in ("#3f3e42", "#494848", "#595858", "#686868", "#747474", "#7f7f7f", "#8f8f8f", "#9c9c9c", "#abacab")]
WOOD = [hx(c) for c in ("#3b2b12", "#503d1e", "#67502c", "#7e6237", "#967441", "#af8f55", "#c29d62")]
IRON = [hx(c) for c in ("#252c3d", "#3e4453", "#424a5e", "#495065", "#6b7287")]
STEEL = [hx(c) for c in ("#6a6a70", "#9a9aa2", "#c4c4cc", "#e6e6ee")]
DARK = [hx(c) for c in ("#1c1b1f", "#26252a", "#302f35")]
GLOW = [hx(c) for c in ("#5a2e10", "#8a4a16", "#c0701e", "#f0a436", "#ffd27a")]
SPARK = hx("#fff4c8")


class T:
    """A 16 x 16 texture being drawn."""

    def __init__(self):
        self.im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        self.p = self.im.load()

    def px(self, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            self.p[x, y] = c

    def rect(self, x, y, w, h, c):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.px(xx, yy, c)

    def grid(self, x0, y0, rows, key):
        for y, r in enumerate(rows):
            for x, ch in enumerate(r):
                if ch in key:
                    self.px(x0 + x, y0 + y, key[ch])

    def copy(self):
        t = T()
        t.im = self.im.copy()
        t.p = t.im.load()
        return t


def stone_field(seed, lo=3, hi=6, x0=0, y0=0, w=16, h=16, t=None):
    """Smooth stone, vanilla's way: one field cut into steps (materials.natural), in STONE[lo..hi]."""
    t = t or T()
    g = materials.natural(w=w, h=h, n=hi - lo + 1, seed=seed, roughness=0.8, kmax=6, dither=1.1)
    for y in range(h):
        for x in range(w):
            t.px(x0 + x, y0 + y, STONE[lo + materials.LET.index(g[y][x])])
    return t


def casing(seed=1):
    """The shared casing: smooth stone, a bevel lit top-left (light top row and left column, dark bottom and right),
    darker corner studs, as the crafter's and blast furnace's casings are."""
    t = stone_field(seed, 3, 6)
    for i in range(16):
        t.px(i, 0, STONE[7] if i % 5 else STONE[6])
        t.px(0, i, STONE[6])
        t.px(i, 15, STONE[1])
        t.px(15, i, STONE[2])
        t.px(i, 1, STONE[6] if 1 <= i <= 14 else t.p[i, 1])
    t.px(15, 0, STONE[4])
    t.px(0, 15, STONE[3])
    for (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):     # studs: a lit top-left, a dark bottom-right
        t.px(x, y, STONE[2])
    return t


def inset(t, x, y, w, h):
    """A face set into the casing: dark rim on the top and left (in shadow), light on the bottom and right."""
    for i in range(w):
        t.px(x + i, y, STONE[1])
        t.px(x + i, y + h - 1, STONE[7])
    for i in range(h):
        t.px(x, y + i, STONE[1])
        t.px(x + w - 1, y + i, STONE[7])
    t.px(x + w - 1, y, STONE[4])
    t.px(x, y + h - 1, STONE[4])


# --- concept A: the crafter's kin -------------------------------------------------------------------------------------
CHISEL_A = [
    "......ss",
    ".....ssS",
    "....ssS.",
    "...hsS..",
    "..hhS...",
    ".hhh....",
    "hhw.....",
    "hw......",
]


def concept_a():
    side = casing(3)
    band = 6                                           # an iron band round the middle, riveted
    for x in range(16):
        side.px(x, band, IRON[2])
        side.px(x, band + 1, IRON[1])
        side.px(x, band + 2, IRON[0] if x % 7 else IRON[1])
    for x in (3, 12):
        side.px(x, band + 1, STEEL[1])
    top = casing(5)
    inset(top, 3, 3, 10, 10)                          # a hatch with wood boards, as the crafter's top
    for y in range(4, 12):
        for x in range(4, 12):
            top.px(x, y, WOOD[3 + ((x + 3 * (y // 2)) % 3 == 0)] if (y % 2) else WOOD[4 + (x % 4 == 1)])
        top.px(4, y, WOOD[5])
    for x in range(4, 12):
        top.px(x, 11, WOOD[1])
    front = casing(7)
    inset(front, 3, 3, 10, 9)
    front.rect(4, 4, 8, 7, DARK[1])
    for x in range(4, 12):
        front.px(x, 4, DARK[0])                        # the window's top in deepest shadow
    for y in range(5, 11):
        front.px(4, y, DARK[0])
    key = {"s": STEEL[2], "S": STEEL[0], "h": WOOD[3], "w": WOOD[1]}
    front.grid(4, 3, CHISEL_A, key)
    front.px(10, 4, STEEL[3])                          # the glint on its edge
    # The block it works on, at the window's foot, and the plate the machine stands on.
    front.rect(5, 9, 4, 2, STONE[5])
    front.rect(5, 10, 4, 1, STONE[3])
    front.px(5, 9, STONE[7])
    on = front.copy()
    on.rect(4, 4, 8, 7, GLOW[0])                       # lit: the interior glows warm
    for x in range(4, 12):
        on.px(x, 10, GLOW[2])
        on.px(x, 9, GLOW[1])
    on.grid(4, 4, CHISEL_A, key)                       # the chisel one pixel lower: striking
    on.rect(5, 9, 4, 2, STONE[5])
    on.rect(5, 10, 4, 1, STONE[3])
    for (x, y) in ((9, 8), (10, 7), (4, 8)):
        on.px(x, y, SPARK)
    on.px(10, 5, STEEL[3])
    return {"front": front, "front_on": on, "side": side, "top": top}


# --- concept B: the stonecutter's kin --------------------------------------------------------------------------------
def concept_b():
    # The side: a stone slab top half over wooden legs and rails, as the stonecutter's side.
    side = T()
    stone_field(11, 4, 7, 0, 0, 16, 7, side)
    for x in range(16):
        side.px(x, 0, STONE[8] if x % 6 else STONE[7])
        side.px(x, 6, STONE[2])
    side.rect(0, 7, 16, 9, (0, 0, 0, 0))
    for y in range(7, 16):                             # two legs
        for x in (1, 2, 13, 14):
            side.px(x, y, WOOD[4] if x in (1, 13) else WOOD[2])
    for x in range(1, 15):                             # a rail across
        side.px(x, 9, WOOD[4])
        side.px(x, 10, WOOD[2])
    side.rect(3, 11, 10, 5, (0, 0, 0, 0))
    top = stone_field(13, 4, 7)
    for i in range(16):
        top.px(i, 0, STONE[8])
        top.px(0, i, STONE[7])
        top.px(i, 15, STONE[2])
        top.px(15, i, STONE[3])
    for (x, y) in ((0, 0), (15, 0), (0, 15), (15, 15), (1, 0), (0, 1)):   # wooden corners, as the stonecutter's
        top.px(x, y, WOOD[5])
    # The chisel's slot across the middle, its blade standing in it.
    top.rect(3, 7, 10, 2, DARK[1])
    for x in range(3, 13):
        top.px(x, 7, DARK[0])
        top.px(x, 9, STONE[8])
    top.rect(6, 7, 4, 1, STEEL[1])
    top.px(6, 7, STEEL[3])
    front = side.copy()
    front.rect(5, 2, 6, 3, DARK[1])                    # a small window into the slab
    for x in range(5, 11):
        front.px(x, 2, DARK[0])
        front.px(x, 5, STONE[8])
    front.rect(6, 3, 3, 1, STEEL[2])
    on = front.copy()
    on.rect(5, 3, 6, 2, GLOW[2])
    on.rect(6, 3, 3, 1, STEEL[3])
    on.px(10, 3, SPARK)
    return {"front": front, "front_on": on, "side": side, "top": top}


# --- concept C: the mason's block ------------------------------------------------------------------------------------
EMBLEM = [
    "........",
    ".WW...s.",
    ".WWW.sS.",
    "..wWsS..",
    "...sw...",
    "..sS.w..",
    ".sS...w.",
    "........",
]


def bracket(t, x, y, dx, dy):
    """An iron corner bracket, three pixels each way, a rivet in its corner (the blast furnace's)."""
    for i in range(3):
        t.px(x + dx * i, y, IRON[3] if i == 0 else IRON[2])
        t.px(x, y + dy * i, IRON[3] if i == 0 else IRON[1])
    t.px(x, y, STEEL[1])


def concept_c():
    def bricks(seed):
        g = materials.masonry(w=16, h=16, n=7, courses=((0, 8, 0), (8, 8, 8)), brick=16, seed=seed)
        t = T()
        for y in range(16):
            for x in range(16):
                t.px(x, y, STONE[1 + materials.LET.index(g[y][x])])
        return t
    side = bricks(21)
    for (x, y, dx, dy) in ((0, 0, 1, 1), (15, 0, -1, 1), (0, 15, 1, -1), (15, 15, -1, -1)):
        bracket(side, x, y, dx, dy)
    top = bricks(23)
    for (x, y, dx, dy) in ((0, 0, 1, 1), (15, 0, -1, 1), (0, 15, 1, -1), (15, 15, -1, -1)):
        bracket(top, x, y, dx, dy)
    front = casing(25)
    inset(front, 3, 3, 10, 10)
    stone_field(27, 2, 4, 4, 4, 8, 8, front)
    key = {"W": WOOD[4], "w": WOOD[2], "s": STEEL[2], "S": STEEL[0]}
    front.grid(4, 4, EMBLEM, key)                      # a mallet and a chisel crossed, as carved relief
    on = front.copy()
    for (x, y) in ((4, 11), (11, 11), (4, 4), (11, 4)):
        on.px(x, y, GLOW[3])
    for x in range(5, 11):
        on.px(x, 11, GLOW[2])
    on.px(9, 7, SPARK)
    return {"front": front, "front_on": on, "side": side, "top": top}


CONCEPTS = {"A crafter's kin": concept_a, "B stonecutter's kin": concept_b, "C mason's block": concept_c}


# --- the sheet: each concept as a block in three-quarter view (vanilla's face shading), beside its vanilla relatives -------
def shade(im, k):
    out = im.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            px[x, y] = (int(r * k), int(g * k), int(b * k), a)
    return out


def cube(top, front, side, s=8):
    """A block drawn as vanilla's inventory shows it: the top lit 1.0, the front 0.8, the side 0.6."""
    n = 16 * s
    W, H = 2 * n, 2 * n
    canvas = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    t = shade(top, 1.0).resize((n, n), Image.NEAREST)
    f = shade(front, 0.8).resize((n, n), Image.NEAREST)
    sd = shade(side, 0.6).resize((n, n), Image.NEAREST)
    # Top: a rhombus. Map the square onto it with an affine transform (inverse mapping).
    top_img = t.transform((W, n), Image.AFFINE, (0.5, 1.0, -n * 0.5, -0.5, 1.0, n * 0.5), Image.NEAREST)
    canvas.alpha_composite(top_img, (0, 0))
    left = f.transform((n, int(n * 1.5)), Image.AFFINE, (1.0, 0, 0, -0.5, 1.0, 0), Image.NEAREST)
    canvas.alpha_composite(left, (0, n // 2))
    right = sd.transform((n, int(n * 1.5)), Image.AFFINE, (1.0, 0, 0, 0.5, 1.0, -n * 0.5), Image.NEAREST)
    canvas.alpha_composite(right, (n, n // 2))
    return canvas


def vanilla(name):
    return Image.open(VANILLA / f"{name}.png").convert("RGBA").crop((0, 0, 16, 16))


def font(size):
    try:
        return ImageFont.truetype(str(ART / "fonts" / "Rajdhani-Bold.ttf"), size)
    except OSError:
        return ImageFont.load_default()


def sheet(made):
    refs = [("Stonecutter", vanilla("stonecutter_top"), vanilla("stonecutter_side"), vanilla("stonecutter_side")),
            ("Crafter", vanilla("crafter_top"), vanilla("crafter_north"), vanilla("crafter_east")),
            ("Blast furnace", vanilla("blast_furnace_top"), vanilla("blast_furnace_front"), vanilla("blast_furnace_side"))]
    cw, ch = 300, 340
    rows = len(made) + 1
    im = Image.new("RGBA", (cw * 4 + 20, ch * rows + 20), (43, 46, 52, 255))
    d = ImageDraw.Draw(im)
    for i, (name, top, front, side) in enumerate(refs):
        c = cube(top, front, side, 8)
        im.alpha_composite(c.resize((256, 256), Image.NEAREST), (10 + i * cw + 20, 50))
        d.text((10 + i * cw + 20, 14), f"vanilla: {name}", fill=(220, 220, 220), font=font(26))
    for r, (name, faces) in enumerate(made.items()):
        y = 20 + (r + 1) * ch
        c = cube(faces["top"].im, faces["front"].im, faces["side"].im, 8)
        im.alpha_composite(c.resize((256, 256), Image.NEAREST), (30, y + 36))
        c2 = cube(faces["top"].im, faces["front_on"].im, faces["side"].im, 8)
        im.alpha_composite(c2.resize((256, 256), Image.NEAREST), (30 + cw, y + 36))
        d.text((30, y), f"{name}: idle", fill=(240, 240, 240), font=font(28))
        d.text((30 + cw, y), "working", fill=(240, 240, 240), font=font(28))
        for k, face in enumerate(("front", "front_on", "side", "top")):
            fx, fy = 30 + 2 * cw + (k % 2) * 150, y + 40 + (k // 2) * 150
            im.alpha_composite(faces[face].im.resize((128, 128), Image.NEAREST), (fx, fy))
            d.text((fx, fy + 128), face, fill=(180, 180, 180), font=font(20))
    im.save(ROOT / "tools" / "out" / "concepts.png")


if __name__ == "__main__":
    made = {}
    for name, fn in CONCEPTS.items():
        faces = fn()
        made[name] = faces
        folder = OUT / name.split(" ")[0]
        folder.mkdir(parents=True, exist_ok=True)
        for face, t in faces.items():
            t.im.save(folder / f"{face}.png")
            print(name, face, stats.line(face, t.im) if hasattr(stats, "line") else "")
    sheet(made)
    print("wrote", ROOT / "tools" / "out" / "concepts.png")
