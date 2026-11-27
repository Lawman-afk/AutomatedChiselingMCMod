"""Options for the power switch's icon and the config tab's wrench, drawn where they sit (the switch on vanilla's button,
on and off; the wrench on the closed tab), numbered for the user to choose from:

    python tools/icon_options.py      -> tools/out/power_options.png, tools/out/wrench_options.png

A review tool only: the chosen design then goes into tools/gui.py.
"""
from __future__ import annotations

import math
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

import gui

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "tools/out"
MERGED = next((ROOT / "build/moddev/artifacts").glob("minecraft-patched-*-merged.jar"))
SCALE = 8


def vanilla(path: str) -> Image.Image:
    with zipfile.ZipFile(MERGED) as z, z.open("assets/minecraft/textures/" + path) as f:
        return Image.open(f).convert("RGBA").copy()


def button() -> Image.Image:
    """Vanilla's button at 18 x 18 (its nine-slice corners: the left and right 9 columns, the top and bottom 9 rows)."""
    b = vanilla("gui/sprites/widget/button.png")
    out = Image.new("RGBA", (18, 18))
    w, h = b.size
    out.paste(b.crop((0, 0, 9, 9)), (0, 0))
    out.paste(b.crop((w - 9, 0, w, 9)), (9, 0))
    out.paste(b.crop((0, h - 9, 9, h)), (0, 9))
    out.paste(b.crop((w - 9, h - 9, w, h)), (9, 9))
    return out


def canvas(n=16):
    return gui.Tex(n, n)


def hx(h, a=255):
    return gui.hexc(h, a)


def ring(cx, cy, r0, r1, gap=40, size=16):
    """Pixels of a ring from radius r0 to r1 round (cx, cy), broken at the top by `gap` degrees each side."""
    out = set()
    for y in range(size):
        for x in range(size):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            d = math.hypot(dx, dy)
            a = abs(math.degrees(math.atan2(dx, -dy)))
            if r0 <= d <= r1 and a > gap:
                out.add((x, y))
    return out


def bar(x0, x1, y0, y1):
    return {(x, y) for x in range(x0, x1 + 1) for y in range(y0, y1 + 1)}


def paint(t, pixels, colour, dx=0, dy=0):
    for x, y in pixels:
        t.px(x + dx, y + dy, colour)


def outline(t, pixels, colour, keep_clear=frozenset(), corners=False):
    dirs = [(1, 0), (-1, 0), (0, 1), (0, -1)] + ([(1, 1), (-1, -1), (1, -1), (-1, 1)] if corners else [])
    for x, y in pixels:
        for ddx, ddy in dirs:
            n = (x + ddx, y + ddy)
            if n not in pixels and n not in keep_clear and 0 <= n[0] < t.img.width and 0 <= n[1] < t.img.height and t.p[n][3] == 0:
                t.px(n[0], n[1], colour)


GREENS = (hx("#1a5a18"), hx("#3cae38"), hx("#62dc5a"), hx("#b8ffb0"))
REDS = (hx("#5e1410"), hx("#c23a2c"), hx("#ee5a48"), hx("#ffc0b0"))


# --- power options: each returns (on, off) 16 x 16 images ---------------------------------------------------------------
def p_outlined(on):
    t = canvas()
    c = GREENS if on else REDS
    shape = gui.power()
    gui.outlined(t, 1, 1, shape, c[2], c[1], c[0], gui.power_gap())
    return t.img


def p_flat(on):
    t = canvas()
    c = GREENS if on else REDS
    paint(t, ring(8, 8.5, 4.4, 6.4) | bar(7, 8, 1, 8), c[2])
    return t.img


def p_thin_ring_bold_bar(on):
    t = canvas()
    c = GREENS if on else REDS
    paint(t, ring(8, 8.5, 5.3, 6.3, 42) | bar(7, 8, 1, 8), c[2])
    return t.img


