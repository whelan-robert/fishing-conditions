package org.fishingconditions.domain.model

import kotlinx.serialization.Serializable
import kotlin.math.abs

@Serializable
data class FavoriteWidgetEntry(
    val spotId: String,
    val name: String,
    val region: String,
    val rating: ConditionRating? = null,
    val windSummary: String,
    val tideOrFlowSummary: String,
    val updatedLabel: String
)

@Serializable
data class FavoritesWidgetSnapshot(
    val generatedAtEpochMs: Long,
    val entries: List<FavoriteWidgetEntry>
)

object FavoritesWidgetMapper {

    fun build(
        spots: List<SpotWithConditions>,
        preferences: UserPreferences,
        nowEpochMs: Long,
        maxItems: Int = 3
    ): FavoritesWidgetSnapshot {
        val entries = spots.asSequence()
            .filter { it.spot.isFavorite }
            .sortedWith(compareBy<SpotWithConditions>({ it.spot.sortOrder }, { it.spot.name }))
            .take(maxItems.coerceAtLeast(1))
            .map { item ->
                val spot = item.spot
                val snapshot = item.snapshot
                val currentWeather = snapshot?.weather?.minByOrNull { abs(it.epochMs - nowEpochMs) }

                val windSummary = if (currentWeather != null) {
                    "${UnitFormatter.formatWind(currentWeather.windKnots, preferences.windUnit)} ${UnitFormatter.compassCardinal(currentWeather.windDirectionDeg)}"
                } else {
                    "—"
                }

                val tideOrFlowSummary = when {
                    spot.waterType == WaterType.RIVER -> {
                        val cfs = snapshot?.river?.latest?.dischargeCfs
                        if (cfs != null) {
                            "${UnitFormatter.formatCfs(cfs)} ${snapshot.river?.trend?.symbol.orEmpty()}".trim()
                        } else {
                            "No flow data yet"
                        }
                    }
                    else -> {
                        val next = snapshot?.assessment?.nextTideExtreme
                        if (next != null) {
                            val hl = if (next.isHigh) "H" else "L"
                            "$hl ${UnitFormatter.formatHeight(next.heightFt, preferences.heightUnit, decimals = 1)} @ ${UnitFormatter.formatLocalTime(next.epochMs, spot.timeZoneId)}"
                        } else if (snapshot != null) {
                            "Pressure ${snapshot.assessment.pressureTrend.label}"
                        } else {
                            "No forecast yet"
                        }
                    }
                }

                val updatedLabel = snapshot?.let {
                    UnitFormatter.formatRelativeAge(it.fetchedAtEpochMs, nowEpochMs)
                } ?: "Tap to refresh"

                FavoriteWidgetEntry(
                    spotId = spot.id,
                    name = spot.name,
                    region = spot.region,
                    rating = snapshot?.assessment?.rating,
                    windSummary = windSummary,
                    tideOrFlowSummary = tideOrFlowSummary,
                    updatedLabel = updatedLabel
                )
            }
            .toList()

        return FavoritesWidgetSnapshot(
            generatedAtEpochMs = nowEpochMs,
            entries = entries
        )
    }
}
