package org.fishingconditions.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.domain.model.CompassArc
import org.fishingconditions.domain.model.FishingSpot
import org.fishingconditions.domain.model.SpotRules
import org.fishingconditions.domain.model.WaterType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlin.math.abs
import kotlin.math.round

data class EditSpotUiState(
    val isEditing: Boolean = false,
    val isFavorite: Boolean = true,
    val name: String = "",
    val region: String = "Puget Sound",
    val waterType: WaterType = WaterType.SALTWATER_INSHORE,
    val latitudeText: String = "47.602",
    val longitudeText: String = "-122.358",
    val timeZoneId: String = "America/Los_Angeles",
    val noaaTideStationId: String = "",
    val noaaCurrentStationId: String = "",
    val usgsSiteId: String = "",
    val harmonicStationKey: String = "",
    val maxWindKnotsText: String = "15",
    val maxWaveFeetText: String = "3.5",
    val maxCurrentKnotsText: String = "2.5",
    val warnWindAgainstTide: Boolean = true,
    val minRiverCfsText: String = "",
    val maxRiverCfsText: String = "",
    val exposedArcStartText: String = "",
    val exposedArcEndText: String = "",
    val notes: String = "",
    val validationError: String? = null,
    val isSaving: Boolean = false,
    val savedSuccess: Boolean = false,
    val isAutoPairing: Boolean = false,
    val autoPairingMessage: String? = null,
    val savedSpotId: String? = null
)

