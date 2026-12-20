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

    private var lastMusicBrainz = 0L

    /** GET with the answer's text, or null. MusicBrainz allows one request a second: spaced out, and retried on 503. */
    private fun get(url: String, attempts: Int = 4): String? {
        val mb = "musicbrainz.org" in url
        repeat(attempts) { n ->
            if (mb) synchronized(this) {
                val wait = lastMusicBrainz + 1300 - System.currentTimeMillis()
                if (wait > 0) Thread.sleep(wait)
                lastMusicBrainz = System.currentTimeMillis()
            }
            try {
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 10000
                c.readTimeout = 15000
                c.setRequestProperty("User-Agent", UA)
                c.setRequestProperty("Accept", "application/json")
                val code = c.responseCode
                if (code == 200) return c.inputStream.bufferedReader().use { it.readText() }
                DiscLog.log("GET ${url.take(110)} -> HTTP $code")
                if (code != 503 && code != 429) return null
                val retry = c.getHeaderField("Retry-After")?.toLongOrNull()
                Thread.sleep(((retry ?: (2L * (n + 1))).coerceAtMost(8)) * 1000)
            } catch (e: Exception) {
                DiscLog.log("GET ${url.take(110)} failed: $e")
                return null
            }
        }
        return null
    }

    /** MusicBrainz' own TOC form: first track, last track, lead-out and the track offsets. */
    private fun tocParam(toc: Toc): String {
        val t = toc.tracks
        return "${t.first().number}+${t.last().number}+${toc.leadOutFrame}+" + t.joinToString("+") { it.startFrame.toString() }
    }

    private fun lookupMusicBrainz(toc: Toc): DiscMeta? {
        val id = discId(toc)
        DiscLog.log("disc id $id")
        val inc = "fmt=json&inc=artist-credits+recordings"
        // exact disc id only: a fuzzy match on the table of contents returns other albums of similar length
        val body = get("https://musicbrainz.org/ws/2/discid/$id?$inc") ?: return null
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

    /** MusicBrainz first; GnuDB (CDDB) for the names when it has nothing; iTunes for a cover when there still is none. */
    fun lookup(toc: Toc): DiscMeta? {
        var meta = lookupMusicBrainz(toc) ?: lookupCddb(toc)
        if (meta != null && meta.coverUrl == null) {
            val cover = itunesCover(meta.artist, meta.title)
            if (cover != null) meta = DiscMeta(meta.title, meta.artist, meta.trackTitles, cover, meta.printUrl)
        }
        return meta
    }

    private fun cddbId(toc: Toc): String {
        fun sum(n: Int): Int { var x = n; var r = 0; while (x > 0) { r += x % 10; x /= 10 }; return r }
        val n = toc.tracks.sumOf { sum(it.startFrame / 75) }
        val t = toc.leadOutFrame / 75 - toc.tracks.first().startFrame / 75
        return "%08x".format(((n % 255) shl 24) or (t shl 8) or toc.tracks.size)
    }

    private fun lookupCddb(toc: Toc): DiscMeta? = try {
        val id = cddbId(toc)
        val hello = "hello=user+localhost+FeedLauncher+1.22&proto=6"
        val query = "http://gnudb.gnudb.org/~cddb/cddb.cgi?cmd=cddb+query+$id+${toc.tracks.size}+" +
            toc.tracks.joinToString("+") { it.startFrame.toString() } + "+${toc.leadOutFrame / 75}&$hello"
        val answer = getText(query)?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() && it != "." }
        // "200 <category> <id> <artist> / <title>", or 210 / 211 followed by such lines without the code
        val hit = answer?.firstOrNull()?.let { first ->
            // 200 = one exact match, 210 = several exact matches; 211 (inexact matches) is not trusted
            if (first.startsWith("200")) first.removePrefix("200").trim()
            else if (first.startsWith("210")) answer.getOrNull(1) else null
        }
        if (hit == null) { DiscLog.log("GnuDB: nothing for $id (${answer?.firstOrNull()})"); null } else {
            val category = hit.substringBefore(' ')
            val rest = hit.substringAfter(' ')
            val discId = rest.substringBefore(' ')
            val read = getText("http://gnudb.gnudb.org/~cddb/cddb.cgi?cmd=cddb+read+$category+$discId&$hello")?.lines().orEmpty()
            // the entry must describe this disc: its stored track offsets have to match ours (within two seconds)
            val offsets = read.mapNotNull { Regex("^#\\s*(\\d+)\\s*$").find(it)?.groupValues?.get(1)?.toIntOrNull() }
            val mismatch = offsets.size >= toc.tracks.size &&
                toc.tracks.indices.any { kotlin.math.abs(offsets[it] - toc.tracks[it].startFrame) > 150 }
            if (mismatch) DiscLog.log("GnuDB: entry does not match the track offsets, ignored")
            val titles = HashMap<Int, String>()
            var dtitle = ""
            for (line in read) {
                if (line.startsWith("DTITLE=")) dtitle += line.removePrefix("DTITLE=")
                else if (line.startsWith("TTITLE")) {
                    val i = line.substring(6, line.indexOf('=')).toIntOrNull() ?: continue
                    titles[i] = (titles[i] ?: "") + line.substringAfter('=').trim()
                }
            }
            val artist = dtitle.substringBefore(" / ", "").trim()
            val album = dtitle.substringAfter(" / ", dtitle).trim()
            DiscLog.log("GnuDB: $album / $artist")
            if (mismatch || dtitle.isBlank()) null
            else DiscMeta(album, artist, (0 until toc.tracks.size).map { titles[it].orEmpty() }, null, null)
        }
    } catch (e: Exception) {
        DiscLog.log("GnuDB lookup failed: $e")
        null
    }

    private fun getText(url: String): String? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 15000
        c.setRequestProperty("User-Agent", UA)
        if (c.responseCode == 200) c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        else { DiscLog.log("GET ${url.take(110)} -> HTTP ${c.responseCode}"); null }
    } catch (e: Exception) {
        DiscLog.log("GET ${url.take(110)} failed: $e")
        null
    }

    /** A bigger album cover from the iTunes search (no key needed), or null. */
    private fun itunesCover(artist: String, album: String): String? = try {
        val term = java.net.URLEncoder.encode("$artist $album".trim(), "UTF-8")
        val body = getText("https://itunes.apple.com/search?term=$term&entity=album&limit=3")
        val results = body?.let { org.json.JSONObject(it).optJSONArray("results") }
        val url = results?.let { r -> (0 until r.length()).map { r.getJSONObject(it) }.firstOrNull()?.optString("artworkUrl100") }
        url?.takeIf { it.startsWith("http") }?.replace("100x100bb", "600x600bb")?.also { DiscLog.log("cover from iTunes") }
    } catch (_: Exception) {
        null
    }
}
