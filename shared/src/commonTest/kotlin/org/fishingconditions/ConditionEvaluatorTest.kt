package org.fishingconditions

import org.fishingconditions.domain.engine.AstronomyEngine
import org.fishingconditions.domain.engine.ConditionEvaluator
import org.fishingconditions.domain.model.CompassArc
import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.CurrentEvent
import org.fishingconditions.domain.model.CurrentForecast
import org.fishingconditions.domain.model.CurrentType
import org.fishingconditions.domain.model.FishingSpot
import org.fishingconditions.domain.model.HourlyWeatherPoint
import org.fishingconditions.domain.model.PressureTrend
import org.fishingconditions.domain.model.RiverForecast
import org.fishingconditions.domain.model.RiverReading
import org.fishingconditions.domain.model.RiverTrend
import org.fishingconditions.domain.model.SpotRules
import org.fishingconditions.domain.model.WaterType
import kotlinx.datetime.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConditionEvaluatorTest {

    private val evaluator = ConditionEvaluator()
    private val astronomy = AstronomyEngine()

    @Test
    fun windAgainstTideTriggersWhenWindOpposesCurrent() {
        // Ebb flowing North (0°), wind blowing FROM North (0°) pushes directly against the ebb
        val warning = evaluator.checkWindAgainstTide(
            windKnots = 13.0,
            windFromDeg = 10,
            currentEvent = CurrentEvent(
                epochMs = 1_000_000L,
                type = CurrentType.EBB,
                speedKnots = 1.9,
                directionDeg = 355
            ),
            enabled = true
        )
        assertNotNull(warning)
        assertTrue(warning.message.contains("Wind-against-tide"))

        // Wind blowing FROM South (180°) runs WITH a Northbound (0°) ebb -> no opposing warning
        val noWarning = evaluator.checkWindAgainstTide(
            windKnots = 13.0,
            windFromDeg = 180,
            currentEvent = CurrentEvent(
                epochMs = 1_000_000L,
                type = CurrentType.EBB,
                speedKnots = 1.9,
                directionDeg = 0
            ),
            enabled = true
        )
        assertNull(noWarning)

        // Slack water -> no warning
        val slackNoWarning = evaluator.checkWindAgainstTide(
            windKnots = 15.0,
            windFromDeg = 0,
            currentEvent = CurrentEvent(
                epochMs = 1_000_000L,
                type = CurrentType.SLACK,
                speedKnots = 0.0,
                directionDeg = null
            ),
            enabled = true
        )
        assertNull(slackNoWarning)
    }

    @Test
    fun compassArcWrapAroundHandlesNorthBoundary() {
        val northArc = CompassArc(startDeg = 315, endDeg = 45)
        assertTrue(northArc.contains(0))
        assertTrue(northArc.contains(350))
        assertTrue(northArc.contains(30))
        assertTrue(!northArc.contains(180))
    }

    @Test
    fun riverBlowoutRatesPoor() {
        val nowMs = Instant.parse("2026-06-01T16:00:00Z").toEpochMilliseconds()
        val spot = FishingSpot(
            id = "sky",
            name = "Skykomish",
            region = "Washington",
            waterType = WaterType.RIVER,
            latitude = 47.837,
            longitude = -121.666,
            timeZoneId = "America/Los_Angeles",
            usgsSiteId = "12134500",
            rules = SpotRules(maxWindKnots = 18.0, minRiverCfs = 900.0, maxRiverCfs = 4500.0)
        )
        val weather = listOf(
            HourlyWeatherPoint(nowMs, 60.0, 60.0, 5.0, 7.0, 180, 0, 0.0, 20, 1015.0, 0)
        )
        val river = RiverForecast(
            siteName = "Skykomish",
            siteId = "12134500",
            latest = RiverReading(nowMs, dischargeCfs = 5800.0, gageHeightFt = 7.4, waterTempF = 49.0),
            trend = RiverTrend.RISING_FAST,
            history = emptyList()
        )
        val assessment = evaluator.evaluate(
            spot = spot,
            nowEpochMs = nowMs,
            weather = weather,
            marine = emptyList(),
            tides = null,
            currents = null,
            river = river,
            alerts = emptyList(),
            astronomy = astronomy.computeDays(spot.latitude, spot.longitude, spot.timeZoneId, nowMs)
        )
        assertEquals(ConditionRating.POOR, assessment.rating)
        assertTrue(assessment.reasons.any { it.contains("High water") })
    }

    @Test
    fun pressureTrendAndBestWindowsComputeProperly() {
        val baseMs = Instant.parse("2026-06-01T07:00:00Z").toEpochMilliseconds() // midnight PDT
        val spot = FishingSpot(
            id = "puget",
            name = "Elliott Bay",
            region = "Puget Sound",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = 47.602,
            longitude = -122.358,
            timeZoneId = "America/Los_Angeles",
            rules = SpotRules(maxWindKnots = 12.0, warnWindAgainstTide = false)
        )
        val weather = (0 until 24).map { h ->
            // Calm morning 6 kt, windy afternoon 18 kt, rising pressure
            val wind = if (h in 6..11) 6.0 else 18.0
            HourlyWeatherPoint(
                epochMs = baseMs + h * 3_600_000L,
                tempF = 62.0,
                feelsLikeF = 62.0,
                windKnots = wind,
                windGustKnots = wind + 3.0,
                windDirectionDeg = 180,
                precipProbPct = 0,
                precipInches = 0.0,
                cloudCoverPct = 10,
                pressureHpa = 1012.0 + h * 0.6,
                weatherCode = 0
            )
        }
        val eval = evaluator.evaluate(
            spot = spot,
            nowEpochMs = baseMs + 8 * 3_600_000L,
            weather = weather,
            marine = emptyList(),
            tides = null,
            currents = CurrentForecast("PUG1501", emptyList()),
            river = null,
            alerts = emptyList(),
            astronomy = astronomy.computeDays(spot.latitude, spot.longitude, spot.timeZoneId, baseMs, days = 2)
        )
        assertEquals(ConditionRating.GOOD, eval.rating)
        assertEquals(PressureTrend.RISING_FAST, eval.pressureTrend)
        assertTrue(eval.bestWindows.isNotEmpty())
    }
}
