# Sylhet International Cricket Stadium (SICS) — 3D Ticketing System Design

**Date:** 2026-12-06  
**Project Status:** Approved Approach 1 (Multi-Module Maven + Native Android App + MySQL JDBC Bridge)

---

## 1. Intent & Why

Build an interactive 3D stadium seat-selection and ticketing platform for **Sylhet International Cricket Stadium (SICS)** that recreates the signature 3D interaction flow of the reference video—**bird's-eye overview → smooth fly-through → row highlight → 360° first-person seat sightline → pull back to overview**—while adding **live selected-seat pricing (`৳` BDT)** and **MySQL-backed seat reservation**.

This project fulfills academic and cross-platform distribution requirements:
- Strict **MVC** architecture
- **MySQL** persistence via **JDBC**
- **JavaFX 3D** desktop frontend (distributable for **Linux**, **Windows**, and **macOS**)
- **Maven** build system for the Java backend, shared core, and desktop app
- A **proper native Android application** (`sics-android`) in Java with interactive 3D sightlines
- Automated **GitHub Releases** packaging downloadable artifacts for all four platforms

---

## 2. Goals, Non-Goals, and Anti-Goals

### Goals
1. **Faithful 3D Model of Sylhet International Cricket Stadium** based on Bashat Architects Engineers Ltd. drawings ([04-sylhet-stadium-data.md](../../04-sylhet-stadium-data.md)):
   - North–South pitch square (5 pitches, crease lines, 30-yard circle, striped mowed outfield, perimeter LED boards, rolling sightscreens).
   - **North End — Grand Stand:** 4-level structure with East/West Lower & Upper wings and red terracotta **11-gable pitched roof**.
   - **South End — Media Center:** 4-level cantilevered white concrete trapezoidal frame with glazed commentary levels and open camera deck.
   - **East Flank — Two-Storied RCC Gallery:** Lower & upper tiers with red/green Bangladesh-flag seating, white upper fascia band, and **white conical tensile fabric canopies** on steel pipe struts.
   - **North-West Flank — Green Gallery:** Signature terraced natural grass hillock (*tila*) with retaining edges and hilltop tensile tent.
   - **South-West Flank — Western Gallery & Giant LED Screen:** Uncovered single-tier concrete gallery topped by the elevated Giant LED Video Screen.
   - **4 Corner Lattice Floodlight Towers** (NE, SE, SW, NW) plus surrounding Lakatura hillock/tea-garden terrain silhouette.
2. **Seat Price + 3D Sightline Experience:**
   - Hovering or clicking any stand, block, or seat displays its **Stand, Block, Row, Seat, Availability, and Price (`৳`)** in real time alongside the 3D camera fly-through and first-person seat view.
   - Support switching between **BPL T20** (`৳200 – ৳2,000`) and **International Bilateral** (`৳100 – ৳1,000`) match fixtures stored in MySQL.
3. **Strict MVC + Real MySQL JDBC Persistence:**
   - Clean separation of **Model** (domain objects, repository interfaces, stadium geometry/pricing data), **View** (JavaFX 3D + HUD on Desktop; Android Activities + OpenGL ES `GLSurfaceView` on Mobile), and **Controller** (camera rig, selection/hover state, async booking actions).
   - Transactional MySQL seat booking (`SELECT ... FOR UPDATE`) preventing double-booking across concurrent Desktop and Android clients.
4. **Downloadable Multi-Platform Releases via GitHub:**
   - GitHub Actions workflow producing downloadable installers/archives for **Linux** (`.deb` / `.tar.gz`), **Windows** (`.exe` / `.zip` via `jpackage`), **macOS** (`.dmg` / `.zip` via `jpackage`), and **Android** (`.apk`).

### Non-Goals
- Real online payment gateway integration (bKash/Nagad/card processing); booking uses an instant simulated confirmation flow once personal details are entered.
- Rendering 18,500 individual JavaFX `Node` objects in the scene graph (which degrades JavaFX 3D frame rate). Instead, static concrete/terrain/roof geometry is merged into optimized triangle meshes, and **~1,800–2,200 interactive selectable seats** are distributed proportionally across all 7 SICS stand categories for crisp 60 FPS picking and smooth visual density.
- Live video playback on the stadium Giant Screen.

