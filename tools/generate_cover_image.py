#!/usr/bin/env python3
"""Generate the 1280x720 CodinGame cover image matching the updated Guessline viewer graphics."""
from __future__ import annotations

import argparse
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

from generate_statement_diagrams import (
    AMBER,
    BG_DARK,
    BLUE_FILL,
    BLUE_SOFT,
    CRACK_CRIT,
    EMERALD,
    FRAME_BG,
    FRAME_BORDER,
    GOLD,
    RED_FILL,
    RED_SOFT,
    SKY,
    SLATE_LIGHT,
    TILE_A,
    TILE_B,
    TILE_STROKE,
    WHITE,
    blend_rgb,
    draw_pill,
    get_font,
    load_icon,
)

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_OUT = ROOT.parent / "guessline-archives" / "Guessline-CodinGame-Cover.png"


def make_gradient_bg(w: int, h: int) -> Image.Image:
    img = Image.new("RGB", (w, h), BG_DARK)
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse((540, -60, 1340, 760), fill=(37, 99, 235, 34))
    gd.ellipse((780, 180, 1320, 740), fill=(16, 185, 129, 22))
    glow = glow.filter(ImageFilter.GaussianBlur(radius=90))
    return Image.alpha_composite(img.convert("RGBA"), glow).convert("RGB")


