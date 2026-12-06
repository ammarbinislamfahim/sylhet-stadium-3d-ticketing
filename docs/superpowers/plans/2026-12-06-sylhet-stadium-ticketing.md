# Sylhet International Cricket Stadium (SICS) 3D Ticketing System Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a pure-Java MVC 3D ticketing system for **Sylhet International Cricket Stadium (SICS)** featuring a JavaFX 3D desktop app (Linux, Windows, macOS), a MySQL JDBC + HTTP REST server, a proper native Java Android OpenGL ES 3D app, live selected-seat BDT pricing (`৳`), and GitHub Actions multi-platform release packaging.

**Architecture:** Multi-module Maven workspace (`sics-core`, `sics-server`, `sics-desktop`) plus a native Android Gradle project (`sics-android`) sharing `sics-core`'s Java 17 source tree. `sics-core` holds the pure MVC domain models, SICS parametric stadium blueprint, seat coordinates, Bezier camera spline math, and zero-dependency JSON codec. `sics-server` provides transactional MySQL JDBC persistence (`SELECT ... FOR UPDATE`) and an embedded HTTP JSON bridge so both desktop and mobile clients share live seat inventory, while `sics-desktop` also supports direct JDBC and offline demo fallback.

**Tech Stack:** OpenJDK 25 (`sics-core` targeting Java 17 bytecode for Android compatibility), Apache Maven 3.9+, JavaFX 21.0.5 (`javafx-controls`, `javafx-graphics`, `javafx-maven-plugin`), MySQL/MariaDB (`mysql-connector-j:8.4.0`), JUnit 5 (`5.11.0`), Android SDK (`minSdk 26`, `targetSdk 34`, OpenGL ES 2.0, Material Components), GitHub Actions (`jpackage` + Android Gradle).

**Spec:** [docs/superpowers/specs/2026-12-06-sylhet-stadium-ticketing-design.md](../specs/2026-12-06-sylhet-stadium-ticketing-design.md)

## Global Constraints

- Strict MVC separation across `sics-desktop` and `sics-android` (views never execute raw JDBC/HTTP calls directly; background `ExecutorService` handles I/O).
- `sics-core` compiles cleanly with `<release>17</release>` and has **zero external runtime dependencies** so Android Gradle (`../sics-core/src/main/java`) and JDK 25 desktop/server share it identically.
- Seat booking is strictly single-seat atomic confirmation (`AVAILABLE` -> `BOOKED`) with `FOR UPDATE` row locking in MySQL JDBC.
- Every UI view showing a selected seat or stand must display its live BDT price (`৳`) alongside the 3D sightline view.
- Never crash or freeze the UI if MySQL or `sics-server` is unreachable: report the active connection mode in the HUD and support seamless fallback to `InMemoryTicketingRepository` for offline demos.

## Review Focus

- Concurrent booking race condition: two clients clicking `Book Seat` on the same `seatId` must result in one `201 Created` and one `409 Conflict` (`SeatAlreadyBookedException`) without corrupting state.
- JSON codec edge cases: customer names or match titles containing quotes, backslashes, or non-ASCII characters (`৳`) must round-trip cleanly without breaking `MinimalJson`.
- Camera angle wraparound: Bezier fly-through interpolation from `OVERVIEW` (`yaw=0°`) to a West/North-West Green Gallery seat (`yaw=±170°`) must take the shortest angular path without spinning 300° the wrong way.
- Unreachable MySQL / HTTP server: startup or mode-switch when MySQL/server is offline must fall back cleanly to `OFFLINE_DEMO` mode on a background thread without blocking the JavaFX Application Thread or Android Main Thread.
- Empty or missing query parameters on `sics-server` REST endpoints (`GET /api/matches/{id}/seats`, malformed `POST /api/bookings` body) must return structured `400`/`404` JSON responses rather than unhandled exceptions.

---

### Task 1: Git Initialization, Maven Multi-Module Skeleton, Domain Models & MinimalJson (`sics-core`)

