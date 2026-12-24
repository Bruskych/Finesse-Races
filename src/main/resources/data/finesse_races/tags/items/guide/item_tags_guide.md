# Finesse Races — Item Tags Guide

A simple list of item tag files used by race abilities in Finesse Races.
All files are located in: `data/finesse_races/tags/items/`

## Item Tag List

| File | Race | Ability | What it does |
| :--- | :--- | :--- | :--- |
| `psychosis_masks.json` | Enderian | Psychosis | Head items listed here hide a player's or mob's eyes, so looking at them will not trigger Psychosis (for example, carved pumpkins, mob heads, or custom masks/goggles). |

## Notes

- All vanilla mob heads/skulls (zombie, skeleton, creeper, player, dragon, etc.) and most modded skull blocks work automatically — you do not need to list them one by one.
- Snow Golems with a pumpkin are also ignored automatically until their pumpkin is sheared off.
- `#forge:heads` and `#c:heads` are included by default for compatibility with modded heads.
- For custom masks or goggles from other mods, use `{ "id": "modid:item_name", "required": false }` so removing a mod will not break the list.

## Example (`psychosis_masks.json`)

```json
{
  "replace": false,
  "values": [
    "minecraft:carved_pumpkin",
    { "id": "#c:heads", "required": false },
    { "id": "#forge:heads", "required": false }
  ]
}
```

Run `/reload` in-game to apply your changes.