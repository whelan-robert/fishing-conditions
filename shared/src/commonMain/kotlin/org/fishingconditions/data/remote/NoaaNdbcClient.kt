package org.fishingconditions.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.fishingconditions.domain.model.BuoyObservation
import org.fishingconditions.domain.model.haversineKm
import kotlin.math.roundToInt

data class NdbcBuoyStation(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double
)

class NoaaNdbcClient(
    private val httpClient: HttpClient
) {
    private data class CachedRawBuoy(
        val rawText: String,
        val fetchedAtEpochMs: Long
    )

    private val cacheMutex = Mutex()
    private val rawCache = mutableMapOf<String, CachedRawBuoy>()

    fun findNearestBuoys(
        latitude: Double,
        longitude: Double,
        maxDistanceKm: Double = DEFAULT_MAX_DISTANCE_KM
    ): List<Pair<NdbcBuoyStation, Double>> =
        stations
            .map { station -> station to haversineKm(latitude, longitude, station.latitude, station.longitude) }
            .filter { it.second <= maxDistanceKm }
            .sortedBy { it.second }

    suspend fun fetchNearestObservation(
        latitude: Double,
        longitude: Double,
        nowEpochMs: Long = Clock.System.now().toEpochMilliseconds()
    ): BuoyObservation? {
        val candidates = findNearestBuoys(latitude, longitude)
        for ((station, distanceKm) in candidates.take(2)) {
            val raw = fetchRealtimeTxtCached(station.id, nowEpochMs) ?: continue
            val parsed = parseRealtimeTxt(raw, station, distanceKm)
            if (parsed != null) return parsed
        }
        return null
    }

    private suspend fun fetchRealtimeTxtCached(stationId: String, nowEpochMs: Long): String? {
        cacheMutex.withLock {
            val existing = rawCache[stationId]
            if (existing != null && (nowEpochMs - existing.fetchedAtEpochMs) < BUOY_CACHE_TTL_MS) {
                return existing.rawText
            }
        }

        val fetched = runCatching {
            val response = httpClient.get("https://www.ndbc.noaa.gov/data/realtime2/$stationId.txt")
            if (response.status.value in 200..299) response.bodyAsText() else null
        }.getOrNull() ?: return null

        cacheMutex.withLock {
            rawCache[stationId] = CachedRawBuoy(rawText = fetched, fetchedAtEpochMs = nowEpochMs)
        }
        return fetched
    }

    fun parseRealtimeTxt(
        rawText: String,
        station: NdbcBuoyStation,
        distanceKm: Double
    ): BuoyObservation? {
        val lines = rawText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (lines.isEmpty()) return null

        val headerLine = lines.first()
        val headerTokens = headerLine.removePrefix("#").trim().split(WHITESPACE_REGEX)
        val colIndex = headerTokens.withIndex().associate { (idx, name) -> name to idx }

        val yyIdx = colIndex["YY"] ?: colIndex["YYYY"] ?: return null
        val moIdx = colIndex["MM"] ?: return null
        val ddIdx = colIndex["DD"] ?: return null
        val hhIdx = colIndex["hh"] ?: return null
        val mmIdx = colIndex["mm"] ?: return null

        val wdirIdx = colIndex["WDIR"]
        val wspdIdx = colIndex["WSPD"]
        val gstIdx = colIndex["GST"]
        val wvhtIdx = colIndex["WVHT"]
        val dpdIdx = colIndex["DPD"]
        val apdIdx = colIndex["APD"]
        val mwdIdx = colIndex["MWD"]
        val presIdx = colIndex["PRES"]
        val atmpIdx = colIndex["ATMP"]
        val wtmpIdx = colIndex["WTMP"]

        var latestEpochMs: Long? = null
        var rowsRead = 0

        var wdirDeg: Int? = null
        var windKnots: Double? = null
        var windGustKnots: Double? = null
        var waveHeightFt: Double? = null
        var dominantPeriodSec: Double? = null
        var averagePeriodSec: Double? = null
        var waveDirectionDeg: Int? = null
        var pressureHpa: Double? = null
        var airTempF: Double? = null
        var waterTempF: Double? = null

        for (line in lines.drop(1)) {
            if (line.startsWith("#")) continue
            val tokens = line.split(WHITESPACE_REGEX)
            val epochMs = parseTimestampMs(tokens, yyIdx, moIdx, ddIdx, hhIdx, mmIdx) ?: continue

            val newest = latestEpochMs ?: epochMs.also { latestEpochMs = it }
            if ((newest - epochMs) > MERGE_WINDOW_MS || rowsRead >= MAX_ROWS_TO_MERGE) break
            rowsRead++

            if (wdirDeg == null) wdirDeg = parseDouble(tokens, wdirIdx)?.roundToInt()
            if (windKnots == null) windKnots = parseDouble(tokens, wspdIdx)?.let { it * MS_TO_KNOTS }
            if (windGustKnots == null) windGustKnots = parseDouble(tokens, gstIdx)?.let { it * MS_TO_KNOTS }
            if (waveHeightFt == null) waveHeightFt = parseDouble(tokens, wvhtIdx)?.let { it * METERS_TO_FEET }
            if (dominantPeriodSec == null) dominantPeriodSec = parseDouble(tokens, dpdIdx)
            if (averagePeriodSec == null) averagePeriodSec = parseDouble(tokens, apdIdx)
            if (waveDirectionDeg == null) waveDirectionDeg = parseDouble(tokens, mwdIdx)?.roundToInt()
            if (pressureHpa == null) pressureHpa = parseDouble(tokens, presIdx)
            if (airTempF == null) airTempF = parseDouble(tokens, atmpIdx)?.let { it * 9.0 / 5.0 + 32.0 }
            if (waterTempF == null) waterTempF = parseDouble(tokens, wtmpIdx)?.let { it * 9.0 / 5.0 + 32.0 }
        }

        val observedAt = latestEpochMs ?: return null
        val hasAnyMetric = listOf(
            waveHeightFt,
            dominantPeriodSec,
            averagePeriodSec,
            waveDirectionDeg,
            windKnots,
            windGustKnots,
            wdirDeg,
            waterTempF,
            airTempF,
            pressureHpa
        ).any { it != null }
        if (!hasAnyMetric) return null

        return BuoyObservation(
            stationId = station.id,
            stationName = station.name,
            distanceKm = distanceKm,
            observedAtEpochMs = observedAt,
            waveHeightFt = waveHeightFt,
            dominantPeriodSec = dominantPeriodSec,
            averagePeriodSec = averagePeriodSec,
            waveDirectionDeg = waveDirectionDeg,
            windKnots = windKnots,
            windGustKnots = windGustKnots,
            windDirectionDeg = wdirDeg,
            waterTempF = waterTempF,
            airTempF = airTempF,
            pressureHpa = pressureHpa,
            latitude = station.latitude,
            longitude = station.longitude
        )
    }

    private fun parseTimestampMs(
        tokens: List<String>,
        yyIdx: Int,
        moIdx: Int,
        ddIdx: Int,
        hhIdx: Int,
        mmIdx: Int
    ): Long? {
        val rawYear = tokens.getOrNull(yyIdx)?.toIntOrNull() ?: return null
        val year = if (rawYear < 100) 2000 + rawYear else rawYear
        val month = tokens.getOrNull(moIdx)?.toIntOrNull() ?: return null
        val day = tokens.getOrNull(ddIdx)?.toIntOrNull() ?: return null
        val hour = tokens.getOrNull(hhIdx)?.toIntOrNull() ?: return null
        val minute = tokens.getOrNull(mmIdx)?.toIntOrNull() ?: return null
        return runCatching {
            LocalDateTime(year, month, day, hour, minute).toInstant(TimeZone.UTC).toEpochMilliseconds()
        }.getOrNull()
    }

    private fun parseDouble(tokens: List<String>, idx: Int?): Double? {
        if (idx == null || idx !in tokens.indices) return null
        val raw = tokens[idx]
        if (raw.equals("MM", ignoreCase = true)) return null
        return raw.toDoubleOrNull()
    }

    companion object {
        private val WHITESPACE_REGEX = Regex("\\s+")
        private const val METERS_TO_FEET = 3.280839895
        private const val MS_TO_KNOTS = 1.94384449244
        private const val BUOY_CACHE_TTL_MS = 15 * 60_000L
        private const val MERGE_WINDOW_MS = 3 * 3_600_000L
        private const val MAX_ROWS_TO_MERGE = 12
        const val DEFAULT_MAX_DISTANCE_KM = 185.0

        val stations: List<NdbcBuoyStation> = listOf(
            NdbcBuoyStation("46088", "New Dungeness, WA", 48.333, -123.179),
            NdbcBuoyStation("46087", "Neah Bay, WA", 48.493, -124.727),
            NdbcBuoyStation("46041", "Cape Elizabeth, WA", 47.353, -124.731),
            NdbcBuoyStation("46211", "Grays Harbor, WA", 46.857, -124.244),
            NdbcBuoyStation("46029", "Columbia River Bar, WA/OR", 46.143, -124.487),
            NdbcBuoyStation("46146", "Halibut Bank, BC", 49.340, -123.727)
        )

        fun findStationById(stationId: String): NdbcBuoyStation? =
            stations.firstOrNull { it.id == stationId }
    }
}
