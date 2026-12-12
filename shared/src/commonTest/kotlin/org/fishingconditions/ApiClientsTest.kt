package org.fishingconditions

import org.fishingconditions.data.remote.NoaaCoopsClient
import org.fishingconditions.data.remote.NwsAlertsClient
import org.fishingconditions.data.remote.OpenMeteoClient
import org.fishingconditions.data.remote.UsgsWaterClient
import org.fishingconditions.data.remote.createHttpClient
import org.fishingconditions.data.remote.createSharedJson
import org.fishingconditions.domain.model.CurrentType
import org.fishingconditions.domain.model.HeightUnit
import org.fishingconditions.domain.model.RiverTrend
import org.fishingconditions.domain.model.UnitFormatter
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ApiClientsTest {

    private val json = createSharedJson()
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    @Test
    fun openMeteoParsesWeatherAndMarine() = runTest {
        val engine = MockEngine { request ->
            val host = request.url.host
            val body = if (host.contains("marine-api")) {
                """
                {
                  "hourly": {
                    "time": ["2026-06-01T00:00", "2026-06-01T01:00"],
                    "wave_height": [2.4, 2.8],
                    "wave_direction": [290.0, 295.0],
                    "wave_period": [8.0, 8.5],
                    "swell_wave_height": [1.9, 2.1],
                    "swell_wave_direction": [285.0, 285.0],
                    "swell_wave_period": [12.0, 12.0],
                    "sea_surface_temperature": [54.2, null]
                  }
                }
                """.trimIndent()
            } else {
                """
                {
                  "hourly": {
                    "time": ["2026-06-01T00:00", "2026-06-01T01:00"],
                    "temperature_2m": [61.5, 60.0],
                    "apparent_temperature": [60.0, 58.5],
                    "precipitation_probability": [10, 20],
                    "precipitation": [0.0, 0.02],
                    "cloud_cover": [25, 40],
                    "pressure_msl": [1016.2, 1016.8],
                    "wind_speed_10m": [8.5, 10.2],
                    "wind_direction_10m": [310.0, 315.0],
                    "wind_gusts_10m": [12.0, 14.5],
                    "weather_code": [1, 2],
                    "relative_humidity_2m": [82, 85],
                    "dew_point_2m": [54.0, 53.5],
                    "uv_index": [2.4, 1.8],
                    "visibility": [16093.44, 8046.72]
                  }
                }
                """.trimIndent()
            }
            respond(content = body, status = HttpStatusCode.OK, headers = jsonHeaders)
        }

        val client = OpenMeteoClient(createHttpClient(json, engine))
        val weather = client.fetchWeather(47.602, -122.358)
        assertEquals(2, weather.size)
        assertEquals(8.5, weather.first().windKnots)
        assertEquals(310, weather.first().windDirectionDeg)
        assertEquals(82, weather.first().relativeHumidityPct)
        assertEquals(54.0, weather.first().dewPointF)
        assertEquals(2.4, weather.first().uvIndex)
        assertEquals(10.0, weather.first().visibilityMiles!!, 0.01)
        assertEquals("0.02 in", UnitFormatter.formatPrecip(0.02, HeightUnit.FEET))
        assertEquals("2.5 mm", UnitFormatter.formatPrecip(0.10, HeightUnit.METERS))
        assertEquals("6.2 mi", UnitFormatter.formatVisibility(6.2, HeightUnit.FEET))
        assertEquals("10.0 km", UnitFormatter.formatVisibility(6.2137, HeightUnit.METERS))

        val marine = client.fetchMarine(47.602, -122.358)
        assertEquals(2, marine.size)
        assertEquals(2.4, marine.first().waveHeightFt)
        assertEquals(54.2, marine.first().seaSurfaceTempF)
    }

    @Test
    fun noaaCoopsParsesTidesAndCurrents() = runTest {
        val engine = MockEngine { request ->
            val product = request.url.parameters["product"]
            val interval = request.url.parameters["interval"]
            val body = when (product) {
                "predictions" -> if (interval == "hilo") {
                    """{"predictions":[{"t":"2026-06-01 05:12","v":"10.42","type":"H"},{"t":"2026-06-01 11:45","v":"-1.85","type":"L"}]}"""
                } else {
                    """{"predictions":[{"t":"2026-06-01 00:00","v":"5.10"},{"t":"2026-06-01 01:00","v":"6.40"}]}"""
                }
                "current_predictions" -> """
                    {"current_predictions":{"cp":[
                      {"Time":"2026-06-01 01:20","Type":"flood","Velocity_Major":"1.75","meanFloodDir":"165","meanEbbDir":"345"},
                      {"Time":"2026-06-01 04:50","Type":"slack","Velocity_Major":"0.00","meanFloodDir":"165","meanEbbDir":"345"}
                    ]}}
                """.trimIndent()
                else -> """{"data":[{"t":"2026-06-01 00:00","v":"50.8"}]}"""
            }
            respond(content = body, status = HttpStatusCode.OK, headers = jsonHeaders)
        }

        val client = NoaaCoopsClient(createHttpClient(json, engine))
        val tides = client.fetchTides("9447130", 1_780_272_000_000L)
        assertEquals(2, tides.hourlyPoints.size)
        assertEquals(2, tides.extremes.size)
        assertTrue(tides.extremes.first().isHigh)

        val currents = client.fetchCurrents("PUG1501", 1_780_272_000_000L)
        assertEquals(2, currents.events.size)
        assertEquals(CurrentType.FLOOD, currents.events.first().type)
        assertEquals(165, currents.events.first().directionDeg)

        val waterTemp = client.fetchLatestWaterTemp("9447130")
        assertEquals(50.8, waterTemp)
    }

    @Test
    fun usgsFiltersSentinelsAndComputesTrend() = runTest {
        val engine = MockEngine {
            val body = """
                {
                  "value": {
                    "timeSeries": [
                      {
                        "sourceInfo": {"siteName": "SKYKOMISH RIVER NEAR GOLD BAR, WA"},
                        "variable": {"variableCode": [{"value": "00060"}]},
                        "values": [{"value": [
                          {"value": "-999999", "dateTime": "2026-06-01T00:00:00.000-07:00"},
                          {"value": "1200", "dateTime": "2026-06-01T01:00:00.000-07:00"},
                          {"value": "1650", "dateTime": "2026-06-01T13:00:00.000-07:00"}
                        ]}]
                      },
                      {
                        "sourceInfo": {"siteName": "SKYKOMISH RIVER NEAR GOLD BAR, WA"},
                        "variable": {"variableCode": [{"value": "00065"}]},
                        "values": [{"value": [
                          {"value": "4.25", "dateTime": "2026-06-01T13:00:00.000-07:00"}
                        ]}]
                      },
                      {
                        "sourceInfo": {"siteName": "SKYKOMISH RIVER NEAR GOLD BAR, WA"},
                        "variable": {"variableCode": [{"value": "00010"}]},
                        "values": [{"value": [
                          {"value": "10.0", "dateTime": "2026-06-01T13:00:00.000-07:00"}
                        ]}]
                      }
                    ]
                  }
                }
            """.trimIndent()
            respond(content = body, status = HttpStatusCode.OK, headers = jsonHeaders)
        }

        val client = UsgsWaterClient(createHttpClient(json, engine))
        val river = client.fetchRiverData("12134500")
        assertEquals(2, river.history.size)
        assertNotNull(river.latest)
        assertEquals(1650.0, river.latest?.dischargeCfs)
        assertEquals(4.25, river.latest?.gageHeightFt)
        assertEquals(50.0, river.latest?.waterTempF)
        assertEquals(RiverTrend.RISING_FAST, river.trend)
    }

    @Test
    fun nwsAlertsParsesGeoJson() = runTest {
        val engine = MockEngine {
            val body = """
                {
                  "features": [
                    {
                      "id": "alert-1",
                      "properties": {
                        "event": "Small Craft Advisory",
                        "severity": "Moderate",
                        "headline": "Small Craft Advisory until 10 PM PDT",
                        "description": "West winds 15 to 25 kt.",
                        "expires": "2026-06-02T05:00:00Z"
                      }
                    }
                  ]
                }
            """.trimIndent()
            respond(content = body, status = HttpStatusCode.OK, headers = jsonHeaders)
        }

        val client = NwsAlertsClient(createHttpClient(json, engine))
        val alerts = client.fetchAlerts(47.602, -122.358)
        assertEquals(1, alerts.size)
        assertEquals("Small Craft Advisory", alerts.first().event)

        // Cabo San Lucas is outside US bounds, should skip NWS
        val mxAlerts = client.fetchAlerts(22.876, -109.895)
        assertTrue(mxAlerts.isEmpty())
    }
}