class EditSpotViewModel(
    private val repository: FishingRepository,
    private val existingSpotId: String? = null,
    private val clock: Clock = Clock.System
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditSpotUiState(isEditing = existingSpotId != null))
    val uiState: StateFlow<EditSpotUiState> = _uiState.asStateFlow()

    private var originalSortOrder: Int = 100
    private var appliedPinKey: String? = null

    init {
        if (existingSpotId != null) {
            viewModelScope.launch {
                val spot = repository.getSpot(existingSpotId) ?: return@launch
                originalSortOrder = spot.sortOrder
                val firstArc = spot.rules.exposedWindArcs.firstOrNull()
                _uiState.update {
                    it.copy(
                        isEditing = true,
                        isFavorite = spot.isFavorite,
                        name = spot.name,
                        region = spot.region,
                        waterType = spot.waterType,
                        latitudeText = spot.latitude.toString(),
                        longitudeText = spot.longitude.toString(),
                        timeZoneId = spot.timeZoneId,
                        noaaTideStationId = spot.noaaTideStationId.orEmpty(),
                        noaaCurrentStationId = spot.noaaCurrentStationId.orEmpty(),
                        usgsSiteId = spot.usgsSiteId.orEmpty(),
                        harmonicStationKey = spot.harmonicStationKey.orEmpty(),
                        maxWindKnotsText = spot.rules.maxWindKnots.toInt().toString(),
                        maxWaveFeetText = spot.rules.maxWaveFeet?.toString().orEmpty(),
                        maxCurrentKnotsText = spot.rules.maxCurrentKnots?.toString().orEmpty(),
                        warnWindAgainstTide = spot.rules.warnWindAgainstTide,
                        minRiverCfsText = spot.rules.minRiverCfs?.toInt()?.toString().orEmpty(),
                        maxRiverCfsText = spot.rules.maxRiverCfs?.toInt()?.toString().orEmpty(),
                        exposedArcStartText = firstArc?.startDeg?.toString().orEmpty(),
                        exposedArcEndText = firstArc?.endDeg?.toString().orEmpty(),
                        notes = spot.notes
                    )
                }
            }
        }
    }

    fun updateIsFavorite(v: Boolean) = _uiState.update { it.copy(isFavorite = v) }
    fun updateName(v: String) = _uiState.update { it.copy(name = v, validationError = null) }
    fun updateRegion(v: String) = _uiState.update { it.copy(region = v, validationError = null) }
    fun updateWaterType(v: WaterType) = _uiState.update {
        it.copy(
            waterType = v,
            warnWindAgainstTide = v == WaterType.SALTWATER_INSHORE
        )
    }
    fun updateLatitude(v: String) = _uiState.update { it.copy(latitudeText = v, validationError = null) }
    fun updateLongitude(v: String) = _uiState.update { it.copy(longitudeText = v, validationError = null) }
    fun updateTimeZone(v: String) = _uiState.update { it.copy(timeZoneId = v) }
    fun updateNoaaTideStation(v: String) = _uiState.update { it.copy(noaaTideStationId = v) }
    fun updateNoaaCurrentStation(v: String) = _uiState.update { it.copy(noaaCurrentStationId = v) }
    fun updateUsgsSite(v: String) = _uiState.update { it.copy(usgsSiteId = v) }
    fun updateHarmonicKey(v: String) = _uiState.update { it.copy(harmonicStationKey = v) }
    fun updateMaxWind(v: String) = _uiState.update { it.copy(maxWindKnotsText = v) }
    fun updateMaxWave(v: String) = _uiState.update { it.copy(maxWaveFeetText = v) }
    fun updateMaxCurrent(v: String) = _uiState.update { it.copy(maxCurrentKnotsText = v) }
    fun updateWarnWindAgainstTide(v: Boolean) = _uiState.update { it.copy(warnWindAgainstTide = v) }
    fun updateMinRiverCfs(v: String) = _uiState.update { it.copy(minRiverCfsText = v) }
    fun updateMaxRiverCfs(v: String) = _uiState.update { it.copy(maxRiverCfsText = v) }
    fun updateExposedArcStart(v: String) = _uiState.update { it.copy(exposedArcStartText = v) }
    fun updateExposedArcEnd(v: String) = _uiState.update { it.copy(exposedArcEndText = v) }
    fun updateNotes(v: String) = _uiState.update { it.copy(notes = v) }

    fun applyDroppedPin(latitude: Double, longitude: Double) {
        if (existingSpotId != null) return
        val latStr = formatCoord5(latitude)
        val lonStr = formatCoord5(longitude)
        val key = "$latStr,$lonStr"
        if (appliedPinKey == key) return
        appliedPinKey = key

        _uiState.update {
            it.copy(
                latitudeText = latStr,
                longitudeText = lonStr,
                validationError = null
            )
        }
        runAutoPairing(latitude, longitude, applyRegionAndWaterType = true)
    }

    fun autoPairNearestStations() {
        val state = _uiState.value
        val lat = state.latitudeText.trim().toDoubleOrNull()
        val lon = state.longitudeText.trim().toDoubleOrNull()
        if (lat == null || lat !in -90.0..90.0 || lon == null || lon !in -180.0..180.0) {
            _uiState.update {
                it.copy(validationError = "Enter valid coordinates before auto-pairing")
            }
            return
        }
        runAutoPairing(lat, lon, applyRegionAndWaterType = !state.isEditing)
    }

    private fun runAutoPairing(
        latitude: Double,
        longitude: Double,
        applyRegionAndWaterType: Boolean
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAutoPairing = true,
                    autoPairingMessage = "Finding nearest NOAA & USGS stations..."
                )
            }
            val pairing = repository.resolvePinPairing(latitude, longitude)
            _uiState.update { current ->
                val resolvedWaterType = if (applyRegionAndWaterType) pairing.suggestedWaterType else current.waterType
                val defaultMaxWind = when (resolvedWaterType) {
                    WaterType.SALTWATER_INSHORE -> "14"
                    WaterType.SALTWATER_OFFSHORE -> "15"
                    WaterType.RIVER -> "18"
                    WaterType.LAKE -> "14"
                }
                val defaultMaxWave = when (resolvedWaterType) {
                    WaterType.SALTWATER_INSHORE -> "3.5"
                    WaterType.SALTWATER_OFFSHORE -> "6.0"
                    WaterType.RIVER, WaterType.LAKE -> ""
                }
                val defaultMaxCurrent = if (resolvedWaterType == WaterType.SALTWATER_INSHORE) "3.0" else ""

                current.copy(
                    isAutoPairing = false,
                    autoPairingMessage = pairing.summary,
                    region = if (applyRegionAndWaterType) pairing.suggestedRegion else current.region,
                    timeZoneId = if (applyRegionAndWaterType) pairing.suggestedTimeZoneId else current.timeZoneId,
                    waterType = resolvedWaterType,
                    warnWindAgainstTide = if (applyRegionAndWaterType) {
                        resolvedWaterType == WaterType.SALTWATER_INSHORE
                    } else {
                        current.warnWindAgainstTide
                    },
                    maxWindKnotsText = if (applyRegionAndWaterType) defaultMaxWind else current.maxWindKnotsText,
                    maxWaveFeetText = if (applyRegionAndWaterType) defaultMaxWave else current.maxWaveFeetText,
                    maxCurrentKnotsText = if (applyRegionAndWaterType) defaultMaxCurrent else current.maxCurrentKnotsText,
                    noaaTideStationId = pairing.noaaTideStationId.orEmpty(),
                    noaaCurrentStationId = pairing.noaaCurrentStationId.orEmpty(),
                    usgsSiteId = pairing.usgsSiteId.orEmpty(),
                    harmonicStationKey = pairing.harmonicStationKey.orEmpty()
                )
            }
        }
    }

    private fun formatCoord5(value: Double): String {
        val scaled = round(value * 100_000.0).toLong()
        if (scaled == 0L) return "0.00000"
        val sign = if (scaled < 0L) "-" else ""
        val absScaled = abs(scaled)
        val whole = absScaled / 100_000L
        val frac = (absScaled % 100_000L).toString().padStart(5, '0')
        return "$sign$whole.$frac"
    }

    fun save() {
        val state = _uiState.value
        val trimmedName = state.name.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update { it.copy(validationError = "Spot name is required") }
            return
        }
        val lat = state.latitudeText.trim().toDoubleOrNull()
        val lon = state.longitudeText.trim().toDoubleOrNull()
        if (lat == null || lat !in -90.0..90.0 || lon == null || lon !in -180.0..180.0) {
            _uiState.update { it.copy(validationError = "Enter valid latitude (-90..90) and longitude (-180..180)") }
            return
        }

        val maxWind = state.maxWindKnotsText.trim().toDoubleOrNull() ?: 15.0
        val maxWave = state.maxWaveFeetText.trim().toDoubleOrNull()
        val maxCurrent = state.maxCurrentKnotsText.trim().toDoubleOrNull()
        val minCfs = state.minRiverCfsText.trim().toDoubleOrNull()
        val maxCfs = state.maxRiverCfsText.trim().toDoubleOrNull()
        val arcStart = state.exposedArcStartText.trim().toIntOrNull()
        val arcEnd = state.exposedArcEndText.trim().toIntOrNull()
        val arcs = if (arcStart != null && arcEnd != null) {
            listOf(CompassArc(arcStart, arcEnd))
        } else {
            emptyList()
        }

        val spotId = existingSpotId ?: "spot-${clock.now().toEpochMilliseconds()}"
        val spot = FishingSpot(
            id = spotId,
            name = trimmedName,
            region = state.region.trim().ifEmpty { "Custom" },
            waterType = state.waterType,
            latitude = lat,
            longitude = lon,
            timeZoneId = state.timeZoneId.trim().ifEmpty { "America/Los_Angeles" },
            noaaTideStationId = state.noaaTideStationId.trim().takeIf { it.isNotEmpty() },
            noaaCurrentStationId = state.noaaCurrentStationId.trim().takeIf { it.isNotEmpty() },
            usgsSiteId = state.usgsSiteId.trim().takeIf { it.isNotEmpty() },
            harmonicStationKey = state.harmonicStationKey.trim().takeIf { it.isNotEmpty() },
            rules = SpotRules(
                maxWindKnots = maxWind,
                exposedWindArcs = arcs,
                maxWaveFeet = maxWave,
                maxCurrentKnots = maxCurrent,
                warnWindAgainstTide = state.warnWindAgainstTide,
                minRiverCfs = minCfs,
                maxRiverCfs = maxCfs
            ),
            notes = state.notes.trim(),
            sortOrder = originalSortOrder,
            isFavorite = state.isFavorite
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            repository.saveSpot(spot)
            repository.refreshSpot(spot.id, force = true)
            _uiState.update { it.copy(isSaving = false, savedSuccess = true, savedSpotId = spot.id) }
        }
    }
}
