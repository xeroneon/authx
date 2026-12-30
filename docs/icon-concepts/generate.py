#!/usr/bin/env python3
"""AuthX launcher icon concepts (M8) — author in the 108x108 adaptive viewport.

Run from this folder:  python3 generate.py
Writes the three option masters, per-option preview sheets and the combined comparison sheet.
Nothing here touches apps/android/app/src/main/res — concepts are for review only until picked.
"""
from __future__ import annotations

import math
import pathlib
import struct
import subprocess
import zlib

HERE = pathlib.Path(__file__).resolve().parent
INK = "#0A1720"
TEAL = "#0F766E"
BRIGHT = "#2DD4BF"
MINT = "#99F6E4"
PORCELAIN = "#F2F7F8"
PAPER = "#F4F9FA"
FONT = "DejaVu Sans, Noto Sans, sans-serif"
# Paper Signal (current app look; Option D, applied 2026-12-29)
PS_PAPER = "#F0EFE8"
PS_PAPER_HI = "#FBFAF4"
PS_INK = "#0A0B09"
PS_LIME = "#C8FF14"

OPTIONS = {
    "A": {
        "name": "Open Ring",
        "tag": "midnight ink · countdown arc + keyhole",
        "file": "option-a-open-ring",
    },
    "B": {
        "name": "Six Code",
        "tag": "porcelain light · six one-time-code pills",
        "file": "option-b-six-code",
    },
    "C": {
        "name": "Arch A",
        "tag": "deep teal gradient · rounded A + pulse dot",
        "file": "option-c-arch-a",
    },
    "D": {
        "name": "Paper Signal",
        "tag": "warm paper + lime wedge · ink slab + lime Open Ring",
        "file": "option-d-paper-signal",
    },
}


# --------------------------------------------------------------------------- geometry (108 units)

def arc_point(cx: float, cy: float, r: float, deg: float) -> tuple[float, float]:
    a = math.radians(deg)
    return cx + r * math.cos(a), cy + r * math.sin(a)


def f(v: float) -> str:
    return f"{round(v, 3):g}"


A_RING = {
    # 300-degree open countdown arc, gap upper-right, round cap.
    "r": 21.5,
    "stroke": 8.5,
    "start_deg": 8.0,
    "end_deg": 308.0,
    "head_r": 5.8,
    "key_c": (54.0, 48.5),
    "key_r": 6.2,
    "key_stem": (50.75, 52.0, 6.5, 14.0, 3.25),
}

B_PILLS = {
    "w": 18.0,
    "h": 10.0,
    "rx": 5.0,
    "cols": [33.0, 57.0],
    "rows": [32.0, 49.0, 66.0],
    # top-left pill is the highlighted "current digit"; all others are ink.
    "accent": (0, 0),
}

C_A = {
    "left": (36.5, 72.5),
    "apex": (54.0, 35.0),
    "right": (71.5, 72.5),
    "stroke": 8.5,
    "bar_y": 61.0,
    "bar_x": (42.0, 66.0),
    "dot": (69.5, 33.5, 4.2),
}


# --------------------------------------------------------------------------- SVG pieces