**Files:**
- Create: `.gitignore`
- Create: `pom.xml`
- Create: `sics-core/pom.xml`
- Create: `sics-core/src/main/java/com/sics/core/model/MatchFormat.java`
- Create: `sics-core/src/main/java/com/sics/core/model/SeatStatus.java`
- Create: `sics-core/src/main/java/com/sics/core/model/MatchEvent.java`
- Create: `sics-core/src/main/java/com/sics/core/model/StandCategory.java`
- Create: `sics-core/src/main/java/com/sics/core/model/StandSection.java`
- Create: `sics-core/src/main/java/com/sics/core/model/Seat.java`
- Create: `sics-core/src/main/java/com/sics/core/model/Booking.java`
- Create: `sics-core/src/main/java/com/sics/core/model/BookingRequest.java`
- Create: `sics-core/src/main/java/com/sics/core/model/SeatAlreadyBookedException.java`
- Create: `sics-core/src/main/java/com/sics/core/json/MinimalJson.java`
- Test: `sics-core/src/test/java/com/sics/core/json/MinimalJsonTest.java`

**Interfaces:**
- Produces: Immutable/clean domain classes (`MatchEvent`, `StandCategory`, `StandSection`, `Seat`, `Booking`, `BookingRequest`, `SeatStatus`, `MatchFormat`, `SeatAlreadyBookedException`) and `MinimalJson.stringify(Object)` / `MinimalJson.parseObject(String)` / `MinimalJson.parseArray(String)`.

- [ ] **Step 1: Initialize Git repository and `.gitignore`**
  Run `git init` in workspace root and create `.gitignore` ignoring `target/`, `*.iml`, `.idea/`, `sics-android/.gradle/`, `sics-android/app/build/`, `sics-android/local.properties`, `config/db.properties`, `.playwright-mcp/`.
- [ ] **Step 2: Create parent `pom.xml` and `sics-core/pom.xml`**
  Configure modules `sics-core`, `sics-server`, `sics-desktop`; `junit-bom:5.11.0`; `sics-core` using `maven-compiler-plugin` `<release>17</release>`.
- [ ] **Step 3: Write failing test `MinimalJsonTest`**
  Test nested objects, arrays, numbers, booleans, escaped quotes/backslashes, and Unicode (`৳2,000`) round-tripping.
- [ ] **Step 4: Run `mvn -pl sics-core test` to verify compilation failure before implementation**
- [ ] **Step 5: Implement domain models & `MinimalJson`**
  Note: use Java 17 compatible classes/records (ensure Android compatibility—Java 17 `record` or standard POJOs; standard final POJOs with getters/constructors are safest across AGP 8.x + older lints, so use clean immutable POJOs in `sics-core`).
- [ ] **Step 6: Run `mvn -pl sics-core test` and verify PASS**
- [ ] **Step 7: Commit**

---

### Task 2: Sylhet Stadium Blueprint, Seat Generator, Spline Camera Math & In-Memory Repo (`sics-core`)

**Files:**
- Create: `sics-core/src/main/java/com/sics/core/stadium/SylhetStadiumBlueprint.java`
- Create: `sics-core/src/main/java/com/sics/core/stadium/SeatCoordinateGenerator.java`
- Create: `sics-core/src/main/java/com/sics/core/stadium/CameraMode.java`
- Create: `sics-core/src/main/java/com/sics/core/stadium/CameraPose.java`
- Create: `sics-core/src/main/java/com/sics/core/stadium/SplineCameraMath.java`
- Create: `sics-core/src/main/java/com/sics/core/repo/TicketingRepository.java`
- Create: `sics-core/src/main/java/com/sics/core/repo/InMemoryTicketingRepository.java`
- Test: `sics-core/src/test/java/com/sics/core/stadium/SeatCoordinateGeneratorTest.java`
- Test: `sics-core/src/test/java/com/sics/core/stadium/SplineCameraMathTest.java`
- Test: `sics-core/src/test/java/com/sics/core/repo/InMemoryTicketingRepositoryTest.java`

