package org.fishingconditions

import org.fishingconditions.domain.engine.HarmonicTidePredictor
import kotlinx.datetime.Instant
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class HarmonicTidePredictorTest {

    private val predictor = HarmonicTidePredictor()

    @Test
    fun caboSanLucasGeneratesElevenDaysOfTidesAndExtremes() {
        val startMs = Instant.parse("2026-06-01T00:00:00Z").toEpochMilliseconds()
        val forecast = predictor.predict("cabo_san_lucas", startMs, days = 11)
        assertNotNull(forecast)
        assertEquals(265, forecast.hourlyPoints.size)

        val minH = forecast.hourlyPoints.minOf { it.heightFt }
        val maxH = forecast.hourlyPoints.maxOf { it.heightFt }
        assertTrue(minH >= -2.5 && maxH <= 8.5, "Unexpected Cabo tide range: $minH..$maxH")
        assertTrue(forecast.extremes.size in 35..50, "Expected ~4 extremes/day over 11 days, got ${forecast.extremes.size}")

        // Extremes should alternate High and Low
        for (i in 1 until forecast.extremes.size) {
            assertTrue(
                forecast.extremes[i].isHigh != forecast.extremes[i - 1].isHigh,
                "Expected alternating highs and lows"
            )
        }
    }

    @Test
    fun allBajaSurHarmonicStationsGenerateValidTides() {
        val startMs = Instant.parse("2026-06-01T00:00:00Z").toEpochMilliseconds()
        val keys = listOf(
            "cabo_san_lucas",
            "san_jose_del_cabo",
            "la_paz",
            "east_cape",
            "loreto",
            "magdalena_bay"
        )
        keys.forEach { key ->
            val forecast = predictor.predict(key, startMs, days = 11)
            assertNotNull(forecast, "Expected harmonic station $key")
            assertEquals(265, forecast.hourlyPoints.size)
            assertTrue(forecast.extremes.size in 30..52, "Unexpected extreme count for $key: ${forecast.extremes.size}")
            for (i in 1 until forecast.extremes.size) {
                assertTrue(
                    forecast.extremes[i].isHigh != forecast.extremes[i - 1].isHigh,
                    "Expected alternating extremes for $key"
                )
            }
        }
    }

    private fun assertEquals(expected: Int, actual: Int) {
        kotlin.test.assertEquals(expected, actual)
    }
}
