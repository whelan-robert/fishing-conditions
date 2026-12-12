import SwiftUI
import Shared

struct StationDiscoveryView: View {
    @Environment(\.dismiss) private var dismiss
    @StateObject private var holder = ViewModelStoreHolder {
        SharedViewModels.shared.stationDiscoveryHolder()
    }
    @State private var uiState = StationDiscoveryUiState(
        selectedSource: .noaaTidesWa,
        searchQuery: "",
        items: [],
        totalLoadedCount: 0,
        isLoading: false,
        importingStationId: nil,
        errorMessage: nil,
        statusBanner: nil
    )

    var body: some View {
        VStack(spacing: 0) {
            if let banner = uiState.statusBanner {
                HStack {
                    Text(banner)
                        .font(.caption.bold())
                        .foregroundStyle(.green)
                    Spacer()
                    Button("OK") {
                        holder.viewModel.clearStatusBanner()
                    }
                    .font(.caption.bold())
                }
                .padding(.horizontal)
                .padding(.vertical, 8)
                .background(Color.green.opacity(0.12))
            }

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(DiscoverySource.allCases, id: \.name) { source in
                        let selected = uiState.selectedSource == source
                        Button {
                            holder.viewModel.selectSource(source: source)
                        } label: {
                            Text(source.label)
                                .font(.subheadline.weight(.medium))
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(selected ? Color.teal : Color(.secondarySystemBackground))
                                .foregroundStyle(selected ? .white : .primary)
                                .clipShape(Capsule())
                        }
                    }
                }
                .padding(.horizontal)
                .padding(.vertical, 8)
            }

            if uiState.isLoading {
                Spacer()
                ProgressView("Loading \(uiState.selectedSource.label)...")
                Spacer()
            } else if let err = uiState.errorMessage {
                Spacer()
                VStack(spacing: 12) {
                    Text(err)
                        .font(.subheadline)
                        .foregroundStyle(.red)
                        .multilineTextAlignment(.center)
                    Button("Retry") {
                        holder.viewModel.refreshCurrentSource()
                    }
                    .buttonStyle(.borderedProminent)
                }
                .padding()
                Spacer()
            } else {
                List {
                    Section("Showing \(uiState.items.count) of \(uiState.totalLoadedCount) stations") {
                        ForEach(uiState.items, id: \.station.stationId) { item in
                            StationDiscoveryRow(
                                item: item,
                                isImporting: uiState.importingStationId == item.station.stationId,
                                onImport: {
                                    holder.viewModel.importStation(station: item.station)
                                },
                                onFavoriteExisting: { savedId in
                                    holder.viewModel.addSavedToFavorites(spotId: savedId, stationName: item.station.name)
                                }
                            )
                        }
                    }
                }
                .listStyle(.insetGrouped)
            }
        }
        .searchable(
            text: Binding(
                get: { uiState.searchQuery },
                set: { holder.viewModel.updateSearchQuery(query: $0) }
            ),
            prompt: "Search by name or station ID"
        )
        .navigationTitle("Discover Stations")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("Done") { dismiss() }
            }
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    holder.viewModel.refreshCurrentSource()
                } label: {
                    Image(systemName: "arrow.clockwise")
                }
            }
        }
        .task {
            for await state in holder.viewModel.uiState {
                uiState = state
            }
        }
    }
}

private struct StationDiscoveryRow: View {
    let item: DiscoveredStationItem
    let isImporting: Bool
    let onImport: () -> Void
    let onFavoriteExisting: (String) -> Void

    var body: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(item.station.name)
                    .font(.headline)
                Text("\(item.station.region) • \(item.station.subtitle)")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Spacer()
            actionView
        }
        .padding(.vertical, 2)
    }

    @ViewBuilder
    private var actionView: some View {
        if item.isAlreadySaved && item.isFavorite {
            Label("Favorite", systemImage: "checkmark.circle.fill")
                .font(.caption.bold())
                .foregroundStyle(.green)
        } else if item.isAlreadySaved, let savedId = item.savedSpotId {
            Button {
                onFavoriteExisting(savedId)
            } label: {
                Label("Favorite", systemImage: "star")
            }
            .buttonStyle(.bordered)
        } else if isImporting {
            ProgressView()
        } else {
            Button("Add", action: onImport)
                .buttonStyle(.bordered)
        }
    }
}
