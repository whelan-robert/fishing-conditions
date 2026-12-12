package org.fishingconditions.domain.engine

import org.fishingconditions.domain.model.AstronomyDay
import org.fishingconditions.domain.model.ConditionAssessment
import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.CurrentEvent
import org.fishingconditions.domain.model.CurrentForecast
import org.fishingconditions.domain.model.CurrentType
import org.fishingconditions.domain.model.FishingSpot
import org.fishingconditions.domain.model.FishingWindow
import org.fishingconditions.domain.model.HourlyMarinePoint
import org.fishingconditions.domain.model.HourlyWeatherPoint
import org.fishingconditions.domain.model.PressureTrend
import org.fishingconditions.domain.model.RiverForecast
import org.fishingconditions.domain.model.RiverTrend
import org.fishingconditions.domain.model.TideExtreme
import org.fishingconditions.domain.model.TideForecast
import org.fishingconditions.domain.model.TideState
import org.fishingconditions.domain.model.UnitFormatter
import org.fishingconditions.domain.model.WeatherAlert
import org.fishingconditions.domain.model.WindAgainstTideWarning
import kotlin.math.abs
import kotlin.math.roundToInt

class ConditionEvaluator {

    fun evaluate(
        spot: FishingSpot,
        nowEpochMs: Long,
        weather: List<HourlyWeatherPoint>,
        marine: List<HourlyMarinePoint>,
        tides: TideForecast?,
        currents: CurrentForecast?,
        river: RiverForecast?,
        alerts: List<WeatherAlert>,
        astronomy: List<AstronomyDay>
    ): ConditionAssessment {
        val currentWeather = nearestWeather(weather, nowEpochMs)
        val currentMarine = nearestMarine(marine, nowEpochMs)
        val pressureTrend = computePressureTrend(weather, nowEpochMs)
        val (tideState, nextExtreme) = computeTideStatus(tides, nowEpochMs)
        val activeCurrent = nearestCurrentEvent(currents, nowEpochMs)

        val currentEvaluation = evaluateHour(
            spot = spot,
            weather = currentWeather,
            marine = currentMarine,
            currentEvent = activeCurrent,
            river = river,
            alerts = alerts
        )

        val windows = computeBestWindows(
            spot = spot,
            nowEpochMs = nowEpochMs,
            weather = weather,
            marine = marine,
            currents = currents,
            river = river,
            astronomy = astronomy
        )

        return ConditionAssessment(
            rating = currentEvaluation.rating,
            score = currentEvaluation.score,
            reasons = currentEvaluation.reasons.ifEmpty { listOf("Conditions within your target limits") },
            windAgainstTideWarning = currentEvaluation.windAgainstTideWarning,
            pressureTrend = pressureTrend,
            currentTideState = tideState,
            nextTideExtreme = nextExtreme,
            bestWindows = windows
        )
    }

    fun computePressureTrend(weather: List<HourlyWeatherPoint>, nowEpochMs: Long): PressureTrend {
        if (weather.size < 4) return PressureTrend.STEADY
        val current = nearestWeather(weather, nowEpochMs) ?: return PressureTrend.STEADY
        val threeHoursAgo = nearestWeather(weather, current.epochMs - 3 * 3_600_000L)
            ?: weather.firstOrNull()
            ?: return PressureTrend.STEADY
        val delta = current.pressureHpa - threeHoursAgo.pressureHpa
        return when {
            delta >= 1.5 -> PressureTrend.RISING_FAST
            delta >= 0.5 -> PressureTrend.RISING
            delta <= -1.5 -> PressureTrend.FALLING_FAST
            delta <= -0.5 -> PressureTrend.FALLING
            else -> PressureTrend.STEADY
        }
    }

    fun computeTideStatus(tides: TideForecast?, nowEpochMs: Long): Pair<TideState?, TideExtreme?> {
        if (tides == null || tides.extremes.isEmpty()) return null to null
        val sorted = tides.extremes.sortedBy { it.epochMs }
        val next = sorted.firstOrNull { it.epochMs >= nowEpochMs }
        val prev = sorted.lastOrNull { it.epochMs <= nowEpochMs }

        val nearExtreme = sorted.firstOrNull { abs(it.epochMs - nowEpochMs) <= 30 * 60_000L }
        val state = when {
            nearExtreme != null -> TideState.SLACK
            next != null -> if (next.isHigh) TideState.RISING else TideState.FALLING
            prev != null -> if (prev.isHigh) TideState.FALLING else TideState.RISING
            else -> null
        }
        return state to next
    }

