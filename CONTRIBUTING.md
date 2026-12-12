# Contributing to Fishing Conditions

Thank you for helping improve **Fishing Conditions** (`org.fishingconditions`)! This project is 100% local-first, cross-platform Kotlin Multiplatform + native SwiftUI, and licensed under the Apache License 2.0.

## Architecture & Module Layout

| Module / Directory | Technology | Purpose |
|---|---|---|
| `:shared` | Kotlin Multiplatform (Android, JVM, iOS), Ktor, Room KMP, Koin, SKIE | Domain models, evaluation engines (Go/Caution/No-Go verdicts, harmonic tides, astronomy, pin matching, clustering, alerts), API clients, Room database & DAOs, shared `ViewModel`s |
| `:composeUi` | Compose Multiplatform + Material 3 Adaptive | Adaptive shared UI for Android and Desktop (`NavigationSuiteScaffold`, `ListDetailPaneScaffold`, charts, map controls) |
| `:androidApp` | Jetpack Compose, WorkManager, OSMDroid | Android entry point, app widget, background alert worker, OSMDroid map host |
| `:desktopApp` | Compose Desktop (`jpackage`) | macOS, Windows, and Linux desktop host, keyboard shortcuts, headless UI test harness |
| `iosApp/` | SwiftUI, MapKit, Swift Charts, WidgetKit | 100% native iOS/iPadOS/watch/widget UI bound to `:shared` via SKIE |
| `website/` | Static HTML/CSS/JS | Promotional site, privacy policy (`/privacy`), and support (`/support`) hosted on Firebase (`fishingconditions.org`) |

## Prerequisites

- **JDK 17+** (used by all Gradle targets and `jpackage` desktop builds)
- **Android SDK 36** (minimum SDK 26) for `:androidApp` and Android targets in `:shared` / `:composeUi`
- **Xcode + XcodeGen** on macOS for regenerating and typechecking/building `iosApp/`

## Building & Running Tests

Run the shared unit/migration tests and desktop adaptive UI tests:

```bash
./gradlew :shared:testDebugUnitTest :shared:jvmTest :desktopApp:test --console=plain
```

Verify Android assembly and the iOS Simulator framework + SwiftUI typecheck (macOS):

```bash
./gradlew :desktopApp:compileKotlin :androidApp:assembleDebug :shared:linkDebugFrameworkIosSimulatorArm64 --console=plain
xcrun -sdk iphonesimulator swiftc -typecheck -target arm64-apple-ios17.0-simulator -F shared/build/bin/iosSimulatorArm64/debugFramework iosApp/FishingConditions/*.swift
```

Run the desktop app locally:

```bash
./gradlew :desktopApp:run
```

## Core Engineering Conventions

1. **100% Local-First Privacy:** Never introduce user accounts, cloud sync backends, ad SDKs, or telemetry/analytics SDKs. All favorites, spots, custom rules, cached snapshots, and alert logs remain on-device in Room KMP (`BundledSQLiteDriver`).
2. **Database Schema & Migrations:** Every change to `@Database` entities in `AppDatabase` requires incrementing the schema `version`, exporting the generated schema JSON under `shared/schemas/`, adding an explicit `Migration(old, new)`, and adding migration tests in `shared/src/jvmTest/kotlin/org/fishingconditions/DatabaseMigrationTest.kt`.
3. **iOS UI Parity:** Keep `iosApp/` in native SwiftUI (`NavigationSplitView`, `MapKit`, `Swift Charts`), sharing domain logic, API clients, persistence, and `ViewModel`s from `:shared` with SKIE.
4. **Adaptive Layouts:** Android and Desktop UI changes in `:composeUi` should preserve compact single-pane and expanded multi-pane ergonomics verified in `desktopApp/src/test/kotlin/org/fishingconditions/desktop/AdaptiveUiTest.kt`.
5. **External Weather & Tide Providers:** Respect upstream public APIs (Open-Meteo, NOAA CO-OPS, NOAA NDBC, USGS NWIS, NWS, CHS IWLS) with local caching and offline harmonic fallbacks.

## Automated Website Deployment

`.github/workflows/deploy-website.yml` automatically deploys changes under `website/`, `firebase.json`, or `.firebaserc` to Firebase Hosting (`fishing-conditions-pnw` live channel) on pushes to `main`.

To enable this in GitHub Actions, configure the repository secret:
- `FIREBASE_SERVICE_ACCOUNT_FISHING_CONDITIONS_PNW`: JSON key for a Google Cloud service account with Firebase Hosting Admin permissions.

## Pull Request Workflow

1. Fork or branch from `main` and keep PRs focused on a single feature or bug fix.
2. Add or update unit, migration, or Compose UI tests covering your change.
3. Confirm CI checks pass (`./gradlew :shared:jvmTest :desktopApp:test :desktopApp:compileKotlin`).
4. Update `CHANGELOG.md` under `[Unreleased]` for user-visible changes.
5. By contributing, you agree that your contributions will be licensed under the **Apache License 2.0** (see `LICENSE`).
