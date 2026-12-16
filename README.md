# Fishing Conditions

Local-first **Kotlin Multiplatform (KMP)** fishing weather, tide, current, and river conditions app tailored for **Puget Sound**, **Washington & Idaho rivers/lakes**, and **Cabo San Lucas, Baja Sur**.

**Website:** [https://fishingconditions.org](https://fishingconditions.org)
**Explainer Video:** [Watch on YouTube (2 min)](https://youtu.be/h20ZFO7XbdA)

<p align="center">
  <img src="website/assets/desktop-preview.jpg" alt="Desktop Material 3 Adaptive Dual-Pane" width="760">
</p>
<p align="center">
  <img src="website/assets/android-preview.jpg" alt="Android Material 3 Adaptive" width="240">
  &nbsp;&nbsp;&nbsp;
  <img src="website/assets/ios-preview.png" alt="iOS Native SwiftUI" width="240">
</p>

## Explainer Video

<p align="center">
  <a href="https://youtu.be/h20ZFO7XbdA">
    <img src="website/assets/explainer-poster.jpg" alt="Watch the Fishing Conditions 2-minute explainer video on YouTube" width="760">
  </a>
</p>

Watch the 2-minute walkthrough on [YouTube](https://youtu.be/h20ZFO7XbdA) (local source stored in `store/media/fishingconditions-explainer.mp4`, gitignored to keep the repository lightweight).

## Features

- **Personal Go / Caution / No-Go Verdict Engine:** Evaluates forecasts against each spot's limits for wind, gusts, wave height, tidal current, exposed compass arcs, river blowout thresholds, and NWS alerts — including Puget Sound wind-against-tide steep chop warnings.
- **10-Day Hourly Forecasts & Y-Axis Scaled Graphs:** Wind & gusts vs. limit, air & feels-like temperature, hourly rain probability & accumulation, humidity, dew point, visibility, UV index, barometric pressure trends, and best daylight windows.
- **Saltwater Tides, Currents & Marine Swell:** Live 264-hour NOAA CO-OPS tides and `PUG*` tidal currents, Open-Meteo marine swell/SST (up to 8 days), and offline harmonic constituent predictions for `cabo_san_lucas`, `san_jose_del_cabo`, and `la_paz`.
- **Freshwater River Hydrology:** USGS instantaneous CFS discharge, gauge height, 12-hour rising/falling trend, water temperature, and 48-hour hydrographs.
- **36+ Built-In Waters & Live Station Discovery:** Default Favorites list, region/all filter chips, clickable Slippy-tile thumbnails & multi-spot maps, plus live NOAA/USGS directory search and import with automatic nearest-tide pairing.
- **100% Local-First Privacy:** Everything (favorites, custom rules, unit preferences, cached snapshots) persists on-device via **Room KMP + BundledSQLiteDriver** with zero cloud services or accounts.

## Architecture & Modules

| Module / Dir | Tech | Role |
|---|---|---|
| `:shared` (`org.fishingconditions.*`) | Kotlin Multiplatform (Android, JVM, iOS `arm64` / Simulator), Ktor, Room KMP, Koin, SKIE | Domain models, hydrology/astronomy/harmonic/rule engines, API clients, Room DB, and shared `ViewModel`s |
| `:composeUi` | Compose Multiplatform + Material 3 Adaptive (`NavigationSuiteScaffold`, `ListDetailPaneScaffold`) | Adaptive UI shared between Android and JVM Desktop |
| `:androidApp` | Jetpack Compose, OSMDroid | Android app (`org.fishingconditions.android`) |
| `:desktopApp` | Compose Desktop (macOS, Windows, Linux) | Desktop app (`org.fishingconditions.desktop`) & `jpackage` `.dmg`/`.msi`/`.exe` packaging |
| `iosApp/` | Native SwiftUI, Apple MapKit, Swift Charts | Native iOS UI (`org.fishingconditions.ios`) consuming `Shared.framework` + SKIE |
| `website/` | Static HTML/CSS/JS | Promotional site hosted at `https://fishingconditions.org` |

## Building & Running

All modules require **JDK 17+**.

### Shared & Desktop Unit Tests

```bash
./gradlew :shared:jvmTest :desktopApp:test
```

### Desktop (macOS / Windows / Linux)

```bash
./gradlew :desktopApp:run
```

Create a native installer:

- **macOS (`.dmg`):** `./gradlew :desktopApp:packageDmg`
- **Windows (`.msi` / `.exe`):** `.\scripts\build-windows-installer.ps1`

### Android

```bash
./gradlew :androidApp:assembleDebug
```

### iOS (macOS + Xcode + XcodeGen)

```bash
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64
cd iosApp && xcodegen generate
open FishingConditions.xcodeproj
```

## Public Data Sources

- [Open-Meteo](https://open-meteo.com/) (Weather & Marine models)
- [NOAA CO-OPS](https://tidesandcurrents.noaa.gov/) (Tide & Current predictions and station metadata)
- [USGS Water Services](https://waterservices.usgs.gov/) (Instantaneous river gauge telemetry)
- [National Weather Service](https://www.weather.gov/documentation/services-web-api) (Marine & weather alerts)
- [OpenStreetMap](https://www.openstreetmap.org/) contributors (Slippy tiles & OSMDroid maps) / Apple MapKit (iOS)

## Roadmap & Backlog

Planned features and release milestones live in [ROADMAP.md](ROADMAP.md) and [GitHub Issues](https://github.com/whelan-robert/fishing-conditions/issues).

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
