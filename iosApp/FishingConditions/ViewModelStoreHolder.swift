import Foundation
import Shared

/// Owns an AndroidX ViewModelStore via IosViewModelHolder for a SwiftUI screen's lifetime
/// and clears the shared KMP ViewModel when the SwiftUI view deallocates.
@MainActor
final class ViewModelStoreHolder<VM: ViewModel>: ObservableObject {
    let viewModel: VM
    private let kmpHolder: IosViewModelHolder<VM>

    init(_ factory: () -> IosViewModelHolder<VM>) {
        let holder = factory()
        self.kmpHolder = holder
        self.viewModel = holder.viewModel
    }

    deinit {
        kmpHolder.clear()
    }
}
