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

    private fun assertEquals(expected: Int, actual: Int) {
        kotlin.test.assertEquals(expected, actual)
    }
}
