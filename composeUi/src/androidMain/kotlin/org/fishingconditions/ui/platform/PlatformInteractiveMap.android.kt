package org.fishingconditions.ui.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.SpotWithConditions
import org.fishingconditions.presentation.MapCameraTarget
import org.fishingconditions.ui.theme.MaritimeColors
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
actual fun PlatformInteractiveMap(
    spots: List<SpotWithConditions>,
    focusedSpotId: String?,
    cameraTarget: MapCameraTarget?,
    onSelectSpot: (String) -> Unit,
    modifier: Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(9.5)
            controller.setCenter(GeoPoint(47.7, -122.4))
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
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
            mapView.onDetach()
        }
    }

    var lastAppliedCameraVersion by remember { mutableIntStateOf(-1) }

    AndroidView(
        modifier = modifier,
        factory = { mapView },
        update = { mv ->
            cameraTarget?.let { target ->
                if (target.version != lastAppliedCameraVersion) {
                    lastAppliedCameraVersion = target.version
                    mv.controller.setZoom(target.zoom)
                    mv.controller.animateTo(GeoPoint(target.latitude, target.longitude))
                }
            }

            mv.overlays.clear()
            // Render non-focused markers first, focused marker last so it stays on top.
            val ordered = spots.sortedBy { it.spot.id == focusedSpotId }
            ordered.forEach { item ->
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
                        onSelectSpot(spot.id)
                        true
                    }
                }
                mv.overlays.add(marker)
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
