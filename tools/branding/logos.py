"""Automated Chiseling's logo, made as Culprit's and Particle Muter's were: the clean look of utility mods (flat shapes
with smooth edges, few colours, no outlines), a white symbol on the dark slate ground with a soft shadow under it, and
the user's stripe, the dashed tape across the bottom-right corner, in the mod's own colours (style.GLOW: the sparks'
cream, then the lit window's blues).

Examples (the first round):
- cube:      a white chisel striking the top of a block, the block's three faces in the colours, a spark where it hits;
- cube line: the same, the block drawn as lines in the colours (as Culprit's chosen box);
- carved:    the block white, its top carved with an inset in the colours, the chisel in the colours;
- gear:      a white gear (the machine), the chisel across it in the colours;
- cycle:     two white arrows going round (made automatically), the chisel in the colours;
- window:    the machine's front: a white frame, a dark window, the chisel striking a block inside, lit;
- variants:  four block tiles in the colours, each carved its own way, a white chisel across them;
- spark:     the white chisel alone, sparks in the colours at its tip.

Usage: <Ground Burst's tools/.venv>\\Scripts\\python.exe tools\\branding\\logos.py [--choose <name>]
Writes the examples to build/branding/logos and a sheet at 400, 128 and 48 px (build/branding/logos_sheet.png);
--choose also writes docs/branding/logo.png, docs/branding/icon.png and the jar's pictures.
"""
import argparse
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFont

import style as S

N = 1024
SS = 4
M = N * SS

WHITE = S.WHITE
LENS = (28, 32, 44)
TAPE_AT = 0.77
LOGO = S.ROOT / "docs" / "branding" / "logo.png"
ICON = S.ROOT / "docs" / "branding" / "icon.png"
JAR_LOGO = S.ROOT / "src" / "main" / "resources" / "automatedchiseling_logo.png"
JAR_ICON = S.ROOT / "src" / "main" / "resources" / "automatedchiseling_icon.png"


def px(v):
    return v * M


def blank():
    return Image.new("L", (M, M), 0)


def clear():
    return Image.new("RGBA", (M, M), (0, 0, 0, 0))


def solid(colour, mask):
    layer = Image.new("RGBA", (M, M), colour + (255,))
    layer.putalpha(mask)
    return layer


def cut(layer, mask):
    layer.putalpha(ImageChops.subtract(layer.getchannel("A"), mask))
    return layer


def poly_mask(pts):
    m = blank()
    ImageDraw.Draw(m).polygon([(px(x), px(y)) for x, y in pts], fill=255)
    return m


def union(*masks):
    out = blank()
    for m in masks:
        out = ImageChops.lighter(out, m)
    return out