**Interfaces:**
- Consumes: Task 1 models.
- Produces: `SylhetStadiumBlueprint` (field radii `62m x 70m`, 4 floodlight tower coords, 7 `StandCategory` pricing profiles for `BPL_T20` & `INTL_TEST`), `SeatCoordinateGenerator.generateSeatsForMatch(long matchId, List<StandSection> stands)`, `SplineCameraMath.interpolateFlyThrough(CameraPose from, CameraPose to, double t)` (with shortest-arc yaw interpolation), `TicketingRepository` interface (`listMatches()`, `listStands(long matchId)`, `listSeats(long matchId, String standCode)`, `bookSeat(BookingRequest request)`), `InMemoryTicketingRepository`.

- [ ] **Step 1: Write failing tests**
  - `SeatCoordinateGeneratorTest`: verifies ~1,800–2,200 seats generated across all 7 stands, all seat coordinates lie outside the `62m x 70m` boundary oval and inside the outer `105m x 110m` perimeter, Green Gallery seats ascend in `y` across terraces 1–7, and BPL vs International prices match `SylhetStadiumBlueprint`.
  - `SplineCameraMathTest`: verifies `t=0` equals `from`, `t=1` equals `to`, `yaw` interpolation from `-170°` to `+170°` interpolates across `180°` (shortest path, `20°` span) rather than spinning `340°`.
  - `InMemoryTicketingRepositoryTest`: verifies booking an available seat succeeds and marks `BOOKED`, and concurrent/repeat booking on the same seat throws `SeatAlreadyBookedException`.
- [ ] **Step 2: Run `mvn -pl sics-core test` to verify fail**
- [ ] **Step 3: Implement blueprint, seat generator, spline math, and repository**
- [ ] **Step 4: Run `mvn -pl sics-core test` and verify PASS**
- [ ] **Step 5: Commit**

---

### Task 3: MySQL Schema, Seed Data, JDBC DAO & HTTP REST Server (`sql/`, `sics-server`)

**Files:**
- Create: `sql/schema.sql`
- Create: `sql/seed.sql`
- Create: `config/db.properties.example`
- Create: `sics-server/pom.xml`
- Create: `sics-server/src/main/java/com/sics/server/db/DatabaseConfig.java`
- Create: `sics-server/src/main/java/com/sics/server/db/MySqlConnectionFactory.java`
- Create: `sics-server/src/main/java/com/sics/server/db/SchemaBootstrapper.java`
- Create: `sics-server/src/main/java/com/sics/server/db/JdbcTicketingRepository.java`
- Create: `sics-server/src/main/java/com/sics/server/api/TicketingHttpServer.java`
- Create: `sics-server/src/main/java/com/sics/server/ServerMain.java`
- Test: `sics-server/src/test/java/com/sics/server/api/TicketingHttpServerTest.java`
- Test: `sics-server/src/test/java/com/sics/server/db/JdbcTicketingRepositoryTest.java`

**Interfaces:**
- Consumes: `sics-core` (`TicketingRepository`, `MinimalJson`, `SylhetStadiumBlueprint`, `SeatCoordinateGenerator`).
- Produces: `DatabaseConfig.fromProperties(...)`, `MySqlConnectionFactory(DatabaseConfig)`, `SchemaBootstrapper.ensureInitialized(Connection)`, `JdbcTicketingRepository(Supplier<Connection>)` implementing `TicketingRepository`, `TicketingHttpServer(TicketingRepository, int port)`.

- [ ] **Step 1: Write `sql/schema.sql`, `sql/seed.sql`, `config/db.properties.example`, and `sics-server/pom.xml`**
- [ ] **Step 2: Write failing tests `TicketingHttpServerTest` and `JdbcTicketingRepositoryTest`**
  - `TicketingHttpServerTest`: starts `TicketingHttpServer` on ephemeral port `0` backed by `InMemoryTicketingRepository`; tests `GET /api/health`, `GET /api/matches`, `GET /api/matches/1/stands`, `GET /api/matches/1/seats?standCode=GRAND_STAND_UPPER_EAST`, `POST /api/bookings` (returns `201`), duplicate `POST /api/bookings` (returns `409`), malformed JSON body (returns `400`), unknown match/endpoint (returns `404`).
  - `JdbcTicketingRepositoryTest`: uses a lightweight JDK dynamic-proxy JDBC `Connection`/`PreparedStatement`/`ResultSet` stub verifying `setAutoCommit(false)`, `FOR UPDATE` query, `commit()` on success, and `rollback()` + `SeatAlreadyBookedException` when row is already `BOOKED`.
