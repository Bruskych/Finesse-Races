# Finesse Races — Block Tags Guide

A reference list of datapack block tag files used by race abilities in Finesse Races.
All files are located at: `data/finesse_races/tags/blocks/<tag_name>.json`

## Block Tag List

| File Name | Race | Ability | Purpose |
| :--- | :--- | :--- | :--- |
| `psychosis_sight_blockers.json` | Enderian (`enderian`) | Psychosis (`EnderPsychosisAbility`) | Blacklist of non-occluding blocks that still block eye contact when their collision shape intersects the line of sight (for example, solid doors and trapdoors without windows). Open doors/trapdoors do not block sight. |

## Tag Details

### `psychosis_sight_blockers.json`
- Race: Enderian (`enderian`)
- Ability: Psychosis (`EnderPsychosisAbility`)
- Path: `data/finesse_races/tags/blocks/psychosis_sight_blockers.json`
- What to put here: solid blocks without `.noOcclusion()` override — solid doors (`spruce_door`, `dark_oak_door`, `birch_door`, `crimson_door`, `warped_door`), solid trapdoors (`spruce_trapdoor`, `dark_oak_trapdoor`, `crimson_trapdoor`, `warped_trapdoor`), or optional modded opaque non-full blocks. Do not add doors/trapdoors with windows or holes (such as `oak_door` or `iron_door`).
- How it works: full opaque cubes (`canOcclude() == true`), lava, slabs, and stairs are handled automatically. Blocks in this blacklist are tested by their actual `getCollisionShape`, so they only block Psychosis when physically crossing the eye-to-eye ray.

## Adding Modded Blocks Safely

Use `{ "id": "modid:block_name", "required": false }` for blocks from optional third-party mods so removing a mod does not break the tag. Groups are supported with `#` (for example, `{ "id": "#minecraft:walls", "required": false }`).

## Example

```json
{
  "replace": false,
  "values": [
    "minecraft:spruce_door",
    "minecraft:dark_oak_door",
    "minecraft:birch_door",
    "minecraft:crimson_door",
    "minecraft:warped_door",
    "minecraft:spruce_trapdoor",
    "minecraft:dark_oak_trapdoor",
    "minecraft:crimson_trapdoor",
    "minecraft:warped_trapdoor"
  ]
}
```

Use `/reload` in-game to apply datapack changes immediately.