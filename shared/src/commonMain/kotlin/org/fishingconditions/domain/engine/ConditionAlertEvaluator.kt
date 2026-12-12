package org.fishingconditions.domain.engine

import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.RiverTrend
import org.fishingconditions.domain.model.SpotWithConditions
import org.fishingconditions.domain.model.UnitFormatter
import org.fishingconditions.domain.model.UserPreferences
import org.fishingconditions.domain.model.WaterType

enum class LocalAlertCategory(val label: String) {
    GO_WINDOW("Go Window"),
    NWS_ADVISORY("NWS Advisory"),
    RIVER_BLOWOUT("River Blowout")
}

data class LocalConditionAlert(
    val alertKey: String,
    val spotId: String,
    val spotName: String,
    val category: LocalAlertCategory,
    val title: String,
    val body: String
)

class ConditionAlertEvaluator {

    fun evaluate(
        spots: List<SpotWithConditions>,
        preferences: UserPreferences,
        nowEpochMs: Long,
        alreadyDispatchedKeys: Set<String> = emptySet()
    ): List<LocalConditionAlert> {
        if (!preferences.alertsEnabled) return emptyList()

        val triggered = mutableListOf<LocalConditionAlert>()
        val goLookbackStart = nowEpochMs - 3_600_000L
        val goLookaheadEnd = nowEpochMs + 48 * 3_600_000L

        spots.asSequence()
            .filter { it.spot.isFavorite && it.snapshot != null }
            .forEach { item ->
                val spot = item.spot
                val snapshot = item.snapshot!!

                if (preferences.alertGoWindows) {
                    val window = snapshot.assessment.bestWindows.firstOrNull { w ->
                        w.rating == ConditionRating.GOOD &&
                            w.startEpochMs in goLookbackStart..goLookaheadEnd
                    }
                    if (window != null) {
                        val key = "go:${spot.id}:${window.startEpochMs}"
                        if (key !in alreadyDispatchedKeys) {
                            val dayLabel = UnitFormatter.formatDayLabel(window.startEpochMs, spot.timeZoneId)
                            val startLabel = UnitFormatter.formatLocalTime(window.startEpochMs, spot.timeZoneId)
                            val endLabel = UnitFormatter.formatLocalTime(window.endEpochMs, spot.timeZoneId)
                            val avgWind = UnitFormatter.formatWind(window.avgWindKnots, preferences.windUnit)
                            triggered += LocalConditionAlert(
                                alertKey = key,
                                spotId = spot.id,
                                spotName = spot.name,
                                category = LocalAlertCategory.GO_WINDOW,
                                title = "GO Window: ${spot.name}",
                                body = "$dayLabel $startLabel–$endLabel looks ideal (avg wind $avgWind)."
                            )
                        }
                    }
                }

                if (preferences.alertNwsAdvisories) {
                    snapshot.alerts
                        .filter { it.expiresEpochMs == null || it.expiresEpochMs > nowEpochMs }
                        .forEach { alert ->
                            val key = "nws:${spot.id}:${alert.id}"
                            if (key !in alreadyDispatchedKeys) {
                                val summary = alert.headline.ifBlank { alert.description.take(140) }
                                    .ifBlank { "${alert.severity} advisory issued by NWS." }
                                triggered += LocalConditionAlert(
                                    alertKey = key,
                                    spotId = spot.id,
                                    spotName = spot.name,
                                    category = LocalAlertCategory.NWS_ADVISORY,
                                    title = "${alert.event}: ${spot.name}",
                                    body = summary
                                )
                            }
                        }
                }

                if (preferences.alertRiverBlowout && spot.waterType == WaterType.RIVER) {
                    val river = snapshot.river
                    val latestCfs = river?.latest?.dischargeCfs
                    val maxCfs = spot.rules.maxRiverCfs
                    val overLimit = latestCfs != null && maxCfs != null && latestCfs > maxCfs
                    val risingFast = river?.trend == RiverTrend.RISING_FAST
                    if (river != null && (overLimit || risingFast)) {
                        val dayKey = UnitFormatter.formatDayLabel(nowEpochMs, spot.timeZoneId)
                        val key = "river:${spot.id}:$dayKey"
                        if (key !in alreadyDispatchedKeys) {
                            val flowText = latestCfs?.let { UnitFormatter.formatCfs(it) } ?: "Flow elevated"
                            val limitText = if (overLimit && maxCfs != null) {
                                " (above ${UnitFormatter.formatCfs(maxCfs)} limit)"
                            } else {
                                ""
                            }
                            triggered += LocalConditionAlert(
                                alertKey = key,
                                spotId = spot.id,
                                spotName = spot.name,
                                category = LocalAlertCategory.RIVER_BLOWOUT,
                                title = "River Blowout Alert: ${spot.name}",
                                body = "$flowText$limitText — trend ${river.trend.label} ${river.trend.symbol}."
                            )
                        }
                    }
                }
            }

        return triggered
    }
}