def defs(opt: str) -> str:
    if opt == "A":
        return (
            '<linearGradient id="bgA" x1="0" y1="0" x2="0.2" y2="1">'
            '<stop offset="0" stop-color="#0D1F29"/><stop offset="1" stop-color="#04090D"/>'
            "</linearGradient>"
            '<radialGradient id="glowA" cx="0.78" cy="0.16" r="0.78">'
            '<stop offset="0" stop-color="#0F766E" stop-opacity="0.58"/>'
            '<stop offset="0.55" stop-color="#0F766E" stop-opacity="0.16"/>'
            '<stop offset="1" stop-color="#0F766E" stop-opacity="0"/>'
            "</radialGradient>"
        )
    if opt == "B":
        return (
            '<linearGradient id="bgB" x1="0" y1="0" x2="0.25" y2="1">'
            '<stop offset="0" stop-color="#FCFEFE"/><stop offset="1" stop-color="#E3EEF0"/>'
            "</linearGradient>"
            '<radialGradient id="glowB" cx="0.78" cy="0.14" r="0.8">'
            '<stop offset="0" stop-color="#99F6E4" stop-opacity="0.55"/>'
            '<stop offset="0.6" stop-color="#99F6E4" stop-opacity="0.12"/>'
            '<stop offset="1" stop-color="#99F6E4" stop-opacity="0"/>'
            "</radialGradient>"
        )
    if opt == "C":
        return (
            '<linearGradient id="bgC" x1="0" y1="0" x2="1" y2="1">'
            '<stop offset="0" stop-color="#128E80"/><stop offset="1" stop-color="#053B37"/>'
            "</linearGradient>"
            '<radialGradient id="glowC" cx="0.18" cy="0.14" r="0.78">'
            '<stop offset="0" stop-color="#99F6E4" stop-opacity="0.42"/>'
            '<stop offset="0.58" stop-color="#99F6E4" stop-opacity="0.08"/>'
            '<stop offset="1" stop-color="#99F6E4" stop-opacity="0"/>'
            "</radialGradient>"
        )
    if opt == "D":
        return ""
    raise ValueError(opt)


def background(opt: str) -> str:
    if opt == "D":
        return (
            f'<rect x="0" y="0" width="108" height="108" fill="{PS_PAPER}"/>'
            f'<path d="M108,0 V108 H0 Z" fill="{PS_LIME}"/>'
        )
    return (
        f'<rect x="0" y="0" width="108" height="108" fill="url(#bg{opt})"/>'
        f'<rect x="0" y="0" width="108" height="108" fill="url(#glow{opt})"/>'
    )


