package org.fishingconditions.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.fishingconditions.domain.model.SpotWithConditions
import org.fishingconditions.domain.model.UnitFormatter
import org.fishingconditions.domain.model.UserPreferences
import org.fishingconditions.domain.model.WaterType
import org.fishingconditions.presentation.SpotFilterMode
import org.fishingconditions.presentation.SpotListViewModel
import org.fishingconditions.ui.components.RatingBadge
import org.fishingconditions.ui.components.SpotMapTileThumbnail
import org.fishingconditions.ui.components.WindFlowArrow
import org.fishingconditions.ui.theme.MaritimeColors
import kotlinx.datetime.Clock
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotListScreen(
    selectedSpotId: String? = null,
    onAutoSelectSpot: (String) -> Unit = {},
    showTopDestinationActions: Boolean = false,
    onSpotClick: (String) -> Unit,
    onAddSpotClick: () -> Unit,
    onDiscoverClick: () -> Unit,
    onOpenMap: (String?) -> Unit,
    onSettingsClick: () -> Unit,
    refreshNonce: Int = 0,
    focusSearchNonce: Int = 0,
    viewModel: SpotListViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(refreshNonce) {
        if (refreshNonce > 0) {
            viewModel.refreshVisible(force = true)
        }
    }

    LaunchedEffect(focusSearchNonce) {
        if (focusSearchNonce > 0) {
            searchFocusRequester.requestFocus()
        }
    }

    LaunchedEffect(state.filteredSpots, selectedSpotId) {
        if (selectedSpotId == null) {
            state.filteredSpots.firstOrNull()?.spot?.id?.let(onAutoSelectSpot)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Fishing Conditions",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Puget Sound • WA • ID • Cabo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (showTopDestinationActions) {
                        IconButton(onClick = { onOpenMap(null) }) {
                            Icon(Icons.Rounded.Map, contentDescription = "Open locations map")
                        }
                        IconButton(onClick = onDiscoverClick) {
                            Icon(Icons.Rounded.TravelExplore, contentDescription = "Discover NOAA and USGS stations")
                        }
                    }
                    IconButton(onClick = { viewModel.refreshVisible(force = true) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh visible spots")
                    }
                    if (showTopDestinationActions) {
                        IconButton(onClick = onSettingsClick) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Units and settings")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddSpotClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add fishing spot")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            state.errorBanner?.let { banner ->
                Surface(
                    color = MaritimeColors.FairAmberContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaritimeColors.FairAmber,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = viewModel::dismissError) {
                            Text("Dismiss")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                placeholder = { Text("Search spots or waters...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .focusRequester(searchFocusRequester)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.filterMode == SpotFilterMode.FAVORITES,
                    onClick = { viewModel.selectFavorites() },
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
                    selected = state.filterMode == SpotFilterMode.ALL,
                    onClick = { viewModel.selectAll() },
                    label = { Text("All (${state.allSpots.size})") }
                )
                state.availableRegions.forEach { region ->
                    FilterChip(
                        selected = state.filterMode == SpotFilterMode.REGION && state.selectedRegion == region,
                        onClick = { viewModel.selectRegion(region) },
                        label = { Text(region) }
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.refreshVisible(force = true) },
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    state.isLoading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    state.filteredSpots.isEmpty() -> {
                        EmptySpotsState(
                            filterMode = state.filterMode,
                            hasSearch = state.searchQuery.isNotBlank(),
                            onBrowsePugetSound = { viewModel.selectRegion("Puget Sound") },
                            onDiscoverStations = onDiscoverClick,
                            onClearSearch = { viewModel.updateSearchQuery("") }
                        )
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.filteredSpots, key = { it.spot.id }) { item ->
                                SpotSummaryCard(
                                    item = item,
                                    preferences = state.preferences,
                                    isSelected = selectedSpotId == item.spot.id,
                                    onClick = { onSpotClick(item.spot.id) },
                                    onMapClick = { onOpenMap(item.spot.id) },
                                    onToggleFavorite = { viewModel.toggleFavorite(item.spot.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySpotsState(
    filterMode: SpotFilterMode,
    hasSearch: Boolean,
    onBrowsePugetSound: () -> Unit,
    onDiscoverStations: () -> Unit,
    onClearSearch: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.StarBorder,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = when {
                    hasSearch -> "No matching spots"
                    filterMode == SpotFilterMode.FAVORITES -> "No favorite spots yet"
                    else -> "No spots in this filter"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = when {
                    hasSearch -> "Clear your search or switch to All to see every location."
                    filterMode == SpotFilterMode.FAVORITES -> "Tap Puget Sound or All and star your go-to locations to pin them here."
                    else -> "Tap + to add a custom fishing location."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hasSearch) {
                    OutlinedButton(onClick = onClearSearch) {
                        Text("Clear Search")
                    }
                } else if (filterMode == SpotFilterMode.FAVORITES) {
                    OutlinedButton(onClick = onBrowsePugetSound) {
                        Text("Puget Sound")
                    }
                    OutlinedButton(onClick = onDiscoverStations) {
                        Text("Discover Stations")
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotSummaryCard(
    item: SpotWithConditions,
    preferences: UserPreferences,
    isSelected: Boolean,
    onClick: () -> Unit,
    onMapClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val spot = item.spot
    val snapshot = item.snapshot
    val nowMs = Clock.System.now().toEpochMilliseconds()
    val currentWeather = snapshot?.weather?.minByOrNull { abs(it.epochMs - nowMs) }
    val currentMarine = snapshot?.marine?.minByOrNull { abs(it.epochMs - nowMs) }

    val cardColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val border = if (isSelected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        null
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = border,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 3.dp else 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpotMapTileThumbnail(
                    latitude = spot.latitude,
                    longitude = spot.longitude,
                    rating = snapshot?.assessment?.rating,
                    onClick = onMapClick
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                            Text(
                                text = spot.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${spot.region} • ${spot.waterType.displayName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (spot.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = if (spot.isFavorite) "Remove from favorites" else "Add to favorites",
                                tint = if (spot.isFavorite) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    if (snapshot != null) {
                        RatingBadge(rating = snapshot.assessment.rating)
                    } else {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "SELECT / REFRESH",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (snapshot != null) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "WIND",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (currentWeather != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                WindFlowArrow(windFromDeg = currentWeather.windDirectionDeg)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "${UnitFormatter.formatWind(currentWeather.windKnots, preferences.windUnit)} ${UnitFormatter.compassCardinal(currentWeather.windDirectionDeg)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text("—", style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        when (spot.waterType) {
                            WaterType.RIVER -> {
                                Text(
                                    text = "FLOW",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val cfs = snapshot.river?.latest?.dischargeCfs
                                val trend = snapshot.river?.trend?.symbol.orEmpty()
                                Text(
                                    text = if (cfs != null) "${UnitFormatter.formatCfs(cfs)} $trend" else "—",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            WaterType.SALTWATER_INSHORE, WaterType.SALTWATER_OFFSHORE -> {
                                val nextTide = snapshot.assessment.nextTideExtreme
                                val stateLabel = snapshot.assessment.currentTideState?.label ?: "TIDE"
                                Text(
                                    text = stateLabel.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (nextTide != null) {
                                    val hl = if (nextTide.isHigh) "H" else "L"
                                    Text(
                                        text = "$hl ${UnitFormatter.formatHeight(nextTide.heightFt, preferences.heightUnit)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = UnitFormatter.formatLocalTime(nextTide.epochMs, spot.timeZoneId),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                } else if (currentMarine?.waveHeightFt != null) {
                                    Text(
                                        text = "Wave ${UnitFormatter.formatHeight(currentMarine.waveHeightFt!!, preferences.heightUnit)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                } else {
                                    Text("—", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            WaterType.LAKE -> {
                                Text(
                                    text = "PRESSURE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val p = currentWeather?.let { UnitFormatter.formatPressure(it.pressureHpa, preferences.pressureUnit) } ?: "—"
                                Text(
                                    text = "$p ${snapshot.assessment.pressureTrend.symbol}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "TEMP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val air = currentWeather?.let { UnitFormatter.formatTemp(it.tempF, preferences.tempUnit) } ?: "—"
                        val water = snapshot.waterTempF?.let { UnitFormatter.formatTemp(it, preferences.tempUnit) }
                        Text(
                            text = if (water != null) "$air / ${water}w" else air,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                val warningText = snapshot.assessment.windAgainstTideWarning?.message
                    ?: snapshot.alerts.firstOrNull()?.event
                if (warningText != null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = MaritimeColors.PoorRedContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = MaritimeColors.PoorRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = warningText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaritimeColors.PoorRed,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Pressure ${snapshot.assessment.pressureTrend.label} ${snapshot.assessment.pressureTrend.symbol}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = UnitFormatter.formatRelativeAge(snapshot.fetchedAtEpochMs, nowMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Select to load forecast or refresh list.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
