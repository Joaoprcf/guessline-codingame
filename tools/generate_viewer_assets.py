#!/usr/bin/env python3
"""Generate crisp, anti-aliased RGBA icon sprites for the CodinGame viewer."""
from __future__ import annotations

from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
ASSETS_DIR = ROOT / "src/main/resources/view/assets"

BG_DARK = (11, 18, 32, 235)
WHITE = (248, 250, 252, 255)
GOLD = (245, 158, 11, 255)
AMBER = (251, 191, 36, 255)
GOLD_LIGHT = (254, 240, 138, 255)
SKY = (56, 189, 248, 255)
SKY_DARK = (14, 116, 144, 255)
SKY_LIGHT = (186, 230, 253, 255)
EMERALD = (16, 185, 129, 255)
EMERALD_BRIGHT = (52, 211, 153, 255)
EMERALD_DARK = (6, 95, 70, 255)


def render_ss(draw_fn, out_path: Path, size: int = 64, ss: int = 4) -> int:
    s = size * ss
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    draw_fn(draw, s)
    final = img.resize((size, size), Image.Resampling.LANCZOS)
    final.save(out_path, format="PNG", optimize=True)
    return out_path.stat().st_size


def draw_lock(draw: ImageDraw.ImageDraw, s: int) -> None:
    # Dark circular/rounded backing for high contrast on both blue & red pieces.
    pad = round(s * 0.06)
    draw.rounded_rectangle(
        (pad, pad, s - pad, s - pad),
        radius=round(s * 0.24),
        fill=(11, 18, 32, 225),
        outline=AMBER,
        width=max(4, round(s * 0.045)),
    )
    # Padlock shackle (top arch)
    cx = s // 2
    sh_w = round(s * 0.34)
    sh_top = round(s * 0.20)
    sh_bot = round(s * 0.50)
    sh_lw = max(6, round(s * 0.085))
    draw.arc(
        (cx - sh_w // 2, sh_top, cx + sh_w // 2, sh_top + sh_w),
        start=180,
        end=360,
        fill=AMBER,
        width=sh_lw,
    )
    left_x = cx - sh_w // 2 + sh_lw // 2
    right_x = cx + sh_w // 2 - sh_lw // 2
    arch_mid_y = sh_top + sh_w // 2
    draw.line((left_x, arch_mid_y, left_x, sh_bot), fill=AMBER, width=sh_lw)
    draw.line((right_x, arch_mid_y, right_x, sh_bot), fill=AMBER, width=sh_lw)

    # Padlock body
    bw = round(s * 0.52)
    bh = round(s * 0.34)
    by0 = round(s * 0.46)
    draw.rounded_rectangle(
        (cx - bw // 2, by0, cx + bw // 2, by0 + bh),
        radius=round(s * 0.07),
        fill=AMBER,
        outline=GOLD_LIGHT,
        width=max(2, round(s * 0.02)),
    )
    # Keyhole
    kr = round(s * 0.055)
    ky = by0 + round(bh * 0.42)
    draw.ellipse((cx - kr, ky - kr, cx + kr, ky + kr), fill=(11, 18, 32, 255))
    kw = max(4, round(s * 0.05))
    draw.rectangle((cx - kw // 2, ky, cx + kw // 2, by0 + round(bh * 0.78)), fill=(11, 18, 32, 255))


def _shield_polygon(cx: int, cy: int, r: int) -> list[tuple[int, int]]:
    return [
        (cx, cy - r),
        (cx + round(r * 0.84), cy - round(r * 0.56)),
        (cx + round(r * 0.76), cy + round(r * 0.22)),
        (cx, cy + r),
        (cx - round(r * 0.76), cy + round(r * 0.22)),
        (cx - round(r * 0.84), cy - round(r * 0.56)),
    ]


def draw_shield(draw: ImageDraw.ImageDraw, s: int) -> None:
    cx, cy = s // 2, s // 2
    outer = _shield_polygon(cx, cy, round(s * 0.43))
    inner = _shield_polygon(cx, cy, round(s * 0.34))
    draw.polygon(outer, fill=BG_DARK)
    draw.polygon(inner, fill=SKY)
    # Left highlight facet for crisp visual depth
    left_facet = [
        inner[0],
        (cx, inner[3][1]),
        inner[4],
        inner[5],
    ]
    draw.polygon(left_facet, fill=SKY_LIGHT)
    # White shield rim
    rim = _shield_polygon(cx, cy, round(s * 0.36))
    draw.line(rim + [rim[0]], fill=WHITE, width=max(4, round(s * 0.05)), joint="curve")


def draw_protected(draw: ImageDraw.ImageDraw, s: int) -> None:
    cx, cy = s // 2, s // 2
    outer = _shield_polygon(cx, cy, round(s * 0.43))
    inner = _shield_polygon(cx, cy, round(s * 0.34))
    draw.polygon(outer, fill=BG_DARK)
    draw.polygon(inner, fill=EMERALD)
    left_facet = [
        inner[0],
        (cx, inner[3][1]),
        inner[4],
        inner[5],
    ]
    draw.polygon(left_facet, fill=EMERALD_BRIGHT)
    # Three crisp square cells along a line inside the shield (reads unmistakably as "Protected Line")
    sq = round(s * 0.115)
    gap = round(s * 0.04)
    cy_row = cy - round(s * 0.02)
    for k in (-1, 0, 1):
        sx = cx + k * (sq + gap)
        draw.rounded_rectangle(
            (sx - sq // 2, cy_row - sq // 2, sx + sq // 2, cy_row + sq // 2),
            radius=max(2, round(s * 0.02)),
            fill=WHITE,
            outline=EMERALD_DARK,
            width=max(2, round(s * 0.015)),
        )
    rim = _shield_polygon(cx, cy, round(s * 0.36))
    draw.line(rim + [rim[0]], fill=WHITE, width=max(4, round(s * 0.05)), joint="curve")


def draw_heal(draw: ImageDraw.ImageDraw, s: int) -> None:
    pad = round(s * 0.08)
    draw.ellipse(
        (pad, pad, s - pad, s - pad),
        fill=(11, 18, 32, 235),
        outline=EMERALD_BRIGHT,
        width=max(4, round(s * 0.055)),
    )
    cx, cy = s // 2, s // 2
    arm = round(s * 0.27)
    thick = round(s * 0.16)
    r = round(s * 0.04)
    draw.rounded_rectangle((cx - thick // 2, cy - arm, cx + thick // 2, cy + arm), radius=r, fill=EMERALD_BRIGHT)
    draw.rounded_rectangle((cx - arm, cy - thick // 2, cx + arm, cy + thick // 2), radius=r, fill=EMERALD_BRIGHT)


def main() -> None:
    ASSETS_DIR.mkdir(parents=True, exist_ok=True)
    jobs = [
        ("icon_lock.png", draw_lock),
        ("icon_shield.png", draw_shield),
        ("icon_protected.png", draw_protected),
        ("icon_heal.png", draw_heal),
    ]
    total = 0
    for name, fn in jobs:
        out = ASSETS_DIR / name
        sz = render_ss(fn, out, size=64, ss=4)
        total += sz
        print(f"{name:20s}  64x64  {sz:5d} B")
    print(f"TOTAL icon sprites: {len(jobs)} files, {total} B")


if __name__ == "__main__":
    main()