- [ ] **Step 3: Run `mvn -pl sics-server test` to verify fail**
- [ ] **Step 4: Implement `DatabaseConfig`, `MySqlConnectionFactory`, `SchemaBootstrapper`, `JdbcTicketingRepository`, `TicketingHttpServer`, `ServerMain`**
- [ ] **Step 5: Run `mvn -pl sics-core,sics-server test` and verify PASS**
- [ ] **Step 6: Commit**

---

### Task 4: Desktop MVC Model, Repository Adapters & Camera Rig Controller (`sics-desktop`)

**Files:**
- Create: `sics-desktop/pom.xml`
- Create: `sics-desktop/src/main/java/com/sics/desktop/model/DataSourceMode.java`
- Create: `sics-desktop/src/main/java/com/sics/desktop/model/LightingMode.java`
- Create: `sics-desktop/src/main/java/com/sics/desktop/model/SeatVisualState.java`
- Create: `sics-desktop/src/main/java/com/sics/desktop/model/HttpTicketingRepository.java`
- Create: `sics-desktop/src/main/java/com/sics/desktop/model/DesktopSessionModel.java`
- Create: `sics-desktop/src/main/java/com/sics/desktop/controller/CameraRigController.java`
- Create: `sics-desktop/src/main/java/com/sics/desktop/controller/BookingController.java`
- Create: `sics-desktop/src/main/java/com/sics/desktop/controller/MainController.java`
- Test: `sics-desktop/src/test/java/com/sics/desktop/model/HttpTicketingRepositoryTest.java`
- Test: `sics-desktop/src/test/java/com/sics/desktop/controller/CameraRigControllerTest.java`
- Test: `sics-desktop/src/test/java/com/sics/desktop/model/DesktopSessionModelTest.java`

**Interfaces:**
- Consumes: `sics-core`, `sics-server` (`JdbcTicketingRepository`, `TicketingHttpServer` in tests).
- Produces: `DesktopSessionModel`, `HttpTicketingRepository(String baseUrl)`, `CameraRigController`, `BookingController`, `MainController`.

- [ ] **Step 1: Create `sics-desktop/pom.xml`** (JavaFX 21.0.5 `javafx-controls`, `javafx-graphics`, `javafx-maven-plugin:0.0.8`, `sics-core`, `sics-server`).
- [ ] **Step 2: Write failing tests**
  - `HttpTicketingRepositoryTest`: connects over HTTP to `TicketingHttpServer` on ephemeral port `0` and verifies `listMatches`, `listStands`, `listSeats`, `bookSeat`, and `409 -> SeatAlreadyBookedException`.
  - `CameraRigControllerTest`: verifies state transitions `OVERVIEW` -> `FLY_TO_ROW` -> `SEAT_FIRST_PERSON` -> `FLY_TO_OVERVIEW` -> `OVERVIEW` and clamped pitch (`[-25°, +40°]`) / yaw drag.
  - `DesktopSessionModelTest`: verifies unreachable JDBC/HTTP switches cleanly to `DataSourceMode.OFFLINE_DEMO` with human-readable status message and valid fallback matches/seats.
- [ ] **Step 3: Run `mvn -pl sics-desktop test` to verify fail**
- [ ] **Step 4: Implement `HttpTicketingRepository`, `DesktopSessionModel`, `CameraRigController`, `BookingController`, `MainController`**
- [ ] **Step 5: Run `mvn -pl sics-desktop test` and verify PASS**
- [ ] **Step 6: Commit**

---

### Task 5: JavaFX 3D Sylhet Stadium Scene, Seat Picking & Floating HUD (`sics-desktop`)

