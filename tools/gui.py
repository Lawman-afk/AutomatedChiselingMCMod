"""The Chiseling Machine's GUI texture (textures/gui/chiseler.png), in the style of Ground Burst's machine screens:
riveted gunmetal panels, recessed slots, a gauge behind dark glass; this mod's accent is a cool stone blue.

The window is 176 x 222 at (0,0); sprites sit right of it (x >= 180). Every position here is mirrored in
dev.automatedchiseling.client.ChiselerLayout (Java): change both together.

    python tools/gui.py
"""
from __future__ import annotations

from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/automatedchiseling/textures/gui/chiseler.png"


def hexc(h: str, a: int = 255) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


# Ramps, dark to light: outline, deep, shadow, base, light, highlight, shine.
PANEL = [hexc(h) for h in ("#14171b", "#23272c", "#33383e", "#4a5058", "#5f666e", "#777e86", "#9aa0a8")]
GLASS = [hexc(h) for h in ("#05080a", "#0a1013", "#10181c", "#162126", "#1e2c33", "#2a3c44", "#3c525c")]
# The accent: stone blue (energy bar, progress arrow, the chosen variant's frame).
ACCENT = [hexc(h) for h in ("#0d2236", "#173a5a", "#22547e", "#2f6fa2", "#4a8cc0", "#74abd6", "#a9cdea")]
REDSTONE = [hexc(h) for h in ("#3a0606", "#5c0b0b", "#8a1212", "#b81c1c", "#e02c2c", "#ff5a4a", "#ff9a8a")]
OUTLINE, DEEP, SHADOW, BASE, LIGHT, HIGHLIGHT, SHINE = range(7)

W, H = 176, 222
# Layout (mirrored in ChiselerLayout.java).
TITLE = (8, 6)
STATUS = (160, 6, 8, 8)
ENERGY = (8, 18, 14, 88)            # frame; the fill is 12 x 86 inside it
INPUT = (28, 18)
PROGRESS = (48, 19, 22, 16)
OUTPUTS = [(72, 18), (90, 18)]
TARGET = (114, 18)                  # the choice for the current input, shown as a picture
REDSTONE_BUTTON = (151, 18, 18, 18)
SEARCH = (28, 40, 128, 12)
GRID = (28, 54, 7, 3)               # x, y, columns, rows of 18 px cells
SCROLL = (158, 54, 10, 54)
TOOLS = (8, 114, 9)                 # x, y, count
SEAM_Y = 136
INVENTORY = (8, 140)
# Sprites.
ENERGY_FILL = (180, 0)              # 12 x 86
PROGRESS_FILL = (196, 0)            # 22 x 16
THUMB = (196, 20)                   # 8 x 15; the disabled one beside it at +10
CHOSEN_FRAME = (196, 40)            # 18 x 18
HOVER_FRAME = (216, 40)             # 18 x 18
REDSTONE_ICONS = (180, 90)          # 3 x 16 x 16


class Tex:
    def __init__(self, w: int, h: int) -> None:
        self.img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        self.p = self.img.load()

    def px(self, x: int, y: int, c) -> None:
        self.p[x, y] = c

    def rect(self, x: int, y: int, w: int, h: int, c) -> None:
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.p[xx, yy] = c

    def hline(self, x: int, y: int, w: int, c) -> None:
        self.rect(x, y, w, 1, c)

    def vline(self, x: int, y: int, h: int, c) -> None:
        self.rect(x, y, 1, h, c)

    def outline(self, x: int, y: int, w: int, h: int, c) -> None:
        self.hline(x, y, w, c)
        self.hline(x, y + h - 1, w, c)
        self.vline(x, y, h, c)
        self.vline(x + w - 1, y, h, c)


def rivet(t: Tex, x: int, y: int) -> None:
    t.px(x, y, PANEL[HIGHLIGHT])
    t.px(x + 1, y, PANEL[LIGHT])
    t.px(x, y + 1, PANEL[LIGHT])
    t.px(x + 1, y + 1, PANEL[OUTLINE])


def window(t: Tex) -> None:
    t.rect(0, 0, W, H, PANEL[BASE])
    t.outline(0, 0, W, H, PANEL[OUTLINE])
    t.hline(1, 1, W - 2, PANEL[HIGHLIGHT])
    t.vline(1, 1, H - 2, PANEL[LIGHT])
    t.hline(1, H - 2, W - 2, PANEL[DEEP])
    t.vline(W - 2, 1, H - 2, PANEL[DEEP])
    t.rect(3, 3, W - 6, 13, PANEL[SHADOW])         # header strip
    t.hline(3, 16, W - 6, PANEL[LIGHT])
    # The seam over the player's inventory, and its darker section.
    t.hline(3, SEAM_Y, W - 6, PANEL[OUTLINE])
    t.hline(3, SEAM_Y + 1, W - 6, PANEL[LIGHT])
    t.rect(3, SEAM_Y + 2, W - 6, H - SEAM_Y - 5, PANEL[SHADOW + 0])
    t.rect(3, SEAM_Y + 2, W - 6, H - SEAM_Y - 5, PANEL[BASE - 0])
    t.hline(3, SEAM_Y + 2, W - 6, PANEL[SHADOW])
    for x, y in ((4, 18), (W - 6, 18), (4, H - 6), (W - 6, H - 6), (4, SEAM_Y - 4), (W - 6, SEAM_Y - 4)):
        rivet(t, x, y)


