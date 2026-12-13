import SwiftUI
import WidgetKit
import Shared

struct SpotListView: View {
    @Binding var selectedSpotId: String?
    let isRegularWidth: Bool
    let debugScreenshotRoute: String?

    init(
        selectedSpotId: Binding<String?> = .constant(nil),
        isRegularWidth: Bool = false,
        debugScreenshotRoute: String? = nil
    ) {
        self._selectedSpotId = selectedSpotId
        self.isRegularWidth = isRegularWidth
        self.debugScreenshotRoute = debugScreenshotRoute
    }

    @StateObject private var holder = ViewModelStoreHolder {
        SharedViewModels.shared.spotListHolder()
    }
    @State private var uiState = SpotListUiState(
        allSpots: [],
        filteredSpots: [],
        availableRegions: [],
        filterMode: .favorites,
        selectedRegion: nil,
        searchQuery: "",
        favoriteCount: 0,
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
        isLoading: true,
        isRefreshing: false,
        errorBanner: nil
    )
    @State private var showAddSpot = false
    @State private var showDiscover = false
    @State private var showSettings = false
    @State private var mapSheetTarget: MapSheetTarget? = nil

    var body: some View {
        VStack(spacing: 0) {
            if let banner = uiState.errorBanner {
                HStack {
                    Text(banner)
                        .font(.caption)
                        .foregroundStyle(.orange)
                    Spacer()
                    Button("Dismiss") {
                        holder.viewModel.dismissError()
                    }
                    .font(.caption.bold())
                }
                .padding(.horizontal)
                .padding(.vertical, 8)
                .background(Color.orange.opacity(0.12))
            }

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    RegionChip(
                        title: "★ Favorites (\(uiState.favoriteCount))",
                        selected: uiState.filterMode == .favorites
                    ) {
                        holder.viewModel.selectFavorites()
                    }
                    RegionChip(
                        title: "All (\(uiState.allSpots.count))",
                        selected: uiState.filterMode == .all
                    ) {
                        holder.viewModel.selectAll()
                    }
                    ForEach(uiState.availableRegions, id: \.self) { region in
                        RegionChip(
                            title: region,
                            selected: uiState.filterMode == .region && uiState.selectedRegion == region
                        ) {
                            holder.viewModel.selectRegion(region: region)
                        }
                    }
                }
                .padding(.horizontal)
                .padding(.vertical, 8)
            }

            if uiState.filteredSpots.isEmpty && !uiState.isLoading {
                ContentUnavailableView(
                    uiState.filterMode == .favorites ? "No Favorite Spots" : "No Matching Spots",
                    systemImage: "star",
                    description: Text(
                        uiState.filterMode == .favorites
                        ? "Switch to Puget Sound or All and tap the star on your go-to spots."
                        : "Try clearing your search filter."
                    )
                )
            } else {
                List(selection: $selectedSpotId) {
                    ForEach(uiState.filteredSpots, id: \.spot.id) { item in
                        NavigationLink(value: item.spot.id) {
                            SpotSummaryRow(
                                item: item,
                                preferences: uiState.preferences,
                                onOpenMap: {
                                    mapSheetTarget = MapSheetTarget(spotId: item.spot.id)
                                },
                                onToggleFavorite: {
                                    holder.viewModel.toggleFavorite(spotId: item.spot.id)
                                }
                            )
                        }
                    }
                    .onDelete { offsets in
                        for index in offsets {
                            let spotId = uiState.filteredSpots[index].spot.id
                            if selectedSpotId == spotId {
                                selectedSpotId = nil
                            }
                            holder.viewModel.deleteSpot(spotId: spotId)
                        }
                    }
                }
                .listStyle(.insetGrouped)
                .refreshable {
                    holder.viewModel.refreshVisible(force: true)
                    await syncWidgetSnapshot()
                }
            }
        }
        .searchable(
            text: Binding(
                get: { uiState.searchQuery },
                set: { holder.viewModel.updateSearchQuery(query: $0) }
            ),
            prompt: "Search spots or waters"
        )
        .navigationTitle("Fishing Conditions")
        .toolbar {
            ToolbarItem(placement: .topBarLeading) {
                Button {
                    showSettings = true
                } label: {
                    Image(systemName: "gearshape")
                }
            }
            ToolbarItemGroup(placement: .topBarTrailing) {
                Button {
                    mapSheetTarget = MapSheetTarget(spotId: nil)
                } label: {
                    Image(systemName: "map")
                }
                Button {
                    showDiscover = true
                } label: {
                    Image(systemName: "antenna.radiowaves.left.and.right")
                }
                Button {
                    holder.viewModel.refreshVisible(force: true)
                } label: {
                    Image(systemName: "arrow.clockwise")
                }
                Button {
                    showAddSpot = true
                } label: {
                    Image(systemName: "plus")
                }
            }
        }
        .sheet(item: $mapSheetTarget) { target in
            NavigationStack {
                SpotMapView(initialSpotId: target.spotId)
            }
        }
        .sheet(isPresented: $showDiscover) {
            NavigationStack {
                StationDiscoveryView()
            }
        }
        .sheet(isPresented: $showAddSpot) {
            NavigationStack {
                EditSpotView(spotId: nil)
            }
        }
        .sheet(isPresented: $showSettings) {
            NavigationStack {
                SettingsView()
            }
        }
        .task {
            #if DEBUG
            if debugScreenshotRoute == "map" && mapSheetTarget == nil {
                mapSheetTarget = MapSheetTarget(spotId: "puget-point-defiance")
            } else if debugScreenshotRoute == "discover" && !showDiscover {
                showDiscover = true
            }
            #endif
            for await state in holder.viewModel.uiState {
                uiState = state
                if isRegularWidth, selectedSpotId == nil, let firstId = state.filteredSpots.first?.spot.id {
                    selectedSpotId = firstId
                }
                if !state.isLoading && !state.isRefreshing {
                    await syncWidgetSnapshot()
                }
            }
        }
    }

    private func syncWidgetSnapshot() async {
        guard let rawJson = try? await SharedViewModels.shared.getFavoritesWidgetJson(maxItems: 3) else {
            return
        }
        let defaults = UserDefaults(suiteName: "group.org.fishingconditions.ios") ?? UserDefaults.standard
        defaults.set(rawJson, forKey: "favorites_widget_snapshot_json")
        WidgetCenter.shared.reloadAllTimelines()
    }
}