def glyph(opt: str, mono: bool = False, mono_color: str = "#FFFFFF") -> str:
    if opt == "A":
        g = A_RING
        r = g["r"]
        cx = cy = 54.0
        sx, sy = arc_point(cx, cy, r, g["start_deg"])
        ex, ey = arc_point(cx, cy, r, g["end_deg"])
        arc = (
            f'<path d="M{f(sx)} {f(sy)} A{f(r)} {f(r)} 0 1 1 {f(ex)} {f(ey)}" '
            f'fill="none" stroke="{mono_color if mono else BRIGHT}" '
            f'stroke-width="{f(g["stroke"])}" stroke-linecap="round"/>'
        )
        head = (
            f'<circle cx="{f(sx)}" cy="{f(sy)}" r="{f(g["head_r"])}" '
            f'fill="{mono_color if mono else MINT}"/>'
        )
        keycol = mono_color if mono else PORCELAIN
        kx, ky = g["key_c"]
        stem_x, stem_y, stem_w, stem_h, stem_rx = g["key_stem"]
        key = (
            f'<circle cx="{f(kx)}" cy="{f(ky)}" r="{f(g["key_r"])}" fill="{keycol}"/>'
            f'<rect x="{f(stem_x)}" y="{f(stem_y)}" width="{f(stem_w)}" '
            f'height="{f(stem_h)}" rx="{f(stem_rx)}" fill="{keycol}"/>'
        )
        return arc + head + key
    if opt == "B":
        g = B_PILLS
        out: list[str] = []
        for row, y in enumerate(g["rows"]):
            for col, x in enumerate(g["cols"]):
                if mono:
                    color = mono_color
                elif (col, row) == g["accent"]:
                    color = TEAL
                else:
                    color = INK
                out.append(
                    f'<rect x="{f(x)}" y="{f(y)}" width="{f(g["w"])}" height="{f(g["h"])}" '
                    f'rx="{f(g["rx"])}" fill="{color}"/>'
                )
        return "".join(out)
    if opt == "C":
        g = C_A
        ink = mono_color if mono else PORCELAIN
        left, apex, right = g["left"], g["apex"], g["right"]
        a = (
            f'<path d="M{f(left[0])} {f(left[1])} L{f(apex[0])} {f(apex[1])} '
            f'L{f(right[0])} {f(right[1])}" fill="none" stroke="{ink}" '
            f'stroke-width="{f(g["stroke"])}" stroke-linecap="round" stroke-linejoin="round"/>'
        )
        bar = (
            f'<path d="M{f(g["bar_x"][0])} {f(g["bar_y"])} L{f(g["bar_x"][1])} {f(g["bar_y"])}" '
            f'fill="none" stroke="{ink}" stroke-width="{f(g["stroke"])}" stroke-linecap="round"/>'
        )
        dx, dy, dr = g["dot"]
        dot = f'<circle cx="{f(dx)}" cy="{f(dy)}" r="{f(dr)}" fill="{mono_color if mono else MINT}"/>'
        return a + bar + dot
    if opt == "D":
        # Paper Signal icon: warm paper + lime wedge (background), chamfered carbon-ink
        # slab + lime Open Ring with paper keyhole (foreground), scaled x0.93 like the
        # MailX/DriveX brand tiles. Monochrome keeps the slab outline + ring + keyhole.
        slab_d = "M40,26 H68 L82,40 V68 L68,82 H40 L26,68 V40 Z"
        arc_d = "M75.291,56.992 A21.5,21.5 0 1,1 67.237,37.058"
        head_d = "M61.437,37.058 a5.8,5.8 0 1,1 11.6,0 a5.8,5.8 0 1,1 -11.6,0"
        key_circle_d = "M47.8,54 a6.2,6.2 0 1,1 12.4,0 a6.2,6.2 0 1,1 -12.4,0"
        key_stem_d = "M51.2,58 a2.8,2.8 0 0,1 5.6,0 v6.6 a2.8,2.8 0 0,1 -5.6,0 z"
        if mono:
            return (
                '<g transform="translate(54 54) scale(0.93) translate(-54 -54)">'
                f'<path d="{slab_d}" fill="none" stroke="{mono_color}" stroke-width="3" stroke-linejoin="round"/>'
                f'<path d="{arc_d}" fill="none" stroke="{mono_color}" stroke-width="7" stroke-linecap="round"/>'
                f'<path d="{head_d}" fill="{mono_color}"/>'
                f'<path d="{key_circle_d}" fill="{mono_color}"/>'
                f'<path d="{key_stem_d}" fill="{mono_color}"/>'
                "</g>"
            )
        return (
            '<g transform="translate(54 54) scale(0.93) translate(-54 -54)">'
            f'<path d="{slab_d}" fill="{PS_INK}"/>'
            f'<path d="{arc_d}" fill="none" stroke="{PS_LIME}" stroke-width="8.5" stroke-linecap="round"/>'
            f'<path d="{head_d}" fill="{PS_PAPER_HI}"/>'
            f'<path d="{key_circle_d}" fill="{PS_PAPER}"/>'
            f'<path d="{key_stem_d}" fill="{PS_PAPER}"/>'
            "</g>"
        )
    raise ValueError(opt)


# --------------------------------------------------------------------------- masters & preview sheets

def nested_art(opt: str, x: float, y: float, size: float, viewbox: str = "18 18 72 72") -> str:
    return (
        f'<svg x="{f(x)}" y="{f(y)}" width="{f(size)}" height="{f(size)}" viewBox="{viewbox}">'
        f"{background(opt)}{glyph(opt)}</svg>"
    )


def write_master(opt: str) -> pathlib.Path:
    meta = OPTIONS[opt]
    size = 432
    svg = (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" '
        f'viewBox="0 0 108 108">'
        f"<defs>{defs(opt)}"
        '<clipPath id="tile"><rect x="0" y="0" width="108" height="108" rx="27"/></clipPath>'
        f"</defs><g clip-path=\"url(#tile)\">{background(opt)}"
        f'<svg viewBox="0 0 108 108" width="108" height="108">{glyph(opt)}</svg></g></svg>'
    )
    p = HERE / f"{meta['file']}-master.svg"
    p.write_text(svg)
    return p


