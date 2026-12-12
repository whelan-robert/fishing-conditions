package org.fishingconditions

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.fishingconditions.data.remote.NdbcBuoyStation
import org.fishingconditions.data.remote.NoaaNdbcClient
import org.fishingconditions.data.remote.createHttpClient
import org.fishingconditions.data.remote.createSharedJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class NoaaNdbcClientTest {

    private val json = createSharedJson()
    private val textHeaders = headersOf(HttpHeaders.ContentType, "text/plain")

    private val sampleTxt = """
        #YY  MM DD hh mm WDIR WSPD GST  WVHT   DPD   APD MWD   PRES  ATMP  WTMP  DEWP  VIS PTDY  TIDE
        #yr  mo dy hr mn degT m/s  m/s     m   sec   sec degT   hPa  degC  degC  degC  nmi  hPa    ft
        2026 12 12 04 40 245  7.2  9.5    MM    MM    MM  MM 1015.4   8.0  10.0   6.0   MM   MM    MM
        2026 12 12 04 30 240  6.8  9.0    MM    MM    MM  MM 1015.2   8.0  10.0   6.0   MM   MM    MM
        2026 12 12 04 20 235  6.5  8.5  1.60  11.0   7.4 285 1015.0   7.9  10.1   5.9   MM   MM    MM
    """.trimIndent()

    @Test
    fun parsesSparseRealtimeTxtAndConvertsUnits() {
        val client = NoaaNdbcClient(createHttpClient(json, MockEngine { respond("", HttpStatusCode.OK) }))
        val station = NdbcBuoyStation("46087", "Neah Bay, WA", 48.493, -124.727)

        val obs = client.parseRealtimeTxt(sampleTxt, station, distanceKm = 12.4)
        assertNotNull(obs)
        assertEquals("46087", obs.stationId)
        assertEquals(245, obs.windDirectionDeg)
        assertEquals(7.2 * 1.94384449244, obs.windKnots!!, 0.05)
        assertEquals(9.5 * 1.94384449244, obs.windGustKnots!!, 0.05)
        // Merged from row 2 (20 min earlier) where wave sensor reported:
        assertEquals(1.60 * 3.280839895, obs.waveHeightFt!!, 0.05)
        assertEquals(11.0, obs.dominantPeriodSec!!, 0.01)
        assertEquals(7.4, obs.averagePeriodSec!!, 0.01)
        assertEquals(285, obs.waveDirectionDeg)
        assertEquals(50.0, obs.waterTempF!!, 0.05)
        assertEquals(46.4, obs.airTempF!!, 0.05)
        assertEquals(1015.4, obs.pressureHpa!!, 0.01)
        assertEquals(48.493, obs.latitude!!, 0.001)
        assertEquals(-124.727, obs.longitude!!, 0.001)

        val expectedEpoch = LocalDateTime(2026, 12, 12, 4, 40).toInstant(TimeZone.UTC).toEpochMilliseconds()
        assertEquals(expectedEpoch, obs.observedAtEpochMs)

        val lookup = NoaaNdbcClient.findStationById("46088")
        assertNotNull(lookup)
        assertEquals("New Dungeness, WA", lookup.name)
    }

    @Test
    fun findNearestBuoysSelectsAppropriatePnwStationsAndRejectsFarRegions() {
        val client = NoaaNdbcClient(createHttpClient(json, MockEngine { respond("", HttpStatusCode.OK) }))

        val neahBayNearest = client.findNearestBuoys(48.368, -124.625)
        assertEquals("46087", neahBayNearest.first().first.id)

        val admiraltyNearest = client.findNearestBuoys(48.144, -122.752)
        assertEquals("46088", admiraltyNearest.first().first.id)

        val westportNearest = client.findNearestBuoys(46.905, -124.115)
        assertEquals("46211", westportNearest.first().first.id)

        val cabo = client.findNearestBuoys(22.88, -109.90)
        assertTrue(cabo.isEmpty())
    }

    @Test
    fun cachesBuoyFetchesAndFallsBackWhenPrimaryBuoyReturns404() = runTest {
        val requestedUrls = mutableListOf<String>()
        val engine = MockEngine { request ->
            val url = request.url.toString()
            requestedUrls += url
            if (url.contains("46088.txt")) {
                respond("Not Found", HttpStatusCode.NotFound, textHeaders)
            } else {
                respond(sampleTxt, HttpStatusCode.OK, textHeaders)
            }
        }

        val client = NoaaNdbcClient(createHttpClient(json, engine))
        val t0 = 1_797_050_000_000L

        // Near Admiralty Inlet: closest is 46088 (404), should fall back to Halibut Bank (46146) or Neah Bay (46087)
        val first = client.fetchNearestObservation(48.144, -122.752, nowEpochMs = t0)
        assertNotNull(first)
        assertTrue(first.stationId != "46088")
        val requestsAfterFirst = requestedUrls.size
        assertEquals(2, requestsAfterFirst)

        // Second call near Neah Bay (if 46087 was cached) or same spot within 15 min:
        val secondSameArea = client.fetchNearestObservation(48.20, -122.80, nowEpochMs = t0 + 60_000L)
        assertNotNull(secondSameArea)
        // Wait: 46088 was 404 (not cached), so if fallback buoy wasn't cached yet vs was cached:
        // Directly query the resolved fallback buoy area twice to assert 15-min cache hit!
        val beforeRepeat = requestedUrls.size
        val repeatDirect = client.fetchNearestObservation(
            latitude = NoaaNdbcClient.stations.first { it.id == first.stationId }.latitude,
            longitude = NoaaNdbcClient.stations.first { it.id == first.stationId }.longitude,
            nowEpochMs = t0 + 120_000L
        )
        assertNotNull(repeatDirect)
        assertEquals(beforeRepeat, requestedUrls.size, "Expected cached buoy response within 15 minutes")
    }
}
