package org.fishingconditions.ui.platform

import androidx.compose.runtime.Composable
import org.fishingconditions.domain.engine.LocalConditionAlert
import org.fishingconditions.domain.model.UserPreferences

interface PlatformAlertController {
    val supportsBackgroundNotifications: Boolean
    fun syncSchedule(preferences: UserPreferences)
    fun requestPermissionIfNeeded(onResult: (Boolean) -> Unit)
    fun postLocalAlerts(alerts: List<LocalConditionAlert>)
}

@Composable
expect fun rememberPlatformAlertController(): PlatformAlertController
