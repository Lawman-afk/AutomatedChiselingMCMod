"""The Chiseling Machine's GUI textures, in Minecraft's own style. What vanilla already has the screen draws by name
(the stonecutter's scroll bar, buttons, the checkbox box, items as icons); what it lacks is drawn here in vanilla's ways
(its container colours, its #555555 empty-slot silhouettes, outlined item-style icons):

    textures/gui/chiseler.png     the window (176 x 222 at 0,0) and its sprites (x >= 180)
    textures/gui/side_config.png  the config tab, collapsed and open, and its gear and bolt icons

Every position here is mirrored in the Java screen (ChiselingMachineScreen, SideConfigTab): change both together.

    python tools/gui.py            (writes both)
    python tools/gui.py preview    (also writes the icons, 12 times their size, to tools/out/icons.png)
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
GUI = ROOT / "src/main/resources/assets/automatedchiseling/textures/gui"


def hexc(h: str, a: int = 255) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


CLEAR = (0, 0, 0, 0)
BLACK = hexc("#000000")
PANEL = hexc("#c6c6c6")
WHITE = hexc("#ffffff")
SHADE = hexc("#555555")
SLOT = hexc("#8b8b8b")
SLOT_DARK = hexc("#373737")

W, H = 176, 222
# The window's layout (mirrored in ChiselingMachineScreen and ChiselingMachineMenu).
ENERGY_BAR = (8, 18, 12, 92)        # frame; its bottom lines up with the grid's
LAMP = (11, 7, 6, 6)                # over the energy bar's middle; the title at 26, as the slots and the grid
INPUT = (26, 18)
ARROW = (46, 19, 22, 15)
OUTPUTS = [(72, 18), (90, 18)]
POWER = (143, 18, 18, 18)          # its middle on the grid frame's right edge (x 152)
SEARCH = (26, 40, 126, 12)
GRID = (26, 54, 7, 3)               # x, y, columns, rows of 18 px square tiles (the inventory's size)
SCROLL = (157, 53, 10, 56)          # the track's frame: from the grid's frame top to its bottom; the thumb is 12 wide
TOOLS = (7, 113, 9)                 # first slot's frame x, y, and how many
INVENTORY = (7, 139)
# Sprites in chiseler.png.
ENERGY_FILL = (180, 0)              # 10 x 90
POWER_ICON = (192, 0)               # 16 x 16 each: on, then off at +18
ARROW_FILL = (192, 18)              # 22 x 15
TILES = (180, 92)                   # 18 x 18 each, 20 apart: plain, hovered, chosen
GHOST = (180, 112)                  # 16 x 16: the tool slots' chisel, drawn only while the slot is empty
CHECK = (200, 112)                  # 17 x 17: the tick drawn over vanilla's empty checkbox


class Tex:
    def __init__(self, w: int, h: int) -> None:
        self.img = Image.new("RGBA", (w, h), CLEAR)
        self.p = self.img.load()

    def px(self, x, y, c):
        self.p[x, y] = c

    def rect(self, x, y, w, h, c):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.p[xx, yy] = c

    def hline(self, x, y, w, c):
        self.rect(x, y, w, 1, c)

    def vline(self, x, y, h, c):
        self.rect(x, y, 1, h, c)


def panel(t: Tex, x: int, y: int, w: int, h: int) -> None:
    """Minecraft's container panel: a black outline with cut corners, white top-left, grey bottom-right."""
    t.rect(x + 1, y + 1, w - 2, h - 2, PANEL)
    t.hline(x + 2, y, w - 4, BLACK)
    t.hline(x + 2, y + h - 1, w - 4, BLACK)
    t.vline(x, y + 2, h - 4, BLACK)
    t.vline(x + w - 1, y + 2, h - 4, BLACK)
    for cx, cy in ((x + 1, y + 1), (x + w - 2, y + 1), (x + 1, y + h - 2), (x + w - 2, y + h - 2)):
        t.px(cx, cy, BLACK)
    t.hline(x + 2, y + 1, w - 5, WHITE)
    t.hline(x + 2, y + 2, w - 6, WHITE)
    t.vline(x + 1, y + 2, h - 5, WHITE)
    t.vline(x + 2, y + 2, h - 6, WHITE)
    t.hline(x + 3, y + h - 2, w - 5, SHADE)
    t.hline(x + 4, y + h - 3, w - 6, SHADE)
    t.vline(x + w - 2, y + 3, h - 5, SHADE)
    t.vline(x + w - 3, y + 4, h - 6, SHADE)
    t.px(x + w - 3, y + 2, PANEL)
    t.px(x + 2, y + h - 3, PANEL)