private struct RegionChip: View {
    let title: String
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(.medium))
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(selected ? Color.teal : Color(.secondarySystemBackground))
                .foregroundStyle(selected ? .white : .primary)
                .clipShape(Capsule())
        }
    }
}

private struct MapSheetTarget: Identifiable {
    let id = UUID().uuidString
    let spotId: String?
}

private struct SpotSummaryRow: View {
    let item: SpotWithConditions
    let preferences: UserPreferences
    let onOpenMap: () -> Void
    let onToggleFavorite: () -> Void

    var body: some View {
        let spot = item.spot
        let snapshot = item.snapshot
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        let currentWeather = snapshot?.weather.min { abs($0.epochMs - nowMs) < abs($1.epochMs - nowMs) }

        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .center, spacing: 10) {
                Button(action: onOpenMap) {
                    SpotMapTilePreview(
                        latitude: spot.latitude,
                        longitude: spot.longitude,
                        rating: snapshot?.assessment.rating
                    )
                    .frame(width: 72, height: 72)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                }
                .buttonStyle(.plain)

                VStack(alignment: .leading, spacing: 4) {
                    HStack(alignment: .top) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(spot.name)
                                .font(.headline)
                                .lineLimit(1)
                            Text("\(spot.region) • \(spot.waterType.displayName)")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                                .lineLimit(1)
                        }
                        Spacer()
                        Button(action: onToggleFavorite) {
                            Image(systemName: spot.isFavorite ? "star.fill" : "star")
                                .foregroundStyle(spot.isFavorite ? .yellow : .secondary)
                        }
                        .buttonStyle(.plain)
                    }
                    if let assessment = snapshot?.assessment {
                        RatingPill(rating: assessment.rating)
                    }
                }
            }

            if let snapshot {
                HStack {
                    if let w = currentWeather {
                        Label(
                            "\(UnitFormatter.shared.formatWind(knots: w.windKnots, unit: preferences.windUnit)) \(UnitFormatter.shared.compassCardinal(deg: w.windDirectionDeg))",
                            systemImage: "wind"
                        )
                        .font(.subheadline.weight(.semibold))
                    }
                    Spacer()
                    if spot.waterType == .river, let cfs = snapshot.river?.latest?.dischargeCfs {
                        Text("\(UnitFormatter.shared.formatCfs(cfs: cfs.doubleValue)) \(snapshot.river?.trend.symbol ?? "")")
                            .font(.subheadline.weight(.semibold))
                    } else if let next = snapshot.assessment.nextTideExtreme {
                        let hl = next.isHigh ? "H" : "L"
                        Text("\(hl) \(UnitFormatter.shared.formatHeight(feet: next.heightFt, unit: preferences.heightUnit, decimals: 1)) @ \(UnitFormatter.shared.formatLocalTime(epochMs: next.epochMs, timeZoneId: spot.timeZoneId))")
                            .font(.subheadline.weight(.semibold))
                    }
                }

                if let wat = snapshot.assessment.windAgainstTideWarning {
                    Label(wat.message, systemImage: "exclamationmark.triangle.fill")
                        .font(.caption)
                        .foregroundStyle(.red)
                }

                HStack {
                    Text("Pressure \(snapshot.assessment.pressureTrend.label) \(snapshot.assessment.pressureTrend.symbol)")
                    Spacer()
                    Text(UnitFormatter.shared.formatRelativeAge(fetchedAtEpochMs: snapshot.fetchedAtEpochMs, nowEpochMs: nowMs))
                }
                .font(.caption2)
                .foregroundStyle(.secondary)
            } else {
                Text("Tap to load forecast or pull to refresh")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(.vertical, 4)
    }
}

struct RatingPill: View {
    let rating: ConditionRating

    private var color: Color {
        switch rating {
        case .good: return .green
        case .fair: return .orange
        case .poor: return .red
        }
    }

    var body: some View {
        Text(rating.label.uppercased())
            .font(.caption2.bold())
            .lineLimit(1)
            .fixedSize(horizontal: true, vertical: false)
            .padding(.horizontal, 10)
            .padding(.vertical, 4)
            .background(color.opacity(0.16))
            .foregroundStyle(color)
            .clipShape(Capsule())
    }
}
