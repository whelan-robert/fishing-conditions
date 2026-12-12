package org.fishingconditions.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.domain.model.DiscoveredStation
import org.fishingconditions.domain.model.DiscoverySource
import org.fishingconditions.domain.model.SpotWithConditions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class DiscoveredStationItem(
    val station: DiscoveredStation,
    val isAlreadySaved: Boolean
)

data class StationDiscoveryUiState(
    val selectedSource: DiscoverySource = DiscoverySource.NOAA_TIDES_WA,
    val searchQuery: String = "",
    val items: List<DiscoveredStationItem> = emptyList(),
    val totalLoadedCount: Int = 0,
    val isLoading: Boolean = false,
    val importingStationId: String? = null,
    val errorMessage: String? = null,
    val statusBanner: String? = null
)

class StationDiscoveryViewModel(
    private val repository: FishingRepository
) : ViewModel() {

    private val selectedSource = MutableStateFlow(DiscoverySource.NOAA_TIDES_WA)
    private val searchQuery = MutableStateFlow("")
    private val loadedStations = MutableStateFlow<List<DiscoveredStation>>(emptyList())
    private val isLoading = MutableStateFlow(false)
    private val importingStationId = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val statusBanner = MutableStateFlow<String?>(null)

    private val _uiState = MutableStateFlow(StationDiscoveryUiState())
    val uiState: StateFlow<StationDiscoveryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.observeSpotsWithCache(),
                selectedSource,
                searchQuery,
                loadedStations,
                isLoading,
                importingStationId,
                errorMessage,
                statusBanner
            ) { args ->
                @Suppress("UNCHECKED_CAST")
                val savedSpots = args[0] as List<SpotWithConditions>
                val source = args[1] as DiscoverySource
                val query = args[2] as String
                @Suppress("UNCHECKED_CAST")
                val stations = args[3] as List<DiscoveredStation>
                val loading = args[4] as Boolean
                val importing = args[5] as String?
                val error = args[6] as String?
                val banner = args[7] as String?

                val savedIds = savedSpots.map { it.spot.id }.toSet()
                val savedTideIds = savedSpots.mapNotNull { it.spot.noaaTideStationId }.toSet()
                val savedCurrentIds = savedSpots.mapNotNull { it.spot.noaaCurrentStationId }.toSet()
                val savedUsgsIds = savedSpots.mapNotNull { it.spot.usgsSiteId }.toSet()

                val q = query.trim()
                val filtered = if (q.isEmpty()) {
                    stations
                } else {
                    stations.filter { st ->
                        st.name.contains(q, ignoreCase = true) ||
                            st.stationId.contains(q, ignoreCase = true) ||
                            st.region.contains(q, ignoreCase = true)
                    }
                }

                val items = filtered.map { st ->
                    val alreadySaved = when (st.source) {
                        DiscoverySource.NOAA_TIDES_WA ->
                            "noaa-tide-${st.stationId}" in savedIds || st.stationId in savedTideIds
                        DiscoverySource.NOAA_CURRENTS_WA ->
                            "noaa-curr-${st.stationId}" in savedIds || st.stationId in savedCurrentIds
                        DiscoverySource.USGS_RIVERS_WA, DiscoverySource.USGS_RIVERS_ID ->
                            "usgs-${st.stationId}" in savedIds || st.stationId in savedUsgsIds
                        DiscoverySource.CHS_TIDES_BC ->
                            "chs-tide-${st.stationId.removePrefix("CHS:")}" in savedIds || st.stationId in savedTideIds
                    }
                    DiscoveredStationItem(station = st, isAlreadySaved = alreadySaved)
                }

                StationDiscoveryUiState(
                    selectedSource = source,
                    searchQuery = query,
                    items = items,
                    totalLoadedCount = stations.size,
                    isLoading = loading,
                    importingStationId = importing,
                    errorMessage = error,
                    statusBanner = banner
                )
            }.collect { state ->
                _uiState.value = state
            }
        }

        loadSource(DiscoverySource.NOAA_TIDES_WA, forceRefresh = false)
    }

    fun selectSource(source: DiscoverySource) {
        if (selectedSource.value == source && loadedStations.value.isNotEmpty()) return
        selectedSource.value = source
        loadSource(source, forceRefresh = false)
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun refreshCurrentSource() {
        loadSource(selectedSource.value, forceRefresh = true)
    }

    fun importStation(station: DiscoveredStation) {
        if (importingStationId.value != null) return
        viewModelScope.launch {
            importingStationId.value = station.stationId
            runCatching {
                repository.importDiscoveredStation(station, addToFavorites = true)
            }.onSuccess { saved ->
                statusBanner.value = "Added ${saved.name} to Favorites"
            }.onFailure { err ->
                errorMessage.value = err.message ?: "Failed to import ${station.name}"
            }
            importingStationId.value = null
        }
    }

    fun clearStatusBanner() {
        statusBanner.value = null
    }

    private fun loadSource(source: DiscoverySource, forceRefresh: Boolean) {
        viewModelScope.launch {
            isLoading.value = true
            errorMessage.value = null
            repository.discoverStations(source, forceRefresh = forceRefresh)
                .onSuccess { list ->
                    if (selectedSource.value == source) {
                        loadedStations.value = list
                    }
                }
                .onFailure { err ->
                    if (selectedSource.value == source) {
                        loadedStations.value = emptyList()
                        errorMessage.value = err.message ?: "Unable to load ${source.label} directory"
                    }
                }
            isLoading.value = false
        }
    }
}
