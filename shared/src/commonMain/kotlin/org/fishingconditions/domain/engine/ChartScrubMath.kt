package org.fishingconditions.domain.engine

import kotlin.math.abs

object ChartScrubMath {
    fun <T> findNearestByEpoch(
        items: List<T>,
        fraction: Float,
        startEpochMs: Long,
        endEpochMs: Long,
        epochOf: (T) -> Long
    ): T? {
        if (items.isEmpty()) return null
        val clamped = fraction.coerceIn(0f, 1f).toDouble()
        val span = (endEpochMs - startEpochMs).coerceAtLeast(1L)
        val targetEpoch = startEpochMs + (clamped * span).toLong()
        return items.minByOrNull { abs(epochOf(it) - targetEpoch) }
    }
}
