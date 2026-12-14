package org.fishingconditions.android

import android.view.KeyEvent
import org.fishingconditions.ui.navigation.AppShortcut
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MainActivityShortcutTest {

    @Test
    fun ctrlR_mapsToRefresh() {
        assertEquals(
            AppShortcut.REFRESH,
            mapAndroidKeyToAppShortcut(
                action = KeyEvent.ACTION_DOWN,
                keyCode = KeyEvent.KEYCODE_R,
                isCtrlPressed = true,
                isMetaPressed = false
            )
        )
    }

    @Test
    fun metaR_mapsToRefresh() {
        assertEquals(
            AppShortcut.REFRESH,
            mapAndroidKeyToAppShortcut(
                action = KeyEvent.ACTION_DOWN,
                keyCode = KeyEvent.KEYCODE_R,
                isCtrlPressed = false,
                isMetaPressed = true
            )
        )
    }

    @Test
    fun ctrlF_mapsToFocusSearch() {
        assertEquals(
            AppShortcut.FOCUS_SEARCH,
            mapAndroidKeyToAppShortcut(
                action = KeyEvent.ACTION_DOWN,
                keyCode = KeyEvent.KEYCODE_F,
                isCtrlPressed = true,
                isMetaPressed = false
            )
        )
    }

    @Test
    fun escape_mapsToEscape() {
        assertEquals(
            AppShortcut.ESCAPE,
            mapAndroidKeyToAppShortcut(
                action = KeyEvent.ACTION_DOWN,
                keyCode = KeyEvent.KEYCODE_ESCAPE,
                isCtrlPressed = false,
                isMetaPressed = false
            )
        )
    }

    @Test
    fun actionUpAndUnmodifiedKeys_returnNull() {
        assertNull(
            mapAndroidKeyToAppShortcut(
                action = KeyEvent.ACTION_UP,
                keyCode = KeyEvent.KEYCODE_R,
                isCtrlPressed = true,
                isMetaPressed = false
            )
        )
        assertNull(
            mapAndroidKeyToAppShortcut(
                action = KeyEvent.ACTION_DOWN,
                keyCode = KeyEvent.KEYCODE_R,
                isCtrlPressed = false,
                isMetaPressed = false
            )
        )
        assertNull(
            mapAndroidKeyToAppShortcut(
                action = KeyEvent.ACTION_DOWN,
                keyCode = KeyEvent.KEYCODE_F,
                isCtrlPressed = false,
                isMetaPressed = false
            )
        )
    }
}
