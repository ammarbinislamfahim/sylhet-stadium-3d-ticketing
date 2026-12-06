# 01 — Reference Video Breakdown & Functional Specification

This document captures the exact visual elements, layout, and interactive flow observed in the 31-second reference video (`CALDERA ARENA` / `ELARA - AFTERGLOW WORLD TOUR`).

## 1. Venue & Event Identity

- **Venue Name:** `CALDERA ARENA`
- **Event / Tour Name:** `ELARA - AFTERGLOW WORLD TOUR`
- **Pricing Tiers (shown on LED ribbon boards):**
  - **Upper Level:** `UPPER LEVEL FROM $95`
  - **Suite Level:** `SUITE LEVEL FROM $380`
  - **Lower Level:** `LOWER LEVEL FROM $145`
  - **Floor:** Folding-chair floor sections surrounding the catwalk and B-stage, extending back past the FOH/mix booths.

## 2. Physical 3D Scene Anatomy

### Arena Bowl
- **Shape:** Oval/stadium multi-tier bowl enclosing a rectangular arena floor.
- **Tiers (bottom to top):**
  1. **Lower Level:** Steeply raked tiered seating with dark upholstered seats (`brown/tan` back/armrest detail visible up close; highlighted seats glow `warm amber/yellow-orange`).
  2. **Suite Level:** Mid-bowl ring separated by a wide LED ribbon fascia (`SUITE LEVEL FROM $380`).
  3. **Upper Level:** Top-tier raked bowl above the upper ribbon board (`UPPER LEVEL FROM $95`).
- **Aisles & Vomitories:** Radial stairways and section dividers breaking the bowl into selectable sections.

### Arena Floor
- **Floor Seating:** Dense grid of dark folding chairs arranged in blocks separated by walkways.
- **FOH / Mix Booths:** Two dark rectangular sound/lighting control enclosures positioned on the floor behind the B-stage (visible up close in the floor sightline at `0:22–0:31`).

### Stage, Catwalk & Lighting
- **Main Stage (Right end in top-down view):**
  - Elevated wide stage deck with dark framing.
  - Large central LED backdrop screen (`ELARA`).
  - Two flanking tall vertical banners displaying `ELARA` (and tour subtext) over glowing pink, purple, and orange gradients.
- **Catwalk & B-Stage:**
  - Narrow central runway extending from the main stage into the floor.
  - Circular B-stage at the end of the catwalk, surrounded by floor seating blocks.
- **Atmospheric Lighting:**
  - Overhead truss spotlights casting angled light beams downward onto the main stage and catwalk.
  - Subtle atmospheric haze/dimness across the bowl so the stage, LED ribbon boards, and selected seats stand out.

### LED Ribbon Boards
- Continuous horizontal LED strips wrapping the bowl facias and floor perimeter walls.
- Scroll/display alternating messages:
  - `ELARA AFTERGLOW WORLD TOUR`
  - `CALDERA ARENA`
  - `UPPER LEVEL FROM $95`
  - `SUITE LEVEL FROM $380`
  - `LOWER LEVEL FROM $145`

## 3. 2D HUD Overlay

- **Top-Left:** Small crisp white label `CALDERA ARENA`.
- **Top-Right:** Small crisp white label `ELARA - AFTERGLOW WORLD TOUR`.
- **Bottom-Center (active when zoomed into a seat/row):**
  - Dark translucent floating pill bar.
  - Displays selected section/row/seat metadata and an amber/yellow primary action button.

## 4. Camera & Interaction State Machine (Observed Sequence)

1. **`0:00–0:03` — Bird's-Eye Overview:**
   - Top-down orthographic-like high-angle 3D view showing the full oval arena, stage on the right, and floor grid.
   - Mouse cursor hovers over a section in the upper-left bowl.
2. **`0:03–0:06` — Bowl Fly-Through:**
   - Clicking a section triggers a smooth, curved camera transition plunging down into the bowl past the Upper/Suite/Lower LED ribbon boards.
   - Camera settles in front of the selected row; 5 front-row seats are illuminated in glowing amber/yellow against darker rows behind them.
3. **`0:06–0:13` — Lower-Level First-Person Seat View:**
   - Camera drops into seat eye-height and rotates toward the stage.
   - User smoothly pans right across the floor, opposite bowl, and adjacent tan/brown seats, then pans back left to center on the `ELARA` stage.
4. **`0:13–0:18` — Zoom Back to Overview:**
   - Camera smoothly pulls upward and outward, returning to the full bird's-eye overview.
5. **`0:18–0:22` — Floor Seat Fly-Through:**
   - From overview, camera flies diagonally down toward a floor section behind the B-stage and near the FOH booths, highlighting a target folding chair in glowing amber/yellow.
6. **`0:22–0:31` — Floor First-Person Seat View:**
   - Camera drops to seated eye level behind the glowing row of floor chairs.
   - Foreground shows the two dark FOH/mix booths on the right, rows of floor chairs ahead, the B-stage, and the glowing main stage.
   - User pans right toward the perimeter LED wall (`CALDERA ARENA • ELARA AFTERGLOW WORLD TOUR`) and upper `SUITE LEVEL` ribbon, then pans back left to the stage.