def mono_pill(opt: str, x: float, y: float, w: float, h: float, bg: str, tint: str) -> str:
    size = h - 12
    return (
        f'<rect x="{f(x)}" y="{f(y)}" width="{f(w)}" height="{f(h)}" rx="{f(h/2)}" fill="{bg}"/>'
        f'<svg x="{f(x + 10)}" y="{f(y + 6)}" width="{f(size)}" height="{f(size)}" viewBox="0 0 108 108">'
        f"{glyph(opt, mono=True, mono_color=tint)}</svg>"
    )


def option_sheet_svg(opt: str) -> tuple[str, int, int]:
    meta = OPTIONS[opt]
    W, H = 1020, 248
    # clip paths
    cdefs = defs(opt) + (
        '<clipPath id="heroClip"><rect x="24" y="56" width="132" height="132" rx="34"/></clipPath>'
        '<clipPath id="circleClip"><circle cx="254" cy="122" r="48"/></clipPath>'
        '<clipPath id="squircleClip"><rect x="342" y="74" width="96" height="96" rx="28"/></clipPath>'
    )
    parts: list[str] = [
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">',
        f"<defs>{cdefs}</defs>",
        '<rect width="100%" height="100%" fill="#0E1317"/>',
        f'<text x="24" y="32" font-family="{FONT}" font-size="18" font-weight="700" fill="#ECF5F6">'
        f"{opt} — {meta['name']}</text>",
        f'<text x="24" y="50" font-family="{FONT}" font-size="12" fill="#93A8B2">{meta["tag"]}</text>',
        # Hero: launcher-masked squircle
        '<g clip-path="url(#heroClip)">',
        nested_art(opt, 24, 56, 132),
        "</g>",
        f'<text x="24" y="210" font-family="{FONT}" font-size="12" fill="#A9BDC6">Launcher tile (72dp mask)</text>',
        # Circle mask on a dark home wallpaper panel
        '<rect x="184" y="56" width="140" height="132" rx="18" fill="#1B242C"/>',
        '<g clip-path="url(#circleClip)">',
        nested_art(opt, 206, 74, 96),
        "</g>",
        f'<text x="184" y="210" font-family="{FONT}" font-size="12" fill="#A9BDC6">Circle mask · dark home</text>',
        # Squircle mask on a light home wallpaper panel
        '<rect x="340" y="56" width="140" height="132" rx="18" fill="#D6E0E4"/>',
        '<g clip-path="url(#squircleClip)">',
        nested_art(opt, 342, 74, 96),
        "</g>",
        f'<text x="340" y="210" font-family="{FONT}" font-size="12" fill="#A9BDC6">Squircle mask · light home</text>',
        # Size ladder
        f'<text x="506" y="76" font-family="{FONT}" font-size="12" fill="#A9BDC6">96 · 72 · 54 · 40 px</text>',
    ]
    lens = [96, 72, 54, 40]
    xs = [506, 618, 706, 776]
    for n, x in zip(lens, xs):
        parts.append(
            f'<svg x="{x}" y="{f(170 - n)}" width="{n}" height="{n}" viewBox="18 18 72 72">'
            f"{background(opt)}{glyph(opt)}</svg>"
        )
        parts.append(
            f'<text x="{f(x + n / 2)}" y="190" text-anchor="middle" font-family="{FONT}" '
            f'font-size="11" fill="#7E95A0">{n}</text>'
        )
    # Monochrome themed icon previews
    parts.append(f'<text x="820" y="76" font-family="{FONT}" font-size="12" fill="#A9BDC6">Monochrome (themed)</text>')
    parts.append(mono_pill(opt, 820, 88, 166, 46, "#E3ECEC", "#1A3A3B"))
    parts.append(mono_pill(opt, 820, 146, 166, 46, "#1D2830", "#D7E3E4"))
    parts.append(f'<text x="820" y="210" font-family="{FONT}" font-size="11" fill="#7E95A0">light · dark launcher tint</text>')
    parts.append("</svg>")
    return "".join(parts), W, H


