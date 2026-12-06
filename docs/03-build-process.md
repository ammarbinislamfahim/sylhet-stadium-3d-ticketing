# 03 — Phased Rebuild Process (Java Only)

This document outlines the end-to-end engineering process to rebuild the 3D concert ticketing experience in pure Java once the architecture option and product scope are finalized.

---

## Phase 1: Project Setup & Core Viewport
- **Goal:** Establish a clean Maven project on OpenJDK 25 with a deterministic render/update loop and resizable window.
- **Deliverables:**
  - Maven `pom.xml` configured for JDK 25 and the chosen 3D/HUD libraries.
  - Core application entry point, window lifecycle, input manager (mouse position, drag-to-pan, scroll-to-zoom, click vs. drag threshold), and frame delta timer.
  - Basic coordinate system definition (arena centered at `(0, 0, 0)`, units in meters, Y-up, stage oriented at `+X` as seen in the top-down view).

## Phase 2: Parametric Arena & Stage Geometry
- **Goal:** Generate the Caldera Arena 3D layout procedurally from structured venue configuration data (JSON/Java records) rather than hardcoding positions.
- **Deliverables:**
  - **Venue Data Model:** `ArenaConfig`, `Tier` (`UPPER`, `SUITE`, `LOWER`, `FLOOR`), `Section`, `Row`, `Seat` (with price, status, world position, and seat facing quaternion toward the stage/B-stage).
  - **Bowl Structure:** Oval/stadium parametric sweep generating tiered risers, radial stair aisles, and perimeter walls.
  - **Floor & Stage:**
    - Main stage platform, central backdrop screen, and two angled flanking vertical banners (`ELARA`).
    - Central catwalk connecting main stage to circular B-stage.
    - Floor seating blocks + two FOH/mix booth enclosures positioned behind the B-stage.

## Phase 3: Seat Geometry, Batching/Instancing & Selection Picking
- **Goal:** Render thousands of bowl and floor seats at high frame rates with distinct visual states.
- **Deliverables:**
  - **Seat Meshes:**
    - Bowl seat model (upholstered cushion, backrest, armrests in dark brown/charcoal).
    - Floor folding chair model (slim frame + seat/backrest).
  - **Seat Visual States:** Default dark, hovered highlight, available/featured row glow (warm amber/yellow), selected seat, and unavailable/sold.
  - **3D Picking:** Mouse-to-ray intersection (or ID-buffer picking) mapping cursor clicks cleanly to a specific `Section`, `Row`, or `Seat`.

## Phase 4: Lighting, Ribbon Boards & Stage Atmosphere
- **Goal:** Match the concert arena mood and glowing elements seen in the video.
- **Deliverables:**
  - **Stage Visuals:** Pink/purple/orange gradient textures with bold `ELARA` / `AFTERGLOW` artwork on the center screen and flanking banners.
  - **Overhead Spotlights:** Truss bar with angled translucent light-beam cones and floor/stage bounce illumination.
  - **LED Ribbon Boards:** Dynamic texture atlas (rendered via Java2D `BufferedImage` / `Graphics2D` at startup) displaying `CALDERA ARENA`, `ELARA AFTERGLOW WORLD TOUR`, and tier pricing (`UPPER LEVEL FROM $95`, `SUITE LEVEL FROM $380`, `LOWER LEVEL FROM $145`), animated smoothly around the oval ring via UV scrolling.
  - **Glow / Fog:** Subtle distance fog/haze across the upper rafters and bloom/emissive glow on selected seats and stage screens.

## Phase 5: Camera Controller & Sightline Transitions
- **Goal:** Replicate the signature camera choreography from the video.
- **Camera Modes:**
  1. **`OVERVIEW`:** High bird's-eye angle framing the full oval arena; supports subtle tilt/orbit and section hover.
  2. **`FLY_TO_ROW`:** Smooth cubic/quintic Bezier spline + quaternion `slerp` diving down past the ribbon boards and settling directly in front of the chosen row.
  3. **`SEAT_FIRST_PERSON`:** Drops camera to seated eye height (`seatPos + eyeOffset`), facing the stage; allows smooth clamped 360° yaw/pitch mouse-drag panning to inspect neighboring seats, FOH obstructions, and opposite bowls.
  4. **`FLY_TO_OVERVIEW`:** Smooth reverse pull-out returning cleanly to the bird's-eye view.
- **UX Polish:** Smooth damping/inertia on first-person look and safe collision/floor clamping so the camera never clips through risers or seats.

## Phase 6: 2D Floating HUD & Ticketing State Flow
- **Goal:** Layer the minimal UI over the 3D viewport and wire interactive seat booking.
- **Deliverables:**
  - **Corner Branding:** Top-left `CALDERA ARENA`, top-right `ELARA - AFTERGLOW WORLD TOUR`.
  - **Bottom Floating Pill Bar:** Context-aware pill displaying:
    - Overview hint / tier filter or hovered section info.
    - In row/seat view: `Section • Row • Seat • $Price`, `Back to Arena`, and the amber `Select Seat` / `Continue` CTA button.
  - **Ticketing State (Scope-Dependent):** Simulated seat map inventory (or persistent storage/checkout flow if full ticketing is desired).

## Phase 7: Testing, Profiling & Packaging
- **Goal:** Verify visual accuracy, smooth performance, and easy launch.
- **Deliverables:**
  - Automated unit tests for arena geometry math, seat coordinate/orientation generation, ray picking, and camera spline interpolation.
  - Frame-time profiling ensuring 60 FPS under full seat count.
  - Runnable JAR / Maven execution command (`mvn exec:java` or shaded package) with clear run instructions.
