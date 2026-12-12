import SwiftUI
import Shared

struct SettingsView: View {
    @Environment(\.dismiss) private var dismiss
    @StateObject private var holder = ViewModelStoreHolder {
        SharedViewModels.shared.settingsHolder()
    }
    @State private var uiState = SettingsUiState(
        preferences: UserPreferences(
            windUnit: .knots,
            tempUnit: .fahrenheit,
            heightUnit: .feet,
            pressureUnit: .inhg
        )
    )

    var body: some View {
        Form {
            Section("Units") {
                Picker("Wind Speed", selection: Binding(
                    get: { uiState.preferences.windUnit },
                    set: { holder.viewModel.setWindUnit(unit: $0) }
                )) {
                    Text("kt").tag(WindUnit.knots)
                    Text("mph").tag(WindUnit.mph)
                    Text("km/h").tag(WindUnit.kmh)
                }

                Picker("Temperature", selection: Binding(
                    get: { uiState.preferences.tempUnit },
                    set: { holder.viewModel.setTempUnit(unit: $0) }
                )) {
                    Text("°F").tag(TempUnit.fahrenheit)
                    Text("°C").tag(TempUnit.celsius)
                }

                Picker("Tide & Wave Height", selection: Binding(
                    get: { uiState.preferences.heightUnit },
                    set: { holder.viewModel.setHeightUnit(unit: $0) }
                )) {
                    Text("ft").tag(HeightUnit.feet)
                    Text("m").tag(HeightUnit.meters)
                }

                Picker("Pressure", selection: Binding(
                    get: { uiState.preferences.pressureUnit },
                    set: { holder.viewModel.setPressureUnit(unit: $0) }
                )) {
                    Text("inHg").tag(PressureUnit.inhg)
                    Text("hPa").tag(PressureUnit.hpa)
                }
            }

            Section("Local-First Storage") {
                Text("All favorite spots, rules, preferences, and cached forecasts live locally in SQLite via Room KMP. No cloud backend is used.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            Section("Safety & Privacy") {
                Text("Forecasts, tides, currents, river flows, and Go/No-Go ratings are informational aids only—always verify official USCG/NOAA charts and marine weather broadcasts before launching.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                if let privacyUrl = URL(string: "https://fishingconditions.org/privacy") {
                    Link("Privacy Policy (fishingconditions.org/privacy)", destination: privacyUrl)
                }
                if let supportUrl = URL(string: "https://fishingconditions.org/support") {
                    Link("App Support & FAQ (fishingconditions.org/support)", destination: supportUrl)
                }
            }
        }
        .navigationTitle("Units & Storage")
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                Button("Done") { dismiss() }
            }
        }
        .task {
            for await state in holder.viewModel.uiState {
                uiState = state
            }
        }
    }
}
