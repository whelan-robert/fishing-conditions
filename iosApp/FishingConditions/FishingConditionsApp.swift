import SwiftUI
import Shared

@main
struct FishingConditionsApp: App {
    init() {
        KoinHelperKt.doInitKoin()
        LocalAlertManager.shared.registerBackgroundTasks()
    }

    var body: some Scene {
        WindowGroup {
            NavigationStack {
                SpotListView()
            }
        }
    }
}
