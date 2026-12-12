package org.fishingconditions.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.domain.model.FishingSpot
import org.fishingconditions.domain.model.SpotConditionsSnapshot
import org.fishingconditions.domain.model.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock

data class SpotDetailUiState(
    val spot: FishingSpot? = null,
    val snapshot: SpotConditionsSnapshot? = null,
    val selectedDayIndex: Int = 0,
    val preferences: UserPreferences = UserPreferences(),
    val isRefreshing: Boolean = false,
    val isOfflineStale: Boolean = false,
    val errorBanner: String? = null
)

class SpotDetailViewModel(
    private val repository: FishingRepository,
    private val spotId: String,
    private val clock: Clock = Clock.System
) : ViewModel() {

    private val selectedDayIndex = MutableStateFlow(0)
    private val isRefreshing = MutableStateFlow(false)
    private val errorBanner = MutableStateFlow<String?>(null)

    private val _uiState = MutableStateFlow(SpotDetailUiState())
    val uiState: StateFlow<SpotDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.observeSpotDetail(spotId),
                repository.observePreferences(),
                selectedDayIndex,
                isRefreshing,
                errorBanner
            ) { detail, prefs, dayIdx, refreshing, error ->
                val snapshot = detail?.snapshot
                val nowMs = clock.now().toEpochMilliseconds()
                val stale = snapshot != null && (nowMs - snapshot.fetchedAtEpochMs) > 60 * 60_000L
                val maxDay = ((snapshot?.astronomy?.size ?: 1) - 1).coerceAtLeast(0)
                SpotDetailUiState(
                    spot = detail?.spot,
                    snapshot = snapshot,
                    selectedDayIndex = dayIdx.coerceIn(0, maxDay),
                    preferences = prefs,
                    isRefreshing = refreshing,
                    isOfflineStale = stale,
                    errorBanner = error
                )
            }.collect { state ->
                _uiState.value = state
            }
        }

        refresh(force = false)
    }

    fun selectDay(index: Int) {
        selectedDayIndex.value = index.coerceAtLeast(0)
    }

    fun toggleFavorite() {
        val current = _uiState.value.spot?.isFavorite ?: return
        viewModelScope.launch {
            repository.setFavorite(spotId, !current)
        }
    }

    fun refresh(force: Boolean = true) {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            errorBanner.value = null
            val res = repository.refreshSpot(spotId, force = force)
            res.onFailure { err ->
                errorBanner.value = err.message ?: "Unable to refresh — showing cached data"
            }
            isRefreshing.value = false
        }
    }

    fun dismissError() {
        errorBanner.value = null
    }
}
