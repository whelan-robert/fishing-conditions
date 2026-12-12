package org.fishingconditions

import org.fishingconditions.domain.engine.ChartScrubMath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChartScrubMathTest {

    private data class Point(val epochMs: Long, val value: Double)

    @Test
    fun emptyListReturnsNull() {
        val result = ChartScrubMath.findNearestByEpoch<Point>(
            items = emptyList(),
            fraction = 0.5f,
            startEpochMs = 0L,
            endEpochMs = 1_000L
        ) { it.epochMs }
        assertNull(result)
    }

    @Test
    fun selectsEndpointsMidpointAndClampsOutOfRangeFractions() {
        val start = 1_000_000L
        val end = 1_024_000L
        val pts = listOf(
            Point(1_000_000L, 1.0),
            Point(1_012_000L, 2.0),
            Point(1_024_000L, 3.0)
        )

        assertEquals(1.0, ChartScrubMath.findNearestByEpoch(pts, 0.0f, start, end) { it.epochMs }?.value)
        assertEquals(2.0, ChartScrubMath.findNearestByEpoch(pts, 0.5f, start, end) { it.epochMs }?.value)
        assertEquals(3.0, ChartScrubMath.findNearestByEpoch(pts, 1.0f, start, end) { it.epochMs }?.value)

        // Clamped fractions
        assertEquals(1.0, ChartScrubMath.findNearestByEpoch(pts, -0.35f, start, end) { it.epochMs }?.value)
        assertEquals(3.0, ChartScrubMath.findNearestByEpoch(pts, 1.45f, start, end) { it.epochMs }?.value)
    }

    @Test
    fun unevenTimestampsSnapToClosestPoint() {
        val start = 0L
        val end = 1_000L
        val uneven = listOf(
            Point(50L, 10.0),
            Point(200L, 20.0),
            Point(850L, 85.0)
        )

        // target = 300 -> closer to 200 than 850 or 50
        assertEquals(20.0, ChartScrubMath.findNearestByEpoch(uneven, 0.30f, start, end) { it.epochMs }?.value)
        // target = 600 -> closer to 850 (diff 250) than 200 (diff 400)
        assertEquals(85.0, ChartScrubMath.findNearestByEpoch(uneven, 0.60f, start, end) { it.epochMs }?.value)
    }
}
