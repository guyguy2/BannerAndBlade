#!/usr/bin/env python3
"""
Deterministic 16-bit SNES/Genesis pixel-art source generator for Banner & Blade.
Generates 6 widescreen backdrops (1024x576) and 40 isolated sprites on flat #FF00FF
into ART_DIR so scripts/process_sprites.py runs its full alpha-cut, despill,
and contact-sheet QA pipeline.
"""

from __future__ import annotations

import math
import os
import numpy as np
from PIL import Image, ImageDraw

ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/91efa503-a343-4fb1-a0f0-5335690aa35c"
MAGENTA = (255, 0, 255, 255)
OUTLINE = (18, 20, 30, 255)

BAYER_4 = np.array(
    [
        [0, 8, 2, 10],
        [12, 4, 14, 6],
        [3, 11, 1, 9],
        [15, 7, 13, 5],
    ],
    dtype=np.float32,
) / 16.0


def save_gen(name: str, img: Image.Image) -> None:
    os.makedirs(ART_DIR, exist_ok=True)
    img.save(os.path.join(ART_DIR, f"{name}_gen.png"), optimize=True)


def dither_sky(w: int, h: int, top_rgb: tuple[int, int, int], bot_rgb: tuple[int, int, int]) -> np.ndarray:
    arr = np.zeros((h, w, 3), dtype=np.uint8)
    for y in range(h):
        t = y / max(1, h - 1)
        for x in range(w):
            b = BAYER_4[y & 3, x & 3]
            f = 1.0 if (t * 6.0 - int(t * 6.0)) > b else 0.0
            u = min(1.0, (int(t * 6.0) + f) / 6.0)
            arr[y, x] = (
                int(top_rgb[0] + (bot_rgb[0] - top_rgb[0]) * u),
                int(top_rgb[1] + (bot_rgb[1] - top_rgb[1]) * u),
                int(top_rgb[2] + (bot_rgb[2] - top_rgb[2]) * u),
            )
    return arr


def draw_pixel_clouds(arr: np.ndarray, seed: int, tint: tuple[int, int, int]) -> None:
    rng = np.random.default_rng(seed)
    h, w, _ = arr.shape
    for _ in range(7):
        cx = int(rng.integers(20, w - 20))
        cy = int(rng.integers(14, 48))
        rw = int(rng.integers(18, 38))
        rh = int(rng.integers(5, 10))
        for dy in range(-rh, rh + 1):
            for dx in range(-rw, rw + 1):
                if (dx / rw) ** 2 + (dy / rh) ** 2 <= 1.0:
                    py, px = cy + dy, cx + dx
                    if 0 <= py < h and 0 <= px < w:
                        shade = 0.85 if dy > rh * 0.35 else 1.0
                        arr[py, px] = tuple(min(255, int(c * shade)) for c in tint)