### Anti-Goals
- Wrapping the desktop app in GraalVM/GluonFX and calling it an Android app; `sics-android` must be a genuine native Android project (`MainActivity`, Material UI, OpenGL ES 3D view).
- Blocking the JavaFX Application Thread or Android Main Thread with synchronous JDBC or HTTP calls.
- Failing completely when a reviewer launches the desktop app without a running local MySQL server (desktop must clearly report connection mode and offer an automatic read-only/in-memory local demo mode or quick connection dialog).

---

## 3. Constraints & Technical Decisions

- **Build & Tooling:**
  - Parent Maven build (`pom.xml`) targeting **Java 17 bytecode** in `sics-core` (so both JDK 25 desktop/server and Android Gradle Plugin can consume `sics-core` without bytecode version conflicts) and **Java 21/25** (`OpenJDK 25.0.5` detected locally) for `sics-server` and `sics-desktop`.
  - `sics-android` shares `sics-core` directly by including `../sics-core/src/main/java` in its Android Gradle `sourceSets` (so `./gradlew assembleDebug` builds standalone in CI without requiring a prior `mvn install`).
  - Desktop UI: **JavaFX 21.0.5** (`javafx-controls`, `javafx-graphics`, `javafx-fxml` optional/programmatic views, `javafx-maven-plugin:0.0.8`).
  - Database: **MySQL / MariaDB** using **`com.mysql:mysql-connector-j:8.4.0`** via standard `java.sql.*` JDBC (`DataSource` / `Connection`, `PreparedStatement`, transactions).
  - Zero external JSON library in `sics-core`: a small self-contained JSON parser/writer in `sics-core` avoids transitive dependency issues on Android and `jpackage`.
  - Testing: **JUnit 5** (`junit-bom:5.11.0`) for core geometry, spline math, pricing, JSON codec, MVC controllers, and JDBC DAO tests (with H2 or mocked JDBC / integration profile against MariaDB).
- **Platform Reality & Local Machine Scope:**
  - Local machine has `OpenJDK 25.0.5`, `Maven 3.9.12`, `jpackage`, `MariaDB 11.8.9`, and `adb`, with **no local Android SDK**. Therefore, `sics-android` is authored and validated as a standard Android Gradle project (`minSdk 26`, `targetSdk 34`) using `sics-core` Java sources/library, and compiled into `.apk` via **GitHub Actions** (`ubuntu-latest`, which includes Android SDK).
  - Windows (`.exe`/`.zip`) and macOS (`.dmg`/`.zip`) desktop bundles are likewise built via **GitHub Actions** matrix runners (`windows-latest`, `macos-latest`), while Linux bundles build both locally (`jpackage`) and on `ubuntu-latest`.

---

## 4. Approaches Considered

| Approach | Summary | Trade-offs | Decision |
|---|---|---|---|
| **Approach 1: Multi-Module Maven + Native Android App + MySQL JDBC Bridge** | `sics-core` shared Java model, `sics-server` MySQL JDBC + HTTP API, `sics-desktop` JavaFX 3D app (supports direct JDBC & server-sync modes), `sics-android` native Java Android + OpenGL ES 3D app. | Requires running `sics-server` when syncing Android with MySQL; clean MVC, genuine Android `.apk`, reliable JDBC. | **Selected** |
| **Approach 2: Single Codebase via GluonFX** | Compile one JavaFX 3D codebase to desktop + Android via GraalVM Native Image. | Not a standard Android project; JavaFX 3D `SubScene` & `mysql-connector-j` reflection frequently fail on Android Native Image. | Rejected |

---

## 5. System Architecture & MVC Structure

### Repository Layout

