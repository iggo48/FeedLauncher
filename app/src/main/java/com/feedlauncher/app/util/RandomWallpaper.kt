package com.feedlauncher.app.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private fun fetchBytes(url: String): ByteArray? = try {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 15000
    conn.readTimeout = 45000
    conn.instanceFollowRedirects = true
    conn.setRequestProperty("User-Agent", "Mozilla/5.0 FeedLauncher")
    if (conn.responseCode == 200) conn.inputStream.use { it.readBytes() } else null
} catch (_: Exception) {
    null
}

private fun looksLikeImage(b: ByteArray?): Boolean =
    b != null && b.size > 30_000 && ((b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte()) || (b[1] == 'P'.code.toByte() && b[2] == 'N'.code.toByte()))

/**
 * Downloads a random, good-looking photo to [dest]: Picsum (curated Unsplash photos) first, then the Bing picture of the
 * day archive. Returns true when [dest] now holds a new image.
 */
suspend fun downloadRandomWallpaper(
    dest: File,
    portrait: Boolean,
    picsumBase: String = "https://picsum.photos"
): Boolean = withContext(Dispatchers.IO) {
    val (w, h) = if (portrait) 1080 to 1920 else 1920 to 1080
    var bytes = fetchBytes("$picsumBase/$w/$h.jpg?random=${System.currentTimeMillis()}")
    if (!looksLikeImage(bytes)) {
        bytes = try {
            val json = fetchBytes("https://www.bing.com/HPImageArchive.aspx?format=js&idx=${(0..7).random()}&n=1&mkt=en-US")
                ?.toString(Charsets.UTF_8)
            val path = JSONObject(json ?: return@withContext false).getJSONArray("images").getJSONObject(0).getString("url")
            fetchBytes("https://www.bing.com" + path.replace(Regex("_\\d+x\\d+\\."), "_1920x1080."))
        } catch (_: Exception) {
            null
        }
    }
    if (!looksLikeImage(bytes)) return@withContext false
    try {
        dest.parentFile?.mkdirs()
        val tmp = File(dest.parentFile, dest.name + ".tmp")
        tmp.writeBytes(bytes!!)
        if (dest.exists()) dest.delete()
        tmp.renameTo(dest) || run { dest.writeBytes(bytes); true }
    } catch (e: Exception) {
        System.err.println("random wallpaper: $e")
        false
    }
}
