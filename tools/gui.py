"""The Chiseling Machine's GUI textures, in Minecraft's own style (the light grey of its containers, bevelled slots,
the stonecutter's tiles, the creative tab's scroll bar):

    textures/gui/chiseler.png     the window (176 x 222 at 0,0) and its sprites (x >= 180)
    textures/gui/side_config.png  the config tab: collapsed, open, and its widgets

Every position here is mirrored in the Java screen (ChiselingMachineScreen, SideConfigTab): change both together.

    python tools/gui.py
"""
from __future__ import annotations

from pathlib import Path

from PIL import Image

GUI = Path(__file__).resolve().parents[1] / "src/main/resources/assets/automatedchiseling/textures/gui"


def hexc(h: str, a: int = 255) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


# Minecraft's container colours.
BLACK = hexc("#000000")
PANEL = hexc("#c6c6c6")
WHITE = hexc("#ffffff")
SHADE = hexc("#555555")
SLOT = hexc("#8b8b8b")
SLOT_DARK = hexc("#373737")
BUTTON = hexc("#a8a8a8")
BUTTON_HI = hexc("#d8d8d8")
# The energy bar: FE's usual red, brighter toward the top.
ENERGY = [hexc(h) for h in ("#5a0c0c", "#8a1414", "#b81e1e", "#d83030", "#f04a4a", "#ff7a6a")]
REDSTONE = [hexc(h) for h in ("#5c0b0b", "#8a1212", "#b81c1c", "#e02c2c", "#ff5a4a", "#ff9a8a")]
GREEN = [hexc(h) for h in ("#1c4a1c", "#2c7a2c", "#3caa3c", "#5cd65c", "#9af09a")]
CHOSEN = hexc("#3caa3c")

W, H = 176, 222
# The window's layout (mirrored in ChiselingMachineScreen and ChiselingMachineMenu).
ENERGY_BAR = (8, 18, 12, 88)        # frame; the fill is 10 x 86 inside it
INPUT = (26, 18)
ARROW = (46, 19, 22, 15)
OUTPUTS = [(72, 18), (90, 18)]
LAMP = (134, 23, 8, 8)
POWER = (150, 18, 18, 18)
SEARCH = (26, 40, 128, 12)
GRID = (26, 54, 7, 3)               # x, y, columns, rows of 18 px tiles
SCROLL = (156, 54, 12, 54)
TOOLS = (7, 113, 9)                 # first slot's frame x, y, and how many
INVENTORY = (7, 139)                # first slot's frame
# Sprites in chiseler.png.
ENERGY_FILL = (180, 0)              # 10 x 86
ARROW_FILL = (196, 0)               # 22 x 15
THUMB = (196, 20)                   # 12 x 15; the disabled one at +14
TILE = (180, 90)                    # 18 x 18 each: plain, hovered, chosen
POWER_ICON = (180, 112)             # 16 x 16 each: on, off
LAMP_SPRITE = (216, 112)            # 8 x 8 each: off (unlit)


class Tex:
    def __init__(self, w: int, h: int) -> None:
        self.img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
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
    t.px(x + 1, y + 1, BLACK)
    t.px(x + w - 2, y + 1, BLACK)
    t.px(x + 1, y + h - 2, BLACK)
    t.px(x + w - 2, y + h - 2, BLACK)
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


def tool_slot(t: Tex, x: int, y: int) -> None:
    """A tool slot: a slot with a faint chisel in it, so players know what goes there."""
    slot(t, x, y)
    ghost = hexc("#7b7b7b")
    for i in range(7):
        t.px(x + 5 + i, y + 12 - i, ghost)
        t.px(x + 6 + i, y + 12 - i, ghost)
    t.rect(x + 4, y + 12, 3, 2, ghost)


def raised(t: Tex, x: int, y: int, w: int, h: int, face=BUTTON, light=BUTTON_HI, dark=SHADE) -> None:
    t.rect(x, y, w, h, face)
    t.hline(x, y, w - 1, light)
    t.vline(x, y, h - 1, light)
    t.hline(x, y + h - 1, w, dark)
    t.vline(x + w - 1, y, h, dark)


def arrow_mask(w: int, h: int) -> list[tuple[int, int]]:
    """The furnace's arrow: a shaft, then a head."""
    pts, mid = [], h // 2
    for x in range(w):
        if x < w - 8:
            pts += [(x, y) for y in range(mid - 2, mid + 3)]
        else:
            half = (w - x) - 1
            pts += [(x, y) for y in range(mid - half, mid + half + 1)]
    return pts


def power_icon(t: Tex, x: int, y: int, ramp) -> None:
    """The power symbol (a broken ring with a bar through its gap)."""
    import math
    for a in range(0, 360, 4):
        if 300 < a or a < 60:
            continue
        r = math.radians(a)
        for rr in (5.0, 5.8):
            px, py = x + 8 + rr * math.sin(r), y + 8.5 - rr * math.cos(r)
            t.px(int(round(px)), int(round(py)), ramp[2])
    t.rect(x + 7, y + 2, 2, 7, ramp[3])
    t.px(x + 7, y + 2, ramp[4])


