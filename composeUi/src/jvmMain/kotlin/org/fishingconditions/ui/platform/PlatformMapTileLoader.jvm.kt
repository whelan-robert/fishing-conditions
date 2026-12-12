package org.fishingconditions.ui.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.fishingconditions.data.local.resolveDesktopDataDir
import org.fishingconditions.domain.engine.SlippyTileMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

actual object PlatformMapTileLoader {
    private const val MAX_MEM_ENTRIES = 256
    private val memLock = Any()
    private val memCache = object : LinkedHashMap<String, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean =
            size > MAX_MEM_ENTRIES
    }

    private fun getCached(key: String): ImageBitmap? = synchronized(memLock) { memCache[key] }

    private fun putCached(key: String, bmp: ImageBitmap) {
        synchronized(memLock) {
            memCache[key] = bmp
        }
    }

    actual suspend fun loadTile(zoom: Int, x: Int, y: Int): ImageBitmap? {
        val n = 1 shl zoom
        val wrappedX = ((x % n) + n) % n
        if (y !in 0 until n) return null

        val key = "${zoom}_${wrappedX}_$y"
        getCached(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            getCached(key)?.let { return@withContext it }

            val dir = File(resolveDesktopDataDir(), "map_tiles").apply { mkdirs() }
            val file = File(dir, "$key.png")
            if (file.exists() && file.length() > 0) {
                runCatching {
                    val bytes = file.readBytes()
                    SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
                }.getOrNull()?.let { bmp ->
                    putCached(key, bmp)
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
                        "FishingConditionsPersonalApp/1.0 (desktop)"
                    )
                }
                conn.inputStream.use { input ->
                    val bytes = input.readBytes()
                    if (conn.responseCode == 200 && bytes.isNotEmpty()) {
                        file.writeBytes(bytes)
                        SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap().also { bmp ->
                            putCached(key, bmp)
                        }
                    } else {
                        null
                    }
                }
            }.getOrNull()
        }
    }
}
