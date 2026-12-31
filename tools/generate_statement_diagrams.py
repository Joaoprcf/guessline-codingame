#!/usr/bin/env python3
"""Generate crisp, viewer-matched statement diagrams and sync CodinGame CDN SHA-256 URLs."""
from __future__ import annotations

import hashlib
import json
import math
import re
import subprocess
from functools import lru_cache
from pathlib import Path
from typing import Any

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS_DIR = ROOT / "src/main/resources/view/assets"
CDN_BASE = "https://cdn-games.codingame.com/community/2638020-1797695232680/"

# Exact palette from BoardView.java / BoardOverlays.java / ViewerController.java.
BG_DARK = (11, 18, 32)
FRAME_BG = (15, 23, 42)
FRAME_BORDER = (51, 65, 85)
TILE_A = (22, 34, 56)
TILE_B = (26, 40, 66)
TILE_STROKE = (41, 58, 86)
BLUE_FILL = (37, 99, 235)
BLUE_SOFT = (30, 64, 175)
RED_FILL = (220, 38, 38)
RED_SOFT = (153, 27, 27)
GOLD = (245, 158, 11)
AMBER = (251, 191, 36)
CRACK_CRIT = (249, 115, 22)
EMERALD = (16, 185, 129)
SKY = (56, 189, 248)
WHITE = (248, 250, 252)
SLATE_LIGHT = (203, 213, 225)
MUTED = (148, 163, 184)


@lru_cache(maxsize=None)
def _font_path(family: str) -> str:
    return subprocess.check_output(["fc-match", "-f", "%{file}", family], text=True).strip()


@lru_cache(maxsize=None)
def get_font(size: int, bold: bool = True) -> ImageFont.FreeTypeFont:
    family = "DejaVu Sans:style=Bold" if bold else "DejaVu Sans"
    return ImageFont.truetype(_font_path(family), size)


def blend_rgb(base: tuple[int, int, int], tint: tuple[int, int, int], alpha: float) -> tuple[int, int, int]:
    return tuple(round(b * (1.0 - alpha) + t * alpha) for b, t in zip(base, tint))


def draw_dashed_rect(
    draw: ImageDraw.ImageDraw,
    box: tuple[int, int, int, int],
    color: tuple[int, int, int],
    width: int = 4,
    dash: int = 12,
    gap: int = 8,
) -> None:
    x0, y0, x1, y1 = box
    for x in range(x0, x1, dash + gap):
        ex = min(x + dash, x1)
        draw.line((x, y0, ex, y0), fill=color, width=width)
        draw.line((x, y1, ex, y1), fill=color, width=width)
    for y in range(y0, y1, dash + gap):
        ey = min(y + dash, y1)
        draw.line((x0, y, x0, ey), fill=color, width=width)
        draw.line((x1, y, x1, ey), fill=color, width=width)