**Files:**
- Create: `sics-desktop/src/main/java/com/sics/desktop/view/SicsMeshFactory.java`
- Create: `sics-desktop/src/main/java/com/sics/desktop/view/Stadium3DView.java`
- Create: `sics-desktop/src/main/java/com/sics/desktop/view/HudOverlayView.java`
- Create: `sics-desktop/src/main/java/com/sics/desktop/view/BookingDialogView.java`
- Create: `sics-desktop/src/main/java/com/sics/desktop/view/ConnectionDialogView.java`
- Create: `sics-desktop/src/main/java/com/sics/desktop/view/MainWindowView.java`
- Create: `sics-desktop/src/main/java/com/sics/desktop/DesktopApp.java`
- Test: `sics-desktop/src/test/java/com/sics/desktop/view/SicsMeshFactoryTest.java`

**Interfaces:**
- Consumes: Task 4 MVC controllers & model + `SylhetStadiumBlueprint`.
- Produces: Complete runnable JavaFX 3D desktop application (`com.sics.desktop.DesktopApp`).

- [ ] **Step 1: Write `SicsMeshFactoryTest`** verifying mesh construction (field/outfield, 11-gable Grand Stand roof geometry, conical tensile canopy mesh, Green Gallery terraced hillock mesh, floodlight tower truss count = 4) produces valid non-empty JavaFX `TriangleMesh`es headlessly without requiring a window server.
- [ ] **Step 2: Run `mvn -pl sics-desktop test` to verify fail**
- [ ] **Step 3: Implement `SicsMeshFactory`** building all SICS architectural structures, striped outfield texture (`WritableImage`), LED fascia banner texture, and seat meshes.
- [ ] **Step 4: Implement `Stadium3DView`, `HudOverlayView`, `BookingDialogView`, `ConnectionDialogView`, `MainWindowView`, `DesktopApp`**
  - Hovering/clicking a seat updates the floating bottom pill immediately with `Stand • Block • Row • Seat • ৳Price` and smooth camera fly-through into first-person seat sightline.
  - `Book Seat (৳Price)` opens `BookingDialogView` and commits via `BookingController` (updating seat material to booked gray immediately).
- [ ] **Step 5: Run `mvn test` across all modules and verify PASS + `mvn javafx:compile` / `mvn -DskipTests package`**
- [ ] **Step 6: Commit**

---

### Task 6: Proper Native Java Android App (`sics-android`)

**Files:**
- Create: `sics-android/settings.gradle`
- Create: `sics-android/build.gradle`
- Create: `sics-android/gradle.properties`
- Create: `sics-android/app/build.gradle`
- Create: `sics-android/app/src/main/AndroidManifest.xml`
- Create: `sics-android/app/src/main/res/values/colors.xml`
- Create: `sics-android/app/src/main/res/values/strings.xml`
- Create: `sics-android/app/src/main/res/values/themes.xml`
- Create: `sics-android/app/src/main/res/layout/activity_main.xml`
- Create: `sics-android/app/src/main/res/layout/activity_stadium_3d.xml`
- Create: `sics-android/app/src/main/res/layout/item_stand_card.xml`
- Create: `sics-android/app/src/main/res/layout/dialog_booking.xml`
- Create: `sics-android/app/src/main/java/com/sics/android/model/RemoteApiClient.java`
- Create: `sics-android/app/src/main/java/com/sics/android/model/AndroidSessionModel.java`
- Create: `sics-android/app/src/main/java/com/sics/android/controller/MobileBookingController.java`
- Create: `sics-android/app/src/main/java/com/sics/android/view/StandAdapter.java`
- Create: `sics-android/app/src/main/java/com/sics/android/view/MainActivity.java`
- Create: `sics-android/app/src/main/java/com/sics/android/view/StadiumGLRenderer.java`
- Create: `sics-android/app/src/main/java/com/sics/android/view/StadiumGLSurfaceView.java`
- Create: `sics-android/app/src/main/java/com/sics/android/view/Stadium3DActivity.java`

**Interfaces:**
- Consumes: `../sics-core/src/main/java` via Gradle `sourceSets`, and `sics-server` REST JSON endpoints (`/api/matches`, `/api/matches/{id}/stands`, `/api/matches/{id}/seats`, `/api/bookings`).
- Produces: Buildable native Android `.apk` (`com.sics.android`) with MVC `MainActivity` + `Stadium3DActivity` (OpenGL ES 2.0 3D SICS stadium + seat tap ray-picking + fly-to-seat sightline + live `৳Price` bottom sheet + booking).

