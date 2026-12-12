# iOS App (SwiftUI + KMP Shared ViewModels)

The iOS UI in `FishingConditions/` is written in native **SwiftUI** (using Apple `Charts` for tide curves and river hydrographs) and binds directly to the shared KMP `androidx.lifecycle.ViewModel`s (`SpotListViewModel`, `SpotDetailViewModel`, `EditSpotViewModel`, `SettingsViewModel`) bridged via **Touchlab SKIE**.

## Building `Shared.framework`

```bash
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64
```

## Opening in Xcode

Generate the `.xcodeproj` using [XcodeGen](https://github.com/yonaskolb/XcodeGen) and open it:

```bash
cd iosApp
xcodegen generate
open FishingConditions.xcodeproj
```
