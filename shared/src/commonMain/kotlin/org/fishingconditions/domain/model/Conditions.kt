package org.fishingconditions.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class ConditionRating(val label: String) {
    GOOD("Go"),
    FAIR("Caution"),
    POOR("No-Go")
}

@Serializable
enum class PressureTrend(val label: String, val symbol: String) {
    RISING_FAST("Rising Fast", "↑↑"),
    RISING("Rising", "↑"),
    STEADY("Steady", "→"),
    FALLING("Falling", "↓"),
    FALLING_FAST("Falling Fast", "↓↓")
}

@Serializable
enum class TideState(val label: String) {
    RISING("Incoming"),
    FALLING("Outgoing"),
    SLACK("Slack")
}

@Serializable
enum class CurrentType(val label: String) {
    FLOOD("Flood"),
    EBB("Ebb"),
    SLACK("Slack")
}

@Serializable
enum class RiverTrend(val label: String, val symbol: String) {
    RISING_FAST("Rising Fast", "↑↑"),
    RISING("Rising", "↑"),
    STEADY("Steady", "→"),
    FALLING("Falling", "↓")
}

@Serializable
data class HourlyWeatherPoint(
    val epochMs: Long,
    val tempF: Double,
    val feelsLikeF: Double,
    val windKnots: Double,
    val windGustKnots: Double,
    val windDirectionDeg: Int,
    val precipProbPct: Int,
    val precipInches: Double,
    val cloudCoverPct: Int,
    val pressureHpa: Double,
    val weatherCode: Int,
    val relativeHumidityPct: Int? = null,
    val dewPointF: Double? = null,
    val uvIndex: Double? = null,
    val visibilityMiles: Double? = null
)

@Serializable
data class HourlyMarinePoint(
    val epochMs: Long,
    val waveHeightFt: Double?,
    val wavePeriodSec: Double?,
    val waveDirectionDeg: Int?,
    val swellHeightFt: Double?,
    val swellPeriodSec: Double?,
    val swellDirectionDeg: Int?,
    val seaSurfaceTempF: Double?
)

@Serializable
data class TidePoint(
    val epochMs: Long,
    val heightFt: Double
)

@Serializable
data class TideExtreme(
    val epochMs: Long,
    val heightFt: Double,
    val isHigh: Boolean
)

@Serializable
data class TideForecast(
    val stationName: String,
    val source: String,
    val hourlyPoints: List<TidePoint>,
    val extremes: List<TideExtreme>
)

@Serializable
data class CurrentEvent(
    val epochMs: Long,
    val type: CurrentType,
    val speedKnots: Double,
    val directionDeg: Int?
)

@Serializable
data class CurrentForecast(
    val stationName: String,
    val events: List<CurrentEvent>
)

@Serializable
data class RiverReading(
    val epochMs: Long,
    val dischargeCfs: Double?,
    val gageHeightFt: Double?,
    val waterTempF: Double?
)

@Serializable
data class RiverForecast(
    val siteName: String,
    val siteId: String,
    val latest: RiverReading?,
    val trend: RiverTrend,
    val history: List<RiverReading>
)

@Serializable
data class WeatherAlert(
    val id: String,
    val event: String,
    val severity: String,
    val headline: String,
    val description: String,
    val expiresEpochMs: Long?
)

@Serializable
data class SolunarWindow(
    val startEpochMs: Long,
    val endEpochMs: Long,
    val isMajor: Boolean
)

@Serializable
data class AstronomyDay(
    val dateIso: String,
    val firstLightEpochMs: Long,
    val sunriseEpochMs: Long,
    val sunsetEpochMs: Long,
    val lastLightEpochMs: Long,
    val moonPhaseName: String,
    val moonIlluminationPct: Int,
    val solunarWindows: List<SolunarWindow>
)

@Serializable
data class WindAgainstTideWarning(
    val windSpeedKnots: Double,
    val windDirectionDeg: Int,
    val currentSpeedKnots: Double,
    val currentDirectionDeg: Int,
    val currentType: CurrentType,
    val message: String
)

@Serializable
data class FishingWindow(
    val startEpochMs: Long,
    val endEpochMs: Long,
    val rating: ConditionRating,
    val avgWindKnots: Double,
    val summary: String
)

@Serializable
data class ConditionAssessment(
    val rating: ConditionRating,
    val score: Int,
    val reasons: List<String>,
    val windAgainstTideWarning: WindAgainstTideWarning?,
    val pressureTrend: PressureTrend,
    val currentTideState: TideState?,
    val nextTideExtreme: TideExtreme?,
    val bestWindows: List<FishingWindow>
)

@Serializable
data class BuoyObservation(
    val stationId: String,
    val stationName: String,
    val distanceKm: Double,
    val observedAtEpochMs: Long,
    val waveHeightFt: Double? = null,
    val dominantPeriodSec: Double? = null,
    val averagePeriodSec: Double? = null,
    val waveDirectionDeg: Int? = null,
    val windKnots: Double? = null,
    val windGustKnots: Double? = null,
    val windDirectionDeg: Int? = null,
    val waterTempF: Double? = null,
    val airTempF: Double? = null,
    val pressureHpa: Double? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
)

@Serializable
data class SpotConditionsSnapshot(
    val spotId: String,
    val fetchedAtEpochMs: Long,
    val weather: List<HourlyWeatherPoint>,
    val marine: List<HourlyMarinePoint>,
    val tides: TideForecast?,
    val currents: CurrentForecast?,
    val river: RiverForecast?,
    val alerts: List<WeatherAlert>,
    val waterTempF: Double?,
    val astronomy: List<AstronomyDay>,
    val assessment: ConditionAssessment,
    val weatherSchemaVersion: Int = 1,
    val buoy: BuoyObservation? = null
)

data class SpotWithConditions(
    val spot: FishingSpot,
    val snapshot: SpotConditionsSnapshot?
)
