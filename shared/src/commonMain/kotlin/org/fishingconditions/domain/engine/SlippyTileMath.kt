package org.fishingconditions.domain.engine

import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan

data class TilePosition(
    val zoom: Int,
    val tileX: Int,
    val tileY: Int,
    val fracX: Double,
    val fracY: Double
)

data class WorldPixel(
    val x: Double,
    val y: Double
)

data class LatLon(
    val latitude: Double,
    val longitude: Double
)

object SlippyTileMath {
    fun latLonToTile(latitude: Double, longitude: Double, zoom: Int): TilePosition {
        val clampedLat = latitude.coerceIn(-85.0511, 85.0511)
        val n = (1 shl zoom).toDouble()
        val xExact = (longitude + 180.0) / 360.0 * n
        val latRad = clampedLat * PI / 180.0
        val yExact = (1.0 - asinh(tan(latRad)) / PI) / 2.0 * n

        val maxTile = (1 shl zoom) - 1
        val rawTileX = floor(xExact).toInt()
        val tileX = ((rawTileX % (1 shl zoom)) + (1 shl zoom)) % (1 shl zoom)
        val tileY = floor(yExact).toInt().coerceIn(0, maxTile)
        val fracX = (xExact - floor(xExact)).coerceIn(0.0, 0.9999)
        val fracY = (yExact - floor(yExact)).coerceIn(0.0, 0.9999)

        return TilePosition(
            zoom = zoom,
            tileX = tileX,
            tileY = tileY,
            fracX = fracX,
            fracY = fracY
        )
    }

    fun osmTileUrl(zoom: Int, x: Int, y: Int): String =
        "https://tile.openstreetmap.org/$zoom/$x/$y.png"

    fun latLonToWorldPixel(
        latitude: Double,
        longitude: Double,
        zoom: Double,
        tileSize: Double = 256.0
    ): WorldPixel {
        val clampedLat = latitude.coerceIn(-85.0511, 85.0511)
        val worldSize = tileSize * 2.0.pow(zoom)
        val x = (longitude + 180.0) / 360.0 * worldSize
        val latRad = clampedLat * PI / 180.0
        val y = (1.0 - asinh(tan(latRad)) / PI) / 2.0 * worldSize
        return WorldPixel(x = x, y = y)
    }

    fun worldPixelToLatLon(
        worldX: Double,
        worldY: Double,
        zoom: Double,
        tileSize: Double = 256.0
    ): LatLon {
        val worldSize = tileSize * 2.0.pow(zoom)
        val wrappedX = ((worldX % worldSize) + worldSize) % worldSize
        val clampedY = worldY.coerceIn(0.0, worldSize)
        val longitude = wrappedX / worldSize * 360.0 - 180.0
        val mercatorN = PI * (1.0 - 2.0 * clampedY / worldSize)
        val latitude = atan(sinh(mercatorN)) * 180.0 / PI
        return LatLon(latitude = latitude, longitude = longitude)
    }
}
