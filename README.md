# Sylhet Stadium 3D Ticketing

**See the match from your seat before you book it.** A 3D model of Sylhet International Cricket Stadium where you pick a stand, choose a seat and look at the pitch from its block. It runs as a desktop app and a native Android app, both in Java.

![The view of the pitch from a chosen seat in the Grand Stand, with its price and a Reserve button](docs/images/seat-view.webp)

- **Seat view:** sit down in any block and look round; every seat is coloured by how good its view is
- **Smart Pick:** suggests the best seat for your budget from its angle, distance, shade and price
- **6-Hit Sim:** plays a six as a 3D ball flight across the ground
- **Safe booking:** the server locks a seat while it is being booked, so it cannot be sold twice
- **Works alone:** the offline demo needs no database

![The whole stadium from above](docs/images/overview.webp)

This is an independent demonstration project. It does not sell real tickets.

## Download

Ready-made builds for Linux, Windows, macOS and Android are on the [Releases page](https://github.com/ammarbinislamfahim/sylhet-stadium-3d-ticketing/releases/latest).

## Quick Start

You need JDK 21 and Maven to build the desktop app and the server.

```bash
git clone https://github.com/ammarbinislamfahim/sylhet-stadium-3d-ticketing.git
cd sylhet-stadium-3d-ticketing
```

### 1. Run Tests
```bash
mvn test
```

### 2. Configure MySQL / MariaDB (Optional for Live Persistence)
```bash
cp config/db.properties.example config/db.properties
# Edit db.user / db.password as needed; tables & SICS seats auto-seed on first connection,
# or run sql/schema.sql and sql/seed.sql manually.
```

### 3. Run the MySQL JDBC + REST Bridge Server
```bash
mvn -pl sics-server -am -DskipTests package org.apache.maven.plugins:maven-dependency-plugin:3.7.0:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/bundle
java -cp "sics-server/target/sics-server-1.0.0.jar:sics-server/target/bundle/*" com.sics.server.ServerMain
```
*(Pass `--demo` if running without a local MySQL daemon.)*

### 4. Run the JavaFX 3D Desktop App (Linux / Windows / macOS)
```bash
mvn -pl sics-desktop javafx:run
```
*(Or click the button at the top right, such as "Demo seats, no server found", to switch between the ticket server, MySQL and the offline demo.)*

### 5. Build & Run the Android App (`sics-android`)
Open `sics-android/` in Android Studio (or run `gradle -p sics-android assembleDebug` with Android SDK installed). Set the server URL to `http://10.0.2.2:8080` on the Android Emulator or your PC's LAN IP (`http://192.168.x.x:8080`) on a physical phone.

### 6. Build and Publish Releases
Pushing to `main` (or pushing a version tag `git tag v1.0.0 && git push origin v1.0.0`) automatically triggers `.github/workflows/release.yml` to build and publish **GitHub Releases** containing:
- `SICS-3D-Ticketing-linux-x64.tar.gz` (Linux desktop bundle)
- `SICS-3D-Ticketing-windows-x64.zip` (Windows desktop bundle)
- `SICS-3D-Ticketing-macos.dmg` (macOS desktop installer)
- `SICS-3D-Ticketing-android.apk` (Native Android APK ready to install on phones)
- `SICS-Server-MySQL-JDBC-*.tar.gz` + `schema.sql` / `seed.sql` (MySQL server backend & SQL setup)

## How it is built

- **`sics-core`** (Java 17 bytecode, zero runtime dependencies): Shared MVC **Model** (`MatchEvent`, `StandSection`, `Seat`, `Booking`), SICS architectural layout (`SylhetStadiumBlueprint`, `StandGeometrySpec`, `SeatCoordinateGenerator` across all 7 stands / 10 sections), `StadiumCamera` and `StadiumShots` (176 rendered pictures of the ground by day and under floodlights, with the camera of each, so every seat can be found in them), `SeatIntelligenceEngine` (sightline angle, roof/sail shade & Pareto Smart Pick recommender), `CricketBallPhysics` (3D 6-hit delivery & flight kinematics), `TicketingRepository`, and `MinimalJson`.
- **`sics-server`** (`mysql-connector-j:8.4.0` + `HttpServer`): MySQL **JDBC DAO** (`JdbcTicketingRepository` with `SELECT ... FOR UPDATE` concurrency safety, `SchemaBootstrapper`) and REST JSON bridge (`/api/matches`, `/api/stands`, `/api/seats`, `/api/bookings`).
- **`sics-desktop`** (JavaFX 21.0.5, MVC): The ground fills the window as rendered pictures that turn, move into a stand and sit down in a block. Frosted glass on top carries a shelf of stands sorted by view, a price slider, a seat plan coloured by view and a ticket that fills in as you type, with **Smart Pick**, the **6-Hit Sim** drawn into the picture, and Direct MySQL JDBC / Server Sync / Offline Demo modes.
- **`sics-android`** (native Android Java): One screen (`MainActivity`, `GroundView`) with the same pictures, camera, glass, seat plan, **Smart Pick**, **6-Hit Sim** and booking through `sics-server`, sharing `sics-core`.

The pictures of the ground are computer-made, not photographs. They were rendered with the Bob path tracer and CC0 textures and skies from [Poly Haven](https://polyhaven.com).

## Documentation Index

1. [01 — Video Breakdown & Functional Spec](docs/01-video-breakdown.md)
2. [02 — Pure-Java Architecture Options](docs/02-java-architecture-options.md)
3. [03 — Phased Rebuild Process](docs/03-build-process.md)
4. [04 — Sylhet International Cricket Stadium Data & Spec](docs/04-sylhet-stadium-data.md)
5. [Design Spec](docs/superpowers/specs/2026-12-06-sylhet-stadium-ticketing-design.md)
6. [Implementation Plan](docs/superpowers/plans/2026-12-06-sylhet-stadium-ticketing.md)

## License

[MIT](LICENSE). The libraries it uses keep their own licences.
