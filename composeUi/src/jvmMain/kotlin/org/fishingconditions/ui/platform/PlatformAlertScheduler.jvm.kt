package org.fishingconditions.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.fishingconditions.domain.engine.LocalConditionAlert
import org.fishingconditions.domain.model.UserPreferences

@Composable
actual fun rememberPlatformAlertController(): PlatformAlertController = remember {
    object : PlatformAlertController {
        override val supportsBackgroundNotifications: Boolean = false

        override fun syncSchedule(preferences: UserPreferences) = Unit

        override fun requestPermissionIfNeeded(onResult: (Boolean) -> Unit) {
            onResult(true)
        }

        override fun postLocalAlerts(alerts: List<LocalConditionAlert>) = Unit
    }
}
