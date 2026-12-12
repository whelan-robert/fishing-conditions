package org.fishingconditions.data.remote

import org.fishingconditions.domain.model.RiverForecast
import org.fishingconditions.domain.model.RiverReading
import org.fishingconditions.domain.model.RiverTrend
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

data class UsgsSiteMeta(
    val siteId: String,
    val name: String,
    val stateCode: String,
    val latitude: Double,
    val longitude: Double
)

class UsgsWaterClient(
    private val httpClient: HttpClient
) {
    suspend fun fetchRiverData(siteId: String): RiverForecast {
        val response: UsgsIvResponse = httpClient.get("https://waterservices.usgs.gov/nwis/iv/") {
            parameter("format", "json")
            parameter("sites", siteId)
            parameter("parameterCd", "00060,00065,00010")
            parameter("period", "P2D")
            parameter("siteStatus", "all")
        }.body()

        val seriesList = response.value?.timeSeries.orEmpty()
        var siteName = "USGS $siteId"
        val hourlyBuckets = mutableMapOf<Long, MutableReading>()

        for (ts in seriesList) {
            ts.sourceInfo?.siteName?.takeIf { it.isNotBlank() }?.let { siteName = it }
            val paramCode = ts.variable?.variableCode?.firstOrNull()?.value ?: continue
            val values = ts.values.firstOrNull()?.value.orEmpty()

            for (entry in values) {
                val numeric = entry.value.toDoubleOrNull() ?: continue
                if (numeric <= -99999.0) continue
                val epochMs = runCatching { Instant.parse(entry.dateTime).toEpochMilliseconds() }.getOrNull()
                    ?: continue
                val hourBucket = (epochMs / 3_600_000L) * 3_600_000L
                val bucket = hourlyBuckets.getOrPut(hourBucket) { MutableReading(epochMs) }
                bucket.epochMs = epochMs

                when (paramCode) {
                    "00060" -> bucket.dischargeCfs = numeric
                    "00065" -> bucket.gageHeightFt = numeric
                    "00010" -> bucket.waterTempF = numeric * 9.0 / 5.0 + 32.0
                }
            }
        }

        val history = hourlyBuckets.entries
            .sortedBy { it.key }
            .map { (_, b) ->
                RiverReading(
                    epochMs = b.epochMs,
                    dischargeCfs = b.dischargeCfs,
                    gageHeightFt = b.gageHeightFt,
                    waterTempF = b.waterTempF
                )
            }

        val latest = history.lastOrNull()
        val trend = computeTrend(history)

        return RiverForecast(
            siteName = siteName,
            siteId = siteId,
            latest = latest,
            trend = trend,
            history = history
        )
    }

    suspend fun fetchActiveRiverSites(stateCode: String): List<UsgsSiteMeta> {
        val raw = httpClient.get("https://waterservices.usgs.gov/nwis/site/") {
            parameter("format", "rdb")
            parameter("stateCd", stateCode.uppercase())
            parameter("siteType", "ST")
            parameter("parameterCd", "00060")
            parameter("siteStatus", "active")
            timeout { requestTimeoutMillis = 25_000 }
        }.bodyAsText()

        val lines = raw.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .toList()
        if (lines.size < 3) return emptyList()

        val headers = lines[0].split('\t')
        val idIdx = headers.indexOf("site_no")
        val nameIdx = headers.indexOf("station_nm")
        val latIdx = headers.indexOf("dec_lat_va")
        val lonIdx = headers.indexOf("dec_long_va")
        if (idIdx < 0 || nameIdx < 0 || latIdx < 0 || lonIdx < 0) return emptyList()

        return lines.drop(2).mapNotNull { row ->
            val cols = row.split('\t')
            val id = cols.getOrNull(idIdx)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val rawName = cols.getOrNull(nameIdx)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val lat = cols.getOrNull(latIdx)?.trim()?.toDoubleOrNull() ?: return@mapNotNull null
            val lon = cols.getOrNull(lonIdx)?.trim()?.toDoubleOrNull() ?: return@mapNotNull null
            UsgsSiteMeta(
                siteId = id,
                name = formatUsgsSiteName(rawName),
                stateCode = stateCode.uppercase(),
                latitude = lat,
                longitude = lon
            )
        }.distinctBy { it.siteId }.sortedBy { it.name }
    }

    private fun formatUsgsSiteName(raw: String): String {
        val keepUpper = setOf("WA", "ID", "OR", "MT", "NF", "SF", "MF", "EF", "NR", "BL", "AB", "AT", "US", "SR")
        return raw.trim()
            .split(Regex("\\s+"))
            .joinToString(" ") { token ->
                val clean = token.trim(',')
                when {
                    clean in setOf("WA", "ID", "OR", "MT") -> token
                    clean.length <= 2 && clean in keepUpper -> token.lowercase()
                    else -> token.lowercase().replaceFirstChar { ch -> ch.uppercase() }
                }
            }
    }

    private fun computeTrend(history: List<RiverReading>): RiverTrend {
        val cfsPoints = history.mapNotNull { r -> r.dischargeCfs?.let { r.epochMs to it } }
        if (cfsPoints.size < 2) return RiverTrend.STEADY
        val latest = cfsPoints.last()
        val targetEarlierEpoch = latest.first - 12 * 3_600_000L
        val baseline = cfsPoints.minByOrNull { kotlin.math.abs(it.first - targetEarlierEpoch) } ?: cfsPoints.first()
        if (baseline.second <= 0.0) return RiverTrend.STEADY
        val pctChange = (latest.second - baseline.second) / baseline.second
        return when {
            pctChange >= 0.25 -> RiverTrend.RISING_FAST
            pctChange >= 0.08 -> RiverTrend.RISING
            pctChange <= -0.08 -> RiverTrend.FALLING
            else -> RiverTrend.STEADY
        }
    }

    private class MutableReading(
        var epochMs: Long,
        var dischargeCfs: Double? = null,
        var gageHeightFt: Double? = null,
        var waterTempF: Double? = null
    )
}

@Serializable
private data class UsgsIvResponse(
    val value: UsgsValueDto? = null
)

@Serializable
private data class UsgsValueDto(
    val timeSeries: List<UsgsTimeSeriesDto> = emptyList()
)

@Serializable
private data class UsgsTimeSeriesDto(
    val sourceInfo: UsgsSourceInfoDto? = null,
    val variable: UsgsVariableDto? = null,
    val values: List<UsgsValuesArrayDto> = emptyList()
)

@Serializable
private data class UsgsSourceInfoDto(
    val siteName: String? = null
)

@Serializable
private data class UsgsVariableDto(
    val variableCode: List<UsgsVariableCodeDto> = emptyList()
)

@Serializable
private data class UsgsVariableCodeDto(
    val value: String = ""
)

@Serializable
private data class UsgsValuesArrayDto(
    val value: List<UsgsEntryDto> = emptyList()
)

@Serializable
private data class UsgsEntryDto(
    val value: String = "",
    val dateTime: String = ""
)