```text
caldera-arena-ticketing/          (root project)
├── pom.xml                       (Maven parent: sics-core, sics-server, sics-desktop)
├── sql/
│   ├── schema.sql                (MySQL DDL: matches, stands, seats, bookings)
│   └── seed.sql                  (SICS stands, BPL & International matches, seats)
├── config/
│   └── db.properties.example     (JDBC URL, user, password, mode template)
├── sics-core/                    (Shared Java 17 Model & 3D Math)
│   └── src/main/java/com/sics/core/
│       ├── model/                (MatchEvent, StandCategory, StandSection, Seat, SeatStatus, Booking, BookingRequest)
│       ├── stadium/              (SylhetStadiumBlueprint, SeatCoordinateGenerator, CameraKeyframe, SplineCameraMath)
│       ├── repo/                 (TicketingRepository, InMemoryTicketingRepository)
│       └── json/                 (MinimalJson codec)
├── sics-server/                  (MySQL JDBC DAO + Lightweight HTTP REST Bridge)
│   └── src/main/java/com/sics/server/
│       ├── db/                   (DatabaseConfig, MySqlConnectionFactory, SchemaBootstrapper, JdbcTicketingRepository)
│       ├── api/                  (TicketingHttpServer, MatchHandler, SeatHandler, BookingHandler)
│       └── ServerMain.java
├── sics-desktop/                 (JavaFX 3D + MVC Desktop App: Linux, Windows, macOS)
│   └── src/main/java/com/sics/desktop/
│       ├── DesktopApp.java       (Application bootstrap, mode wiring)
│       ├── model/                (DesktopSessionModel, HttpTicketingRepository)
│       ├── controller/           (MainController, CameraRigController, BookingController)
│       └── view/                 (MainWindowView, Stadium3DView, SicsMeshFactory, HudOverlayView, BookingDialogView, ConnectionDialogView)
├── sics-android/                 (Proper Native Android Java App: Gradle + OpenGL ES)
│   ├── build.gradle              (Android application plugin, minSdk 26, targetSdk 34)
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── res/                  (Material layouts, values, icons)
│       └── java/com/sics/android/
│           ├── model/            (AndroidSessionModel, RemoteApiClient)
│           ├── controller/       (MobileBookingController)
│           └── view/             (MainActivity, Stadium3DActivity, StadiumGLRenderer, SeatPickerSheet, BookingConfirmDialog)
└── .github/workflows/
    └── release.yml               (CI/CD: test + jpackage Linux/Win/Mac + Android APK -> GitHub Release)
```

---

## 6. Component & Data Design

### 6.1 Shared Model & SICS Parametric Geometry (`sics-core`)

1. **Stands & Pricing Tiers (`StandCategory`):**
   - `GRAND_STAND_UPPER_EAST`, `GRAND_STAND_UPPER_WEST`, `GRAND_STAND_LOWER_EAST`, `GRAND_STAND_LOWER_WEST` (North End, BPL `৳2,000`, Intl `৳1,000`)
   - `CLUB_HOUSE_ZERO_WASTE` (SE/Club House lower-mid tier, BPL `৳600`, Intl `৳300`)
   - `CLUB_HOUSE_UPPER` (SE/East upper blocks A1–E1, BPL `৳500`, Intl `৳300`)
   - `SHAHEED_ABU_SAYED` (Eastern Gallery lower/mid blocks, BPL `৳250`, Intl `৳200`)
   - `SHAHEED_TURAB` (Eastern Gallery general blocks, BPL `৳200`, Intl `৳150`)
   - `WESTERN_GALLERY` (SW uncovered concrete blocks beneath/beside Giant Screen, BPL `৳200`, Intl `৳100`)
   - `GREEN_GALLERY` (NW terraced natural hillock lawn spots, BPL `৳200`, Intl `৳100`)
2. **Coordinate System:**
   - Origin `(0, 0, 0)` at center of the 5-pitch cricket square; units in **meters**; `Y` is up (`-Z` = North / Grand Stand, `+Z` = South / Media Center, `+X` = East / Eastern Gallery, `-X` = West / Green & Western Galleries).
   - Field oval semi-axes: `Rx = 62 m`, `Rz = 70 m` (representing the compact ~58–70 m boundary); outer bowl footprint `~188 m × 148 m` (~615 ft × 485 ft).
   - Each `Seat` holds: `seatId`, `matchId`, `standCode`, `blockLabel`, `rowLabel`, `seatNumber`, `priceBdt`, `status` (`AVAILABLE`, `BOOKED`), world `(x, y, z)` coordinates, and look-at target `(0, 0.9, 0)` (center pitch). Client-side hover, row-preview, and active selection states are transient UI states (`SeatVisualState`), while database persistence is strictly single-seat atomic transition (`AVAILABLE` → `BOOKED`).
