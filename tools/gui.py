"""The Chiseling Machine's GUI textures, in Minecraft's own style. What vanilla already has the screen draws by name
(the stonecutter's scroll bar, buttons, the checkbox, items as icons); what it lacks is
drawn here in vanilla's ways (its container colours, its #555555 empty-slot silhouettes, its outlined item icons):

    textures/gui/chiseler.png     the window (176 x 222 at 0,0) and its sprites (x >= 180)
    textures/gui/side_config.png  the config tab, collapsed and open, and its wrench and bolt icons

Every position here is mirrored in the Java screen (ChiselingMachineScreen, SideConfigTab): change both together.

    python tools/gui.py
"""
from __future__ import annotations

import math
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
GHOST = hexc("#555555")             # vanilla's empty-slot silhouettes

W, H = 176, 222
# The window's layout (mirrored in ChiselingMachineScreen and ChiselingMachineMenu).
LAMP = (8, 6, 6, 6)                 # top left, the title beside it
ENERGY_BAR = (8, 18, 12, 88)        # frame; the fill is 10 x 86 inside it
INPUT = (26, 18)
ARROW = (46, 19, 22, 15)            # the arrow's track
OUTPUTS = [(72, 18), (90, 18)]
POWER = (150, 18, 18, 18)
SEARCH = (26, 40, 128, 12)
GRID = (26, 54, 8, 3)               # x, y, columns, rows of 16 x 18 tiles
SCROLL = (156, 54, 12, 54)
TOOLS = (7, 113, 9)                 # first slot's frame x, y, and how many
INVENTORY = (7, 139)
# Sprites in chiseler.png.
ENERGY_FILL = (180, 0)              # 10 x 86
POWER_ICON = (196, 0)               # 16 x 16 each: on, off
ARROW_FILL = (196, 20)              # 22 x 15
TILES = (180, 90)                   # 16 x 18 each, 18 apart: plain, hovered, chosen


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


# --- shapes: a mask from segments and discs, then vanilla-style outline and shading ---------------------------------------
def seg_dist(px, py, ax, ay, bx, by):
    dx, dy = bx - ax, by - ay
    k = max(0.0, min(1.0, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)))
    return math.hypot(px - (ax + k * dx), py - (ay + k * dy))


def mask(size, parts):
    """Pixels whose centre lies in any part: ("seg", ax, ay, bx, by, r) or ("disc", cx, cy, r) or ("cut", ...) to remove."""
    on = set()
    for y in range(size):
        for x in range(size):
            cx, cy = x + 0.5, y + 0.5
            inside = False
            for p in parts:
                d = seg_dist(cx, cy, *p[1:5]) if p[0] in ("seg", "cutseg") else math.hypot(cx - p[1], cy - p[2])
                r = p[5] if p[0] in ("seg", "cutseg") else p[3]
                if d <= r:
                    inside = p[0] in ("seg", "disc")
            if inside:
                on.add((x, y))
    return on


def silhouette(t: Tex, x0, y0, pixels, colour=GHOST):
    for x, y in pixels:
        t.px(x0 + x, y0 + y, colour)


def icon(t: Tex, x0, y0, pixels, ramp, outline):
    """An item-style icon: a dark outline round the shape, lit from the top left (ramp: dark, mid, light, shine)."""
    for x, y in pixels:
        lit = ((x - 1, y) not in pixels) + ((x, y - 1) not in pixels)
        dark = ((x + 1, y) not in pixels) + ((x, y + 1) not in pixels)
        c = ramp[3] if lit == 2 else ramp[2] if lit else ramp[0] if dark else ramp[1]
        t.px(x0 + x, y0 + y, c)
    for x, y in pixels:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (x + dx, y + dy)
            if n not in pixels and 0 <= x0 + n[0] < t.img.width and 0 <= y0 + n[1] < t.img.height and t.p[x0 + n[0], y0 + n[1]][3] == 0:
                t.px(x0 + n[0], y0 + n[1], outline)


# A chisel corner to corner: a wooden handle at the bottom left, a steel blade to a flat edge at the top right.
CHISEL = [("seg", 2.5, 13.5, 6.5, 9.5, 1.7), ("seg", 6.5, 9.5, 11.5, 4.5, 1.05), ("seg", 10.5, 3.0, 13.0, 5.5, 1.0)]
# A wrench: an open jaw at the top right, its handle to the bottom left.
WRENCH = [("seg", 3.0, 13.0, 9.0, 7.0, 1.25), ("disc", 11.0, 5.0, 3.6), ("cutseg", 11.6, 4.4, 15.0, 1.0, 1.25)]
# A bolt of lightning (8 x 8).
BOLT = [("seg", 5.5, 0.5, 2.5, 4.0, 0.75), ("seg", 2.5, 4.0, 5.5, 4.0, 0.75), ("seg", 5.5, 4.0, 2.5, 7.5, 0.75)]
STEEL = [hexc("#5a5a5a"), hexc("#a0a0a0"), hexc("#d0d0d0"), hexc("#f4f4f4")]
GOLD = [hexc("#a86a10"), hexc("#e8b020"), hexc("#fcd84a"), hexc("#fff2a0")]


