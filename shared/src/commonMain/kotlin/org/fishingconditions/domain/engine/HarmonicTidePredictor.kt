package org.fishingconditions.domain.engine

import org.fishingconditions.domain.model.TideExtreme
import org.fishingconditions.domain.model.TideForecast
import org.fishingconditions.domain.model.TidePoint
import kotlin.math.PI
import kotlin.math.cos

/**
 * Pure-Kotlin astronomical harmonic tide predictor for international saltwater spots
 * outside NOAA CO-OPS coverage (e.g., Cabo San Lucas, BCS, Mexico).
 *
 * Uses standard astronomical equilibrium arguments referenced to J2000.0 (2000-01-01T12:00:00Z)
 * and regional harmonic constituents (amplitudes in feet relative to MLLW, Greenwich phases in deg).
 */
class HarmonicTidePredictor {

    data class Constituent(
        val name: String,
        val speedDegPerHour: Double,
        val amplitudeFt: Double,
        val greenwichPhaseDeg: Double,
        val eqArgAtJ2000Deg: Double
    )

    data class StationHarmonics(
        val key: String,
        val displayName: String,
        val meanLevelFt: Double,
        val constituents: List<Constituent>
    )

    fun hasStation(key: String): Boolean = stations.containsKey(key)

    fun availableStations(): List<StationHarmonics> = stations.values.toList()

    fun predict(
        stationKey: String,
        startEpochMs: Long,
        days: Int = 11
    ): TideForecast? {
        val station = stations[stationKey] ?: return null
        val totalHours = days * 24

        // Hourly curve for charting
        val hourlyPoints = (0..totalHours).map { hour ->
            val epochMs = startEpochMs + hour * 3_600_000L
            TidePoint(epochMs = epochMs, heightFt = evaluateHeightFt(station, epochMs))
        }

        // 15-minute sampling for accurate extreme detection
        val stepMs = 15 * 60_000L
        val sampleStart = startEpochMs - 3_600_000L
        val sampleEnd = startEpochMs + totalHours * 3_600_000L + 3_600_000L
        val samples = mutableListOf<Pair<Long, Double>>()
        var t = sampleStart
        while (t <= sampleEnd) {
            samples.add(t to evaluateHeightFt(station, t))
            t += stepMs
        }

        val extremes = mutableListOf<TideExtreme>()
        for (i in 1 until samples.lastIndex) {
            val prev = samples[i - 1].second
            val curr = samples[i].second
            val next = samples[i + 1].second
            val isPeak = curr > prev && curr >= next
            val isTrough = curr < prev && curr <= next
            if (isPeak || isTrough) {
                // Parabolic refinement around (prev, curr, next)
                val denom = prev - 2.0 * curr + next
                val offsetSteps = if (denom != 0.0) 0.5 * (prev - next) / denom else 0.0
                val refinedEpoch = samples[i].first + (offsetSteps * stepMs).toLong()
                if (refinedEpoch in startEpochMs..(startEpochMs + totalHours * 3_600_000L)) {
                    val refinedHeight = evaluateHeightFt(station, refinedEpoch)
                    extremes.add(
                        TideExtreme(
                            epochMs = refinedEpoch,
                            heightFt = refinedHeight,
                            isHigh = isPeak
                        )
                    )
                }
            }
        }

        return TideForecast(
            stationName = station.displayName,
            source = "Harmonic (Offline)",
            hourlyPoints = hourlyPoints,
            extremes = extremes
        )
    }

    private fun evaluateHeightFt(station: StationHarmonics, epochMs: Long): Double {
        val hoursSinceJ2000 = (epochMs - J2000_EPOCH_MS) / 3_600_000.0
        var height = station.meanLevelFt
        for (c in station.constituents) {
            val angleDeg = (c.speedDegPerHour * hoursSinceJ2000 + c.eqArgAtJ2000Deg - c.greenwichPhaseDeg)
            height += c.amplitudeFt * cos(angleDeg * PI / 180.0)
        }
        return height
    }