def slot(t: Tex, x: int, y: int, w: int = 18, h: int = 18) -> None:
    """A slot (the item sits at x+1, y+1): dark top-left edge, white bottom-right, grey inside."""
    t.rect(x, y, w, h, SLOT)
    t.hline(x, y, w - 1, SLOT_DARK)
    t.vline(x, y, h - 1, SLOT_DARK)
    t.hline(x + 1, y + h - 1, w - 1, WHITE)
    t.vline(x + w - 1, y + 1, h - 1, WHITE)


def raised(t: Tex, x: int, y: int, w: int, h: int, face, light, dark) -> None:
    t.rect(x, y, w, h, face)
    t.hline(x, y, w - 1, light)
    t.vline(x, y, h - 1, light)
    t.hline(x, y + h - 1, w, dark)
    t.vline(x + w - 1, y, h, dark)


def arrow_mask(w: int, h: int) -> list[tuple[int, int]]:
    """A right-pointing arrow: a shaft, then a head (the furnace's kind)."""
    pts, mid = [], h // 2
    for x in range(w):
        if x < w - 8:
            pts += [(x, y) for y in range(mid - 2, mid + 3)]
        else:
            half = (w - x) - 1
            pts += [(x, y) for y in range(mid - half, mid + half + 1)]
    return pts


# --- shapes, drawn at 4 times the size and kept where they cover half a pixel ------------------------------------------
def seg_dist(px, py, ax, ay, bx, by):
    dx, dy = bx - ax, by - ay
    k = max(0.0, min(1.0, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)))
    return math.hypot(px - (ax + k * dx), py - (ay + k * dy))


def inside_poly(px, py, pts):
    hit = False
    for i in range(len(pts)):
        (ax, ay), (bx, by) = pts[i], pts[(i + 1) % len(pts)]
        if (ay > py) != (by > py) and px < ax + (py - ay) * (bx - ax) / (by - ay):
            hit = not hit
    return hit


def coverage(w, h, test, ss=4, keep=0.5):
    on = set()
    for y in range(h):
        for x in range(w):
            n = sum(test(x + (i + 0.5) / ss, y + (j + 0.5) / ss) for i in range(ss) for j in range(ss))
            if n >= keep * ss * ss:
                on.add((x, y))
    return on


def shaded(t: Tex, x0, y0, pixels, ramp, outline=None, corners=True, keep_clear=frozenset()):
    """Fill a shape lit from the top left (ramp: dark, mid, light, shine), with a 1 px outline round it if given."""
    for x, y in pixels:
        up_left = ((x - 1, y) not in pixels) + ((x, y - 1) not in pixels)
        down_right = ((x + 1, y) not in pixels) + ((x, y + 1) not in pixels)
        c = ramp[3] if up_left == 2 else ramp[2] if up_left else ramp[0] if down_right else ramp[1]
        t.px(x0 + x, y0 + y, c)
    if outline is not None:
        for x, y in pixels:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)) + (((1, 1), (-1, -1), (1, -1), (-1, 1)) if corners else ()):
                n = (x + dx, y + dy)
                if n not in pixels and n not in keep_clear and t.p[x0 + n[0], y0 + n[1]][3] == 0:
                    t.px(x0 + n[0], y0 + n[1], outline)


def grid(rows) -> set:
    return {(x, y) for y, r in enumerate(rows) for x, c in enumerate(r) if c == "#"}


