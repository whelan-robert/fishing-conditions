import SwiftUI
import MapKit
import Shared

struct SpotMapTilePreview: View {
    let latitude: Double
    let longitude: Double
    let rating: ConditionRating?

    private var pinUIColor: UIColor {
        switch rating {
        case .good: return .systemGreen
        case .fair: return .systemOrange
        case .poor: return .systemRed
        default: return .systemTeal
        }
    }

    var body: some View {
        SeamarkMKMapView(
            spotLatitude: latitude,
            spotLongitude: longitude,
            spotUIColor: pinUIColor,
            buoyLatitude: nil,
            buoyLongitude: nil,
            buoyTitle: nil
        )
        .allowsHitTesting(false)
    }
}

struct BuoyRelativeMapView: View {
    let spotLatitude: Double
    let spotLongitude: Double
    let spotRating: ConditionRating?
    let buoy: BuoyObservation
    let heightUnit: HeightUnit

    private var resolvedBuoyCoords: (Double, Double)? {
        let fallback = NoaaNdbcClient.companion.findStationById(stationId: buoy.stationId)
        let lat = buoy.latitude?.doubleValue ?? fallback?.latitude
        let lon = buoy.longitude?.doubleValue ?? fallback?.longitude
        guard let lat, let lon else { return nil }
        return (lat, lon)
    }

    private var spotUIColor: UIColor {
        switch spotRating {
        case .good: return .systemGreen
        case .fair: return .systemOrange
        case .poor: return .systemRed
        default: return .systemTeal
        }
    }

    private var spotSwiftColor: Color {
        switch spotRating {
        case .good: return .green
        case .fair: return .orange
        case .poor: return .red
        default: return .teal
        }
    }

    private var distanceLabel: String {
        if heightUnit == .feet {
            let miles = buoy.distanceKm * 0.621371
            if miles >= 10.0 {
                return "\(Int(miles.rounded())) mi"
            }
            return "\(UnitFormatter.shared.formatDecimal(value: miles, decimals: 1)) mi"
        } else {
            return "\(Int(buoy.distanceKm.rounded())) km"
        }
    }

    var body: some View {
        if let (buoyLat, buoyLon) = resolvedBuoyCoords {
            let bearing = SlippyTileMath.shared.initialBearingDeg(
                latA: spotLatitude,
                lonA: spotLongitude,
                latB: buoyLat,
                lonB: buoyLon
            )
            let cardinal = UnitFormatter.shared.compassCardinal(deg: bearing)

            ZStack {
                SeamarkMKMapView(
                    spotLatitude: spotLatitude,
                    spotLongitude: spotLongitude,
                    spotUIColor: spotUIColor,
                    buoyLatitude: buoyLat,
                    buoyLongitude: buoyLon,
                    buoyTitle: "NDBC \(buoy.stationId)"
                )
                .allowsHitTesting(false)

                VStack {
                    HStack {
                        Text("Spot → Buoy \(buoy.stationId) • \(distanceLabel) \(cardinal) (\(bearing)°)")
                            .font(.caption2.weight(.semibold))
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(.ultraThickMaterial)
                            .clipShape(Capsule())
                        Spacer()
                    }
                    Spacer()
                    HStack {
                        HStack(spacing: 8) {
                            HStack(spacing: 4) {
                                Circle().fill(spotSwiftColor).frame(width: 7, height: 7)
                                Text("Spot").font(.caption2.weight(.medium))
                            }
                            HStack(spacing: 4) {
                                Circle().fill(Color.orange).frame(width: 7, height: 7)
                                Text("NDBC Buoy").font(.caption2.weight(.medium))
                            }
                        }
                        .padding(.horizontal, 8)
                        .padding(.vertical, 4)
                        .background(.ultraThickMaterial)
                        .clipShape(RoundedRectangle(cornerRadius: 8))

                        Spacer()

                        Text("MapKit + OpenSeaMap")
                            .font(.caption2)
                            .foregroundStyle(.white)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(Color.black.opacity(0.55))
                            .clipShape(RoundedRectangle(cornerRadius: 6))
                    }
                }
                .padding(8)
            }
            .frame(height: 168)
            .clipShape(RoundedRectangle(cornerRadius: 12))
        }
    }
}

private final class HarborPinAnnotation: NSObject, MKAnnotation {
    let coordinate: CLLocationCoordinate2D
    let title: String?
    let pinColor: UIColor
    let isBuoy: Bool

    init(coordinate: CLLocationCoordinate2D, title: String?, pinColor: UIColor, isBuoy: Bool) {
        self.coordinate = coordinate
        self.title = title
        self.pinColor = pinColor
        self.isBuoy = isBuoy
    }
}

private struct SeamarkMKMapView: UIViewRepresentable {
    let spotLatitude: Double
    let spotLongitude: Double
    let spotUIColor: UIColor
    let buoyLatitude: Double?
    let buoyLongitude: Double?
    let buoyTitle: String?

