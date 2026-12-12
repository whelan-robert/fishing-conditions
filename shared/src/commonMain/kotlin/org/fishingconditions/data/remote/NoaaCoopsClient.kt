package org.fishingconditions.data.remote

import org.fishingconditions.domain.model.CurrentEvent
import org.fishingconditions.domain.model.CurrentForecast
import org.fishingconditions.domain.model.CurrentType
import org.fishingconditions.domain.model.TideExtreme
import org.fishingconditions.domain.model.TideForecast
import org.fishingconditions.domain.model.TidePoint
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.roundToInt

data class NoaaStationMeta(
    val id: String,
    val name: String,
    val state: String,
    val latitude: Double,
    val longitude: Double,
    val stationType: String
)

class NoaaCoopsClient(
    private val httpClient: HttpClient
) {
    suspend fun fetchTides(
        stationId: String,
        startEpochMs: Long,
        rangeHours: Int = 264
    ): TideForecast = coroutineScope {
        val beginDate = formatNoaaDate(startEpochMs)

        val hourlyDeferred = async {
            httpClient.get(BASE_URL) {
                parameter("begin_date", beginDate)
                parameter("range", rangeHours)
                parameter("station", stationId)
                parameter("product", "predictions")
                parameter("datum", "MLLW")
                parameter("interval", "h")
                parameter("units", "english")
                parameter("time_zone", "gmt")
                parameter("format", "json")
                parameter("application", APP_NAME)
            }.body<NoaaPredictionsResponse>()
        }

        val hiloDeferred = async {
            httpClient.get(BASE_URL) {
                parameter("begin_date", beginDate)
                parameter("range", rangeHours)
                parameter("station", stationId)
                parameter("product", "predictions")
                parameter("datum", "MLLW")
                parameter("interval", "hilo")
                parameter("units", "english")
                parameter("time_zone", "gmt")
                parameter("format", "json")
                parameter("application", APP_NAME)
            }.body<NoaaPredictionsResponse>()
        }

        val hourly = hourlyDeferred.await().predictions.mapNotNull { dto ->
            val t = parseNoaaGmtTime(dto.t) ?: return@mapNotNull null
            val v = dto.v.toDoubleOrNull() ?: return@mapNotNull null
            TidePoint(epochMs = t, heightFt = v)
        }

        val extremes = hiloDeferred.await().predictions.mapNotNull { dto ->
            val t = parseNoaaGmtTime(dto.t) ?: return@mapNotNull null
            val v = dto.v.toDoubleOrNull() ?: return@mapNotNull null
            TideExtreme(
                epochMs = t,
                heightFt = v,
                isHigh = dto.type.equals("H", ignoreCase = true)
            )
        }

        TideForecast(
            stationName = "NOAA $stationId",
            source = "NOAA CO-OPS",
            hourlyPoints = hourly,
            extremes = extremes
        )
    }

    suspend fun fetchCurrents(
        stationId: String,
        startEpochMs: Long,
        rangeHours: Int = 264
    ): CurrentForecast {
        val beginDate = formatNoaaDate(startEpochMs)
        val response: NoaaCurrentsResponse = httpClient.get(BASE_URL) {
            parameter("begin_date", beginDate)
            parameter("range", rangeHours)
            parameter("station", stationId)
            parameter("product", "current_predictions")
            parameter("interval", "max_slack")
            parameter("units", "english")
            parameter("time_zone", "gmt")
            parameter("format", "json")
            parameter("application", APP_NAME)
        }.body()

        val events = response.currentPredictions?.cp.orEmpty().mapNotNull { dto ->
            val rawTime = dto.time ?: return@mapNotNull null
            val epochMs = parseNoaaGmtTime(rawTime) ?: return@mapNotNull null
            val type = when (dto.type?.lowercase()) {
                "flood" -> CurrentType.FLOOD
                "ebb" -> CurrentType.EBB
                else -> CurrentType.SLACK
            }
            val speed = dto.velocityMajor?.toDoubleOrNull() ?: 0.0
            val dir = when (type) {
                CurrentType.FLOOD -> dto.meanFloodDir?.toDoubleOrNull()?.roundToInt()
                CurrentType.EBB -> dto.meanEbbDir?.toDoubleOrNull()?.roundToInt()
                CurrentType.SLACK -> null
            }
            CurrentEvent(
                epochMs = epochMs,
                type = type,
                speedKnots = speed,
                directionDeg = dir
            )
        }.sortedBy { it.epochMs }

        return CurrentForecast(
            stationName = "NOAA $stationId",
            events = events
        )
    }

    suspend fun fetchLatestWaterTemp(stationId: String): Double? = runCatching {
        val response: NoaaWaterTempResponse = httpClient.get(BASE_URL) {
            parameter("date", "latest")
            parameter("station", stationId)
            parameter("product", "water_temperature")
            parameter("units", "english")
            parameter("time_zone", "gmt")
            parameter("format", "json")
            parameter("application", APP_NAME)
        }.body()
        response.data.lastOrNull()?.v?.toDoubleOrNull()
    }.getOrNull()

    suspend fun fetchTideStationsInRegion(
        minLat: Double = 46.2,
        maxLat: Double = 49.2,
        minLon: Double = -125.0,
        maxLon: Double = -121.8
    ): List<NoaaStationMeta> = fetchStationsByType(
        type = "tidepredictions",
        minLat = minLat,
        maxLat = maxLat,
        minLon = minLon,
        maxLon = maxLon
    )

    suspend fun fetchCurrentStationsInRegion(
        minLat: Double = 46.2,
        maxLat: Double = 49.2,
        minLon: Double = -125.0,
        maxLon: Double = -121.8
    ): List<NoaaStationMeta> = fetchStationsByType(
        type = "currentpredictions",
        minLat = minLat,
        maxLat = maxLat,
        minLon = minLon,
        maxLon = maxLon
    )

    private suspend fun fetchStationsByType(
        type: String,
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double
    ): List<NoaaStationMeta> {
        val response: NoaaMdapiStationsResponse = httpClient.get(MDAPI_URL) {
            parameter("type", type)
            timeout { requestTimeoutMillis = 25_000 }
        }.body()

        return response.stations.mapNotNull { dto ->
            val id = dto.id?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val name = dto.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val lat = dto.lat?.content?.toDoubleOrNull() ?: return@mapNotNull null
            val lon = dto.lng?.content?.toDoubleOrNull() ?: return@mapNotNull null
            if (lat !in minLat..maxLat || lon !in minLon..maxLon) return@mapNotNull null
            NoaaStationMeta(
                id = id,
                name = name,
                state = dto.state?.trim().orEmpty(),
                latitude = lat,
                longitude = lon,
                stationType = dto.type?.trim().orEmpty()
            )
        }.distinctBy { it.id }.sortedBy { it.name }
    }

    private fun formatNoaaDate(epochMs: Long): String {
        val dt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.UTC)
        val y = dt.year.toString().padStart(4, '0')
        val m = dt.monthNumber.toString().padStart(2, '0')
        val d = dt.dayOfMonth.toString().padStart(2, '0')
        return "$y$m$d"
    }

    private fun parseNoaaGmtTime(raw: String): Long? = runCatching {
        val normalized = raw.trim().replace(' ', 'T')
        LocalDateTime.parse(normalized).toInstant(TimeZone.UTC).toEpochMilliseconds()
    }.getOrNull()

    companion object {
        private const val BASE_URL = "https://api.tidesandcurrents.noaa.gov/api/prod/datagetter"
        private const val MDAPI_URL = "https://api.tidesandcurrents.noaa.gov/mdapi/prod/webapi/stations.json"
        private const val APP_NAME = "FishingConditionsKMP"
    }
}