- [ ] **Step 1: Create Gradle config, Manifest, Material themes, and XML layouts**
- [ ] **Step 2: Implement Android MVC Model (`RemoteApiClient`, `AndroidSessionModel`) and Controller (`MobileBookingController`)**
- [ ] **Step 3: Implement `MainActivity` and `StandAdapter`** (match picker, SICS stand cards showing live BDT `৳` prices & availability, server IP settings dialog, `"Explore 3D Stadium"` CTA).
- [ ] **Step 4: Implement `StadiumGLRenderer`, `StadiumGLSurfaceView`, and `Stadium3DActivity`** (OpenGL ES 2.0 shaders, SICS field + Grand Stand + Media Center + Eastern Gallery + Green Gallery + 4 floodlights + clickable seat markers + ray-sphere tap picking + smooth `SplineCameraMath` fly-through to first-person seat sightline + bottom sheet displaying `Stand • Block • Row • Seat • ৳Price` and `"Book Seat"`).
- [ ] **Step 5: Verify `sics-core` compilation compatibility & inspect all Android Java files for API 26+ / Java 17 correctness**
- [ ] **Step 6: Commit**

---

### Task 7: Multi-Platform Packaging, GitHub Actions Release Workflow & Final Verification

**Files:**
- Create: `.github/workflows/release.yml`
- Modify: `README.md`

- [ ] **Step 1: Create `.github/workflows/release.yml`**
  - Job `test`: runs `mvn test` across `sics-core`, `sics-server`, `sics-desktop`.
  - Job `package-desktop`: matrix (`ubuntu-latest`, `windows-latest`, `macos-latest`) runs `mvn -pl sics-desktop,sics-server -am -DskipTests package`, stages dependencies, builds native app-image/bundle via `jpackage`, and packages `sics-server` bundle.
  - Job `package-android`: runs on `ubuntu-latest` with `actions/setup-java` (JDK 17) + `gradle/actions/setup-gradle` (`gradle-version: 8.7`) running `gradle -p sics-android assembleDebug` and archiving `app-debug.apk`.
  - Job `release`: publishes Linux, Windows, macOS, Android `.apk`, `sics-server`, and `sql/` files to GitHub Releases on `v*` tags or manual `workflow_dispatch`.
- [ ] **Step 2: Update `README.md`** with setup, MySQL seed commands, Maven run commands (`sics-server` + `sics-desktop`), Android build/install instructions, and GitHub Releases workflow guide.
- [ ] **Step 3: Run local `jpackage` / `mvn test` / `mvn package` end-to-end verification**
- [ ] **Step 4: Commit**

---

## Self-Review Checklist

1. **Spec coverage:**
   - SICS architectural structures (Grand Stand 11-gable roof, Media Center trapezoidal frame, 2-tier Eastern Gallery + tensile peaks, NW Green Gallery, SW Western Gallery + Giant Screen, 4 floodlight towers, 5-pitch square) -> Task 2 + Task 5 + Task 6.
   - MVC architecture -> Tasks 1, 2, 4, 5, 6.
   - MySQL JDBC (`matches`, `stands`, `seats`, `bookings`, `FOR UPDATE`) -> Task 3.
   - JavaFX 3D frontend + Maven -> Tasks 1, 4, 5.
   - Seat price (`৳`) + 3D sightline view -> Tasks 2, 4, 5, 6.
   - Proper native Java Android app -> Task 6.
   - Downloadable Linux, Windows, macOS, Android via GitHub -> Task 7.
2. **Type consistency:** `TicketingRepository`, `MatchEvent`, `StandCategory`, `StandSection`, `Seat`, `Booking`, `BookingRequest`, `SeatStatus`, `MatchFormat`, `SeatAlreadyBookedException`, `MinimalJson`, `SylhetStadiumBlueprint`, `SplineCameraMath` match identically across Tasks 1–6.
3. **Review Focus coverage:** Concurrent booking test in Tasks 2 & 3; `MinimalJson` escape/Unicode tests in Task 1; yaw wraparound test in Task 2; unreachable DB fallback test in Task 4; malformed HTTP REST tests in Task 3.
