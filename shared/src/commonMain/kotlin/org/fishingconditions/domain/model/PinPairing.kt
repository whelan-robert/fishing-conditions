package org.fishingconditions.domain.model

import kotlin.math.round

data class DroppedPin(
    val latitude: Double,
    val longitude: Double
)

data class PinStationPairing(
    val latitude: Double,
    val longitude: Double,
    val suggestedRegion: String,
    val suggestedTimeZoneId: String,
    val suggestedWaterType: WaterType,
    val noaaTideStationId: String? = null,
    val noaaTideStationName: String? = null,
    val noaaTideDistanceKm: Double? = null,
    val noaaCurrentStationId: String? = null,
    val noaaCurrentStationName: String? = null,
    val noaaCurrentDistanceKm: Double? = null,
    val usgsSiteId: String? = null,
    val usgsSiteName: String? = null,
    val usgsDistanceKm: Double? = null,
    val harmonicStationKey: String? = null,
    val summary: String
)

object PinStationMatcher {

    private const val MAX_TIDE_KM = 40.0
    private const val MAX_CURRENT_KM = 25.0
    private const val MAX_RIVER_KM = 20.0
    private const val MAX_HARMONIC_KM = 120.0

    private data class HarmonicAnchor(
        val key: String,
        val latitude: Double,
        val longitude: Double
    )

    private val harmonicAnchors = listOf(
        HarmonicAnchor("cabo_san_lucas", 22.88, -109.90),
        HarmonicAnchor("san_jose_del_cabo", 23.05, -109.68),
        HarmonicAnchor("east_cape", 23.68, -109.69),
        HarmonicAnchor("la_paz", 24.16, -110.32),
        HarmonicAnchor("magdalena_bay", 24.79, -112.11),
        HarmonicAnchor("loreto", 26.01, -111.34)
    )

    data class RegionSuggestion(
        val region: String,
        val timeZoneId: String,
        val defaultWaterType: WaterType
    )

    private data class CandidateMatch(
        val id: String,
        val name: String,
        val distanceKm: Double
    )

    fun inferRegion(latitude: Double, longitude: Double): RegionSuggestion = when {
        latitude in 48.35..49.7 && longitude in -124.5..-122.4 &&
            (latitude >= 49.0 || (latitude >= 48.35 && longitude <= -123.22)) ->
            RegionSuggestion("BC / Gulf Islands", "America/Vancouver", WaterType.SALTWATER_INSHORE)
        latitude in 46.9..49.05 && longitude in -124.2..-122.05 ->
            RegionSuggestion("Puget Sound", "America/Los_Angeles", WaterType.SALTWATER_INSHORE)
        latitude in 46.1..48.6 && longitude in -125.5..-124.2 ->
            RegionSuggestion("Washington", "America/Los_Angeles", WaterType.SALTWATER_OFFSHORE)
        latitude in 22.4..26.8 && longitude in -113.0..-109.0 ->
            RegionSuggestion("Cabo San Lucas", "America/Mazatlan", WaterType.SALTWATER_OFFSHORE)
        latitude in 41.9..49.1 && longitude in -117.25..-111.0 -> {
            val tz = if (longitude < -116.0 && latitude > 45.4) "America/Los_Angeles" else "America/Boise"
            RegionSuggestion("Idaho", tz, WaterType.RIVER)
        }
        latitude in 45.5..49.1 && longitude in -124.9..-116.9 ->
            RegionSuggestion("Washington", "America/Los_Angeles", WaterType.RIVER)
        else ->
            RegionSuggestion("Custom", "America/Los_Angeles", WaterType.SALTWATER_INSHORE)
    }

    fun matchHarmonicKey(latitude: Double, longitude: Double): String? {
        val nearest = harmonicAnchors
            .map { it to haversineKm(latitude, longitude, it.latitude, it.longitude) }
            .filter { it.second <= MAX_HARMONIC_KM }
            .minByOrNull { it.second }
        return nearest?.first?.key
    }

