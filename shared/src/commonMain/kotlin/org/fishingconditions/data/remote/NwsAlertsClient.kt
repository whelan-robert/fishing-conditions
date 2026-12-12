package org.fishingconditions.data.remote

import org.fishingconditions.domain.model.WeatherAlert
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

class NwsAlertsClient(
    private val httpClient: HttpClient
) {
    suspend fun fetchAlerts(latitude: Double, longitude: Double): List<WeatherAlert> {
        if (!isLikelyUsTerritory(latitude, longitude)) return emptyList()
        return runCatching {
            val response: NwsAlertsResponse = httpClient.get("https://api.weather.gov/alerts/active") {
                parameter("point", "$latitude,$longitude")
                header("User-Agent", "FishingConditionsApp/1.0 (personal-kmp)")
                header("Accept", "application/geo+json")
            }.body()

            response.features.mapNotNull { feature ->
                val p = feature.properties ?: return@mapNotNull null
                val event = p.event?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                WeatherAlert(
                    id = feature.id ?: event,
                    event = event,
                    severity = p.severity ?: "Unknown",
                    headline = p.headline ?: event,
                    description = p.description ?: "",
                    expiresEpochMs = p.expires?.let {
                        runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull()
                    }
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun isLikelyUsTerritory(lat: Double, lon: Double): Boolean {
        // Continental US (WA, ID, etc.) + Alaska + Hawaii rough bounds
        val conus = lat in 24.5..49.5 && lon in -125.5..-66.5
        val alaska = lat in 51.0..71.5 && lon in -170.0..-129.0
        val hawaii = lat in 18.5..22.5 && lon in -161.0..-154.5
        return conus || alaska || hawaii
    }
}

@Serializable
private data class NwsAlertsResponse(
    val features: List<NwsAlertFeatureDto> = emptyList()
)

@Serializable
private data class NwsAlertFeatureDto(
    val id: String? = null,
    val properties: NwsAlertPropertiesDto? = null
)

@Serializable
private data class NwsAlertPropertiesDto(
    val event: String? = null,
    val severity: String? = null,
    val headline: String? = null,
    val description: String? = null,
    val expires: String? = null
)
