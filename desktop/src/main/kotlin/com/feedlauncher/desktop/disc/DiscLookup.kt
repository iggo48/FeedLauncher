package com.feedlauncher.desktop.disc

import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Base64

/** What the online databases know about a disc. */
class DiscMeta(
    val title: String,
    val artist: String,
    val trackTitles: List<String>,
    /** Album cover (front), image URL, or null. */
    val coverUrl: String?,
    /** Picture of the disc itself (the print on the label side), or null. */
    val printUrl: String?
)

/** MusicBrainz disc id lookup and Cover Art Archive pictures. Everything here is best effort; null when nothing is found. */
object DiscLookup {
    private const val UA = "FeedLauncher/1.22 ( https://github.com/iggo48/FeedLauncher )"

    /** The MusicBrainz disc id of [toc] (SHA-1 over the first / last track and 100 offsets, in MusicBrainz' base 64). */
    fun discId(toc: Toc): String {
        val audio = toc.tracks
        val first = audio.first().number
        val last = audio.last().number
        val sb = StringBuilder()
        sb.append("%02X".format(first)).append("%02X".format(last))
        val offsets = IntArray(100)
        offsets[0] = toc.leadOutFrame
        for (t in audio) if (t.number in 1..99) offsets[t.number] = t.startFrame
        for (o in offsets) sb.append("%08X".format(o))
        val sha = MessageDigest.getInstance("SHA-1").digest(sb.toString().toByteArray(Charsets.US_ASCII))
        return Base64.getEncoder().encodeToString(sha).replace('+', '.').replace('/', '_').replace('=', '-')
    }

    private fun get(url: String): String? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 15000
        c.setRequestProperty("User-Agent", UA)
        c.setRequestProperty("Accept", "application/json")
        val code = c.responseCode
        if (code == 200) c.inputStream.bufferedReader().use { it.readText() }
        else { DiscLog.log("GET $url -> HTTP $code"); null }
    } catch (e: Exception) {
        DiscLog.log("GET $url failed: $e")
        null
    }

    /** MusicBrainz' own TOC form: first track, last track, lead-out and the track offsets. */
    private fun tocParam(toc: Toc): String {
        val t = toc.tracks
        return "${t.first().number}+${t.last().number}+${toc.leadOutFrame}+" + t.joinToString("+") { it.startFrame.toString() }
    }

    fun lookup(toc: Toc): DiscMeta? {
        val id = discId(toc)
        DiscLog.log("disc id $id")
        val inc = "fmt=json&inc=artist-credits+recordings"
        // exact disc id first, then a fuzzy match on the table of contents
        val body = get("https://musicbrainz.org/ws/2/discid/$id?$inc")
            ?: get("https://musicbrainz.org/ws/2/discid/-?$inc&toc=${tocParam(toc)}&cdstubs=no")
            ?: return null
        return try {
            val releases = org.json.JSONObject(body).optJSONArray("releases") ?: return null
            if (releases.length() == 0) { DiscLog.log("no release for this disc"); return null }
            // prefer a release with a cover; the first one otherwise
            val list = (0 until releases.length()).map { releases.getJSONObject(it) }
            val release = list.firstOrNull { it.optJSONObject("cover-art-archive")?.optBoolean("front") == true } ?: list.first()
            val artist = release.optJSONArray("artist-credit")?.let { ac ->
                (0 until ac.length()).joinToString("") { i ->
                    val o = ac.getJSONObject(i)
                    o.optString("name") + o.optString("joinphrase")
                }
            }.orEmpty()
            val media = release.optJSONArray("media")
            var titles = emptyList<String>()
            if (media != null) {
                val mediums = (0 until media.length()).map { media.getJSONObject(it) }
                val medium = mediums.firstOrNull { m ->
                    val discs = m.optJSONArray("discs")
                    discs != null && (0 until discs.length()).any { discs.getJSONObject(it).optString("id") == id }
                } ?: mediums.firstOrNull()
                titles = medium?.optJSONArray("tracks")?.let { t -> (0 until t.length()).map { t.getJSONObject(it).optString("title") } }.orEmpty()
            }
            val mbid = release.optString("id")
            var cover: String? = null
            var print: String? = null
            if (mbid.isNotEmpty()) {
                val art = get("https://coverartarchive.org/release/$mbid")
                if (art != null) {
                    val images = org.json.JSONObject(art).optJSONArray("images")
                    if (images != null) for (i in 0 until images.length()) {
                        val img = images.getJSONObject(i)
                        val types = img.optJSONArray("types")?.let { t -> (0 until t.length()).map { t.getString(it) } }.orEmpty()
                        val thumb = img.optJSONObject("thumbnails")?.optString("500")?.takeIf { it.isNotEmpty() }
                            ?: img.optJSONObject("thumbnails")?.optString("large")?.takeIf { it.isNotEmpty() }
                            ?: img.optString("image")
                        if (print == null && "Medium" in types) print = thumb
                        if (cover == null && (img.optBoolean("front") || "Front" in types)) cover = thumb
                    }
                }
            }
            DiscLog.log("album: ${release.optString("title")} / $artist, cover=${cover != null}, print=${print != null}")
            DiscMeta(release.optString("title"), artist, titles, cover, print)
        } catch (e: Exception) {
            DiscLog.log("lookup failed: $e")
            null
        }
    }
}