def window() -> None:
    t = Tex(256, 256)
    panel(t, 0, 0, W, H)
    ex, ey, ew, eh = ENERGY_BAR
    slot(t, ex, ey, ew, eh)
    t.rect(ex + 1, ey + 1, ew - 2, eh - 2, SLOT_DARK)
    slot(t, *INPUT)
    for ax, ay in arrow_mask(ARROW[2], ARROW[3]):
        t.px(ARROW[0] + ax, ARROW[1] + ay, SLOT)
    for x, y in OUTPUTS:
        slot(t, x, y)
    slot(t, LAMP[0] - 1, LAMP[1] - 1, LAMP[2] + 2, LAMP[3] + 2)
    # The search box: black inside a grey edge, as the recipe book's.
    sx, sy, sw, sh = SEARCH
    t.rect(sx, sy, sw, sh, SHADE)
    t.rect(sx + 1, sy + 1, sw - 2, sh - 2, BLACK)
    # The grid's well, and the scroll bar's track.
    gx, gy, cols, rows = GRID
    slot(t, gx - 1, gy - 1, cols * 18 + 2, rows * 18 + 2)
    t.rect(gx, gy, cols * 18, rows * 18, SLOT_DARK)
    slot(t, *SCROLL)
    t.rect(SCROLL[0] + 1, SCROLL[1] + 1, SCROLL[2] - 2, SCROLL[3] - 2, SLOT_DARK)
    tx, ty, n = TOOLS
    for i in range(n):
        tool_slot(t, tx + i * 18, ty)
    ix, iy = INVENTORY
    for r in range(3):
        for c in range(9):
            slot(t, ix + c * 18, iy + r * 18)
    for c in range(9):
        slot(t, ix + c * 18, iy + 58)
    # Sprites.
    fx, fy = ENERGY_FILL
    for yy in range(eh - 2):
        k = 1 - yy / (eh - 3)
        c = ENERGY[min(5, 1 + round(k * 4))]
        t.hline(fx, fy + yy, ew - 2, c)
        t.px(fx, fy + yy, ENERGY[0])
    for ax, ay in arrow_mask(ARROW[2], ARROW[3]):
        t.px(ARROW_FILL[0] + ax, ARROW_FILL[1] + ay, WHITE)
    for i, (face, light, dark) in enumerate(((hexc("#c6c6c6"), WHITE, SHADE), (hexc("#a8c8ff"), hexc("#e0ecff"), hexc("#3a5a8a")))):
        x = THUMB[0] + i * 14
        raised(t, x, THUMB[1], 12, 15, face if i == 0 else hexc("#9a9a9a"), light if i == 0 else BUTTON, dark)
    # The grid's tiles: plain (raised, as the stonecutter's), hovered (lighter), chosen (pressed, a green edge).
    x0, y0 = TILE
    raised(t, x0, y0, 18, 18)
    raised(t, x0 + 20, y0, 18, 18, hexc("#c8c8c8"), WHITE, SHADE)
    t.rect(x0 + 40, y0, 18, 18, hexc("#7a8a7a"))
    for e in range(18):
        for c in ((e, 0), (e, 17), (0, e), (17, e)):
            t.px(x0 + 40 + c[0], y0 + c[1], CHOSEN)
    t.hline(x0 + 41, y0 + 1, 16, SLOT_DARK)
    t.vline(x0 + 41, y0 + 1, 16, SLOT_DARK)
    # The power switch's icons (on: green, off: red), the unlit lamp.
    power_icon(t, POWER_ICON[0], POWER_ICON[1], [None, None, GREEN[3], GREEN[4], GREEN[4]])
    power_icon(t, POWER_ICON[0] + 18, POWER_ICON[1], [None, None, REDSTONE[3], REDSTONE[4], REDSTONE[5]])
    t.rect(LAMP_SPRITE[0], LAMP_SPRITE[1], 8, 8, hexc("#4a4a4a"))
    t.img.save(GUI / "chiseler.png")


# --- the config tab (side_config.png) ----------------------------------------------------------------------------------
TAB = (0, 0, 24, 26)
PANEL_AT = (0, 32, 112, 150)
FACE_FRAME = (120, 0)               # 18 x 18
FACE_ICON = (140, 0)                # 16 x 16; the front at +20
CHANNEL_ON = (120, 24)              # 40 x 12; off at +16
CHECK = (120, 56)                   # 10 x 10 off; on at +12
ICON_ITEMS = (164, 24)              # 8 x 8; energy at +10
RS_BUTTON = (120, 70)               # 20 x 20 off; on (pressed) at +22
RS_ICONS = (164, 70)                # 16 x 16: ignore, with a signal, without


