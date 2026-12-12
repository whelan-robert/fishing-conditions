package org.fishingconditions

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import org.fishingconditions.data.remote.ChsIwlsClient
import org.fishingconditions.data.remote.createHttpClient
import org.fishingconditions.data.remote.createSharedJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChsIwlsClientTest {

    private val json = createSharedJson()
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    @Test
    fun filtersPacificSalishStationsWithWaterLevelPredictions() = runTest {
        val engine = MockEngine { _ ->
            val body = """
                [
                  {
                    "id": "5cebf1df3d0f4a073c4bbce6",
                    "code": "07120",
                    "officialName": "Victoria Harbour",
                    "latitude": 48.424,
                    "longitude": -123.371,
                    "timeSeries": [{"code": "wlp"}, {"code": "wlp-hilo"}]
                  },
                  {
                    "id": "no-wlp",
                    "code": "07199",
                    "officialName": "Temp Only Station",
                    "latitude": 48.500,
                    "longitude": -123.400,
                    "timeSeries": [{"code": "wl1"}]
                  },
                  {
                    "id": "too-far-north",
                    "code": "09900",
                    "officialName": "Prince Rupert",
                    "latitude": 54.317,
                    "longitude": -130.324,
                    "timeSeries": [{"code": "wlp"}]
                  }
                ]
            """.trimIndent()
            respond(body, HttpStatusCode.OK, jsonHeaders)
        }

        val client = ChsIwlsClient(createHttpClient(json, engine))
        val stations = client.fetchPacificSalishStations()
        assertEquals(1, stations.size)
        assertEquals("07120", stations.first().code)
        assertEquals("Victoria Harbour", stations.first().name)
    }

    @Test
    fun fetchesMultiWindowChsTidesConvertsMetersToFeetAndClassifiesExtremes() = runTest {
        val requestedUrls = mutableListOf<String>()
        val engine = MockEngine { request ->
            val url = request.url.toString()
            requestedUrls += url
            val body = when {
                url.contains("/stations?") -> """
                    [
                      {
                        "id": "5cebf1df3d0f4a073c4bbce6",
                        "code": "07120",
                        "officialName": "Victoria Harbour",
                        "latitude": 48.424,
                        "longitude": -123.371,
                        "timeSeries": [{"code": "wlp"}, {"code": "wlp-hilo"}]
                      }
                    ]
                """.trimIndent()
                url.contains("time-series-code=wlp-hilo") -> """
                    [
                      {"eventDate": "2026-06-01T04:00:00Z", "value": 3.00},
                      {"eventDate": "2026-06-01T10:30:00Z", "value": 0.50},
                      {"eventDate": "2026-06-08T05:00:00Z", "value": 3.10}
                    ]
                """.trimIndent()
                else -> """
                    [
                      {"eventDate": "2026-06-01T00:00:00Z", "value": 2.00},
                      {"eventDate": "2026-06-01T01:00:00Z", "value": 2.50},
                      {"eventDate": "2026-06-08T00:00:00Z", "value": 2.10}
                    ]
                """.trimIndent()
            }
            respond(body, HttpStatusCode.OK, jsonHeaders)
        }

        val client = ChsIwlsClient(createHttpClient(json, engine))
        val startMs = Instant.parse("2026-06-01T00:00:00Z").toEpochMilliseconds()
        val forecast = client.fetchTides("CHS:07120", startMs, days = 11)

        assertTrue(forecast.stationName.contains("07120"))
        assertEquals("CHS IWLS", forecast.source)
        assertEquals(3, forecast.hourlyPoints.size)
        // 2.00 m -> ~6.56 ft
        assertEquals(2.00 * 3.280839895, forecast.hourlyPoints.first().heightFt, 0.02)

        assertEquals(3, forecast.extremes.size)
        assertTrue(forecast.extremes[0].isHigh)
        assertTrue(!forecast.extremes[1].isHigh)
        assertTrue(forecast.extremes[2].isHigh)

        // 11 days (>6d chunks) => 1 station lookup + 2 wlp + 2 wlp-hilo = 5 requests
        assertEquals(5, requestedUrls.size)
    }
}
