package org.fishingconditions.ui.navigation

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.ThreePaneScaffoldRole
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.window.core.layout.WindowWidthSizeClass

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
object AdaptiveLayoutPolicy {
    fun isCompactWidth(adaptiveInfo: WindowAdaptiveInfo): Boolean =
        adaptiveInfo.windowSizeClass.windowWidthSizeClass == WindowWidthSizeClass.COMPACT

    fun shouldHideNavigationSuite(
        adaptiveInfo: WindowAdaptiveInfo,
        currentDestination: AppDestination,
        currentPane: ThreePaneScaffoldRole?
    ): Boolean = isCompactWidth(adaptiveInfo) &&
        currentDestination == AppDestination.SPOTS &&
        currentPane != ListDetailPaneScaffoldRole.List

    @Composable
    fun resolveNavigationSuiteType(
        adaptiveInfo: WindowAdaptiveInfo,
        currentDestination: AppDestination,
        currentPane: ThreePaneScaffoldRole?
    ): NavigationSuiteType = if (shouldHideNavigationSuite(adaptiveInfo, currentDestination, currentPane)) {
        NavigationSuiteType.None
    } else {
        NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(adaptiveInfo)
    }

    fun expectedNavigationSuiteType(
        adaptiveInfo: WindowAdaptiveInfo,
        currentDestination: AppDestination,
        currentPane: ThreePaneScaffoldRole?
    ): NavigationSuiteType = when {
        shouldHideNavigationSuite(adaptiveInfo, currentDestination, currentPane) -> NavigationSuiteType.None
        isCompactWidth(adaptiveInfo) || adaptiveInfo.windowPosture.isTabletop -> NavigationSuiteType.NavigationBar
        else -> NavigationSuiteType.NavigationRail
    }
}
