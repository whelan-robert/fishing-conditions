import SwiftUI
import Shared

struct AdaptiveRootView: View {
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var selectedSpotId: String?
    @State private var columnVisibility: NavigationSplitViewVisibility = .all

    private let debugScreenshotRoute: String?

    init() {
        #if DEBUG
        let args = ProcessInfo.processInfo.arguments
        let route = args.firstIndex(of: "-screenshot-screen").flatMap { idx in
            idx + 1 < args.count ? args[idx + 1] : nil
        }
        self.debugScreenshotRoute = route
        switch route {
        case "detail":
            _selectedSpotId = State(initialValue: "puget-point-defiance")
        case "cabo":
            _selectedSpotId = State(initialValue: "mx-cabo-san-lucas")
        default:
            _selectedSpotId = State(initialValue: nil)
        }
        #else
        self.debugScreenshotRoute = nil
        _selectedSpotId = State(initialValue: nil)
        #endif
    }

    var body: some View {
        NavigationSplitView(columnVisibility: $columnVisibility) {
            SpotListView(
                selectedSpotId: $selectedSpotId,
                isRegularWidth: horizontalSizeClass == .regular,
                debugScreenshotRoute: debugScreenshotRoute
            )
            .navigationSplitViewColumnWidth(min: 300, ideal: 340, max: 400)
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
