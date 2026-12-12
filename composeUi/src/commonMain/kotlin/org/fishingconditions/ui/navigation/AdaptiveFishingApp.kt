package org.fishingconditions.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowWidthSizeClass
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import org.fishingconditions.ui.platform.PlatformBackHandler
import org.fishingconditions.ui.screens.EditSpotScreen
import org.fishingconditions.ui.screens.SettingsScreen
import org.fishingconditions.ui.screens.SpotDetailScreen
import org.fishingconditions.ui.screens.SpotListScreen
import org.fishingconditions.ui.screens.SpotMapScreen
import org.fishingconditions.ui.screens.StationDiscoveryScreen
import kotlinx.coroutines.launch

enum class AppDestination(
    val label: String,
    val icon: ImageVector
) {
    SPOTS("Spots", Icons.Rounded.Waves),
    MAP("Map", Icons.Rounded.Map),
    DISCOVER("Discover", Icons.Rounded.TravelExplore),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun AdaptiveFishingApp(
    shortcutEvents: Flow<AppShortcut> = emptyFlow()
) {
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val isCompactWidth = adaptiveInfo.windowSizeClass.windowWidthSizeClass == WindowWidthSizeClass.COMPACT

    val navigator = rememberListDetailPaneScaffoldNavigator<String>()
    val scope = rememberCoroutineScope()
    val isDualPane = navigator.scaffoldDirective.maxHorizontalPartitions > 1

    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.SPOTS) }
    var selectedSpotId by rememberSaveable { mutableStateOf<String?>(null) }
    var editSpotId by rememberSaveable { mutableStateOf<String?>(null) }
    var editInitialLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var editInitialLon by rememberSaveable { mutableStateOf<Double?>(null) }
    var editSessionNonce by rememberSaveable { mutableIntStateOf(0) }
    var mapFocusSpotId by rememberSaveable { mutableStateOf<String?>(null) }
    var mapFocusNonce by rememberSaveable { mutableIntStateOf(0) }
    var spotsRefreshNonce by rememberSaveable { mutableIntStateOf(0) }
    var detailRefreshNonce by rememberSaveable { mutableIntStateOf(0) }
    var discoverRefreshNonce by rememberSaveable { mutableIntStateOf(0) }
    var spotsSearchFocusNonce by rememberSaveable { mutableIntStateOf(0) }
    var discoverSearchFocusNonce by rememberSaveable { mutableIntStateOf(0) }
    var clearPinNonce by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(shortcutEvents) {
        shortcutEvents.collect { shortcut ->
            when (shortcut) {
                AppShortcut.REFRESH -> when (currentDestination) {
                    AppDestination.SPOTS -> {
                        spotsRefreshNonce += 1
                        val detailVisible = isDualPane ||
                            navigator.currentDestination?.pane == ListDetailPaneScaffoldRole.Detail
                        val hasActiveSpot = (navigator.currentDestination
                            ?.takeIf { it.pane == ListDetailPaneScaffoldRole.Detail }
                            ?.contentKey ?: selectedSpotId) != null
                        if (detailVisible && hasActiveSpot) {
                            detailRefreshNonce += 1
                        }
                    }
                    AppDestination.DISCOVER -> discoverRefreshNonce += 1
                    AppDestination.MAP, AppDestination.SETTINGS -> Unit
                }

                AppShortcut.FOCUS_SEARCH -> when (currentDestination) {
                    AppDestination.SPOTS -> spotsSearchFocusNonce += 1
                    AppDestination.DISCOVER -> discoverSearchFocusNonce += 1
                    AppDestination.MAP, AppDestination.SETTINGS -> Unit
                }

                AppShortcut.ESCAPE -> when (currentDestination) {
                    AppDestination.SPOTS -> {
                        if (navigator.canNavigateBack()) {
                            scope.launch { navigator.navigateBack() }
                        }
                    }
                    AppDestination.MAP -> clearPinNonce += 1
                    AppDestination.DISCOVER, AppDestination.SETTINGS -> {
                        currentDestination = AppDestination.SPOTS
                    }
                }
            }
        }
    }

    val hideSuiteOnCompactSubPane = isCompactWidth &&
        currentDestination == AppDestination.SPOTS &&
        navigator.currentDestination?.pane != ListDetailPaneScaffoldRole.List

    val layoutType = if (hideSuiteOnCompactSubPane) {
        NavigationSuiteType.None
    } else {
        NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(adaptiveInfo)
    }

    PlatformBackHandler(
        enabled = currentDestination != AppDestination.SPOTS || navigator.canNavigateBack()
    ) {
        when {
            currentDestination == AppDestination.SPOTS && navigator.canNavigateBack() -> {
                scope.launch { navigator.navigateBack() }
            }
            currentDestination != AppDestination.SPOTS -> {
                currentDestination = AppDestination.SPOTS
            }
        }
    }

    NavigationSuiteScaffold(
        layoutType = layoutType,
        navigationSuiteItems = {
            AppDestination.entries.forEach { dest ->
                item(
                    selected = currentDestination == dest,
                    onClick = {
                        currentDestination = dest
                        if (dest == AppDestination.SPOTS &&
                            isCompactWidth &&
                            navigator.currentDestination?.pane != ListDetailPaneScaffoldRole.List
                        ) {
                            scope.launch {
                                navigator.navigateTo(ListDetailPaneScaffoldRole.List)
                            }
                        }
                    },
                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                    label = { Text(dest.label) }
                )
            }
        }
    ) {
        when (currentDestination) {
            AppDestination.SPOTS -> {
                ListDetailPaneScaffold(
                    directive = navigator.scaffoldDirective,
                    value = navigator.scaffoldValue,
                    listPane = {
                        AnimatedPane {
                            SpotListScreen(
                                selectedSpotId = if (isDualPane) selectedSpotId else null,
                                onAutoSelectSpot = { firstId ->
                                    if (isDualPane && selectedSpotId == null) {
                                        selectedSpotId = firstId
                                    }
                                },
                                showTopDestinationActions = false,
                                onSpotClick = { id ->
                                    selectedSpotId = id
                                    scope.launch {
                                        navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, id)
                                    }
                                },
                                onAddSpotClick = {
                                    editSpotId = null
                                    editInitialLat = null
                                    editInitialLon = null
                                    editSessionNonce++
                                    scope.launch {
                                        navigator.navigateTo(ListDetailPaneScaffoldRole.Extra, "__NEW__")
                                    }
                                },
                                onDiscoverClick = {
                                    currentDestination = AppDestination.DISCOVER
                                },
                                onOpenMap = { spotId ->
                                    mapFocusSpotId = spotId
                                    mapFocusNonce++
                                    currentDestination = AppDestination.MAP
                                },
                                onSettingsClick = {
                                    currentDestination = AppDestination.SETTINGS
                                },
                                refreshNonce = spotsRefreshNonce,
                                focusSearchNonce = spotsSearchFocusNonce
                            )
                        }
                    },
                    detailPane = {
                        AnimatedPane {
                            val activeSpotId = navigator.currentDestination
                                ?.takeIf { it.pane == ListDetailPaneScaffoldRole.Detail }
                                ?.contentKey
                                ?: selectedSpotId

                            if (activeSpotId != null) {
                                key(activeSpotId) {
                                    SpotDetailScreen(
                                        spotId = activeSpotId,
                                        showBackButton = !isDualPane,
                                        onBack = {
                                            scope.launch { navigator.navigateBack() }
                                        },
                                        onEdit = {
                                            editSpotId = activeSpotId
                                            editInitialLat = null
                                            editInitialLon = null
                                            editSessionNonce++
                                            scope.launch {
                                                navigator.navigateTo(ListDetailPaneScaffoldRole.Extra, activeSpotId)
                                            }
                                        },
                                        onOpenMap = {
                                            mapFocusSpotId = activeSpotId
                                            mapFocusNonce++
                                            currentDestination = AppDestination.MAP
                                        },
                                        refreshNonce = detailRefreshNonce
                                    )
                                }
                            } else {
                                EmptyDetailPlaceholder()
                            }
                        }
                    },
                    extraPane = {
                        AnimatedPane {
                            key(editSessionNonce, editSpotId) {
                                EditSpotScreen(
                                    spotId = editSpotId,
                                    sessionNonce = editSessionNonce,
                                    initialLatitude = editInitialLat,
                                    initialLongitude = editInitialLon,
                                    showBackButton = true,
                                    onBack = {
                                        scope.launch { navigator.navigateBack() }
                                    },
                                    onSaved = { savedId ->
                                        selectedSpotId = savedId
                                        editInitialLat = null
                                        editInitialLon = null
                                        scope.launch {
                                            navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, savedId)
                                        }
                                    }
                                )
                            }
                        }
                    }
                )
            }

            AppDestination.MAP -> {
                SpotMapScreen(
                    focusSpotId = mapFocusSpotId,
                    focusNonce = mapFocusNonce,
                    clearPinNonce = clearPinNonce,
                    onEscapeWithoutPin = {
                        currentDestination = AppDestination.SPOTS
                    },
                    showBackButton = false,
                    onOpenSpotDetail = { spotId ->
                        selectedSpotId = spotId
                        currentDestination = AppDestination.SPOTS
                        scope.launch {
                            navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, spotId)
                        }
                    },
                    onCreateSpotFromPin = { lat, lon ->
                        editSpotId = null
                        editInitialLat = lat
                        editInitialLon = lon
                        editSessionNonce++
                        currentDestination = AppDestination.SPOTS
                        scope.launch {
                            navigator.navigateTo(ListDetailPaneScaffoldRole.Extra, "__NEW_PIN__")
                        }
                    }
                )
            }

            AppDestination.DISCOVER -> {
                StationDiscoveryScreen(
                    showBackButton = false,
                    refreshNonce = discoverRefreshNonce,
                    focusSearchNonce = discoverSearchFocusNonce
                )
            }

            AppDestination.SETTINGS -> {
                SettingsScreen(showBackButton = false)
            }
        }
    }
}

@Composable
private fun EmptyDetailPlaceholder() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.Waves,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Select a fishing spot",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Choose any Puget Sound, WA, Idaho, or Cabo location from the list to view its 10-day wind, tide, weather & river forecast.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
