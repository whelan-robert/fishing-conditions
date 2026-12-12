import SwiftUI
import UniformTypeIdentifiers
import Shared

struct BackupJsonDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.json] }

    var text: String

    init(text: String = "{}") {
        self.text = text
    }

    init(configuration: ReadConfiguration) throws {
        guard let data = configuration.file.regularFileContents,
              let decoded = String(data: data, encoding: .utf8) else {
            throw CocoaError(.fileReadCorruptFile)
        }
        self.text = decoded
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: Data(text.utf8))
    }
}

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
            pressureUnit: .inhg,
            alertsEnabled: false,
            alertGoWindows: true,
            alertNwsAdvisories: true,
            alertRiverBlowout: true,
            alertCheckIntervalHours: 6
        ),
        isBackupBusy: false,
        backupStatusMessage: nil,
        backupErrorMessage: nil,
        isCheckingAlerts: false,
        alertStatusMessage: nil
    )

    @State private var exportDocument: BackupJsonDocument?
    @State private var exportFilename = "fishing-conditions-backup.json"
    @State private var isExporting = false
    @State private var isImporting = false
    @State private var pendingImportRaw: String?
    @State private var pendingImportBundle: AppBackupBundle?
    @State private var showImportModeDialog = false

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

            Section("Local Condition Alerts") {
                Text("Evaluate Favorites on-device for GO daylight windows, NWS advisories, and river blowouts.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)

                Toggle("Enable Favorite Condition Alerts", isOn: Binding(
                    get: { uiState.preferences.alertsEnabled },
                    set: { wantEnabled in
                        if wantEnabled {
                            Task {
                                let granted = await LocalAlertManager.shared.requestPermission()
                                if granted {
                                    holder.viewModel.setAlertsEnabled(enabled: true)
                                    let updated = uiState.preferences.doCopy(
                                        windUnit: uiState.preferences.windUnit,
                                        tempUnit: uiState.preferences.tempUnit,
                                        heightUnit: uiState.preferences.heightUnit,
                                        pressureUnit: uiState.preferences.pressureUnit,
                                        alertsEnabled: true,
                                        alertGoWindows: uiState.preferences.alertGoWindows,
                                        alertNwsAdvisories: uiState.preferences.alertNwsAdvisories,
                                        alertRiverBlowout: uiState.preferences.alertRiverBlowout,
                                        alertCheckIntervalHours: uiState.preferences.alertCheckIntervalHours
                                    )
                                    LocalAlertManager.shared.syncSchedule(preferences: updated)
                                } else {
                                    holder.viewModel.reportAlertStatus(message: "Notification permission denied — enable it in iOS Settings.")
                                }
                            }
                        } else {
                            holder.viewModel.setAlertsEnabled(enabled: false)
                            let updated = uiState.preferences.doCopy(
                                windUnit: uiState.preferences.windUnit,
                                tempUnit: uiState.preferences.tempUnit,
                                heightUnit: uiState.preferences.heightUnit,
                                pressureUnit: uiState.preferences.pressureUnit,
                                alertsEnabled: false,
                                alertGoWindows: uiState.preferences.alertGoWindows,
                                alertNwsAdvisories: uiState.preferences.alertNwsAdvisories,
                                alertRiverBlowout: uiState.preferences.alertRiverBlowout,
                                alertCheckIntervalHours: uiState.preferences.alertCheckIntervalHours
                            )
                            LocalAlertManager.shared.syncSchedule(preferences: updated)
                        }
                    }
                ))

                if uiState.preferences.alertsEnabled {
                    Toggle("New GO Daylight Windows", isOn: Binding(
                        get: { uiState.preferences.alertGoWindows },
                        set: { holder.viewModel.setAlertGoWindows(enabled: $0) }
                    ))
                    Toggle("NWS Weather & Marine Advisories", isOn: Binding(
                        get: { uiState.preferences.alertNwsAdvisories },
                        set: { holder.viewModel.setAlertNwsAdvisories(enabled: $0) }
                    ))
                    Toggle("River Blowout / Rapid Rise", isOn: Binding(
                        get: { uiState.preferences.alertRiverBlowout },
                        set: { holder.viewModel.setAlertRiverBlowout(enabled: $0) }
                    ))

                    Picker("Background Check Cadence", selection: Binding(
                        get: { Int(uiState.preferences.alertCheckIntervalHours) },
                        set: { hours in
                            holder.viewModel.setAlertCheckIntervalHours(hours: Int32(hours))
                            let updated = uiState.preferences.doCopy(
                                windUnit: uiState.preferences.windUnit,
                                tempUnit: uiState.preferences.tempUnit,
                                heightUnit: uiState.preferences.heightUnit,
                                pressureUnit: uiState.preferences.pressureUnit,
                                alertsEnabled: uiState.preferences.alertsEnabled,
                                alertGoWindows: uiState.preferences.alertGoWindows,
                                alertNwsAdvisories: uiState.preferences.alertNwsAdvisories,
                                alertRiverBlowout: uiState.preferences.alertRiverBlowout,
                                alertCheckIntervalHours: Int32(hours)
                            )
                            LocalAlertManager.shared.syncSchedule(preferences: updated)
                        }
                    )) {
                        Text("Every 3h").tag(3)
                        Text("Every 6h").tag(6)
                        Text("Every 12h").tag(12)
                    }

                    Button {
                        Task {
                            do {
                                let alerts = try await holder.viewModel.checkAlertsNow()
                                LocalAlertManager.shared.postLocalAlerts(alerts)
                            } catch {
                                holder.viewModel.reportAlertStatus(message: error.localizedDescription)
                            }
                        }
                    } label: {
                        HStack {
                            Label(
                                uiState.isCheckingAlerts ? "Checking Favorites..." : "Check Favorites Now",
                                systemImage: "bell.badge"
                            )
                            Spacer()
                            if uiState.isCheckingAlerts {
                                ProgressView()
                            }
                        }
                    }
                    .disabled(uiState.isCheckingAlerts)
                }

                if let alertMsg = uiState.alertStatusMessage {
                    Text(alertMsg)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            }

            Section("Backup & Transfer") {
                Text("Export spots, Favorites, rules, and units to JSON to back up or move across Android, iPhone, and Desktop.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)

                if let status = uiState.backupStatusMessage {
                    Text(status)
                        .font(.footnote)
                        .foregroundStyle(.green)
                }
                if let error = uiState.backupErrorMessage {
                    Text(error)
                        .font(.footnote)
                        .foregroundStyle(.red)
                }

                Button {
                    Task {
                        do {
                            let exported = try await holder.viewModel.exportBackup()
                            exportFilename = exported.suggestedFileName
                            exportDocument = BackupJsonDocument(text: exported.jsonContent)
                            isExporting = true
                        } catch {
                            holder.viewModel.reportBackupError(message: error.localizedDescription)
                        }
                    }
                } label: {
                    Label("Export (.json)", systemImage: "square.and.arrow.up")
                }
                .disabled(uiState.isBackupBusy)

                Button {
                    isImporting = true
                } label: {
                    Label("Import (.json)", systemImage: "square.and.arrow.down")
                }
                .disabled(uiState.isBackupBusy)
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
        .fileExporter(
            isPresented: $isExporting,
            document: exportDocument,
            contentType: .json,
            defaultFilename: exportFilename
        ) { result in
            switch result {
            case .success(let url):
                holder.viewModel.reportExportSuccess(detail: "Exported backup to \(url.lastPathComponent).")
            case .failure(let error):
                holder.viewModel.reportBackupError(message: error.localizedDescription)
            }
            exportDocument = nil
        }
        .fileImporter(
            isPresented: $isImporting,
            allowedContentTypes: [.json]
        ) { result in
            switch result {
            case .success(let url):
                let accessed = url.startAccessingSecurityScopedResource()
                defer {
                    if accessed { url.stopAccessingSecurityScopedResource() }
                }
                do {
                    let raw = try String(contentsOf: url, encoding: .utf8)
                    let preview = holder.viewModel.previewBackupJson(rawJson: raw)
                    switch onEnum(of: preview) {
                    case .valid(let valid):
                        pendingImportRaw = raw
                        pendingImportBundle = valid.bundle
                        showImportModeDialog = true
                    case .invalid(let invalid):
                        holder.viewModel.reportBackupError(message: invalid.message)
                    }
                } catch {
                    holder.viewModel.reportBackupError(message: "Unable to read backup file: \(error.localizedDescription)")
                }
            case .failure(let error):
                holder.viewModel.reportBackupError(message: error.localizedDescription)
            }
        }
        .confirmationDialog(
            "Import Backup",
            isPresented: $showImportModeDialog,
            titleVisibility: .visible
        ) {
            Button("Merge (Recommended)") {
                if let raw = pendingImportRaw {
                    holder.viewModel.importBackupJson(rawJson: raw, mode: .merge)
                }
                pendingImportRaw = nil
                pendingImportBundle = nil
            }
            Button("Replace All Spots", role: .destructive) {
                if let raw = pendingImportRaw {
                    holder.viewModel.importBackupJson(rawJson: raw, mode: .replaceAll)
                }
                pendingImportRaw = nil
                pendingImportBundle = nil
            }
            Button("Cancel", role: .cancel) {
                pendingImportRaw = nil
                pendingImportBundle = nil
            }
        } message: {
            if let bundle = pendingImportBundle {
                let favs = bundle.spots.filter { $0.isFavorite }.count
                Text("Found \(bundle.spots.count) fishing spot(s) (\(favs) favorite(s)) and unit preferences.")
            }
        }
        .task {
            for await state in holder.viewModel.uiState {
                uiState = state
            }
        }
    }
}