def power_sign() -> set:
    """The switch's power sign, in 16 x 16: a ring 2 px thick round (8, 8.5), broken 40 degrees each side of the top, and a
    2 px bar from just above the ring to its middle."""
    shape = set()
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - 8.0, y + 0.5 - 8.5
            if 4.4 <= math.hypot(dx, dy) <= 6.4 and abs(math.degrees(math.atan2(dx, -dy))) > 40:
                shape.add((x, y))
            if x in (7, 8) and 2 <= y <= 7:
                shape.add((x, y))
    return shape


def power() -> set:
    """The power sign, 14 x 14 (16 x 16 with its outline): a ring 2 px thick, broken at the top with a pixel's space each
    side of a 2 px bar down through the gap. Chunky strokes, as icons this small need."""
    shape = set()
    for y in range(14):
        for x in range(14):
            dx, dy = x + 0.5 - 7.0, y + 0.5 - 7.5
            d = math.hypot(dx, dy)
            if 4.6 <= d <= 6.6 and not (abs(dx) < 3.0 and dy < 0):
                shape.add((x, y))
            if x in (6, 7) and 0 <= y <= 7:
                shape.add((x, y))
    return shape


def power_gap() -> frozenset:
    """The space between the power sign's bar and its ring: kept clear of the outline."""
    return frozenset((x, y) for y in range(14) for x in range(14)
                     if abs(x + 0.5 - 7.0) < 3.0 and y + 0.5 - 7.5 < 0 and x not in (6, 7) and math.hypot(x + 0.5 - 7.0, y + 0.5 - 7.5) <= 6.6)


def outlined(t: Tex, x0, y0, shape, fill, edge, outline, keep_clear=frozenset()):
    """A shape filled flat, its lower right a shade darker (one tone, no single-pixel noise), and a 1 px outline round its
    outside in a darker shade of its own colour."""
    for x, y in shape:
        t.px(x0 + x, y0 + y, edge if ((x + 1, y) not in shape or (x, y + 1) not in shape) and x + y > 13 else fill)
    for x, y in shape:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (x + dx, y + dy)
            if n not in shape and n not in keep_clear and t.p[x0 + n[0], y0 + n[1]][3] == 0:
                t.px(x0 + n[0], y0 + n[1], outline)


def gear() -> set:
    """A cog, 16 x 16: eight teeth round a ring, a hole in the middle."""
    shape = set()
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - 8, y + 0.5 - 8
            d = math.hypot(dx, dy)
            tooth = math.cos(math.atan2(dy, dx) * 8) > 0.35 and d <= 7.0
            if 2.2 <= d <= 5.0 or tooth and d > 2.2:
                shape.add((x, y))
    return shape


def wrench() -> set:
    """An open-end wrench, 16 x 16 (room left for its outline): a round head at the top right, its jaw open to the corner
    along the 45 degree line the 3 px handle runs on to the bottom left."""
    shape = set()
    for y in range(16):
        for x in range(16):
            cx, cy = x + 0.5, y + 0.5
            head = math.hypot(cx - 10.6, cy - 5.4) <= 4.1
            handle = 15 <= x + y <= 17 and 2 <= x <= 8
            if (head or handle) and (x, y) not in WRENCH_JAW:
                shape.add((x, y))
    return shape


# The jaw: the head's slot along the handle's line, open to the top-right corner; left clear of the outline.
WRENCH_JAW = frozenset((x, y) for y in range(16) for x in range(16) if 15 <= x + y <= 17 and x >= 11)


BOLT_ROWS = [
    "..........",
    ".....###..",
    "....###...",
    "...###....",
    "..######..",
    "....###...",
    "...###....",
    "..###.....",
    "..#.......",
    "..........",
]


def bolt() -> set:
    """A lightning bolt, drawn by hand in 10 x 10 (its outline added round it)."""
    return grid(BOLT_ROWS)


def tick() -> set:
    """The check mark, 17 x 17 (over vanilla's empty checkbox): a short stroke down, a long one up to the top right."""
    return coverage(17, 17, lambda x, y: seg_dist(x, y, 4.2, 8.8, 7.2, 12.0) <= 1.05 or seg_dist(x, y, 7.2, 12.0, 13.6, 3.4) <= 1.05)


