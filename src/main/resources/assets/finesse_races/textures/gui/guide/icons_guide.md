# Finesse Races — HUD Icons (`icons.png`) Guide

## `icons.png` — Hunger Bar Layout

Custom hunger icons are arranged horizontally along the top row of `icons.png` using a fixed **9×9 px** tile grid with no spacing between sprites (`0 px` padding):

- Normal State: Default hunger bar fill (full and half units).
- Debuff State (Green): Replaces the standard fill when the player has negative effects (e.g., Hunger, Poison).
- Buff State (Gold): Replaces the standard fill when the player has positive food buffs (e.g., Nourishment from Farmer's Delight).

---

## Hunger Icon Coordinates `(X, Y)`

Top-left origin coordinates in `icons.png` (each icon is `9×9 px`):

| Icon / State | Origin `(X, Y)` | Description |
|---|---|---|
| Empty | `(0, 0)` | Empty hunger slot background |
| Full (Default) | `(9, 0)` | Full hunger unit (normal state) |
| Half (Default) | `(18, 0)` | Half hunger unit (normal state) |
| Full (Debuff) | `(27, 0)` | Full hunger unit with negative effects (e.g., Hunger, Poison) |
| Half (Debuff) | `(36, 0)` | Half hunger unit with negative effects (e.g., Hunger, Poison) |
| Full (Buff) | `(45, 0)` | Full hunger unit with positive buffs (e.g., Farmer's Delight Nourishment) |
| Half (Buff) | `(54, 0)` | Half hunger unit with positive buffs (e.g., Farmer's Delight Nourishment) |