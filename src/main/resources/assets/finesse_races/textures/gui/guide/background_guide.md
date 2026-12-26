# Finesse Races — `background.png` Coordinates Guide

## Stretched Nine-Slice (`renderNineSlice`)

Most panels, cards, and header plates in `background.png` (`256×256 px`) scale using standard **Nine-Slice (9-patch)** slicing:

```text
+--------+--------------------+--------+
| Corner |   Top Edge (X)     | Corner |
+--------+--------------------+--------+
| Left   |                    | Right  |
| Edge   |   Center (1×1 px)  | Edge   |
| (Y)    |   Stretched 2D     | (Y)    |
+--------+--------------------+--------+
| Corner |  Bottom Edge (X)   | Corner |
+--------+--------------------+--------+
```

* **Corners:** Rendered unstretched at 1:1 scale. Place borders, bevels, and corner details here.
* **Edges (Top/Bottom & Left/Right):** Stretched along a single axis to span between the corners.
* **Center:** A **1×1 px** area stretched across the entire interior fill. Keep it solid/clean to avoid stretching artifacts.

## Tiled Nine-Slice (`renderTiledNineSlice`)

The **3D Player Preview** background uses **Tiled Nine-Slice** (`18×18 px`: `8 px` corners, `2 px` repeating center/edges):

* **Corners (`8×8 px`):** Rendered unstretched at 1:1 scale.
* **Edges & Center (`2 px` tiles):** Repeated 1:1 as tiles instead of stretching, preserving pixel-art patterns (such as the top checkerboard).
* The preview widget snaps its width and height to even numbers so the `2 px` repeating edge always connects seamlessly with the corners.

---

## Panel, Card & Preview Coordinates `(X, Y)`

Top-left origin coordinates in `background.png`:

| Element | Origin `(X, Y)` | Sprite Size | Slice `(Corner / Center)` | Mode |
|---|---|---|---|---|
| Left panel (Abilities) | `(0, 0)` | `17×17 px` | `8 / 1` | Stretched |
| Center panel (Race Story) | `(0, 17)` | `17×17 px` | `8 / 1` | Stretched |
| Right panel (Traits & Preview) | `(0, 34)` | `17×17 px` | `8 / 1` | Stretched |
| Ability & Story card background | `(0, 51)` | `9×9 px` | `4 / 1` | Stretched |
| "Abilities" header plate | `(17, 0)` | `9×9 px` | `4 / 1` | Stretched |
| "Race Story" header plate | `(17, 17)` | `9×9 px` | `4 / 1` | Stretched |
| Traits plate background | `(35, 43)` | `9×9 px` | `4 / 1` | Stretched |
| 3D Player Preview background | `(238, 34)` | `18×18 px` | `8 / 2` | Tiled |

---

## Race Header Plate Coordinates `(X, Y)`

Top-left origin coordinates in `background.png` (each plate is `9×9 px`, slice `4 / 1`, Stretched Nine-Slice):

| Race | Origin `(X, Y)` |
|---|---|
| Aquan | `(35, 34)` |
| Vampire | `(44, 34)` |
| Enderian | `(53, 34)` |
| Demon | `(62, 34)` |
| Avian | `(71, 34)` |
| Alien | `(80, 34)` |
| Dwarf | `(89, 34)` |
| Mechar | `(98, 34)` |
| Undead | `(107, 34)` |
| Verdian | `(116, 34)` |
| Werewolf | `(125, 34)` |