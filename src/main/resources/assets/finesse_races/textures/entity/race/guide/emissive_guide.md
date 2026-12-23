# Finesse Races — Emissive Skin Textures Guide (`_e.png`)

Optional glowing overlay textures for custom race body parts.
They render at full brightness in the dark (similar to spider/enderman eyes or Warden markings), both in third-person and on the first-person hand.

## 1. How It Works

Every emissive texture is **completely optional**.
Whenever `RaceSkinResolver` resolves a base part texture (`<part>.png`), it automatically checks for a matching file with the `_e.png` suffix in the **exact same folder**:

| Base Texture    | Optional Emissive Overlay |
|-----------------|---------------------------|
| `head.png`      | `head_e.png`              |
| `body.png`      | `body_e.png`              |
| `arms_wide.png` | `arms_wide_e.png`         |
| `arms_slim.png` | `arms_slim_e.png`         |
| `legs.png`      | `legs_e.png`              |

### Folder Priority
Emissive lookup follows the exact folder where the base texture was found:
1. `assets/finesse_races/textures/entity/race/<race_id>/custom/<uuid>/<part>_e.png`
2. `assets/finesse_races/textures/entity/race/<race_id>/vanilla/<skin_name>/<part>_e.png`
3. `assets/finesse_races/textures/entity/race/<race_id>/default/<part>_e.png`

> Note: An emissive file only activates alongside a resolved base texture in the same folder. If `<part>_e.png` is missing, nothing extra is rendered (zero FPS overhead).

## 2. How to Draw an `_e.png` Texture

1. Duplicate the base 64×64 PNG (e.g., `arms_wide.png` → `arms_wide_e.png`).
2. Keep the **exact same 64×64 UV layout** as described in `size_guide.md` (including the 2nd layer / overlay regions).
3. Erase all pixels that should **not** glow (leave them 100% transparent, `alpha = 0`).
4. Leave or paint only the glowing details (runes, veins, eyes, markings). Semi-transparent pixels are supported for soft glow edges.

## 3. Rendering & Behavior

- **Full brightness:** Uses `RenderType.entityTranslucentEmissive(..., false)` with `LightTexture.FULL_BRIGHT`, ignoring cave darkness and night shadows.
- **Third-person & First-person:** Works on all replaced parts in `RaceLimbsLayer` and on the player's first-person arm/sleeve in `FirstPersonHandController`.
- **Skin Customization & States:** Respects vanilla 2nd-layer toggles (Hat, Jacket, Sleeves, Pants), player invisibility (hidden / 15% alpha for teammates), and hurt flash overlays.
- **Shaders:** Compatible with Iris / Oculus emissive pipelines.

## 4. Multiplayer & Server Compatibility

- **Dedicated server safe:** All texture resolution and rendering runs strictly on the physical client (`Dist.CLIENT`). The server never loads these classes and sends zero extra packets.
- **Server resource packs:** Any `_e.png` textures bundled inside the mod or distributed via a server resource pack are visible to all connected players automatically.

## Quick Notes
- Press `F3 + T` in-game to hot-reload `_e.png` changes immediately (clears `RaceSkinResolver` cache).
- If a race uses both Classic (`arms_wide.png`) and Slim (`arms_slim.png`) models, provide both `arms_wide_e.png` and `arms_slim_e.png` so Slim-skin players also see the glow.