def p_bold(on):
    t = canvas()
    c = GREENS if on else REDS
    s = ring(8, 8.5, 3.8, 6.7, 44) | bar(7, 8, 0, 8)
    paint(t, s, c[2])
    paint(t, {p for p in s if p[1] >= 11}, c[1])
    return t.img


def p_shadowed(on):
    t = canvas()
    c = GREENS if on else REDS
    s = ring(7.5, 8, 4.3, 6.2) | bar(6, 7, 1, 7)
    paint(t, s, c[0], 1, 1)
    paint(t, s, c[2])
    return t.img


def p_lamp(on):
    """A round lamp, lit green or dark red, a white power sign on it."""
    t = canvas()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + 0.5 - 8, y + 0.5 - 8)
            if d <= 7.0:
                k = min(1, math.hypot(x + 0.5 - 6, y + 0.5 - 6) / 9)
                base = (60, 210, 70) if on else (150, 40, 34)
                col = tuple(int(v * (1.25 - 0.6 * k)) for v in base)
                t.px(x, y, (min(255, col[0]), min(255, col[1]), min(255, col[2]), 255))
            elif d <= 7.9:
                t.px(x, y, (20, 60, 20, 255) if on else (60, 14, 12, 255))
    paint(t, ring(8, 8.5, 3.4, 4.6, 38) | bar(7, 8, 3, 8), hx("#ffffff") if on else hx("#d8b0b0"))
    return t.img


def p_led(on):
    """A small round LED with a glint."""
    t = canvas()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + 0.5 - 8, y + 0.5 - 8)
            if d <= 4.5:
                k = math.hypot(x + 0.5 - 7, y + 0.5 - 7) / 5
                c = GREENS if on else REDS
                t.px(x, y, c[3] if k < 0.25 else c[2] if k < 0.6 else c[1])
            elif d <= 5.4:
                t.px(x, y, hx("#2a2a2a"))
    return t.img


def p_toggle(on):
    """A toggle switch: a pill with its knob right and green (on), left and grey (off)."""
    t = canvas()
    track = {(x, y) for y in range(5, 11) for x in range(2, 14) if not ((x in (2, 13)) and y in (5, 10))}
    paint(t, track, hx("#3cae38") if on else hx("#6a6a6a"))
    outline(t, track, hx("#1e1e1e"))
    kx = 10.5 if on else 5.5
    knob = {(x, y) for y in range(16) for x in range(16) if math.hypot(x + 0.5 - kx, y + 0.5 - 8) <= 3.3}
    paint(t, knob, hx("#f0f0f0"))
    paint(t, {p for p in knob if p[1] >= 9 or p[0] + 0.5 >= kx + 2}, hx("#b8b8b8"))
    outline(t, knob, hx("#1e1e1e"))
    return t.img


def p_io(on):
    """The IEC marks: a bold bar for on, a bold ring for off."""
    t = canvas()
    if on:
        s = bar(6, 9, 2, 13)
        paint(t, s, GREENS[2])
        outline(t, s, GREENS[0])
    else:
        s = ring(8, 8, 3.2, 5.8, 0)
        paint(t, s, REDS[2])
        outline(t, s, REDS[0])
    return t.img


def p_white(on):
    """The power sign in white (on) or grey (off), dark outlined: the button's state in its brightness."""
    t = canvas()
    s = ring(8, 8.5, 4.4, 6.4) | bar(7, 8, 1, 8)
    paint(t, s, hx("#ffffff") if on else hx("#8a8a8a"))
    outline(t, s, hx("#2a2a2a"), keep_clear=frozenset(p for p in bar(5, 10, 0, 6) if p not in s))
    return t.img


def p_tick_cross(on):
    t = canvas()
    if on:
        s = gui.coverage(16, 16, lambda x, y: gui.seg_dist(x, y, 3.2, 8.6, 6.6, 12.2) <= 1.3 or gui.seg_dist(x, y, 6.6, 12.2, 13.2, 3.6) <= 1.3)
        paint(t, s, GREENS[2])
        outline(t, s, GREENS[0])
    else:
        s = gui.coverage(16, 16, lambda x, y: gui.seg_dist(x, y, 4, 4, 12, 12) <= 1.3 or gui.seg_dist(x, y, 12, 4, 4, 12) <= 1.3)
        paint(t, s, REDS[2])
        outline(t, s, REDS[0])
    return t.img


