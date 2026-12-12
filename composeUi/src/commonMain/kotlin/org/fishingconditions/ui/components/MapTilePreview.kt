package org.fishingconditions.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.fishingconditions.domain.engine.SlippyTileMath
import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.UnitFormatter
import org.fishingconditions.ui.platform.PlatformMapTileLoader
import org.fishingconditions.ui.theme.MaritimeColors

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

    LaunchedEffect(pos) {
        tileBitmap = PlatformMapTileLoader.loadTile(pos.zoom, pos.tileX, pos.tileY)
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

    LaunchedEffect(pos) {
        leftTile = PlatformMapTileLoader.loadTile(pos.zoom, pos.tileX - 1, pos.tileY)
        centerTile = PlatformMapTileLoader.loadTile(pos.zoom, pos.tileX, pos.tileY)
        rightTile = PlatformMapTileLoader.loadTile(pos.zoom, pos.tileX + 1, pos.tileY)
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
            listOf(leftTile, centerTile, rightTile).forEach { bmp ->
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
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
