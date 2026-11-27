r"""Colour scales for the logo, tried on three symbols (the first round's blues were too close to Particle Muter's, the
user said; Culprit's are yellow to magenta). Writes build/branding/palettes_sheet.png.

    <Ground Burst's tools/.venv>\Scripts\python.exe tools\branding\palettes.py
"""
from PIL import Image, ImageDraw, ImageFont

import logos as L
import style as S


def h(s):
    s = s.lstrip("#")
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


PALETTES = {
    "verdigris (cream, mint, jade, deep teal)": ["#f4f1d0", "#bdeccb", "#7fd6a8", "#3fb58a", "#22906f", "#156b58"],
    "moss (pale lime to forest)": ["#f0f7c8", "#d2ec8a", "#a6d65a", "#73b844", "#4a963a", "#2e6e30"],
    "brass (pale gold, gold, bronze)": ["#fff3c8", "#f2d58a", "#ddb054", "#c08a3a", "#9a6830", "#704a28"],
    "terracotta (sandstone to clay)": ["#f6e8d0", "#ecc9a0", "#dca070", "#c87a52", "#a85a40", "#7e4234"],
    "emerald (white to emerald)": ["#eefaf2", "#b4f0cc", "#5ee09a", "#22c47a", "#10a066", "#0a7a52"],
    "stone (calcite to deepslate)": ["#f2f2ee", "#d4d4cf", "#b0b0aa", "#8a8a86", "#686a6c", "#4a4c52"],
}
SYMS = ("cube", "window", "variants")


def main():
    size, pad, label = 300, 20, 36
    w = pad + len(SYMS) * (size + pad)
    hgt = pad + len(PALETTES) * (size + label + pad)
    sheet = Image.new("RGB", (w, hgt), (43, 43, 46))
    d = ImageDraw.Draw(sheet)
    f = ImageFont.truetype(str(S.TAG_FONT), 28)
    for r, (name, cols) in enumerate(PALETTES.items()):
        S.GLOW[:] = [h(c) for c in cols]
        y = pad + r * (size + label + pad)
        d.text((pad, y), name, font=f, fill=(235, 235, 235))
        for c, sym in enumerate(SYMS):
            logo = L.compose(L.SYMBOLS[sym]()).resize((size, size), Image.LANCZOS)
            sheet.paste(logo, (pad + c * (size + pad), y + label), logo)
    out = S.ROOT / "build" / "branding" / "palettes_sheet.png"
    sheet.save(out)
    print("wrote", out)


if __name__ == "__main__":
    main()
