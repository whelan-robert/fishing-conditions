package org.fishingconditions.ui.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.fishingconditions.domain.engine.MapClusterEngine
import org.fishingconditions.domain.engine.MapPinItem
import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.DroppedPin
import org.fishingconditions.domain.model.SpotWithConditions
import org.fishingconditions.presentation.MapCameraTarget
import org.fishingconditions.ui.theme.MaritimeColors
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.TilesOverlay
import kotlin.math.abs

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
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnSelectSpot by rememberUpdatedState(onSelectSpot)
    val currentOnDropPin by rememberUpdatedState(onDropPin)

    var mapZoom by remember { mutableDoubleStateOf(9.5) }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(9.5)
            controller.setCenter(GeoPoint(47.7, -122.4))
            addMapListener(
                object : MapListener {
                    override fun onScroll(event: ScrollEvent?): Boolean = false

                    override fun onZoom(event: ZoomEvent?): Boolean {
                        val updated = event?.zoomLevel ?: zoomLevelDouble
                        if (abs(updated - mapZoom) >= 0.35 ||
                            ((updated >= MapClusterEngine.DEFAULT_MAX_CLUSTER_ZOOM) != (mapZoom >= MapClusterEngine.DEFAULT_MAX_CLUSTER_ZOOM))
                        ) {
                            mapZoom = updated
                        }
                        return false
                    }
                }
            )
            // Support mouse/trackpad scroll-wheel zoom and right-click pin drops on Googlebook/ChromeOS
            setOnGenericMotionListener { _, event ->
                when {
                    event.actionMasked == MotionEvent.ACTION_SCROLL -> {
                        val vScroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                        when {
                            vScroll > 0f -> {
                                controller.zoomIn()
                                true
                            }
                            vScroll < 0f -> {
                                controller.zoomOut()
                                true
                            }
                            else -> false
                        }
                    }
                    event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS &&
                        event.actionButton == MotionEvent.BUTTON_SECONDARY -> {
                        val geo = projection.fromPixels(event.x.toInt(), event.y.toInt())
                        currentOnDropPin(geo.latitude, geo.longitude)
                        true
                    }
                    else -> false
                }
            }
        }
    }

    val seamarkProvider = remember {
        MapTileProviderBasic(
            context,
            XYTileSource(
                "OpenSeaMap",
                0,
                18,
                256,
                ".png",
                arrayOf("https://tiles.openseamap.org/seamark/")
            )
        )
    }
    val seamarkOverlay = remember(seamarkProvider) {
        TilesOverlay(seamarkProvider, context).apply {
            loadingBackgroundColor = android.graphics.Color.TRANSPARENT
            loadingLineColor = android.graphics.Color.TRANSPARENT
        }
    }

    DisposableEffect(lifecycleOwner, mapView, seamarkProvider) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            seamarkProvider.detach()
            mapView.onDetach()
        }
    }

    var lastAppliedCameraVersion by remember { mutableIntStateOf(-1) }
    val ordered = remember(spots, focusedSpotId) {
        spots.sortedBy { it.spot.id == focusedSpotId }
    }
    val clusteredItems = remember(ordered, mapZoom) {
        MapClusterEngine.cluster(ordered, mapZoom)
    }

    AndroidView(
        modifier = modifier,
        factory = { mapView },
        update = { mv ->
            cameraTarget?.let { target ->
                if (target.version != lastAppliedCameraVersion) {
                    lastAppliedCameraVersion = target.version
                    mapZoom = target.zoom
                    mv.controller.setZoom(target.zoom)
                    mv.controller.animateTo(GeoPoint(target.latitude, target.longitude))
                }
            }

            mv.overlays.clear()
            if (showSeamarks) {
                mv.overlays.add(seamarkOverlay)
            }
            mv.overlays.add(
                MapEventsOverlay(
                    object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false

                        override fun longPressHelper(p: GeoPoint?): Boolean {
                            if (p != null) {
                                currentOnDropPin(p.latitude, p.longitude)
                            }
                            return true
                        }
                    }
                )
            )

            clusteredItems.forEach { pinItem ->
                when (pinItem) {
                    is MapPinItem.Cluster -> {
                        val clusterColor = when (pinItem.bestRating) {
                            ConditionRating.GOOD -> MaritimeColors.GoodGreen
                            ConditionRating.FAIR -> MaritimeColors.FairAmber
                            ConditionRating.POOR -> MaritimeColors.PoorRed
                            null -> MaritimeColors.MarineTeal
                        }
                        val marker = Marker(mv).apply {
                            position = GeoPoint(pinItem.latitude, pinItem.longitude)
                            title = "${pinItem.count} spots"
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            icon = createClusterPinDrawable(
                                context = context,
                                color = clusterColor.toArgb(),
                                count = pinItem.count,
                                hasFavorite = pinItem.hasFavorite
                            )
                            setOnMarkerClickListener { _, _ ->
                                val zoomTarget = MapClusterEngine.zoomTargetForCluster(
                                    cluster = pinItem,
                                    currentZoom = mv.zoomLevelDouble,
                                    maxZoom = 15.0
                                )
                                mapZoom = zoomTarget.targetZoom
                                mv.controller.setZoom(zoomTarget.targetZoom)
                                mv.controller.animateTo(
                                    GeoPoint(zoomTarget.centerLatitude, zoomTarget.centerLongitude)
                                )
                                true
                            }
                        }
                        mv.overlays.add(marker)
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
                        val marker = Marker(mv).apply {
                            position = GeoPoint(spot.latitude, spot.longitude)
                            title = spot.name
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            icon = createSpotPinDrawable(
                                context = context,
                                color = pinColor.toArgb(),
                                isFocused = isFocused,
                                isFavorite = spot.isFavorite
                            )
                            setOnMarkerClickListener { _, _ ->
                                currentOnSelectSpot(spot.id)
                                true
                            }
                        }
                        mv.overlays.add(marker)
                    }
                }
            }

            droppedPin?.let { pin ->
                val pinMarker = Marker(mv).apply {
                    position = GeoPoint(pin.latitude, pin.longitude)
                    title = "New Custom Spot"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = createDroppedPinDrawable(context)
                }
                mv.overlays.add(pinMarker)
            }

            mv.invalidate()
        }
    )
}

