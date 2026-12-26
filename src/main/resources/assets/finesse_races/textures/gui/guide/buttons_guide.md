# Finesse Races — `buttons.png` Coordinates Guide

All interactive buttons and pagination indicators live in `buttons.png` (`256×256 px`).
Button states are stacked vertically in columns (Normal → Hovered → Disabled), and pagination dots are stacked vertically as Active → Inactive → Hovered.

---

## Navigation & Action Buttons `(X, Y)`

| Element | Size | Normal `(X, Y)` | Hovered `(X, Y)` | Disabled `(X, Y)` | Notes |
|---|---|---|---|---|---|
| Panel / Card Previous (`<`) | `12×12 px` | `(0, 0)` | `(0, 12)` | `(0, 24)` | Used in panels and ability cards |
| Panel / Card Next (`>`) | `12×12 px` | `(12, 0)` | `(12, 12)` | `(12, 24)` | Used in panels and ability cards |
| Wide Action Button | `20×20 px` | `(196, 0)` | `(196, 20)` | `(196, 40)` | Nine-Slice (`9 / 2`) for Select / Close |
| Global Previous Race (`<`) | `20×20 px` | `(216, 0)` | `(216, 20)` | `(216, 40)` | Left side of the selection screen |
| Global Next Race (`>`) | `20×20 px` | `(236, 0)` | `(236, 20)` | `(236, 40)` | Right side of the selection screen |

---

## Pagination Dots `(X, Y)`

| Element | Size | Active `(X, Y)` | Inactive `(X, Y)` | Hovered `(X, Y)` |
|---|---|---|---|---|
| Main Race Pagination (`DotPaginationWidget`) | `12×8 px` | `(24, 0)` | `(24, 8)` | `(24, 16)` |
| Mini Panel Pagination (`MiniDotPaginationWidget`) | `8×8 px` | `(36, 0)` | `(36, 8)` | `(36, 16)` |

---

## 3D Preview Corner Toggle Buttons `(X, Y)`

Stacked in the top-right corner of the 3D Player Preview box (order from top to bottom: **Day/Night → Hitbox → Pose**). Each sprite is `12×12 px`:

| Button / State | Normal `(X, Y)` | Hovered `(X, Y)` | Disabled `(X, Y)` | Description |
|---|---|---|---|---|
| Day Lighting (Sun) | `(0, 220)` | `(0, 232)` | `(0, 244)` | Standard bright preview lighting |
| Night Lighting (Moon) | `(12, 220)` | `(12, 232)` | `(12, 244)` | Dark lighting to showcase `_e.png` emissives |
| Pose 1 (Standing) | `(24, 220)` | `(24, 232)` | `(24, 244)` | Standing upright pose |
| Pose 2 (Sitting) | `(36, 220)` | `(36, 232)` | `(36, 244)` | Sitting pose (hips grounded) |
| Pose 3 (Lying) | `(48, 220)` | `(48, 232)` | `(48, 244)` | Lying / prone pose |
| Hitbox OFF | `(60, 220)` | `(60, 232)` | `(60, 244)` | F3+B hitbox overlay hidden |
| Hitbox ON | `(72, 220)` | `(72, 232)` | `(72, 244)` | F3+B hitbox + red eye-level ring visible |