    /**
     * Meteorological wind direction is where wind blows FROM;
     * oceanographic current direction is where water flows TOWARD.
     * Wind opposes current when wind blows directly into the oncoming current,
     * i.e. windFromDeg is within ±55° of currentTowardDeg.
     */
    fun checkWindAgainstTide(
        windKnots: Double,
        windFromDeg: Int,
        currentEvent: CurrentEvent?,
        enabled: Boolean
    ): WindAgainstTideWarning? {
        if (!enabled || currentEvent == null) return null
        if (currentEvent.type == CurrentType.SLACK) return null
        val currentDir = currentEvent.directionDeg ?: return null
        if (windKnots < 10.0 || abs(currentEvent.speedKnots) < 0.8) return null

        val diff = angularDifferenceDeg(windFromDeg, currentDir)
        if (diff > 55) return null

        val windCardinal = UnitFormatter.compassCardinal(windFromDeg)
        val currentLabel = currentEvent.type.label.lowercase()
        val speedStr = UnitFormatter.formatDecimal(abs(currentEvent.speedKnots), 1)
        return WindAgainstTideWarning(
            windSpeedKnots = windKnots,
            windDirectionDeg = windFromDeg,
            currentSpeedKnots = abs(currentEvent.speedKnots),
            currentDirectionDeg = currentDir,
            currentType = currentEvent.type,
            message = "Wind-against-tide chop: ${windKnots.roundToInt()} kt $windCardinal wind opposing $speedStr kt $currentLabel current"
        )
    }

    private data class HourEval(
        val rating: ConditionRating,
        val score: Int,
        val reasons: List<String>,
        val windAgainstTideWarning: WindAgainstTideWarning?
    )

    private fun evaluateHour(
        spot: FishingSpot,
        weather: HourlyWeatherPoint?,
        marine: HourlyMarinePoint?,
        currentEvent: CurrentEvent?,
        river: RiverForecast?,
        alerts: List<WeatherAlert>
    ): HourEval {
        var score = 100
        var hardPoor = false
        var forceFair = false
        val reasons = mutableListOf<String>()
        val rules = spot.rules

        // 1. Official severe/marine alerts
        val criticalAlert = alerts.firstOrNull {
            it.severity.equals("Extreme", ignoreCase = true) ||
                it.severity.equals("Severe", ignoreCase = true) ||
                it.event.contains("Warning", ignoreCase = true) ||
                it.event.contains("Small Craft", ignoreCase = true)
        }
        if (criticalAlert != null) {
            hardPoor = true
            score -= 45
            reasons += criticalAlert.event
        }

        // 2. Wind speed & exposed direction arc
        var windAgainstTide: WindAgainstTideWarning? = null
        if (weather != null) {
            val wind = weather.windKnots
            val maxWind = rules.maxWindKnots
            when {
                wind > maxWind -> {
                    hardPoor = true
                    score -= 40
                    reasons += "Wind ${wind.roundToInt()} kt exceeds ${maxWind.roundToInt()} kt limit"
                }
                wind >= maxWind * 0.8 -> {
                    forceFair = true
                    score -= 18
                    reasons += "Wind ${wind.roundToInt()} kt nearing ${maxWind.roundToInt()} kt limit"
                }
            }

            if (weather.windGustKnots > maxWind * 1.35) {
                forceFair = true
                score -= 15
                reasons += "Gusts to ${weather.windGustKnots.roundToInt()} kt"
            }

            if (wind >= 8.0 && rules.exposedWindArcs.any { it.contains(weather.windDirectionDeg) }) {
                val cardinal = UnitFormatter.compassCardinal(weather.windDirectionDeg)
                if (wind >= maxWind * 0.75) {
                    hardPoor = true
                    score -= 25
                } else {
                    forceFair = true
                    score -= 12
                }
                reasons += "Exposed $cardinal wind (${wind.roundToInt()} kt)"
            }

            if (weather.precipInches >= 0.15) {
                forceFair = true
                score -= 12
                reasons += "Heavy rain expected"
            }

            windAgainstTide = checkWindAgainstTide(
                windKnots = wind,
                windFromDeg = weather.windDirectionDeg,
                currentEvent = currentEvent,
                enabled = rules.warnWindAgainstTide
            )
            if (windAgainstTide != null) {
                forceFair = true
                score -= 22
                reasons += windAgainstTide.message
            }
        }

        // 3. Wave height (saltwater)
        val maxWave = rules.maxWaveFeet
        val waveHt = marine?.waveHeightFt
        if (maxWave != null && waveHt != null) {
            when {
                waveHt > maxWave -> {
                    hardPoor = true
                    score -= 35
                    reasons += "Waves ${UnitFormatter.formatDecimal(waveHt, 1)} ft exceed ${UnitFormatter.formatDecimal(maxWave, 1)} ft limit"
                }
                waveHt >= maxWave * 0.8 -> {
                    forceFair = true
                    score -= 15
                    reasons += "Waves ${UnitFormatter.formatDecimal(waveHt, 1)} ft building"
                }
            }
        }

        // 4. Tidal current speed
        val maxCurrent = rules.maxCurrentKnots
        if (maxCurrent != null && currentEvent != null) {
            val spd = abs(currentEvent.speedKnots)
            if (spd > maxCurrent) {
                forceFair = true
                score -= 18
                reasons += "Strong ${currentEvent.type.label.lowercase()} current (${UnitFormatter.formatDecimal(spd, 1)} kt)"
            }
        }

        // 5. River CFS hydrology
        val cfs = river?.latest?.dischargeCfs
        if (cfs != null) {
            val minCfs = rules.minRiverCfs
            val maxCfs = rules.maxRiverCfs
            when {
                maxCfs != null && cfs > maxCfs -> {
                    hardPoor = true
                    score -= 45
                    reasons += "High water (${UnitFormatter.formatCfs(cfs)} > ${UnitFormatter.formatCfs(maxCfs)})"
                }
                minCfs != null && cfs < minCfs -> {
                    forceFair = true
                    score -= 20
                    reasons += "Low flow (${UnitFormatter.formatCfs(cfs)} < ${UnitFormatter.formatCfs(minCfs)})"
                }
            }
            if (river.trend == RiverTrend.RISING_FAST) {
                hardPoor = true
                score -= 30
                reasons += "River rising fast (possible blowout)"
            }
        }

        val boundedScore = score.coerceIn(0, 100)
        val rating = when {
            hardPoor || boundedScore < 50 -> ConditionRating.POOR
            forceFair || boundedScore < 78 -> ConditionRating.FAIR
            else -> ConditionRating.GOOD
        }

        return HourEval(
            rating = rating,
            score = boundedScore,
            reasons = reasons,
            windAgainstTideWarning = windAgainstTide
        )
    }