private fun createSpotPinDrawable(
    context: Context,
    color: Int,
    isFocused: Boolean,
    isFavorite: Boolean
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = ((if (isFocused) 34 else 24) * density).toInt().coerceAtLeast(24)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = sizePx / 2f
    val cy = sizePx / 2f

    if (isFocused) {
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = android.graphics.Color.argb(90, 2, 132, 199)
        }
        canvas.drawCircle(cx, cy, cx, haloPaint)
    }

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = if (isFavorite) android.graphics.Color.rgb(245, 158, 11) else android.graphics.Color.WHITE
    }
    canvas.drawCircle(cx, cy, cx * (if (isFocused) 0.72f else 0.88f), borderPaint)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
    }
    canvas.drawCircle(cx, cy, cx * (if (isFocused) 0.54f else 0.64f), fillPaint)

    return BitmapDrawable(context.resources, bmp)
}

private fun createClusterPinDrawable(
    context: Context,
    color: Int,
    count: Int,
    hasFavorite: Boolean
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (40 * density).toInt().coerceAtLeast(40)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = sizePx / 2f
    val cy = sizePx / 2f

    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = android.graphics.Color.argb(65, android.graphics.Color.red(color), android.graphics.Color.green(color), android.graphics.Color.blue(color))
    }
    canvas.drawCircle(cx, cy, cx, haloPaint)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = if (hasFavorite) android.graphics.Color.rgb(245, 158, 11) else android.graphics.Color.WHITE
    }
    canvas.drawCircle(cx, cy, cx * 0.82f, borderPaint)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
    }
    canvas.drawCircle(cx, cy, cx * 0.68f, fillPaint)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = android.graphics.Color.WHITE
        textSize = 13f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(count.toString(), cx, textY, textPaint)

    return BitmapDrawable(context.resources, bmp)
}

private fun createDroppedPinDrawable(context: Context): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (36 * density).toInt().coerceAtLeast(36)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = sizePx / 2f
    val cy = sizePx / 2f

    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(90, 79, 70, 229)
    }
    canvas.drawCircle(cx, cy, cx, haloPaint)

    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
    }
    canvas.drawCircle(cx, cy, cx * 0.68f, ringPaint)

    val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(79, 70, 229)
    }
    canvas.drawCircle(cx, cy, cx * 0.50f, corePaint)

    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
    }
    canvas.drawCircle(cx, cy, cx * 0.18f, dotPaint)

    return BitmapDrawable(context.resources, bmp)
}
