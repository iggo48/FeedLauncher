package com.feedlauncher.app.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** One wallpaper of the online catalogue: a small preview and the full-size picture. */
data class WallpaperHit(val id: String, val thumb: String, val full: String, val resolution: String)

data class WallpaperPage(val hits: List<WallpaperHit>, val lastPage: Int)

// The catalogue is wallhaven.cc (public API, no key needed for safe-for-work pictures). Overridable for tests.
private val API: String get() = System.getenv("FEEDLAUNCHER_WALLHAVEN_API")?.takeIf { it.isNotBlank() } ?: "https://wallhaven.cc/api/v1"

private fun get(url: String, readTimeoutMs: Int = 30000): ByteArray? = try {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 15000
    conn.readTimeout = readTimeoutMs
    conn.instanceFollowRedirects = true
    conn.setRequestProperty("User-Agent", "Mozilla/5.0 FeedLauncher")
    if (conn.responseCode == 200) conn.inputStream.use { it.readBytes() } else null
} catch (_: Exception) {
    null
}

/**
 * Searches the catalogue (safe-for-work only). [sorting]: toplist, date_added or random; [portrait] picks tall pictures for
 * a phone and wide ones for a desktop window. Null when the catalogue could not be reached.
 */
suspend fun searchWallpapers(query: String, sorting: String, portrait: Boolean, page: Int, seed: String = ""): WallpaperPage? =
    withContext(Dispatchers.IO) {
        val params = buildString {
            append("categories=111&purity=100")                    // general + anime + people, but SFW only
            append("&sorting=").append(sorting)
            if (sorting == "toplist") append("&topRange=1M")
            if (sorting == "random" && seed.isNotBlank()) append("&seed=").append(seed)     // a seed keeps random pages consistent
            append(if (portrait) "&ratios=portrait&atleast=1080x1920" else "&ratios=landscape&atleast=1920x1080")
            if (query.isNotBlank()) append("&q=").append(URLEncoder.encode(query.trim(), "UTF-8"))
            append("&page=").append(page)
        }
        val body = get("$API/search?$params")?.toString(Charsets.UTF_8) ?: return@withContext null
        try {
            val root = JSONObject(body)
            val data = root.getJSONArray("data")
            val hits = (0 until data.length()).map { i ->
                val o = data.getJSONObject(i)
                val thumbs = o.optJSONObject("thumbs")
                WallpaperHit(
                    id = o.getString("id"),
                    thumb = thumbs?.optString("large").orEmpty().ifBlank { thumbs?.optString("small").orEmpty() },
                    full = o.getString("path"),
                    resolution = o.optString("resolution")
                )
            }
            WallpaperPage(hits, root.optJSONObject("meta")?.optInt("last_page", 1) ?: 1)
        } catch (_: Exception) {
            null
        }
    }

/** Downloads the full picture to [dest] (written to a temporary file first). True when [dest] now holds the new image. */
suspend fun downloadWallpaper(url: String, dest: File): Boolean = withContext(Dispatchers.IO) {
    val bytes = get(url, readTimeoutMs = 120000)
    if (bytes == null || bytes.size < 30_000) return@withContext false
    try {
        dest.parentFile?.mkdirs()
        val tmp = File(dest.parentFile, dest.name + ".tmp")
        tmp.writeBytes(bytes)
        if (dest.exists()) dest.delete()
        tmp.renameTo(dest) || run { dest.writeBytes(bytes); true }
    } catch (_: Exception) {
        false
    }
}
