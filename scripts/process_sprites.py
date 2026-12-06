#!/usr/bin/env python3
"""
Alpha-cut, interior-cutout, 2px magenta despill, resize, and dark checkerboard
contact-sheet generator for Banner & Blade 16-bit assets.
"""

from __future__ import annotations

import glob
import math
import os
from collections import deque
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance

ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/91efa503-a343-4fb1-a0f0-5335690aa35c"
REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")
CONTACT_PATH = os.path.join(ART_DIR, "scratch", "sprite_contact_sheet.png")

BACKDROPS = [
    "bg_battle_plains",
    "bg_battle_forest",
    "bg_battle_mountain",
    "bg_battle_bridge",
    "bg_battle_fort",
    "bg_battle_desert",
]

SPRITES = {
    # Strategic Terrain & Structures (12)
    "tile_plains": 48,
    "tile_road": 48,
    "tile_forest": 48,
    "tile_hill": 48,
    "tile_mountain": 48,
    "tile_river": 48,
    "tile_bridge": 48,
    "tile_swamp": 48,
    "tile_desert": 48,
    "struct_village": 48,
    "struct_fort": 48,
    "struct_banner_flag": 48,
    # Strategic Squad Standards (4)
    "token_player_knight": 44,
    "token_player_mixed": 44,
    "token_enemy_crimson": 44,
    "token_spy_cloak": 44,
    # Side-View Tactical Soldiers (12)
    "knight_blue_idle": 56,
    "knight_blue_slash": 56,
    "knight_red_idle": 56,
    "knight_red_slash": 56,
    "barbarian_blue_run": 56,
    "barbarian_blue_axe": 56,
    "barbarian_red_run": 56,
    "barbarian_red_axe": 56,
    "archer_blue_draw": 56,
    "archer_red_draw": 56,
    "spy_blue_sneak": 56,
    "spy_red_sneak": 56,
    # Projectiles & FX (4)
    "fx_arrow_flight": 18,
    "fx_sword_clash": 36,
    "fx_dust_puff": 28,
    "fx_supply_crate": 26,
    # 8 Commander Portraits (8)
    "portrait_ivan": 72,
    "portrait_athena": 72,
    "portrait_alexander": 72,
    "portrait_caesar": 72,
    "portrait_genghis": 72,
    "portrait_napoleon": 72,
    "portrait_geronimo": 72,
    "portrait_suntzu": 72,
}


def find_latest(name: str) -> str:
    matches = sorted(glob.glob(os.path.join(ART_DIR, f"{name}_*.jpg")))
    if not matches:
        matches = sorted(glob.glob(os.path.join(ART_DIR, f"{name}_*.png")))
    if not matches:
        raise FileNotFoundError(f"Missing generated image for {name} in {ART_DIR}")
    return matches[-1]


def process_backdrop(name: str) -> Image.Image:
    img = Image.open(find_latest(name)).convert("RGB")
    img = img.resize((1024, 576), Image.Resampling.LANCZOS)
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


def is_magenta_bg(r: int, g: int, b: int, ref_r: float, ref_g: float, ref_b: float) -> bool:
    dist = math.sqrt((r - ref_r) ** 2 + (g - ref_g) ** 2 + (b - ref_b) ** 2)
    if dist <= 78.0:
        return True
    return r > 150 and b > 150 and g < min(r, b) * 0.65 and abs(r - b) < 90


def process_sprite(name: str, target_h: int) -> Image.Image:
    arr = np.array(Image.open(find_latest(name)).convert("RGBA"), dtype=np.uint8)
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

    # 4. Tight-crop with 2px pad and resize to target height
    out = Image.fromarray(arr, mode="RGBA")
    bbox = out.getbbox()
    if bbox:
        out = out.crop((max(0, bbox[0] - 2), max(0, bbox[1] - 2), min(w, bbox[2] + 2), min(h, bbox[3] + 2)))
    if out.height > 0:
        nw = max(1, int(round(out.width * (target_h / float(out.height)))))
        out = out.resize((nw, target_h), Image.Resampling.LANCZOS)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def build_contact_sheet(
    processed_bgs: dict[str, Image.Image],
    processed_sprites: dict[str, Image.Image],
) -> None:
    os.makedirs(os.path.dirname(CONTACT_PATH), exist_ok=True)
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
        preview = sp.resize(
            (max(1, int(sp.width * scale)), max(1, int(sp.height * scale))),
            Image.Resampling.NEAREST,
        )
        px = cx + (cell_w - preview.width) // 2
        py = cy + 8 + (92 - preview.height) // 2
        sheet.alpha_composite(preview, (px, py))
        draw.text((cx + 6, cy + 108), name, fill=(248, 250, 252, 255))

    sheet.convert("RGB").save(CONTACT_PATH, optimize=True)
    print(f"Saved contact sheet: {CONTACT_PATH}")


def main() -> None:
    os.makedirs(OUT_DIR, exist_ok=True)
    bgs = {name: process_backdrop(name) for name in BACKDROPS}
    sps = {name: process_sprite(name, h) for name, h in SPRITES.items()}
    build_contact_sheet(bgs, sps)
    print(f"Processed {len(bgs)} backdrops and {len(sps)} sprites into {OUT_DIR}")


if __name__ == "__main__":
    main()
