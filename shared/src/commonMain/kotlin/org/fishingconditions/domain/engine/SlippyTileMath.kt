package org.fishingconditions.domain.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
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

data class FittedViewport(
    val centerLatitude: Double,
    val centerLongitude: Double,
    val zoom: Double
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

    fun openSeaMapSeamarkTileUrl(zoom: Int, x: Int, y: Int): String =
        "https://tiles.openseamap.org/seamark/$zoom/$x/$y.png"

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

    fun fitTwoPoints(
        latA: Double,
        lonA: Double,
        latB: Double,
        lonB: Double,
        widthPx: Double,
        heightPx: Double,
        paddingFraction: Double = 0.24,
        minZoom: Double = 4.0,
        maxZoom: Double = 13.0,
        tileSize: Double = 256.0
    ): FittedViewport {
        val wA = latLonToWorldPixel(latA, lonA, zoom = 0.0, tileSize = tileSize)
        val wB = latLonToWorldPixel(latB, lonB, zoom = 0.0, tileSize = tileSize)
        val mid = worldPixelToLatLon(
            worldX = (wA.x + wB.x) / 2.0,
            worldY = (wA.y + wB.y) / 2.0,
            zoom = 0.0,
            tileSize = tileSize
        )
        val dx = abs(wA.x - wB.x)
        val dy = abs(wA.y - wB.y)
        val availW = max(widthPx * (1.0 - paddingFraction), 16.0)
        val availH = max(heightPx * (1.0 - paddingFraction), 16.0)
        val zoom = if (dx < 1e-6 && dy < 1e-6) {
            maxZoom
        } else {
            val zX = if (dx > 1e-6) log2(availW / dx) else maxZoom
            val zY = if (dy > 1e-6) log2(availH / dy) else maxZoom
            min(maxZoom, max(minZoom, min(zX, zY)))
        }
        return FittedViewport(
            centerLatitude = mid.latitude,
            centerLongitude = mid.longitude,
            zoom = zoom
        )
    }

    fun initialBearingDeg(
        latA: Double,
        lonA: Double,
        latB: Double,
        lonB: Double
    ): Int {
        val phi1 = latA * PI / 180.0
        val phi2 = latB * PI / 180.0
        val dLambda = (lonB - lonA) * PI / 180.0
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        val deg = atan2(y, x) * 180.0 / PI
        return ((deg.roundToInt() % 360) + 360) % 360
    }
}
