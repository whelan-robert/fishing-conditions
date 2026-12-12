package org.fishingconditions

import org.fishingconditions.data.remote.NoaaCoopsClient
import org.fishingconditions.data.remote.UsgsWaterClient
import org.fishingconditions.data.remote.createHttpClient
import org.fishingconditions.data.remote.createSharedJson
import org.fishingconditions.domain.model.haversineKm
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StationDiscoveryTest {

    private val json = createSharedJson()
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
    private val textHeaders = headersOf(HttpHeaders.ContentType, "text/plain")

    @Test
    fun noaaMdapiFiltersRegionHandlesEmptyCoordsAndDeduplicatesCurrents() = runTest {
        val engine = MockEngine { request ->
            val type = request.url.parameters["type"]
            val body = if (type == "tidepredictions") {
                """
                {
                  "stations": [
                    {"id": "9447130", "name": "Seattle", "state": "WA", "lat": 47.602, "lng": -122.339, "type": "R"},
                    {"id": "9445016", "name": "Dabob Bay", "state": "WA", "lat": "47.768", "lng": "-122.845", "type": "S"},
                    {"id": "0000000", "name": "Bad Coords", "state": "WA", "lat": "", "lng": "", "type": "S"},
                    {"id": "8518750", "name": "The Battery", "state": "NY", "lat": 40.700, "lng": -74.014, "type": "R"}
                  ]
                }
                """.trimIndent()
            } else {
                """
                {
                  "stations": [
                    {"id": "PUG1501", "name": "Agate Passage", "state": "WA", "lat": 47.711, "lng": -122.564, "type": "S"},
                    {"id": "PUG1501", "name": "Agate Passage (Depth 2)", "state": "WA", "lat": 47.711, "lng": -122.564, "type": "S"},
                    {"id": "PUG1605", "name": "Possession Sound", "state": "WA", "lat": 47.904, "lng": -122.383, "type": "S"}
                  ]
                }
                """.trimIndent()
            }
            respond(content = body, status = HttpStatusCode.OK, headers = jsonHeaders)
        }

        val client = NoaaCoopsClient(createHttpClient(json, engine))
        val tides = client.fetchTideStationsInRegion()
        assertEquals(2, tides.size)
        assertTrue(tides.any { it.id == "9447130" })
        assertTrue(tides.any { it.id == "9445016" })

        val currents = client.fetchCurrentStationsInRegion()
        assertEquals(2, currents.size)
        assertEquals("Agate Passage", currents.first { it.id == "PUG1501" }.name)
    }

    @Test
    fun usgsRdbParsesActiveStreamsAndFormatsTitleCase() = runTest {
        val engine = MockEngine {
            val rdb = """
                # USGS National Water Information System
                # Retrieved: 2026-12-10
                agency_cd	site_no	station_nm	site_tp_cd	dec_lat_va	dec_long_va	coord_acy_cd	dec_coord_datum_cd
                5s	15s	50s	7s	16s	16s	1s	10s
                USGS	12134500	SKYKOMISH RIVER NEAR GOLD BAR, WA	ST	47.837500	-121.666389	F	NAD83
                USGS	12200500	SKAGIT RIVER NEAR MOUNT VERNON, WA	ST	48.445000	-122.334167	F	NAD83
                USGS	99999999	BAD ROW MISSING LON	ST	47.0	
            """.trimIndent()
            respond(content = rdb, status = HttpStatusCode.OK, headers = textHeaders)
        }

        val client = UsgsWaterClient(createHttpClient(json, engine))
        val sites = client.fetchActiveRiverSites("WA")
        assertEquals(2, sites.size)
        assertEquals("Skagit River Near Mount Vernon, WA", sites[0].name)
        assertEquals("Skykomish River Near Gold Bar, WA", sites[1].name)
    }

    @Test
    fun haversineKmComputesSeattleToAgatePassageDistance() {
        val dist = haversineKm(47.602, -122.339, 47.711, -122.564)
        assertTrue(dist in 18.0..24.0, "Expected ~20.7 km, got $dist")
    }
}
