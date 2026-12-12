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
}