def p_vanilla(name_on, name_off):
    def f(on):
        return vanilla(name_on if on else name_off)
    return f


POWER = [
    ("Ring, outlined (now)", p_outlined),
    ("Ring, flat", p_flat),
    ("Thin ring, bold bar", p_thin_ring_bold_bar),
    ("Bold ring", p_bold),
    ("Ring, drop shadow", p_shadowed),
    ("White sign on a lamp", p_lamp),
    ("Round LED", p_led),
    ("Toggle switch", p_toggle),
    ("I / O marks", p_io),
    ("White sign, grey off", p_white),
    ("Tick / cross", p_tick_cross),
    ("Redstone lamp (vanilla)", p_vanilla("block/redstone_lamp_on.png", "block/redstone_lamp.png")),
    ("Redstone torch (vanilla)", p_vanilla("block/redstone_torch.png", "block/redstone_torch_off.png")),
]


# --- wrench options: each returns a 16 x 16 image ---------------------------------------------------------------------
STEEL = gui.STEEL
IRON = [hx("#5a5a5a"), hx("#a8a8a8"), hx("#d8d8d8"), hx("#ffffff")]


def shade(t, shape, ramp, line=None):
    for x, y in shape:
        light = (x - 1, y) not in shape or (x, y - 1) not in shape
        dark = (x + 1, y) not in shape or (x, y + 1) not in shape
        t.px(x, y, ramp[2] if light and not dark else ramp[0] if dark and not light else ramp[1])


def wrench_shape(cx=10.6, cy=5.4, r=4.1, handle=(15, 17), x_range=(2, 8), jaw=(15, 17), jaw_from=11, hole=None):
    s, j = set(), set()
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5, y + 0.5
            in_jaw = jaw is not None and jaw[0] <= x + y <= jaw[1] and x >= jaw_from
            in_hole = hole is not None and math.hypot(px - cx, py - cy) <= hole
            if in_jaw or in_hole:
                j.add((x, y))
                continue
            if math.hypot(px - cx, py - cy) <= r or handle[0] <= x + y <= handle[1] and x_range[0] <= x <= x_range[1]:
                s.add((x, y))
    return s, frozenset(j)


def w_draw(shape, jaw, ramp=STEEL, line=hx("#3c3f44"), mirror=False):
    t = canvas()
    shade(t, shape, ramp)
    outline(t, shape, line, keep_clear=jaw, corners=True)
    return t.img.transpose(Image.FLIP_LEFT_RIGHT) if mirror else t.img


def w_now():
    return w_draw(*wrench_shape())


def w_slim():
    return w_draw(*wrench_shape(r=3.7, handle=(15, 16), x_range=(2, 8), jaw=(15, 16)))


def w_big_head():
    return w_draw(*wrench_shape(cx=10.4, cy=5.6, r=4.6, handle=(15, 17), x_range=(2, 7), jaw=(15, 17), jaw_from=11))


def w_ring_spanner():
    return w_draw(*wrench_shape(r=4.2, jaw=None, hole=1.7))


def w_double():
    s1, j1 = wrench_shape(cx=10.8, cy=5.2, r=3.6, handle=(15, 17), x_range=(4, 9), jaw=(15, 17), jaw_from=11)
    s2 = set()
    j2 = set()
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5, y + 0.5
            if 15 <= x + y <= 17 and x <= 4 and y >= 11:          # the second jaw, at the bottom left, open to its corner
                j2.add((x, y))
            elif math.hypot(px - 4.8, py - 11.2) <= 3.3:
                s2.add((x, y))
    shape = (s1 | s2) - j2
    return w_draw(shape, frozenset(j1 | j2))


