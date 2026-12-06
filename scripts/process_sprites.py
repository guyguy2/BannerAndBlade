#!/usr/bin/env python3
"""
Alpha-cut, interior-cutout, 2px magenta despill, tile/backdrop processing,
and dark checkerboard contact-sheet generator for Banner & Blade 16-bit assets.
"""

from __future__ import annotations

import argparse
import glob
import math
import os
from collections import deque
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance

DEFAULT_ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/0eebe008-a553-4e51-ab88-a9cd52097f3f"
REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")

BACKDROPS = [
    "bg_battle_plains",
    "bg_battle_forest",
    "bg_battle_mountain",
    "bg_battle_bridge",
    "bg_battle_fort",
    "bg_battle_desert",
]

FULL_TILES = {
    "tile_plains": 96,
    "tile_road": 96,
    "tile_forest": 96,
    "tile_hill": 96,
    "tile_mountain": 96,
    "tile_river": 96,
    "tile_bridge": 96,
    "tile_swamp": 96,
    "tile_desert": 96,
}

SQUARE_ALPHA_SPRITES = {
    "struct_village": 96,
    "struct_fort": 96,
    "struct_banner_flag": 96,
    "token_player_knight": 96,
    "token_player_mixed": 96,
    "token_enemy_crimson": 96,
    "token_spy_cloak": 96,
    "fx_sword_clash": 64,
    "fx_dust_puff": 64,
    "fx_supply_crate": 64,
    "portrait_ivan": 128,
    "portrait_athena": 128,
    "portrait_alexander": 128,
    "portrait_caesar": 128,
    "portrait_genghis": 128,
    "portrait_napoleon": 128,
    "portrait_geronimo": 128,
    "portrait_suntzu": 128,
}

ASPECT_ALPHA_SPRITES = {
    "knight_blue_idle": 128,
    "knight_blue_slash": 128,
    "knight_red_idle": 128,
    "knight_red_slash": 128,
    "barbarian_blue_run": 128,
    "barbarian_blue_axe": 128,
    "barbarian_red_run": 128,
    "barbarian_red_axe": 128,
    "archer_blue_draw": 128,
    "archer_red_draw": 128,
    "spy_blue_sneak": 128,
    "spy_red_sneak": 128,
    "fx_arrow_flight": 36,
}

ALL_SPRITES = list(FULL_TILES) + list(SQUARE_ALPHA_SPRITES) + list(ASPECT_ALPHA_SPRITES)


def find_latest(art_dir: str, name: str) -> str:
    """Return the most recently modified source image matching name in art_dir."""
    candidates: list[str] = []
    for pattern in (f"{name}_*.jpg", f"{name}_*.png", f"{name}.jpg", f"{name}.png"):
        candidates.extend(glob.glob(os.path.join(art_dir, pattern)))
    if not candidates:
        raise FileNotFoundError(f"Missing generated image for {name} in {art_dir}")
    return max(candidates, key=os.path.getmtime)


def cover_crop(img: Image.Image, target_w: int, target_h: int) -> Image.Image:
    """Center-crop img to match target aspect ratio without stretching."""
    w, h = img.size
    target_ratio = target_w / float(target_h)
    src_ratio = w / float(h)
    if src_ratio > target_ratio:
        new_w = max(1, int(round(h * target_ratio)))
        left = (w - new_w) // 2
        return img.crop((left, 0, left + new_w, h))
    if src_ratio < target_ratio:
        new_h = max(1, int(round(w / target_ratio)))
        top = (h - new_h) // 2
        return img.crop((0, top, w, top + new_h))
    return img


