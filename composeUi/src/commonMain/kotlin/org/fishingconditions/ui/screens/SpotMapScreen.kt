package org.fishingconditions.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Anchor
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.fishingconditions.domain.model.UnitFormatter
import org.fishingconditions.domain.model.WaterType
import org.fishingconditions.presentation.SpotFilterMode
import org.fishingconditions.presentation.SpotMapViewModel
import org.fishingconditions.ui.components.RatingBadge
import org.fishingconditions.ui.components.WindFlowArrow
import org.fishingconditions.ui.platform.PlatformInteractiveMap
import kotlinx.datetime.Clock
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.abs
import kotlin.math.round

@Composable
fun SpotMapScreen(
    focusSpotId: String? = null,
    focusNonce: Int = 0,
    clearPinNonce: Int = 0,
    onEscapeWithoutPin: () -> Unit = {},
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onOpenSpotDetail: (String) -> Unit,
    onCreateSpotFromPin: (Double, Double) -> Unit = { _, _ -> },
    viewModel: SpotMapViewModel = koinViewModel(key = "spot_map") { parametersOf(focusSpotId) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentDroppedPin by rememberUpdatedState(state.droppedPin)

    LaunchedEffect(focusSpotId, focusNonce) {
        if (focusSpotId != null) {
            viewModel.selectSpot(focusSpotId)
        }
    }

    LaunchedEffect(clearPinNonce) {
        if (clearPinNonce > 0) {
            if (currentDroppedPin != null) {
                viewModel.clearDroppedPin()
            } else {
                onEscapeWithoutPin()
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideViewport = maxWidth >= 720.dp
        var showSeamarks by rememberSaveable { mutableStateOf(true) }

        PlatformInteractiveMap(
            spots = state.visibleSpots,
            focusedSpotId = state.focusedSpotId,
            cameraTarget = state.cameraTarget,
            droppedPin = state.droppedPin,
            showSeamarks = showSeamarks,
            onSelectSpot = viewModel::selectSpot,
            onDropPin = viewModel::dropPin,
            modifier = Modifier.fillMaxSize()
        )

        // Floating top bar + group filter chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fishing Locations Map",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${state.visibleSpots.size} spot(s) shown • Long-press or right-click map to drop a pin",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = viewModel::recenterOnFocused) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = "Recenter on selected spot")
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val chipColors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                )
                FilterChip(
                    selected = state.filterMode == SpotFilterMode.ALL,
                    onClick = viewModel::selectAll,
                    colors = chipColors,
                    label = { Text("All (${state.allSpots.size})") }
                )
                FilterChip(
                    selected = state.filterMode == SpotFilterMode.FAVORITES,
                    onClick = viewModel::selectFavorites,
                    colors = chipColors,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Favorites (${state.favoriteCount})") }
                )
                FilterChip(
                    selected = showSeamarks,
                    onClick = { showSeamarks = !showSeamarks },
                    colors = chipColors,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Anchor,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Nautical") }
                )
                state.availableRegions.forEach { region ->
                    FilterChip(
                        selected = state.filterMode == SpotFilterMode.REGION && state.selectedRegion == region,
                        onClick = { viewModel.selectRegion(region) },
                        colors = chipColors,
                        label = { Text(region) }
                    )
                }
            }
        }

        val cardModifier = if (isWideViewport) {
            Modifier
                .align(Alignment.BottomEnd)
                .width(370.dp)
                .navigationBarsPadding()
                .padding(16.dp)
        } else {
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(12.dp)
        }

        val activePin = state.droppedPin
        if (activePin != null) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = cardModifier
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Place,
                            contentDescription = null,
                            tint = Color(0xFF4F46E5),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "New Custom Spot Pin",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${formatPinCoord(activePin.latitude)}, ${formatPinCoord(activePin.longitude)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = viewModel::clearDroppedPin,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss pin")
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Coordinates will auto-pair with the nearest NOAA tide/current or USGS river station.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = viewModel::clearDroppedPin,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Dismiss")
                        }
                        Button(
                            onClick = {
                                viewModel.clearDroppedPin()
                                onCreateSpotFromPin(activePin.latitude, activePin.longitude)
                            },
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Text("Create Spot Here")
                        }
                    }
                }
            }
        } else {
            // Focused spot preview card (bottom-docked on compact, floating corner card on wide windows)
            state.focusedSpot?.let { focused ->
                val spot = focused.spot
                val snapshot = focused.snapshot
                val nowMs = Clock.System.now().toEpochMilliseconds()
                val currentWeather = snapshot?.weather?.minByOrNull { abs(it.epochMs - nowMs) }
                val prefs = state.preferences

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    modifier = cardModifier
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = spot.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${spot.region} • ${spot.waterType.displayName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (snapshot != null) {
                                RatingBadge(rating = snapshot.assessment.rating)
                            }
                            IconButton(
                                onClick = { viewModel.toggleFavorite(spot.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (spot.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = "Toggle favorite",
                                    tint = if (spot.isFavorite) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (currentWeather != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        WindFlowArrow(windFromDeg = currentWeather.windDirectionDeg)
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "${UnitFormatter.formatWind(currentWeather.windKnots, prefs.windUnit)} ${UnitFormatter.compassCardinal(currentWeather.windDirectionDeg)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                if (spot.waterType == WaterType.RIVER) {
                                    snapshot?.river?.latest?.dischargeCfs?.let { cfs ->
                                        Text(
                                            text = "${UnitFormatter.formatCfs(cfs)} ${snapshot.river?.trend?.symbol.orEmpty()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    snapshot?.assessment?.nextTideExtreme?.let { next ->
                                        val hl = if (next.isHigh) "High" else "Low"
                                        Text(
                                            text = "$hl ${UnitFormatter.formatHeight(next.heightFt, prefs.heightUnit)} @ ${UnitFormatter.formatLocalTime(next.epochMs, spot.timeZoneId)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Button(onClick = { onOpenSpotDetail(spot.id) }) {
                                Text("View Forecast")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatPinCoord(value: Double): String {
    val scaled = round(value * 100_000.0).toLong()
    if (scaled == 0L) return "0.00000"
    val sign = if (scaled < 0L) "-" else ""
    val absScaled = abs(scaled)
    val whole = absScaled / 100_000L
    val frac = (absScaled % 100_000L).toString().padStart(5, '0')
    return "$sign$whole.$frac"
}
