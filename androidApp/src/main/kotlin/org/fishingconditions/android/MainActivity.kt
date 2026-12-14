package org.fishingconditions.android

import android.os.Bundle
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import android.view.Menu
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import kotlinx.coroutines.flow.MutableSharedFlow
import org.fishingconditions.android.widget.FavoritesWidgetUpdater
import org.fishingconditions.ui.navigation.AdaptiveFishingApp
import org.fishingconditions.ui.navigation.AppShortcut
import org.fishingconditions.ui.theme.FishingConditionsTheme

/**
 * Maps hardware keyboard events (used on Googlebook OS, Chromebooks, and iPad/Android tablets)
 * to shared [AppShortcut] actions.
 */
internal fun mapAndroidKeyToAppShortcut(
    action: Int,
    keyCode: Int,
    isCtrlPressed: Boolean,
    isMetaPressed: Boolean
): AppShortcut? {
    if (action != KeyEvent.ACTION_DOWN) return null
    val primaryModifier = isCtrlPressed || isMetaPressed
    return when {
        primaryModifier && keyCode == KeyEvent.KEYCODE_R -> AppShortcut.REFRESH
        primaryModifier && keyCode == KeyEvent.KEYCODE_F -> AppShortcut.FOCUS_SEARCH
        keyCode == KeyEvent.KEYCODE_ESCAPE -> AppShortcut.ESCAPE
        else -> null
    }
}

class MainActivity : ComponentActivity() {
    private val shortcutFlow = MutableSharedFlow<AppShortcut>(extraBufferCapacity = 8)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FishingConditionsTheme {
                AdaptiveFishingApp(shortcutEvents = shortcutFlow)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val shortcut = mapAndroidKeyToAppShortcut(
            action = event.action,
            keyCode = event.keyCode,
            isCtrlPressed = event.isCtrlPressed,
            isMetaPressed = event.isMetaPressed
        )
        if (shortcut != null) {
            shortcutFlow.tryEmit(shortcut)
            if (shortcut != AppShortcut.ESCAPE) {
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onProvideKeyboardShortcuts(
        data: MutableList<KeyboardShortcutGroup>,
        menu: Menu?,
        deviceId: Int
    ) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        data.add(
            KeyboardShortcutGroup(
                "Fishing Conditions",
                listOf(
                    KeyboardShortcutInfo("Refresh forecast", KeyEvent.KEYCODE_R, KeyEvent.META_CTRL_ON),
                    KeyboardShortcutInfo("Search spots", KeyEvent.KEYCODE_F, KeyEvent.META_CTRL_ON),
                    KeyboardShortcutInfo("Close editor", KeyEvent.KEYCODE_ESCAPE, 0)
                )
            )
        )
    }

    override fun onStop() {
        super.onStop()
        FavoritesWidgetUpdater.requestUpdate(this)
    }
}
