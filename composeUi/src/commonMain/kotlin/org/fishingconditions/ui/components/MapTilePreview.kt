package org.fishingconditions.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.fishingconditions.domain.engine.SlippyTileMath
import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.HeightUnit
import org.fishingconditions.domain.model.UnitFormatter
import org.fishingconditions.ui.platform.PlatformMapTileLoader
import org.fishingconditions.ui.theme.MaritimeColors
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt

private fun pinColorForRating(rating: ConditionRating?): Color = when (rating) {
    ConditionRating.GOOD -> MaritimeColors.GoodGreen
    ConditionRating.FAIR -> MaritimeColors.FairAmber
    ConditionRating.POOR -> MaritimeColors.PoorRed
    null -> MaritimeColors.MarineTeal
}

@Composable
fun SpotMapTileThumbnail(
    latitude: Double,
    longitude: Double,
    rating: ConditionRating?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pos = remember(latitude, longitude) {
        SlippyTileMath.latLonToTile(latitude, longitude, zoom = 10)
    }
    var tileBitmap by remember(pos) { mutableStateOf<ImageBitmap?>(null) }
    var seamarkBitmap by remember(pos) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(pos) {
        tileBitmap = PlatformMapTileLoader.loadTile(pos.zoom, pos.tileX, pos.tileY)
        seamarkBitmap = PlatformMapTileLoader.loadSeamarkTile(pos.zoom, pos.tileX, pos.tileY)
    }

    val pinColor = pinColorForRating(rating)

    Box(
        modifier = modifier
            .size(80.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
    ) {
        if (tileBitmap != null) {
            Image(
                bitmap = tileBitmap!!,
                contentDescription = "Open map for spot",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (seamarkBitmap != null) {
            Image(
                bitmap = seamarkBitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val px = (pos.fracX * size.width).toFloat().coerceIn(10f, size.width - 10f)
            val py = (pos.fracY * size.height).toFloat().coerceIn(10f, size.height - 10f)
            drawCircle(color = Color.White, radius = 11f, center = Offset(px, py))
            drawCircle(color = pinColor, radius = 7.5f, center = Offset(px, py))
        }

        Surface(
            color = Color.Black.copy(alpha = 0.55f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.OpenInFull,
                contentDescription = "Expand map",
                tint = Color.White,
                modifier = Modifier
                    .padding(3.dp)
                    .size(11.dp)
            )
        }
    }
}

@Composable
fun SpotMapPreviewBanner(
    latitude: Double,
    longitude: Double,
    rating: ConditionRating?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pos = remember(latitude, longitude) {
        SlippyTileMath.latLonToTile(latitude, longitude, zoom = 10)
    }
    var leftTile by remember(pos) { mutableStateOf<ImageBitmap?>(null) }
    var centerTile by remember(pos) { mutableStateOf<ImageBitmap?>(null) }
    var rightTile by remember(pos) { mutableStateOf<ImageBitmap?>(null) }
    var leftSeamark by remember(pos) { mutableStateOf<ImageBitmap?>(null) }
    var centerSeamark by remember(pos) { mutableStateOf<ImageBitmap?>(null) }
    var rightSeamark by remember(pos) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(pos) {
        leftTile = PlatformMapTileLoader.loadTile(pos.zoom, pos.tileX - 1, pos.tileY)
        centerTile = PlatformMapTileLoader.loadTile(pos.zoom, pos.tileX, pos.tileY)
        rightTile = PlatformMapTileLoader.loadTile(pos.zoom, pos.tileX + 1, pos.tileY)
        leftSeamark = PlatformMapTileLoader.loadSeamarkTile(pos.zoom, pos.tileX - 1, pos.tileY)
        centerSeamark = PlatformMapTileLoader.loadSeamarkTile(pos.zoom, pos.tileX, pos.tileY)
        rightSeamark = PlatformMapTileLoader.loadSeamarkTile(pos.zoom, pos.tileX + 1, pos.tileY)
    }

    val pinColor = pinColorForRating(rating)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            listOf(
                leftTile to leftSeamark,
                centerTile to centerSeamark,
                rightTile to rightSeamark
            ).forEach { (bmp, seamark) ->
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (seamark != null) {
                        Image(
                            bitmap = seamark,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            // Pin lies within the middle tile (index 1 of 3)
            val tileWidth = size.width / 3f
            val px = tileWidth + (pos.fracX * tileWidth).toFloat()
            val py = (pos.fracY * size.height).toFloat().coerceIn(16f, size.height - 16f)
            drawCircle(
                color = pinColor.copy(alpha = 0.25f),
                radius = 28f,
                center = Offset(px, py)
            )
            drawCircle(color = Color.White, radius = 14f, center = Offset(px, py))
            drawCircle(color = pinColor, radius = 9.5f, center = Offset(px, py))
            drawCircle(
                color = Color.Black.copy(alpha = 0.25f),
                radius = 14f,
                center = Offset(px, py),
                style = Stroke(width = 1.5f)
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            shape = RoundedCornerShape(999.dp),
            shadowElevation = 2.dp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInFull,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Open full map & all spots",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Surface(
            color = Color.Black.copy(alpha = 0.6f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            Text(
                text = "${UnitFormatter.formatDecimal(latitude, 3)}, ${UnitFormatter.formatDecimal(longitude, 3)}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun BuoyRelativeMapCard(
    spotLatitude: Double,
    spotLongitude: Double,
    spotRating: ConditionRating?,
    buoyLatitude: Double,
    buoyLongitude: Double,
    buoyId: String,
    distanceKm: Double,
    heightUnit: HeightUnit,
    modifier: Modifier = Modifier
) {
    val spotPinColor = pinColorForRating(spotRating)
    val buoyPinColor = Color(0xFFF59E0B)
    val bearingDeg = remember(spotLatitude, spotLongitude, buoyLatitude, buoyLongitude) {
        SlippyTileMath.initialBearingDeg(spotLatitude, spotLongitude, buoyLatitude, buoyLongitude)
    }
    val distanceLabel = remember(distanceKm, heightUnit) {
        if (heightUnit == HeightUnit.FEET) {
            val miles = distanceKm * 0.621371
            if (miles >= 10.0) "${miles.roundToInt()} mi" else "${UnitFormatter.formatDecimal(miles, 1)} mi"
        } else {
            "${distanceKm.roundToInt()} km"
        }
    }
    val bearingCardinal = remember(bearingDeg) { UnitFormatter.compassCardinal(bearingDeg) }

    val baseTiles = remember { mutableStateMapOf<String, ImageBitmap>() }
    val seamarkTiles = remember { mutableStateMapOf<String, ImageBitmap>() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(168.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFDCE7EE))
            .clipToBounds()
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val tileSizePx = 256.0

        val viewport = remember(spotLatitude, spotLongitude, buoyLatitude, buoyLongitude, widthPx, heightPx) {
            SlippyTileMath.fitTwoPoints(
                latA = spotLatitude,
                lonA = spotLongitude,
                latB = buoyLatitude,
                lonB = buoyLongitude,
                widthPx = widthPx.toDouble(),
                heightPx = heightPx.toDouble(),
                paddingFraction = 0.28,
                minZoom = 4.0,
                maxZoom = 12.5,
                tileSize = tileSizePx
            )
        }

        val tileZoom = viewport.zoom.toInt().coerceIn(4, 12)
        val scaleFromTileZoom = 2.0.pow(viewport.zoom - tileZoom)
        val tileDrawPx = tileSizePx * scaleFromTileZoom

        val centerWorld = SlippyTileMath.latLonToWorldPixel(
            latitude = viewport.centerLatitude,
            longitude = viewport.centerLongitude,
            zoom = viewport.zoom,
            tileSize = tileSizePx
        )
        val topLeftWorldX = centerWorld.x - widthPx / 2.0
        val topLeftWorldY = centerWorld.y - heightPx / 2.0

        val tileCount = 1 shl tileZoom
        val minTileX = floor(topLeftWorldX / tileDrawPx).toInt()
        val maxTileX = ceil((topLeftWorldX + widthPx) / tileDrawPx).toInt()
        val minTileY = floor(topLeftWorldY / tileDrawPx).toInt().coerceIn(0, tileCount - 1)
        val maxTileY = ceil((topLeftWorldY + heightPx) / tileDrawPx).toInt().coerceIn(0, tileCount - 1)

        LaunchedEffect(tileZoom, minTileX, maxTileX, minTileY, maxTileY) {
            coroutineScope {
                for (tx in minTileX..maxTileX) {
                    val wrappedX = ((tx % tileCount) + tileCount) % tileCount
                    for (ty in minTileY..maxTileY) {
                        val key = "${tileZoom}_${wrappedX}_$ty"
                        if (!baseTiles.containsKey(key)) {
                            launch {
                                PlatformMapTileLoader.loadTile(tileZoom, wrappedX, ty)?.let { bmp ->
                                    baseTiles[key] = bmp
                                }
                            }
                        }
                        if (!seamarkTiles.containsKey(key)) {
                            launch {
                                PlatformMapTileLoader.loadSeamarkTile(tileZoom, wrappedX, ty)?.let { bmp ->
                                    seamarkTiles[key] = bmp
                                }
                            }
                        }
                    }
                }
            }
        }

        fun projectPoint(lat: Double, lon: Double): Offset {
            val pt = SlippyTileMath.latLonToWorldPixel(lat, lon, viewport.zoom, tileSizePx)
            val worldW = tileSizePx * 2.0.pow(viewport.zoom)
            var dx = pt.x - centerWorld.x
            if (dx > worldW / 2.0) dx -= worldW
            if (dx < -worldW / 2.0) dx += worldW
            val sx = (widthPx / 2.0 + dx).toFloat()
            val sy = (heightPx / 2.0 + (pt.y - centerWorld.y)).toFloat()
            return Offset(sx, sy)
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            for (tx in minTileX..maxTileX) {
                val wrappedX = ((tx % tileCount) + tileCount) % tileCount
                val drawX = (tx * tileDrawPx - topLeftWorldX).roundToInt()
                val drawNextX = ((tx + 1) * tileDrawPx - topLeftWorldX).roundToInt()
                val dstW = (drawNextX - drawX).coerceAtLeast(1)

                for (ty in minTileY..maxTileY) {
                    val key = "${tileZoom}_${wrappedX}_$ty"
                    val drawY = (ty * tileDrawPx - topLeftWorldY).roundToInt()
                    val drawNextY = ((ty + 1) * tileDrawPx - topLeftWorldY).roundToInt()
                    val dstH = (drawNextY - drawY).coerceAtLeast(1)
                    baseTiles[key]?.let { bmp ->
                        drawImage(
                            image = bmp,
                            dstOffset = IntOffset(drawX, drawY),
                            dstSize = IntSize(dstW, dstH)
                        )
                    }
                    seamarkTiles[key]?.let { seamarkBmp ->
                        drawImage(
                            image = seamarkBmp,
                            dstOffset = IntOffset(drawX, drawY),
                            dstSize = IntSize(dstW, dstH)
                        )
                    }
                }
            }

            val spotPos = projectPoint(spotLatitude, spotLongitude)
            val buoyPos = projectPoint(buoyLatitude, buoyLongitude)

            drawLine(
                color = Color(0xFF0F172A).copy(alpha = 0.7f),
                start = spotPos,
                end = buoyPos,
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )

            // Fishing spot marker
            drawCircle(color = spotPinColor.copy(alpha = 0.28f), radius = 16.dp.toPx(), center = spotPos)
            drawCircle(color = Color.White, radius = 9.dp.toPx(), center = spotPos)
            drawCircle(
                color = Color.Black.copy(alpha = 0.25f),
                radius = 9.dp.toPx(),
                center = spotPos,
                style = Stroke(width = 1.5f)
            )
            drawCircle(color = spotPinColor, radius = 6.dp.toPx(), center = spotPos)

            // NDBC buoy marker
            drawCircle(color = buoyPinColor.copy(alpha = 0.30f), radius = 16.dp.toPx(), center = buoyPos)
            drawCircle(color = Color(0xFF0F172A), radius = 9.dp.toPx(), center = buoyPos)
            drawCircle(color = buoyPinColor, radius = 6.dp.toPx(), center = buoyPos)
            drawCircle(color = Color.White, radius = 2.dp.toPx(), center = buoyPos)
        }

        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            shape = RoundedCornerShape(999.dp),
            shadowElevation = 2.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
        ) {
            Text(
                text = "Spot → Buoy $buoyId • $distanceLabel $bearingCardinal ($bearingDeg°)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
            shape = RoundedCornerShape(8.dp),
            shadowElevation = 1.dp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(spotPinColor)
                    )
                    Text("Spot", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(buoyPinColor)
                    )
                    Text("NDBC Buoy", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
                }
            }
        }

        Surface(
            color = Color.Black.copy(alpha = 0.55f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
        ) {
            Text(
                text = "OSM + OpenSeaMap",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