    fun pairStations(
        latitude: Double,
        longitude: Double,
        tideCandidates: List<DiscoveredStation>,
        currentCandidates: List<DiscoveredStation>,
        riverCandidates: List<DiscoveredStation>,
        fallbackSpots: List<FishingSpot> = emptyList()
    ): PinStationPairing {
        val region = inferRegion(latitude, longitude)
        val harmonicKey = matchHarmonicKey(latitude, longitude)

        val nearestTide = findNearest(
            latitude = latitude,
            longitude = longitude,
            maxDistanceKm = MAX_TIDE_KM,
            candidates = tideCandidates,
            candidateId = { it.pairedTideStationId ?: it.stationId },
            fallbackSpots = fallbackSpots,
            fallbackId = { it.noaaTideStationId }
        )

        val nearestCurrent = findNearest(
            latitude = latitude,
            longitude = longitude,
            maxDistanceKm = MAX_CURRENT_KM,
            candidates = currentCandidates,
            candidateId = { it.pairedCurrentStationId ?: it.stationId },
            fallbackSpots = fallbackSpots,
            fallbackId = { it.noaaCurrentStationId }
        )

        val nearestRiver = findNearest(
            latitude = latitude,
            longitude = longitude,
            maxDistanceKm = MAX_RIVER_KM,
            candidates = riverCandidates,
            candidateId = { it.usgsSiteId ?: it.stationId },
            fallbackSpots = fallbackSpots,
            fallbackId = { it.usgsSiteId }
        )

        val resolvedWaterType = when {
            harmonicKey != null -> WaterType.SALTWATER_OFFSHORE
            region.defaultWaterType == WaterType.RIVER -> {
                if (nearestRiver == null && nearestTide != null) WaterType.SALTWATER_INSHORE else WaterType.RIVER
            }
            nearestRiver != null && (
                nearestTide == null ||
                    (nearestRiver.distanceKm <= 3.0 && nearestRiver.distanceKm < nearestTide.distanceKm)
                ) -> WaterType.RIVER
            else -> region.defaultWaterType
        }

        val isRiver = resolvedWaterType == WaterType.RIVER
        val summary = buildSummary(
            isRiver = isRiver,
            nearestTide = nearestTide,
            nearestCurrent = nearestCurrent,
            nearestRiver = nearestRiver,
            harmonicKey = harmonicKey
        )

        return PinStationPairing(
            latitude = latitude,
            longitude = longitude,
            suggestedRegion = region.region,
            suggestedTimeZoneId = region.timeZoneId,
            suggestedWaterType = resolvedWaterType,
            noaaTideStationId = if (isRiver) null else nearestTide?.id,
            noaaTideStationName = if (isRiver) null else nearestTide?.name,
            noaaTideDistanceKm = if (isRiver) null else nearestTide?.distanceKm,
            noaaCurrentStationId = if (isRiver) null else nearestCurrent?.id,
            noaaCurrentStationName = if (isRiver) null else nearestCurrent?.name,
            noaaCurrentDistanceKm = if (isRiver) null else nearestCurrent?.distanceKm,
            usgsSiteId = if (isRiver) nearestRiver?.id else null,
            usgsSiteName = if (isRiver) nearestRiver?.name else null,
            usgsDistanceKm = if (isRiver) nearestRiver?.distanceKm else null,
            harmonicStationKey = if (isRiver) null else harmonicKey,
            summary = summary
        )
    }

    private fun findNearest(
        latitude: Double,
        longitude: Double,
        maxDistanceKm: Double,
        candidates: List<DiscoveredStation>,
        candidateId: (DiscoveredStation) -> String?,
        fallbackSpots: List<FishingSpot>,
        fallbackId: (FishingSpot) -> String?
    ): CandidateMatch? {
        val fromDiscovered = candidates
            .mapNotNull { station ->
                val id = candidateId(station)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val dist = haversineKm(latitude, longitude, station.latitude, station.longitude)
                if (dist <= maxDistanceKm) CandidateMatch(id, station.name, dist) else null
            }
            .minByOrNull { it.distanceKm }

        if (fromDiscovered != null) return fromDiscovered

        return fallbackSpots
            .mapNotNull { spot ->
                val id = fallbackId(spot)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val dist = haversineKm(latitude, longitude, spot.latitude, spot.longitude)
                if (dist <= maxDistanceKm) CandidateMatch(id, spot.name, dist) else null
            }
            .minByOrNull { it.distanceKm }
    }

    private fun buildSummary(
        isRiver: Boolean,
        nearestTide: CandidateMatch?,
        nearestCurrent: CandidateMatch?,
        nearestRiver: CandidateMatch?,
        harmonicKey: String?
    ): String {
        val parts = mutableListOf<String>()
        if (isRiver) {
            if (nearestRiver != null) {
                parts += "USGS ${nearestRiver.id} (${formatKm(nearestRiver.distanceKm)})"
            }
        } else {
            if (nearestTide != null) {
                parts += "Tide ${nearestTide.id} (${formatKm(nearestTide.distanceKm)})"
            }
            if (nearestCurrent != null) {
                parts += "Current ${nearestCurrent.id} (${formatKm(nearestCurrent.distanceKm)})"
            }
            if (harmonicKey != null) {
                parts += "Offline Harmonic ($harmonicKey)"
            }
        }
        return if (parts.isEmpty()) {
            "No nearby NOAA/USGS station in range — weather & marine forecast ready"
        } else {
            "Auto-paired: ${parts.joinToString(" • ")}"
        }
    }

    private fun formatKm(distanceKm: Double): String {
        val tenths = round(distanceKm * 10.0).toInt()
        return "${tenths / 10}.${tenths % 10} km"
    }
}
