# Finesse Races — Custom Limb Textures Guide

Textures live in your resource pack at:
`assets/finesse_races/textures/entity/race/<race_id>/`

## 1. Folders & Priority

Lookup checks in this order (first match wins; missing files fall back to vanilla):

1. Personal synced skin (Multiplayer-ready, no resource pack needed):
   `<game_dir>/finesse_races/skins/<race_id>/<part>.png`
   Ready-to-edit PNG copies of all default race textures are auto-exported into `<game_dir>/finesse_races/skins/_templates/<race_id>/`. Copy a template into `<race_id>/`, draw your skin, and press `F3 + T` — other players on the server will automatically see your individual skin.
2. Vanilla skin variant (Resource pack / Mod):
   `assets/finesse_races/textures/entity/race/<race_id>/vanilla/<skin_name>/<part>.png`
   Matches built-in skins (`steve`, `alex`, `ari`, `efe`, `kai`, `makena`, `noor`, `sunny`, `zuri`).
3. Default race texture (Resource pack / Mod):
   `assets/finesse_races/textures/entity/race/<race_id>/default/<part>.png`
   Fallback texture for all other players.

> Limits for personal synced skins: PNG format, max `128×128` px, max `32 KB` per file, up to `16` files per player. Can be toggled on servers via `config/finesse_races/common.toml` (`Allow Custom Player Skins`).

## 2. 64×64 UV Layout & 2nd Layer (Overlay)

All sheets are 64×64 PNGs with alpha transparency.

### Paired Limbs (arms_wide.png, arms_slim.png, legs.png) — 2×2 Grid
- (0, 0) — Left Base
- (32, 0) — Left Overlay (2nd layer)
- (0, 32) — Right Base
- (32, 32) — Right Overlay (2nd layer)

### Single Parts (head.png, body.png) — Stacked Vertically
- (0, 0) — Base (Head / Body)
- (0, 32) — Overlay / 2nd Layer (Hat / Jacket)

## 3. Box-UV Coordinates Inside a Block (U, V)

Given cube size W (width), H (height), D (depth) from (U, V):

```text
           [Top: W×D]  [Bottom: W×D]
[Right: D×H][Front: W×H][Left: D×H][Back: W×H]
```

| Face   | Top-Left (x, y)     | Size (width × height) |
|--------|---------------------|-----------------------|
| Top    | (U + D, V)          | W × D                 |
| Bottom | (U + D + W, V)      | W × D                 |
| Right  | (U, V + D)          | D × H                 |
| Front  | (U + D, V + D)      | W × H                 |
| Left   | (U + D + W, V + D)  | D × H                 |
| Back   | (U + 2D + W, V + D) | W × H                 |

### Base Sizes + Race Deltas
- Head: 8 × 8 × 8
- Body: 8 × 12 × 4
- Arm: 4 × 12 × 4 (wide) or 3 × 12 × 4 (slim)
- Leg: 4 × 12 × 4

Add widthDelta, lengthDelta, depthDelta to get W, H, D (min 1px per axis). Keep 2W + 2D <= 32 and H + D <= 32 so faces stay inside their 32×32 area.

## Quick Notes
- 2nd layer respects vanilla Skin Customization toggles (Hat, Jacket, Sleeves, Pants). Keep unused overlay pixels transparent.
- Press F3 + T in-game to reload textures without restarting.