POWER_ROWS = [
    "................",
    ".......##.......",
    "....#..##..#....",
    "...##..##..##...",
    "..##...##...##..",
    ".##....##....##.",
    ".##....##....##.",
    ".##..........##.",
    ".##..........##.",
    ".##..........##.",
    "..##........##..",
    "...###....###...",
    "....########....",
    "......####......",
    "................",
    "................",
]
WRENCH_ROWS = [
    "................",
    "..........##.#..",
    ".........###.##.",
    ".........##...##",
    ".........###.###",
    "........#######.",
    ".......######...",
    "......###.......",
    ".....###........",
    "....###.........",
    "...###..........",
    "..###...........",
    ".###............",
    ".##.............",
    "................",
    "................",
]


def rows(grid):
    return {(x, y) for y, r in enumerate(grid) for x, c in enumerate(r) if c == "#"}


def power_icon(t: Tex, x0: int, y0: int, ramp, outline) -> None:
    """The power sign: a ring broken at the top, a bar down through the gap."""
    icon(t, x0, y0, rows(POWER_ROWS), ramp, outline)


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


def raised(t: Tex, x: int, y: int, w: int, h: int, face, light, dark) -> None:
    t.rect(x, y, w, h, face)
    t.hline(x, y, w - 1, light)
    t.vline(x, y, h - 1, light)
    t.hline(x, y + h - 1, w, dark)
    t.vline(x + w - 1, y, h, dark)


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
    slot(t, gx - 1, gy - 1, cols * 16 + 2, rows * 18 + 2)
    t.rect(gx, gy, cols * 16, rows * 18, SLOT_DARK)
    slot(t, *SCROLL)
    t.rect(SCROLL[0] + 1, SCROLL[1] + 1, SCROLL[2] - 2, SCROLL[3] - 2, SLOT_DARK)
    chisel = mask(16, CHISEL)
    tx, ty, n = TOOLS
    for i in range(n):
        slot(t, tx + i * 18, ty)
        silhouette(t, tx + i * 18 + 1, ty + 1, chisel)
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
    for ax, ay in arrow_mask(ARROW[2], ARROW[3]):
        t.px(ARROW_FILL[0] + ax, ARROW_FILL[1] + ay, WHITE)
    # The grid's tiles: raised grey (as the window's buttons), lighter under the mouse, the chosen one pressed in with a
    # green edge.
    x0, y0 = TILES
    raised(t, x0, y0, 16, 18, hexc("#a8a8a8"), hexc("#dcdcdc"), SHADE)
    raised(t, x0 + 18, y0, 16, 18, hexc("#c4c4c4"), WHITE, SHADE)
    t.rect(x0 + 36, y0, 16, 18, hexc("#6e7e6e"))
    for e in range(18):
        t.px(x0 + 36, y0 + e, hexc("#3caa3c"))
        t.px(x0 + 51, y0 + e, hexc("#3caa3c"))
    for e in range(16):
        t.px(x0 + 36 + e, y0, hexc("#3caa3c"))
        t.px(x0 + 36 + e, y0 + 17, hexc("#3caa3c"))
    t.hline(x0 + 37, y0 + 1, 14, SLOT_DARK)
    t.vline(x0 + 37, y0 + 1, 16, SLOT_DARK)
    power_icon(t, POWER_ICON[0], POWER_ICON[1], [hexc("#2c8a2c"), hexc("#46c046"), hexc("#7ce07c"), hexc("#c8ffc8")], hexc("#103a10"))
    power_icon(t, POWER_ICON[0] + 18, POWER_ICON[1], [hexc("#8a1c1c"), hexc("#c83030"), hexc("#ee6050"), hexc("#ffc0b0")], hexc("#3a0808"))
    t.img.save(GUI / "chiseler.png")


# --- the config tab (side_config.png) ----------------------------------------------------------------------------------
TAB = (0, 0, 24, 26)
PANEL_AT = (0, 32, 112, 150)
WRENCH_ICON = (120, 0)              # 16 x 16
BOLT_ICON = (140, 0)                # 8 x 8 (10 x 10 with its outline, at 139, 0)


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
    wrench = rows(WRENCH_ROWS)
    icon(t, WRENCH_ICON[0], WRENCH_ICON[1], wrench, STEEL, hexc("#262626"))
    icon(t, BOLT_ICON[0], BOLT_ICON[1] + 1, mask(8, BOLT), GOLD, hexc("#4a2a00"))
    t.img.save(GUI / "side_config.png")


if __name__ == "__main__":
    GUI.mkdir(parents=True, exist_ok=True)
    window()
    side_config()
    print(f"wrote {GUI}")