    func makeCoordinator() -> Coordinator {
        Coordinator()
    }

    func makeUIView(context: Context) -> MKMapView {
        let mapView = MKMapView()
        mapView.delegate = context.coordinator
        mapView.isScrollEnabled = false
        mapView.isZoomEnabled = false
        mapView.isRotateEnabled = false
        mapView.isPitchEnabled = false
        mapView.showsCompass = false

        let seamarkOverlay = MKTileOverlay(urlTemplate: "https://tiles.openseamap.org/seamark/{z}/{x}/{y}.png")
        seamarkOverlay.canReplaceMapContent = false
        mapView.addOverlay(seamarkOverlay, level: .aboveLabels)
        return mapView
    }

    func updateUIView(_ mapView: MKMapView, context: Context) {
        mapView.removeAnnotations(mapView.annotations)
        let polylines = mapView.overlays.filter { $0 is MKPolyline }
        mapView.removeOverlays(polylines)

        let spotCoord = CLLocationCoordinate2D(latitude: spotLatitude, longitude: spotLongitude)
        mapView.addAnnotation(
            HarborPinAnnotation(
                coordinate: spotCoord,
                title: "Spot",
                pinColor: spotUIColor,
                isBuoy: false
            )
        )

        if let bLat = buoyLatitude, let bLon = buoyLongitude {
            let buoyCoord = CLLocationCoordinate2D(latitude: bLat, longitude: bLon)
            mapView.addAnnotation(
                HarborPinAnnotation(
                    coordinate: buoyCoord,
                    title: buoyTitle ?? "Buoy",
                    pinColor: .systemOrange,
                    isBuoy: true
                )
            )
            let line = MKPolyline(coordinates: [spotCoord, buoyCoord], count: 2)
            mapView.addOverlay(line, level: .aboveLabels)

            let midLat = (spotLatitude + bLat) / 2.0
            let midLon = (spotLongitude + bLon) / 2.0
            let latDelta = max(abs(spotLatitude - bLat) * 1.65, 0.14)
            let lonDelta = max(abs(spotLongitude - bLon) * 1.65, 0.18)
            mapView.setRegion(
                MKCoordinateRegion(
                    center: CLLocationCoordinate2D(latitude: midLat, longitude: midLon),
                    span: MKCoordinateSpan(latitudeDelta: latDelta, longitudeDelta: lonDelta)
                ),
                animated: false
            )
        } else {
            mapView.setRegion(
                MKCoordinateRegion(
                    center: spotCoord,
                    span: MKCoordinateSpan(latitudeDelta: 0.25, longitudeDelta: 0.25)
                ),
                animated: false
            )
        }
    }

    final class Coordinator: NSObject, MKMapViewDelegate {
        func mapView(_ mapView: MKMapView, rendererFor overlay: MKOverlay) -> MKOverlayRenderer {
            if let tileOverlay = overlay as? MKTileOverlay {
                return MKTileOverlayRenderer(tileOverlay: tileOverlay)
            }
            if let polyline = overlay as? MKPolyline {
                let renderer = MKPolylineRenderer(polyline: polyline)
                renderer.strokeColor = UIColor.label.withAlphaComponent(0.7)
                renderer.lineWidth = 2.0
                renderer.lineDashPattern = [6, 4]
                return renderer
            }
            return MKOverlayRenderer(overlay: overlay)
        }

        func mapView(_ mapView: MKMapView, viewFor annotation: MKAnnotation) -> MKAnnotationView? {
            guard let custom = annotation as? HarborPinAnnotation else { return nil }
            let identifier = custom.isBuoy ? "BuoyPin" : "SpotPin"
            let view = mapView.dequeueReusableAnnotationView(withIdentifier: identifier)
                ?? MKAnnotationView(annotation: custom, reuseIdentifier: identifier)
            view.annotation = custom
            view.canShowCallout = false
            view.image = makeDotImage(
                fillColor: custom.pinColor,
                ringColor: custom.isBuoy ? .label : .white
            )
            return view
        }

        private func makeDotImage(fillColor: UIColor, ringColor: UIColor) -> UIImage {
            let size = CGSize(width: 18, height: 18)
            let renderer = UIGraphicsImageRenderer(size: size)
            return renderer.image { _ in
                let outer = CGRect(origin: .zero, size: size).insetBy(dx: 1, dy: 1)
                ringColor.setFill()
                UIBezierPath(ovalIn: outer).fill()
                let inner = outer.insetBy(dx: 2.5, dy: 2.5)
                fillColor.setFill()
                UIBezierPath(ovalIn: inner).fill()
            }
        }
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
    @State private var showNauticalHybrid = false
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
                .mapStyle(showNauticalHybrid ? .hybrid(elevation: .realistic) : .standard)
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
                        MapChip(
                            title: "Nautical",
                            selected: showNauticalHybrid
                        ) {
                            showNauticalHybrid.toggle()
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