def generate_backdrops() -> None:
    w, h = 320, 180

    # 1. Plains
    arr = dither_sky(w, h, (26, 48, 92), (104, 152, 188))
    draw_pixel_clouds(arr, 11, (224, 228, 236))
    for x in range(w):
        hill1 = int(78 + 10 * math.sin(x * 0.025) + 4 * math.cos(x * 0.07))
        hill2 = int(94 + 6 * math.sin(x * 0.04 + 1.2))
        arr[hill1:hill2, x] = (54, 88, 66)
        arr[hill2:108, x] = (46, 104, 54)
        for y in range(108, h):
            checker = ((x // 3 + y // 2) % 7 == 0)
            arr[y, x] = (68, 126, 58) if checker else (56, 112, 50)
            if y < 112:
                arr[y, x] = (84, 146, 68)
    save_gen("bg_battle_plains", Image.fromarray(arr).resize((1024, 576), Image.Resampling.NEAREST))

    # 2. Forest
    arr = dither_sky(w, h, (18, 38, 44), (66, 118, 96))
    for tx in range(0, w, 18):
        trunk_h = 84 + ((tx * 7) % 18)
        arr[36:trunk_h + 24, max(0, tx + 6):min(w, tx + 11)] = (66, 44, 28)
        for dy in range(-22, 14):
            for dx in range(-14, 15):
                if dx * dx + dy * dy <= 190:
                    py, px = 42 + dy, tx + 8 + dx
                    if 0 <= py < 108 and 0 <= px < w:
                        arr[py, px] = (34, 88, 44) if dy > 3 else (52, 124, 58)
    for y in range(104, h):
        for x in range(w):
            moss = ((x * 5 + y * 3) % 11 == 0)
            arr[y, x] = (72, 92, 46) if moss else (54, 72, 42)
    save_gen("bg_battle_forest", Image.fromarray(arr).resize((1024, 576), Image.Resampling.NEAREST))

    # 3. Mountain
    arr = dither_sky(w, h, (20, 30, 58), (112, 136, 168))
    draw_pixel_clouds(arr, 33, (230, 236, 245))
    for x in range(w):
        peak = int(42 + 28 * abs(math.sin(x * 0.032)) + 8 * math.cos(x * 0.11))
        for y in range(peak, 108):
            if y < peak + 11:
                arr[y, x] = (232, 238, 244)
            elif (x + y) % 5 == 0:
                arr[y, x] = (92, 98, 114)
            else:
                arr[y, x] = (74, 80, 96)
    for y in range(106, h):
        for x in range(w):
            arr[y, x] = (92, 94, 102) if ((x // 4 + y // 3) % 5 == 0) else (76, 78, 86)
    save_gen("bg_battle_mountain", Image.fromarray(arr).resize((1024, 576), Image.Resampling.NEAREST))

    # 4. Bridge
    arr = dither_sky(w, h, (22, 44, 88), (98, 148, 186))
    draw_pixel_clouds(arr, 44, (226, 232, 240))
    for y in range(62, 110):
        for x in range(w):
            arr[y, x] = (34, 96, 168) if ((x + y * 3) % 9 == 0) else (26, 78, 146)
    # Stone parapet & bridge deck across bottom half
    arr[102:112, :] = (126, 128, 136)
    for x in range(0, w, 16):
        arr[96:104, x:x + 10] = (146, 148, 156)
    for y in range(112, h):
        for x in range(w):
            mortar = (y % 8 == 0) or ((x + (y // 8) * 6) % 14 == 0)
            arr[y, x] = (82, 84, 92) if mortar else (118, 116, 112)
    save_gen("bg_battle_bridge", Image.fromarray(arr).resize((1024, 576), Image.Resampling.NEAREST))

    # 5. Fort
    arr = dither_sky(w, h, (24, 34, 62), (108, 122, 148))
    draw_pixel_clouds(arr, 55, (218, 222, 232))
    # Stone castle battlement wall
    for y in range(44, 110):
        for x in range(w):
            if y < 56 and (x % 18) >= 11:
                continue
            mortar = (y % 9 == 0) or ((x + (y // 9) * 8) % 16 == 0)
            arr[y, x] = (72, 74, 82) if mortar else (112, 110, 114)
    # Timber gatehouse arch in center
    arr[68:110, 134:186] = (92, 60, 34)
    for x in range(138, 186, 8):
        arr[68:110, x:x + 2] = (54, 34, 18)
    for y in range(110, h):
        for x in range(w):
            arr[y, x] = (98, 94, 88) if ((x // 5 + y // 4) % 4 == 0) else (84, 82, 78)
    save_gen("bg_battle_fort", Image.fromarray(arr).resize((1024, 576), Image.Resampling.NEAREST))

    # 6. Desert
    arr = dither_sky(w, h, (56, 36, 74), (218, 152, 82))
    for x in range(w):
        dune = int(78 + 14 * math.sin(x * 0.02 + 0.8))
        arr[dune:108, x] = (188, 134, 62)
        if x in range(30, 86) or x in range(230, 290):
            mesa_top = 56 if x < 100 else 60
            arr[mesa_top:dune, x] = (146, 88, 48)
    for y in range(106, h):
        for x in range(w):
            ripple = ((x // 6 + y) % 8 == 0)
            arr[y, x] = (206, 156, 82) if ripple else (186, 136, 68)
    save_gen("bg_battle_desert", Image.fromarray(arr).resize((1024, 576), Image.Resampling.NEAREST))


def new_canvas(size: int = 32) -> Image.Image:
    return Image.new("RGBA", (size, size), MAGENTA)


def add_outline(img: Image.Image) -> Image.Image:
    arr = np.array(img, dtype=np.uint8)
    is_fg = ~((arr[:, :, 0] > 235) & (arr[:, :, 1] < 20) & (arr[:, :, 2] > 235))
    h, w = is_fg.shape
    out = arr.copy()
    for y in range(1, h - 1):
        for x in range(1, w - 1):
            if not is_fg[y, x]:
                if is_fg[y - 1, x] or is_fg[y + 1, x] or is_fg[y, x - 1] or is_fg[y, x + 1]:
                    out[y, x] = OUTLINE
    return Image.fromarray(out, mode="RGBA")


def save_sprite(name: str, grid_img: Image.Image, do_outline: bool = True) -> None:
    final = add_outline(grid_img) if do_outline else grid_img
    up = final.resize((256, 256), Image.Resampling.NEAREST)
    save_gen(name, up)


def draw_tile_sprites() -> None:
    # 1. tile_plains
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([3, 4, 28, 27], radius=4, fill=(68, 136, 58, 255))
    d.rectangle([6, 8, 25, 23], fill=(86, 158, 68, 255))
    for px, py in [(9, 12), (18, 10), (14, 18), (22, 19), (11, 21)]:
        d.line([px, py, px - 1, py - 3], fill=(128, 196, 88, 255))
        d.line([px + 1, py, px + 2, py - 3], fill=(50, 108, 44, 255))
    save_sprite("tile_plains", im)

    # 2. tile_road
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([3, 6, 28, 25], radius=3, fill=(146, 118, 78, 255))
    for sx, sy in [(6, 9), (14, 9), (21, 10), (8, 16), (16, 15), (22, 17)]:
        d.rectangle([sx, sy, sx + 4, sy + 3], fill=(184, 168, 142, 255))
        d.point((sx + 1, sy + 1), fill=(214, 202, 178, 255))
    save_sprite("tile_road", im)

    # 3. tile_forest
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    for cx, cy, r in [(10, 15, 6), (21, 16, 6), (15, 10, 7)]:
        d.rectangle([cx - 1, cy + r - 1, cx + 1, cy + r + 4], fill=(92, 58, 32, 255))
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(36, 98, 44, 255))
        d.ellipse([cx - r + 2, cy - r + 1, cx + r - 2, cy + r - 3], fill=(64, 144, 62, 255))
    save_sprite("tile_forest", im)

    # 4. tile_hill
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    d.polygon([(4, 24), (12, 10), (20, 13), (27, 24)], fill=(124, 112, 74, 255))
    d.polygon([(7, 22), (12, 11), (18, 16), (14, 22)], fill=(156, 146, 94, 255))
    d.polygon([(14, 24), (21, 14), (27, 24)], fill=(96, 134, 64, 255))
    save_sprite("tile_hill", im)

    # 5. tile_mountain
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    d.polygon([(3, 27), (15, 4), (28, 27)], fill=(86, 92, 108, 255))
    d.polygon([(15, 4), (28, 27), (16, 27)], fill=(58, 64, 80, 255))
    d.polygon([(11, 11), (15, 4), (20, 12), (16, 10)], fill=(236, 242, 250, 255))
    save_sprite("tile_mountain", im)

    # 6. tile_river
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([3, 5, 28, 26], radius=4, fill=(32, 98, 178, 255))
    d.line([6, 11, 16, 11], fill=(120, 198, 248, 255))
    d.line([14, 17, 25, 17], fill=(120, 198, 248, 255))
    d.line([8, 22, 19, 22], fill=(78, 152, 224, 255))
    save_sprite("tile_river", im)

    # 7. tile_bridge
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    d.rectangle([4, 5, 27, 26], fill=(32, 98, 178, 255))
    d.rectangle([3, 10, 28, 21], fill=(156, 128, 92, 255))
    d.line([3, 10, 28, 10], fill=(204, 186, 154, 255))
    d.line([3, 21, 28, 21], fill=(96, 76, 52, 255))
    for px in range(6, 28, 5):
        d.line([px, 11, px, 20], fill=(116, 94, 66, 255))
    save_sprite("tile_bridge", im)

    # 8. tile_swamp
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([3, 5, 28, 26], radius=4, fill=(54, 78, 48, 255))
    d.ellipse([7, 13, 19, 22], fill=(44, 104, 92, 255))
    for rx in [10, 22, 24]:
        d.line([rx, 15, rx, 7], fill=(116, 152, 74, 255))
        d.point((rx, 7), fill=(124, 86, 48, 255))
    save_sprite("tile_swamp", im)

    # 9. tile_desert
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([3, 5, 28, 26], radius=4, fill=(208, 156, 76, 255))
    d.polygon([(4, 20), (14, 11), (26, 20)], fill=(232, 184, 102, 255))
    d.line([7, 22, 24, 22], fill=(172, 118, 52, 255))
    save_sprite("tile_desert", im)

    # 10. struct_village
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    # Two thatch cottages
    d.rectangle([5, 16, 15, 26], fill=(214, 196, 160, 255))
    d.polygon([(3, 16), (10, 9), (17, 16)], fill=(196, 138, 54, 255))
    d.rectangle([9, 20, 12, 26], fill=(96, 60, 34, 255))
    d.rectangle([16, 14, 26, 26], fill=(224, 204, 168, 255))
    d.polygon([(14, 14), (21, 6), (28, 14)], fill=(212, 152, 62, 255))
    d.rectangle([20, 19, 23, 26], fill=(96, 60, 34, 255))
    save_sprite("struct_village", im)

    # 11. struct_fort
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    d.rectangle([5, 10, 26, 27], fill=(126, 130, 142, 255))
    d.rectangle([4, 6, 10, 27], fill=(148, 152, 164, 255))
    d.rectangle([21, 6, 27, 27], fill=(148, 152, 164, 255))
    for bx in [4, 8, 13, 18, 21, 25]:
        d.rectangle([bx, 4, bx + 2, 7], fill=(168, 174, 186, 255))
    d.rectangle([12, 17, 19, 27], fill=(82, 50, 28, 255))
    save_sprite("struct_fort", im)

    # 12. struct_banner_flag
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    d.rectangle([10, 5, 11, 28], fill=(164, 112, 54, 255))
    d.point((10, 4), fill=(246, 196, 64, 255))
    d.polygon([(12, 6), (27, 9), (22, 13), (26, 17), (12, 17)], fill=(238, 240, 244, 255))
    d.line([12, 11, 24, 11], fill=(224, 178, 52, 255))
    save_sprite("struct_banner_flag", im)


def draw_tokens_and_fx() -> None:
    # token_player_knight
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    d.polygon([(7, 7), (24, 7), (24, 18), (15, 27), (7, 18)], fill=(34, 96, 206, 255))
    d.polygon([(9, 9), (22, 9), (22, 17), (15, 24), (9, 17)], fill=(56, 148, 236, 255))
    d.rectangle([14, 10, 17, 22], fill=(244, 194, 56, 255))
    d.rectangle([10, 14, 21, 16], fill=(244, 194, 56, 255))
    save_sprite("token_player_knight", im)

    # token_player_mixed
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    d.line([7, 24, 24, 7], fill=(214, 224, 238, 255), width=2)
    d.arc([8, 6, 24, 24], start=-70, end=70, fill=(168, 112, 52, 255), width=2)
    d.polygon([(10, 12), (21, 12), (21, 20), (15, 26), (10, 20)], fill=(38, 118, 216, 255))
    save_sprite("token_player_mixed", im)

    # token_enemy_crimson
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    d.polygon([(7, 7), (24, 7), (24, 18), (15, 27), (7, 18)], fill=(184, 34, 42, 255))
    d.polygon([(9, 9), (22, 9), (22, 17), (15, 24), (9, 17)], fill=(224, 58, 54, 255))
    d.polygon([(15, 10), (20, 16), (15, 22), (11, 16)], fill=(242, 186, 54, 255))
    save_sprite("token_enemy_crimson", im)

    # token_spy_cloak
    im = new_canvas(32)
    d = ImageDraw.Draw(im)
    d.polygon([(15, 5), (24, 15), (22, 26), (9, 26), (7, 15)], fill=(54, 62, 86, 255))
    d.polygon([(15, 7), (21, 14), (15, 17), (10, 14)], fill=(28, 34, 52, 255))
    d.point((13, 13), fill=(56, 216, 238, 255))
    d.point((17, 13), fill=(56, 216, 238, 255))
    save_sprite("token_spy_cloak", im)

    # fx_arrow_flight
    im = new_canvas(24)
    d = ImageDraw.Draw(im)
    d.line([3, 12, 19, 12], fill=(168, 114, 58, 255), width=2)
    d.polygon([(18, 9), (22, 12), (18, 15)], fill=(218, 228, 242, 255))
    d.line([3, 10, 6, 12], fill=(242, 238, 224, 255))
    d.line([3, 14, 6, 12], fill=(242, 238, 224, 255))
    save_sprite("fx_arrow_flight", im)

    # fx_sword_clash
    im = new_canvas(28)
    d = ImageDraw.Draw(im)
    d.line([14, 3, 14, 24], fill=(252, 236, 136, 255), width=2)
    d.line([3, 14, 24, 14], fill=(252, 236, 136, 255), width=2)
    d.line([6, 6, 21, 21], fill=(244, 168, 52, 255), width=1)
    d.line([21, 6, 6, 21], fill=(244, 168, 52, 255), width=1)
    d.ellipse([11, 11, 17, 17], fill=(255, 252, 224, 255))
    save_sprite("fx_sword_clash", im)

    # fx_dust_puff
    im = new_canvas(24)
    d = ImageDraw.Draw(im)
    d.ellipse([4, 10, 13, 18], fill=(196, 178, 146, 255))
    d.ellipse([9, 7, 19, 17], fill=(218, 200, 168, 255))
    d.ellipse([13, 11, 21, 18], fill=(182, 164, 134, 255))
    save_sprite("fx_dust_puff", im)

    # fx_supply_crate
    im = new_canvas(24)
    d = ImageDraw.Draw(im)
    d.rectangle([5, 6, 18, 18], fill=(164, 108, 52, 255))
    d.rectangle([7, 8, 16, 16], fill=(196, 136, 68, 255))
    d.line([7, 8, 16, 16], fill=(124, 78, 34, 255), width=2)
    save_sprite("fx_supply_crate", im)


def draw_soldier(
    name: str,
    unit: str,
    blue_team: bool,
    action_pose: bool,
) -> None:
    im = new_canvas(36)
    d = ImageDraw.Draw(im)
    primary = (44, 118, 216, 255) if blue_team else (204, 46, 46, 255)
    trim = (244, 194, 58, 255) if blue_team else (228, 218, 196, 255)
    skin = (228, 182, 142, 255)
    steel = (196, 206, 220, 255)

    # Legs (stride if action_pose)
    if action_pose:
        d.rectangle([12, 23, 15, 31], fill=(74, 58, 44, 255))
        d.rectangle([19, 23, 23, 30], fill=(74, 58, 44, 255))
    else:
        d.rectangle([13, 23, 16, 31], fill=(74, 58, 44, 255))
        d.rectangle([18, 23, 21, 31], fill=(74, 58, 44, 255))

    if unit == "knight":
        # Armored torso + helm + heater shield + broadsword
        d.rectangle([12, 13, 22, 24], fill=steel)
        d.rectangle([13, 15, 21, 23], fill=primary)
        d.ellipse([13, 5, 22, 13], fill=steel)
        d.rectangle([17, 8, 22, 10], fill=(32, 36, 48, 255)) # visor
        d.polygon([(14, 5), (18, 2), (20, 5)], fill=trim) # plume
        # Shield
        d.polygon([(17, 14), (24, 14), (24, 21), (20, 25), (17, 21)], fill=primary)
        d.line([20, 15, 20, 23], fill=trim)
        # Sword facing RIGHT
        if action_pose:
            d.line([20, 15, 31, 9], fill=(234, 242, 252, 255), width=2)
        else:
            d.line([20, 16, 27, 7], fill=(224, 234, 246, 255), width=2)
    elif unit == "barbarian":
        # Fur cloak, horned helm, heavy battleaxe
        d.rectangle([12, 13, 22, 24], fill=primary)
        d.rectangle([13, 13, 21, 16], fill=(138, 92, 52, 255)) # fur mantle
        d.ellipse([13, 6, 22, 14], fill=skin)
        d.rectangle([13, 5, 22, 9], fill=(132, 138, 148, 255)) # helm
        d.line([13, 6, 10, 3], fill=(238, 232, 214, 255), width=2)
        d.line([21, 6, 24, 3], fill=(238, 232, 214, 255), width=2)
        if action_pose:
            d.line([19, 17, 30, 12], fill=(138, 92, 48, 255), width=2)
            d.polygon([(26, 7), (32, 11), (28, 16)], fill=steel)
        else:
            d.line([19, 17, 27, 9], fill=(138, 92, 48, 255), width=2)
            d.polygon([(24, 6), (29, 9), (26, 13)], fill=steel)
    elif unit == "archer":
        # Tunic, hood/cap, yew longbow drawn RIGHT
        d.rectangle([12, 13, 21, 24], fill=primary)
        d.ellipse([13, 6, 21, 14], fill=skin)
        d.polygon([(12, 8), (17, 4), (22, 8)], fill=(66, 116, 56, 255))
        d.arc([19, 8, 28, 24], start=-75, end=75, fill=(156, 98, 44, 255), width=2)
        d.line([22, 9, 22, 23], fill=(228, 224, 212, 255))
        d.line([18, 16, 29, 16], fill=(214, 220, 230, 255))
    else:
        # Spy crouching cloak
        d.polygon([(10, 14), (21, 11), (25, 25), (10, 25)], fill=primary)
        d.polygon([(13, 7), (22, 8), (20, 15), (12, 14)], fill=(48, 54, 72, 255))
        d.point((19, 11), fill=(56, 216, 238, 255))
        d.line([21, 18, 28, 15], fill=steel, width=1)

    save_sprite(name, im)


def draw_portraits() -> None:
    specs = [
        ("portrait_ivan", (148, 48, 48, 255), (214, 172, 134, 255), (118, 72, 42, 255), "fur"),
        ("portrait_athena", (42, 108, 184, 255), (228, 184, 148, 255), (236, 188, 52, 255), "corinth"),
        ("portrait_alexander", (166, 44, 48, 255), (228, 184, 148, 255), (232, 184, 58, 255), "laurel"),
        ("portrait_caesar", (184, 38, 46, 255), (222, 176, 138, 255), (84, 168, 78, 255), "wreath"),
        ("portrait_genghis", (96, 68, 44, 255), (216, 168, 126, 255), (176, 182, 194, 255), "mongol"),
        ("portrait_napoleon", (38, 72, 146, 255), (232, 192, 158, 255), (34, 38, 54, 255), "bicorne"),
        ("portrait_geronimo", (136, 86, 52, 255), (196, 138, 98, 255), (224, 62, 52, 255), "band"),
        ("portrait_suntzu", (44, 116, 124, 255), (224, 182, 142, 255), (238, 194, 62, 255), "topknot"),
    ]
    for name, tunic, skin, accent, style in specs:
        im = new_canvas(40)
        d = ImageDraw.Draw(im)
        # Ornate gold medallion rim + dark navy velvet backdrop
        d.ellipse([3, 3, 36, 36], fill=(214, 166, 52, 255))
        d.ellipse([6, 6, 33, 33], fill=(24, 34, 62, 255))
        # Shoulders
        d.pieslice([8, 21, 31, 37], start=180, end=360, fill=tunic)
        # Head
        d.ellipse([14, 11, 25, 24], fill=skin)
        # Eyes
        d.point((17, 17), fill=OUTLINE)
        d.point((22, 17), fill=OUTLINE)
        # Headgear / beard per commander
        if style == "fur":
            d.rectangle([12, 8, 27, 13], fill=accent)
            d.polygon([(15, 21), (24, 21), (20, 27)], fill=(124, 72, 38, 255))
        elif style == "corinth":
            d.polygon([(13, 13), (20, 6), (26, 13), (24, 16), (15, 16)], fill=accent)
        elif style == "laurel":
            d.rectangle([14, 9, 25, 12], fill=accent)
        elif style == "wreath":
            d.arc([13, 9, 26, 16], start=180, end=360, fill=accent, width=2)
        elif style == "mongol":
            d.polygon([(13, 13), (20, 7), (26, 13)], fill=accent)
            d.line([16, 21, 14, 25], fill=(38, 34, 32, 255))
            d.line([23, 21, 25, 25], fill=(38, 34, 32, 255))
        elif style == "bicorne":
            d.polygon([(10, 12), (20, 6), (29, 12)], fill=accent)
        elif style == "band":
            d.rectangle([14, 11, 25, 13], fill=accent)
            d.line([23, 11, 26, 7], fill=(238, 236, 228, 255), width=2)
        elif style == "topknot":
            d.rectangle([17, 7, 22, 11], fill=accent)
            d.polygon([(16, 21), (23, 21), (20, 27)], fill=(214, 218, 224, 255))
        save_sprite(name, im)


def main() -> None:
    generate_backdrops()
    draw_tile_sprites()
    draw_tokens_and_fx()

    # 12 Side-View Tactical Soldiers
    draw_soldier("knight_blue_idle", "knight", True, False)
    draw_soldier("knight_blue_slash", "knight", True, True)
    draw_soldier("knight_red_idle", "knight", False, False)
    draw_soldier("knight_red_slash", "knight", False, True)
    draw_soldier("barbarian_blue_run", "barbarian", True, False)
    draw_soldier("barbarian_blue_axe", "barbarian", True, True)
    draw_soldier("barbarian_red_run", "barbarian", False, False)
    draw_soldier("barbarian_red_axe", "barbarian", False, True)
    draw_soldier("archer_blue_draw", "archer", True, True)
    draw_soldier("archer_red_draw", "archer", False, True)
    draw_soldier("spy_blue_sneak", "spy", True, True)
    draw_soldier("spy_red_sneak", "spy", False, True)

    draw_portraits()
    print(f"Generated 6 backdrops + 40 sprite sources in {ART_DIR}")


if __name__ == "__main__":
    main()
