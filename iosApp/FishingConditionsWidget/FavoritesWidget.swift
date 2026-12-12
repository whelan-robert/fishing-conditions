import WidgetKit
import SwiftUI

struct WidgetFavoriteItem: Decodable, Identifiable {
    let spotId: String
    let name: String
    let region: String
    let rating: String?
    let windSummary: String
    let tideOrFlowSummary: String
    let updatedLabel: String

    var id: String { spotId }
}

struct WidgetSnapshotPayload: Decodable {
    let generatedAtEpochMs: Int64
    let entries: [WidgetFavoriteItem]
}

struct FavoritesTimelineEntry: TimelineEntry {
    let date: Date
    let items: [WidgetFavoriteItem]
}

struct FavoritesTimelineProvider: TimelineProvider {
    private static let suiteName = "group.org.fishingconditions.ios"
    private static let storageKey = "favorites_widget_snapshot_json"

    func placeholder(in context: Context) -> FavoritesTimelineEntry {
        FavoritesTimelineEntry(
            date: Date(),
            items: [
                WidgetFavoriteItem(
                    spotId: "puget-elliott-bay",
                    name: "Seattle / Elliott Bay",
                    region: "Puget Sound",
                    rating: "GOOD",
                    windSummary: "5 kt SSW",
                    tideOrFlowSummary: "H 10.2 ft @ 5:04 PM",
                    updatedLabel: "Updated just now"
                ),
                WidgetFavoriteItem(
                    spotId: "puget-point-wilson",
                    name: "Point Wilson",
                    region: "Puget Sound",
                    rating: "FAIR",
                    windSummary: "12 kt NW",
                    tideOrFlowSummary: "L 1.8 ft @ 11:22 AM",
                    updatedLabel: "Updated just now"
                )
            ]
        )
    }

    func getSnapshot(in context: Context, completion: @escaping (FavoritesTimelineEntry) -> Void) {
        completion(loadEntry())
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<FavoritesTimelineEntry>) -> Void) {
        let entry = loadEntry()
        let nextRefresh = Calendar.current.date(byAdding: .minute, value: 30, to: Date()) ?? Date().addingTimeInterval(1800)
        completion(Timeline(entries: [entry], policy: .after(nextRefresh)))
    }

    private func loadEntry() -> FavoritesTimelineEntry {
        let defaults = UserDefaults(suiteName: Self.suiteName) ?? UserDefaults.standard
        if let raw = defaults.string(forKey: Self.storageKey),
           let data = raw.data(using: .utf8),
           let decoded = try? JSONDecoder().decode(WidgetSnapshotPayload.self, from: data) {
            return FavoritesTimelineEntry(date: Date(), items: decoded.entries)
        }
        return FavoritesTimelineEntry(date: Date(), items: [])
    }
}

struct FavoritesWidgetEntryView: View {
    @Environment(\.widgetFamily) private var family
    let entry: FavoritesTimelineEntry

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack {
                Label("Favorites", systemImage: "star.fill")
                    .font(.caption.bold())
                    .foregroundStyle(.teal)
                Spacer()
                if let first = entry.items.first {
                    Text(first.updatedLabel)
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }
            }

            if entry.items.isEmpty {
                Spacer()
                Text("Open Fishing Conditions to sync your favorite spots.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Spacer()
            } else {
                let limit = family == .systemSmall ? 1 : 3
                ForEach(entry.items.prefix(limit)) { item in
                    HStack(alignment: .center, spacing: 6) {
                        VStack(alignment: .leading, spacing: 1) {
                            Text(item.name)
                                .font(.caption.bold())
                                .lineLimit(1)
                            Text("\(item.windSummary) • \(item.tideOrFlowSummary)")
                                .font(.caption2)
                                .foregroundStyle(.secondary)
                                .lineLimit(1)
                        }
                        Spacer()
                        Text(ratingLabel(item.rating))
                            .font(.system(size: 10, weight: .bold))
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(ratingColor(item.rating).opacity(0.18))
                            .foregroundStyle(ratingColor(item.rating))
                            .clipShape(Capsule())
                    }
                }
                Spacer(minLength: 0)
            }
        }
        .containerBackground(.fill.tertiary, for: .widget)
    }

    private func ratingLabel(_ raw: String?) -> String {
        switch raw {
        case "GOOD": return "GO"
        case "FAIR": return "CAUTION"
        case "POOR": return "NO-GO"
        default: return "—"
        }
    }

    private func ratingColor(_ raw: String?) -> Color {
        switch raw {
        case "GOOD": return .green
        case "FAIR": return .orange
        case "POOR": return .red
        default: return .secondary
        }
    }
}

@main
struct FavoritesWidget: Widget {
    let kind: String = "FavoritesWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: FavoritesTimelineProvider()) { entry in
            FavoritesWidgetEntryView(entry: entry)
        }
        .configurationDisplayName("Fishing Favorites")
        .description("Live wind, tide, and flow outlook for your starred fishing spots.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