def write_option_sheet(opt: str) -> pathlib.Path:
    svg, w, h = option_sheet_svg(opt)
    meta = OPTIONS[opt]
    svg_path = HERE / f"{meta['file']}-sheet.svg"
    png_path = HERE / f"{meta['file']}-sheet.png"
    svg_path.write_text(svg)
    subprocess.run(["rsvg-convert", "-w", str(w), "-h", str(h), "-o", str(png_path), str(svg_path)], check=True)
    return png_path


def write_comparison() -> pathlib.Path:
    W, H = 1020, 4 * 248 + 10
    inner = option_sheet_svg("A")[0]
    # Strip the outer <svg> wrapper of each per-option sheet and stack them.
    rows = []
    for i, opt in enumerate("ABCD"):
        s = option_sheet_svg(opt)[0]
        body = s.split(">", 1)[1].rsplit("</svg>", 1)[0]
        # make gradient/clip ids unique per row
        body = body.replace("bgA", f"bgA{i}").replace("glowA", f"glowA{i}")
        body = body.replace("bgB", f"bgB{i}").replace("glowB", f"glowB{i}")
        body = body.replace("bgC", f"bgC{i}").replace("glowC", f"glowC{i}")
        body = body.replace("heroClip", f"heroClip{i}").replace("circleClip", f"circleClip{i}")
        body = body.replace("squircleClip", f"squircleClip{i}")
        rows.append(f'<svg x="0" y="{i * 248}" width="1020" height="248" viewBox="0 0 1020 248">{body}</svg>')
        defs_i = (
            defs(opt).replace("bgA", f"bgA{i}").replace("glowA", f"glowA{i}")
            .replace("bgB", f"bgB{i}").replace("glowB", f"glowB{i}")
            .replace("bgC", f"bgC{i}").replace("glowC", f"glowC{i}")
        )
        rows.insert(
            len(rows) - 1,
            f'<defs>{defs_i}'
            f'<clipPath id="heroClip{i}"><rect x="24" y="56" width="132" height="132" rx="34"/></clipPath>'
            f'<clipPath id="circleClip{i}"><circle cx="254" cy="122" r="48"/></clipPath>'
            f'<clipPath id="squircleClip{i}"><rect x="342" y="74" width="96" height="96" rx="28"/></clipPath>'
            "</defs>",
        )
    inner = ""
    svg = (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">'
        f'<rect width="100%" height="100%" fill="#0E1317"/>' + inner + "".join(rows) + "</svg>"
    )
    svg_path = HERE / "00-comparison.svg"
    png_path = HERE / "00-comparison.png"
    svg_path.write_text(svg)
    subprocess.run(["rsvg-convert", "-w", str(W), "-h", str(H), "-o", str(png_path), str(svg_path)], check=True)
    return png_path


# --------------------------------------------------------------------------- structural verification

