package org.fishingconditions.ui.platform

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.fishingconditions.domain.engine.SlippyTileMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private var tileCacheDir: File? = null
private var userAgentApp: String = "org.fishingconditions.android"

fun initAndroidTileCache(cacheDir: File, packageName: String) {
    tileCacheDir = File(cacheDir, "map_tile_thumbs").apply { mkdirs() }
    userAgentApp = packageName
}

actual object PlatformMapTileLoader {
    private val memCache = LruCache<String, ImageBitmap>(128)

    actual suspend fun loadTile(zoom: Int, x: Int, y: Int): ImageBitmap? {
        val n = 1 shl zoom
        val wrappedX = ((x % n) + n) % n
        if (y !in 0 until n) return null

        val key = "${zoom}_${wrappedX}_$y"
        memCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            memCache.get(key)?.let { return@withContext it }

            val dir = tileCacheDir
            val file = dir?.let { File(it, "$key.png") }
            if (file != null && file.exists() && file.length() > 0) {
                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()?.let { bmp ->
                    memCache.put(key, bmp)
                    return@withContext bmp
                }
            }

            runCatching {
                val url = URL(SlippyTileMath.osmTileUrl(zoom, wrappedX, y))
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    setRequestProperty(
                        "User-Agent",
                        "FishingConditionsPersonalApp/1.0 ($userAgentApp)"
                    )
                }
                conn.inputStream.use { input ->
                    val bytes = input.readBytes()
                    if (conn.responseCode == 200 && bytes.isNotEmpty()) {
                        file?.writeBytes(bytes)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()?.let { bmp ->
                            memCache.put(key, bmp)
                            bmp
                        }
                    } else {
                        null
                    }
                }
            }.getOrNull()
        }
    }
}
