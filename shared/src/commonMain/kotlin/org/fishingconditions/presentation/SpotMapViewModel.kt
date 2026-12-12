package org.fishingconditions.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.domain.model.DroppedPin
import org.fishingconditions.domain.model.SpotWithConditions
import org.fishingconditions.domain.model.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class MapCameraTarget(
    val latitude: Double,
    val longitude: Double,
    val zoom: Double,
    val version: Int
)

data class SpotMapUiState(
    val allSpots: List<SpotWithConditions> = emptyList(),
    val visibleSpots: List<SpotWithConditions> = emptyList(),
    val availableRegions: List<String> = emptyList(),
    val filterMode: SpotFilterMode = SpotFilterMode.ALL,
    val selectedRegion: String? = null,
    val favoriteCount: Int = 0,
    val focusedSpotId: String? = null,
    val focusedSpot: SpotWithConditions? = null,
    val preferences: UserPreferences = UserPreferences(),
    val cameraTarget: MapCameraTarget? = null,
    val droppedPin: DroppedPin? = null
)

class SpotMapViewModel(
    private val repository: FishingRepository,
    initialSpotId: String? = null
) : ViewModel() {

    private val filterMode = MutableStateFlow(SpotFilterMode.ALL)
    private val selectedRegion = MutableStateFlow<String?>(null)
    private val focusedSpotId = MutableStateFlow(initialSpotId)
    private val cameraTarget = MutableStateFlow<MapCameraTarget?>(null)
    private val droppedPin = MutableStateFlow<DroppedPin?>(null)
    private var cameraVersion = 0
    private var initialCameraApplied = false

    private val _uiState = MutableStateFlow(SpotMapUiState(focusedSpotId = initialSpotId))
    val uiState: StateFlow<SpotMapUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.observeSpotsWithCache(),
                repository.observePreferences(),
                filterMode,
                selectedRegion,
                focusedSpotId,
                cameraTarget,
                droppedPin
            ) { args ->
                @Suppress("UNCHECKED_CAST")
                val allSpots = args[0] as List<SpotWithConditions>
                val prefs = args[1] as UserPreferences
                val mode = args[2] as SpotFilterMode
                val region = args[3] as String?
                val focusedId = args[4] as String?
                val camera = args[5] as MapCameraTarget?
                val activeDroppedPin = args[6] as DroppedPin?

                val regions = allSpots.map { it.spot.region }.distinct()
                val resolvedRegion = if (mode == SpotFilterMode.REGION && region in regions) region else null
                val resolvedMode = if (mode == SpotFilterMode.REGION && resolvedRegion == null) {
                    SpotFilterMode.ALL
                } else {
                    mode
                }

                val visible = when (resolvedMode) {
                    SpotFilterMode.ALL -> allSpots
                    SpotFilterMode.FAVORITES -> allSpots.filter { it.spot.isFavorite }
                    SpotFilterMode.REGION -> allSpots.filter { it.spot.region == resolvedRegion }
                }

                val focused = allSpots.firstOrNull { it.spot.id == focusedId }
                    ?: visible.firstOrNull()

                if (!initialCameraApplied && allSpots.isNotEmpty()) {
                    initialCameraApplied = true
                    val target = if (initialSpotId != null) {
                        val s = allSpots.firstOrNull { it.spot.id == initialSpotId }?.spot
                        if (s != null) {
                            MapCameraTarget(s.latitude, s.longitude, zoom = 10.5, version = ++cameraVersion)
                        } else {
                            MapCameraTarget(47.7, -122.4, zoom = 8.5, version = ++cameraVersion)
                        }
                    } else {
                        val fav = allSpots.firstOrNull { it.spot.isFavorite }?.spot
                        if (fav != null) {
                            focusedSpotId.value = fav.id
                            MapCameraTarget(fav.latitude, fav.longitude, zoom = 8.5, version = ++cameraVersion)
                        } else {
                            MapCameraTarget(47.7, -122.4, zoom = 8.5, version = ++cameraVersion)
                        }
                    }
                    cameraTarget.value = target
                }

                SpotMapUiState(
                    allSpots = allSpots,
                    visibleSpots = visible,
                    availableRegions = regions,
                    filterMode = resolvedMode,
                    selectedRegion = resolvedRegion,
                    favoriteCount = allSpots.count { it.spot.isFavorite },
                    focusedSpotId = focused?.spot?.id,
                    focusedSpot = focused,
                    preferences = prefs,
                    cameraTarget = cameraTarget.value ?: camera,
                    droppedPin = activeDroppedPin
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun selectAll() {
        filterMode.value = SpotFilterMode.ALL
        selectedRegion.value = null
    }

    fun selectFavorites() {
        filterMode.value = SpotFilterMode.FAVORITES
        selectedRegion.value = null
        val favs = _uiState.value.allSpots.filter { it.spot.isFavorite }
        val currentFocused = favs.firstOrNull { it.spot.id == focusedSpotId.value } ?: favs.firstOrNull()
        if (currentFocused != null) {
            focusedSpotId.value = currentFocused.spot.id
            val multiRegion = favs.map { it.spot.region }.distinct().size > 1
            val zoom = if (multiRegion) 7.5 else 9.5
            cameraTarget.value = MapCameraTarget(
                latitude = currentFocused.spot.latitude,
                longitude = currentFocused.spot.longitude,
                zoom = zoom,
                version = ++cameraVersion
            )
        }
    }

    fun selectRegion(region: String) {
        filterMode.value = SpotFilterMode.REGION
        selectedRegion.value = region
        val regionSpots = _uiState.value.allSpots.filter { it.spot.region == region }
        if (regionSpots.isNotEmpty()) {
            val avgLat = regionSpots.map { it.spot.latitude }.average()
            val avgLon = regionSpots.map { it.spot.longitude }.average()
            if (regionSpots.none { it.spot.id == focusedSpotId.value }) {
                focusedSpotId.value = regionSpots.first().spot.id
            }
            val zoom = when (region) {
                "Puget Sound" -> 9.0
                "Cabo San Lucas" -> 8.5
                else -> 7.0
            }
            cameraTarget.value = MapCameraTarget(
                latitude = avgLat,
                longitude = avgLon,
                zoom = zoom,
                version = ++cameraVersion
            )
        }
    }

    fun selectSpot(spotId: String) {
        val spot = _uiState.value.allSpots.firstOrNull { it.spot.id == spotId }?.spot ?: return
        droppedPin.value = null
        focusedSpotId.value = spot.id
        cameraTarget.value = MapCameraTarget(
            latitude = spot.latitude,
            longitude = spot.longitude,
            zoom = 10.5,
            version = ++cameraVersion
        )
    }

    fun dropPin(latitude: Double, longitude: Double) {
        droppedPin.value = DroppedPin(
            latitude = latitude.coerceIn(-85.0, 85.0),
            longitude = longitude.coerceIn(-180.0, 180.0)
        )
    }

    fun clearDroppedPin() {
        droppedPin.value = null
    }

    fun recenterOnFocused() {
        val spot = _uiState.value.focusedSpot?.spot ?: return
        cameraTarget.value = MapCameraTarget(
            latitude = spot.latitude,
            longitude = spot.longitude,
            zoom = 10.5,
            version = ++cameraVersion
        )
    }

    fun toggleFavorite(spotId: String) {
        val current = _uiState.value.allSpots.firstOrNull { it.spot.id == spotId }?.spot?.isFavorite ?: return
        viewModelScope.launch {
            repository.setFavorite(spotId, !current)
        }
    }
}
