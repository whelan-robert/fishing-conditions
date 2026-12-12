package org.fishingconditions.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import org.fishingconditions.domain.model.TideExtreme
import org.fishingconditions.domain.model.TideForecast
import org.fishingconditions.domain.model.TidePoint
import kotlin.math.min

data class ChsStationMeta(
    val internalId: String,
    val code: String,
    val name: String,
    val latitude: Double,
    val longitude: Double
)

class ChsIwlsClient(
    private val httpClient: HttpClient
) {
    private val cacheMutex = Mutex()
    private val stationCache = mutableMapOf<String, ChsStationMeta>()

    suspend fun fetchPacificSalishStations(): List<ChsStationMeta> {
        val dtos: List<ChsStationDto> = httpClient.get("$BASE_URL/stations") {
            parameter("chs-region-code", "PAC")
        }.body()

        val mapped = dtos.mapNotNull { dto ->
            val id = dto.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val code = dto.code?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = dto.officialName?.takeIf { it.isNotBlank() } ?: code
            val lat = dto.latitude ?: return@mapNotNull null
            val lon = dto.longitude ?: return@mapNotNull null
            val hasWlp = dto.timeSeries.any { it.code.equals("wlp", ignoreCase = true) }
            if (!hasWlp) return@mapNotNull null
            if (lat !in 48.2..49.8 || lon !in -125.6..-122.3) return@mapNotNull null
            ChsStationMeta(
                internalId = id,
                code = code,
                name = name,
                latitude = lat,
                longitude = lon
            )
        }.sortedBy { it.name }

        cacheMutex.withLock {
            mapped.forEach { stationCache[it.code] = it }
        }
        return mapped
    }

    suspend fun resolveStationByCode(code: String): ChsStationMeta? {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) return null

        cacheMutex.withLock {
            stationCache[trimmed]?.let { return it }
        }

        val dtos: List<ChsStationDto> = httpClient.get("$BASE_URL/stations") {
            parameter("code", trimmed)
        }.body()

        val found = dtos.firstNotNullOfOrNull { dto ->
            val id = dto.id?.takeIf { it.isNotBlank() } ?: return@firstNotNullOfOrNull null
            val stCode = dto.code?.takeIf { it.isNotBlank() } ?: trimmed
            val lat = dto.latitude ?: return@firstNotNullOfOrNull null
            val lon = dto.longitude ?: return@firstNotNullOfOrNull null
            ChsStationMeta(
                internalId = id,
                code = stCode,
                name = dto.officialName?.takeIf { it.isNotBlank() } ?: stCode,
                latitude = lat,
                longitude = lon
            )
        }

        if (found != null) {
            cacheMutex.withLock {
                stationCache[found.code] = found
            }
        }
        return found
    }

    suspend fun fetchTides(
        rawStationId: String,
        startEpochMs: Long,
        days: Int = 11
    ): TideForecast = coroutineScope {
        val code = extractChsCode(rawStationId)
        val meta = resolveStationByCode(code)
            ?: throw IllegalStateException("CHS station $code not found")

        val totalHours = (days.coerceAtLeast(1) * 24L)
        val chunkHours = 6 * 24L
        val windows = mutableListOf<Pair<Long, Long>>()
        var offsetHours = 0L
        while (offsetHours < totalHours) {
            val endHours = min(totalHours, offsetHours + chunkHours)
            windows += (startEpochMs + offsetHours * 3_600_000L) to (startEpochMs + endHours * 3_600_000L)
            offsetHours = endHours
        }

        val hourlyChunks = windows.map { (fromMs, toMs) ->
            async {
                runCatching {
                    fetchSeries(
                        internalId = meta.internalId,
                        seriesCode = "wlp",
                        fromMs = fromMs,
                        toMs = toMs,
                        resolution = "SIXTY_MINUTES"
                    )
                }.getOrElse { emptyList() }
            }
        }

        val hiloChunks = windows.map { (fromMs, toMs) ->
            async {
                runCatching {
                    fetchSeries(
                        internalId = meta.internalId,
                        seriesCode = "wlp-hilo",
                        fromMs = fromMs,
                        toMs = toMs,
                        resolution = null
                    )
                }.getOrElse { emptyList() }
            }
        }

        val hourly = hourlyChunks.awaitAll()
            .flatten()
            .distinctBy { it.first }
            .sortedBy { it.first }
            .map { (epochMs, heightFt) -> TidePoint(epochMs = epochMs, heightFt = heightFt) }

        val rawHilo = hiloChunks.awaitAll()
            .flatten()
            .distinctBy { it.first }
            .sortedBy { it.first }

        val extremes = if (rawHilo.size >= 2) {
            rawHilo.mapIndexed { idx, (epochMs, heightFt) ->
                val isHigh = when (idx) {
                    0 -> heightFt >= rawHilo[1].second
                    rawHilo.lastIndex -> heightFt > rawHilo[idx - 1].second
                    else -> heightFt >= rawHilo[idx - 1].second && heightFt >= rawHilo[idx + 1].second
                }
                TideExtreme(epochMs = epochMs, heightFt = heightFt, isHigh = isHigh)
            }
        } else {
            deriveExtremesFromHourly(hourly)
        }

        TideForecast(
            stationName = "CHS ${meta.name} (${meta.code})",
            source = "CHS IWLS",
            hourlyPoints = hourly,
            extremes = extremes
        )
    }

    private suspend fun fetchSeries(
        internalId: String,
        seriesCode: String,
        fromMs: Long,
        toMs: Long,
        resolution: String?
    ): List<Pair<Long, Double>> {
        val dtos: List<ChsDataPointDto> = httpClient.get("$BASE_URL/stations/$internalId/data") {
            parameter("time-series-code", seriesCode)
            parameter("from", Instant.fromEpochMilliseconds(fromMs).toString())
            parameter("to", Instant.fromEpochMilliseconds(toMs).toString())
            if (resolution != null) {
                parameter("resolution", resolution)
            }
        }.body()

        return dtos.mapNotNull { dto ->
            val rawDate = dto.eventDate ?: return@mapNotNull null
            val meters = dto.value ?: return@mapNotNull null
            val epochMs = runCatching { Instant.parse(rawDate).toEpochMilliseconds() }.getOrNull()
                ?: return@mapNotNull null
            epochMs to (meters * METERS_TO_FEET)
        }
    }

    private fun deriveExtremesFromHourly(hourly: List<TidePoint>): List<TideExtreme> {
        if (hourly.size < 3) return emptyList()
        val extremes = mutableListOf<TideExtreme>()
        for (i in 1 until hourly.lastIndex) {
            val prev = hourly[i - 1].heightFt
            val curr = hourly[i].heightFt
            val next = hourly[i + 1].heightFt
            val isPeak = curr > prev && curr >= next
            val isTrough = curr < prev && curr <= next
            if (isPeak || isTrough) {
                extremes += TideExtreme(
                    epochMs = hourly[i].epochMs,
                    heightFt = curr,
                    isHigh = isPeak
                )
            }
        }
        return extremes
    }

    companion object {
        private const val BASE_URL = "https://api-iwls.dfo-mpo.gc.ca/api/v1"
        private const val METERS_TO_FEET = 3.280839895
        const val PREFIX = "CHS:"

        fun isChsStationId(rawId: String?): Boolean =
            rawId?.trim()?.startsWith(PREFIX, ignoreCase = true) == true

        fun extractChsCode(rawId: String): String =
            rawId.trim().substringAfter(':').trim()
    }
}

@Serializable
private data class ChsTimeSeriesDto(
    val code: String? = null
)

@Serializable
private data class ChsStationDto(
    val id: String? = null,
    val code: String? = null,
    val officialName: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timeSeries: List<ChsTimeSeriesDto> = emptyList()
)

@Serializable
private data class ChsDataPointDto(
    val eventDate: String? = null,
    val value: Double? = null
)