def render_board_card() -> Image.Image:
    # Rules-legal 6x6 position matching the CodinGame viewer:
    # Blue just captured (2, 2) with 2 2 H -> (2, 2) locked, Cross-Healed (3, 2), Protected Row 2 (Free Move).
    n = 6
    cell = 136
    board_px = n * cell
    pad_l, pad_t, pad_r, pad_b = 24, 24, 152, 114
    w = pad_l + board_px + pad_r
    h = pad_t + board_px + pad_b

    canvas = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    draw = ImageDraw.Draw(canvas)
    bx, by = pad_l, pad_t

    # Board frame
    draw.rounded_rectangle(
        (bx - 14, by - 14, bx + board_px + 14, by + board_px + 14),
        radius=26,
        fill=FRAME_BG + (255,),
        outline=FRAME_BORDER + (255,),
        width=5,
    )

    # Tiles (Row 2 is Protected Line from the capture at (2, 2) H)
    protected_row = 2
    for y in range(n):
        for x in range(n):
            tx, ty = bx + x * cell, by + y * cell
            fill = TILE_A if ((x + y) & 1) == 0 else TILE_B
            stroke = TILE_STROKE
            sw = 3
            if y == protected_row:
                fill = blend_rgb(fill, EMERALD, 0.16)
            draw.rounded_rectangle(
                (tx + 4, ty + 4, tx + cell - 4, ty + cell - 4),
                radius=13,
                fill=fill + (255,),
                outline=stroke + (255,),
                width=sw,
            )

    # Emerald Protected Line highlight around Row 2
    draw.rounded_rectangle(
        (bx + 4, by + protected_row * cell + 4, bx + board_px - 4, by + (protected_row + 1) * cell - 4),
        radius=15,
        outline=EMERALD + (245,),
        width=7,
    )

    pieces = {
        (1, 0): {"side": "R", "hidden": True, "clue": "H"},
        (2, 0): {"side": "B"},
        (3, 0): {"side": "R"},
        (4, 0): {"side": "R", "locked": True},
        (5, 0): {"side": "R", "locked": True},
        (2, 1): {"side": "B", "cracks": 2},
        (4, 1): {"side": "B", "hidden": True, "clue": "V"},
        (5, 1): {"side": "B", "hidden": True, "clue": "V"},
        (1, 2): {"side": "R", "cracks": 1},
        (2, 2): {"side": "B", "locked": True, "target": True},
        (3, 2): {"side": "B", "healed": True},
        (4, 2): {"side": "B", "hidden": True, "clue": "V"},
        (5, 2): {"side": "B", "hidden": True, "clue": "V"},
        (3, 3): {"side": "R"},
        (2, 4): {"side": "B", "hidden": True, "clue": "H"},
        (3, 4): {"side": "R", "hidden": True, "clue": "H"},
        (4, 4): {"side": "B", "hidden": True, "clue": "V"},
        (5, 4): {"side": "B", "hidden": True, "clue": "V"},
        (1, 5): {"side": "R", "hidden": True, "clue": "H"},
        (2, 5): {"side": "R", "cracks": 1},
        (3, 5): {"side": "R", "hidden": True, "clue": "H"},
        (4, 5): {"side": "B", "cracks": 1},
        (5, 5): {"side": "B", "cracks": 2},
    }

    pad = 12
    glyph_font = get_font(60, bold=True)
    clue_font = get_font(24, bold=True)
    crack_font = get_font(25, bold=True)

    for (x, y), p in pieces.items():
        tx, ty = bx + x * cell, by + y * cell
        px0, py0, px1, py1 = tx + pad, ty + pad, tx + cell - pad, ty + cell - pad
        side = p["side"]
        hidden = p.get("hidden", False)
        locked = p.get("locked", False)
        cracks = p.get("cracks", 0)
        healed = p.get("healed", False)

        fill = (BLUE_SOFT if hidden else BLUE_FILL) if side == "B" else (RED_SOFT if hidden else RED_FILL)
        border = GOLD if locked else (AMBER if hidden else WHITE)
        bw = 7 if locked else (4 if not hidden else 3)
        alpha = 200 if hidden else 255

        # Solid borders matching BoardView.java
        draw.rounded_rectangle(
            (px0, py0, px1, py1),
            radius=15,
            fill=fill + (alpha,),
            outline=border + (255,),
            width=bw,
        )

        glyph = "X" if side == "B" else "O"
        gy_off = -15 if (locked or cracks > 0) else -1
        draw.text((tx + cell // 2, ty + cell // 2 + gy_off), glyph, font=glyph_font, fill=WHITE + (255,), anchor="mm")

        if hidden and p.get("clue"):
            draw.text(
                (px0 + 9, py0 + 6),
                p["clue"],
                font=clue_font,
                fill=AMBER + (255,),
                stroke_width=3,
                stroke_fill=BG_DARK + (255,),
                anchor="lt",
            )

        crack_bot = py1 - 36
        if cracks >= 1:
            draw.line((px0 + 10, py0 + 10, px1 - 10, crack_bot), fill=AMBER + (235,), width=5)
        if cracks >= 2:
            draw.line((px1 - 10, py0 + 10, px0 + 10, crack_bot), fill=CRACK_CRIT + (245,), width=5)

        if locked:
            lock_px = 36
            icon = load_icon("icon_lock.png", lock_px)
            canvas.alpha_composite(icon, (tx + cell // 2 - lock_px // 2, py1 - lock_px - 5))
        elif cracks == 2:
            draw.text(
                (tx + cell // 2, py1 - 16),
                "2/3",
                font=crack_font,
                fill=CRACK_CRIT + (255,),
                stroke_width=4,
                stroke_fill=BG_DARK + (255,),
                anchor="mm",
            )
        elif cracks == 1:
            draw.text(
                (tx + cell // 2, py1 - 16),
                "1/3",
                font=crack_font,
                fill=AMBER + (255,),
                stroke_width=4,
                stroke_fill=BG_DARK + (255,),
                anchor="mm",
            )

        if p.get("target"):
            draw.rounded_rectangle(
                (tx + 6, ty + 6, tx + cell - 6, ty + cell - 6),
                radius=13,
                outline=WHITE + (255,),
                width=5,
            )

        if healed:
            draw.rounded_rectangle(
                (tx + 6, ty + 6, tx + cell - 6, ty + cell - 6),
                radius=13,
                outline=EMERALD + (255,),
                width=5,
            )
            hl_px = 36
            icon = load_icon("icon_heal.png", hl_px)
            canvas.alpha_composite(icon, (px1 - hl_px + 4, py0 - 4))

    # Row clue pills side-by-side to the right (matching BoardOverlays.java: Blue left, Red right)
    pill_w, pill_h = 58, 38
    pill_font = get_font(23, bold=True)
    row_clues = {
        0: [(1, "H1", RED_FILL)],
        4: [(0, "H1", BLUE_FILL), (1, "H1", RED_FILL)],
        5: [(1, "H2", RED_FILL)],
    }
    for row_idx, items in row_clues.items():
        cy = by + row_idx * cell + cell // 2
        for slot, txt, col in items:
            rx = bx + board_px + 20 + slot * (pill_w + 7)
            ry = cy - pill_h // 2
            draw.rounded_rectangle(
                (rx, ry, rx + pill_w, ry + pill_h),
                radius=10,
                fill=col + (242,),
                outline=SLATE_LIGHT + (115,),
                width=2,
            )
            draw.text((rx + pill_w // 2, cy), txt, font=pill_font, fill=WHITE + (255,), anchor="mm")

    # Column clue pills below the board (matching BoardOverlays.java: Blue top row, Red bottom row)
    col_clues = {
        4: [(0, "V3", BLUE_FILL)],
        5: [(0, "V3", BLUE_FILL)],
    }
    for col_idx, items in col_clues.items():
        cx = bx + col_idx * cell + cell // 2
        for slot, txt, col in items:
            px0 = cx - pill_w // 2
            py0 = by + board_px + 22 + slot * (pill_h + 7)
            draw.rounded_rectangle(
                (px0, py0, px0 + pill_w, py0 + pill_h),
                radius=10,
                fill=col + (242,),
                outline=SLATE_LIGHT + (115,),
                width=2,
            )
            draw.text((cx, py0 + pill_h // 2), txt, font=pill_font, fill=WHITE + (255,), anchor="mm")

    return canvas


def draw_feature_pill(
    img: Image.Image,
    draw: ImageDraw.ImageDraw,
    x: int,
    y: int,
    text: str,
    icon_name: str | None = None,
    glyph_prefix: str | None = None,
    accent: tuple[int, int, int] = SKY,
) -> int:
    font = get_font(17, bold=True)
    bbox = draw.textbbox((0, 0), text, font=font)
    tw = bbox[2] - bbox[0]
    icon_space = 30 if (icon_name or glyph_prefix) else 0
    w = 18 + icon_space + tw + 18
    h = 44
    draw.rounded_rectangle(
        (x, y, x + w, y + h),
        radius=12,
        fill=(17, 28, 49),
        outline=(44, 62, 92),
        width=2,
    )
    cy = y + h // 2
    if icon_name:
        ic = load_icon(icon_name, 24)
        img.paste(ic, (x + 13, cy - 12), ic)
    elif glyph_prefix:
        draw.text((x + 24, cy), glyph_prefix, font=get_font(20, bold=True), fill=accent, anchor="mm")
    draw.text((x + 15 + icon_space, cy), text, font=font, fill=WHITE, anchor="lm")
    return x + w


def generate_cover(out_path: Path) -> None:
    w, h = 1280, 720
    img = make_gradient_bg(w, h)
    draw = ImageDraw.Draw(img)

    # Left typography & feature pills (cleanly inside x = 56..570)
    lx = 56
    draw_pill(
        draw,
        lx + 144,
        172,
        "2-PLAYER BOT STRATEGY",
        fill=(24, 30, 44),
        text_color=AMBER,
        font_size=17,
        pad_x=18,
        pad_y=9,
        outline=(120, 92, 36),
    )

    draw.text((lx, 260), "GUESSLINE", font=get_font(70, bold=True), fill=WHITE, anchor="lm")

    sub_font = get_font(23, bold=False)
    lines = [
        "Hide pieces behind directional line clues,",
        "trade direction switches for shields, and",
        "race to complete a full row or column.",
    ]
    for i, line in enumerate(lines):
        draw.text((lx, 338 + i * 35), line, font=sub_font, fill=SLATE_LIGHT, anchor="lm")

    end1 = draw_feature_pill(img, draw, lx, 470, "Hidden Line Clues", glyph_prefix="↔", accent=AMBER)
    draw_feature_pill(img, draw, end1 + 12, 470, "3-Hit Sealed Captures", icon_name="icon_lock.png")
    end2 = draw_feature_pill(img, draw, lx, 528, "Cross-Heal", icon_name="icon_heal.png")
    draw_feature_pill(img, draw, end2 + 12, 528, "Shields & Protected Lines", icon_name="icon_protected.png")

    board_hi = render_board_card()
    target_h = 610
    target_w = round(board_hi.width * target_h / board_hi.height)
    board_scaled = board_hi.resize((target_w, target_h), Image.Resampling.LANCZOS)
    board_rot = board_scaled.rotate(2.0, resample=Image.Resampling.BICUBIC, expand=True)

    shadow_alpha = board_rot.split()[3].filter(ImageFilter.GaussianBlur(radius=18))
    shadow = Image.new("RGBA", board_rot.size, (0, 0, 0, 140))
    shadow.putalpha(shadow_alpha)

    bx = w - board_rot.width - 14
    by = (h - board_rot.height) // 2 + 12
    base_rgba = img.convert("RGBA")
    base_rgba.alpha_composite(shadow, (bx + 6, by + 12))
    base_rgba.alpha_composite(board_rot, (bx, by))

    out_path.parent.mkdir(parents=True, exist_ok=True)
    base_rgba.convert("RGB").save(out_path, format="PNG", optimize=True)
    print(f"Cover image saved: {out_path} ({w}x{h}, {out_path.stat().st_size} B)")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", type=Path, default=DEFAULT_OUT)
    args = parser.parse_args()
    generate_cover(args.out)


if __name__ == "__main__":
    main()
