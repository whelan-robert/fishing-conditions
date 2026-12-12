package org.fishingconditions.ui.platform

import androidx.compose.ui.graphics.ImageBitmap

expect object PlatformMapTileLoader {
    suspend fun loadTile(zoom: Int, x: Int, y: Int): ImageBitmap?
    suspend fun loadSeamarkTile(zoom: Int, x: Int, y: Int): ImageBitmap?
}
