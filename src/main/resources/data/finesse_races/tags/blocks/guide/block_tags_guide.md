# Finesse Races — Block Tags Guide

A simple list of block blacklist files used by race abilities in Finesse Races.
All files are located in: `data/finesse_races/tags/blocks/`

## Block Tag List

| File | Race | Ability | What it does |
| :--- | :--- | :--- | :--- |
| `psychosis_sight_blockers.json` | Enderian | Psychosis | Blocks listed here stop eye contact from triggering Psychosis (for example, closed solid doors, trapdoors, or walls). |

## Notes

- Open doors and trapdoors do not block sight — only when they are physically between your eyes and the target.
- Full solid blocks (stone, dirt, planks, etc.), lava, slabs, and stairs already block sight automatically.
- Transparent blocks (glass, panes, ice, bars, fences, leaves, water) let sight pass through.
- For blocks from other mods, use `{ "id": "modid:block_name", "required": false }` so removing a mod will not break the list.
- You can also add whole block groups with `#`, for example `{ "id": "#minecraft:walls", "required": false }`.

## Example (`psychosis_sight_blockers.json`)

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

Run `/reload` in-game to apply your changes.