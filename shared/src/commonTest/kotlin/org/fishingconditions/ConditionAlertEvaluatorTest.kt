package org.fishingconditions

import org.fishingconditions.domain.engine.ConditionAlertEvaluator
import org.fishingconditions.domain.engine.LocalAlertCategory
import org.fishingconditions.domain.model.ConditionAssessment
import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.FishingSpot
import org.fishingconditions.domain.model.FishingWindow
import org.fishingconditions.domain.model.PressureTrend
import org.fishingconditions.domain.model.RiverForecast
import org.fishingconditions.domain.model.RiverReading
import org.fishingconditions.domain.model.RiverTrend
import org.fishingconditions.domain.model.SpotConditionsSnapshot
import org.fishingconditions.domain.model.SpotRules
import org.fishingconditions.domain.model.SpotWithConditions
import org.fishingconditions.domain.model.UserPreferences
import org.fishingconditions.domain.model.WaterType
import org.fishingconditions.domain.model.WeatherAlert
import org.fishingconditions.domain.model.WindUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConditionAlertEvaluatorTest {

    private val evaluator = ConditionAlertEvaluator()
    private val nowMs = 1_797_050_000_000L

    private fun sampleSpot(
        id: String = "spot-1",
        isFavorite: Boolean = true,
        waterType: WaterType = WaterType.SALTWATER_INSHORE,
        maxRiverCfs: Double? = null
    ) = FishingSpot(
        id = id,
        name = "Elliott Bay",
        region = "Puget Sound",
        waterType = waterType,
        latitude = 47.602,
        longitude = -122.358,
        timeZoneId = "America/Los_Angeles",
        rules = SpotRules(maxRiverCfs = maxRiverCfs),
        isFavorite = isFavorite
    )

    private fun sampleSnapshot(
        spotId: String = "spot-1",
        windows: List<FishingWindow> = emptyList(),
        alerts: List<WeatherAlert> = emptyList(),
        river: RiverForecast? = null
    ) = SpotConditionsSnapshot(
        spotId = spotId,
        fetchedAtEpochMs = nowMs,
        weather = emptyList(),
        marine = emptyList(),
        tides = null,
        currents = null,
        river = river,
        alerts = alerts,
        waterTempF = null,
        astronomy = emptyList(),
        assessment = ConditionAssessment(
            rating = ConditionRating.GOOD,
            score = 92,
            reasons = emptyList(),
            windAgainstTideWarning = null,
            pressureTrend = PressureTrend.STEADY,
            currentTideState = null,
            nextTideExtreme = null,
            bestWindows = windows
        )
    )

    @Test
    fun returnsEmptyWhenAlertsDisabledOrNoFavorites() {
        val spot = SpotWithConditions(
            spot = sampleSpot(isFavorite = true),
            snapshot = sampleSnapshot(
                windows = listOf(FishingWindow(nowMs + 3_600_000L, nowMs + 10_800_000L, ConditionRating.GOOD, 5.0, "Calm"))
            )
        )
        assertTrue(evaluator.evaluate(listOf(spot), UserPreferences(alertsEnabled = false), nowMs).isEmpty())

        val nonFav = spot.copy(spot = spot.spot.copy(isFavorite = false))
        assertTrue(evaluator.evaluate(listOf(nonFav), UserPreferences(alertsEnabled = true), nowMs).isEmpty())
    }

    @Test
    fun emitsAndDeduplicatesGoWindowsNwsAdvisoriesAndRiverBlowouts() {
        val goWindow = FishingWindow(
            startEpochMs = nowMs + 4 * 3_600_000L,
            endEpochMs = nowMs + 8 * 3_600_000L,
            rating = ConditionRating.GOOD,
            avgWindKnots = 6.0,
            summary = "Calm window"
        )
        val activeAdvisory = WeatherAlert(
            id = "NWS-123",
            event = "Small Craft Advisory",
            severity = "Moderate",
            headline = "Winds 20 to 25 kt expected",
            description = "Marine advisory",
            expiresEpochMs = nowMs + 12 * 3_600_000L
        )
        val expiredAdvisory = WeatherAlert(
            id = "NWS-OLD",
            event = "Old Gale Warning",
            severity = "Severe",
            headline = "Expired",
            description = "Expired",
            expiresEpochMs = nowMs - 60_000L
        )

        val saltSpot = SpotWithConditions(
            spot = sampleSpot(id = "puget-1", isFavorite = true),
            snapshot = sampleSnapshot(
                spotId = "puget-1",
                windows = listOf(goWindow),
                alerts = listOf(activeAdvisory, expiredAdvisory)
            )
        )

        val riverSpot = SpotWithConditions(
            spot = sampleSpot(
                id = "skykomish",
                isFavorite = true,
                waterType = WaterType.RIVER,
                maxRiverCfs = 6500.0
            ).copy(name = "Skykomish River"),
            snapshot = sampleSnapshot(
                spotId = "skykomish",
                river = RiverForecast(
                    siteName = "Skykomish Near Gold Bar",
                    siteId = "12134500",
                    latest = RiverReading(nowMs, dischargeCfs = 8200.0, gageHeightFt = 11.4, waterTempF = 44.0),
                    trend = RiverTrend.RISING_FAST,
                    history = emptyList()
                )
            )
        )

        val prefs = UserPreferences(
            windUnit = WindUnit.MPH,
            alertsEnabled = true,
            alertGoWindows = true,
            alertNwsAdvisories = true,
            alertRiverBlowout = true
        )

        val firstPass = evaluator.evaluate(listOf(saltSpot, riverSpot), prefs, nowMs)
        assertEquals(3, firstPass.size)
        assertTrue(firstPass.any { it.category == LocalAlertCategory.GO_WINDOW && it.body.contains("mph") })
        assertTrue(firstPass.any { it.category == LocalAlertCategory.NWS_ADVISORY && it.title.contains("Small Craft Advisory") })
        assertTrue(firstPass.none { it.alertKey.contains("NWS-OLD") })
        assertTrue(firstPass.any { it.category == LocalAlertCategory.RIVER_BLOWOUT && it.body.contains("8,200 cfs") })

        // Dedup suppresses all previously dispatched keys
        val sentKeys = firstPass.mapTo(mutableSetOf()) { it.alertKey }
        val secondPass = evaluator.evaluate(listOf(saltSpot, riverSpot), prefs, nowMs + 60_000L, sentKeys)
        assertTrue(secondPass.isEmpty())

        // Category toggles work independently
        val suppressedPrefs = prefs.copy(alertGoWindows = false, alertNwsAdvisories = false, alertRiverBlowout = false)
        assertTrue(evaluator.evaluate(listOf(saltSpot, riverSpot), suppressedPrefs, nowMs).isEmpty())
    }
}
