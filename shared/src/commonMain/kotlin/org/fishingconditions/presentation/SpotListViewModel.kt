package org.fishingconditions.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.domain.model.SpotWithConditions
import org.fishingconditions.domain.model.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

enum class SpotFilterMode {
    FAVORITES,
    ALL,
    REGION
}

data class SpotListUiState(
    val allSpots: List<SpotWithConditions> = emptyList(),
    val filteredSpots: List<SpotWithConditions> = emptyList(),
    val availableRegions: List<String> = emptyList(),
    val filterMode: SpotFilterMode = SpotFilterMode.FAVORITES,
    val selectedRegion: String? = null,
    val searchQuery: String = "",
    val favoriteCount: Int = 0,
    val preferences: UserPreferences = UserPreferences(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorBanner: String? = null
)

class SpotListViewModel(
    private val repository: FishingRepository
) : ViewModel() {

    private val filterMode = MutableStateFlow(SpotFilterMode.FAVORITES)
    private val selectedRegion = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")
    private val isRefreshing = MutableStateFlow(false)
    private val isInitialLoading = MutableStateFlow(true)
    private val errorBanner = MutableStateFlow<String?>(null)

    private val _uiState = MutableStateFlow(SpotListUiState())
    val uiState: StateFlow<SpotListUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.observeSpotsWithCache(),
                repository.observePreferences(),
                filterMode,
                selectedRegion,
                searchQuery,
                isRefreshing,
                errorBanner
            ) { args ->
                @Suppress("UNCHECKED_CAST")
                val spots = args[0] as List<SpotWithConditions>
                val prefs = args[1] as UserPreferences
                val mode = args[2] as SpotFilterMode
                val region = args[3] as String?
                val query = args[4] as String
                val refreshing = args[5] as Boolean
                val error = args[6] as String?

                val regions = spots.map { it.spot.region }.distinct()
                val resolvedRegion = if (mode == SpotFilterMode.REGION && region in regions) region else null
                val resolvedMode = if (mode == SpotFilterMode.REGION && resolvedRegion == null) {
                    SpotFilterMode.ALL
                } else {
                    mode
                }

                val baseFiltered = when (resolvedMode) {
                    SpotFilterMode.FAVORITES -> spots.filter { it.spot.isFavorite }
                    SpotFilterMode.ALL -> spots
                    SpotFilterMode.REGION -> spots.filter { it.spot.region == resolvedRegion }
                }

                val q = query.trim()
                val finalFiltered = if (q.isEmpty()) {
                    baseFiltered
                } else {
                    baseFiltered.filter { item ->
                        item.spot.name.contains(q, ignoreCase = true) ||
                            item.spot.region.contains(q, ignoreCase = true) ||
                            item.spot.waterType.displayName.contains(q, ignoreCase = true)
                    }
                }

                SpotListUiState(
                    allSpots = spots,
                    filteredSpots = finalFiltered,
                    availableRegions = regions,
                    filterMode = resolvedMode,
                    selectedRegion = resolvedRegion,
                    searchQuery = query,
                    favoriteCount = spots.count { it.spot.isFavorite },
                    preferences = prefs,
                    isLoading = isInitialLoading.value && spots.isEmpty(),
                    isRefreshing = refreshing,
                    errorBanner = error
                )
            }.collect { state ->
                _uiState.value = state
            }
        }

        viewModelScope.launch {
            repository.ensureSeeded()
            isInitialLoading.value = false
            refreshVisible(force = false)
        }
    }

    fun selectFavorites() {
        filterMode.value = SpotFilterMode.FAVORITES
        selectedRegion.value = null
        refreshVisible(force = false)
    }

    fun selectAll() {
        filterMode.value = SpotFilterMode.ALL
        selectedRegion.value = null
    }

    fun selectRegion(region: String) {
        filterMode.value = SpotFilterMode.REGION
        selectedRegion.value = region
        refreshVisible(force = false)
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun toggleFavorite(spotId: String) {
        val current = _uiState.value.allSpots.firstOrNull { it.spot.id == spotId }?.spot?.isFavorite ?: return
        viewModelScope.launch {
            repository.setFavorite(spotId, !current)
        }
    }

    fun refreshVisible(force: Boolean = true) {
        if (isRefreshing.value) return
        viewModelScope.launch {
            val targetSpots = when (filterMode.value) {
                SpotFilterMode.FAVORITES -> _uiState.value.allSpots.filter { it.spot.isFavorite }
                SpotFilterMode.REGION -> _uiState.value.allSpots.filter { it.spot.region == selectedRegion.value }
                SpotFilterMode.ALL -> _uiState.value.filteredSpots
            }
            val ids = targetSpots.map { it.spot.id }
            if (ids.isEmpty()) return@launch

            isRefreshing.value = true
            errorBanner.value = null
            val results = repository.refreshSpots(ids, force = force)
            val failures = results.count { it.isFailure }
            if (failures > 0 && failures == results.size) {
                errorBanner.value = "Offline or network error — showing cached conditions"
            } else if (failures > 0) {
                errorBanner.value = "$failures spot(s) could not refresh — showing cached data"
            }
            isRefreshing.value = false
        }
    }

    fun refreshAll(force: Boolean = true) {
        refreshVisible(force = force)
    }

    fun deleteSpot(spotId: String) {
        viewModelScope.launch {
            repository.deleteSpot(spotId)
        }
    }

    fun dismissError() {
        errorBanner.value = null
    }
}
