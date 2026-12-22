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

/** One album found by a text search in an online database; [DiscLookup.resolve] turns it into full metadata. */
class DiscHit(
    val source: String,
    val id: String,
    val title: String,
    val artist: String,
    val year: String,
    val trackCount: Int,
    val coverUrl: String?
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

    private fun mediumsOf(release: org.json.JSONObject): List<org.json.JSONObject> =
        release.optJSONArray("media")?.let { m -> (0 until m.length()).map { m.getJSONObject(it) } }.orEmpty()

    /** True when the medium has as many tracks as this disc and every track is about as long (within 3.5 s). */
    private fun mediumFits(medium: org.json.JSONObject, toc: Toc): Boolean {
        val tracks = medium.optJSONArray("tracks") ?: return false
        val ours = toc.audioTracks
        if (tracks.length() != ours.size) return false
        return ours.indices.all { i ->
            val len = tracks.getJSONObject(i).optLong("length", -1)
            len > 0 && kotlin.math.abs(len - toc.lengthMs(ours[i])) <= 3500
        }
    }

    private fun lookupMusicBrainz(toc: Toc): DiscMeta? {
        val id = discId(toc)
        DiscLog.log("disc id $id")
        val inc = "fmt=json&inc=artist-credits+recordings"
        var exact = true
        var body = get("https://musicbrainz.org/ws/2/discid/$id?$inc")
        if (body == null) {
            // another pressing of the same album has another disc id: ask for similar tables of contents, but only accept a
            // release whose track lengths agree with this disc (a plain fuzzy match returns unrelated albums of similar length)
            exact = false
            body = get("https://musicbrainz.org/ws/2/discid/-?toc=${tocParam(toc)}&cdstubs=no&$inc") ?: return null
        }
        return try {
            val releases = org.json.JSONObject(body).optJSONArray("releases") ?: return null
            if (releases.length() == 0) { DiscLog.log("no release for this disc"); return null }
            val all = (0 until releases.length()).map { releases.getJSONObject(it) }
            val list = if (exact) all else all.filter { r -> mediumsOf(r).any { m -> mediumFits(m, toc) } }
            if (list.isEmpty()) { DiscLog.log("MusicBrainz: ${all.size} similar release(s), none with matching track lengths"); return null }
            if (!exact) DiscLog.log("MusicBrainz: matched by track lengths (another pressing)")
            // prefer a release with a cover; the first one otherwise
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
                } ?: mediums.firstOrNull { mediumFits(it, toc) } ?: mediums.firstOrNull()
                titles = medium?.optJSONArray("tracks")?.let { t -> (0 until t.length()).map { t.getJSONObject(it).optString("title") } }.orEmpty()
            }
            val mbid = release.optString("id")
            val (cover, print) = if (mbid.isNotEmpty()) coverArt(mbid) else Pair(null, null)
            DiscLog.log("album: ${release.optString("title")} / $artist, cover=${cover != null}, print=${print != null}")
            DiscMeta(release.optString("title"), artist, titles, cover, print)
        } catch (e: Exception) {
            DiscLog.log("lookup failed: $e")
            null
        }
    }

    /** Front cover and disc print ("Medium") pictures of a MusicBrainz release from the Cover Art Archive. */
    private fun coverArt(mbid: String): Pair<String?, String?> {
        var cover: String? = null
        var print: String? = null
        val art = get("https://coverartarchive.org/release/$mbid") ?: return Pair(null, null)
        try {
            val images = org.json.JSONObject(art).optJSONArray("images")
            if (images != null) for (i in 0 until images.length()) {
                val img = images.getJSONObject(i)
                val types = img.optJSONArray("types")?.let { t -> (0 until t.length()).map { t.getString(it) } }.orEmpty()
                // the biggest ready-made size: a 500 px picture turns blurry once it fills the big spinning disc
                val th = img.optJSONObject("thumbnails")
                val thumb = th?.optString("1200")?.takeIf { it.isNotEmpty() }
                    ?: th?.optString("500")?.takeIf { it.isNotEmpty() }
                    ?: th?.optString("large")?.takeIf { it.isNotEmpty() }
                    ?: img.optString("image")
                if (print == null && "Medium" in types) print = thumb
                if (cover == null && (img.optBoolean("front") || "Front" in types)) cover = thumb
            }
        } catch (e: Exception) {
            DiscLog.log("cover art parse failed: $e")
        }
        return Pair(cover, print)
    }

    private fun artistOf(o: org.json.JSONObject): String = o.optJSONArray("artist-credit")?.let { ac ->
        (0 until ac.length()).joinToString("") { i ->
            val c = ac.getJSONObject(i)
            c.optString("name") + c.optString("joinphrase")
        }
    }.orEmpty()

    private fun probe(url: String): Boolean = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "HEAD"
        c.connectTimeout = 8000
        c.readTimeout = 8000
        c.setRequestProperty("User-Agent", UA)
        c.responseCode == 200
    } catch (_: Exception) {
        false
    }

    /** The biggest iTunes artwork that exists for an artworkUrl100 (they serve any size up to the original, often 1200 or more). */
    private fun bigItunes(url100: String): String {
        for (size in listOf("1200x1200bb", "1000x1000bb")) {
            val big = url100.replace("100x100bb", size)
            if (probe(big)) return big
        }
        return url100.replace("100x100bb", "600x600bb")
    }

    /** A saved cover that came from a small thumbnail (500 px / 600 px) swapped for a bigger one when the server has it. */
    fun upgradeCover(url: String?): String? {
        if (url == null) return null
        val big = when {
            url.contains("coverartarchive.org") && url.endsWith("-500.jpg") -> url.removeSuffix("-500.jpg") + "-1200.jpg"
            url.contains("600x600bb") -> url.replace("600x600bb", "1200x1200bb")
            else -> return url
        }
        return if (probe(big)) big else url
    }

    private fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")

    // ---------- text search, for picking the right album by hand ----------

    /** Searches MusicBrainz, Deezer and iTunes for albums matching [query]; the results of the three are interleaved. */
    fun searchAlbums(query: String): List<DiscHit> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        var mb = emptyList<DiscHit>()
        var dz = emptyList<DiscHit>()
        var it = emptyList<DiscHit>()
        val threads = listOf(
            Thread { mb = searchMusicBrainz(q) },
            Thread { dz = searchDeezer(q) },
            Thread { it = searchItunes(q) }
        )
        threads.forEach { t -> t.isDaemon = true; t.start() }
        threads.forEach { t -> t.join(40000) }
        val out = ArrayList<DiscHit>()
        for (i in 0 until maxOf(mb.size, dz.size, it.size)) {
            mb.getOrNull(i)?.let { h -> out += h }
            dz.getOrNull(i)?.let { h -> out += h }
            it.getOrNull(i)?.let { h -> out += h }
        }
        return out
    }

    private fun searchMusicBrainz(q: String): List<DiscHit> = try {
        val words = q.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.take(8)
        val lucene = words.joinToString(" AND ") { "(release:$it OR artist:$it)" }
        val body = if (words.isEmpty()) null else get("https://musicbrainz.org/ws/2/release/?query=${enc(lucene)}&fmt=json&limit=12")
        val arr = body?.let { org.json.JSONObject(it).optJSONArray("releases") }
        val seen = HashSet<String>()
        (0 until (arr?.length() ?: 0)).mapNotNull { i ->
            val r = arr!!.getJSONObject(i)
            val id = r.optString("id")
            val hit = DiscHit(
                "MusicBrainz", id, r.optString("title"), artistOf(r), r.optString("date").take(4),
                r.optInt("track-count"), "https://coverartarchive.org/release/$id/front-250"
            )
            // the same album is often listed once per edition: keep the first of each title / artist / length
            if (id.isEmpty() || !seen.add("${hit.title.lowercase()}|${hit.artist.lowercase()}|${hit.trackCount}")) null else hit
        }.also { DiscLog.log("MusicBrainz search '$q': ${it.size}") }
    } catch (e: Exception) {
        DiscLog.log("MusicBrainz search failed: $e")
        emptyList()
    }

    private fun searchDeezer(q: String): List<DiscHit> = try {
        val arr = get("https://api.deezer.com/search/album?q=${enc(q)}&limit=12")?.let { org.json.JSONObject(it).optJSONArray("data") }
        (0 until (arr?.length() ?: 0)).map { i ->
            val a = arr!!.getJSONObject(i)
            DiscHit(
                "Deezer", a.optLong("id").toString(), a.optString("title"), a.optJSONObject("artist")?.optString("name").orEmpty(), "",
                a.optInt("nb_tracks"), a.optString("cover_medium").takeIf { it.startsWith("http") }
            )
        }.also { DiscLog.log("Deezer search '$q': ${it.size}") }
    } catch (e: Exception) {
        DiscLog.log("Deezer search failed: $e")
        emptyList()
    }

    private fun searchItunes(q: String): List<DiscHit> = try {
        val seen = HashSet<Long>()
        val out = ArrayList<DiscHit>()
        for (country in listOf("", "&country=pl")) {
            val arr = get("https://itunes.apple.com/search?term=${enc(q)}&entity=album&limit=10$country")
                ?.let { org.json.JSONObject(it).optJSONArray("results") } ?: continue
            for (i in 0 until arr.length()) {
                val a = arr.getJSONObject(i)
                val id = a.optLong("collectionId")
                if (id == 0L || !seen.add(id)) continue
                out += DiscHit(
                    "iTunes", id.toString(), a.optString("collectionName"), a.optString("artistName"),
                    a.optString("releaseDate").take(4), a.optInt("trackCount"), a.optString("artworkUrl100").takeIf { it.startsWith("http") }
                )
            }
        }
        out.also { DiscLog.log("iTunes search '$q': ${it.size}") }
    } catch (e: Exception) {
        DiscLog.log("iTunes search failed: $e")
        emptyList()
    }

    /** The full data of a search result: track titles and the cover (for MusicBrainz also the disc print), or null. */
    fun resolve(hit: DiscHit, discTracks: Int): DiscMeta? = try {
        when (hit.source) {
            "MusicBrainz" -> resolveMusicBrainz(hit, discTracks)
            "Deezer" -> resolveDeezer(hit)
            else -> resolveItunes(hit)
        }
    } catch (e: Exception) {
        DiscLog.log("resolve ${hit.source} failed: $e")
        null
    }

    private fun resolveMusicBrainz(hit: DiscHit, discTracks: Int): DiscMeta? {
        val body = get("https://musicbrainz.org/ws/2/release/${hit.id}?inc=recordings&fmt=json") ?: return null
        val media = org.json.JSONObject(body).optJSONArray("media")
        val mediums = (0 until (media?.length() ?: 0)).map { media!!.getJSONObject(it) }
        fun titles(m: org.json.JSONObject) = m.optJSONArray("tracks")?.let { t -> (0 until t.length()).map { t.getJSONObject(it).optString("title") } }.orEmpty()
        val medium = mediums.firstOrNull { titles(it).size == discTracks } ?: mediums.firstOrNull()
        val (cover, print) = coverArt(hit.id)
        return DiscMeta(hit.title, hit.artist, medium?.let { titles(it) }.orEmpty(), cover ?: hit.coverUrl, print)
    }

    private fun resolveDeezer(hit: DiscHit): DiscMeta? {
        val tracks = get("https://api.deezer.com/album/${hit.id}/tracks?limit=200")?.let { org.json.JSONObject(it).optJSONArray("data") } ?: return null
        val titles = (0 until tracks.length()).map { tracks.getJSONObject(it).optString("title") }
        val cover = get("https://api.deezer.com/album/${hit.id}")?.let { org.json.JSONObject(it).optString("cover_xl") }?.takeIf { it.startsWith("http") }
        return DiscMeta(hit.title, hit.artist, titles, cover ?: hit.coverUrl, null)
    }

    private fun resolveItunes(hit: DiscHit): DiscMeta? {
        var results: org.json.JSONArray? = null
        for (country in listOf("", "&country=pl")) {
            results = get("https://itunes.apple.com/lookup?id=${hit.id}&entity=song&limit=200$country")
                ?.let { org.json.JSONObject(it).optJSONArray("results") }
            if (results != null && results.length() > 1) break
        }
        val r = results ?: return null
        val songs = (0 until r.length()).map { r.getJSONObject(it) }.filter { it.optString("wrapperType") == "track" }
            .sortedWith(compareBy({ it.optInt("discNumber", 1) }, { it.optInt("trackNumber") }))
        val cover = (0 until r.length()).map { r.getJSONObject(it) }.firstOrNull { it.optString("wrapperType") == "collection" }
            ?.optString("artworkUrl100")?.takeIf { it.startsWith("http") }?.let { bigItunes(it) }
        return DiscMeta(hit.title, hit.artist, songs.map { it.optString("trackName") }, cover ?: hit.coverUrl, null)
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

    private fun lookupCddb(toc: Toc): DiscMeta? {
        try {
            val id = cddbId(toc)
            val hello = "hello=user+localhost+FeedLauncher+1.22&proto=6"
            val query = "http://gnudb.gnudb.org/~cddb/cddb.cgi?cmd=cddb+query+$id+${toc.tracks.size}+" +
                toc.tracks.joinToString("+") { it.startFrame.toString() } + "+${toc.leadOutFrame / 75}&$hello"
            val answer = getText(query)?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() && it != "." }.orEmpty()
            val first = answer.firstOrNull().orEmpty()
            // 200: one exact match; 210 / 211: a list of exact / inexact matches. Inexact ones are fine: they are checked below.
            val candidates = when {
                first.startsWith("200") -> listOf(first.removePrefix("200").trim())
                first.startsWith("210") || first.startsWith("211") -> answer.drop(1).take(6)
                else -> emptyList()
            }
            if (candidates.isEmpty()) { DiscLog.log("GnuDB: nothing for $id ($first)"); return null }
            for (hit in candidates) {
                val category = hit.substringBefore(' ')
                val discId = hit.substringAfter(' ').substringBefore(' ')
                val read = getText("http://gnudb.gnudb.org/~cddb/cddb.cgi?cmd=cddb+read+$category+$discId&$hello")?.lines().orEmpty()
                if (!cddbFits(read, toc)) { DiscLog.log("GnuDB: entry $category/$discId does not match the track lengths"); continue }
                val titles = HashMap<Int, String>()
                var dtitle = ""
                for (line in read) {
                    if (line.startsWith("DTITLE=")) dtitle += line.removePrefix("DTITLE=")
                    else if (line.startsWith("TTITLE")) {
                        val i = line.substring(6, line.indexOf('=')).toIntOrNull() ?: continue
                        titles[i] = (titles[i] ?: "") + line.substringAfter('=').trim()
                    }
                }
                if (dtitle.isBlank()) continue
                val artist = dtitle.substringBefore(" / ", "").trim()
                val album = dtitle.substringAfter(" / ", dtitle).trim()
                DiscLog.log("GnuDB: $album / $artist")
                return DiscMeta(album, artist, (0 until toc.tracks.size).map { titles[it].orEmpty() }, null, null)
            }
            return null
        } catch (e: Exception) {
            DiscLog.log("GnuDB lookup failed: $e")
            return null
        }
    }

    /** A CDDB entry lists the track offsets and the disc length of the disc it was made from: its track lengths have to match ours. */
    private fun cddbFits(read: List<String>, toc: Toc): Boolean {
        val offsets = read.mapNotNull { Regex("^#\\s*(\\d+)\\s*$").find(it)?.groupValues?.get(1)?.toIntOrNull() }
        val seconds = read.firstNotNullOfOrNull { Regex("^#\\s*Disc length:\\s*(\\d+)", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1)?.toIntOrNull() }
        val n = toc.tracks.size
        if (offsets.size != n || seconds == null) return false
        return (0 until n).all { i ->
            val theirs = (if (i + 1 < n) offsets[i + 1] else seconds * 75) - offsets[i]
            val ours = (if (i + 1 < n) toc.tracks[i + 1].startFrame else toc.leadOutFrame) - toc.tracks[i].startFrame
            kotlin.math.abs(theirs - ours) <= 262   // 3.5 s
        }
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

    /** A cover picture address for an album by name (iTunes), for when the lookup had none or it could not be downloaded. */
    fun coverFor(artist: String, album: String): String? = itunesCover(artist, album)

    /** A bigger album cover from the iTunes search (no key needed), or null. */
    private fun itunesCover(artist: String, album: String): String? = try {
        val term = java.net.URLEncoder.encode("$artist $album".trim(), "UTF-8")
        val body = getText("https://itunes.apple.com/search?term=$term&entity=album&limit=3")
        val results = body?.let { org.json.JSONObject(it).optJSONArray("results") }
        val url = results?.let { r -> (0 until r.length()).map { r.getJSONObject(it) }.firstOrNull()?.optString("artworkUrl100") }
        url?.takeIf { it.startsWith("http") }?.let { bigItunes(it) }?.also { DiscLog.log("cover from iTunes") }
    } catch (_: Exception) {
        null
    }
}
