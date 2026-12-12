import SwiftUI
import MapKit
import Shared

struct SpotMapTilePreview: View {
    let latitude: Double
    let longitude: Double
    let rating: ConditionRating?

    private var pinColor: Color {
        switch rating {
        case .good: return .green
        case .fair: return .orange
        case .poor: return .red
        default: return .teal
        }
    }

    private var coordinate: CLLocationCoordinate2D {
        CLLocationCoordinate2D(latitude: latitude, longitude: longitude)
    }

    var body: some View {
        Map(
            initialPosition: .region(
                MKCoordinateRegion(
                    center: coordinate,
                    span: MKCoordinateSpan(latitudeDelta: 0.25, longitudeDelta: 0.25)
                )
            ),
            interactionModes: []
        ) {
            Annotation("", coordinate: coordinate) {
                Circle()
                    .fill(pinColor)
                    .frame(width: 12, height: 12)
                    .overlay(Circle().stroke(.white, lineWidth: 2))
            }
        }
        .allowsHitTesting(false)
    }
}

struct SpotMapView: View {
    let initialSpotId: String?

    @Environment(\.dismiss) private var dismiss
    @StateObject private var holder: ViewModelStoreHolder<SpotMapViewModel>
    @State private var uiState = SpotMapUiState(
        allSpots: [],
        visibleSpots: [],
        availableRegions: [],
        filterMode: .all,
        selectedRegion: nil,
        favoriteCount: 0,
        focusedSpotId: nil,
        focusedSpot: nil,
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
        cameraTarget: nil,
        droppedPin: nil
    )
    @State private var cameraPosition: MapCameraPosition = .region(
        MKCoordinateRegion(
            center: CLLocationCoordinate2D(latitude: 47.7, longitude: -122.4),
            span: MKCoordinateSpan(latitudeDelta: 1.5, longitudeDelta: 1.5)
        )
    )
    @State private var lastAppliedVersion: Int32 = -1
    @State private var currentZoom: Double = 8.0
    @State private var pinDraftTarget: DroppedPinSheetTarget? = nil
    @State private var longPressHandled = false
    @State private var lastTouchPoint: CGPoint? = nil

    private var clusteredItems: [MapPinItem] {
        MapClusterEngine.shared.cluster(
            spots: uiState.visibleSpots,
            zoom: currentZoom,
            clusterRadiusPx: MapClusterEngine.shared.DEFAULT_CLUSTER_RADIUS_PX,
            maxClusterZoom: MapClusterEngine.shared.DEFAULT_MAX_CLUSTER_ZOOM,
            tileSize: 256.0
        )
    }

    init(initialSpotId: String?) {
        self.initialSpotId = initialSpotId
        _holder = StateObject(wrappedValue: ViewModelStoreHolder {
            SharedViewModels.shared.spotMapHolder(spotId: initialSpotId)
        })
    }

