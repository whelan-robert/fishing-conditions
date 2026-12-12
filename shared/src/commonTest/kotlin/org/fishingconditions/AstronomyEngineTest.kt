package org.fishingconditions

import org.fishingconditions.domain.engine.AstronomyEngine
import kotlinx.datetime.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AstronomyEngineTest {

    private val engine = AstronomyEngine()

    @Test
    fun seattleSummerSolarAndLunarTimesAreOrdered() {
        val startMs = Instant.parse("2026-06-21T12:00:00Z").toEpochMilliseconds()
        val days = engine.computeDays(
            latitude = 47.602,
            longitude = -122.358,
            timeZoneId = "America/Los_Angeles",
            startEpochMs = startMs
        )

        assertEquals(10, days.size)
        val first = days.first()
        assertTrue(first.firstLightEpochMs < first.sunriseEpochMs)
        assertTrue(first.sunriseEpochMs < first.sunsetEpochMs)
        assertTrue(first.sunsetEpochMs < first.lastLightEpochMs)
        assertTrue(first.moonIlluminationPct in 0..100)
        assertTrue(first.solunarWindows.size == 4)
        assertEquals(2, first.solunarWindows.count { it.isMajor })
    }

    @Test
    fun caboWinterDaylightIsReasonable() {
        val startMs = Instant.parse("2026-12-10T18:00:00Z").toEpochMilliseconds()
        val days = engine.computeDays(
            latitude = 22.876,
            longitude = -109.895,
            timeZoneId = "America/Mazatlan",
            startEpochMs = startMs,
            days = 3
        )

        assertEquals(3, days.size)
        val day = days.first()
        val daylightHours = (day.sunsetEpochMs - day.sunriseEpochMs) / 3_600_000.0
        assertTrue(daylightHours in 10.0..11.5, "Expected Cabo winter daylight ~10.7h, got $daylightHours")
    }
}
