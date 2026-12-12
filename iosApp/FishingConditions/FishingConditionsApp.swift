import SwiftUI
import Shared

@main
struct FishingConditionsApp: App {
    init() {
        KoinHelperKt.doInitKoin()
    }

    var body: some Scene {
        WindowGroup {
            NavigationStack {
                SpotListView()
            }
        }
    }
}