    var body: some View {
        ZStack(alignment: .top) {
            MapReader { proxy in
                Map(position: $cameraPosition) {
                    ForEach(clusteredItems, id: \.clusterKey) { pinItem in
                        switch onEnum(of: pinItem) {
                        case .cluster(let cluster):
                            let clusterColor = colorFor(cluster.bestRating)
                            Annotation("\(cluster.count) spots", coordinate: CLLocationCoordinate2D(latitude: cluster.latitude, longitude: cluster.longitude)) {
                                Button {
                                    let target = MapClusterEngine.shared.zoomTargetForCluster(
                                        cluster: cluster,
                                        currentZoom: currentZoom,
                                        maxZoom: 15.0
                                    )
                                    currentZoom = target.targetZoom
                                    withAnimation {
                                        cameraPosition = .region(
                                            MKCoordinateRegion(
                                                center: CLLocationCoordinate2D(
                                                    latitude: target.centerLatitude,
                                                    longitude: target.centerLongitude
                                                ),
                                                span: MKCoordinateSpan(
                                                    latitudeDelta: target.latSpanDegrees,
                                                    longitudeDelta: target.lonSpanDegrees
                                                )
                                            )
                                        )
                                    }
                                } label: {
                                    ZStack {
                                        Circle()
                                            .fill(clusterColor.opacity(0.24))
                                            .frame(width: 42, height: 42)
                                        Circle()
                                            .fill(clusterColor)
                                            .frame(width: 32, height: 32)
                                            .overlay(
                                                Circle().stroke(cluster.hasFavorite ? Color.yellow : Color.white, lineWidth: 2.5)
                                            )
                                        Text("\(cluster.count)")
                                            .font(.caption.bold())
                                            .foregroundStyle(.white)
                                    }
                                    .shadow(radius: 2)
                                }
                                .buttonStyle(.plain)
                            }

                        case .single(let single):
                            let spot = single.item.spot
                            let isFocused = spot.id == uiState.focusedSpotId
                            let pinColor = colorFor(single.item.snapshot?.assessment.rating)
                            Annotation(spot.name, coordinate: CLLocationCoordinate2D(latitude: spot.latitude, longitude: spot.longitude)) {
                                Button {
                                    holder.viewModel.selectSpot(spotId: spot.id)
                                } label: {
                                    Circle()
                                        .fill(pinColor)
                                        .frame(width: isFocused ? 22 : 15, height: isFocused ? 22 : 15)
                                        .overlay(
                                            Circle().stroke(spot.isFavorite ? Color.yellow : Color.white, lineWidth: isFocused ? 3 : 2)
                                        )
                                        .shadow(radius: isFocused ? 4 : 1)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }

                    if let pin = uiState.droppedPin {
                        Annotation("New Pin", coordinate: CLLocationCoordinate2D(latitude: pin.latitude, longitude: pin.longitude)) {
                            ZStack {
                                Circle()
                                    .fill(Color.indigo.opacity(0.28))
                                    .frame(width: 34, height: 34)
                                Circle()
                                    .fill(Color.indigo)
                                    .frame(width: 20, height: 20)
                                    .overlay(Circle().stroke(Color.white, lineWidth: 2.5))
                                Circle()
                                    .fill(Color.white)
                                    .frame(width: 6, height: 6)
                            }
                        }
                    }
                }
                .ignoresSafeArea(edges: .bottom)
                .onMapCameraChange(frequency: .onEnd) { context in
                    let lonDelta = max(context.region.span.longitudeDelta, 0.0005)
                    let estimatedZoom = max(3.0, min(16.0, log2(360.0 / lonDelta)))
                    if abs(estimatedZoom - currentZoom) >= 0.25 {
                        currentZoom = estimatedZoom
                    }
                }
                .simultaneousGesture(
                    DragGesture(minimumDistance: 0, coordinateSpace: .local)
                        .onChanged { value in
                            lastTouchPoint = value.startLocation
                        }
                )
                .simultaneousGesture(
                    LongPressGesture(minimumDuration: 0.45)
                        .sequenced(before: DragGesture(minimumDistance: 0, coordinateSpace: .local))
                        .onChanged { value in
                            if case .second(true, let drag) = value,
                               !longPressHandled,
                               let point = drag?.startLocation ?? lastTouchPoint,
                               let coord = proxy.convert(point, from: .local) {
                                longPressHandled = true
                                holder.viewModel.dropPin(latitude: coord.latitude, longitude: coord.longitude)
                            }
                        }
                        .onEnded { _ in
                            longPressHandled = false
                        }
                )
            }

            VStack(spacing: 8) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        MapChip(
                            title: "All (\(uiState.allSpots.count))",
                            selected: uiState.filterMode == .all
                        ) {
                            holder.viewModel.selectAll()
                        }
                        MapChip(
                            title: "★ Favorites (\(uiState.favoriteCount))",
                            selected: uiState.filterMode == .favorites
                        ) {
                            holder.viewModel.selectFavorites()
                        }
                        ForEach(uiState.availableRegions, id: \.self) { region in
                            MapChip(
                                title: region,
                                selected: uiState.filterMode == .region && uiState.selectedRegion == region
                            ) {
                                holder.viewModel.selectRegion(region: region)
                            }
                        }
                    }
                    .padding(.horizontal)
                }
                .padding(.top, 8)

                Text("Long-press map to drop a custom spot pin")
                    .font(.caption2.weight(.medium))
                    .foregroundStyle(.secondary)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(.ultraThinMaterial)
                    .clipShape(Capsule())

                Spacer()

                if let pin = uiState.droppedPin {
                    DroppedPinMapCard(
                        pin: pin,
                        onDismiss: {
                            holder.viewModel.clearDroppedPin()
                        },
                        onCreateSpot: {
                            holder.viewModel.clearDroppedPin()
                            pinDraftTarget = DroppedPinSheetTarget(
                                latitude: pin.latitude,
                                longitude: pin.longitude
                            )
                        }
                    )
                    .padding(.horizontal)
                    .padding(.bottom, 12)
                } else if let focused = uiState.focusedSpot {
                    FocusedSpotMapCard(
                        item: focused,
                        preferences: uiState.preferences,
                        onToggleFavorite: {
                            holder.viewModel.toggleFavorite(spotId: focused.spot.id)
                        }
                    )
                    .padding(.horizontal)
                    .padding(.bottom, 12)
                }
            }
        }
        .sheet(item: $pinDraftTarget) { target in
            NavigationStack {
                EditSpotView(
                    spotId: nil,
                    initialLatitude: target.latitude,
                    initialLongitude: target.longitude
                )
            }
        }
        .navigationTitle("Fishing Locations Map")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("Done") { dismiss() }
            }
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    holder.viewModel.recenterOnFocused()
                } label: {
                    Image(systemName: "location.fill")
                }
            }
        }
        .task {
            for await state in holder.viewModel.uiState {
                uiState = state
                if let target = state.cameraTarget, target.version != lastAppliedVersion {
                    lastAppliedVersion = target.version
                    currentZoom = target.zoom
                    let delta = max(0.08, 360.0 / pow(2.0, target.zoom))
                    withAnimation {
                        cameraPosition = .region(
                            MKCoordinateRegion(
                                center: CLLocationCoordinate2D(latitude: target.latitude, longitude: target.longitude),
                                span: MKCoordinateSpan(latitudeDelta: delta, longitudeDelta: delta)
                            )
                        )
                    }
                }
            }
        }
    }

    private func colorFor(_ rating: ConditionRating?) -> Color {
        switch rating {
        case .good: return .green
        case .fair: return .orange
        case .poor: return .red
        default: return .teal
        }
    }
}

