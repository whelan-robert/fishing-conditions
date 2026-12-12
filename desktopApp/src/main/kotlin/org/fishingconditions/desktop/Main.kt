package org.fishingconditions.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import org.fishingconditions.di.platformModule
import org.fishingconditions.di.sharedModule
import org.fishingconditions.ui.navigation.AdaptiveFishingApp
import org.fishingconditions.ui.navigation.AppShortcut
import org.fishingconditions.ui.navigation.mapKeyEventToAppShortcut
import org.fishingconditions.ui.theme.FishingConditionsTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import org.jetbrains.skia.Image as SkiaImage
import org.koin.compose.KoinContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import java.awt.Dimension

private class DesktopViewModelStoreOwner : ViewModelStoreOwner {
    override val viewModelStore: ViewModelStore = ViewModelStore()
}

private fun loadWindowIconPainter(): BitmapPainter? = runCatching {
    val bytes = object {}::class.java.getResourceAsStream("/app_icon.png")?.use { it.readBytes() }
        ?: return null
    BitmapPainter(SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap())
}.getOrNull()

fun main() {
    if (GlobalContext.getOrNull() == null) {
        startKoin {
            modules(platformModule(), sharedModule)
        }
    }

    application {
        val vmStoreOwner = remember { DesktopViewModelStoreOwner() }
        val windowState = rememberWindowState(width = 1320.dp, height = 860.dp)
        val iconPainter = remember { loadWindowIconPainter() }
        val shortcutFlow = remember { MutableSharedFlow<AppShortcut>(extraBufferCapacity = 8) }

        Window(
            onCloseRequest = {
                vmStoreOwner.viewModelStore.clear()
                exitApplication()
            },
            state = windowState,
            title = "Fishing Conditions",
            icon = iconPainter,
            onPreviewKeyEvent = { event ->
                val shortcut = mapKeyEventToAppShortcut(event)
                if (shortcut != null) {
                    shortcutFlow.tryEmit(shortcut)
                    true
                } else {
                    false
                }
            }
        ) {
            LaunchedEffect(window) {
                window.minimumSize = Dimension(420, 640)
            }

            KoinContext {
                CompositionLocalProvider(LocalViewModelStoreOwner provides vmStoreOwner) {
                    FishingConditionsTheme {
                        AdaptiveFishingApp(shortcutEvents = shortcutFlow)
                    }
                }
            }
        }
    }
}
