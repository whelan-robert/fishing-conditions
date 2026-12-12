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
    private const val MAX_MEM_ENTRIES = 384
    private val memLock = Any()
    private val missingSeamarkKeys = HashSet<String>()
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

    actual suspend fun loadTile(zoom: Int, x: Int, y: Int): ImageBitmap? =
        loadCachedOrRemote(
            keyPrefix = "osm",
            zoom = zoom,
            x = x,
            y = y,
            diskSubdir = "map_tiles",
            urlBuilder = SlippyTileMath::osmTileUrl,
            trackMissing = false
        )

    actual suspend fun loadSeamarkTile(zoom: Int, x: Int, y: Int): ImageBitmap? =
        loadCachedOrRemote(
            keyPrefix = "seamark",
            zoom = zoom,
            x = x,
            y = y,
            diskSubdir = "seamark_tiles",
            urlBuilder = SlippyTileMath::openSeaMapSeamarkTileUrl,
            trackMissing = true
        )

    private suspend fun loadCachedOrRemote(
        keyPrefix: String,
        zoom: Int,
        x: Int,
        y: Int,
        diskSubdir: String,
        urlBuilder: (Int, Int, Int) -> String,
        trackMissing: Boolean
    ): ImageBitmap? {
        val n = 1 shl zoom
        val wrappedX = ((x % n) + n) % n
        if (y !in 0 until n) return null

        val key = "${keyPrefix}_${zoom}_${wrappedX}_$y"
        getCached(key)?.let { return it }
        if (trackMissing && synchronized(memLock) { missingSeamarkKeys.contains(key) }) return null

        return withContext(Dispatchers.IO) {
            getCached(key)?.let { return@withContext it }
            if (trackMissing && synchronized(memLock) { missingSeamarkKeys.contains(key) }) return@withContext null

            val dir = File(resolveDesktopDataDir(), diskSubdir).apply { mkdirs() }
            val file = File(dir, "${zoom}_${wrappedX}_$y.png")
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
                val url = URL(urlBuilder(zoom, wrappedX, y))
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    setRequestProperty(
                        "User-Agent",
                        "FishingConditionsPersonalApp/1.0 (desktop)"
                    )
                }
                val code = conn.responseCode
                if (code == 404 || code == 204) {
                    if (trackMissing) {
                        synchronized(memLock) { missingSeamarkKeys.add(key) }
                    }
                    return@runCatching null
                }
                conn.inputStream.use { input ->
                    val bytes = input.readBytes()
                    if (code == 200 && bytes.isNotEmpty()) {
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