def draw_shield_icon(
    draw: ImageDraw.ImageDraw,
    cx: int,
    cy: int,
    r: int,
    fill: tuple[int, int, int],
    outline: tuple[int, int, int] = WHITE,
) -> None:
    pts = [
        (cx, cy - r),
        (cx + int(r * 0.85), cy - int(r * 0.55)),
        (cx + int(r * 0.72), cy + int(r * 0.25)),
        (cx, cy + r),
        (cx - int(r * 0.72), cy + int(r * 0.25)),
        (cx - int(r * 0.85), cy - int(r * 0.55)),
    ]
    draw.polygon(pts, fill=fill, outline=outline)
    draw.line(pts + [pts[0]], fill=outline, width=max(2, r // 7), joint="curve")


def draw_arrow(
    draw: ImageDraw.ImageDraw,
    x0: int,
    y0: int,
    x1: int,
    y1: int,
    color: tuple[int, int, int],
    width: int = 4,
    head: int = 11,
) -> None:
    draw.line((x0, y0, x1, y1), fill=color, width=width)
    ang = math.atan2(y1 - y0, x1 - x0)
    for delta in (2.55, -2.55):
        hx = x1 + round(head * math.cos(ang + delta))
        hy = y1 + round(head * math.sin(ang + delta))
        draw.line((x1, y1, hx, hy), fill=color, width=width)


def draw_pill(
    draw: ImageDraw.ImageDraw,
    cx: int,
    cy: int,
    text: str,
    fill: tuple[int, int, int],
    text_color: tuple[int, int, int] = WHITE,
    font_size: int = 24,
    pad_x: int = 14,
    pad_y: int = 7,
    outline: tuple[int, int, int] | None = None,
) -> tuple[int, int, int, int]:
    f = get_font(font_size, bold=True)
    bbox = draw.textbbox((0, 0), text, font=f)
    tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
    w, h = tw + 2 * pad_x, th + 2 * pad_y
    box = (cx - w // 2, cy - h // 2, cx + w // 2, cy + h // 2)
    draw.rounded_rectangle(box, radius=min(12, h // 2), fill=fill, outline=outline, width=2 if outline else 0)
    draw.text((cx, cy), text, font=f, fill=text_color, anchor="mm")
    return box


@lru_cache(maxsize=None)
def load_icon(name: str, px: int) -> Image.Image:
    icon = Image.open(ASSETS_DIR / name).convert("RGBA")
    return icon.resize((px, px), Image.Resampling.LANCZOS)


def paste_icon(img: Image.Image, name: str, cx: int, cy: int, px: int) -> None:
    icon = load_icon(name, px)
    img.paste(icon, (cx - px // 2, cy - px // 2), icon)


def draw_board(
    img: Image.Image,
    draw: ImageDraw.ImageDraw,
    bx: int,
    by: int,
    n: int,
    cell: int,
    *,
    pieces: dict[tuple[int, int], dict[str, Any]] | None = None,
    forced: tuple[str, int, bool] | None = None,  # ("H"|"V", coord, shielded_block)
    protected: tuple[str, int] | None = None,  # ("H"|"V", coord)
    row_clues: dict[int, tuple[int, str]] | None = None,  # row -> (count, "R"|"B")
    col_clues: dict[int, tuple[int, str]] | None = None,  # col -> (count, "R"|"B")
    show_cell_coords: bool = False,
    highlight_origin: bool = False,
    show_axis_arrows: bool = False,
    target_cell: tuple[int, int] | None = None,
    healed_cells: set[tuple[int, int]] | None = None,
    forbidden_cell: tuple[int, int] | None = None,
) -> None:
    pieces = pieces or {}
    row_clues = row_clues or {}
    col_clues = col_clues or {}
    healed_cells = healed_cells or set()

    board_px = n * cell
    draw.rounded_rectangle(
        (bx - 10, by - 10, bx + board_px + 10, by + board_px + 10),
        radius=16,
        fill=FRAME_BG,
        outline=FRAME_BORDER,
        width=3,
    )

    axis_font = get_font(28 if n <= 4 else 24, bold=True)
    for i in range(n):
        cx = bx + i * cell + cell // 2
        cy = by + i * cell + cell // 2
        draw.text((cx, by - 28), str(i), font=axis_font, fill=SLATE_LIGHT, anchor="mm")
        draw.text((bx - 28, cy), str(i), font=axis_font, fill=SLATE_LIGHT, anchor="mm")

    if show_axis_arrows:
        lbl_font = get_font(28, bold=True)
        draw.text((bx + board_px // 2 - 42, by - 64), "x", font=lbl_font, fill=SKY, anchor="mm")
        draw_arrow(draw, bx + board_px // 2 - 18, by - 64, bx + board_px // 2 + 48, by - 64, SKY, width=4, head=11)
        draw.text((bx - 64, by + board_px // 2 - 42), "y", font=lbl_font, fill=AMBER, anchor="mm")
        draw_arrow(draw, bx - 64, by + board_px // 2 - 18, bx - 64, by + board_px // 2 + 48, AMBER, width=4, head=11)

    coord_font = get_font(26 if n <= 4 else 22, bold=True)
    glyph_font = get_font(int(cell * 0.48), bold=True)
    badge_font = get_font(max(18, int(cell * 0.175)), bold=True)
    small_font = get_font(max(16, int(cell * 0.155)), bold=True)

    # Tiles
    for y in range(n):
        for x in range(n):
            tx, ty = bx + x * cell, by + y * cell
            fill = TILE_A if ((x + y) & 1) == 0 else TILE_B
            stroke = TILE_STROKE
            sw = 2

            if forced is not None:
                fdir, fcoord, fblock = forced
                if (fdir == "H" and y == fcoord) or (fdir == "V" and x == fcoord):
                    fill = blend_rgb(fill, SKY if fblock else AMBER, 0.22)
            if protected is not None:
                pdir, pcoord = protected
                if (pdir == "H" and y == pcoord) or (pdir == "V" and x == pcoord):
                    fill = blend_rgb(fill, EMERALD, 0.22)
            if highlight_origin and x == 0 and y == 0:
                fill = blend_rgb(fill, SKY, 0.28)
                stroke = SKY
                sw = 4

            draw.rounded_rectangle(
                (tx + 3, ty + 3, tx + cell - 3, ty + cell - 3),
                radius=9,
                fill=fill,
                outline=stroke,
                width=sw,
            )

            if show_cell_coords:
                txt_col = WHITE if (highlight_origin and x == 0 and y == 0) else SLATE_LIGHT
                draw.text((tx + cell // 2, ty + cell // 2), f"({x},{y})", font=coord_font, fill=txt_col, anchor="mm")

    # Line overlays (Amber forced / Sky shielded / Emerald protected)
    if forced is not None:
        fdir, fcoord, fblock = forced
        col = SKY if fblock else GOLD
        if fdir == "H":
            box = (bx + 2, by + fcoord * cell + 2, bx + board_px - 2, by + (fcoord + 1) * cell - 2)
        else:
            box = (bx + fcoord * cell + 2, by + 2, bx + (fcoord + 1) * cell - 2, by + board_px - 2)
        draw.rounded_rectangle(box, radius=11, outline=col, width=5)

    if protected is not None:
        pdir, pcoord = protected
        if pdir == "H":
            box = (bx + 2, by + pcoord * cell + 2, bx + board_px - 2, by + (pcoord + 1) * cell - 2)
        else:
            box = (bx + pcoord * cell + 2, by + 2, bx + (pcoord + 1) * cell - 2, by + board_px - 2)
        draw.rounded_rectangle(box, radius=11, outline=EMERALD, width=6)

    # Pieces
    pad = max(9, cell // 11)
    for (x, y), p in pieces.items():
        tx, ty = bx + x * cell, by + y * cell
        px0, py0, px1, py1 = tx + pad, ty + pad, tx + cell - pad, ty + cell - pad
        side = p["side"]  # "B" or "R"
        hidden = p.get("hidden", False)
        cracks = p.get("cracks", 0)
        locked = p.get("locked", False)
        shielded_badge = p.get("shield", False)
        tag = p.get("tag")

        fill = (BLUE_SOFT if hidden else BLUE_FILL) if side == "B" else (RED_SOFT if hidden else RED_FILL)
        border = GOLD if locked else (AMBER if hidden else WHITE)
        bw = 6 if locked else 3

        if hidden:
            draw.rounded_rectangle((px0, py0, px1, py1), radius=12, fill=fill)
            draw_dashed_rect(draw, (px0 + 1, py0 + 1, px1 - 1, py1 - 1), AMBER, width=4, dash=10, gap=6)
        else:
            draw.rounded_rectangle((px0, py0, px1, py1), radius=12, fill=fill, outline=border, width=bw)

        glyph = "X" if side == "B" else "O"
        gy_off = -12 if locked else (-6 if (cracks > 0 or tag) else -1)
        draw.text((tx + cell // 2, ty + cell // 2 + gy_off), glyph, font=glyph_font, fill=WHITE, anchor="mm")

        if hidden and p.get("clue_dir"):
            draw.text((px0 + 8, py0 + 5), p["clue_dir"], font=badge_font, fill=AMBER, anchor="lt")

        if cracks >= 1:
            draw.line((px0 + 8, py0 + 8, px1 - 8, py1 - 8), fill=AMBER, width=max(4, cell // 24))
        if cracks >= 2:
            draw.line((px1 - 8, py0 + 8, px0 + 8, py1 - 8), fill=CRACK_CRIT, width=max(4, cell // 24))

        if locked:
            lock_px = max(24, int(cell * 0.27))
            paste_icon(img, "icon_lock.png", tx + cell // 2, py1 - lock_px // 2 - 4, lock_px)
        elif cracks == 2:
            draw.text((tx + cell // 2, py1 - 12), "2/3", font=small_font, fill=CRACK_CRIT, anchor="mm")
        elif cracks == 1:
            draw.text((tx + cell // 2, py1 - 12), "1/3", font=small_font, fill=AMBER, anchor="mm")
        elif tag:
            tag_col = p.get("tag_color", EMERALD)
            draw_pill(
                draw,
                tx + cell // 2,
                py1 - 11,
                tag,
                fill=FRAME_BG,
                text_color=tag_col,
                font_size=max(14, int(cell * 0.135)),
                pad_x=7,
                pad_y=3,
                outline=tag_col,
            )

        if shielded_badge:
            sh_px = max(24, int(cell * 0.28))
            paste_icon(img, "icon_shield.png", px1 - sh_px // 2 + 2, py0 + sh_px // 2 - 2, sh_px)

    # Target, heal, and Turn-1 forbidden rings
    if target_cell is not None:
        x, y = target_cell
        tx, ty = bx + x * cell, by + y * cell
        draw.rounded_rectangle((tx + 5, ty + 5, tx + cell - 5, ty + cell - 5), radius=10, outline=WHITE, width=4)

    for (x, y) in healed_cells:
        tx, ty = bx + x * cell, by + y * cell
        draw.rounded_rectangle((tx + 4, ty + 4, tx + cell - 4, ty + cell - 4), radius=10, outline=EMERALD, width=5)
        hl_px = max(24, int(cell * 0.26))
        paste_icon(img, "icon_heal.png", tx + cell - pad - hl_px // 2 + 2, ty + pad + hl_px // 2 - 2, hl_px)

    if forbidden_cell is not None:
        x, y = forbidden_cell
        tx, ty = bx + x * cell, by + y * cell
        draw_pill(
            draw,
            tx + cell // 2,
            ty + cell - 16,
            "SAFE T1",
            fill=(15, 23, 42),
            text_color=AMBER,
            font_size=max(14, cell // 7),
            pad_x=7,
            pad_y=3,
            outline=AMBER,
        )

    # Row / Col clue pills (colored by hidden piece owner, matching BoardOverlays.java!)
    for row_idx, (cnt, owner_side) in row_clues.items():
        cy = by + row_idx * cell + cell // 2
        cx = bx + board_px + 42
        col = RED_FILL if owner_side == "R" else BLUE_FILL
        draw_pill(draw, cx, cy, f"H{cnt}", fill=col, font_size=24 if n <= 4 else 21, pad_x=11, pad_y=6, outline=SLATE_LIGHT)

    for col_idx, (cnt, owner_side) in col_clues.items():
        cx = bx + col_idx * cell + cell // 2
        cy = by + board_px + 34
        col = RED_FILL if owner_side == "R" else BLUE_FILL
        draw_pill(draw, cx, cy, f"V{cnt}", fill=col, font_size=24 if n <= 4 else 21, pad_x=11, pad_y=6, outline=SLATE_LIGHT)


def save_optimized(img: Image.Image, path: Path, target_w: int | None = None, colors: int = 96) -> int:
    if target_w is not None and img.width != target_w:
        target_h = round(img.height * target_w / img.width)
        img = img.resize((target_w, target_h), Image.Resampling.LANCZOS)
    pal = img.convert("RGB").quantize(colors=colors, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE)
    pal.save(path, format="PNG", optimize=True)
    return path.stat().st_size


def gen_grid(n: int, out_path: Path) -> int:
    cell = 128 if n == 4 else 104
    margin_l, margin_t, margin_r, margin_b = 104, 102, 34, 34
    w = margin_l + n * cell + margin_r
    h = margin_t + n * cell + margin_b
    img = Image.new("RGB", (w, h), BG_DARK)
    draw = ImageDraw.Draw(img)
    draw_board(
        img,
        draw,
        margin_l,
        margin_t,
        n,
        cell,
        show_cell_coords=True,
        highlight_origin=True,
        show_axis_arrows=True,
    )
    return save_optimized(img, out_path, target_w=480 if n == 4 else 540, colors=64)


def gen_clues_views(out_path: Path) -> int:
    # Full-width 2-panel contrast: Red's View (Mover) vs Blue's View (Opponent) on 4x4.
    n, cell = 4, 104
    board_px = n * cell
    gap = 124
    left_x = 64
    right_x = left_x + board_px + gap
    top_y = 148
    w = right_x + board_px + 96
    h = top_y + board_px + 78
    img = Image.new("RGB", (w, h), BG_DARK)
    draw = ImageDraw.Draw(img)

    title_font = get_font(30, bold=True)
    sub_font = get_font(22, bold=False)
    cap_font = get_font(24, bold=True)

    draw.text((w // 2, 34), "Red plays 3 2 H  (hidden placement on Row 2)", font=title_font, fill=WHITE, anchor="mm")
    draw.text((left_x + board_px // 2, 86), "Red's View (Mover)", font=cap_font, fill=RED_FILL, anchor="mm")
    draw.text((right_x + board_px // 2, 86), "Blue's View (Opponent)", font=cap_font, fill=SKY, anchor="mm")

    # Red's View: sees Blue revealed X at (1,1) and own hidden O at (3,2).
    draw_board(
        img,
        draw,
        left_x,
        top_y,
        n,
        cell,
        pieces={
            (1, 1): {"side": "B"},
            (3, 2): {"side": "R", "hidden": True, "clue_dir": "H"},
        },
        forced=("H", 2, False),
    )

    # Center arrow between panels.
    mid_x0 = left_x + board_px + 24
    mid_x1 = right_x - 46
    mid_y = top_y + board_px // 2
    draw_arrow(draw, mid_x0, mid_y, mid_x1, mid_y, AMBER, width=5, head=14)

    # Blue's View: sees own X at (1,1), empty Row 2 with Amber highlight, and Red H1 pill!
    draw_board(
        img,
        draw,
        right_x,
        top_y,
        n,
        cell,
        pieces={
            (1, 1): {"side": "B"},
        },
        forced=("H", 2, False),
        row_clues={2: (1, "R")},
    )
    q_font = get_font(32, bold=True)
    for cx in range(n):
        qx = right_x + cx * cell + cell // 2
        qy = top_y + 2 * cell + cell // 2
        draw.text((qx, qy), "?", font=q_font, fill=AMBER, anchor="mm")

    draw.text(
        (w // 2, h - 32),
        "Blue sees rowClue[2] = 1 (H1) and must play on Row 2, without seeing (3, 2).",
        font=sub_font,
        fill=SLATE_LIGHT,
        anchor="mm",
    )
    return save_optimized(img, out_path, target_w=820, colors=64)


def gen_capture_rewards(out_path: Path) -> int:
    # Vertical Before / After on 4x4 with generous margins and crisp non-overlapping callouts.
    n, cell = 4, 114
    board_px = n * cell
    bx = 76
    rx = bx + board_px + 28
    w = rx + 266
    top_y = 104
    mid_gap = 148
    bot_y = top_y + board_px + mid_gap
    h = bot_y + board_px + 104
    img = Image.new("RGB", (w, h), BG_DARK)
    draw = ImageDraw.Draw(img)

    hdr_font = get_font(27, bold=True)
    note_font = get_font(23, bold=True)
    sub_font = get_font(21, bold=False)

    # BEFORE header & board
    draw.text((w // 2, 36), "BEFORE: Blue attacks Red O at (2, 1) with 2 1 H", font=hdr_font, fill=WHITE, anchor="mm")
    draw_board(
        img,
        draw,
        bx,
        top_y,
        n,
        cell,
        pieces={
            (2, 1): {"side": "R", "cracks": 2},
            (0, 1): {"side": "B", "cracks": 1},
            (2, 3): {"side": "B", "cracks": 2},
            (0, 3): {"side": "B", "cracks": 1},
        },
        target_cell=(2, 1),
    )

    # BEFORE side callouts
    draw.text((rx, top_y + cell + cell // 2 - 22), "Target (2, 1):", font=note_font, fill=CRACK_CRIT, anchor="lm")
    draw.text((rx, top_y + cell + cell // 2 + 10), "2/3 critical", font=sub_font, fill=SLATE_LIGHT, anchor="lm")
    draw.text((rx, top_y + 3 * cell + cell // 2 - 36), "Cracked Blue:", font=note_font, fill=SKY, anchor="lm")
    draw.text((rx, top_y + 3 * cell + cell // 2 - 6), "(0, 1) in Row 1", font=sub_font, fill=SLATE_LIGHT, anchor="lm")
    draw.text((rx, top_y + 3 * cell + cell // 2 + 22), "(2, 3) in Col 2", font=sub_font, fill=SLATE_LIGHT, anchor="lm")
    draw.text((rx, top_y + 3 * cell + cell // 2 + 50), "(0, 3) off-cross", font=sub_font, fill=MUTED, anchor="lm")

    # Clean non-overlapping transition arrow (centered on board) + AFTER header
    arrow_x = bx + board_px // 2
    draw_arrow(draw, arrow_x, top_y + board_px + 18, arrow_x, top_y + board_px + 54, EMERALD, width=5, head=13)
    draw_pill(
        draw,
        w // 2,
        top_y + board_px + 86,
        "AFTER 2 1 H: Locked + Cross-Heal + Protected Row 1",
        fill=FRAME_BG,
        text_color=EMERALD,
        font_size=23,
        pad_x=18,
        pad_y=9,
        outline=EMERALD,
    )

    # AFTER board
    draw_board(
        img,
        draw,
        bx,
        bot_y,
        n,
        cell,
        pieces={
            (2, 1): {"side": "B", "locked": True},
            (0, 1): {"side": "B"},
            (2, 3): {"side": "B"},
            (0, 3): {"side": "B", "cracks": 1},
        },
        protected=("H", 1),
        healed_cells={(0, 1), (2, 3)},
    )
    paste_icon(img, "icon_protected.png", rx + 16, bot_y + cell + cell // 2 - 28, 30)

    # AFTER side callouts
    draw.text((rx + 36, bot_y + cell + cell // 2 - 28), "Protected Line:", font=note_font, fill=EMERALD, anchor="lm")
    draw.text((rx, bot_y + cell + cell // 2 + 2), "ONLY Row 1 (H)", font=sub_font, fill=WHITE, anchor="lm")
    draw.text((rx, bot_y + cell + cell // 2 + 30), "Col 2 not shielded", font=sub_font, fill=MUTED, anchor="lm")

    paste_icon(img, "icon_heal.png", rx + 16, bot_y + 3 * cell + cell // 2 - 28, 30)
    draw.text((rx + 36, bot_y + 3 * cell + cell // 2 - 28), "Cross-Heal:", font=note_font, fill=EMERALD, anchor="lm")
    draw.text((rx, bot_y + 3 * cell + cell // 2 + 2), "BOTH (0, 1) & (2, 3)", font=sub_font, fill=WHITE, anchor="lm")
    draw.text((rx, bot_y + 3 * cell + cell // 2 + 30), "(0, 3) stays 1/3", font=sub_font, fill=MUTED, anchor="lm")

    # Clean 2-line footer well inside margins
    draw.text((w // 2, h - 62), "Cross-Heal repairs BOTH Row 1 and Col 2 (1/3 and 2/3 -> 0).", font=sub_font, fill=SLATE_LIGHT, anchor="mm")
    draw.text((w // 2, h - 30), "Protected Line shields ONLY Row 1 (H). Red gets a Free Move.", font=sub_font, fill=SLATE_LIGHT, anchor="mm")
    return save_optimized(img, out_path, target_w=640, colors=64)


def gen_example_turn(
    n: int,
    step: int,
    out_path: Path,
) -> int:
    # Clean board-only frames (HTML statement-example-horizontal renders each turn's title).
    cell = 112 if n == 4 else 82
    board_px = n * cell
    bx, by = 52, 54
    extra_r = 84 if step == 1 else 26
    w = bx + board_px + extra_r
    h = by + board_px + 26
    img = Image.new("RGB", (w, h), BG_DARK)
    draw = ImageDraw.Draw(img)

    if n == 4:
        p0, p1, p2 = (1, 1), (3, 2), (0, 2)
    else:
        p0, p1, p2 = (2, 2), (4, 3), (1, 3)

    if step == 0:
        draw_board(
            img,
            draw,
            bx,
            by,
            n,
            cell,
            pieces={p0: {"side": "B"}},
            target_cell=p0,
            forbidden_cell=p0,
        )
    elif step == 1:
        draw_board(
            img,
            draw,
            bx,
            by,
            n,
            cell,
            pieces={p0: {"side": "B"}},
            forced=("H", p1[1], False),
            row_clues={p1[1]: (1, "R")},
        )
        q_font = get_font(30 if n == 4 else 24, bold=True)
        for cx in range(n):
            draw.text((bx + cx * cell + cell // 2, by + p1[1] * cell + cell // 2), "?", font=q_font, fill=AMBER, anchor="mm")
    else:
        draw_board(
            img,
            draw,
            bx,
            by,
            n,
            cell,
            pieces={
                p0: {"side": "B", "shield": True},
                p1: {"side": "R", "hidden": True, "clue_dir": "H"},
                p2: {"side": "B", "shield": True},
            },
            forced=("V", p2[0], True),
            target_cell=p2,
        )

    return save_optimized(img, out_path, target_w=380 if n == 4 else 420, colors=64)


def sha256_file(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def sync_statement_urls(manifest: dict[str, dict[str, Any]]) -> None:
    """Replace <!-- IMG:name --> markers or existing CDN URLs for generated assets in both statements."""
    for rel in ("config/level1/statement_en.html", "config/level2/statement_en.html"):
        p = ROOT / rel
        if not p.exists():
            continue
        html = p.read_text(encoding="utf-8")
        for name, info in manifest.items():
            html = html.replace(f"{{{{CDN:{name}}}}}", info["url"])
            # Also refresh existing URLs paired with data-asset="name"
            html = re.sub(
                rf'(<img\b[^>]*\bdata-asset="{re.escape(name)}"[^>]*\bsrc=")[^"]+(")',
                rf'\1{info["url"]}\2',
                html,
            )
            html = re.sub(
                rf'(<img\b[^>]*\bsrc=")[^"]+("[^>]*\bdata-asset="{re.escape(name)}")',
                rf'\1{info["url"]}\2',
                html,
            )
        p.write_text(html, encoding="utf-8")


def main() -> None:
    ASSETS_DIR.mkdir(parents=True, exist_ok=True)
    jobs = [
        ("stmt_grid_4x4.png", lambda p: gen_grid(4, p)),
        ("stmt_grid_6x6.png", lambda p: gen_grid(6, p)),
        ("stmt_clues_views.png", gen_clues_views),
        ("stmt_capture_rewards.png", gen_capture_rewards),
        ("stmt_ex4_t0.png", lambda p: gen_example_turn(4, 0, p)),
        ("stmt_ex4_t1.png", lambda p: gen_example_turn(4, 1, p)),
        ("stmt_ex4_t2.png", lambda p: gen_example_turn(4, 2, p)),
        ("stmt_ex6_t0.png", lambda p: gen_example_turn(6, 0, p)),
        ("stmt_ex6_t1.png", lambda p: gen_example_turn(6, 1, p)),
        ("stmt_ex6_t2.png", lambda p: gen_example_turn(6, 2, p)),
    ]

    manifest: dict[str, dict[str, Any]] = {}
    total_bytes = 0
    for name, fn in jobs:
        out = ASSETS_DIR / name
        size = fn(out)
        digest = sha256_file(out)
        url = f"{CDN_BASE}{digest}.png"
        im = Image.open(out)
        manifest[name] = {"bytes": size, "size": list(im.size), "sha256": digest, "url": url}
        total_bytes += size
        print(f"{name:26s}  {im.size[0]:4d}x{im.size[1]:<4d}  {size:6d} B  {digest[:16]}...")

    print(f"TOTAL statement assets: {len(jobs)} files, {total_bytes} bytes ({total_bytes / 1024:.1f} KiB)")
    if total_bytes > 153_600:
        raise SystemExit(f"ERROR: statement assets exceed 150 KiB budget ({total_bytes} bytes)")

    sync_statement_urls(manifest)
    manifest_out = ROOT / "target/statement_assets_manifest.json"
    manifest_out.parent.mkdir(parents=True, exist_ok=True)
    manifest_out.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