def read_png_rgba(path: pathlib.Path) -> tuple[int, int, bytes, int]:
    data = path.read_bytes()
    assert data[:8] == b"\x89PNG\r\n\x1a\n"
    pos = 8
    idat = b""
    w = h = ctype = 0
    while pos < len(data):
        ln = struct.unpack(">I", data[pos:pos + 4])[0]
        typ = data[pos + 4:pos + 8]
        chunk = data[pos + 8:pos + 8 + ln]
        pos += 12 + ln
        if typ == b"IHDR":
            w, h, depth, ctype, comp, filt, interlace = struct.unpack(">IIBBBBB", chunk)
            assert depth == 8 and interlace == 0
        elif typ == b"IDAT":
            idat += chunk
        elif typ == b"IEND":
            break
    ch = {0: 1, 2: 3, 4: 2, 6: 4}[ctype]
    raw = zlib.decompress(idat)
    stride = w * ch
    out = bytearray(h * stride)
    prev = bytearray(stride)
    p = 0
    for y in range(h):
        ft = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        if ft == 1:
            for i in range(ch, stride):
                line[i] = (line[i] + line[i - ch]) & 255
        elif ft == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 255
        elif ft == 3:
            for i in range(stride):
                a = line[i - ch] if i >= ch else 0
                line[i] = (line[i] + ((a + prev[i]) >> 1)) & 255
        elif ft == 4:
            for i in range(stride):
                a = line[i - ch] if i >= ch else 0
                b = prev[i]
                c = prev[i - ch] if i >= ch else 0
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 255
        out[y * stride:(y + 1) * stride] = line
        prev = line
    return w, h, bytes(out), ch


def check_safe_zone(opt: str) -> float:
    """Rasterise the glyph alone at 6x and measure max ink radius from (54,54)."""
    svg = (
        '<svg xmlns="http://www.w3.org/2000/svg" width="648" height="648" viewBox="0 0 108 108">'
        + glyph(opt)
        + "</svg>"
    )
    sp = HERE / f"_glyph-{opt}.svg"
    pp = HERE / f"_glyph-{opt}.png"
    sp.write_text(svg)
    subprocess.run(["rsvg-convert", "-w", "648", "-h", "648", "-o", str(pp), str(sp)], check=True)
    w, h, buf, ch = read_png_rgba(pp)
    assert w == h == 648
    if ch not in (2, 4):
        raise RuntimeError(f"expected alpha channel, got {ch}")
    max_r = 0.0
    ink = 0
    for y in range(h):
        row = y * w * ch
        for x in range(w):
            a = buf[row + x * ch + ch - 1]
            if a > 16:
                ink += 1
                dx = (x + 0.5) / 6.0 - 54.0
                dy = (y + 0.5) / 6.0 - 54.0
                r = math.hypot(dx, dy)
                if r > max_r:
                    max_r = r
    sp.unlink(missing_ok=True)
    pp.unlink(missing_ok=True)
    print(f"  {opt}: glyph ink={ink} px(6x), max radius from centre = {max_r:.2f} (safe limit 33.00)")
    assert max_r <= 33.0, f"{opt} glyph exceeds adaptive safe circle: {max_r:.2f}"
    return max_r


def ascii_map(png: pathlib.Path, cols: int = 48) -> None:
    w, h, buf, ch = read_png_rgba(png)
    rows = max(1, round(cols * h / w * 0.5))
    ramp = " .:-=+*#%@"
    print(f"  ASCII luminance map ({cols}x{rows}) of {png.name}:")
    for ry in range(rows):
        line = []
        y = int((ry + 0.5) * h / rows)
        for rx in range(cols):
            x = int((rx + 0.5) * w / cols)
            i = (y * w + x) * ch
            r, g, b = buf[i], buf[i + 1], buf[i + 2]
            lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
            line.append(ramp[min(len(ramp) - 1, int(lum * (len(ramp) - 1)))])
        print("    " + "".join(line))


def main() -> None:
    print("AuthX icon concepts — 108x108 adaptive viewport (centre 54,54; safe r=33)")
    for opt, meta in OPTIONS.items():
        print(f"Option {opt} — {meta['name']} ({meta['tag']})")
        m = write_master(opt)
        sheet = write_option_sheet(opt)
        r = check_safe_zone(opt)
        ascii_map(sheet, cols=100)
        print(f"  wrote {m.name}, {sheet.name} (max safe radius {r:.2f})")
    comp = write_comparison()
    print(f"wrote {comp.name}")


if __name__ == "__main__":
    main()
