package org.fishingconditions.domain.model

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class DiscoverySource(val label: String) {
    NOAA_TIDES_WA("WA Tides"),
    NOAA_CURRENTS_WA("Puget Currents"),
    USGS_RIVERS_WA("WA Rivers"),
    USGS_RIVERS_ID("ID Rivers"),
    CHS_TIDES_BC("BC / Gulf Tides")
}

data class DiscoveredStation(
    val stationId: String,
    val name: String,
    val source: DiscoverySource,
    val region: String,
    val waterType: WaterType,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val pairedTideStationId: String? = null,
    val pairedCurrentStationId: String? = null,
    val usgsSiteId: String? = null,
    val subtitle: String = ""
)

fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthRadiusKm = 6371.0
    val dLat = (lat2 - lat1) * PI / 180.0
    val dLon = (lon2 - lon1) * PI / 180.0
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(lat1 * PI / 180.0) * cos(lat2 * PI / 180.0) *
        sin(dLon / 2) * sin(dLon / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return earthRadiusKm * c
}
