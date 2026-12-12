package org.fishingconditions.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class WaterType(val displayName: String) {
    SALTWATER_INSHORE("Saltwater Inshore"),
    SALTWATER_OFFSHORE("Saltwater Offshore"),
    RIVER("River / Stream"),
    LAKE("Freshwater Lake")
}

/**
 * Compass bearing range in degrees [0, 360).
 * Supports wrap-around arcs such as startDeg = 315, endDeg = 45 (NW through N to NE).
 */
@Serializable
data class CompassArc(
    val startDeg: Int,
    val endDeg: Int
) {
    fun contains(degree: Int): Boolean {
        val norm = ((degree % 360) + 360) % 360
        val start = ((startDeg % 360) + 360) % 360
        val end = ((endDeg % 360) + 360) % 360
        return if (start <= end) {
            norm in start..end
        } else {
            norm >= start || norm <= end
        }
    }
}

@Serializable
data class SpotRules(
    val maxWindKnots: Double = 15.0,
    val exposedWindArcs: List<CompassArc> = emptyList(),
    val maxWaveFeet: Double? = null,
    val maxCurrentKnots: Double? = null,
    val warnWindAgainstTide: Boolean = true,
    val minRiverCfs: Double? = null,
    val maxRiverCfs: Double? = null
)

@Serializable
data class FishingSpot(
    val id: String,
    val name: String,
    val region: String,
    val waterType: WaterType,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val noaaTideStationId: String? = null,
    val noaaCurrentStationId: String? = null,
    val usgsSiteId: String? = null,
    val harmonicStationKey: String? = null,
    val rules: SpotRules = SpotRules(),
    val notes: String = "",
    val sortOrder: Int = 0,
    val isFavorite: Boolean = false
) {
    val isSaltwater: Boolean
        get() = waterType == WaterType.SALTWATER_INSHORE || waterType == WaterType.SALTWATER_OFFSHORE
}