    private fun computeBestWindows(
        spot: FishingSpot,
        nowEpochMs: Long,
        weather: List<HourlyWeatherPoint>,
        marine: List<HourlyMarinePoint>,
        currents: CurrentForecast?,
        river: RiverForecast?,
        astronomy: List<AstronomyDay>
    ): List<FishingWindow> {
        val futureHours = weather.filter { it.epochMs >= nowEpochMs - 3_600_000L }
        if (futureHours.isEmpty()) return emptyList()

        val goodSegments = mutableListOf<MutableList<HourlyWeatherPoint>>()
        var currentSegment: MutableList<HourlyWeatherPoint>? = null

        for (w in futureHours) {
            val daylight = isDaylight(w.epochMs, astronomy)
            if (!daylight) {
                currentSegment?.let { if (it.size >= 2) goodSegments += it }
                currentSegment = null
                continue
            }
            val m = nearestMarine(marine, w.epochMs)
            val c = nearestCurrentEvent(currents, w.epochMs)
            // Do not apply current-moment river blowout to multi-day future windows beyond 24h
            val r = if (w.epochMs - nowEpochMs <= 24 * 3_600_000L) river else null
            val eval = evaluateHour(spot, w, m, c, r, alerts = emptyList())

            if (eval.rating == ConditionRating.GOOD) {
                if (currentSegment == null) {
                    currentSegment = mutableListOf(w)
                } else {
                    currentSegment.add(w)
                }
            } else {
                currentSegment?.let { if (it.size >= 2) goodSegments += it }
                currentSegment = null
            }
        }
        currentSegment?.let { if (it.size >= 2) goodSegments += it }

        return goodSegments
            .take(6)
            .map { seg ->
                val avgWind = seg.map { it.windKnots }.average()
                val start = seg.first().epochMs
                val end = seg.last().epochMs + 3_600_000L
                val domDir = UnitFormatter.compassCardinal(seg[seg.size / 2].windDirectionDeg)
                FishingWindow(
                    startEpochMs = start,
                    endEpochMs = end,
                    rating = ConditionRating.GOOD,
                    avgWindKnots = avgWind,
                    summary = "${avgWind.roundToInt()} kt $domDir"
                )
            }
    }

    private fun isDaylight(epochMs: Long, astronomy: List<AstronomyDay>): Boolean {
        if (astronomy.isEmpty()) return true
        return astronomy.any { epochMs in it.firstLightEpochMs..it.lastLightEpochMs }
    }

    private fun nearestWeather(list: List<HourlyWeatherPoint>, epochMs: Long): HourlyWeatherPoint? =
        list.minByOrNull { abs(it.epochMs - epochMs) }

    private fun nearestMarine(list: List<HourlyMarinePoint>, epochMs: Long): HourlyMarinePoint? =
        list.minByOrNull { abs(it.epochMs - epochMs) }?.takeIf { abs(it.epochMs - epochMs) <= 3 * 3_600_000L }

    private fun nearestCurrentEvent(currents: CurrentForecast?, epochMs: Long): CurrentEvent? {
        val events = currents?.events ?: return null
        return events.minByOrNull { abs(it.epochMs - epochMs) }
            ?.takeIf { abs(it.epochMs - epochMs) <= 4 * 3_600_000L }
    }

    companion object {
        fun angularDifferenceDeg(a: Int, b: Int): Int {
            val diff = abs(((a - b) % 360 + 540) % 360 - 180)
            return diff
        }
    }
}