def process_backdrop(art_dir: str, name: str) -> Image.Image:
    """Cover-crop to 16:9, resize to 1024x576, and apply 0.72 brightness + edge vignette."""
    img = Image.open(find_latest(art_dir, name)).convert("RGB")
    img = cover_crop(img, 1024, 576).resize((1024, 576), Image.Resampling.LANCZOS)
    img = ImageEnhance.Brightness(img).enhance(0.72)
    arr = np.array(img, dtype=np.float32)
    h, w, _ = arr.shape
    yy, xx = np.mgrid[0:h, 0:w]
    nx = (xx / w - 0.5) * 2.0
    ny = (yy / h - 0.5) * 2.0
    vig = np.clip(1.0 - 0.30 * (nx * nx * 0.55 + ny * ny * 0.45), 0.55, 1.0)[..., None]
    out = Image.fromarray(np.clip(arr * vig, 0, 255).astype(np.uint8), mode="RGB")
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def process_full_tile(art_dir: str, name: str, size: int) -> Image.Image:
    """Center-crop full-bleed terrain tile to 1:1, resize, and gently attenuate brightness."""
    img = Image.open(find_latest(art_dir, name)).convert("RGB")
    img = cover_crop(img, size, size).resize((size, size), Image.Resampling.LANCZOS)
    if name == "tile_road":
        img = img.transpose(Image.Transpose.ROTATE_90)
    img = ImageEnhance.Brightness(img).enhance(0.88)
    out_path = os.path.join(OUT_DIR, f"{name}.png")
    img.save(out_path, optimize=True)
    print(f"[TILE]   {name:<22} ({img.width}x{img.height})")
    return img


def is_magenta_bg(r: int, g: int, b: int, ref_r: float, ref_g: float, ref_b: float) -> bool:
    dist = math.sqrt((r - ref_r) ** 2 + (g - ref_g) ** 2 + (b - ref_b) ** 2)
    if dist <= 78.0:
        return True
    return r > 150 and b > 150 and g < min(r, b) * 0.65 and abs(r - b) < 90


