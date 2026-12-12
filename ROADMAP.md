# Fishing Conditions Roadmap & Backlog

Tracked improvements for **Fishing Conditions** (`org.fishingconditions`). High-priority P0/P1 items are also tracked in [GitHub Issues](https://github.com/whelan-robert/fishing-conditions/issues).

---

## P0 — Release & Distribution Readiness

- [ ] Publish `v1.0.0` GitHub Release with macOS (`.dmg`), Windows (`.msi` / `.exe`), and Android APK binaries — [#1](https://github.com/whelan-robert/fishing-conditions/issues/1)
- [ ] Configure production signing, R8 shrinking (Room/Ktor/Koin keep rules), Apple Developer ID notarization, Windows Authenticode, and `iosArm64` release archive — [#2](https://github.com/whelan-robert/fishing-conditions/issues/2)
- [ ] Sync personal Pixel device build to `org.fishingconditions.android` (replacing earlier `com.fishingconditions.android` debug build)

### Store Publishing & Compliance (Apple App Store & Google Play)

- [ ] **Privacy Policy, Support & Safety Disclaimer (`fishingconditions.org`)** — [#8](https://github.com/whelan-robert/fishing-conditions/issues/8)
  - Publish `/privacy` (100% local SQLite storage, zero accounts/analytics/ads, public weather/tide/river endpoints) and `/support` pages on `fishingconditions.org`, plus marine/weather safety disclaimers
- [ ] **Google Play Store Submission (`org.fishingconditions.android`)** — [#9](https://github.com/whelan-robert/fishing-conditions/issues/9)
  - Play Console registration, upload keystore & Play App Signing, signed release `.aab` + R8 `mapping.txt`, `512×512` icon, `1024×500` Feature Graphic, phone & 7"/10" tablet screenshots, store copy (short/full description), Data Safety / IARC content rating / ads declarations, closed testing track → production
- [ ] **Apple App Store Submission (`org.fishingconditions.ios`)** — [#10](https://github.com/whelan-robert/fishing-conditions/issues/10)
  - Developer Portal App ID & Distribution profile, `PrivacyInfo.xcprivacy` Privacy Manifest & `ITSAppUsesNonExemptEncryption = NO`, signed `iosArm64` release archive & TestFlight build, required 6.9" iPhone (and iPad if universal) screenshots, App Store Connect metadata/keywords/subtitle, App Privacy ("Data Not Collected"), 4+ age rating, and App Review notes

## P1 — High-Value Angler Features

- [ ] **Local Backup & Cross-Device Sync:** Export/import spots, Favorites, rules, and unit preferences via `.json` — [#3](https://github.com/whelan-robert/fishing-conditions/issues/3)
- [ ] **Drop-a-Pin Custom Spot Creation:** Long-press (mobile) or right-click (desktop) on the map with auto-paired nearest NOAA tide/current or USGS gauge — [#4](https://github.com/whelan-robert/fishing-conditions/issues/4)
- [ ] **NOAA NDBC Buoy Observations:** Supplement Open-Meteo marine models with live measured wave height, dominant period, wind gusts, and SST — [#5](https://github.com/whelan-robert/fishing-conditions/issues/5)
- [ ] **Interactive Chart Scrubbing:** Touch-drag and mouse-hover crosshairs/tooltips on Wind, Temperature, Rain, Tide Curve, and River Hydrograph charts — [#6](https://github.com/whelan-robert/fishing-conditions/issues/6)
- [ ] **Local On-Device Condition Alerts:** Background notifications (`WorkManager` / `BGAppRefreshTask`) when Favorites hit a daylight `GO` window or NWS/flood advisories trigger — [#7](https://github.com/whelan-robert/fishing-conditions/issues/7)

## P2 — Cross-Platform UX & Data Expansion

- [ ] **iPad & iOS Polish:** Native `NavigationSplitView` for iPad adaptive layout, plus optional iOS/Android home-screen Favorites widgets
- [ ] **Expanded Regional Coverage:** Canadian Hydrographic Service (CHS) tides for San Juan / Gulf Islands overlap and additional Baja Sur harmonic stations (East Cape, Loreto, Magdalena Bay)
- [ ] **Desktop Ergonomics & Map Clustering:** Keyboard shortcuts (`⌘R`/`Ctrl+R` refresh, `⌘F` focus search, `Esc` close edit pane) and map pin clustering when zoomed out
- [ ] **Private Local Trip & Catch Log:** On-device SQLite trip log per spot automatically snapshotting wind, tide phase, pressure trend, moon phase, and CFS

## P3 — Engineering Hardening & Open-Source Polish

- [ ] **Migration & Adaptive UI Tests:** Room KMP `1 → 2` migration tests and Compose UI adaptive window-size-class tests
- [ ] **Build & Website Automation:** Add `-Xexpect-actual-classes` opt-in in `:shared`/`:composeUi` and automate Firebase Hosting deploys for `website/` on pushes to `main`
- [ ] **Contributor Docs:** Add `CONTRIBUTING.md`, issue/PR templates, and `CHANGELOG.md`
