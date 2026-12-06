# 04 — Sylhet International Cricket Stadium (SICS): Architectural, Design & Ticketing Specification

This document compiles verified architectural, spatial, visual, and ticketing data for **Sylhet International Cricket Stadium (SICS)** to replace the generic concert arena (`CALDERA ARENA`) in the pure-Java 3D ticketing application, while preserving the reference video's camera choreography and adding **live selected-seat pricing** alongside the **3D sightline view**.

---

## 1. Project & Venue Identity

- **Venue Name:** Sylhet International Cricket Stadium (originally *Sylhet Divisional Stadium*, built 2007)
- **Location:** Lakatura hilly region (Lakkatura Tea Estate area), Sylhet, Bangladesh (`~24°55'15"N, 91°52'07"E`)
- **Client / Authorities:** National Sports Council (Executing Authority: Ministry of Youth & Sports); Requiring Authority: Bangladesh Cricket Board (BCB)
- **Architectural Consultant (2014 ICC World T20 Upgrade):** **Bashat Architects Engineers Ltd.**
  - **Team Leader & Principal Architect:** Ar. Masudur Rahman Khan
  - **Associates:** Ar. Arif Anowar, Ar. Shubra Das, Ar. Johirul Islam Jhony
  - **Structural Consultants:** En. Dr. M. Shamim Z. Bosunia (Civil), En. A.H.M. Mahbubur Rahman (Civil), En. Ratan Kumar Shikdar
  - **Electrical Consultant:** En. Iqbal Hossain
  - **Sanitary & Plumbing:** En. Ashrar Afridi Khan
  - **Opening Date (Upgrade):** 28 February 2014 (Context BD profile entry year: 2017; published 11 March 2018)
  - **Approx. Upgrade Budget:** ~101 crore BDT