def w_iron():
    return w_draw(*wrench_shape(), ramp=IRON, line=hx("#2c2c2c"))


def w_mirrored():
    return w_draw(*wrench_shape(), mirror=True)


def w_dark():
    return w_draw(*wrench_shape(), ramp=[hx("#3a3d42"), hx("#666a70"), hx("#9aa0a6"), hx("#c8ccd0")], line=hx("#1c1e22"))


def w_gold():
    return w_draw(*wrench_shape(), ramp=[hx("#9a6a10"), hx("#e0b030"), hx("#ffd860"), hx("#fff0b0")], line=hx("#5a3a00"))


def w_gear():
    """A cog: eight teeth round a ring, a hole in the middle."""
    t = canvas()
    s = set()
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - 8, y + 0.5 - 8
            d = math.hypot(dx, dy)
            a = math.atan2(dy, dx)
            tooth = (math.cos(a * 8) > 0.35) and d <= 7.0
            if 2.2 <= d <= 5.0 or tooth and d > 2.2:
                s.add((x, y))
    shade(t, s, STEEL)
    outline(t, s, hx("#3c3f44"))
    return t.img


def w_screwdriver():
    t = canvas()
    shaft = gui.coverage(16, 16, lambda x, y: gui.seg_dist(x, y, 7.5, 8.5, 13.5, 2.5) <= 0.8)
    grip = gui.coverage(16, 16, lambda x, y: gui.seg_dist(x, y, 2.5, 13.5, 6.5, 9.5) <= 1.7)
    shade(t, shaft, STEEL)
    shade(t, grip, [hx("#8a1c1c"), hx("#c83030"), hx("#f06050"), hx("#ffb0a0")])
    outline(t, shaft | grip, hx("#2a2a2a"))
    return t.img


def w_comparator():
    return vanilla("item/comparator.png")


WRENCH = [
    ("Open wrench (now)", w_now),
    ("Slim handle", w_slim),
    ("Big head", w_big_head),
    ("Ring spanner", w_ring_spanner),
    ("Double-ended", w_double),
    ("Iron colours", w_iron),
    ("Dark steel", w_dark),
    ("Gold", w_gold),
    ("Mirrored", w_mirrored),
    ("Gear", w_gear),
    ("Screwdriver", w_screwdriver),
]


def font(size):
    try:
        return ImageFont.load_default(size=size)
    except TypeError:
        return ImageFont.load_default()


