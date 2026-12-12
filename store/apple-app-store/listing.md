# Apple App Store Connect Metadata (`org.fishingconditions.ios`)

## App Information
- **App Name:** Fishing Conditions
- **Bundle ID:** `org.fishingconditions.ios`
- **SKU:** `fishing-conditions-ios-1`
- **Primary Language:** English (U.S.)
- **Primary Category:** Weather *(Secondary: Sports)*
- **Age Rating:** `4+` (No objectionable content)
- **Export Compliance:** Exempt (`ITSAppUsesNonExemptEncryption = NO` — standard HTTPS/TLS only)

## Version 1.0.0 Listing Copy
- **Subtitle *(29 / 30 characters)*:**
  ```text
  Wind, Tides & River Forecasts
  ```
- **Promotional Text *(154 / 170 characters)*:**
  ```text
  10-day wind, tide, current & river flow forecasts for Puget Sound, Washington, Idaho & Cabo San Lucas — stored 100% locally on your iPhone with zero accounts.
  ```
- **Keywords *(99 / 100 characters)*:**
  ```text
  fishing,tide,tides,wind,weather,puget sound,cabo,river,usgs,noaa,solunar,marine,swell,current,salmon
  ```
- **Description:**
  ```text
  Know before you launch with 10-day wind, tide, tidal current, marine swell, river flow, and Go / Caution / No-Go fishing verdicts — stored 100% locally on your iPhone.

  Built specifically for anglers fishing Puget Sound & Salish Sea, Washington & Idaho rivers and lakes, and Cabo San Lucas / Baja California Sur, Fishing Conditions connects directly to public scientific & meteorological stations with zero user accounts, zero tracking SDKs, and zero cloud servers.

  KEY FEATURES
  • Personal Go / Caution / No-Go Verdicts: Scores each location against your tolerances for wind, gusts, wave height, tidal current speed, exposed wind compass arcs, and river flow thresholds. Flags dangerous Puget Sound wind-against-tide steep chop conditions and NWS marine advisories.
  • Interactive Swift Charts & 10-Day Forecasts: Touch-drag across Wind vs. Gusts, Temperature, Rain, 264-hour Tide Curves, and River Hydrograph charts for live crosshair values alongside UV index, humidity, pressure trends, and best daylight windows.
  • Saltwater Tides, Buoys, Currents & Harmonics: Live NOAA CO-OPS tides and PUG* currents, Canadian Hydrographic Service (CHS IWLS) stations across the San Juan / Gulf Islands, NOAA NDBC offshore wave buoys, Open-Meteo marine swell & SST, plus offline harmonic tides for Cabo San Lucas, San José del Cabo, East Cape, Loreto, La Paz, and Magdalena Bay.
  • Freshwater River Hydrology & Local Alerts: Real-time USGS discharge (CFS), gauge height, 12-hour rising/falling trends, 48-hour hydrographs, and optional local background alerts when Favorites hit daylight GO windows or advisories trigger.
  • Drop-a-Pin Custom Spots, Clustering & Widgets: Starred Favorites default view, Apple MapKit pin clustering and long-press custom spot creation with nearest-station pairing, home-screen Favorites WidgetKit extension, live NOAA/USGS station discovery, and JSON backup export/import.
  • Native iPad & iPhone Support: Multi-column NavigationSplitView on iPad and landscape foldables alongside streamlined iPhone navigation.

  SAFETY NOTICE
  Forecasts, tide/current predictions, and ratings are informational trip-planning aids only—not a substitute for official USCG/NOAA navigation charts, marine weather broadcasts, or sound on-water judgment.
  ```

## URLs & Privacy
- **Marketing URL:** `https://fishingconditions.org`
- **Support URL:** `https://fishingconditions.org/support`
- **Privacy Policy URL:** `https://fishingconditions.org/privacy`
- **App Privacy ("Nutrition Label"):** **Data Not Collected**
- **Privacy Manifests Checked In:**
  - `iosApp/FishingConditions/PrivacyInfo.xcprivacy` (`NSPrivacyAccessedAPICategoryFileTimestamp` `C617.1`, `NSPrivacyAccessedAPICategoryUserDefaults` `CA92.1`/`1C8F.1`)
  - `iosApp/FishingConditionsWidget/PrivacyInfo.xcprivacy` (`NSPrivacyAccessedAPICategoryUserDefaults` `CA92.1`/`1C8F.1`)
- **Entitlements & App Group:** `group.org.fishingconditions.ios` configured in `FishingConditions.entitlements` and `FishingConditionsWidget.entitlements` (ensure the App Group ID is registered on your Apple Developer Team before archiving).

## App Review Notes
```text
No login or account is required. All 36+ built-in Puget Sound, Washington, Idaho, and Cabo San Lucas locations load locally from bundled SQLite storage and fetch live public data directly from Open-Meteo, NOAA CO-OPS, USGS Water Services, and api.weather.gov. Cabo San Lucas tides also compute offline via built-in harmonic constituents.
```

## Release Archive & Screenshot Assets
- **6.9" iPhone Screenshots Checked In (`store/apple-app-store/screenshots/iphone-6.9/`):** 5 × `1320×2868` PNGs (Favorites list, Puget Sound Detail, Cabo San Lucas Detail, Interactive Nautical Map, Discover Stations).
- **13" iPad Screenshots Checked In (`store/apple-app-store/screenshots/ipad-13/`):** 4 × `2064×2752` PNGs (`NavigationSplitView` Puget Sound w/ Relative Buoy Map, `NavigationSplitView` Cabo San Lucas, Interactive Nautical Map, Discover Stations).
1. Set signing Team & provisioning profile in Xcode (or `xcodebuild -allowProvisioningUpdates`).
2. Regenerate project and archive:
   ```bash
   cd iosApp && xcodegen generate
   xcodebuild -project FishingConditions.xcodeproj -scheme FishingConditions -configuration Release -sdk iphoneos -archivePath build/FishingConditions.xcarchive archive
   ```
3. Upload the checked-in `iphone-6.9` (`1320×2868`) and `ipad-13` (`2064×2752`) screenshot sets into App Store Connect.
