# 3D Venue Ticketing (Pure Java Rebuild — Sylhet International Cricket Stadium)

Dedicated project workspace for rebuilding the interactive 3D venue ticketing interface shown in the reference video (**Caldera Arena — Elara: Afterglow World Tour** interaction & 3D sightline flow) using **Java only**, now adapted for **Sylhet International Cricket Stadium (SICS)** with **live selected-seat pricing + 3D sightline view**.

## Constraints & Environment

- **Language Constraint:** Pure Java only (no JavaScript/WebGL/browser frontend).
- **Detected Toolchain:**
  - OpenJDK `25.0.5`
  - Apache Maven (`/usr/bin/mvn`)
- **Current Status:** Documentation & design phase only (no source code generated yet).

## Documentation Index

1. [01 — Video Breakdown & Functional Spec](docs/01-video-breakdown.md)  
   Reference video interaction model: camera transitions, seat states, LED boards, and HUD layout.
2. [02 — Pure-Java Architecture Options](docs/02-java-architecture-options.md)  
   Comparison of Java 3D approaches (LWJGL 3 / OpenGL, JavaFX 3D, jMonkeyEngine) and trade-offs for rendering, shaders, and HUD overlays.
3. [03 — Phased Rebuild Process](docs/03-build-process.md)  
   Step-by-step build sequence from empty Maven project to interactive 3D sightline ticketing app.
4. [04 — Sylhet International Cricket Stadium Data & Spec](docs/04-sylhet-stadium-data.md)  
   Architectural, spatial, visual, and BDT seat-pricing data for SICS (from Bashat Architects Engineers Ltd. / Context BD & BCB ticketing specs) plus the seat-price + 3D sightline feature plan.
