import SwiftUI
import Shared

struct EditSpotView: View {
    let spotId: String?
    let initialLatitude: Double?
    let initialLongitude: Double?

    @Environment(\.dismiss) private var dismiss
    @StateObject private var holder: ViewModelStoreHolder<EditSpotViewModel>
    @State private var uiState = EditSpotUiState(
        isEditing: false,
        isFavorite: true,
        name: "",
        region: "Puget Sound",
        waterType: .saltwaterInshore,
        latitudeText: "47.602",
        longitudeText: "-122.358",
        timeZoneId: "America/Los_Angeles",
        noaaTideStationId: "",
        noaaCurrentStationId: "",
        usgsSiteId: "",
        harmonicStationKey: "",
        maxWindKnotsText: "15",
        maxWaveFeetText: "3.5",
        maxCurrentKnotsText: "2.5",
        warnWindAgainstTide: true,
        minRiverCfsText: "",
        maxRiverCfsText: "",
        exposedArcStartText: "",
        exposedArcEndText: "",
        notes: "",
        validationError: nil,
        isSaving: false,
        savedSuccess: false,
        isAutoPairing: false,
        autoPairingMessage: nil,
        savedSpotId: nil
    )

    init(spotId: String?, initialLatitude: Double? = nil, initialLongitude: Double? = nil) {
        self.spotId = spotId
        self.initialLatitude = initialLatitude
        self.initialLongitude = initialLongitude
        _holder = StateObject(wrappedValue: ViewModelStoreHolder {
            SharedViewModels.shared.editSpotHolder(spotId: spotId)
        })
    }

    var body: some View {
        Form {
            if let error = uiState.validationError {
                Text(error).foregroundStyle(.red)
            }

            Section("Location") {
                TextField("Spot Name", text: binding(\.name, holder.viewModel.updateName))
                Toggle("Show in Favorites", isOn: Binding(
                    get: { uiState.isFavorite },
                    set: { holder.viewModel.updateIsFavorite(v: $0) }
                ))
                TextField("Region", text: binding(\.region, holder.viewModel.updateRegion))
                Picker("Water Profile", selection: Binding(
                    get: { uiState.waterType },
                    set: { holder.viewModel.updateWaterType(v: $0) }
                )) {
                    Text("Saltwater Inshore").tag(WaterType.saltwaterInshore)
                    Text("Saltwater Offshore").tag(WaterType.saltwaterOffshore)
                    Text("River / Stream").tag(WaterType.river)
                    Text("Freshwater Lake").tag(WaterType.lake)
                }
                TextField("Latitude", text: binding(\.latitudeText, holder.viewModel.updateLatitude))
                    .keyboardType(.numbersAndPunctuation)
                TextField("Longitude", text: binding(\.longitudeText, holder.viewModel.updateLongitude))
                    .keyboardType(.numbersAndPunctuation)
                TextField("Time Zone ID", text: binding(\.timeZoneId, holder.viewModel.updateTimeZone))
            }

            Section("Stations") {
                Button {
                    holder.viewModel.autoPairNearestStations()
                } label: {
                    HStack {
                        Label(
                            uiState.isAutoPairing ? "Pairing Nearest Stations..." : "Auto-pair Nearest Stations",
                            systemImage: "wand.and.stars"
                        )
                        Spacer()
                        if uiState.isAutoPairing {
                            ProgressView()
                        }
                    }
                }
                .disabled(uiState.isAutoPairing)

                if let msg = uiState.autoPairingMessage {
                    Text(msg)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }

                TextField("Tide ID (9447130 or CHS:07120)", text: binding(\.noaaTideStationId, holder.viewModel.updateNoaaTideStation))
                TextField("NOAA Current Station ID", text: binding(\.noaaCurrentStationId, holder.viewModel.updateNoaaCurrentStation))
                TextField("USGS River Site ID", text: binding(\.usgsSiteId, holder.viewModel.updateUsgsSite))
                TextField("Harmonic Key (east_cape, loreto, ...)", text: binding(\.harmonicStationKey, holder.viewModel.updateHarmonicKey))
            }

            Section("Go / No-Go Thresholds") {
                TextField("Max Wind (kt)", text: binding(\.maxWindKnotsText, holder.viewModel.updateMaxWind))
                    .keyboardType(.decimalPad)
                TextField("Max Wave (ft)", text: binding(\.maxWaveFeetText, holder.viewModel.updateMaxWave))
                    .keyboardType(.decimalPad)
                TextField("Max Current (kt)", text: binding(\.maxCurrentKnotsText, holder.viewModel.updateMaxCurrent))
                    .keyboardType(.decimalPad)
                Toggle("Warn Wind Against Tide", isOn: Binding(
                    get: { uiState.warnWindAgainstTide },
                    set: { holder.viewModel.updateWarnWindAgainstTide(v: $0) }
                ))
                TextField("Min River CFS", text: binding(\.minRiverCfsText, holder.viewModel.updateMinRiverCfs))
                    .keyboardType(.numberPad)
                TextField("Max River CFS", text: binding(\.maxRiverCfsText, holder.viewModel.updateMaxRiverCfs))
                    .keyboardType(.numberPad)
            }

            Section("Notes") {
                TextField("Notes", text: binding(\.notes, holder.viewModel.updateNotes), axis: .vertical)
            }
        }
        .navigationTitle(uiState.isEditing ? "Edit Spot" : "Add Spot")
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("Cancel") { dismiss() }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button("Save") {
                    holder.viewModel.save()
                }
                .disabled(uiState.isSaving)
            }
        }
        .task {
            if spotId == nil, let lat = initialLatitude, let lon = initialLongitude {
                holder.viewModel.applyDroppedPin(latitude: lat, longitude: lon)
            }
            for await state in holder.viewModel.uiState {
                uiState = state
                if state.savedSuccess {
                    dismiss()
                }
            }
        }
    }

    private func binding<Value>(_ keyPath: KeyPath<EditSpotUiState, Value>, _ setter: @escaping (Value) -> Void) -> Binding<Value> {
        Binding(
            get: { uiState[keyPath: keyPath] },
            set: { setter($0) }
        )
    }
}
