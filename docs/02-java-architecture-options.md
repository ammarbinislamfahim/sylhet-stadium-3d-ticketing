# 02 — Pure-Java Architecture Options

To rebuild the application strictly in **Java** (targeting OpenJDK 25 + Maven), there are three realistic 3D rendering approaches. The main technical demands of the video are:
1. Rendering **thousands of individual 3D seats** smoothly at 60 FPS (with per-seat highlight/glow state).
2. Crisp **glowing emissive elements** (selected amber seats, stage gradient screens, volumetric-style spotlight beams, scrolling LED ribbon boards).
3. **Smooth spline/eased camera transitions** between bird's-eye overview, row preview, and 360° first-person seat sightlines.
4. **Clean 2D floating HUD** layered over the 3D viewport (top labels + bottom floating pill bar).

---

## Option A: LWJGL 3 (OpenGL 3.3+ Core) + Java 2D/NanoVG or Dear ImGui Java

- **How it works:** Direct GPU rendering in Java via LWJGL 3 (GLFW window + OpenGL shaders + instanced mesh rendering), with a lightweight 2D vector overlay (NanoVG via LWJGL, or ImGui-Java) for the HUD.
- **Strengths:**
  - **Instanced rendering (`glDrawElementsInstanced`):** Easily renders 15,000–25,000 seats in a handful of draw calls with per-seat color/emissive state.
  - **Custom GLSL shaders:** True bloom/glow post-processing for the amber selected seats, `ELARA` stage screens, and translucent additive spotlight cones.
  - **Scrolling LED ribbon boards:** Simple UV-offset texture scrolling on curved ribbon meshes.
  - **Full camera & picking control:** Raycasting or color-ID framebuffer picking for instant exact seat selection.
- **Trade-offs:**
  - More upfront graphics/shader setup compared to a high-level UI toolkit.
  - Requires matching LWJGL native classifier jars for Linux (automated via Maven).

## Option B: JavaFX 3D (`SubScene` + `PerspectiveCamera` + `StackPane` HUD)

- **How it works:** Standard JavaFX desktop app where a `SubScene` holds the 3D `Group` hierarchy and `PerspectiveCamera`, wrapped inside a `StackPane` that overlays standard JavaFX CSS-styled UI nodes (pill bar, labels, buttons).
- **Strengths:**
  - **Easiest HUD & styling:** Top labels and the floating bottom pill bar are standard JavaFX controls with CSS blur/rounded corners.
  - **Built-in 3D mouse picking:** `PickResult` automatically identifies clicked 3D nodes.
  - **Familiar Java architecture:** Pure JavaFX scene graph with `Timeline`/`Interpolator` animations for camera fly-throughs.
- **Trade-offs:**
  - **Scale limit on seats:** JavaFX 3D lacks hardware instancing and custom post-processing bloom shaders. Creating 15,000+ separate `Box`/`MeshView` nodes will severely degrade frame rate; you must merge static seats into chunked `TriangleMesh`es and swap/highlight only active sections or rows.
  - **Lighting fidelity:** No native volumetric spotlight cones or HDR bloom; stage glow and spotlight beams must be faked with alpha-blended cone meshes and emissive textures.

## Option C: jMonkeyEngine 3 (JME3)

- **How it works:** Full Java 3D game engine with scene graph, `FilterPostProcessor` (`BloomFilter`), geometry batching/instancing, and Lemur/Nifty/custom GUI overlay.
- **Strengths:**
  - Built-in bloom post-processing, lighting, camera interpolation, and raycasting out of the box without writing raw OpenGL boilerplate.
- **Trade-offs:**
  - Heavier engine abstractions and occasional compatibility friction with newer JDK versions (JDK 25) depending on module/reflection flags.

---

## Comparison Summary

| Criterion | Option A: LWJGL 3 (OpenGL) | Option B: JavaFX 3D | Option C: jMonkeyEngine 3 |
|---|---|---|---|
| **Visual match to video (glow, haze, spotlights)** | Highest (custom shaders + bloom) | Moderate (faked via alpha/textures) | High (built-in bloom filter) |
| **15k+ seat performance** | Excellent (GPU instancing) | Needs mesh batching workarounds | Good (geometry batching/instancing) |
| **Floating pill HUD ease** | Moderate (NanoVG / ImGui) | Easiest (JavaFX CSS nodes) | Moderate (Lemur / JME UI) |
| **JDK 25 + Maven smoothness** | High | High | Moderate |
| **Build complexity** | Medium–High | Low–Medium | Medium |

## Recommendation

- **Pick Option A (LWJGL 3 + OpenGL + NanoVG)** if visual fidelity (the exact glowing seats, stage bloom, volumetric spotlights, crisp curved ribbon boards, and silky 60 FPS fly-throughs across thousands of seats) is the top priority.
- **Pick Option B (JavaFX 3D)** if you want faster UI iteration, standard Java desktop controls for checkout/filtering panels, and are comfortable optimizing seat geometry into merged section meshes.