def extract_alpha_cutout(art_dir: str, name: str) -> Image.Image:
    """Run perimeter BFS flood-fill, interior cutout pass, 2px despill, and tight crop."""
    arr = np.array(Image.open(find_latest(art_dir, name)).convert("RGBA"), dtype=np.uint8)
    h, w, _ = arr.shape

    corners = [arr[2, 2, :3], arr[2, w - 3, :3], arr[h - 3, 2, :3], arr[h - 3, w - 3, :3]]
    ref_r, ref_g, ref_b = [float(np.median([c[i] for c in corners])) for i in range(3)]

    bg_mask = np.zeros((h, w), dtype=bool)
    visited = np.zeros((h, w), dtype=bool)
    q: deque[tuple[int, int]] = deque()

    # 1. Seed perimeter pixels and run 4-neighbor BFS flood-fill
    for x in range(w):
        for y in (0, h - 1):
            r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
            if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                visited[y, x] = True
                q.append((y, x))
    for y in range(h):
        for x in (0, w - 1):
            if not visited[y, x]:
                r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    visited[y, x] = True
                    q.append((y, x))

    while q:
        cy, cx = q.popleft()
        bg_mask[cy, cx] = True
        for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            ny, nx = cy + dy, cx + dx
            if 0 <= ny < h and 0 <= nx < w and not visited[ny, nx]:
                visited[ny, nx] = True
                r, g, b = int(arr[ny, nx, 0]), int(arr[ny, nx, 1]), int(arr[ny, nx, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    q.append((ny, nx))

    # 2. Interior pure-magenta pass for enclosed cutouts (bowstrings, shields, arm gaps)
    r_ch = arr[:, :, 0].astype(np.int16)
    g_ch = arr[:, :, 1].astype(np.int16)
    b_ch = arr[:, :, 2].astype(np.int16)
    min_rb = np.minimum(r_ch, b_ch)
    bg_mask |= (r_ch > 180) & (b_ch > 180) & (g_ch < min_rb * 0.55) & (np.abs(r_ch - b_ch) < 85)

    nbr_bg = (
        np.roll(bg_mask, -1, axis=0)
        | np.roll(bg_mask, 1, axis=0)
        | np.roll(bg_mask, -1, axis=1)
        | np.roll(bg_mask, 1, axis=1)
    )
    bg_mask |= nbr_bg & (r_ch > 165) & (b_ch > 165) & (g_ch < min_rb * 0.68) & (np.abs(r_ch - b_ch) < 95)
    arr[bg_mask, 3] = 0

    # 3. 2-pixel edge despill to remove pink JPEG anti-aliasing halos
    dilated = bg_mask.copy()
    for _ in range(2):
        dilated = (
            dilated
            | np.roll(dilated, -1, axis=0)
            | np.roll(dilated, 1, axis=0)
            | np.roll(dilated, -1, axis=1)
            | np.roll(dilated, 1, axis=1)
        )
    ys, xs = np.where(dilated & (~bg_mask))
    for y, x in zip(ys, xs):
        r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
        if r > g + 28 and b > g + 28:
            lum = int(0.3 * r + 0.59 * g + 0.11 * b)
            arr[y, x, 0] = min(r, max(g, lum))
            arr[y, x, 2] = min(b, max(g, lum))
            if g < min(r, b) * 0.78 and (r + b) > 260:
                arr[y, x, 3] = 64

    # 4. Tight-crop with 2px pad
    out = Image.fromarray(arr, mode="RGBA")
    bbox = out.getbbox()
    if bbox:
        out = out.crop((max(0, bbox[0] - 2), max(0, bbox[1] - 2), min(w, bbox[2] + 2), min(h, bbox[3] + 2)))
    return out


def report_alpha_qa(kind: str, name: str, img: Image.Image) -> None:
    """Print final dimensions, opaque pixel percentage, and residual magenta QA check."""
    arr = np.array(img, dtype=np.uint8)
    total = max(1, arr.shape[0] * arr.shape[1])
    opaque = arr[:, :, 3] > 32
    opaque_pct = 100.0 * float(np.count_nonzero(opaque)) / total

    r_ch = arr[:, :, 0].astype(np.int16)
    g_ch = arr[:, :, 1].astype(np.int16)
    b_ch = arr[:, :, 2].astype(np.int16)
    min_rb = np.minimum(r_ch, b_ch)
    magenta_px = opaque & (r_ch > 170) & (b_ch > 170) & (g_ch < min_rb * 0.65) & (np.abs(r_ch - b_ch) < 90)
    magenta_pct = 100.0 * float(np.count_nonzero(magenta_px)) / total

    flags: list[str] = []
    if opaque_pct < 8.0 or opaque_pct > 92.0:
        flags.append(f"WARN opaque={opaque_pct:.1f}%")
    if magenta_pct > 0.5:
        flags.append(f"WARN magenta={magenta_pct:.2f}%")
    flag_str = " [" + ", ".join(flags) + "]" if flags else ""
    print(f"[{kind}] {name:<22} ({img.width}x{img.height}) opaque={opaque_pct:5.1f}% mag={magenta_pct:4.2f}%{flag_str}")


def process_square_alpha_sprite(art_dir: str, name: str, size: int) -> Image.Image:
    """Alpha-cut sprite, center transparently on 1:1 square canvas, and resize to (size, size)."""
    out = extract_alpha_cutout(art_dir, name)
    side = max(1, out.width, out.height)
    square = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    square.paste(out, ((side - out.width) // 2, (side - out.height) // 2))
    final = square.resize((size, size), Image.Resampling.LANCZOS)
    final.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    report_alpha_qa("SQUARE", name, final)
    return final


def process_aspect_alpha_sprite(art_dir: str, name: str, target_h: int) -> Image.Image:
    """Alpha-cut sprite, preserve aspect ratio, and resize to target height."""
    out = extract_alpha_cutout(art_dir, name)
    if out.height > 0:
        nw = max(1, int(round(out.width * (target_h / float(out.height)))))
        out = out.resize((nw, target_h), Image.Resampling.LANCZOS)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    report_alpha_qa("ASPECT", name, out)
    return out


def build_contact_sheet(
    processed_bgs: dict[str, Image.Image],
    processed_sprites: dict[str, Image.Image],
    contact_path: str,
) -> None:
    os.makedirs(os.path.dirname(contact_path), exist_ok=True)
    cols = 8
    cell_w, cell_h = 156, 136
    bg_rows = math.ceil(len(processed_bgs) / 3)
    sprite_rows = math.ceil(len(processed_sprites) / cols)
    sheet_w = cols * cell_w
    sheet_h = bg_rows * 170 + sprite_rows * cell_h + 24

    sheet = Image.new("RGBA", (sheet_w, sheet_h), (28, 20, 18, 255))
    draw = ImageDraw.Draw(sheet)

    # Dark checkerboard background (#1C1412 / #2C201C) across sprite grid
    tile = 14
    y_start = bg_rows * 170 + 16
    for y in range(y_start, sheet_h, tile):
        for x in range(0, sheet_w, tile):
            c = (44, 32, 28, 255) if ((x // tile + y // tile) % 2 == 0) else (28, 20, 18, 255)
            draw.rectangle([x, y, x + tile - 1, y + tile - 1], fill=c)

    # Place backdrop thumbnails
    for idx, (name, bg) in enumerate(processed_bgs.items()):
        r, c = divmod(idx, 3)
        thumb = bg.resize((380, 140), Image.Resampling.LANCZOS)
        px = 16 + c * 408
        py = 12 + r * 168
        sheet.paste(thumb, (px, py))
        draw.text((px + 4, py + 144), name, fill=(248, 250, 252, 255))

    # Place sprite previews scaled to fit cleanly
    for idx, (name, sp) in enumerate(processed_sprites.items()):
        r, c = divmod(idx, cols)
        cx = c * cell_w
        cy = y_start + r * cell_h
        scale = min(96.0 / max(1, sp.width), 92.0 / max(1, sp.height), 2.5)
        preview = sp.convert("RGBA").resize(
            (max(1, int(sp.width * scale)), max(1, int(sp.height * scale))),
            Image.Resampling.NEAREST,
        )
        px = cx + (cell_w - preview.width) // 2
        py = cy + 8 + (92 - preview.height) // 2
        sheet.alpha_composite(preview, (px, py))
        draw.text((cx + 6, cy + 108), name, fill=(248, 250, 252, 255))

    sheet.convert("RGB").save(contact_path, optimize=True)
    print(f"Saved contact sheet: {contact_path}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Process Banner & Blade 16-bit sprites and backdrops.")
    parser.add_argument(
        "--art-dir",
        default=os.environ.get("ART_DIR", DEFAULT_ART_DIR),
        help="Directory containing generated source images.",
    )
    parser.add_argument(
        "--contact-out",
        default=None,
        help="Output path for dark checkerboard contact sheet PNG.",
    )
    parser.add_argument(
        "--only",
        default=None,
        help="Comma-separated asset keys to re-process (contact sheet still loads all 46 from OUT_DIR).",
    )
    args = parser.parse_args()

    art_dir = args.art_dir
    contact_path = args.contact_out or os.path.join(art_dir, "scratch", "sprite_contact_sheet.png")
    only_set = {item.strip() for item in args.only.split(",") if item.strip()} if args.only else None

    os.makedirs(OUT_DIR, exist_ok=True)
    processed_count = 0

    for name in BACKDROPS:
        if only_set is None or name in only_set:
            process_backdrop(art_dir, name)
            processed_count += 1

    for name, size in FULL_TILES.items():
        if only_set is None or name in only_set:
            process_full_tile(art_dir, name, size)
            processed_count += 1

    for name, size in SQUARE_ALPHA_SPRITES.items():
        if only_set is None or name in only_set:
            process_square_alpha_sprite(art_dir, name, size)
            processed_count += 1

    for name, target_h in ASPECT_ALPHA_SPRITES.items():
        if only_set is None or name in only_set:
            process_aspect_alpha_sprite(art_dir, name, target_h)
            processed_count += 1

    all_bgs = {name: Image.open(os.path.join(OUT_DIR, f"{name}.png")).convert("RGB") for name in BACKDROPS}
    all_sps = {name: Image.open(os.path.join(OUT_DIR, f"{name}.png")) for name in ALL_SPRITES}
    build_contact_sheet(all_bgs, all_sps, contact_path)
    print(f"Processed {processed_count} assets into {OUT_DIR} (contact sheet covers {len(all_bgs)} backdrops + {len(all_sps)} sprites)")


if __name__ == "__main__":
    main()
