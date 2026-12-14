# Fishing Conditions Roadmap & Backlog

Tracked improvements for **Fishing Conditions** (`org.fishingconditions`). High-priority P0/P1 items are also tracked in [GitHub Issues](https://github.com/whelan-robert/fishing-conditions/issues).

---

## P0 — Release & Distribution Readiness

- [x] Publish `v1.0.0` GitHub Release with macOS (`.dmg`), Windows (`.msi` / `.exe`), Android `.apk`/`.aab`, and `SHA256SUMS.txt` (automated via [`.github/workflows/desktop-installers.yml`](.github/workflows/desktop-installers.yml) on `v*` tag push) — [#1](https://github.com/whelan-robert/fishing-conditions/issues/1)
- [ ] Configure production signing credentials & run store releases: R8/WorkManager/Widget ProGuard rules (`androidApp/proguard-rules.pro`), Android upload keystore helper (`scripts/create-android-keystore.sh`), macOS signing/notarization hooks (`desktopApp/build.gradle.kts`), Windows Authenticode CI hook, iOS App Group entitlements & widget `PrivacyInfo.xcprivacy`, and full runbook (`docs/RELEASE.md`) checked in — [#2](https://github.com/whelan-robert/fishing-conditions/issues/2)
- [x] Sync personal Pixel device build to `org.fishingconditions.android` (replacing earlier `com.fishingconditions.android` debug build)

### Store Publishing & Compliance (Apple App Store & Google Play)

- [x] **Privacy Policy, Support & Safety Disclaimer (`fishingconditions.org`)** — [#8](https://github.com/whelan-robert/fishing-conditions/issues/8)
  - Published `https://fishingconditions.org/privacy` & `https://fishingconditions.org/support`, plus in-app Marine & Weather Safety Notices
- [ ] **Google Play Store Submission (`org.fishingconditions.android`)** — [#9](https://github.com/whelan-robert/fishing-conditions/issues/9)
  - Checked in: `androidApp/proguard-rules.pro` (hardened for Ktor/Room/WorkManager/Widget), R8 `.aab` config, `scripts/create-android-keystore.sh`, `store/google-play/icon-512.png`, `store/google-play/feature-graphic-1024x500.png`, `store/google-play/screenshots/phone/` (6 × `1344×2992`), `store/google-play/screenshots/tablet-10in/` (4 × `1920×1200`), updated `store/google-play/listing.md`
  - Remaining: generate upload keystore, Play Console declarations & closed testing rollout
- [ ] **Apple App Store Submission (`org.fishingconditions.ios`)** — [#10](https://github.com/whelan-robert/fishing-conditions/issues/10)
  - Checked in: `iosApp/FishingConditions/PrivacyInfo.xcprivacy` + `FishingConditionsWidget/PrivacyInfo.xcprivacy`, App Group (`group.org.fishingconditions.ios`) `.entitlements`, `ITSAppUsesNonExemptEncryption = NO` & Release `iosArm64` config in `iosApp/project.yml`, `store/apple-app-store/screenshots/iphone-6.9/` (5 × `1320×2868`), `store/apple-app-store/screenshots/ipad-13/` (4 × `2064×2752`), updated `store/apple-app-store/listing.md`
  - Remaining: Apple Developer signing profile (`group.org.fishingconditions.ios`), `iosArm64` TestFlight archive & App Store Connect submission

## P1 — High-Value Angler Features

- [x] **Local Backup & Cross-Device Sync:** Export/import spots, Favorites, rules, and unit preferences via `.json` — [#3](https://github.com/whelan-robert/fishing-conditions/issues/3)
- [x] **Drop-a-Pin Custom Spot Creation:** Long-press (mobile) or right-click (desktop) on the map with auto-paired nearest NOAA tide/current or USGS gauge — [#4](https://github.com/whelan-robert/fishing-conditions/issues/4)
- [x] **NOAA NDBC Buoy Observations:** Supplement Open-Meteo marine models with live measured wave height, dominant period, wind gusts, and SST — [#5](https://github.com/whelan-robert/fishing-conditions/issues/5)
- [x] **Interactive Chart Scrubbing:** Touch-drag and mouse-hover crosshairs/tooltips on Wind, Temperature, Rain, Tide Curve, and River Hydrograph charts — [#6](https://github.com/whelan-robert/fishing-conditions/issues/6)
- [x] **Local On-Device Condition Alerts:** Background notifications (`WorkManager` / `BGAppRefreshTask`) when Favorites hit a daylight `GO` window or NWS/flood advisories trigger — [#7](https://github.com/whelan-robert/fishing-conditions/issues/7)

## P2 — Cross-Platform UX & Data Expansion

- [x] **iPad, iPhone Duo & iOS Polish:** Native `NavigationSplitView` / adaptive dual-screen layout for iPad and the new iPhone Duo foldable, plus optional iOS/Android home-screen Favorites widgets
- [x] **Expanded Regional Coverage:** Canadian Hydrographic Service (CHS) tides for San Juan / Gulf Islands overlap and additional Baja Sur harmonic stations (East Cape, Loreto, Magdalena Bay)
- [x] **Desktop Ergonomics & Map Clustering:** Keyboard shortcuts (`⌘R`/`Ctrl+R` refresh, `⌘F` focus search, `Esc` close edit pane) and map pin clustering when zoomed out
- [x] **Googlebook & Chromebook Desktop Support (`androidApp`):** Non-touchscreen manifest opt-in (`<uses-feature touchscreen required="false">`), freeform window `<layout>` sizing, desktop `configChanges`, hardware keyboard shortcuts (`Ctrl+R`, `Ctrl+F`, `Esc` + OS shortcut overlay), mouse-wheel map zoom & right-click Drop-a-Pin, and full `arm64-v8a` + `x86_64` ABI packaging

## P3 — Engineering Hardening & Open-Source Polish

- [x] **Migration & Adaptive UI Tests:** Room KMP `1 → 2` migration tests and Compose UI adaptive window-size-class tests
- [x] **Build & Website Automation:** Add `-Xexpect-actual-classes` opt-in in `:shared`/`:composeUi` and automate Firebase Hosting deploys for `website/` on pushes to `main`
- [x] **Contributor Docs:** Add `CONTRIBUTING.md`, issue/PR templates, and `CHANGELOG.md`

---

## v1.1 Planned Release

- [ ] **Clarify or show skipped days in "Best Upcoming Daylight Windows":** `ConditionEvaluator.computeBestWindows()` (`shared/src/commonMain/kotlin/org/fishingconditions/domain/engine/ConditionEvaluator.kt`) only emits contiguous daylight stretches of ≥2 consecutive `GOOD` (`GO`) hours (capped at 6 windows), silently omitting days that only have `FAIR` (`CAUTION`) or `POOR` (`NO-GO`) conditions (e.g., `Mon 12/14`, `Fri 12/18`, `Sun 12/20`). Add a subtitle clarifying the criteria ("≥2 hr GO windows within your limits") and/or show skipped days with their limiting reason (e.g., `"No GO window — Wind / Gusts"`), plus tap-to-jump from any window row to that day's forecast tab — [#11](https://github.com/whelan-robert/fishing-conditions/issues/11)
- [ ] **Interactive OpenSeaMap Nautical Feature Inspection (Hover & Click):** Make nautical chart features (buoys, beacons, lighthouses/light characteristics, lateral/cardinal marks, anchorages, hazards, marinas) interactive when the **Nautical** layer is enabled. Query OpenStreetMap `seamark:*` vector metadata for visible map bounds (via Overpass API when zoomed in, debounced & cached locally in Room SQLite) since raster `tiles.openseamap.org` PNGs carry no metadata. Show a compact hover tooltip on Desktop/iPadOS with basic info (name, type, light characteristic) and open a full details card/sheet on click/tap (decoded INT-1/IALA tags, light color/period/range, topmark, fog signal, coordinates, and distance/bearing from the active fishing spot) — [#12](https://github.com/whelan-robert/fishing-conditions/issues/12)
