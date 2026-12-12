package org.fishingconditions.ui.platform

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // Desktop relies on explicit back controls and adaptive pane navigation.
}