3. **Camera State Machine (`SplineCameraMath`):**
   - `OVERVIEW`: High bird's-eye angle `(0, 145, 115)` looking toward `(0, 0, 0)` framing the entire SICS oval, floodlight towers, and Green Gallery hills.
   - `FLY_TO_ROW`: Cubic Bezier curve + smooth yaw/pitch interpolation plunging over the tensile roof / hillock down in front of the selected row.
   - `SEAT_FIRST_PERSON`: Camera at `seatPos + (0, 1.15, 0)` facing the pitch square; user can click-drag to pan 360° yaw (`±170°`) and pitch (`-25°` to `+40°`) to inspect boundary distances, roof shade, floodlight towers, and Giant Screen angle.
   - `FLY_TO_OVERVIEW`: Smooth reverse spline back to the bird's-eye overview.

### 6.2 MySQL Database & JDBC DAO (`sics-server` & `sql/`)

```sql
CREATE TABLE matches (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  title VARCHAR(120) NOT NULL,
  format_type ENUM('BPL_T20', 'INTL_TEST', 'INTL_ODI', 'INTL_T20I') NOT NULL,
  match_date DATETIME NOT NULL,
  venue VARCHAR(120) NOT NULL DEFAULT 'Sylhet International Cricket Stadium'
);

CREATE TABLE stands (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  match_id BIGINT NOT NULL,
  code VARCHAR(40) NOT NULL,
  display_name VARCHAR(100) NOT NULL,
  price_bdt INT NOT NULL,
  compass_side VARCHAR(20) NOT NULL,
  UNIQUE KEY uq_match_stand (match_id, code),
  FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE
);

CREATE TABLE seats (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  match_id BIGINT NOT NULL,
  stand_id BIGINT NOT NULL,
  block_label VARCHAR(16) NOT NULL,
  row_label VARCHAR(8) NOT NULL,
  seat_number INT NOT NULL,
  pos_x DOUBLE NOT NULL,
  pos_y DOUBLE NOT NULL,
  pos_z DOUBLE NOT NULL,
  status ENUM('AVAILABLE', 'BOOKED') NOT NULL DEFAULT 'AVAILABLE',
  UNIQUE KEY uq_seat_loc (match_id, stand_id, block_label, row_label, seat_number),
  FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE,
  FOREIGN KEY (stand_id) REFERENCES stands(id) ON DELETE CASCADE
);

CREATE TABLE bookings (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  booking_ref VARCHAR(24) NOT NULL UNIQUE,
  match_id BIGINT NOT NULL,
  seat_id BIGINT NOT NULL,
  customer_name VARCHAR(100) NOT NULL,
  customer_phone VARCHAR(30) NOT NULL,
  price_paid_bdt INT NOT NULL,
  booked_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_active_seat (match_id, seat_id),
  FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE,
  FOREIGN KEY (seat_id) REFERENCES seats(id) ON DELETE CASCADE
);
```

- **Concurrency Control:** `JdbcTicketingRepository.bookSeat(...)` disables auto-commit, locks the target `seats` row with `SELECT status, stand_id FROM seats WHERE id = ? AND match_id = ? FOR UPDATE`, verifies `status == 'AVAILABLE'`, updates `seats.status = 'BOOKED'`, inserts into `bookings`, and commits (rolling back on conflict and returning a typed `SeatAlreadyBookedException`).
- **REST API (`TicketingHttpServer` on port `8080`, configurable):**
  - `GET /api/health`
  - `GET /api/matches`
  - `GET /api/matches/{matchId}/stands`
  - `GET /api/matches/{matchId}/seats?standCode=...`
  - `POST /api/bookings` (`{ matchId, seatId, customerName, customerPhone }`)

### 6.3 Desktop MVC (`sics-desktop`, JavaFX 3D)

