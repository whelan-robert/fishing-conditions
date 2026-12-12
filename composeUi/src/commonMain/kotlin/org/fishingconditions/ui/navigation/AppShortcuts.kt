package org.fishingconditions.ui.navigation

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

enum class AppShortcut {
    REFRESH,
    FOCUS_SEARCH,
    ESCAPE
}

fun mapKeyEventToAppShortcut(event: KeyEvent): AppShortcut? {
    if (event.type != KeyEventType.KeyDown) return null
    val primaryModifier = event.isMetaPressed || event.isCtrlPressed
    return when {
        primaryModifier && event.key == Key.R -> AppShortcut.REFRESH
        primaryModifier && event.key == Key.F -> AppShortcut.FOCUS_SEARCH
        event.key == Key.Escape -> AppShortcut.ESCAPE
        else -> null
    }
}
