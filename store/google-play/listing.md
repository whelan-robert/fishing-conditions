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

• Interactive Chart Scrubbing & 10-Day Forecasts
Touch-drag across Wind & Gusts, Air & Feels-Like Temperature, Rain Probability & Accumulation, 264-hour Tide Curves, and River Hydrograph charts with live crosshair readouts, plus Humidity, Dew Point, Visibility, UV Index, Barometric Pressure trends, and top upcoming daylight fishing windows.

• Saltwater Tides, Currents, Buoys & Harmonics
Live NOAA CO-OPS tide curves and PUG* tidal current predictions, Canadian Hydrographic Service (CHS IWLS) stations for San Juan / Gulf Islands waters, live NOAA NDBC offshore wave/swell & SST buoys, Open-Meteo marine forecasts, plus built-in offline harmonic tide predictions for Cabo San Lucas, San José del Cabo, East Cape, Loreto, La Paz, and Magdalena Bay.

• Freshwater River Hydrology & Condition Alerts
USGS instantaneous river discharge (CFS), gauge height, 12-hour trends, water temperature, and optional on-device background notifications when Favorite spots hit a daylight GO window or NWS/river flood advisories trigger.

• Drop-a-Pin Custom Spots, Clustering & Home-Screen Widgets
Pin your go-to waters on the default Favorites tab or home-screen widget, view zoom-clustered OpenStreetMap maps, long-press anywhere to drop a pin and auto-pair the nearest tide/current or river station, search live NOAA/USGS directories, and export/import local JSON backups.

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
  - Phone screenshot set (`store/google-play/screenshots/phone/`, 6 × `1344×2992` Pixel 11 Pro XL PNGs): Favorites list, Outlook & Daylight Windows, Temperature/Rain/Tide Charts, Live Buoy Relative Map, Interactive Nautical Map, Discover Stations
  - 10" Tablet screenshot set (`store/google-play/screenshots/tablet-10in/`, 4 × `1920×1200` adaptive dual-pane PNGs): Dual-Pane Outlook, Nautical Map, Multi-Column Station Discovery, Units/Alerts/Backup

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
