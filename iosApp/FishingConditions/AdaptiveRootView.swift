import SwiftUI
import Shared

struct AdaptiveRootView: View {
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var selectedSpotId: String? = nil
    @State private var columnVisibility: NavigationSplitViewVisibility = .all

    var body: some View {
        NavigationSplitView(columnVisibility: $columnVisibility) {
            SpotListView(
                selectedSpotId: $selectedSpotId,
                isRegularWidth: horizontalSizeClass == .regular
            )
            .navigationSplitViewColumnWidth(min: 320, ideal: 370, max: 430)
        } detail: {
            if let spotId = selectedSpotId {
                SpotDetailView(spotId: spotId)
                    .id(spotId)
            } else {
                ContentUnavailableView(
                    "Select a Fishing Spot",
                    systemImage: "water.waves",
                    description: Text("Choose any Puget Sound, WA, Idaho, or Cabo spot from the list to view its 10-day forecast.")
                )
            }
        }
        .navigationSplitViewStyle(.balanced)
    }
}
