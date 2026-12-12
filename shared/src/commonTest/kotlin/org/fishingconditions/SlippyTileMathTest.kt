package org.fishingconditions

import org.fishingconditions.domain.engine.SlippyTileMath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SlippyTileMathTest {

    @Test
    fun seattleAndCaboCoordinatesMapToValidTiles() {
        for (zoom in 8..12) {
            val maxTile = (1 shl zoom) - 1
            val seattle = SlippyTileMath.latLonToTile(47.602, -122.358, zoom)
            assertTrue(seattle.tileX in 0..maxTile)
            assertTrue(seattle.tileY in 0..maxTile)
            assertTrue(seattle.fracX in 0.0..1.0)
            assertTrue(seattle.fracY in 0.0..1.0)

            val cabo = SlippyTileMath.latLonToTile(22.876, -109.895, zoom)
            assertTrue(cabo.tileX in 0..maxTile)
            assertTrue(cabo.tileY in 0..maxTile)
            assertTrue(cabo.fracX in 0.0..1.0)
            assertTrue(cabo.fracY in 0.0..1.0)
        }
    }

    @Test
    fun osmTileUrlFormatsCleanly() {
        val pos = SlippyTileMath.latLonToTile(47.602, -122.358, zoom = 10)
        assertEquals(
            "https://tile.openstreetmap.org/10/${pos.tileX}/${pos.tileY}.png",
            SlippyTileMath.osmTileUrl(pos.zoom, pos.tileX, pos.tileY)
        )
    }

    @Test
    fun worldPixelRoundTripsSeattleAndCabo() {
        val coords = listOf(
            47.602 to -122.358,
            22.876 to -109.895,
            43.615 to -116.202
        )
        for ((lat, lon) in coords) {
            for (zoom in listOf(4.5, 8.25, 10.0, 12.75)) {
                val px = SlippyTileMath.latLonToWorldPixel(lat, lon, zoom)
                val restored = SlippyTileMath.worldPixelToLatLon(px.x, px.y, zoom)
                assertEquals(lat, restored.latitude, absoluteTolerance = 1e-5)
                assertEquals(lon, restored.longitude, absoluteTolerance = 1e-5)
            }
        }
    }

    @Test
    fun openSeaMapSeamarkUrlFormatsCleanly() {
        assertEquals(
            "https://tiles.openseamap.org/seamark/10/163/357.png",
            SlippyTileMath.openSeaMapSeamarkTileUrl(zoom = 10, x = 163, y = 357)
        )
    }

    @Test
    fun fitTwoPointsFramesSpotAndBuoyWithinViewportBounds() {
        val spotLat = 47.305
        val spotLon = -122.514
        val buoyLat = 48.333
        val buoyLon = -123.179
        val viewportWidth = 640.0
        val viewportHeight = 336.0

        val fitted = SlippyTileMath.fitTwoPoints(
            latA = spotLat,
            lonA = spotLon,
            latB = buoyLat,
            lonB = buoyLon,
            widthPx = viewportWidth,
            heightPx = viewportHeight
        )

        assertTrue(fitted.zoom in 4.0..13.0)
        val centerPx = SlippyTileMath.latLonToWorldPixel(
            fitted.centerLatitude,
            fitted.centerLongitude,
            fitted.zoom
        )
        val spotPx = SlippyTileMath.latLonToWorldPixel(spotLat, spotLon, fitted.zoom)
        val buoyPx = SlippyTileMath.latLonToWorldPixel(buoyLat, buoyLon, fitted.zoom)
        assertTrue(kotlin.math.abs(spotPx.x - centerPx.x) < viewportWidth / 2.0)
        assertTrue(kotlin.math.abs(spotPx.y - centerPx.y) < viewportHeight / 2.0)
        assertTrue(kotlin.math.abs(buoyPx.x - centerPx.x) < viewportWidth / 2.0)
        assertTrue(kotlin.math.abs(buoyPx.y - centerPx.y) < viewportHeight / 2.0)

        val coincident = SlippyTileMath.fitTwoPoints(47.6, -122.3, 47.6, -122.3, 400.0, 200.0, maxZoom = 12.5)
        assertEquals(12.5, coincident.zoom)
    }

    @Test
    fun initialBearingDegComputesExpectedCardinalBearings() {
        val north = SlippyTileMath.initialBearingDeg(47.0, -122.0, 48.0, -122.0)
        assertEquals(0, north)

        val east = SlippyTileMath.initialBearingDeg(0.0, 0.0, 0.0, 5.0)
        assertEquals(90, east)

        val south = SlippyTileMath.initialBearingDeg(48.0, -122.0, 47.0, -122.0)
        assertEquals(180, south)

        val west = SlippyTileMath.initialBearingDeg(0.0, 5.0, 0.0, 0.0)
        assertEquals(270, west)

        val pointDefianceToNewDungeness = SlippyTileMath.initialBearingDeg(47.305, -122.514, 48.333, -123.179)
        assertTrue(pointDefianceToNewDungeness in 325..345, "Expected NNW bearing, got $pointDefianceToNewDungeness")
    }
}
