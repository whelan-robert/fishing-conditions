package org.fishingconditions.data.remote

import org.fishingconditions.domain.model.HourlyMarinePoint
import org.fishingconditions.domain.model.HourlyWeatherPoint
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

class OpenMeteoClient(
    private val httpClient: HttpClient
) {
    suspend fun fetchWeather(latitude: Double, longitude: Double): List<HourlyWeatherPoint> {
        val response: OpenMeteoWeatherResponse = httpClient.get("https://api.open-meteo.com/v1/forecast") {
            parameter("latitude", latitude)
            parameter("longitude", longitude)
            parameter(
                "hourly",
                "temperature_2m,apparent_temperature,precipitation_probability,precipitation,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m,weather_code,relative_humidity_2m,dew_point_2m,uv_index,visibility"
            )
            parameter("wind_speed_unit", "kn")
            parameter("temperature_unit", "fahrenheit")
            parameter("precipitation_unit", "inch")
            parameter("timezone", "UTC")
            parameter("forecast_days", 11)
        }.body()

        val h = response.hourly ?: return emptyList()
        return h.time.indices.mapNotNull { i ->
            val epochMs = parseUtcIsoToEpochMs(h.time[i]) ?: return@mapNotNull null
            HourlyWeatherPoint(
                epochMs = epochMs,
                tempF = h.temperature2m.getOrNull(i) ?: 55.0,
                feelsLikeF = h.apparentTemperature.getOrNull(i) ?: (h.temperature2m.getOrNull(i) ?: 55.0),
                windKnots = h.windSpeed10m.getOrNull(i) ?: 0.0,
                windGustKnots = h.windGusts10m.getOrNull(i) ?: (h.windSpeed10m.getOrNull(i) ?: 0.0),
                windDirectionDeg = h.windDirection10m.getOrNull(i)?.roundToInt() ?: 0,
                precipProbPct = h.precipitationProbability.getOrNull(i) ?: 0,
                precipInches = h.precipitation.getOrNull(i) ?: 0.0,
                cloudCoverPct = h.cloudCover.getOrNull(i) ?: 0,
                pressureHpa = h.pressureMsl.getOrNull(i) ?: 1013.25,
                weatherCode = h.weatherCode.getOrNull(i) ?: 0,
                relativeHumidityPct = h.relativeHumidity2m.getOrNull(i),
                dewPointF = h.dewPoint2m.getOrNull(i),
                uvIndex = h.uvIndex.getOrNull(i),
                visibilityMiles = h.visibility.getOrNull(i)?.let { it / 1609.344 }
            )
        }
    }

    suspend fun fetchMarine(latitude: Double, longitude: Double): List<HourlyMarinePoint> {
        val response: OpenMeteoMarineResponse = httpClient.get("https://marine-api.open-meteo.com/v1/marine") {
            parameter("latitude", latitude)
            parameter("longitude", longitude)
            parameter(
                "hourly",
                "wave_height,wave_direction,wave_period,swell_wave_height,swell_wave_direction,swell_wave_period,sea_surface_temperature"
            )
            parameter("length_unit", "imperial")
            parameter("temperature_unit", "fahrenheit")
            parameter("timezone", "UTC")
            parameter("forecast_days", 8)
        }.body()

        val h = response.hourly ?: return emptyList()
        return h.time.indices.mapNotNull { i ->
            val epochMs = parseUtcIsoToEpochMs(h.time[i]) ?: return@mapNotNull null
            HourlyMarinePoint(
                epochMs = epochMs,
                waveHeightFt = h.waveHeight.getOrNull(i),
                wavePeriodSec = h.wavePeriod.getOrNull(i),
                waveDirectionDeg = h.waveDirection.getOrNull(i)?.roundToInt(),
                swellHeightFt = h.swellWaveHeight.getOrNull(i),
                swellPeriodSec = h.swellWavePeriod.getOrNull(i),
                swellDirectionDeg = h.swellWaveDirection.getOrNull(i)?.roundToInt(),
                seaSurfaceTempF = h.seaSurfaceTemperature.getOrNull(i)
            )
        }
    }

    private fun parseUtcIsoToEpochMs(raw: String): Long? = runCatching {
        LocalDateTime.parse(raw.removeSuffix("Z")).toInstant(TimeZone.UTC).toEpochMilliseconds()
    }.getOrNull()
}

@Serializable
private data class OpenMeteoWeatherResponse(
    val hourly: HourlyWeatherDto? = null
)

@Serializable
private data class HourlyWeatherDto(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m") val temperature2m: List<Double?> = emptyList(),
    @SerialName("apparent_temperature") val apparentTemperature: List<Double?> = emptyList(),
    @SerialName("precipitation_probability") val precipitationProbability: List<Int?> = emptyList(),
    val precipitation: List<Double?> = emptyList(),
    @SerialName("cloud_cover") val cloudCover: List<Int?> = emptyList(),
    @SerialName("pressure_msl") val pressureMsl: List<Double?> = emptyList(),
    @SerialName("wind_speed_10m") val windSpeed10m: List<Double?> = emptyList(),
    @SerialName("wind_direction_10m") val windDirection10m: List<Double?> = emptyList(),
    @SerialName("wind_gusts_10m") val windGusts10m: List<Double?> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int?> = emptyList(),
    @SerialName("relative_humidity_2m") val relativeHumidity2m: List<Int?> = emptyList(),
    @SerialName("dew_point_2m") val dewPoint2m: List<Double?> = emptyList(),
    @SerialName("uv_index") val uvIndex: List<Double?> = emptyList(),
    val visibility: List<Double?> = emptyList()
)

@Serializable
private data class OpenMeteoMarineResponse(
    val hourly: HourlyMarineDto? = null
)

@Serializable
private data class HourlyMarineDto(
    val time: List<String> = emptyList(),
    @SerialName("wave_height") val waveHeight: List<Double?> = emptyList(),
    @SerialName("wave_direction") val waveDirection: List<Double?> = emptyList(),
    @SerialName("wave_period") val wavePeriod: List<Double?> = emptyList(),
    @SerialName("swell_wave_height") val swellWaveHeight: List<Double?> = emptyList(),
    @SerialName("swell_wave_direction") val swellWaveDirection: List<Double?> = emptyList(),
    @SerialName("swell_wave_period") val swellWavePeriod: List<Double?> = emptyList(),
    @SerialName("sea_surface_temperature") val seaSurfaceTemperature: List<Double?> = emptyList()
)
