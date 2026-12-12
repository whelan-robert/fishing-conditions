# Google Play Store Listing Metadata (`org.fishingconditions.android`)

## App Details
- **App Name:** Fishing Conditions
- **Default Language:** English (United States)
- **App or Game:** App
- **Free or Paid:** Free
- **Category:** Weather *(or Sports)*

## Short Description *(79 / 80 characters)*
```text
Local-first wind, tides, currents & river flows for PNW, Idaho & Cabo fishing.
```

## Full Description *(within 4,000-character limit)*
```text
Know before you launch with 10-day wind, tide, tidal current, marine swell, river flow, and Go / Caution / No-Go fishing verdicts — stored 100% locally on your device.

Built for anglers fishing Puget Sound & Salish Sea, Washington & Idaho rivers and lakes, and Cabo San Lucas / Baja California Sur, Fishing Conditions connects directly to public scientific & meteorological stations with zero accounts, zero tracking SDKs, and zero cloud servers.

KEY FEATURES

• Personal Go / Caution / No-Go Scoring
Configure each spot's tolerance for wind, gusts, wave height, tidal current speed, exposed wind compass arcs, and river flow min/max bounds. Includes automatic Puget Sound wind-against-tide steep chop warnings and National Weather Service marine alerts.

• 10-Day Hourly Forecasts & Y-Axis Scaled Graphs
Compare Wind & Gusts against your personal limit, Air & Feels-Like Temperature, Rain Probability & Hourly Accumulation, Humidity, Dew Point, Visibility, UV Index, Barometric Pressure trend arrows, and top upcoming daylight fishing windows.

• Saltwater Tides, Tidal Currents & Marine Swell
Live 264-hour NOAA CO-OPS tide curves and PUG* current predictions in Puget Sound, Open-Meteo marine wave/swell period and SST (up to 8 days), plus a built-in offline harmonic tide predictor for Cabo San Lucas, San José del Cabo, and La Paz.

• Freshwater River Hydrology (USGS)
Instantaneous river discharge (CFS), gauge height, 12-hour rising/falling trends, water temperature, and a 48-hour hydrograph benchmarked against fishable min/max flows.

• 36+ Built-In Waters, Favorites & Live Station Discovery
Pin your go-to waters on the default Favorites tab, inspect Slippy-tile previews and interactive OpenStreetMap views, or search live NOAA and USGS directories to import stations with automatic nearest-tide pairing.

• Material 3 Adaptive Design
Clean single-pane navigation on phones and dual-pane List-Detail + Navigation Rail layouts on tablets and foldables.

IMPORTANT SAFETY NOTICE
Forecasts, tide/current predictions, and ratings are informational trip-planning aids only—not a substitute for official USCG/NOAA navigation charts, marine weather broadcasts, or sound on-water judgment.
```

## Links & Support
- **Website:** `https://fishingconditions.org`
- **Privacy Policy URL:** `https://fishingconditions.org/privacy`
- **Support URL:** `https://fishingconditions.org/support`

## Play Console Questionnaire Answers
- **Data Safety:** Does your app collect or share any of the required user data types? → **No**
- **Ads:** Does your app contain ads? → **No**
- **IARC Content Rating:** Reference / Utility / Weather — All Ages (`Everyone`)
- **Generated Assets Checked Into Repo:**
  - `store/google-play/icon-512.png` (`512×512` PNG)
  - `store/google-play/feature-graphic-1024x500.png` (`1024×500` PNG)
  - Existing mobile screenshot baseline: `website/assets/android-preview.jpg` *(capture 4–8 full-resolution Pixel phone & tablet frames before final upload)*

## Building the Release `.aab`
Set upload keystore environment variables and run:
```bash
ANDROID_KEYSTORE_PATH=/path/to/upload.jks \
ANDROID_KEYSTORE_PASSWORD=... \
ANDROID_KEY_ALIAS=... \
ANDROID_KEY_PASSWORD=... \
./gradlew :androidApp:bundleRelease
```
Upload `androidApp/build/outputs/bundle/release/androidApp-release.aab` and `androidApp/build/outputs/mapping/release/mapping.txt` to Google Play Console.