@Serializable
private data class NoaaPredictionsResponse(
    val predictions: List<NoaaPredictionDto> = emptyList()
)

@Serializable
private data class NoaaPredictionDto(
    val t: String = "",
    val v: String = "",
    val type: String? = null
)

@Serializable
private data class NoaaCurrentsResponse(
    @SerialName("current_predictions") val currentPredictions: NoaaCurrentContainerDto? = null
)

@Serializable
private data class NoaaCurrentContainerDto(
    val cp: List<NoaaCurrentEventDto> = emptyList()
)

@Serializable
private data class NoaaCurrentEventDto(
    @SerialName("Time") val time: String? = null,
    @SerialName("Type") val type: String? = null,
    @SerialName("Velocity_Major") val velocityMajor: String? = null,
    val meanFloodDir: String? = null,
    val meanEbbDir: String? = null
)

@Serializable
private data class NoaaWaterTempResponse(
    val data: List<NoaaDataPointDto> = emptyList()
)

@Serializable
private data class NoaaDataPointDto(
    val t: String = "",
    val v: String = ""
)

@Serializable
private data class NoaaMdapiStationsResponse(
    val stations: List<NoaaMdapiStationDto> = emptyList()
)

@Serializable
private data class NoaaMdapiStationDto(
    val id: String? = null,
    val name: String? = null,
    val state: String? = null,
    val lat: JsonPrimitive? = null,
    val lng: JsonPrimitive? = null,
    val type: String? = null
)
