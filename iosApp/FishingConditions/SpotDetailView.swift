import SwiftUI
import Charts
import Shared

struct SpotDetailView: View {
    let spotId: String

    @StateObject private var holder: ViewModelStoreHolder<SpotDetailViewModel>
    @State private var uiState = SpotDetailUiState(
        spot: nil,
        snapshot: nil,
        selectedDayIndex: 0,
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
        isRefreshing: false,
        isOfflineStale: false,
        errorBanner: nil
    )
    @State private var showEdit = false
    @State private var showMap = false
    @State private var selectedWindDate: Date? = nil
    @State private var selectedTempDate: Date? = nil
    @State private var selectedRainDate: Date? = nil
    @State private var selectedTideDate: Date? = nil
    @State private var selectedRiverDate: Date? = nil

    init(spotId: String) {
        self.spotId = spotId
        _holder = StateObject(wrappedValue: ViewModelStoreHolder {
            SharedViewModels.shared.spotDetailHolder(spotId: spotId)
        })
    }

    var body: some View {
        ScrollView {
            if let spot = uiState.spot, let snapshot = uiState.snapshot {
                let prefs = uiState.preferences
                let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
                let (dayStartMs, dayEndMs) = dayBoundsEpochMs(
                    dayIndex: Int(uiState.selectedDayIndex),
                    timeZoneId: spot.timeZoneId
                )
                let dayWeather = snapshot.weather.filter { $0.epochMs >= dayStartMs && $0.epochMs < dayEndMs }
                let dayTidePoints = snapshot.tides?.hourlyPoints.filter { $0.epochMs >= dayStartMs && $0.epochMs <= dayEndMs } ?? []
                let dayTideExtremes = snapshot.tides?.extremes.filter { $0.epochMs >= dayStartMs && $0.epochMs <= dayEndMs } ?? []
                let dayCurrents = snapshot.currents?.events.filter { $0.epochMs >= dayStartMs && $0.epochMs <= dayEndMs } ?? []
                let dayMarine = snapshot.marine.filter { $0.epochMs >= dayStartMs && $0.epochMs < dayEndMs }
                let currentMarine = dayMarine.min { abs($0.epochMs - nowMs) < abs($1.epochMs - nowMs) }
                let selectedAstro = snapshot.astronomy.indices.contains(Int(uiState.selectedDayIndex))
                    ? snapshot.astronomy[Int(uiState.selectedDayIndex)]
                    : snapshot.astronomy.first

                VStack(alignment: .leading, spacing: 16) {
                    // Assessment Hero
                    GroupBox {
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                Text("Current Outlook")
                                    .font(.headline)
                                Spacer()
                                Text("\(snapshot.assessment.score)/100")
                                    .font(.headline)
                                RatingPill(rating: snapshot.assessment.rating)
                            }
                            ForEach(snapshot.assessment.reasons, id: \.self) { reason in
                                Text("• \(reason)")
                                    .font(.subheadline)
                            }
                            if let wat = snapshot.assessment.windAgainstTideWarning {
                                Label(wat.message, systemImage: "exclamationmark.triangle.fill")
                                    .font(.caption.bold())
                                    .foregroundStyle(.red)
                                    .padding(8)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .background(Color.red.opacity(0.12))
                                    .clipShape(RoundedRectangle(cornerRadius: 8))
                            }
                        }
                    }

                    // Clickable Map Tile Preview
                    Button {
                        showMap = true
                    } label: {
                        ZStack(alignment: .bottomLeading) {
                            SpotMapTilePreview(
                                latitude: spot.latitude,
                                longitude: spot.longitude,
                                rating: snapshot.assessment.rating
                            )
                            .frame(height: 150)
                            .clipShape(RoundedRectangle(cornerRadius: 16))

                            Label("Tap for full map & all spots", systemImage: "map.fill")
                                .font(.caption.bold())
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .background(.ultraThinMaterial)
                                .clipShape(Capsule())
                                .padding(10)
                        }
                    }
                    .buttonStyle(.plain)

                    // 10-Day Selector Strip
                    let dayCount = max(snapshot.astronomy.count, 10)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(0..<dayCount, id: \.self) { idx in
                                let isSelected = Int(uiState.selectedDayIndex) == idx
                                Button {
                                    holder.viewModel.selectDay(index: Int32(idx))
                                } label: {
                                    Text(dayChipLabel(dayIndex: idx, timeZoneId: spot.timeZoneId))
                                        .font(.subheadline.weight(.medium))
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 6)
                                        .background(isSelected ? Color.teal : Color(.secondarySystemBackground))
                                        .foregroundStyle(isSelected ? .white : .primary)
                                        .clipShape(Capsule())
                                }
                            }
                        }
                    }

                    // Wind & Hourly Strip
                    GroupBox("Wind & Weather") {
                        VStack(alignment: .leading, spacing: 10) {
                            if dayWeather.count >= 2 {
                                let scrubbedWind = nearestByDate(dayWeather, target: selectedWindDate) { $0.epochMs }
                                let windReadout = scrubbedWind.map { w in
                                    "\(UnitFormatter.shared.formatLocalTime(epochMs: w.epochMs, timeZoneId: spot.timeZoneId)) • \(UnitFormatter.shared.formatWind(knots: w.windKnots, unit: prefs.windUnit)) (G \(UnitFormatter.shared.formatWind(knots: w.windGustKnots, unit: prefs.windUnit))) \(UnitFormatter.shared.compassCardinal(deg: w.windDirectionDeg))"
                                }
                                ScrubReadoutBar(
                                    activeText: windReadout,
                                    placeholderText: "Touch & drag chart to inspect wind"
                                )
                                Chart {
                                    ForEach(dayWeather, id: \.epochMs) { h in
                                        let dt = Date(timeIntervalSince1970: Double(h.epochMs) / 1000.0)
                                        let windVal = UnitFormatter.shared.convertWind(knots: h.windKnots, unit: prefs.windUnit)
                                        let gustVal = UnitFormatter.shared.convertWind(knots: h.windGustKnots, unit: prefs.windUnit)
                                        AreaMark(
                                            x: .value("Time", dt),
                                            y: .value("Wind", windVal)
                                        )
                                        .foregroundStyle(Color.teal.opacity(0.18))
                                        LineMark(
                                            x: .value("Time", dt),
                                            y: .value("Wind", windVal),
                                            series: .value("Series", "Wind")
                                        )
                                        .foregroundStyle(.teal)
                                        LineMark(
                                            x: .value("Time", dt),
                                            y: .value("Gusts", gustVal),
                                            series: .value("Series", "Gusts")
                                        )
                                        .foregroundStyle(.orange)
                                        .lineStyle(StrokeStyle(lineWidth: 1.5, dash: [4, 4]))
                                    }
                                    if let sel = scrubbedWind {
                                        let sdt = Date(timeIntervalSince1970: Double(sel.epochMs) / 1000.0)
                                        let sw = UnitFormatter.shared.convertWind(knots: sel.windKnots, unit: prefs.windUnit)
                                        let sg = UnitFormatter.shared.convertWind(knots: sel.windGustKnots, unit: prefs.windUnit)
                                        RuleMark(x: .value("Inspect", sdt))
                                            .foregroundStyle(Color.primary.opacity(0.45))
                                            .lineStyle(StrokeStyle(lineWidth: 1.5))
                                        PointMark(x: .value("Time", sdt), y: .value("Wind", sw))
                                            .foregroundStyle(.teal)
                                        PointMark(x: .value("Time", sdt), y: .value("Gusts", sg))
                                            .foregroundStyle(.orange)
                                    }
                                }
                                .chartXSelection(value: $selectedWindDate)
                                .frame(height: 120)
                            }
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 12) {
                                    ForEach(dayWeather, id: \.epochMs) { h in
                                        VStack(spacing: 4) {
                                            Text(UnitFormatter.shared.formatLocalHourShort(epochMs: h.epochMs, timeZoneId: spot.timeZoneId))
                                                .font(.caption2)
                                                .foregroundStyle(.secondary)
                                                .lineLimit(1)
                                            Image(systemName: "location.north.fill")
                                                .rotationEffect(.degrees(Double((h.windDirectionDeg + 180) % 360)))
                                                .foregroundStyle(.teal)
                                            Text(UnitFormatter.shared.formatWind(knots: h.windKnots, unit: prefs.windUnit))
                                                .font(.caption.bold())
                                                .lineLimit(1)
                                                .fixedSize(horizontal: true, vertical: false)
                                            Text(UnitFormatter.shared.compassCardinal(deg: h.windDirectionDeg))
                                                .font(.caption2)
                                                .foregroundStyle(.secondary)
                                                .lineLimit(1)
                                        }
                                        .frame(minWidth: 70)
                                    }
                                }
                            }
                        }
                    }

                    // Temperature, Rain & Atmosphere
                    if !dayWeather.isEmpty {
                        let currentW = dayWeather.min { abs($0.epochMs - nowMs) < abs($1.epochMs - nowMs) } ?? dayWeather.first!
                        let highF = dayWeather.map(\.tempF).max() ?? currentW.tempF
                        let lowF = dayWeather.map(\.tempF).min() ?? currentW.tempF
                        let totalRainIn = dayWeather.map(\.precipInches).reduce(0, +)
                        let peakProb = dayWeather.map(\.precipProbPct).max() ?? 0

                        GroupBox("Temperature, Rain & Atmosphere") {
                            VStack(alignment: .leading, spacing: 12) {
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text("\(UnitFormatter.shared.formatTemp(tempF: currentW.tempF, unit: prefs.tempUnit)) (Feels \(UnitFormatter.shared.formatTemp(tempF: currentW.feelsLikeF, unit: prefs.tempUnit)))")
                                            .font(.subheadline.bold())
                                        Text("H \(UnitFormatter.shared.formatTemp(tempF: highF, unit: prefs.tempUnit)) • L \(UnitFormatter.shared.formatTemp(tempF: lowF, unit: prefs.tempUnit))")
                                            .font(.caption)
                                            .foregroundStyle(.secondary)
                                    }
                                    Spacer()
                                    VStack(alignment: .trailing, spacing: 2) {
                                        Text(UnitFormatter.shared.formatPrecip(inches: totalRainIn, heightUnit: prefs.heightUnit))
                                            .font(.subheadline.bold())
                                        Text("Peak \(peakProb)% chance")
                                            .font(.caption)
                                            .foregroundStyle(.secondary)
                                    }
                                }

                                HStack(spacing: 8) {
                                    AtmosphereTile(title: "Humidity", value: currentW.relativeHumidityPct.map { "\($0.intValue)%" } ?? "—")
                                    AtmosphereTile(title: "Dew Pt", value: currentW.dewPointF.map { UnitFormatter.shared.formatTemp(tempF: $0.doubleValue, unit: prefs.tempUnit) } ?? "—")
                                    AtmosphereTile(title: "Visibility", value: currentW.visibilityMiles.map { UnitFormatter.shared.formatVisibility(miles: $0.doubleValue, heightUnit: prefs.heightUnit) } ?? "—")
                                    AtmosphereTile(title: "UV", value: currentW.uvIndex.map { UnitFormatter.shared.formatDecimal(value: $0.doubleValue, decimals: 1) } ?? "—")
                                }

                                if dayWeather.count >= 2 {
                                    Text("Hourly Temperature")
                                        .font(.caption.bold())
                                    let scrubbedTemp = nearestByDate(dayWeather, target: selectedTempDate) { $0.epochMs }
                                    let tempReadout = scrubbedTemp.map { t in
                                        "\(UnitFormatter.shared.formatLocalTime(epochMs: t.epochMs, timeZoneId: spot.timeZoneId)) • Air \(UnitFormatter.shared.formatTemp(tempF: t.tempF, unit: prefs.tempUnit)) • Feels \(UnitFormatter.shared.formatTemp(tempF: t.feelsLikeF, unit: prefs.tempUnit))"
                                    }
                                    ScrubReadoutBar(
                                        activeText: tempReadout,
                                        placeholderText: "Touch & drag chart to inspect temp"
                                    )
                                    Chart {
                                        ForEach(dayWeather, id: \.epochMs) { h in
                                            let dt = Date(timeIntervalSince1970: Double(h.epochMs) / 1000.0)
                                            let airVal = UnitFormatter.shared.convertTemp(tempF: h.tempF, unit: prefs.tempUnit)
                                            let feelsVal = UnitFormatter.shared.convertTemp(tempF: h.feelsLikeF, unit: prefs.tempUnit)
                                            AreaMark(
                                                x: .value("Time", dt),
                                                y: .value("Air", airVal)
                                            )
                                            .foregroundStyle(Color.orange.opacity(0.18))
                                            LineMark(
                                                x: .value("Time", dt),
                                                y: .value("Air", airVal),
                                                series: .value("Temp", "Air")
                                            )
                                            .foregroundStyle(.orange)
                                            LineMark(
                                                x: .value("Time", dt),
                                                y: .value("Feels", feelsVal),
                                                series: .value("Temp", "Feels")
                                            )
                                            .foregroundStyle(.blue)
                                            .lineStyle(StrokeStyle(lineWidth: 1.5, dash: [4, 4]))
                                        }
                                        if let sel = scrubbedTemp {
                                            let sdt = Date(timeIntervalSince1970: Double(sel.epochMs) / 1000.0)
                                            let sa = UnitFormatter.shared.convertTemp(tempF: sel.tempF, unit: prefs.tempUnit)
                                            let sf = UnitFormatter.shared.convertTemp(tempF: sel.feelsLikeF, unit: prefs.tempUnit)
                                            RuleMark(x: .value("Inspect", sdt))
                                                .foregroundStyle(Color.primary.opacity(0.45))
                                                .lineStyle(StrokeStyle(lineWidth: 1.5))
                                            PointMark(x: .value("Time", sdt), y: .value("Air", sa))
                                                .foregroundStyle(.orange)
                                            PointMark(x: .value("Time", sdt), y: .value("Feels", sf))
                                                .foregroundStyle(.blue)
                                        }
                                    }
                                    .chartXSelection(value: $selectedTempDate)
                                    .frame(height: 120)

                                    Text("Hourly Rain Chance (%) & Rainfall")
                                        .font(.caption.bold())
                                    let scrubbedRain = nearestByDate(dayWeather, target: selectedRainDate) { $0.epochMs }
                                    let rainReadout = scrubbedRain.map { r in
                                        "\(UnitFormatter.shared.formatLocalTime(epochMs: r.epochMs, timeZoneId: spot.timeZoneId)) • \(r.precipProbPct)% • \(UnitFormatter.shared.formatPrecip(inches: r.precipInches, heightUnit: prefs.heightUnit))/hr"
                                    }
                                    ScrubReadoutBar(
                                        activeText: rainReadout,
                                        placeholderText: "Touch & drag chart to inspect rain"
                                    )
                                    Chart {
                                        ForEach(dayWeather, id: \.epochMs) { h in
                                            let dt = Date(timeIntervalSince1970: Double(h.epochMs) / 1000.0)
                                            BarMark(
                                                x: .value("Time", dt),
                                                y: .value("Rain", min(100.0, h.precipInches * 200.0))
                                            )
                                            .foregroundStyle(Color.cyan.opacity(0.45))
                                            LineMark(
                                                x: .value("Time", dt),
                                                y: .value("Chance", Double(h.precipProbPct))
                                            )
                                            .foregroundStyle(.indigo)
                                        }
                                        if let sel = scrubbedRain {
                                            let sdt = Date(timeIntervalSince1970: Double(sel.epochMs) / 1000.0)
                                            RuleMark(x: .value("Inspect", sdt))
                                                .foregroundStyle(Color.primary.opacity(0.45))
                                                .lineStyle(StrokeStyle(lineWidth: 1.5))
                                            PointMark(x: .value("Time", sdt), y: .value("Chance", Double(sel.precipProbPct)))
                                                .foregroundStyle(.indigo)
                                        }
                                    }
                                    .chartYScale(domain: 0...100)
                                    .chartXSelection(value: $selectedRainDate)
                                    .frame(height: 115)
                                }
                            }
                        }
                    }

                    // Tide Curve (Apple Charts)
                    if let tides = snapshot.tides, dayTidePoints.count >= 2 {
                        GroupBox("Tides (\(tides.stationName))") {
                            VStack(alignment: .leading, spacing: 8) {
                                let scrubbedTide = nearestByDate(dayTidePoints, target: selectedTideDate) { $0.epochMs }
                                let tideReadout = scrubbedTide.map { t in
                                    "\(UnitFormatter.shared.formatLocalTime(epochMs: t.epochMs, timeZoneId: spot.timeZoneId)) • \(UnitFormatter.shared.formatHeight(feet: t.heightFt, unit: prefs.heightUnit, decimals: 1))"
                                }
                                ScrubReadoutBar(
                                    activeText: tideReadout,
                                    placeholderText: "Touch & drag curve to inspect tide"
                                )
                                Chart {
                                    ForEach(dayTidePoints, id: \.epochMs) { pt in
                                        let dt = Date(timeIntervalSince1970: Double(pt.epochMs) / 1000.0)
                                        AreaMark(
                                            x: .value("Time", dt),
                                            y: .value("Height", pt.heightFt)
                                        )
                                        .foregroundStyle(Color.blue.opacity(0.18))

                                        LineMark(
                                            x: .value("Time", dt),
                                            y: .value("Height", pt.heightFt)
                                        )
                                        .foregroundStyle(.blue)
                                    }
                                    if let sel = scrubbedTide {
                                        let sdt = Date(timeIntervalSince1970: Double(sel.epochMs) / 1000.0)
                                        RuleMark(x: .value("Inspect", sdt))
                                            .foregroundStyle(Color.primary.opacity(0.45))
                                            .lineStyle(StrokeStyle(lineWidth: 1.5))
                                        PointMark(x: .value("Time", sdt), y: .value("Height", sel.heightFt))
                                            .foregroundStyle(.blue)
                                    }
                                }
                                .chartXSelection(value: $selectedTideDate)
                                .frame(height: 160)

                                ForEach(dayTideExtremes, id: \.epochMs) { ex in
                                    HStack {
                                        Text(ex.isHigh ? "High Tide" : "Low Tide")
                                        Spacer()
                                        Text("\(UnitFormatter.shared.formatLocalTime(epochMs: ex.epochMs, timeZoneId: spot.timeZoneId)) • \(UnitFormatter.shared.formatHeight(feet: ex.heightFt, unit: prefs.heightUnit, decimals: 1))")
                                            .fontWeight(.semibold)
                                    }
                                    .font(.subheadline)
                                }
                            }
                        }
                    }

                    // Tidal Currents (Puget Sound)
                    if let currents = snapshot.currents, !dayCurrents.isEmpty {
                        GroupBox("Tidal Currents (\(currents.stationName))") {
                            VStack(alignment: .leading, spacing: 6) {
                                ForEach(dayCurrents, id: \.epochMs) { ev in
                                    HStack {
                                        Text(ev.type.label)
                                            .fontWeight(.semibold)
                                        Spacer()
                                        let spd = ev.type == .slack ? "Slack" : "\(UnitFormatter.shared.formatDecimal(value: abs(ev.speedKnots), decimals: 1)) kt"
                                        Text("\(UnitFormatter.shared.formatLocalTime(epochMs: ev.epochMs, timeZoneId: spot.timeZoneId)) • \(spd)")
                                    }
                                    .font(.subheadline)
                                }
                            }
                        }
                    }

                    // Waves, Swell & Live NDBC Buoy
                    let hasMarineModel = currentMarine != nil &&
                        (currentMarine?.waveHeightFt != nil || currentMarine?.swellHeightFt != nil)
                    let liveBuoy = uiState.selectedDayIndex == 0 ? snapshot.buoy : nil
                    if spot.isSaltwater && (hasMarineModel || liveBuoy != nil) {
                        GroupBox("Waves, Swell & Live Buoy") {
                            VStack(alignment: .leading, spacing: 10) {
                                if let m = currentMarine, hasMarineModel {
                                    HStack(alignment: .top, spacing: 12) {
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text("Combined Wave")
                                                .font(.caption2)
                                                .foregroundStyle(.secondary)
                                            Text(m.waveHeightFt.map { UnitFormatter.shared.formatHeight(feet: $0.doubleValue, unit: prefs.heightUnit, decimals: 1) } ?? "—")
                                                .font(.subheadline.bold())
                                        }
                                        .frame(maxWidth: .infinity, alignment: .leading)

                                        VStack(alignment: .leading, spacing: 2) {
                                            Text("Primary Swell")
                                                .font(.caption2)
                                                .foregroundStyle(.secondary)
                                            let swHt = m.swellHeightFt.map { UnitFormatter.shared.formatHeight(feet: $0.doubleValue, unit: prefs.heightUnit, decimals: 1) } ?? "—"
                                            let swPer = m.swellPeriodSec.map { " @ \(Int($0.doubleValue.rounded()))s" } ?? ""
                                            let swDir = m.swellDirectionDeg.map { " \(UnitFormatter.shared.compassCardinal(deg: $0.int32Value))" } ?? ""
                                            Text("\(swHt)\(swPer)\(swDir)")
                                                .font(.subheadline.weight(.semibold))
                                                .lineLimit(1)
                                        }
                                        .frame(maxWidth: .infinity, alignment: .leading)

                                        VStack(alignment: .trailing, spacing: 2) {
                                            Text("Water Temp")
                                                .font(.caption2)
                                                .foregroundStyle(.secondary)
                                            Text(snapshot.waterTempF.map { UnitFormatter.shared.formatTemp(tempF: $0.doubleValue, unit: prefs.tempUnit) } ?? "—")
                                                .font(.subheadline.bold())
                                        }
                                    }
                                }

                                if let buoy = liveBuoy {
                                    if hasMarineModel {
                                        Divider()
                                    }
                                    HStack {
                                        Label("LIVE BUOY • NDBC \(buoy.stationId)", systemImage: "dot.radiowaves.left.and.right")
                                            .font(.caption.bold())
                                            .foregroundStyle(.teal)
                                        Spacer()
                                        Text("\(Int(buoy.distanceKm.rounded())) km • \(UnitFormatter.shared.formatRelativeAge(fetchedAtEpochMs: buoy.observedAtEpochMs, nowEpochMs: nowMs))")
                                            .font(.caption2)
                                            .foregroundStyle(.secondary)
                                    }
                                    Text(buoy.stationName)
                                        .font(.caption)
                                        .foregroundStyle(.secondary)

                                    HStack(alignment: .top, spacing: 12) {
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text("Measured Wave")
                                                .font(.caption2)
                                                .foregroundStyle(.secondary)
                                            Text(buoy.waveHeightFt.map { UnitFormatter.shared.formatHeight(feet: $0.doubleValue, unit: prefs.heightUnit, decimals: 1) } ?? "—")
                                                .font(.subheadline.bold())
                                            let subWave = [
                                                buoy.dominantPeriodSec.map { "\(Int($0.doubleValue.rounded()))s" },
                                                buoy.waveDirectionDeg.map { UnitFormatter.shared.compassCardinal(deg: $0.int32Value) }
                                            ].compactMap { $0 }.joined(separator: " ")
                                            if !subWave.isEmpty {
                                                Text("@ \(subWave)")
                                                    .font(.caption2)
                                                    .foregroundStyle(.secondary)
                                            }
                                        }
                                        .frame(maxWidth: .infinity, alignment: .leading)

                                        VStack(alignment: .leading, spacing: 2) {
                                            Text("Buoy Wind")
                                                .font(.caption2)
                                                .foregroundStyle(.secondary)
                                            Text(buoy.windKnots.map { UnitFormatter.shared.formatWind(knots: $0.doubleValue, unit: prefs.windUnit) } ?? "—")
                                                .font(.subheadline.bold())
                                            let subWind = [
                                                buoy.windGustKnots.map { "G \(UnitFormatter.shared.formatWind(knots: $0.doubleValue, unit: prefs.windUnit))" },
                                                buoy.windDirectionDeg.map { UnitFormatter.shared.compassCardinal(deg: $0.int32Value) }
                                            ].compactMap { $0 }.joined(separator: " • ")
                                            if !subWind.isEmpty {
                                                Text(subWind)
                                                    .font(.caption2)
                                                    .foregroundStyle(.secondary)
                                                    .lineLimit(1)
                                            }
                                        }
                                        .frame(maxWidth: .infinity, alignment: .leading)

                                        VStack(alignment: .trailing, spacing: 2) {
                                            Text("Buoy SST")
                                                .font(.caption2)
                                                .foregroundStyle(.secondary)
                                            Text(buoy.waterTempF.map { UnitFormatter.shared.formatTemp(tempF: $0.doubleValue, unit: prefs.tempUnit) } ?? "—")
                                                .font(.subheadline.bold())
                                            if let airF = buoy.airTempF {
                                                Text("Air \(UnitFormatter.shared.formatTemp(tempF: airF.doubleValue, unit: prefs.tempUnit))")
                                                    .font(.caption2)
                                                    .foregroundStyle(.secondary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // River Hydrology (USGS)
                    if let river = snapshot.river {
                        GroupBox("River Hydrology (\(river.siteName))") {
                            VStack(alignment: .leading, spacing: 8) {
                                if let latest = river.latest, let cfs = latest.dischargeCfs {
                                    HStack {
                                        Text(UnitFormatter.shared.formatCfs(cfs: cfs.doubleValue))
                                            .font(.title3.bold())
                                        Spacer()
                                        Text("\(river.trend.label) \(river.trend.symbol)")
                                            .fontWeight(.semibold)
                                    }
                                }
                                let cfsReadings = river.history.filter { $0.dischargeCfs != nil }
                                let cfsHistory = cfsReadings.compactMap { r -> (Int64, Date, Double)? in
                                    guard let cfs = r.dischargeCfs else { return nil }
                                    return (r.epochMs, Date(timeIntervalSince1970: Double(r.epochMs) / 1000.0), cfs.doubleValue)
                                }
                                if cfsHistory.count >= 2 {
                                    let scrubbedRiver = nearestByDate(cfsReadings, target: selectedRiverDate) { $0.epochMs }
                                    let riverReadout = scrubbedRiver.flatMap { r -> String? in
                                        guard let cfs = r.dischargeCfs else { return nil }
                                        return "\(UnitFormatter.shared.formatDayLabel(epochMs: r.epochMs, timeZoneId: spot.timeZoneId)) \(UnitFormatter.shared.formatLocalTime(epochMs: r.epochMs, timeZoneId: spot.timeZoneId)) • \(UnitFormatter.shared.formatCfs(cfs: cfs.doubleValue))"
                                    }
                                    ScrubReadoutBar(
                                        activeText: riverReadout,
                                        placeholderText: "Touch & drag hydrograph to inspect flow"
                                    )
                                    Chart {
                                        ForEach(cfsHistory, id: \.0) { item in
                                            LineMark(
                                                x: .value("Time", item.1),
                                                y: .value("CFS", item.2)
                                            )
                                            .foregroundStyle(.teal)
                                        }
                                        if let sel = scrubbedRiver, let cfs = sel.dischargeCfs {
                                            let sdt = Date(timeIntervalSince1970: Double(sel.epochMs) / 1000.0)
                                            RuleMark(x: .value("Inspect", sdt))
                                                .foregroundStyle(Color.primary.opacity(0.45))
                                                .lineStyle(StrokeStyle(lineWidth: 1.5))
                                            PointMark(x: .value("Time", sdt), y: .value("CFS", cfs.doubleValue))
                                                .foregroundStyle(.teal)
                                        }
                                    }
                                    .chartXSelection(value: $selectedRiverDate)
                                    .frame(height: 140)
                                }
                            }
                        }
                    }

                    // Astronomy & Solunar
                    if let day = selectedAstro {
                        GroupBox("Sun, Moon & Solunar") {
                            VStack(alignment: .leading, spacing: 6) {
                                HStack {
                                    Text("Sunrise: \(UnitFormatter.shared.formatLocalTime(epochMs: day.sunriseEpochMs, timeZoneId: spot.timeZoneId))")
                                    Spacer()
                                    Text("Sunset: \(UnitFormatter.shared.formatLocalTime(epochMs: day.sunsetEpochMs, timeZoneId: spot.timeZoneId))")
                                }
                                .font(.subheadline.weight(.semibold))
                                Text("Moon: \(day.moonPhaseName) (\(day.moonIlluminationPct)% illuminated)")
                                    .font(.subheadline)
                                ForEach(day.solunarWindows, id: \.startEpochMs) { sw in
                                    Text("\(sw.isMajor ? "Major" : "Minor") Feed: \(UnitFormatter.shared.formatLocalTime(epochMs: sw.startEpochMs, timeZoneId: spot.timeZoneId)) – \(UnitFormatter.shared.formatLocalTime(epochMs: sw.endEpochMs, timeZoneId: spot.timeZoneId))")
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                            }
                        }
                    }

                    Text(UnitFormatter.shared.formatRelativeAge(fetchedAtEpochMs: snapshot.fetchedAtEpochMs, nowEpochMs: nowMs))
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                }
                .padding()
            } else {
                ProgressView("Loading spot conditions...")
                    .padding(40)
            }
        }
        .navigationTitle(uiState.spot?.name ?? "Spot")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                Button {
                    holder.viewModel.toggleFavorite()
                } label: {
                    let isFav = uiState.spot?.isFavorite == true
                    Image(systemName: isFav ? "star.fill" : "star")
                        .foregroundStyle(isFav ? .yellow : .primary)
                }
                Button {
                    holder.viewModel.refresh(force: true)
                } label: {
                    Image(systemName: "arrow.clockwise")
                }
                Button("Edit") {
                    showEdit = true
                }
            }
        }
        .refreshable {
            holder.viewModel.refresh(force: true)
        }
        .sheet(isPresented: $showEdit) {
            NavigationStack {
                EditSpotView(spotId: spotId)
            }
        }
        .sheet(isPresented: $showMap) {
            NavigationStack {
                SpotMapView(initialSpotId: spotId)
            }
        }
        .onChange(of: uiState.selectedDayIndex) { _, _ in
            selectedWindDate = nil
            selectedTempDate = nil
            selectedRainDate = nil
            selectedTideDate = nil
            selectedRiverDate = nil
        }
        .task {
            for await state in holder.viewModel.uiState {
                uiState = state
            }
        }
    }

    private func nearestByDate<T>(_ items: [T], target: Date?, epochMs: (T) -> Int64) -> T? {
        guard let target else { return nil }
        let targetMs = Int64(target.timeIntervalSince1970 * 1000.0)
        return items.min { abs(epochMs($0) - targetMs) < abs(epochMs($1) - targetMs) }
    }

    private func dayBoundsEpochMs(dayIndex: Int, timeZoneId: String) -> (Int64, Int64) {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: timeZoneId) ?? .current
        let todayStart = cal.startOfDay(for: Date())
        let start = cal.date(byAdding: .day, value: dayIndex, to: todayStart) ?? todayStart
        let end = cal.date(byAdding: .day, value: 1, to: start) ?? start.addingTimeInterval(86400)
        return (Int64(start.timeIntervalSince1970 * 1000), Int64(end.timeIntervalSince1970 * 1000))
    }

    private func dayChipLabel(dayIndex: Int, timeZoneId: String) -> String {
        if dayIndex == 0 { return "Today" }
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: timeZoneId) ?? .current
        let todayStart = cal.startOfDay(for: Date())
        let target = cal.date(byAdding: .day, value: dayIndex, to: todayStart) ?? todayStart
        let df = DateFormatter()
        df.timeZone = cal.timeZone
        df.dateFormat = "EEE M/d"
        return df.string(from: target)
    }
}

private struct AtmosphereTile: View {
    let title: String
    let value: String

    var body: some View {
        VStack(spacing: 2) {
            Text(title)
                .font(.caption2)
                .foregroundStyle(.secondary)
                .lineLimit(1)
            Text(value)
                .font(.caption.bold())
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 6)
        .background(Color(.secondarySystemBackground))
        .clipShape(RoundedRectangle(cornerRadius: 8))
    }
}

private struct ScrubReadoutBar: View {
    let activeText: String?
    let placeholderText: String

    var body: some View {
        Group {
            if let activeText {
                Text(activeText)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color.teal.opacity(0.14))
                    .clipShape(RoundedRectangle(cornerRadius: 6))
            } else {
                Text(placeholderText)
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                    .padding(.vertical, 3)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .frame(minHeight: 22)
    }
}
