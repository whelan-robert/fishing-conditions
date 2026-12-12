package org.fishingconditions

import org.fishingconditions.data.local.SeedSpots
import org.fishingconditions.domain.model.DiscoveredStation
import org.fishingconditions.domain.model.DiscoverySource
import org.fishingconditions.domain.model.PinStationMatcher
import org.fishingconditions.domain.model.WaterType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PinStationMatcherTest {

    @Test
    fun pugetSoundPinPairsNearestTideAndCurrentStations() {
        val tides = listOf(
            DiscoveredStation(
                stationId = "9447130",
                name = "Seattle",
                source = DiscoverySource.NOAA_TIDES_WA,
                region = "Puget Sound",
                waterType = WaterType.SALTWATER_INSHORE,
                latitude = 47.602,
                longitude = -122.339,
                timeZoneId = "America/Los_Angeles",
                pairedTideStationId = "9447130"
            ),
            DiscoveredStation(
                stationId = "9446484",
                name = "Tacoma",
                source = DiscoverySource.NOAA_TIDES_WA,
                region = "Puget Sound",
                waterType = WaterType.SALTWATER_INSHORE,
                latitude = 47.270,
                longitude = -122.413,
                timeZoneId = "America/Los_Angeles",
                pairedTideStationId = "9446484"
            )
        )
        val currents = listOf(
            DiscoveredStation(
                stationId = "PUG1501",
                name = "Agate Passage",
                source = DiscoverySource.NOAA_CURRENTS_WA,
                region = "Puget Sound",
                waterType = WaterType.SALTWATER_INSHORE,
                latitude = 47.711,
                longitude = -122.564,
                timeZoneId = "America/Los_Angeles",
                pairedCurrentStationId = "PUG1501"
            )
        )

        val pairing = PinStationMatcher.pairStations(
            latitude = 47.620,
            longitude = -122.430,
            tideCandidates = tides,
            currentCandidates = currents,
            riverCandidates = emptyList()
        )

        assertEquals("Puget Sound", pairing.suggestedRegion)
        assertEquals("America/Los_Angeles", pairing.suggestedTimeZoneId)
        assertEquals(WaterType.SALTWATER_INSHORE, pairing.suggestedWaterType)
        assertEquals("9447130", pairing.noaaTideStationId)
        assertEquals("PUG1501", pairing.noaaCurrentStationId)
        assertNull(pairing.usgsSiteId)
        assertNull(pairing.harmonicStationKey)
        assertTrue(pairing.summary.contains("Tide 9447130"))
        assertTrue(pairing.summary.contains("Current PUG1501"))
    }

    @Test
    fun caboAndBajaSurPinsSelectOfflineHarmonicKeys() {
        val cabo = PinStationMatcher.pairStations(
            latitude = 22.875,
            longitude = -109.905,
            tideCandidates = emptyList(),
            currentCandidates = emptyList(),
            riverCandidates = emptyList()
        )
        assertEquals("Cabo San Lucas", cabo.suggestedRegion)
        assertEquals("America/Mazatlan", cabo.suggestedTimeZoneId)
        assertEquals(WaterType.SALTWATER_OFFSHORE, cabo.suggestedWaterType)
        assertEquals("cabo_san_lucas", cabo.harmonicStationKey)
        assertTrue(cabo.summary.contains("Offline Harmonic (cabo_san_lucas)"))

        val sanJose = PinStationMatcher.matchHarmonicKey(23.04, -109.69)
        assertEquals("san_jose_del_cabo", sanJose)

        val laPaz = PinStationMatcher.matchHarmonicKey(24.15, -110.30)
        assertEquals("la_paz", laPaz)
    }

    @Test
    fun idahoPinsAssignTimeZonesAndPairUsgsGauges() {
        val southernRiver = listOf(
            DiscoveredStation(
                stationId = "13185000",
                name = "Boise River Near Twin Springs, ID",
                source = DiscoverySource.USGS_RIVERS_ID,
                region = "Idaho",
                waterType = WaterType.RIVER,
                latitude = 43.661,
                longitude = -115.726,
                timeZoneId = "America/Boise",
                usgsSiteId = "13185000"
            )
        )

        val southPairing = PinStationMatcher.pairStations(
            latitude = 43.65,
            longitude = -115.75,
            tideCandidates = emptyList(),
            currentCandidates = emptyList(),
            riverCandidates = southernRiver
        )
        assertEquals("Idaho", southPairing.suggestedRegion)
        assertEquals("America/Boise", southPairing.suggestedTimeZoneId)
        assertEquals(WaterType.RIVER, southPairing.suggestedWaterType)
        assertEquals("13185000", southPairing.usgsSiteId)
        assertTrue(southPairing.summary.contains("USGS 13185000"))

        val panhandleRegion = PinStationMatcher.inferRegion(latitude = 46.5, longitude = -116.5)
        assertEquals("Idaho", panhandleRegion.region)
        assertEquals("America/Los_Angeles", panhandleRegion.timeZoneId)
        assertEquals(WaterType.RIVER, panhandleRegion.defaultWaterType)
    }

    @Test
    fun offlineFallbackPairsFromSeedSpotsWhenDiscoveryEmpty() {
        val pairing = PinStationMatcher.pairStations(
            latitude = 47.295,
            longitude = -122.548,
            tideCandidates = emptyList(),
            currentCandidates = emptyList(),
            riverCandidates = emptyList(),
            fallbackSpots = SeedSpots.defaults
        )

        assertEquals("Puget Sound", pairing.suggestedRegion)
        assertEquals(WaterType.SALTWATER_INSHORE, pairing.suggestedWaterType)
        assertTrue(!pairing.noaaTideStationId.isNullOrBlank())
        assertTrue(!pairing.noaaCurrentStationId.isNullOrBlank())
    }

    @Test
    fun outOfRangeCoordinatesProduceCleanNoStationSummary() {
        val pairing = PinStationMatcher.pairStations(
            latitude = 36.60,
            longitude = -121.89,
            tideCandidates = emptyList(),
            currentCandidates = emptyList(),
            riverCandidates = emptyList(),
            fallbackSpots = SeedSpots.defaults
        )

        assertEquals("Custom", pairing.suggestedRegion)
        assertNull(pairing.noaaTideStationId)
        assertNull(pairing.noaaCurrentStationId)
        assertNull(pairing.usgsSiteId)
        assertNull(pairing.harmonicStationKey)
        assertEquals(
            "No nearby NOAA/USGS station in range — weather & marine forecast ready",
            pairing.summary
        )
    }

    @Test
    fun expandedBajaSurAndBcGulfIslandsMatchExpectedRegionsAndStations() {
        assertEquals("east_cape", PinStationMatcher.matchHarmonicKey(23.67, -109.68))
        assertEquals("loreto", PinStationMatcher.matchHarmonicKey(26.02, -111.33))
        assertEquals("magdalena_bay", PinStationMatcher.matchHarmonicKey(24.78, -112.10))

        val loretoPairing = PinStationMatcher.pairStations(
            latitude = 26.01,
            longitude = -111.34,
            tideCandidates = emptyList(),
            currentCandidates = emptyList(),
            riverCandidates = emptyList()
        )
        assertEquals("Cabo San Lucas", loretoPairing.suggestedRegion)
        assertEquals("America/Mazatlan", loretoPairing.suggestedTimeZoneId)
        assertEquals("loreto", loretoPairing.harmonicStationKey)

        // Victoria Harbour / Haro overlap uses BC / Gulf Islands & CHS station
        val victoriaPairing = PinStationMatcher.pairStations(
            latitude = 48.42,
            longitude = -123.37,
            tideCandidates = listOf(
                DiscoveredStation(
                    stationId = "CHS:07120",
                    name = "Victoria Harbour",
                    source = DiscoverySource.CHS_TIDES_BC,
                    region = "BC / Gulf Islands",
                    waterType = WaterType.SALTWATER_INSHORE,
                    latitude = 48.424,
                    longitude = -123.371,
                    timeZoneId = "America/Vancouver",
                    pairedTideStationId = "CHS:07120"
                )
            ),
            currentCandidates = emptyList(),
            riverCandidates = emptyList()
        )
        assertEquals("BC / Gulf Islands", victoriaPairing.suggestedRegion)
        assertEquals("America/Vancouver", victoriaPairing.suggestedTimeZoneId)
        assertEquals("CHS:07120", victoriaPairing.noaaTideStationId)

        // Friday Harbor US San Juan remains Puget Sound / America/Los_Angeles
        val sanJuanRegion = PinStationMatcher.inferRegion(48.534, -123.017)
        assertEquals("Puget Sound", sanJuanRegion.region)
        assertEquals("America/Los_Angeles", sanJuanRegion.timeZoneId)
    }
}