def grow(mask, r):
    """The mask spread outward by r (a fraction of the logo), round: for the gaps cut round a shape."""
    from PIL import ImageFilter
    small = mask.resize((N, N), Image.BILINEAR)
    k = max(1.0, r * N * 0.55)
    g = small.filter(ImageFilter.GaussianBlur(k)).point(lambda v: 0 if v < 6 else (255 if v > 30 else (v - 6) * 255 // 24))
    return g.resize((M, M), Image.BICUBIC)


def gradient(mask, p0, p1, t0=0.0, t1=1.0):
    """The scale laid along p0 -> p1 (t0 at p0, t1 at p1), kept inside the mask."""
    xs, ys = np.meshgrid((np.arange(N) + 0.5) / N, (np.arange(N) + 0.5) / N)
    dx, dy = p1[0] - p0[0], p1[1] - p0[1]
    f = ((xs - p0[0]) * dx + (ys - p0[1]) * dy) / (dx * dx + dy * dy)
    t = t0 + (t1 - t0) * np.clip(f, 0, 1)
    img = Image.fromarray(np.uint8(S.glow_array(t) + 0.5), "RGB").resize((M, M), Image.BICUBIC).convert("RGBA")
    img.putalpha(mask)
    return img


def rrect_pts(x0, x1, w, r, steps=24):
    """A rounded rectangle along x (x0..x1), w across, its corners round by r: its outline, in local coordinates."""
    pts = []
    h = w / 2
    for cx, cy, a0 in ((x1 - r, -h + r, -90), (x1 - r, h - r, 0), (x0 + r, h - r, 90), (x0 + r, -h + r, 180)):
        for k in range(steps + 1):
            a = math.radians(a0 + 90 * k / steps)
            pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return pts


# ---- the chisel ------------------------------------------------------------------------------------------------------
def chisel_parts(tip, angle, size=1.0):
    """A wood chisel's parts as masks, its tip at `tip`, its handle away along `angle` (degrees, 0 = right, 90 = up):
    the blade (flaring to the cutting edge, a bevel cut into it), the shank, the ferrule, the handle; a hair's gap
    between the steel and the handle, as clean icons separate their parts."""
    a = math.radians(angle)
    ux, uy = math.cos(a), -math.sin(a)
    vx, vy = -uy, ux

    def place(pts):
        return [(tip[0] + (x * ux + y * vx) * size, tip[1] + (x * uy + y * vy) * size) for x, y in pts]

    # a wide flat blade, square at the edge, then a neck narrowing to the ferrule
    blade = place([(0.0, -0.068), (0.0, 0.068), (0.13, 0.064), (0.175, 0.030), (0.215, 0.030), (0.215, -0.030),
                   (0.175, -0.030), (0.13, -0.064)])
    bevel = place([(0.0, -0.068), (0.035, -0.067), (0.035, 0.067), (0.0, 0.068)])
    ferrule = place(rrect_pts(0.228, 0.272, 0.082, 0.012))
    handle = place(rrect_pts(0.285, 0.53, 0.100, 0.045))
    return {"blade": poly_mask(blade), "bevel": poly_mask(bevel), "ferrule": poly_mask(ferrule), "handle": poly_mask(handle),
            "tip": tip, "end": (tip[0] + 0.53 * ux * size, tip[1] + 0.53 * uy * size)}


def chisel(tip, angle, size=1.0, fill="white", bevel_gap=True):
    p = chisel_parts(tip, angle, size)
    whole = union(p["blade"], p["ferrule"], p["handle"])
    if fill == "white":
        layer = solid(WHITE, whole)
    else:
        layer = gradient(whole, p["tip"], p["end"], 0.0, 1.0)
    if bevel_gap:
        # the bevel: a thin line across the blade near the edge
        a = math.radians(angle)
        ux, uy = math.cos(a), -math.sin(a)
        vx, vy = -uy, ux
        x = 0.042 * size
        c = (p["tip"][0] + ux * x, p["tip"][1] + uy * x)
        h = 0.075 * size
        line = blank()
        ImageDraw.Draw(line).line((px(c[0] - vx * h), px(c[1] - vy * h), px(c[0] + vx * h), px(c[1] + vy * h)),
                                  fill=255, width=round(px(0.010 * size)))
        cut(layer, line)
    return layer, whole


# ---- sparks and blocks -----------------------------------------------------------------------------------------------
def spark_mask(cx, cy, r, pinch=0.6, tall=1.0):
    pts = []
    for k in range(1440):
        a = 2 * math.pi * k / 1440
        c, s = math.cos(a), math.sin(a)
        rr = (abs(c) ** pinch + abs(s) ** pinch) ** (-1 / pinch)
        pts.append((cx + r * rr * c, cy + r * rr * s * tall))
    return poly_mask(pts)


def cube_faces(cx, cy, s):
    """An isometric block centred on (cx, cy), s from its middle to its top corner: top, left and right faces."""
    k = 0.866 * s
    top = [(cx, cy - s), (cx + k, cy - s / 2), (cx, cy), (cx - k, cy - s / 2)]
    left = [(cx - k, cy - s / 2), (cx, cy), (cx, cy + s), (cx - k, cy + s / 2)]
    right = [(cx, cy), (cx + k, cy - s / 2), (cx + k, cy + s / 2), (cx, cy + s)]
    return top, left, right


def shrink(pts, f):
    cx = sum(p[0] for p in pts) / len(pts)
    cy = sum(p[1] for p in pts) / len(pts)
    return [(cx + (x - cx) * f, cy + (y - cy) * f) for x, y in pts]


def edges_mask(pts, width):
    m = blank()
    d = ImageDraw.Draw(m)
    q = [(px(x), px(y)) for x, y in pts] + [(px(pts[0][0]), px(pts[0][1]))]
    d.line(q, fill=255, width=round(px(width)), joint="curve")
    for x, y in pts:
        r = px(width / 2)
        d.ellipse((px(x) - r, px(y) - r, px(x) + r, px(y) + r), fill=255)
    return m


GAP = 0.022


def over(base, layer, whole, gap=GAP):
    """The layer over the base, the base cut away round it so they stand apart."""
    cut(base, grow(whole, gap))
    base.alpha_composite(layer)
    return base


# ---- the symbols -----------------------------------------------------------------------------------------------------
CUBE = (0.40, 0.56, 0.205)
STRIKE = (0.44, 0.455)
ANGLE = 52


def cube_block(style="faces"):
    top, left, right = cube_faces(*CUBE)
    layer = clear()
    if style == "faces":
        for pts, t in ((top, 0.05), (left, 0.45), (right, 0.85)):
            layer.alpha_composite(solid(S.glow(t), poly_mask(shrink(pts, 0.92))))
    elif style == "line":
        for pts, t in ((top, 0.05), (left, 0.45), (right, 0.85)):
            layer.alpha_composite(solid(S.glow(t), edges_mask(shrink(pts, 0.86), 0.03)))
    elif style == "carved":
        for pts, shade in ((top, 1.0), (left, 0.86), (right, 0.72)):
            c = tuple(round(v * shade) for v in WHITE)
            layer.alpha_composite(solid(c, poly_mask(shrink(pts, 0.93))))
        inset = shrink(top, 0.55)
        layer.alpha_composite(solid(S.glow(0.55), poly_mask(inset)))
    return layer


def with_strike(base, fill="white", sparks=True):
    ch, whole = chisel(STRIKE, ANGLE, 0.78, fill)
    over(base, ch, whole)
    if sparks:
        for (dx, dy, r, t) in ((-0.075, -0.07, 0.034, 0.0), (0.06, 0.035, 0.024, 0.2), (-0.11, 0.0, 0.018, 0.35)):
            base.alpha_composite(solid(S.glow(t), spark_mask(STRIKE[0] + dx, STRIKE[1] + dy, r)))
    return base


def sym_cube():
    return with_strike(cube_block("faces"))


def sym_cube_line():
    return with_strike(cube_block("line"))


def sym_carved():
    return with_strike(cube_block("carved"), fill="glow")


def gear_mask(cx, cy, r_out, r_in, teeth=8, tooth_w=0.075, tooth_h=0.055):
    m = blank()
    d = ImageDraw.Draw(m)
    d.ellipse((px(cx - r_out), px(cy - r_out), px(cx + r_out), px(cy + r_out)), fill=255)
    for i in range(teeth):
        a = 2 * math.pi * i / teeth
        ux, uy = math.cos(a), math.sin(a)
        vx, vy = -uy, ux
        r0, r1 = r_out - 0.01, r_out + tooth_h
        w0, w1 = tooth_w / 2, tooth_w / 2 * 0.78
        pts = [(cx + ux * r0 + vx * w0, cy + uy * r0 + vy * w0), (cx + ux * r1 + vx * w1, cy + uy * r1 + vy * w1),
               (cx + ux * r1 - vx * w1, cy + uy * r1 - vy * w1), (cx + ux * r0 - vx * w0, cy + uy * r0 - vy * w0)]
        d.polygon([(px(x), px(y)) for x, y in pts], fill=255)
    d.ellipse((px(cx - r_in), px(cy - r_in), px(cx + r_in), px(cy + r_in)), fill=0)
    return m


def sym_gear():
    c = (0.47, 0.455)
    layer = solid(WHITE, gear_mask(*c, 0.25, 0.175))
    inner = blank()
    ImageDraw.Draw(inner).ellipse((px(c[0] - 0.175), px(c[1] - 0.175), px(c[0] + 0.175), px(c[1] + 0.175)), fill=255)
    layer.alpha_composite(solid(LENS, inner))
    tip = (c[0] - 0.205 * 0.70, c[1] + 0.205 * 0.70)
    ch, whole = chisel(tip, 45, 0.80, "glow")
    over(layer, ch, whole)
    return layer


def arc_arrow(c, r, a0, a1, width):
    """An arc from a0 to a1 (degrees, counter-clockwise on screen as drawn) with an arrowhead at a1."""
    m = blank()
    d = ImageDraw.Draw(m)
    box = (px(c[0] - r), px(c[1] - r), px(c[0] + r), px(c[1] + r))
    d.arc(box, -a1, -a0, fill=255, width=round(px(width)))
    # round tail
    a = math.radians(a0)
    tx, ty = c[0] + (r - width / 2) * math.cos(a), c[1] - (r - width / 2) * math.sin(a)
    d.ellipse((px(tx - width / 2), px(ty - width / 2), px(tx + width / 2), px(ty + width / 2)), fill=255)
    # head: a triangle pointing along the arc's direction at a1
    a = math.radians(a1)
    rm = r - width / 2
    hx, hy = c[0] + rm * math.cos(a), c[1] - rm * math.sin(a)
    tx, ty = -math.sin(a), -math.cos(a)          # the tangent (counter-clockwise on screen)
    nx, ny = math.cos(a), -math.sin(a)
    L, W = width * 1.5, width * 1.35
    pts = [(hx + tx * L, hy + ty * L), (hx + nx * W, hy + ny * W), (hx - nx * W, hy - ny * W)]
    d.polygon([(px(x), px(y)) for x, y in pts], fill=255)
    return m


def sym_cycle():
    c = (0.47, 0.455)
    layer = solid(WHITE, union(arc_arrow(c, 0.29, 110, 215, 0.05), arc_arrow(c, 0.29, 290, 395, 0.05)))
    tip = (c[0] - 0.19 * 0.70, c[1] + 0.19 * 0.70)
    ch, whole = chisel(tip, 45, 0.74, "glow")
    over(layer, ch, whole)
    return layer


def sym_window():
    x0, y0, x1, y1 = 0.19, 0.17, 0.75, 0.73
    frame = blank()
    d = ImageDraw.Draw(frame)
    d.rounded_rectangle((px(x0), px(y0), px(x1), px(y1)), radius=px(0.07), fill=255)
    layer = solid(WHITE, frame)
    win = blank()
    ImageDraw.Draw(win).rounded_rectangle((px(x0 + 0.06), px(y0 + 0.06), px(x1 - 0.06), px(y1 - 0.06)), radius=px(0.025), fill=255)
    layer.alpha_composite(solid(LENS, win))
    # the block on the window's floor, the chisel straight down onto it, sparks
    cx = (x0 + x1) / 2
    blk = blank()
    ImageDraw.Draw(blk).rounded_rectangle((px(cx - 0.15), px(y1 - 0.06 - 0.13), px(cx + 0.15), px(y1 - 0.06)), radius=px(0.012), fill=255)
    layer.alpha_composite(gradient(blk, (cx, y1 - 0.19), (cx, y1 - 0.06), 0.25, 0.85))
    tip = (cx, y1 - 0.06 - 0.13 - 0.03)
    ch, whole = chisel(tip, 90, 0.62, "white")
    keep_in = ImageChops.multiply(whole, win)
    ch.putalpha(ImageChops.multiply(ch.getchannel("A"), win))
    layer.alpha_composite(ch)
    for (dx, dy, r, t) in ((-0.085, -0.02, 0.03, 0.0), (0.085, -0.035, 0.022, 0.2)):
        layer.alpha_composite(solid(S.glow(t), spark_mask(tip[0] + dx, tip[1] + dy, r)))
    return layer


def sym_variants():
    layer = clear()
    s, g = 0.215, 0.035
    x0, y0 = 0.47 - s - g / 2, 0.455 - s - g / 2
    for i in range(2):
        for j in range(2):
            x, y = x0 + i * (s + g), y0 + j * (s + g)
            t = (0.15, 0.45, 0.6, 0.9)[i + 2 * j]
            m = blank()
            ImageDraw.Draw(m).rounded_rectangle((px(x), px(y), px(x + s), px(y + s)), radius=px(0.025), fill=255)
            tile = solid(S.glow(t), m)
            carve = blank()
            dd = ImageDraw.Draw(carve)
            w = round(px(0.016))
            k = i + 2 * j
            if k == 0:     # bricks
                dd.line((px(x), px(y + s / 2), px(x + s), px(y + s / 2)), fill=255, width=w)
                dd.line((px(x + s / 2), px(y), px(x + s / 2), px(y + s / 2)), fill=255, width=w)
                dd.line((px(x + s / 4), px(y + s / 2), px(x + s / 4), px(y + s)), fill=255, width=w)
                dd.line((px(x + 3 * s / 4), px(y + s / 2), px(x + 3 * s / 4), px(y + s)), fill=255, width=w)
            elif k == 1:   # an inset square
                q = s * 0.24
                dd.rounded_rectangle((px(x + q), px(y + q), px(x + s - q), px(y + s - q)), radius=px(0.01), outline=255, width=w)
            elif k == 2:   # a diamond
                mx, my, q = x + s / 2, y + s / 2, s * 0.3
                dd.polygon([(px(mx), px(my - q)), (px(mx + q), px(my)), (px(mx), px(my + q)), (px(mx - q), px(my))], outline=255, width=w)
            else:          # a round boss
                mx, my, q = x + s / 2, y + s / 2, s * 0.26
                dd.ellipse((px(mx - q), px(my - q), px(mx + q), px(my + q)), outline=255, width=w)
            cut(tile, carve)
            layer.alpha_composite(tile)
    tip = (0.30, 0.62)
    ch, whole = chisel(tip, 45, 0.86, "white")
    over(layer, ch, whole)
    return layer


def sym_spark():
    c = (0.47, 0.455)
    tip = (c[0] - 0.16, c[1] + 0.16)
    layer = clear()
    ch, whole = chisel(tip, 45, 1.0, "white")
    layer.alpha_composite(ch)
    for (dx, dy, r, t) in ((-0.06, 0.07, 0.05, 0.0), (-0.115, -0.03, 0.03, 0.3), (0.035, 0.115, 0.026, 0.55)):
        layer.alpha_composite(solid(S.glow(t), spark_mask(tip[0] + dx, tip[1] + dy, r)))
    return layer


SYMBOLS = {"cube": sym_cube, "cube line": sym_cube_line, "carved": sym_carved, "gear": sym_gear, "cycle": sym_cycle,
           "window": sym_window, "variants": sym_variants, "spark": sym_spark}


# ---- round two (terracotta): more symbols ------------------------------------------------------------------------------
def rot_rect(c, along, length, width, r):
    """A rounded rectangle centred on c, its length along the angle `along` (degrees)."""
    a = math.radians(along)
    ux, uy = math.cos(a), -math.sin(a)
    vx, vy = -uy, ux
    return poly_mask([(c[0] + x * ux + y * vx, c[1] + x * uy + y * vy) for x, y in rrect_pts(-length / 2, length / 2, width, r)])


def sym_mallet():
    """The mason's pair: a chisel in the colours, a white mallet crossed over it."""
    c = (0.47, 0.455)
    layer = clear()
    tip = (c[0] - 0.19, c[1] + 0.19)
    ch, whole = chisel(tip, 45, 0.78, "glow")
    layer.alpha_composite(ch)
    handle = rot_rect((c[0] + 0.07, c[1] + 0.07), 135, 0.40, 0.05, 0.025)
    head = rot_rect((c[0] - 0.105, c[1] - 0.105), 45, 0.28, 0.14, 0.03)
    mallet = union(handle, head)
    over(layer, solid(WHITE, mallet), mallet)
    return layer


def sym_bricks():
    """A wall of bricks in the colours, each its own shade; the white chisel at its top corner, sparks."""
    layer = clear()
    x0, y0, w, rows, bh, g = 0.22, 0.36, 0.48, 3, 0.10, 0.018
    k = 0
    for r in range(rows):
        y = y0 + r * (bh + g)
        xs = [x0, x0 + w / 2, x0 + w] if r % 2 == 0 else [x0, x0 + w / 4, x0 + 3 * w / 4, x0 + w]
        for i in range(len(xs) - 1):
            a, b = xs[i] + (g / 2 if i else 0), xs[i + 1] - (g / 2 if i < len(xs) - 2 else 0)
            m = blank()
            ImageDraw.Draw(m).rounded_rectangle((px(a), px(y), px(b), px(y + bh)), radius=px(0.012), fill=255)
            layer.alpha_composite(solid(S.glow((0.1, 0.55, 0.3, 0.8, 0.45, 0.2, 0.65, 0.95, 0.35)[k % 9]), m))
            k += 1
    tip = (0.53, 0.35)
    ch, whole = chisel(tip, 50, 0.72, "white")
    over(layer, ch, whole)
    for (dx, dy, r, t) in ((-0.07, -0.05, 0.03, 0.0), (0.075, 0.0, 0.022, 0.25)):
        layer.alpha_composite(solid(S.glow(t), spark_mask(tip[0] + dx, tip[1] + dy, r)))
    return layer


def sym_shapes():
    """One block's variants side by side: a full block, stairs, a slab, in the colours; the chisel over them."""
    layer = clear()
    y1, s, g = 0.70, 0.14, 0.035
    x = 0.47 - (3 * s + 2 * g) / 2
    shapes = [[(0, 0), (1, 0), (1, 1), (0, 1)],
              [(0, 0), (0.5, 0), (0.5, 0.5), (1, 0.5), (1, 1), (0, 1)],
              [(0, 0.5), (1, 0.5), (1, 1), (0, 1)]]
    for i, sh in enumerate(shapes):
        pts = [(x + i * (s + g) + u * s, y1 - s + v * s) for u, v in sh]
        layer.alpha_composite(solid(S.glow((0.15, 0.5, 0.85)[i]), poly_mask(pts)))
    tip = (0.47, y1 - s - 0.05)
    ch, whole = chisel(tip, 65, 0.74, "white")
    over(layer, ch, whole)
    for (dx, dy, r, t) in ((-0.07, -0.02, 0.028, 0.0), (0.07, -0.04, 0.02, 0.25)):
        layer.alpha_composite(solid(S.glow(t), spark_mask(tip[0] + dx, tip[1] + dy, r)))
    return layer


def sym_badge():
    """As Particle Muter's and Culprit's: a white ring round a dark lens, the chisel in the colours inside, a spark."""
    c, R, T = (0.47, 0.455), 0.29, 0.06
    ring = blank()
    ImageDraw.Draw(ring).ellipse((px(c[0] - R), px(c[1] - R), px(c[0] + R), px(c[1] + R)), fill=255)
    layer = solid(WHITE, ring)
    inner = blank()
    ImageDraw.Draw(inner).ellipse((px(c[0] - R + T), px(c[1] - R + T), px(c[0] + R - T), px(c[1] + R - T)), fill=255)
    layer.alpha_composite(solid(LENS, inner))
    tip = (c[0] - 0.14, c[1] + 0.14)
    ch, whole = chisel(tip, 45, 0.62, "glow")
    ch.putalpha(ImageChops.multiply(ch.getchannel("A"), inner))
    layer.alpha_composite(ch)
    layer.alpha_composite(solid(S.glow(0.0), spark_mask(tip[0] - 0.035, tip[1] - 0.06, 0.03)))
    return layer


def face_map(face, u, v):
    a, b, _, d = face
    return (a[0] + u * (b[0] - a[0]) + v * (d[0] - a[0]), a[1] + u * (b[1] - a[1]) + v * (d[1] - a[1]))


def face_lines(face, segs, width):
    m = blank()
    dr = ImageDraw.Draw(m)
    for (u0, v0), (u1, v1) in segs:
        p, q = face_map(face, u0, v0), face_map(face, u1, v1)
        dr.line((px(p[0]), px(p[1]), px(q[0]), px(q[1])), fill=255, width=round(px(width)))
    return m


BRICK_LINES = [((0.05, 0.5), (0.95, 0.5)), ((0.5, 0.05), (0.5, 0.5)), ((0.25, 0.5), (0.25, 0.95)), ((0.75, 0.5), (0.75, 0.95))]


def sym_faces():
    """A block carved three ways, a face each: tiles on top, bricks on the left, a framed panel on the right; the white
    chisel striking it."""
    top, left, right = cube_faces(*CUBE)
    layer = clear()
    top_q = [top[3], top[0], top[1], top[2]]
    for q, t, carve in ((top_q, 0.05, [((0.5, 0.08), (0.5, 0.92)), ((0.08, 0.5), (0.92, 0.5))]),
                        (list(left), 0.5, BRICK_LINES),
                        (list(right), 0.9, [((0.22, 0.22), (0.78, 0.22)), ((0.78, 0.22), (0.78, 0.78)),
                                            ((0.78, 0.78), (0.22, 0.78)), ((0.22, 0.78), (0.22, 0.22))])):
        q = shrink(q, 0.92)
        face = solid(S.glow(t), poly_mask(q))
        cut(face, face_lines(q, carve, 0.014))
        layer.alpha_composite(face)
    return with_strike(layer)


def sym_before_after():
    """A plain block becomes a carved one: a pale cube, a white arrow, a cube in the colours with brick lines."""
    layer = clear()
    for (cx, carved) in ((0.27, False), (0.67, True)):
        top, left, right = cube_faces(cx, 0.46, 0.13)
        for n, q in enumerate((top, left, right)):
            q = shrink(q, 0.92)
            col = S.glow((0.1, 0.5, 0.9)[n]) if carved else tuple(round(v * (1.0, 0.86, 0.72)[n]) for v in WHITE)
            f = solid(col, poly_mask(q))
            if carved and n:
                cut(f, face_lines(q, BRICK_LINES, 0.011))
            layer.alpha_composite(f)
    arrow = poly_mask([(0.40, 0.445), (0.47, 0.445), (0.47, 0.415), (0.53, 0.475), (0.47, 0.535), (0.47, 0.505), (0.40, 0.505)])
    layer.alpha_composite(solid(WHITE, arrow))
    return layer


SYMBOLS.update({"mallet": sym_mallet, "bricks": sym_bricks, "shapes": sym_shapes, "badge": sym_badge,
                "faces": sym_faces, "before after": sym_before_after})


# ---- round three: the machine itself -----------------------------------------------------------------------------------
TEX = S.ROOT / "src" / "main" / "resources" / "assets" / "automatedchiseling" / "textures" / "block"
STEEL3 = [(132, 138, 148), (92, 98, 108), (64, 69, 77)]          # the casing's top, front, side: the block's steel, lit as vanilla lights a block
STEEL_DARK = (40, 44, 50)


def sym_machine_pixel(frame=2):
    """The block as the game draws it in a hand: its own textures, the front on the strike frame, big and crisp."""
    from PIL import Image as _I
    import sys
    sys.path.insert(0, str(S.ROOT / "tools"))
    from art_machine import cube
    top = _I.open(TEX / "chiseling_machine_top.png").convert("RGBA")
    side = _I.open(TEX / "chiseling_machine_side.png").convert("RGBA")
    strip = _I.open(TEX / "chiseling_machine_front_active.png").convert("RGBA")
    front = strip.crop((0, 16 * frame, 16, 16 * frame + 16))
    c = cube(top, front, side, 8)                                # 256 x 256
    size = int(M * 0.62)
    big = c.resize((size, size), _I.NEAREST)
    layer = clear()
    layer.alpha_composite(big, (int(px(0.47) - size / 2), int(px(0.455) - size / 2)))
    return layer


def machine_flat(casing="steel"):
    """The machine redrawn flat: a block in three tones, the front's window dark with the chisel striking a block in the
    colours, vents on the side, a grate on top, rivets at the corners."""
    cx, cy, s = 0.47, 0.44, 0.27
    top, left, right = cube_faces(cx, cy, s)
    top_q = shrink([top[3], top[0], top[1], top[2]], 0.94)
    front_q = shrink(list(left), 0.94)
    side_q = shrink(list(right), 0.94)
    if casing == "steel":
        tones = STEEL3
        detail = STEEL_DARK
    else:
        tones = [WHITE, tuple(round(v * 0.86) for v in WHITE), tuple(round(v * 0.72) for v in WHITE)]
        detail = LENS
    layer = clear()
    for q, col in ((top_q, tones[0]), (front_q, tones[1]), (side_q, tones[2])):
        layer.alpha_composite(solid(col, poly_mask(q)))

    def quad(face, u0, v0, u1, v1):
        return poly_mask([face_map(face, u0, v0), face_map(face, u1, v0), face_map(face, u1, v1), face_map(face, u0, v1)])

    # the window and what is in it
    win = quad(front_q, 0.17, 0.17, 0.83, 0.83)
    layer.alpha_composite(solid(LENS if casing == "steel" else STEEL_DARK, win))
    layer.alpha_composite(solid(S.glow(0.55), quad(front_q, 0.28, 0.64, 0.72, 0.83)))
    layer.alpha_composite(solid(S.glow(0.2), quad(front_q, 0.28, 0.64, 0.72, 0.68)))
    chisel_col = WHITE
    layer.alpha_composite(solid(chisel_col, quad(front_q, 0.46, 0.17, 0.54, 0.44)))
    layer.alpha_composite(solid(chisel_col, quad(front_q, 0.41, 0.46, 0.59, 0.61)))
    for (u, v, r, t) in ((0.30, 0.52, 0.022, 0.0), (0.70, 0.49, 0.016, 0.2)):
        p = face_map(front_q, u, v)
        layer.alpha_composite(solid(S.glow(t), spark_mask(p[0], p[1], r)))
    # vents on the side, a grate on top
    side_lines = [((0.25, v), (0.75, v)) for v in (0.32, 0.5, 0.68)]
    layer.alpha_composite(solid(detail, face_lines(side_q, side_lines, 0.016)))
    top_lines = [((0.3, v), (0.7, v)) for v in (0.36, 0.5, 0.64)]
    layer.alpha_composite(solid(detail, face_lines(top_q, top_lines, 0.014)))
    # rivets
    for q in (front_q, side_q, top_q):
        for (u, v) in ((0.08, 0.08), (0.92, 0.08), (0.08, 0.92), (0.92, 0.92)):
            if q is front_q and False:
                continue
            p = face_map(q, u, v)
            m = blank()
            r = 0.0085
            ImageDraw.Draw(m).ellipse((px(p[0] - r), px(p[1] - r), px(p[0] + r), px(p[1] + r)), fill=255)
            layer.alpha_composite(solid(detail, m))
    return layer


def sym_machine_flat():
    return machine_flat("steel")


def sym_machine_white():
    return machine_flat("white")


def sym_machine_front():
    """The machine's front face on, flat: a steel square with a dark window, the chisel striking a block, sparks."""
    layer = clear()
    x0, y0, x1, y1 = 0.19, 0.175, 0.75, 0.735
    m = blank()
    ImageDraw.Draw(m).rounded_rectangle((px(x0), px(y0), px(x1), px(y1)), radius=px(0.045), fill=255)
    layer.alpha_composite(solid(STEEL3[1], m))
    w = blank()
    ImageDraw.Draw(w).rounded_rectangle((px(x0 + 0.1), px(y0 + 0.1), px(x1 - 0.1), px(y1 - 0.1)), radius=px(0.02), fill=255)
    layer.alpha_composite(solid(LENS, w))
    for (x, y) in ((x0 + 0.05, y0 + 0.05), (x1 - 0.05, y0 + 0.05), (x0 + 0.05, y1 - 0.05), (x1 - 0.05, y1 - 0.05)):
        r = blank()
        ImageDraw.Draw(r).ellipse((px(x - 0.015), px(y - 0.015), px(x + 0.015), px(y + 0.015)), fill=255)
        layer.alpha_composite(solid(STEEL3[0], r))
    cx = (x0 + x1) / 2
    blk = blank()
    ImageDraw.Draw(blk).rectangle((px(cx - 0.13), px(y1 - 0.1 - 0.11), px(cx + 0.13), px(y1 - 0.1)), fill=255)
    layer.alpha_composite(gradient(blk, (cx, y1 - 0.21), (cx, y1 - 0.1), 0.2, 0.85))
    tip = (cx, y1 - 0.1 - 0.11 - 0.025)
    ch, whole = chisel(tip, 90, 0.5, "white")
    ch.putalpha(ImageChops.multiply(ch.getchannel("A"), w))
    layer.alpha_composite(ch)
    for (dx, dy, r, t) in ((-0.075, -0.02, 0.026, 0.0), (0.075, -0.03, 0.019, 0.2)):
        layer.alpha_composite(solid(S.glow(t), spark_mask(tip[0] + dx, tip[1] + dy, r)))
    return layer


SYMBOLS.update({"machine pixel": sym_machine_pixel, "machine flat": sym_machine_flat, "machine white": sym_machine_white,
                "machine front": sym_machine_front})


def halo(colour, radius=0.07, strength=0.9):
    """A soft glow behind a symbol in one colour, as Ground Burst's missile has: lifts a dark block off the dark ground."""
    def wrap(make):
        def made():
            from PIL import ImageFilter
            sym = make()
            a = sym.getchannel("A").resize((N, N), Image.BILINEAR).filter(ImageFilter.GaussianBlur(radius * N))
            a = a.point(lambda v: min(255, int(v * strength * 1.6)))
            g = Image.new("RGBA", (N, N), colour + (255,))
            g.putalpha(a)
            out = g.resize((M, M), Image.BICUBIC)
            out.alpha_composite(sym)
            return out
        return made
    return wrap


SYMBOLS.update({"pixel terracotta glow": halo(S.glow(0.45))(sym_machine_pixel),
                "pixel window glow": halo((74, 140, 192))(sym_machine_pixel),
                "pixel soft light": halo((150, 156, 170), 0.09, 0.6)(sym_machine_pixel)})


# ---- the ground, the tape, the logo (Particle Muter's) -----------------------------------------------------------------
def ground(top=(27, 30, 40), bottom=(14, 16, 22)):
    t = np.linspace(0, 1, N)[:, None, None]
    a = np.array(top, float) * (1 - t) + np.array(bottom, float) * t
    a = np.broadcast_to(a, (N, N, 3)) + np.random.default_rng(5).normal(0, 0.6, (N, N, 1))
    return Image.fromarray(np.uint8(np.clip(a, 0, 255) + 0.5), "RGB").convert("RGBA")


def corner_tape(img, at=TAPE_AT, steps=8):
    img = img.copy()
    seen = (2 * N - 2 * N * at) * math.sqrt(2)
    h = round(N * 0.05)
    w = round(seen + N * 0.07 + 2.4 * h)
    tape = S.stripe(w, h, steps=steps, gap=h * 0.32, slant=1.0).rotate(45, resample=Image.BICUBIC, expand=True)
    c = N * at
    layer = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    layer.alpha_composite(tape, (round(c - tape.width / 2), round(c - tape.height / 2)))
    img.alpha_composite(S.shadow_of(layer, 8, 0.6, (0, 5)))
    img.alpha_composite(layer)
    return img


def compose(symbol, shadow=0.45):
    img = corner_tape(ground())
    sym = symbol.resize((N, N), Image.LANCZOS)
    img.alpha_composite(S.shadow_of(sym, 14, shadow, (0, 8)))
    img.alpha_composite(sym)
    return img


def sheet(logos, path):
    pad, label_h = 24, 40
    cell_w = 400 + 128 + 48 + pad * 4
    cols = 2
    rows = (len(logos) + cols - 1) // cols
    img = Image.new("RGB", (cols * cell_w + pad, rows * (400 + label_h + pad) + pad), (43, 43, 46))
    d = ImageDraw.Draw(img)
    f = ImageFont.truetype(str(S.TAG_FONT), 30)
    for i, (name, logo) in enumerate(logos.items()):
        x = pad + (i % cols) * cell_w
        y = pad + (i // cols) * (400 + label_h + pad)
        d.text((x, y), name, font=f, fill=(235, 235, 235))
        y += label_h
        for size, dx in ((400, 0), (128, 400 + pad), (48, 400 + pad * 2 + 128)):
            small = logo.resize((size, size), Image.LANCZOS)
            img.paste(small, (x + dx, y), small)
    img.save(path)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--choose", default=None)
    ap.add_argument("--only", default=None, help="names, comma separated")
    ap.add_argument("--sheet", default="logos_sheet")
    args = ap.parse_args()
    out = S.ROOT / "build" / "branding" / "logos"
    out.mkdir(parents=True, exist_ok=True)
    names = args.only.split(",") if args.only else list(SYMBOLS)
    logos = {n: compose(SYMBOLS[n]()) for n in names}
    for name, logo in logos.items():
        logo.resize((400, 400), Image.LANCZOS).save(out / f"logo_{name.replace(' ', '_')}.png", optimize=True)
    sheet(logos, out.parent / f"{args.sheet}.png")
    if args.choose:
        LOGO.parent.mkdir(parents=True, exist_ok=True)
        chosen = compose(SYMBOLS[args.choose]()).convert("RGB")
        chosen.resize((400, 400), Image.LANCZOS).save(LOGO, optimize=True)
        sym = SYMBOLS[args.choose]().resize((N, N), Image.LANCZOS)
        c = sym.crop(sym.getbbox())
        side = max(c.size) + 48
        icon = Image.new("RGBA", (side, side), (0, 0, 0, 0))
        icon.alpha_composite(c, ((side - c.width) // 2, (side - c.height) // 2))
        icon.resize((512, 512), Image.LANCZOS).save(ICON, optimize=True)
        chosen.resize((128, 128), Image.LANCZOS).save(JAR_LOGO, optimize=True)
        chosen.resize((64, 64), Image.LANCZOS).save(JAR_ICON, optimize=True)
        print("chose", args.choose)
    print("wrote", out.parent / f"{args.sheet}.png")


if __name__ == "__main__":
    main()
