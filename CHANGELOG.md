# Changelog

All notable changes to **Fishing Conditions** (`org.fishingconditions`) are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Added
- **Local Backup & Cross-Device Sync ([#3](https://github.com/whelan-robert/fishing-conditions/issues/3)):** Versioned JSON export and import (`MERGE` and `REPLACE_ALL` modes) across Android, Desktop, and iOS.
- **Drop-a-Pin Custom Spot Creation ([#4](https://github.com/whelan-robert/fishing-conditions/issues/4)):** Long-press on mobile or right-click/long-press on Desktop maps to drop a pin and auto-pair the nearest NOAA tide/current or USGS river station.
- **NOAA NDBC Offshore Buoys ([#5](https://github.com/whelan-robert/fishing-conditions/issues/5)):** Real-time NDBC spectral buoy wave height, dominant period, wind gusts, and sea surface temperature cards on Android, Desktop, and iOS.
- **Interactive Chart Scrubbing ([#6](https://github.com/whelan-robert/fishing-conditions/issues/6)):** Drag and hover crosshairs with live inspection tooltips across Wind, Temperature, Rain, Tide Curve, and River Hydrograph charts.
- **Local On-Device Condition Alerts ([#7](https://github.com/whelan-robert/fishing-conditions/issues/7)):** Configurable background alerts (`WorkManager` / `BGAppRefreshTask` / desktop evaluator) with Room v2 to v3 migration and dispatch deduplication for Favorites daylight `GO` windows, NWS advisories, and river blowouts.
- **iPad, iPhone Duo & Home-Screen Widgets:** Native `NavigationSplitView` multi-column iPad/foldable iOS layout and shared-snapshot Favorites widgets for Android Glance/AppWidget and iOS WidgetKit.
- **Expanded Regional Coverage:** Live Canadian Hydrographic Service (CHS) IWLS tide integration for San Juan / Gulf Islands waters and expanded Baja Sur harmonic constituents (`east_cape`, `loreto`, `magdalena_bay`).
- **Desktop Ergonomics & Map Pin Clustering:** Shared zoom-aware `MapClusterEngine` across Desktop Skia, Android OSMDroid, and iOS MapKit, plus Desktop keyboard shortcuts (`Cmd/Ctrl+R`, `Cmd/Ctrl+F`, `Esc`).
- **Engineering Hardening & Contributor Polish:** Room `1 -> 2 -> 3` migration tests, Compose Desktop headless adaptive window-size-class UI tests, `-Xexpect-actual-classes` compiler opt-in, automated Firebase Hosting workflow for `website/`, `CONTRIBUTING.md`, GitHub issue/PR templates, and `CHANGELOG.md`.

### Compliance & Store Assets
- **Privacy, Support & Safety Notices ([#8](https://github.com/whelan-robert/fishing-conditions/issues/8)):** Published `fishingconditions.org/privacy` and `/support` pages alongside in-app marine/weather disclaimers.
- Prepared Play Store (`store/google-play/`) and Apple App Store (`store/apple-app-store/`, `PrivacyInfo.xcprivacy`) metadata and build configurations.
