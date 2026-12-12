package org.fishingconditions.ui.platform

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.fishingconditions.domain.engine.MapClusterEngine
import org.fishingconditions.domain.engine.MapPinItem
import org.fishingconditions.domain.engine.SlippyTileMath
import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.DroppedPin
import org.fishingconditions.domain.model.SpotWithConditions
import org.fishingconditions.presentation.MapCameraTarget
import org.fishingconditions.ui.theme.MaritimeColors
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

private const val TILE_SIZE_PX = 256.0
private const val MIN_ZOOM = 4.0
private const val MAX_ZOOM = 15.0

@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun PlatformInteractiveMap(
    spots: List<SpotWithConditions>,
    focusedSpotId: String?,
    cameraTarget: MapCameraTarget?,
    droppedPin: DroppedPin?,
    showSeamarks: Boolean,
    onSelectSpot: (String) -> Unit,
    onDropPin: (Double, Double) -> Unit,
    modifier: Modifier
) {
    var centerLat by remember { mutableDoubleStateOf(47.7) }
    var centerLon by remember { mutableDoubleStateOf(-122.4) }
    var zoom by remember { mutableDoubleStateOf(8.5) }
    var lastAppliedCameraVersion by remember { mutableIntStateOf(-1) }

    LaunchedEffect(cameraTarget?.version) {
        cameraTarget?.let { target ->
            if (target.version != lastAppliedCameraVersion) {
                lastAppliedCameraVersion = target.version
                centerLat = target.latitude.coerceIn(-85.0, 85.0)
                centerLon = target.longitude
                zoom = target.zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
            }
        }
    }

    val tileBitmaps = remember { mutableStateMapOf<String, ImageBitmap>() }
    val seamarkBitmaps = remember { mutableStateMapOf<String, ImageBitmap>() }
    val textMeasurer = rememberTextMeasurer()
    val orderedSpots = remember(spots, focusedSpotId) {
        spots.sortedBy { it.spot.id == focusedSpotId }
    }
    val clusteredItems = remember(orderedSpots, zoom) {
        MapClusterEngine.cluster(orderedSpots, zoom)
    }
    val currentClusteredItems by rememberUpdatedState(clusteredItems)
    val currentOnSelectSpot by rememberUpdatedState(onSelectSpot)
    val currentOnDropPin by rememberUpdatedState(onDropPin)

    BoxWithConstraints(
        modifier = modifier
            .background(Color(0xFFDCE7EE))
            .clipToBounds()
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val tapRadiusPx = with(density) { 26.dp.toPx() }

        val tileZoom = zoom.toInt().coerceIn(MIN_ZOOM.toInt(), MAX_ZOOM.toInt())
        val scaleFromTileZoom = 2.0.pow(zoom - tileZoom)
        val tileDrawPx = TILE_SIZE_PX * scaleFromTileZoom

        val centerWorld = SlippyTileMath.latLonToWorldPixel(centerLat, centerLon, zoom, TILE_SIZE_PX)
        val topLeftWorldX = centerWorld.x - widthPx / 2.0
        val topLeftWorldY = centerWorld.y - heightPx / 2.0

        val tileCount = 1 shl tileZoom
        val minTileX = floor(topLeftWorldX / tileDrawPx).toInt()
        val maxTileX = ceil((topLeftWorldX + widthPx) / tileDrawPx).toInt()
        val minTileY = floor(topLeftWorldY / tileDrawPx).toInt().coerceIn(0, tileCount - 1)
        val maxTileY = ceil((topLeftWorldY + heightPx) / tileDrawPx).toInt().coerceIn(0, tileCount - 1)

        LaunchedEffect(tileZoom, minTileX, maxTileX, minTileY, maxTileY, showSeamarks) {
            coroutineScope {
                for (tx in minTileX..maxTileX) {
                    val wrappedX = ((tx % tileCount) + tileCount) % tileCount
                    for (ty in minTileY..maxTileY) {
                        val key = "${tileZoom}_${wrappedX}_$ty"
                        if (!tileBitmaps.containsKey(key)) {
                            launch {
                                PlatformMapTileLoader.loadTile(tileZoom, wrappedX, ty)?.let { bmp ->
                                    tileBitmaps[key] = bmp
                                }
                            }
                        }
                        if (showSeamarks && !seamarkBitmaps.containsKey(key)) {
                            launch {
                                PlatformMapTileLoader.loadSeamarkTile(tileZoom, wrappedX, ty)?.let { bmp ->
                                    seamarkBitmaps[key] = bmp
                                }
                            }
                        }
                    }
                }
            }
        }

        val worldWidthAtZoom = TILE_SIZE_PX * 2.0.pow(zoom)

        fun spotScreenOffset(lat: Double, lon: Double): Offset {
            val pt = SlippyTileMath.latLonToWorldPixel(lat, lon, zoom, TILE_SIZE_PX)
            var dx = pt.x - centerWorld.x
            if (dx > worldWidthAtZoom / 2.0) dx -= worldWidthAtZoom
            if (dx < -worldWidthAtZoom / 2.0) dx += worldWidthAtZoom
            val sx = (widthPx / 2.0 + dx).toFloat()
            val sy = (heightPx / 2.0 + (pt.y - centerWorld.y)).toFloat()
            return Offset(sx, sy)
        }

        fun dropPinAtOffset(offset: Offset) {
            val curWorld = SlippyTileMath.latLonToWorldPixel(centerLat, centerLon, zoom, TILE_SIZE_PX)
            val targetWorldX = curWorld.x + (offset.x - widthPx / 2.0)
            val targetWorldY = curWorld.y + (offset.y - heightPx / 2.0)
            val latLon = SlippyTileMath.worldPixelToLatLon(
                worldX = targetWorldX,
                worldY = targetWorldY,
                zoom = zoom,
                tileSize = TILE_SIZE_PX
            )
            currentOnDropPin(latLon.latitude.coerceIn(-85.0, 85.0), latLon.longitude)
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onPointerEvent(PointerEventType.Scroll) { event ->
                    val scrollY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                    if (scrollY != 0f) {
                        zoom = (zoom - scrollY * 0.25).coerceIn(MIN_ZOOM, MAX_ZOOM)
                    }
                }
                .onPointerEvent(PointerEventType.Press) { event ->
                    if (event.buttons.isSecondaryPressed) {
                        val pos = event.changes.firstOrNull()?.position
                        if (pos != null) {
                            event.changes.forEach { it.consume() }
                            dropPinAtOffset(pos)
                        }
                    }
                }
                .pointerInput(widthPx, heightPx) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val cWorld = SlippyTileMath.latLonToWorldPixel(centerLat, centerLon, zoom, TILE_SIZE_PX)
                        val updated = SlippyTileMath.worldPixelToLatLon(
                            worldX = cWorld.x - dragAmount.x,
                            worldY = cWorld.y - dragAmount.y,
                            zoom = zoom,
                            tileSize = TILE_SIZE_PX
                        )
                        centerLat = updated.latitude.coerceIn(-85.0, 85.0)
                        centerLon = updated.longitude
                    }
                }
                .pointerInput(widthPx, heightPx) {
                    detectTapGestures(
                        onLongPress = { offset ->
                            dropPinAtOffset(offset)
                        },
                        onTap = { tapOffset ->
                            val curWorld = SlippyTileMath.latLonToWorldPixel(centerLat, centerLon, zoom, TILE_SIZE_PX)
                            val curWorldW = TILE_SIZE_PX * 2.0.pow(zoom)
                            var hitPin: MapPinItem? = null
                            var bestDist = Double.MAX_VALUE
                            currentClusteredItems.forEach { item ->
                                val pt = SlippyTileMath.latLonToWorldPixel(
                                    item.latitude,
                                    item.longitude,
                                    zoom,
                                    TILE_SIZE_PX
                                )
                                var dx = pt.x - curWorld.x
                                if (dx > curWorldW / 2.0) dx -= curWorldW
                                if (dx < -curWorldW / 2.0) dx += curWorldW
                                val sx = (widthPx / 2.0 + dx).toFloat()
                                val sy = (heightPx / 2.0 + (pt.y - curWorld.y)).toFloat()
                                val d = hypot((tapOffset.x - sx).toDouble(), (tapOffset.y - sy).toDouble())
                                if (d <= tapRadiusPx && d <= bestDist) {
                                    bestDist = d
                                    hitPin = item
                                }
                            }
                            when (val selected = hitPin) {
                                is MapPinItem.Single -> currentOnSelectSpot(selected.item.spot.id)
                                is MapPinItem.Cluster -> {
                                    val target = MapClusterEngine.zoomTargetForCluster(
                                        cluster = selected,
                                        currentZoom = zoom,
                                        maxZoom = MAX_ZOOM
                                    )
                                    centerLat = target.centerLatitude.coerceIn(-85.0, 85.0)
                                    centerLon = target.centerLongitude
                                    zoom = target.targetZoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
                                }
                                null -> Unit
                            }
                        }
                    )
                }
        ) {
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
                    tileBitmaps[key]?.let { bmp ->
                        drawImage(
                            image = bmp,
                            dstOffset = IntOffset(drawX, drawY),
                            dstSize = IntSize(dstW, dstH)
                        )
                    }
                    if (showSeamarks) {
                        seamarkBitmaps[key]?.let { seamarkBmp ->
                            drawImage(
                                image = seamarkBmp,
                                dstOffset = IntOffset(drawX, drawY),
                                dstSize = IntSize(dstW, dstH)
                            )
                        }
                    }
                }
            }

            clusteredItems.forEach { pinItem ->
                val pos = spotScreenOffset(pinItem.latitude, pinItem.longitude)
                if (pos.x < -48f || pos.x > size.width + 48f || pos.y < -48f || pos.y > size.height + 48f) {
                    return@forEach
                }

                when (pinItem) {
                    is MapPinItem.Cluster -> {
                        val clusterColor = when (pinItem.bestRating) {
                            ConditionRating.GOOD -> MaritimeColors.GoodGreen
                            ConditionRating.FAIR -> MaritimeColors.FairAmber
                            ConditionRating.POOR -> MaritimeColors.PoorRed
                            null -> MaritimeColors.MarineTeal
                        }
                        val borderColor = if (pinItem.hasFavorite) Color(0xFFF59E0B) else Color.White
                        val outerRadius = 18.dp.toPx()
                        val innerRadius = 15.dp.toPx()

                        drawCircle(
                            color = clusterColor.copy(alpha = 0.24f),
                            radius = 23.dp.toPx(),
                            center = pos
                        )
                        drawCircle(color = borderColor, radius = outerRadius, center = pos)
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.25f),
                            radius = outerRadius,
                            center = pos,
                            style = Stroke(width = 1.5f)
                        )
                        drawCircle(color = clusterColor, radius = innerRadius, center = pos)

                        val label = pinItem.count.toString()
                        val textLayout = textMeasurer.measure(
                            text = label,
                            style = TextStyle(
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        drawText(
                            textLayoutResult = textLayout,
                            topLeft = Offset(
                                x = pos.x - textLayout.size.width / 2f,
                                y = pos.y - textLayout.size.height / 2f
                            )
                        )
                    }

                    is MapPinItem.Single -> {
                        val item = pinItem.item
                        val spot = item.spot
                        val isFocused = spot.id == focusedSpotId
                        val pinColor = when (item.snapshot?.assessment?.rating) {
                            ConditionRating.GOOD -> MaritimeColors.GoodGreen
                            ConditionRating.FAIR -> MaritimeColors.FairAmber
                            ConditionRating.POOR -> MaritimeColors.PoorRed
                            null -> MaritimeColors.MarineTeal
                        }
                        val borderColor = if (spot.isFavorite) Color(0xFFF59E0B) else Color.White

                        if (isFocused) {
                            drawCircle(
                                color = Color(0x550284C7),
                                radius = 24.dp.toPx(),
                                center = pos
                            )
                        }
                        val outerRadius = if (isFocused) 13.dp.toPx() else 9.dp.toPx()
                        val innerRadius = if (isFocused) 9.5.dp.toPx() else 6.5.dp.toPx()
                        drawCircle(color = borderColor, radius = outerRadius, center = pos)
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.25f),
                            radius = outerRadius,
                            center = pos,
                            style = Stroke(width = 1.5f)
                        )
                        drawCircle(color = pinColor, radius = innerRadius, center = pos)
                    }
                }
            }

            droppedPin?.let { pin ->
                val pinPos = spotScreenOffset(pin.latitude, pin.longitude)
                if (pinPos.x in -40f..(size.width + 40f) && pinPos.y in -40f..(size.height + 40f)) {
                    drawCircle(
                        color = Color(0x554F46E5),
                        radius = 24.dp.toPx(),
                        center = pinPos
                    )
                    drawCircle(color = Color.White, radius = 12.dp.toPx(), center = pinPos)
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.25f),
                        radius = 12.dp.toPx(),
                        center = pinPos,
                        style = Stroke(width = 1.5f)
                    )
                    drawCircle(color = Color(0xFF4F46E5), radius = 9.dp.toPx(), center = pinPos)
                    drawCircle(color = Color.White, radius = 3.dp.toPx(), center = pinPos)
                }
            }
        }

        // Floating pill above dropped pin, or above focused spot if no pin is active.
        if (droppedPin != null) {
            val pos = spotScreenOffset(droppedPin.latitude, droppedPin.longitude)
            if (pos.x in 40f..(widthPx - 40f) && pos.y in 60f..(heightPx - 40f)) {
                Surface(
                    color = Color(0xFF4F46E5),
                    shape = RoundedCornerShape(999.dp),
                    shadowElevation = 4.dp,
                    modifier = Modifier.offset {
                        IntOffset(
                            x = (pos.x - with(density) { 40.dp.toPx() }).roundToInt().coerceIn(8, (widthPx - with(density) { 100.dp.toPx() }).roundToInt().coerceAtLeast(8)),
                            y = (pos.y - with(density) { 44.dp.toPx() }).roundToInt().coerceAtLeast(8)
                        )
                    }
                ) {
                    Text(
                        text = "New Pin",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        } else {
            orderedSpots.firstOrNull { it.spot.id == focusedSpotId }?.let { focused ->
            val pos = spotScreenOffset(focused.spot.latitude, focused.spot.longitude)
            if (pos.x in 40f..(widthPx - 40f) && pos.y in 60f..(heightPx - 40f)) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(999.dp),
                    shadowElevation = 4.dp,
                    modifier = Modifier.offset {
                        IntOffset(
                            x = (pos.x - with(density) { 70.dp.toPx() }).roundToInt().coerceIn(8, (widthPx - with(density) { 150.dp.toPx() }).roundToInt().coerceAtLeast(8)),
                            y = (pos.y - with(density) { 44.dp.toPx() }).roundToInt().coerceAtLeast(8)
                        )
                    }
                ) {
                    Text(
                        text = focused.spot.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
        }

        // Desktop zoom + OSM attribution controls in the bottom-start corner.
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalIconButton(
                onClick = { zoom = (zoom + 1.0).coerceAtMost(MAX_ZOOM) },
                shape = CircleShape,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ),
                modifier = Modifier.size(38.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Zoom in")
            }
            FilledTonalIconButton(
                onClick = { zoom = (zoom - 1.0).coerceAtLeast(MIN_ZOOM) },
                shape = CircleShape,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ),
                modifier = Modifier.size(38.dp)
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Zoom out")
            }
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = "© OpenStreetMap contributors",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