def slot(t: Tex, x: int, y: int) -> None:
    """A recessed 18 x 18 slot (the item sits at x+1, y+1)."""
    t.rect(x, y, 18, 18, PANEL[DEEP])
    t.hline(x, y, 18, PANEL[OUTLINE])
    t.vline(x, y, 18, PANEL[OUTLINE])
    t.hline(x + 1, y + 17, 17, PANEL[LIGHT])
    t.vline(x + 17, y + 1, 17, PANEL[LIGHT])
    t.rect(x + 1, y + 1, 16, 16, PANEL[DEEP])


def tool_slot(t: Tex, x: int, y: int) -> None:
    """A tool slot: a slot with a faint chisel drawn in it, so players know what goes there."""
    slot(t, x, y)
    ghost = PANEL[SHADOW]
    for i in range(7):                              # the blade, corner to corner
        t.px(x + 5 + i, y + 12 - i, ghost)
        t.px(x + 6 + i, y + 12 - i, ghost)
    t.rect(x + 4, y + 12, 3, 2, ghost)               # the handle's end
    t.px(x + 13, y + 4, ghost)


def gauge(t: Tex, x: int, y: int, w: int, h: int) -> None:
    t.rect(x - 1, y - 1, w + 2, h + 2, PANEL[OUTLINE])
    t.rect(x, y, w, h, GLASS[BASE])
    for yy in range(y + h - 1, y, -6):
        t.px(x, yy, GLASS[HIGHLIGHT])
        t.px(x + w - 1, yy, GLASS[HIGHLIGHT])
    t.hline(x, y, w, GLASS[SHINE])
    t.hline(x - 1, y + h + 1, w + 2, PANEL[LIGHT])


def field(t: Tex, x: int, y: int, w: int, h: int) -> None:
    """The search box's well (the text box draws its own text)."""
    t.rect(x, y, w, h, GLASS[DEEP])
    t.outline(x, y, w, h, PANEL[OUTLINE])
    t.hline(x + 1, y + h - 1, w - 1, PANEL[LIGHT])


def grid(t: Tex) -> None:
    gx, gy, cols, rows = GRID
    t.rect(gx - 1, gy - 1, cols * 18 + 2, rows * 18 + 2, PANEL[OUTLINE])
    for r in range(rows):
        for c in range(cols):
            x, y = gx + c * 18, gy + r * 18
            t.rect(x, y, 18, 18, GLASS[DEEP] if (r + c) % 2 == 0 else GLASS[BASE])
    sx, sy, sw, sh = SCROLL
    t.rect(sx, sy, sw, sh, PANEL[DEEP])
    t.outline(sx, sy, sw, sh, PANEL[OUTLINE])
    t.hline(sx + 1, sy + sh - 1, sw - 1, PANEL[LIGHT])


def arrow_mask(w: int, h: int) -> list[tuple[int, int]]:
    pts, mid = [], h // 2
    for x in range(w):
        if x < w - 8:
            pts += [(x, y) for y in range(mid - 2, mid + 3)]
        else:
            half = (w - x) - 1
            pts += [(x, y) for y in range(mid - half, mid + half + 1)]
    return pts


def progress_track(t: Tex) -> None:
    x, y, w, h = PROGRESS
    mask = arrow_mask(w, h)
    for ax, ay in mask:
        t.px(x + ax, y + ay, PANEL[DEEP])
    for ax, ay in mask:
        if (ax, ay - 1) not in mask:
            t.px(x + ax, y + ay, PANEL[OUTLINE])