    companion object {
        // 2000-01-01T12:00:00Z
        private const val J2000_EPOCH_MS = 946_728_000_000L

        // J2000 astronomical mean longitudes (degrees): s0 = 218.3164, h0 = 280.4661, p0 = 83.3532
        // Equilibrium arguments V0 at J2000 derived from standard Doodson numbers.
        private val stations: Map<String, StationHarmonics> = listOf(
            StationHarmonics(
                key = "cabo_san_lucas",
                displayName = "Cabo San Lucas, BCS",
                meanLevelFt = 2.45,
                constituents = listOf(
                    Constituent("M2", 28.9841042, 1.32, 146.0, 124.3),
                    Constituent("S2", 30.0000000, 0.56, 168.0, 0.0),
                    Constituent("N2", 28.4397295, 0.30, 128.0, 349.3),
                    Constituent("K2", 30.0821373, 0.16, 165.0, 200.9),
                    Constituent("K1", 15.0410686, 0.74, 212.0, 10.5),
                    Constituent("O1", 13.9430356, 0.48, 198.0, 113.8),
                    Constituent("P1", 14.9589314, 0.23, 210.0, 349.5),
                    Constituent("Q1", 13.3986609, 0.09, 189.0, 338.8)
                )
            ),
            StationHarmonics(
                key = "san_jose_del_cabo",
                displayName = "San José del Cabo, BCS",
                meanLevelFt = 2.40,
                constituents = listOf(
                    Constituent("M2", 28.9841042, 1.28, 144.0, 124.3),
                    Constituent("S2", 30.0000000, 0.54, 165.0, 0.0),
                    Constituent("N2", 28.4397295, 0.28, 126.0, 349.3),
                    Constituent("K2", 30.0821373, 0.15, 162.0, 200.9),
                    Constituent("K1", 15.0410686, 0.72, 210.0, 10.5),
                    Constituent("O1", 13.9430356, 0.46, 196.0, 113.8),
                    Constituent("P1", 14.9589314, 0.22, 208.0, 349.5),
                    Constituent("Q1", 13.3986609, 0.08, 187.0, 338.8)
                )
            ),
            StationHarmonics(
                key = "la_paz",
                displayName = "La Paz, BCS",
                meanLevelFt = 2.65,
                constituents = listOf(
                    Constituent("M2", 28.9841042, 0.92, 178.0, 124.3),
                    Constituent("S2", 30.0000000, 0.58, 194.0, 0.0),
                    Constituent("N2", 28.4397295, 0.22, 160.0, 349.3),
                    Constituent("K2", 30.0821373, 0.17, 192.0, 200.9),
                    Constituent("K1", 15.0410686, 0.95, 224.0, 10.5),
                    Constituent("O1", 13.9430356, 0.62, 208.0, 113.8),
                    Constituent("P1", 14.9589314, 0.30, 220.0, 349.5),
                    Constituent("Q1", 13.3986609, 0.12, 195.0, 338.8)
                )
            ),
            StationHarmonics(
                key = "east_cape",
                displayName = "East Cape / Los Barriles, BCS",
                meanLevelFt = 2.50,
                constituents = listOf(
                    Constituent("M2", 28.9841042, 1.24, 152.0, 124.3),
                    Constituent("S2", 30.0000000, 0.55, 174.0, 0.0),
                    Constituent("N2", 28.4397295, 0.27, 134.0, 349.3),
                    Constituent("K2", 30.0821373, 0.16, 171.0, 200.9),
                    Constituent("K1", 15.0410686, 0.78, 215.0, 10.5),
                    Constituent("O1", 13.9430356, 0.51, 200.0, 113.8),
                    Constituent("P1", 14.9589314, 0.24, 212.0, 349.5),
                    Constituent("Q1", 13.3986609, 0.10, 190.0, 338.8)
                )
            ),
            StationHarmonics(
                key = "loreto",
                displayName = "Loreto, BCS",
                meanLevelFt = 2.75,
                constituents = listOf(
                    Constituent("M2", 28.9841042, 0.78, 188.0, 124.3),
                    Constituent("S2", 30.0000000, 0.48, 204.0, 0.0),
                    Constituent("N2", 28.4397295, 0.20, 168.0, 349.3),
                    Constituent("K2", 30.0821373, 0.15, 200.0, 200.9),
                    Constituent("K1", 15.0410686, 1.02, 228.0, 10.5),
                    Constituent("O1", 13.9430356, 0.66, 212.0, 113.8),
                    Constituent("P1", 14.9589314, 0.32, 225.0, 349.5),
                    Constituent("Q1", 13.3986609, 0.13, 199.0, 338.8)
                )
            ),
            StationHarmonics(
                key = "magdalena_bay",
                displayName = "Magdalena Bay / San Carlos, BCS",
                meanLevelFt = 3.10,
                constituents = listOf(
                    Constituent("M2", 28.9841042, 1.72, 138.0, 124.3),
                    Constituent("S2", 30.0000000, 0.72, 160.0, 0.0),
                    Constituent("N2", 28.4397295, 0.38, 120.0, 349.3),
                    Constituent("K2", 30.0821373, 0.20, 158.0, 200.9),
                    Constituent("K1", 15.0410686, 0.88, 206.0, 10.5),
                    Constituent("O1", 13.9430356, 0.56, 192.0, 113.8),
                    Constituent("P1", 14.9589314, 0.28, 204.0, 349.5),
                    Constituent("Q1", 13.3986609, 0.11, 184.0, 338.8)
                )
            )
        ).associateBy { it.key }
    }
}