def chisel() -> set:
    """The tool slots' chisel, 16 x 16: a wooden handle at the bottom left, a steel blade to a flat edge at the top right."""
    return coverage(16, 16, lambda x, y: seg_dist(x, y, 2.5, 13.5, 6.5, 9.5) <= 1.7 or seg_dist(x, y, 6.5, 9.5, 11.5, 4.5) <= 1.05
                    or seg_dist(x, y, 10.5, 3.0, 13.0, 5.5) <= 1.0)


GREEN = [hexc("#2a8a2a"), hexc("#46c046"), hexc("#7ce07c"), hexc("#c8ffc8")]
RED = [hexc("#8a1c1c"), hexc("#d03a30"), hexc("#f06a58"), hexc("#ffc0b0")]
STEEL = [hexc("#6a6a6a"), hexc("#a4a4a4"), hexc("#d4d4d4"), hexc("#f6f6f6")]
GOLD = [hexc("#b07010"), hexc("#f0b828"), hexc("#ffdc50"), hexc("#fff4b0")]


def window() -> None:
    t = Tex(256, 256)
    panel(t, 0, 0, W, H)
    lx, ly, lw, lh = LAMP
    slot(t, lx - 1, ly - 1, lw + 2, lh + 2)
    ex, ey, ew, eh = ENERGY_BAR
    slot(t, ex, ey, ew, eh)
    t.rect(ex + 1, ey + 1, ew - 2, eh - 2, SLOT_DARK)
    slot(t, *INPUT)
    for ax, ay in arrow_mask(ARROW[2], ARROW[3]):
        t.px(ARROW[0] + ax, ARROW[1] + ay, SLOT)
    for x, y in OUTPUTS:
        slot(t, x, y)
    sx, sy, sw, sh = SEARCH
    t.rect(sx, sy, sw, sh, SHADE)
    t.rect(sx + 1, sy + 1, sw - 2, sh - 2, BLACK)
    gx, gy, cols, rows = GRID
    slot(t, gx - 1, gy - 1, cols * 18 + 2, rows * 18 + 2)
    t.rect(gx, gy, cols * 18, rows * 18, SLOT_DARK)
    slot(t, *SCROLL)
    t.rect(SCROLL[0] + 1, SCROLL[1] + 1, SCROLL[2] - 2, SCROLL[3] - 2, SLOT_DARK)
    tx, ty, n = TOOLS
    for i in range(n):
        slot(t, tx + i * 18, ty)
    ix, iy = INVENTORY
    for r in range(3):
        for c in range(9):
            slot(t, ix + c * 18, iy + r * 18)
    for c in range(9):
        slot(t, ix + c * 18, iy + 58)
    # The energy fill: FE's red, shaded across like a rod (dark edges, a light line left of the middle).
    across = ["#6a0e0e", "#a01818", "#d02a22", "#f0564a", "#ff8a78", "#f06a58", "#d83a2e", "#b82222", "#901414", "#6a0e0e"]
    fx, fy = ENERGY_FILL
    for yy in range(eh - 2):
        for xx, c in enumerate(across):
            t.px(fx + xx, fy + yy, hexc(c))
    # The switch: the power sign in white when on, grey when off, with the shadow vanilla puts under button text (the user's
    # pick: tools/icon_options.py's second batch, option 1).
    sign = power_sign()
    for k, colour in enumerate(("#e0e0e0", "#a0a0a0")):             # (vanilla's button text white, and its grey)
        x0 = POWER_ICON[0] + k * 18
        for x, y in sign:
            t.px(x0 + x + 1, POWER_ICON[1] + y + 1, hexc("#3f3f3f"))
        for x, y in sign:
            t.px(x0 + x, POWER_ICON[1] + y, hexc(colour))
    for ax, ay in arrow_mask(ARROW[2], ARROW[3]):
        t.px(ARROW_FILL[0] + ax, ARROW_FILL[1] + ay, WHITE)
    # The grid's tiles, the inventory's size: a raised grey square, lighter under the mouse, the chosen one pressed in with a
    # green edge.
    x0, y0 = TILES
    raised(t, x0, y0, 18, 18, hexc("#a8a8a8"), hexc("#dcdcdc"), SHADE)
    raised(t, x0 + 20, y0, 18, 18, hexc("#c4c4c4"), WHITE, SHADE)
    t.rect(x0 + 40, y0, 18, 18, hexc("#6e7e6e"))
    for e in range(18):
        for p in ((e, 0), (e, 17), (0, e), (17, e)):
            t.px(x0 + 40 + p[0], y0 + p[1], hexc("#3caa3c"))
    t.hline(x0 + 41, y0 + 1, 16, SLOT_DARK)
    t.vline(x0 + 41, y0 + 1, 16, SLOT_DARK)
    for x, y in chisel():
        t.px(GHOST[0] + x, GHOST[1] + y, hexc("#555555", 0x78))
    for x, y in tick():                                      # (a drop shadow, then the tick)
        t.px(CHECK[0] + x + 1, CHECK[1] + y + 1, hexc("#3a3a3a"))
    for x, y in tick():
        t.px(CHECK[0] + x, CHECK[1] + y, hexc("#f0f0f0"))
    t.img.save(GUI / "chiseler.png")


