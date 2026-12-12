# Fishing Conditions Roadmap & Backlog

Tracked improvements for **Fishing Conditions** (`org.fishingconditions`). High-priority P0/P1 items are also tracked in [GitHub Issues](https://github.com/whelan-robert/fishing-conditions/issues).

---

## P0 — Release & Distribution Readiness

- [ ] Publish `v1.0.0` GitHub Release with macOS (`.dmg`), Windows (`.msi` / `.exe`), and Android APK binaries — [#1](https://github.com/whelan-robert/fishing-conditions/issues/1)
- [ ] Configure production signing, R8 shrinking (Room/Ktor/Koin keep rules — rules & `:androidApp:bundleRelease` configured), Apple Developer ID notarization, Windows Authenticode, and `iosArm64` release archive — [#2](https://github.com/whelan-robert/fishing-conditions/issues/2)
- [x] Sync personal Pixel device build to `org.fishingconditions.android` (replacing earlier `com.fishingconditions.android` debug build)

### Store Publishing & Compliance (Apple App Store & Google Play)

- [x] **Privacy Policy, Support & Safety Disclaimer (`fishingconditions.org`)** — [#8](https://github.com/whelan-robert/fishing-conditions/issues/8)
  - Published `https://fishingconditions.org/privacy` & `https://fishingconditions.org/support`, plus in-app Marine & Weather Safety Notices
- [ ] **Google Play Store Submission (`org.fishingconditions.android`)** — [#9](https://github.com/whelan-robert/fishing-conditions/issues/9)
  - Checked in: `androidApp/proguard-rules.pro`, R8 `.aab` config, `store/google-play/icon-512.png`, `store/google-play/feature-graphic-1024x500.png`, `store/google-play/listing.md`
  - Remaining: upload keystore & Play App Signing, tablet screenshots, Play Console declarations & closed testing rollout
- [ ] **Apple App Store Submission (`org.fishingconditions.ios`)** — [#10](https://github.com/whelan-robert/fishing-conditions/issues/10)
  - Checked in: `iosApp/FishingConditions/PrivacyInfo.xcprivacy`, `ITSAppUsesNonExemptEncryption = NO` & Release `iosArm64` config in `iosApp/project.yml`, `store/apple-app-store/listing.md`
  - Remaining: Apple Developer signing profile, `iosArm64` TestFlight archive, required 6.9" iPhone/iPad screenshots & App Store Connect submission

## P1 — High-Value Angler Features

- [x] **Local Backup & Cross-Device Sync:** Export/import spots, Favorites, rules, and unit preferences via `.json` — [#3](https://github.com/whelan-robert/fishing-conditions/issues/3)
- [ ] **Drop-a-Pin Custom Spot Creation:** Long-press (mobile) or right-click (desktop) on the map with auto-paired nearest NOAA tide/current or USGS gauge — [#4](https://github.com/whelan-robert/fishing-conditions/issues/4)
- [ ] **NOAA NDBC Buoy Observations:** Supplement Open-Meteo marine models with live measured wave height, dominant period, wind gusts, and SST — [#5](https://github.com/whelan-robert/fishing-conditions/issues/5)
- [ ] **Interactive Chart Scrubbing:** Touch-drag and mouse-hover crosshairs/tooltips on Wind, Temperature, Rain, Tide Curve, and River Hydrograph charts — [#6](https://github.com/whelan-robert/fishing-conditions/issues/6)
- [ ] **Local On-Device Condition Alerts:** Background notifications (`WorkManager` / `BGAppRefreshTask`) when Favorites hit a daylight `GO` window or NWS/flood advisories trigger — [#7](https://github.com/whelan-robert/fishing-conditions/issues/7)

## P2 — Cross-Platform UX & Data Expansion

- [ ] **iPad, iPhone Duo & iOS Polish:** Native `NavigationSplitView` / adaptive dual-screen layout for iPad and the new iPhone Duo foldable, plus optional iOS/Android home-screen Favorites widgets
- [ ] **Expanded Regional Coverage:** Canadian Hydrographic Service (CHS) tides for San Juan / Gulf Islands overlap and additional Baja Sur harmonic stations (East Cape, Loreto, Magdalena Bay)
- [ ] **Desktop Ergonomics & Map Clustering:** Keyboard shortcuts (`⌘R`/`Ctrl+R` refresh, `⌘F` focus search, `Esc` close edit pane) and map pin clustering when zoomed out

## P3 — Engineering Hardening & Open-Source Polish

- [ ] **Migration & Adaptive UI Tests:** Room KMP `1 → 2` migration tests and Compose UI adaptive window-size-class tests
- [ ] **Build & Website Automation:** Add `-Xexpect-actual-classes` opt-in in `:shared`/`:composeUi` and automate Firebase Hosting deploys for `website/` on pushes to `main`
- [ ] **Contributor Docs:** Add `CONTRIBUTING.md`, issue/PR templates, and `CHANGELOG.md`