def sheet(entries, cell, render, path, cols=4, title=""):
    cw, ch = cell
    pad, label_h = 16, 34
    rows = (len(entries) + cols - 1) // cols
    W = cols * (cw * SCALE + pad * 2)
    H = 50 + rows * (ch * SCALE + label_h + pad * 2)
    im = Image.new("RGBA", (W, H), (40, 40, 40, 255))
    d = ImageDraw.Draw(im)
    d.text((pad, 12), title, fill=(240, 240, 240), font=font(26))
    for i, (name, fn) in enumerate(entries):
        cx = (i % cols) * (cw * SCALE + pad * 2) + pad
        cy = 50 + (i // cols) * (ch * SCALE + label_h + pad * 2) + pad
        d.text((cx, cy), f"{i + 1}. {name}", fill=(240, 240, 240), font=font(22))
        tile = render(fn)
        im.alpha_composite(tile.resize((tile.width * SCALE, tile.height * SCALE), Image.NEAREST), (cx, cy + label_h))
    im.save(path)


def power_tile(fn):
    """The switch on its button, on (left) and off (right), with the window's grey round them."""
    tile = Image.new("RGBA", (40, 20), gui.PANEL)
    b = button()
    for k, on in enumerate((True, False)):
        tile.alpha_composite(b, (1 + k * 20, 1))
        icon = fn(on)
        tile.alpha_composite(icon, (2 + k * 20, 2))
    return tile


def wrench_tile(fn):
    """The wrench on the closed tab (as on the window's right edge)."""
    side = Image.open(gui.GUI / "side_config.png")
    tile = Image.new("RGBA", (28, 28), (60, 60, 60, 255))
    tile.alpha_composite(side.crop((0, 0, 24, 26)), (2, 1))
    tile.alpha_composite(fn(), (6, 6))
    return tile


if __name__ == "__main__":
    OUT.mkdir(exist_ok=True)
    sheet(POWER, (40, 20), power_tile, OUT / "power_options.png", cols=4, title="On/off switch: on (left), off (right)")
    sheet(WRENCH, (28, 28), wrench_tile, OUT / "wrench_options.png", cols=4, title="Config tab icon")
    print("wrote", OUT)


# --- the second batch: the power sign in white (on) and grey (off), as the user asked ("try the next batch with the white
# and gray options") ---------------------------------------------------------------------------------------------------
def sign(r0=4.4, r1=6.4, gap=40, bar_w=2, cx=8.0, cy=8.5, top=1, bottom=8, size=16):
    s = ring(cx, cy, r0, r1, gap, size)
    x0 = int(cx) - bar_w // 2
    s |= bar(x0, x0 + bar_w - 1, top, bottom)
    return s


def gap_round(s, cx=8.0, bar_w=2, top=0, bottom=7):
    """The pixels between the bar and the ring, kept clear of outlines and shadows."""
    x0 = int(cx) - bar_w // 2
    return frozenset(p for p in bar(x0 - 2, x0 + bar_w + 1, top, bottom) if p not in s)


def white(shape, on, *, shadow=None, line=None, off="#a0a0a0", bevel=None, hollow_off=False, keep=frozenset()):
    def f(is_on):
        t = canvas()
        if not is_on and hollow_off:
            outline(t, shape, hx(off), keep_clear=keep)
            return t.img
        fill = hx("#ffffff") if is_on else hx(off)
        if shadow:
            paint(t, {p for p in shape}, hx(shadow), 1, 1)
        paint(t, shape, fill)
        if bevel and is_on:
            paint(t, {p for p in shape if (p[0] + 1, p[1]) not in shape or (p[0], p[1] + 1) not in shape}, hx(bevel))
        if line:
            outline(t, shape, hx(line), keep_clear=keep)
        return t.img
    return f


S = sign()
S_GAP = gap_round(S)
WHITE_POWER = [
    ("White, vanilla text shadow", white(S, True, shadow="#3f3f3f")),
    ("White, no shadow", white(S, True)),
    ("White, dark outline", white(S, True, line="#2a2a2a", keep=S_GAP)),
    ("White, grey bevel + outline", white(S, True, line="#2a2a2a", bevel="#c8c8c8", keep=S_GAP)),
    ("Thin ring, bold bar, shadow", white(sign(5.3, 6.3, 42), True, shadow="#3f3f3f")),
    ("All 1 px, shadow", white(sign(5.4, 6.4, 42, bar_w=1), True, shadow="#3f3f3f")),
    ("Bold ring, shadow", white(sign(3.9, 6.6, 44, top=0), True, shadow="#3f3f3f")),
    ("Small sign, shadow", white(sign(3.2, 4.8, 40, cx=8, cy=8.5, top=3, bottom=8), True, shadow="#3f3f3f")),
    ("Wide gap, shadow", white(sign(4.4, 6.4, 55), True, shadow="#3f3f3f")),
    ("Narrow gap, shadow", white(sign(4.4, 6.4, 30), True, shadow="#3f3f3f")),
    ("Off dark grey", white(S, True, shadow="#3f3f3f", off="#555555")),
    ("Off hollow outline", white(S, True, shadow="#3f3f3f", off="#a0a0a0", hollow_off=True, keep=S_GAP)),
]

if __name__ == "__main__":
    sheet(WHITE_POWER, (40, 20), power_tile, OUT / "power_options_2.png", cols=4, title="On/off switch, white and grey: on (left), off (right)")
    print("wrote the second batch")