# --- the config tab (side_config.png) ----------------------------------------------------------------------------------
TAB = (0, 0, 24, 26)
PANEL_AT = (0, 32, 118, 150)
GEAR_ICON = (130, 0)                # 16 x 16
BOLT_ICON = (150, 0)                # 10 x 10


def side_config() -> None:
    t = Tex(256, 256)
    tx, ty, tw, th = TAB
    panel(t, tx, ty, tw, th)
    t.rect(tx, ty + 2, 3, th - 4, PANEL)
    px, py, pw, ph = PANEL_AT
    panel(t, px, py, pw, ph)
    t.rect(px, py + 2, 3, ph - 4, PANEL)
    t.hline(px + 6, py + 104, pw - 12, SHADE)
    t.hline(px + 6, py + 105, pw - 12, WHITE)
    # The tab's icon: a gear (the user's pick from tools/icon_options.py, "Gear option is good").
    g = gear()
    x0, y0 = GEAR_ICON
    for x, y in g:
        light = (x - 1, y) not in g or (x, y - 1) not in g
        dark = (x + 1, y) not in g or (x, y + 1) not in g
        t.px(x0 + x, y0 + y, STEEL[2] if light and not dark else STEEL[0] if dark and not light else STEEL[1])
    for x, y in g:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (x + dx, y + dy)
            if n not in g and 0 <= n[0] < 16 and 0 <= n[1] < 16 and t.p[x0 + n[0], y0 + n[1]][3] == 0:
                t.px(x0 + n[0], y0 + n[1], hexc("#3c3f44"))
    b = bolt()
    shaded(t, BOLT_ICON[0], BOLT_ICON[1], b, GOLD, hexc("#6a3a00"), corners=False)
    t.img.save(GUI / "side_config.png")


def preview() -> None:
    a = Image.open(GUI / "chiseler.png")
    b = Image.open(GUI / "side_config.png")
    im = Image.new("RGBA", (130, 40), PANEL)
    for src, box, at in ((a, (192, 0, 228, 16), (2, 2)), (b, (130, 0, 146, 16), (42, 2)), (b, (150, 0, 160, 10), (62, 2)),
                         (a, (180, 112, 196, 128), (70, 2)), (a, (200, 112, 217, 129), (90, 2)), (a, (180, 92, 238, 110), (2, 20))):
        part = src.crop(box)
        im.alpha_composite(part, at)
    out = ROOT / "tools/out"
    out.mkdir(exist_ok=True)
    im.resize((im.width * 12, im.height * 12), Image.NEAREST).save(out / "icons.png")


if __name__ == "__main__":
    GUI.mkdir(parents=True, exist_ok=True)
    window()
    side_config()
    if "preview" in sys.argv:
        preview()
    print(f"wrote {GUI}")