def wrench(t: Tex, x: int, y: int) -> None:
    grey = hexc("#4a4a4a")
    for i in range(9):
        t.px(x + 3 + i, y + 12 - i, grey)
        t.px(x + 4 + i, y + 12 - i, grey)
    for (dx, dy) in ((11, 2), (12, 2), (13, 3), (13, 4), (10, 3), (12, 5), (11, 4)):
        t.px(x + dx, y + dy, grey)
    t.rect(x + 2, y + 12, 3, 3, grey)


def redstone_icons(t: Tex) -> None:
    x0, y0 = RS_ICONS
    # Ignore: a dust blob, crossed out.
    for (dx, dy) in [(6, 6), (7, 6), (8, 6), (5, 7), (6, 7), (7, 7), (8, 7), (9, 7), (6, 8), (7, 8), (8, 8), (9, 8), (7, 9), (8, 9),
                     (3, 9), (4, 9), (11, 5), (12, 6), (4, 4), (10, 10), (11, 10)]:
        t.px(x0 + dx, y0 + dy, REDSTONE[3])
    for i in range(12):
        t.px(x0 + 2 + i, y0 + 13 - i, hexc("#3a3a3a"))
    for k, lit in ((1, True), (2, False)):
        x = x0 + k * 16
        t.rect(x + 7, y0 + 6, 2, 8, hexc("#6b4a2a"))
        t.vline(x + 7, y0 + 6, 8, hexc("#8a643a"))
        t.rect(x + 6, y0 + 3, 4, 3, REDSTONE[4] if lit else REDSTONE[1])
        if lit:
            t.px(x + 7, y0 + 2, REDSTONE[5])
            t.px(x + 4, y0 + 4, REDSTONE[3])
            t.px(x + 11, y0 + 4, REDSTONE[3])


def side_config() -> None:
    t = Tex(256, 256)
    # The collapsed tab: a panel's right part, open on its left where it meets the window.
    tx, ty, tw, th = TAB
    panel(t, tx, ty, tw, th)
    t.rect(tx, ty + 2, 3, th - 4, PANEL)
    wrench(t, tx + 4, ty + 5)
    px, py, pw, ph = PANEL_AT
    panel(t, px, py, pw, ph)
    t.rect(px, py + 2, 3, ph - 4, PANEL)
    wrench(t, px + 3, py + 3)
    t.hline(px + 6, py + 104, pw - 12, SHADE)
    t.hline(px + 6, py + 105, pw - 12, WHITE)
    # Face frame and icons (a block's face; the front with a window).
    slot(t, *FACE_FRAME)
    ix, iy = FACE_ICON
    t.rect(ix, iy, 16, 16, hexc("#9a9a9a"))
    t.rect(ix + 20, iy, 16, 16, hexc("#9a9a9a"))
    t.rect(ix + 24, iy + 4, 8, 8, hexc("#5a7aa0"))
    raised(t, CHANNEL_ON[0], CHANNEL_ON[1], 40, 12, hexc("#d8d8d8"), WHITE, SHADE)
    raised(t, CHANNEL_ON[0], CHANNEL_ON[1] + 16, 40, 12)
    cx, cy = CHECK
    slot(t, cx, cy, 10, 10)
    slot(t, cx + 12, cy, 10, 10)
    for (dx, dy) in ((2, 5), (3, 6), (4, 7), (5, 6), (6, 5), (7, 4), (7, 3)):
        t.px(cx + 12 + dx, cy + dy, BLACK)
    # Items (a little chest) and energy (a bolt) icons.
    ax, ay = ICON_ITEMS
    t.rect(ax, ay + 2, 8, 6, hexc("#9a6a2a"))
    t.hline(ax, ay + 4, 8, hexc("#5a3a10"))
    t.px(ax + 3, ay + 4, hexc("#d8d8d8"))
    for (dx, dy) in ((5, 0), (4, 1), (3, 2), (2, 3), (3, 3), (4, 3), (5, 3), (4, 4), (3, 5), (2, 6), (1, 7)):
        t.px(ax + 10 + dx, ay + dy, hexc("#e8b020"))
    rx, ry = RS_BUTTON
    raised(t, rx, ry, 20, 20)
    t.rect(rx + 22, ry, 20, 20, hexc("#8a8a8a"))
    t.hline(rx + 22, ry, 20, SHADE)
    t.vline(rx + 22, ry, 20, SHADE)
    t.hline(rx + 23, ry + 19, 19, WHITE)
    t.vline(rx + 41, ry + 1, 19, WHITE)
    redstone_icons(t)
    t.img.save(GUI / "side_config.png")


if __name__ == "__main__":
    GUI.mkdir(parents=True, exist_ok=True)
    window()
    side_config()
    print(f"wrote {GUI}")
