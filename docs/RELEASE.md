# Release & Store Distribution Guide

This runbook documents how to build, sign, and publish **Fishing Conditions** (`org.fishingconditions`) across GitHub Releases, Google Play Store, Apple App Store, macOS, and Windows.

---

## 1. GitHub Release Automation (`v*` Tags)

The workflow [`.github/workflows/desktop-installers.yml`](../.github/workflows/desktop-installers.yml) builds Android (`.apk`, `.aab`, `mapping.txt`), macOS (`.dmg`), and Windows (`.msi`, `.exe`) installers and publishes a GitHub Release with `SHA256SUMS.txt` whenever a `v*` tag is pushed (or via manual `workflow_dispatch`).

### Optional Signing Secrets in GitHub Actions

Configure these under **Settings → Secrets and variables → Actions** before tagging a signed production release:

| Platform | Secret Name | Purpose |
|---|---|---|
| Android | `ANDROID_KEYSTORE_BASE64` | Base64-encoded Play upload `.jks` / `.p12` keystore |
| Android | `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| Android | `ANDROID_KEY_ALIAS` | Key alias (e.g., `fishing-conditions-upload`) |
| Android | `ANDROID_KEY_PASSWORD` | Key password |
| macOS | `MACOS_SIGNING_IDENTITY` | `Developer ID Application: <Name> (<TeamID>)` certificate installed in runner/local keychain |
| macOS | `APPLE_NOTARIZATION_APPLE_ID` | Apple ID email for `notarytool` |
| macOS | `APPLE_NOTARIZATION_PASSWORD` | App-specific password for notarization |
| macOS | `APPLE_TEAM_ID` | 10-character Apple Developer Team ID |
| Windows | `WINDOWS_CERT_BASE64` | Base64-encoded `.pfx` Authenticode code-signing certificate |
| Windows | `WINDOWS_CERT_PASSWORD` | `.pfx` password |
| Website | `FIREBASE_SERVICE_ACCOUNT_FISHING_CONDITIONS_PNW` | Service account JSON for Firebase Hosting deploys |

### Tagging `v1.0.0`

```bash
git checkout main && git pull origin main
git tag -a v1.0.0 -m "Release v1.0.0"
git push origin v1.0.0
```

---

## 2. Google Play Store (`org.fishingconditions.android`)

1. **Generate an Upload Keystore** (stored outside the repo):
   ```bash
   ./scripts/create-android-keystore.sh
   ```
2. **Build Signed R8 `.aab` Locally** (or via GitHub Actions):
   ```bash
   ANDROID_KEYSTORE_PATH="$HOME/.keystores/fishing-conditions-upload.jks" \
   ANDROID_KEYSTORE_PASSWORD="..." \
   ANDROID_KEY_ALIAS="fishing-conditions-upload" \
   ANDROID_KEY_PASSWORD="..." \
   ./gradlew :androidApp:bundleRelease --console=plain
   ```
   Outputs:
   - Bundle: `androidApp/build/outputs/bundle/release/androidApp-release.aab`
   - Mapping file: `androidApp/build/outputs/mapping/release/mapping.txt`
3. **Play Console Submission:**
   - Enable **Play App Signing** using your upload certificate.
   - Upload `androidApp-release.aab` and `mapping.txt` to Internal / Closed Testing first.
   - Copy store text from [`store/google-play/listing.md`](../store/google-play/listing.md) and upload `store/google-play/icon-512.png`, `store/google-play/feature-graphic-1024x500.png`, plus phone & tablet screenshots.

---

## 3. Apple App Store (`org.fishingconditions.ios` & WidgetKit)

1. **Apple Developer Portal Setup:**
   - Ensure App IDs `org.fishingconditions.ios` and `org.fishingconditions.ios.widget` have the **App Groups** capability enabled with `group.org.fishingconditions.ios`.
   - Confirm both `iosApp/FishingConditions/PrivacyInfo.xcprivacy` and `iosApp/FishingConditionsWidget/PrivacyInfo.xcprivacy` are included in their respective targets (already declared in `iosApp/project.yml`).
2. **Generate Xcode Project & Archive (`iosArm64`):**
   ```bash
   cd iosApp && xcodegen generate
   xcodebuild -project FishingConditions.xcodeproj \
     -scheme FishingConditions \
     -configuration Release \
     -sdk iphoneos \
     -archivePath build/FishingConditions.xcarchive \
     DEVELOPMENT_TEAM="<YOUR_TEAM_ID>" \
     -allowProvisioningUpdates \
     archive
   ```
3. **App Store Connect & TestFlight:**
   - Open `iosApp/build/FishingConditions.xcarchive` in **Xcode Organizer** → **Distribute App → App Store Connect**.
   - Use metadata and App Review notes from [`store/apple-app-store/listing.md`](../store/apple-app-store/listing.md).
   - Capture 6.9" iPhone and 13" iPad screenshots from Xcode Simulator before submitting for review.

---

## 4. Desktop Installers (macOS `.dmg` & Windows `.msi`/`.exe`)

- **macOS (local signed & notarized build):**
  ```bash
  MACOS_SIGNING_IDENTITY="Developer ID Application: ..." \
  APPLE_NOTARIZATION_APPLE_ID="..." \
  APPLE_NOTARIZATION_PASSWORD="..." \
  APPLE_TEAM_ID="..." \
  ./gradlew :desktopApp:packageDmg --console=plain
  ```
  Output: `desktopApp/build/compose/binaries/main/dmg/`
- **Windows:** Run `.\scripts\build-windows-installer.ps1` on Windows 10/11 (or trigger `windows-msi` in GitHub Actions).