def progress_fill(t: Tex) -> None:
    x0, y0 = PROGRESS_FILL
    w, h = PROGRESS[2], PROGRESS[3]
    mask = arrow_mask(w, h)
    for ax, ay in mask:
        t.px(x0 + ax, y0 + ay, ACCENT[LIGHT] if ((ax + ay) // 3) % 2 == 0 else ACCENT[BASE])
    for ax, ay in mask:
        if (ax, ay - 1) not in mask:
            t.px(x0 + ax, y0 + ay, ACCENT[SHINE])


def energy_fill(t: Tex) -> None:
    """Segmented bars (2 px on, 1 off), brighter toward the top."""
    x0, y0 = ENERGY_FILL
    n = ENERGY[3] - 2
    for yy in range(n):
        if yy % 3 == 2:
            continue
        k = 1 - yy / (n - 1)
        c = ACCENT[3 + round(k * 3)]
        t.hline(x0, y0 + yy, 12, c)
        t.px(x0, y0 + yy, ACCENT[SHADOW])
        t.px(x0 + 11, y0 + yy, ACCENT[SHADOW])


def lamp_bezel(t: Tex) -> None:
    x, y, w, h = STATUS
    t.outline(x - 2, y - 2, w + 4, h + 4, PANEL[OUTLINE])
    t.rect(x - 1, y - 1, w + 2, h + 2, PANEL[HIGHLIGHT])
    t.rect(x, y, w, h, GLASS[BASE])


def button(t: Tex, x: int, y: int, w: int, h: int) -> None:
    t.rect(x, y, w, h, PANEL[LIGHT])
    t.hline(x, y, w, PANEL[SHINE])
    t.vline(x, y, h, PANEL[HIGHLIGHT])
    t.hline(x, y + h - 1, w, PANEL[SHADOW])
    t.vline(x + w - 1, y, h, PANEL[SHADOW])
    t.outline(x, y, w, h, PANEL[OUTLINE])


def thumb(t: Tex, x: int, y: int, ramp) -> None:
    t.rect(x, y, 8, 15, ramp[BASE])
    t.hline(x, y, 8, ramp[SHINE])
    t.vline(x, y, 15, ramp[HIGHLIGHT])
    t.hline(x, y + 14, 8, ramp[DEEP])
    t.vline(x + 7, y, 15, ramp[DEEP])
    for yy in (5, 7, 9):
        t.hline(x + 2, y + yy, 4, ramp[SHADOW])


def frame(t: Tex, x: int, y: int, c, inner) -> None:
    t.outline(x, y, 18, 18, c)
    t.outline(x + 1, y + 1, 16, 16, inner)


def redstone_icons(t: Tex) -> None:
    """Ignore (dust, crossed out), run with a signal (a lit torch), run without (an unlit torch)."""
    x0, y0 = REDSTONE_ICONS
    # Ignore: a dust blob with a grey slash.
    for (dx, dy) in [(6, 6), (7, 6), (8, 6), (5, 7), (6, 7), (7, 7), (8, 7), (9, 7), (6, 8), (7, 8), (8, 8), (9, 8), (7, 9), (8, 9),
                     (3, 9), (4, 9), (11, 5), (12, 6), (4, 4), (10, 10), (11, 10)]:
        t.px(x0 + dx, y0 + dy, REDSTONE[LIGHT])
    for i in range(12):
        t.px(x0 + 2 + i, y0 + 13 - i, PANEL[SHINE])
    for k, lit in ((1, True), (2, False)):
        x = x0 + k * 16
        t.rect(x + 7, y0 + 6, 2, 8, hexc("#6b4a2a"))
        t.vline(x + 7, y0 + 6, 8, hexc("#8a643a"))
        head = REDSTONE[HIGHLIGHT] if lit else REDSTONE[SHADOW]
        t.rect(x + 6, y0 + 3, 4, 3, head)
        if lit:
            t.px(x + 7, y0 + 2, REDSTONE[SHINE])
            t.px(x + 4, y0 + 4, REDSTONE[LIGHT])
            t.px(x + 11, y0 + 4, REDSTONE[LIGHT])


def build() -> None:
    t = Tex(256, 256)
    window(t)
    gauge(t, ENERGY[0] + 1, ENERGY[1] + 1, ENERGY[2] - 2, ENERGY[3] - 2)
    slot(t, *INPUT)
    progress_track(t)
    for x, y in OUTPUTS:
        slot(t, x, y)
    slot(t, *TARGET)
    lamp_bezel(t)
    button(t, *REDSTONE_BUTTON)
    field(t, *SEARCH)
    grid(t)
    tx, ty, n = TOOLS
    for i in range(n):
        tool_slot(t, tx + i * 18, ty)
    ix, iy = INVENTORY
    for r in range(3):
        for c in range(9):
            slot(t, ix - 1 + c * 18, iy - 1 + r * 18)
    for c in range(9):
        slot(t, ix - 1 + c * 18, iy + 57)
    energy_fill(t)
    progress_fill(t)
    thumb(t, THUMB[0], THUMB[1], ACCENT)
    thumb(t, THUMB[0] + 10, THUMB[1], PANEL)
    frame(t, CHOSEN_FRAME[0], CHOSEN_FRAME[1], ACCENT[SHINE], ACCENT[LIGHT])
    frame(t, HOVER_FRAME[0], HOVER_FRAME[1], PANEL[SHINE], (255, 255, 255, 60))
    redstone_icons(t)
    OUT.parent.mkdir(parents=True, exist_ok=True)
    t.img.save(OUT)
    print(f"wrote {OUT}")


if __name__ == "__main__":
    build()