- **Primary Source:** [Context BD — Sylhet International Cricket Stadium | Bashat Architects Engineers Ltd.](https://contextbd.com/sylhet-international-cricket-stadium-bashat-architects-engineers-ltd/)

---

## 2. Site Dimensions, Playing Field & Orientation

| Attribute | Specification | Notes for 3D Modeling |
|---|---|---|
| **Overall Stadium Footprint** | ~615 ft × 485 ft (~187.5 m × 147.8 m) | Original ground dimensions; outer perimeter road & hillocks extend beyond |
| **Spectator Capacity** | ~18,500 (sources cite ~18,000–18,500; later estimates up to 22,000) | Target ~16,000–18,500 individual seats + Green Gallery grass spots |
| **Wicket Axis Orientation** | **North–South** | Align `-Z` = North (Grand Stand) and `+Z` = South (Media Center), or `+X`/`-X` consistently in Java |
| **Center Pitch Square** | **5 pitches** (`CENTER WICKET PITCH 5 NOS.`) | Standard 22-yard (20.12 m) pitch strips at center with crease markings & stumps |
| **Inner Fielding Circle** | 30-yard (~27.43 m) oval around wicket ends | White painted inner-ring boundary line |
| **Playing Boundary** | Compact international ground (~58–70 m / 63–76 yd; min ~55–65 m, max ~70 yd) | Oval boundary rope/advertising cushions (`TOBLERONE` LED/printed boundary boards) |
| **Bowling Ends** | **UCB End** & **Runner End** | Displayed on HUD / sightlines |
| **Outfield Surface** | Mowed striped grass turf with sub-surface drainage | Alternating light/medium green mowing bands perpendicular to pitch axis |
| **Adjacent Facility** | Outer Practice Ground & Parking (`Ground 2`, 8.73 acres) | Located outside the southern boundary (`Southern Entry-03`) |

---

## 3. Architectural & Structural Zones (Around the Oval)

From the Bashat Architects Master Plan, Section A-A drawings, 3D renders, and site photographs:

### A. North Wicket End — Grand Stand (New Structure)
- **Role:** Primary flagship pavilion & VIP hospitality building built from scratch at the northern wicket end.
- **Levels & Program:** **4 structural levels** housing **4 team dressing rooms**, player & match-official zones, VIP/corporate hospitality boxes, and open tiered VIP seating balconies.
- **Roof Geometry:** Signature **red terracotta pitched multi-gable roof** echoing local Sylheti/Assam-type architectural heritage — **11 gable peaks** across the span (**5 West + 1 taller central gable + 5 East**).
- **Seating Layout:** Split symmetrically around a central dark sightscreen bay into **East Wing** and **West Wing**, each with a **Lower** stepped concrete tier and an **Upper** balcony/terrace tier (**Grand Stand Upper & Lower — East & West**).
- **Exterior / Access:** Main Entry (`Main Gate-01`) and players/VIP parking lot immediately behind (north of) the building.

### B. South Wicket End — Media Center (Remodeled Pavilion)
- **Role:** Converted from the 2007 pavilion building to satisfy ICC wicket-end broadcast alignment.
- **Facade & Form:** Striking **4-level cantilevered white concrete trapezoidal portal frame** flaring outward toward the pitch, with vertical `MEDIA CENTER` signage on the flank:
  1. **Ground Level:** Central black sightscreen wall flanked by two dark stepped seating banks + rolling metal sightscreen frame on the outfield apron.
  2. **Levels 2 & 3:** Continuous floor-to-ceiling tinted glass curtain walls for commentary & press galleries.
  3. **Level 4 (Top Deck):** Open-air broadcast camera bay framed by ~11–12 angled structural ribs under the sloped overhanging white roof.
- **South Rear Facade:** Terracotta/brick-clad vertical central core framing a tall curtain-wall glass bay, flanked by stepped gray concrete wings and a white entrance portico.

### C. East Flank — Two-Storied RCC Gallery (Eastern Gallery)
- **Structure:** Curved reinforced cement concrete (RCC) spectator bowl wrapping the eastern arc from NE to SE (`Eastern Entry`).
- **Two-Tier Section (`Gallery Section A-A`):**
  - **Lower Tier:** ~10 stepped concrete risers behind a perimeter metal fence/rail along the outfield apron.
  - **Upper Tier:** Cantilevered ~10-riser concrete gallery supported on massive radial concrete columns rising from the lower concourse, fronted by a continuous **white concrete fascia band** (ideal for stand naming / LED ribbon display).
- **Tensile Fabric Roof Canopy:** White translucent **conical/scalloped tensile membrane canopies** (~15–16 peaked bays with central steel spires/masts) supported by vertical steel pipe columns (`12" Ø × 1/2" thk m.s. pipe`) and diagonal bracing struts (`4"`, `6"`, `8"` Ø m.s. pipe).
- **Seat Colors:** **Red and green** plastic bucket seats arranged in a Bangladesh national flag motif on the lower tier, with pale cream/light-green seats on the upper tier, divided into radial blocks by concrete stairways with handrails.

### D. North-West Flank — The "Green Gallery" (Signature Landscape Feature)
- **Design Concept:** Bangladesh's only natural grass-hillock stadium gallery, carved into the preserved **Lakatura hillock (*tila*)** topography rather than concrete.
- **Geometry:** ~7–8 stepped green grass contour terraces ascending the natural hillside slope, bordered along the field edge by low brick/concrete retaining walls and trees/shrubs.
- **Hilltop & Foothill Details:** Small white star-shaped tensile tent pavilion at the hill crest, food-outlet tents, and foothill amenities surrounded by lush tea-garden greenery.

### E. South-West Flank — Western Gallery & Practice Facility
- **Structure:** Single-tier uncovered concrete stepped gallery with green bucket seats and red radial stair aisles.
- **Giant LED Video Screen:** Wide elevated rectangular LED scoreboard/video screen mounted on steel supports directly atop the Western Gallery near its junction with the Green Gallery (providing replay & score visibility, though seats directly beneath/beside it have restricted screen angles).
- **Adjacent Structure:** Rectangular indoor/outdoor practice wicket building behind the SW perimeter (`Gate-02`).

### F. Floodlight Towers & Stadium Infrastructure
- **Floodlights:** **4 tall open-lattice steel truss towers** positioned at the 4 corners (**NE, SE, SW, and NW** behind the Green Gallery), each ~2.5–3× the height of the Grand Stand and crowned with a rectangular grid of floodlight lamps (approx. 5 rows × 10 columns).
- **Field & Spectator Amenities:** Perimeter security mesh fence, digital LED perimeter boards, rolling sightscreens at North & South ends, camera tower stands, flagpoles, and turnstile entry gates.

---

## 4. Ticketing Categories & Seat Pricing Data (BDT `৳`)

To support the new **Seat Price + 3D View** requirement, the application can store structured pricing per match profile (defaulting to **BPL / T20 Franchise** rates, with an optional toggle for **International Bilateral** rates).

### Official Reference Pricing Tiers

| Stand / Enclosure | BPL T20 Price (BDT) | International (e.g., SL Test / Zim Series) | Physical Location / 3D Mapping |
|---|---|---|---|
| **Grand Stand (Upper & Lower — East & West)** | **৳2,000** | **৳500 – ৳1,000** | North End multi-gable building (East & West wings, lower & upper tiers) |
| **Club House (Zero Waste Zone)** | **৳600** | **৳250 – ৳300** *(Club House)* | Elevated covered/premium gallery zone (mapped to South-East / Club House lower-mid blocks)* |
| **Club House (Upper Zone)** | **৳500** | **৳250 – ৳300** *(Club House)* | Elevated covered upper gallery blocks (Blocks A1–E1)* |
| **Shaheed Abu Sayed Stand** | **৳250** *(৳150–৳250)* | **৳100 – ৳250** | General concrete gallery blocks (mapped to Eastern Gallery lower/mid blocks)* |
| **Shaheed Turab Stand** | **৳200** | **৳100 – ৳200** | Eastern/General spectator gallery blocks* |
| **Western Gallery / East Gallery (General)** | **৳200 – ৳250** | **৳100 – ৳200** | Uncovered SW concrete gallery / Eastern general blocks |
| **Green Gallery / Green Hill Area** | **৳200** *(৳150–৳200)* | **৳50 – ৳100** | North-West terraced natural grass hillock |

> **\*Modeling Note (Inferred Block Partitioning):** Public BCB press releases list stand names and prices while exact block-level seat maps live behind authenticated sessions on `www.gobcbticket.com.bd`. For the 3D venue config, partitioning the 2-tier Eastern Gallery and SW Western Gallery into named blocks (`Club House Upper`, `Club House Zero Waste Zone`, `Shaheed Abu Sayed Stand`, `Shaheed Turab Stand`, `Western Gallery`) gives complete coverage of all BCB ticket categories around the physical bowl.

---

## 5. Adapting the 3D App & New "Seat Price + 3D View" Feature

### Replacing Concert Elements with SICS Cricket Elements
- **Corner HUD Labels:**
  - Top-Left: `SYLHET INTERNATIONAL CRICKET STADIUM`
  - Top-Right: Match title (e.g., `BPL T20 • SYLHET STRIKERS VS. RANGPUR RIDERS` or `BANGLADESH VS. SRI LANKA`) + optional format toggle (`BPL` / `INTL`).
- **Central Focal Point (replaces concert stage & catwalk):**
  - 5-pitch central square with stumps, white creases, 30-yard oval, striped mowed outfield, boundary advertising LED cushions, and North/South rolling sightscreens.
- **LED Signage / Fascia Boards:**
  - Perimeter field-level LED boards + upper-tier gallery fascia bands displaying stadium name, match info, and stand starting prices (`GRAND STAND ৳2,000 • CLUB HOUSE ৳500–৳600 • SHAHEED ABU SAYED ৳250 • GREEN GALLERY ৳200`).
- **Environment & Lighting:**
  - **Daylight / Golden-Hour / Floodlit Night** lighting modes (matching SICS twilight/day-night broadcasts) with surrounding green Lakatura hillocks and tea-garden terrain silhouette outside the oval.

### New Feature: Live Seat Price + 3D Sightline View
1. **Hover Preview (Overview & Stand Zoom):**
   - Hovering over any stand/block or individual seat highlights it in glowing warm amber/gold and displays a compact tooltip / pill update:
     - `Stand Name • Block • Tier • ৳Price` (e.g., `Grand Stand Upper East • Block B • Row 3 • Seat 14 • ৳2,000`).
2. **Click-to-Fly & First-Person 3D Seat View:**
   - Clicking a stand/seat triggers the smooth spline fly-through past the floodlight towers and tensile canopy into **row preview** (highlighting available seats in the selected row) and then drops into **seated eye-height (`SEAT_FIRST_PERSON`)** facing the center pitch.
   - Users can pan 360° from their exact seat to verify:
     - Angle to the pitch (`UCB End` / `Runner End`),
     - Shade coverage (under the tensile roof vs. open sun in Western/Green Gallery),
     - Sightline to the Giant LED Screen and Media Center/Grand Stand,
     - Any railing/column framing from upper-tier concrete pillars.
3. **Bottom Floating Pill Bar (Price + Action):**
   - Displays full selected seat metadata and **prominent ticket price badge**:
     - `Grand Stand Upper (East) • Row B • Seat 12` | **`৳2,000`** | `Back to Stadium` | `Select Seat (৳2,000)`
   - Clicking `Green Gallery` switches to a terraced grass-mound vantage point (`Row/Terrace 1–7 • Spot # • ৳200`) showing the iconic hillside view of the pitch.
