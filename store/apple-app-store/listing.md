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
  • 10-Day Hourly Charts & Swift Charts Views: Inspect sustained wind vs. gusts, air & feels-like temperature, rain probability & accumulation, humidity, dew point, visibility, UV index, pressure trends, and top upcoming daylight windows.
  • Saltwater Tides, Currents & Swell: Live 264-hour NOAA CO-OPS tide curves and PUG* tidal current predictions, Open-Meteo marine swell & SST (up to 8 days), plus an offline harmonic tide predictor for Cabo San Lucas, San José del Cabo, and La Paz.
  • Freshwater River Hydrology: Real-time USGS discharge (CFS), gauge height, 12-hour rising/falling trends, water temperature, and 48-hour hydrographs.
  • 36+ Curated Waters & Station Discovery: Starred Favorites default view, Apple MapKit location previews and multi-spot maps, plus live NOAA/USGS station search & import with automatic nearest-tide pairing.

  SAFETY NOTICE
  Forecasts, tide/current predictions, and ratings are informational trip-planning aids only—not a substitute for official USCG/NOAA navigation charts, marine weather broadcasts, or sound on-water judgment.
  ```

## URLs & Privacy
- **Marketing URL:** `https://fishingconditions.org`
- **Support URL:** `https://fishingconditions.org/support`
- **Privacy Policy URL:** `https://fishingconditions.org/privacy`
- **App Privacy ("Nutrition Label"):** **Data Not Collected**
- **Privacy Manifest Checked In:** `iosApp/FishingConditions/PrivacyInfo.xcprivacy`

## App Review Notes
```text
No login or account is required. All 36+ built-in Puget Sound, Washington, Idaho, and Cabo San Lucas locations load locally from bundled SQLite storage and fetch live public data directly from Open-Meteo, NOAA CO-OPS, USGS Water Services, and api.weather.gov. Cabo San Lucas tides also compute offline via built-in harmonic constituents.
```

## Release Archive Steps (Xcode / Device)
1. Set signing Team & provisioning profile in Xcode (or `xcodebuild -allowProvisioningUpdates`).
2. Regenerate project and archive:
   ```bash
   cd iosApp && xcodegen generate
   xcodebuild -project FishingConditions.xcodeproj -scheme FishingConditions -configuration Release -sdk iphoneos -archivePath build/FishingConditions.xcarchive archive
   ```
3. Capture required 6.9" iPhone (`1320×2868` / `1290×2796`) screenshots from Xcode Simulator (`iPhone 18 Pro Max` / `iPhone 17 Pro Max`) for App Store Connect upload.