private struct MapChip: View {
    let title: String
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(.medium))
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(selected ? Color.teal : Color(.systemBackground).opacity(0.92))
                .foregroundStyle(selected ? .white : .primary)
                .clipShape(Capsule())
                .shadow(radius: 2)
        }
    }
}

private struct FocusedSpotMapCard: View {
    let item: SpotWithConditions
    let preferences: UserPreferences
    let onToggleFavorite: () -> Void

    var body: some View {
        let spot = item.spot
        let snapshot = item.snapshot
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        let currentWeather = snapshot?.weather.min { abs($0.epochMs - nowMs) < abs($1.epochMs - nowMs) }

        VStack(alignment: .leading, spacing: 8) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(spot.name)
                        .font(.headline)
                        .lineLimit(1)
                    Text("\(spot.region) • \(spot.waterType.displayName)")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                if let rating = snapshot?.assessment.rating {
                    RatingPill(rating: rating)
                }
                Button(action: onToggleFavorite) {
                    Image(systemName: spot.isFavorite ? "star.fill" : "star")
                        .foregroundStyle(spot.isFavorite ? .yellow : .secondary)
                }
                .buttonStyle(.plain)
            }

            HStack {
                if let w = currentWeather {
                    Label(
                        "\(UnitFormatter.shared.formatWind(knots: w.windKnots, unit: preferences.windUnit)) \(UnitFormatter.shared.compassCardinal(deg: w.windDirectionDeg))",
                        systemImage: "wind"
                    )
                    .font(.subheadline.weight(.semibold))
                }
                Spacer()
                NavigationLink("View Forecast") {
                    SpotDetailView(spotId: spot.id)
                }
                .buttonStyle(.borderedProminent)
            }
        }
        .padding()
        .background(.ultraThickMaterial)
        .clipShape(RoundedRectangle(cornerRadius: 18))
        .shadow(radius: 6)
    }
}

private struct DroppedPinSheetTarget: Identifiable {
    let id = UUID()
    let latitude: Double
    let longitude: Double
}

private struct DroppedPinMapCard: View {
    let pin: DroppedPin
    let onDismiss: () -> Void
    let onCreateSpot: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Image(systemName: "mappin.and.ellipse")
                    .foregroundStyle(.indigo)
                VStack(alignment: .leading, spacing: 2) {
                    Text("New Custom Spot Pin")
                        .font(.headline)
                    Text(String(format: "%.5f, %.5f", pin.latitude, pin.longitude))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Button(action: onDismiss) {
                    Image(systemName: "xmark.circle.fill")
                        .foregroundStyle(.secondary)
                }
                .buttonStyle(.plain)
            }

            Text("Coordinates will auto-pair with the nearest NOAA tide/current or USGS river station.")
                .font(.caption)
                .foregroundStyle(.secondary)

            HStack {
                Button("Dismiss", action: onDismiss)
                    .buttonStyle(.bordered)
                Spacer()
                Button("Create Spot Here", action: onCreateSpot)
                    .buttonStyle(.borderedProminent)
            }
        }
        .padding()
        .background(.ultraThickMaterial)
        .clipShape(RoundedRectangle(cornerRadius: 18))
        .shadow(radius: 6)
    }
}

private extension MapPinItem {
    var clusterKey: String {
        switch onEnum(of: self) {
        case .single(let single):
            return "s:\(single.item.spot.id)"
        case .cluster(let cluster):
            return cluster.id
        }
    }
}