- **Model (`DesktopSessionModel`):** Holds active `MatchEvent`, list of `StandSection`s, `Seat`s, `hoveredSeat`, `selectedSeat`, `dataSourceMode` (`DIRECT_JDBC`, `SERVER_SYNC`, `OFFLINE_DEMO`), and `lightingMode` (`DAYLIGHT`, `FLOODLIT_NIGHT`).
- **View:**
  - `Stadium3DView` (`SubScene` with `DepthBuffer=true`, `SceneAntialiasing.BALANCED`):
    - Procedural SICS meshes via `SicsMeshFactory` (field & 5-pitch square, striped outfield texture generated via `WritableImage`, Grand Stand + 11 red gable roofs, Media Center trapezoidal frame + glass bands, 2-tier Eastern Gallery + 16 conical white tensile peaks, terraced Green Gallery hillock + trees/tent, Western Gallery + Giant LED Screen, 4 lattice floodlight towers, animated scrolling LED perimeter/fascia banners).
    - Seat rendering: Seats grouped per `StandSection` / `Block` with shared materials (`Green`, `Red`, `Cream`, `Booked Gray`, `Hover/Row Glow Amber`, `Selected Bright Gold`) and mouse `PickResult` userData mapping directly to `Seat` objects.
  - `HudOverlayView` (`StackPane` floating layer):
    - **Top-Left:** `SYLHET INTERNATIONAL CRICKET STADIUM` + connection badge (`MySQL JDBC` / `Server Sync` / `Offline Demo`) + DB settings button.
    - **Top-Right:** Match dropdown (switches BPL T20 / International Test prices live), `Day / Floodlit Night` toggle, and quick stand filter chips with prices (`Grand Stand ৳2,000`, `Club House ৳500–৳600`, etc.).
    - **Bottom-Center Floating Pill:** Dark translucent rounded pill showing `Stand • Block • Row • Seat` + prominent **`৳Price` badge** + `Preview Sightline` / `Back to Stadium` + amber **`Book Seat (৳Price)`** CTA button.
- **Controller:** `MainController`, `CameraRigController` (`AnimationTimer` 60 FPS driving spline transitions + smooth mouse-drag 360° seat look + hover picking), `BookingController` (runs JDBC/HTTP queries via `ExecutorService`, updates JavaFX `Platform.runLater`).

### 6.4 Native Android MVC (`sics-android`, Java + OpenGL ES 2.0)

- **Model (`AndroidSessionModel` + `RemoteApiClient`):** Consumes `sics-core` domain classes and calls `sics-server` REST endpoints on a background `ExecutorService`, with server IP/port editable in a top settings dialog (plus bundled offline demo fallback so the `.apk` works immediately on first launch even before configuring a server IP).
- **View:**
  - `MainActivity`: Match selector, SICS Stand & Price directory cards (`Grand Stand ৳2,000`, `Club House ৳500–৳600`, `Shaheed Abu Sayed ৳250`, `Shaheed Turab ৳200`, `Western Gallery ৳200`, `Green Gallery ৳200`), and `"Explore 3D Stadium"` button.
  - `Stadium3DActivity` + `StadiumGLSurfaceView` + `StadiumRenderer`: Custom **OpenGL ES 2.0** 3D renderer drawing the SICS oval pitch, Grand Stand (11-gable silhouette), Media Center, Eastern Gallery + tensile peaks, Green Gallery hillock, 4 floodlight towers, and color-coded selectable seats/blocks with touch-drag orbit, pinch-zoom, tap-to-raypick seat selection, smooth fly-to-seat animation, and 360° first-person seat look—paired with a native bottom sheet showing `Stand • Block • Row • Seat • ৳Price` and `"Book Seat"`.
- **Controller (`MobileBookingController`):** Bridges touch/UI events between `Stadium3DActivity` / `MainActivity` and `RemoteApiClient`.

### 6.5 Packaging & GitHub Releases (`.github/workflows/release.yml`)

- Runs `mvn test` on `sics-core`, `sics-server`, `sics-desktop`.
- Uses `jpackage` (matrix across `ubuntu-latest`, `windows-latest`, `macos-latest`) to bundle a self-contained JRE + JavaFX app image/installer for **Linux**, **Windows**, and **macOS**, plus a runnable `sics-server` bundle.
- Runs `./gradlew assembleDebug` in `sics-android` on `ubuntu-latest` to produce `sics-android.apk`.
- Publishes all 4 platform artifacts + `sql/schema.sql` + `sql/seed.sql` to **GitHub Releases**.

---

## 7. What's Left to the Builder

- Exact triangle/vertex counts for procedural SICS meshes (keep total triangles well under ~120k for smooth 60 FPS on JavaFX 3D and mobile OpenGL ES).
- Exact seat row/column counts per block summing to ~1,800–2,200 interactive seats proportionally across all 7 stands.
- Optional MySQL server auto-detection / one-click seed button inside the Desktop DB Connection dialog.
- Pushing to the user's GitHub remote repository once created/provided.
