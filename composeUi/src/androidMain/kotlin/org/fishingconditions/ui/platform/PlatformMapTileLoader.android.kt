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
import java.util.Collections

private var tileCacheDir: File? = null
private var seamarkCacheDir: File? = null
private var userAgentApp: String = "org.fishingconditions.android"

fun initAndroidTileCache(cacheDir: File, packageName: String) {
    tileCacheDir = File(cacheDir, "map_tile_thumbs").apply { mkdirs() }
    seamarkCacheDir = File(cacheDir, "seamark_tiles").apply { mkdirs() }
    userAgentApp = packageName
}

actual object PlatformMapTileLoader {
    private val memCache = LruCache<String, ImageBitmap>(192)
    private val missingSeamarkKeys = Collections.synchronizedSet(HashSet<String>())

    actual suspend fun loadTile(zoom: Int, x: Int, y: Int): ImageBitmap? =
        loadCachedOrRemote(
            keyPrefix = "osm",
            zoom = zoom,
            x = x,
            y = y,
            diskDir = tileCacheDir,
            urlBuilder = SlippyTileMath::osmTileUrl,
            negativeCache = null
        )

    actual suspend fun loadSeamarkTile(zoom: Int, x: Int, y: Int): ImageBitmap? =
        loadCachedOrRemote(
            keyPrefix = "seamark",
            zoom = zoom,
            x = x,
            y = y,
            diskDir = seamarkCacheDir,
            urlBuilder = SlippyTileMath::openSeaMapSeamarkTileUrl,
            negativeCache = missingSeamarkKeys
        )

    private suspend fun loadCachedOrRemote(
        keyPrefix: String,
        zoom: Int,
        x: Int,
        y: Int,
        diskDir: File?,
        urlBuilder: (Int, Int, Int) -> String,
        negativeCache: MutableSet<String>?
    ): ImageBitmap? {
        val n = 1 shl zoom
        val wrappedX = ((x % n) + n) % n
        if (y !in 0 until n) return null

        val key = "${keyPrefix}_${zoom}_${wrappedX}_$y"
        memCache.get(key)?.let { return it }
        if (negativeCache?.contains(key) == true) return null

        return withContext(Dispatchers.IO) {
            memCache.get(key)?.let { return@withContext it }
            if (negativeCache?.contains(key) == true) return@withContext null

            val file = diskDir?.let { File(it, "${zoom}_${wrappedX}_$y.png") }
            if (file != null && file.exists() && file.length() > 0) {
                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()?.let { bmp ->
                    memCache.put(key, bmp)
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
                        "FishingConditionsPersonalApp/1.0 ($userAgentApp)"
                    )
                }
                val code = conn.responseCode
                if (code == 404 || code == 204) {
                    negativeCache?.add(key)
                    return@runCatching null
                }
                conn.inputStream.use { input ->
                    val bytes = input.readBytes()
                    if (code == 200 && bytes.isNotEmpty()) {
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
