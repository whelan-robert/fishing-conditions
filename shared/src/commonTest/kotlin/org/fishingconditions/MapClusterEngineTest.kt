package org.fishingconditions

import org.fishingconditions.domain.engine.MapClusterEngine
import org.fishingconditions.domain.engine.MapPinItem
import org.fishingconditions.domain.model.ConditionAssessment
import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.FishingSpot
import org.fishingconditions.domain.model.PressureTrend
import org.fishingconditions.domain.model.SpotConditionsSnapshot
import org.fishingconditions.domain.model.SpotWithConditions
import org.fishingconditions.domain.model.WaterType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MapClusterEngineTest {

    private fun makeSpotWithRating(
        id: String,
        lat: Double,
        lon: Double,
        rating: ConditionRating?,
        isFavorite: Boolean = false
    ): SpotWithConditions {
        val spot = FishingSpot(
            id = id,
            name = "Spot $id",
            region = "Test",
            waterType = WaterType.SALTWATER_INSHORE,
            latitude = lat,
            longitude = lon,
            timeZoneId = "America/Los_Angeles",
            sortOrder = 0,
            isFavorite = isFavorite
        )
        val snapshot = rating?.let {
            SpotConditionsSnapshot(
                spotId = id,
                fetchedAtEpochMs = 1_797_050_000_000L,
                weather = emptyList(),
                marine = emptyList(),
                tides = null,
                currents = null,
                river = null,
                alerts = emptyList(),
                waterTempF = null,
                astronomy = emptyList(),
                assessment = ConditionAssessment(
                    rating = it,
                    score = 75,
                    reasons = emptyList(),
                    windAgainstTideWarning = null,
                    pressureTrend = PressureTrend.STEADY,
                    currentTideState = null,
                    nextTideExtreme = null,
                    bestWindows = emptyList()
                )
            )
        }
        return SpotWithConditions(spot = spot, snapshot = snapshot)
    }

    @Test
    fun emptyInputReturnsEmptyList() {
        assertTrue(MapClusterEngine.cluster(emptyList(), zoom = 8.0).isEmpty())
    }

    @Test
    fun nearbySpotsClusterAtLowZoomAndSeparateRegionsStayDistinct() {
        val puget1 = makeSpotWithRating("p1", 47.61, -122.42, ConditionRating.POOR, isFavorite = false)
        val puget2 = makeSpotWithRating("p2", 47.65, -122.39, ConditionRating.FAIR, isFavorite = true)
        val cabo = makeSpotWithRating("c1", 22.88, -109.90, ConditionRating.GOOD, isFavorite = false)

        val items = MapClusterEngine.cluster(listOf(puget1, puget2, cabo), zoom = 7.0)

        assertEquals(2, items.size)
        val cluster = assertIs<MapPinItem.Cluster>(items.first { it is MapPinItem.Cluster })
        assertEquals(2, cluster.count)
        assertEquals(ConditionRating.FAIR, cluster.bestRating)
        assertTrue(cluster.hasFavorite)

        val caboPin = assertIs<MapPinItem.Single>(items.first { it is MapPinItem.Single })
        assertEquals("c1", caboPin.item.spot.id)
    }

    @Test
    fun highZoomUnclustersAllSpotsIntoSingles() {
        val spots = listOf(
            makeSpotWithRating("s1", 47.61, -122.42, ConditionRating.GOOD),
            makeSpotWithRating("s2", 47.62, -122.41, ConditionRating.FAIR)
        )

        val items = MapClusterEngine.cluster(
            spots = spots,
            zoom = MapClusterEngine.DEFAULT_MAX_CLUSTER_ZOOM
        )

        assertEquals(2, items.size)
        assertTrue(items.all { it is MapPinItem.Single })
    }

    @Test
    fun bestRatingPrefersGoodOverFairOverPoor() {
        val spots = listOf(
            makeSpotWithRating("poor", 47.60, -122.40, ConditionRating.POOR),
            makeSpotWithRating("good", 47.61, -122.41, ConditionRating.GOOD),
            makeSpotWithRating("fair", 47.62, -122.42, ConditionRating.FAIR)
        )

        val items = MapClusterEngine.cluster(spots, zoom = 6.0)
        assertEquals(1, items.size)
        val cluster = assertIs<MapPinItem.Cluster>(items.single())
        assertEquals(ConditionRating.GOOD, cluster.bestRating)
        assertFalse(cluster.hasFavorite)
    }

    @Test
    fun zoomTargetForClusterComputesCenterZoomAndSpans() {
        val spots = listOf(
            makeSpotWithRating("a", 47.20, -122.60, ConditionRating.GOOD),
            makeSpotWithRating("b", 47.60, -122.20, ConditionRating.FAIR)
        )
        val cluster = assertIs<MapPinItem.Cluster>(MapClusterEngine.cluster(spots, zoom = 6.0).single())

        val target = MapClusterEngine.zoomTargetForCluster(
            cluster = cluster,
            currentZoom = 6.0,
            maxZoom = 15.0
        )

        assertEquals(47.40, target.centerLatitude, 1e-6)
        assertEquals(-122.40, target.centerLongitude, 1e-6)
        assertTrue(target.targetZoom >= MapClusterEngine.DEFAULT_MAX_CLUSTER_ZOOM)
        assertTrue(target.targetZoom <= 15.0)
        assertTrue(target.latSpanDegrees >= 0.4 * 1.45 - 1e-6)
        assertTrue(target.lonSpanDegrees >= 0.4 * 1.45 - 1e-6)
    }
}
