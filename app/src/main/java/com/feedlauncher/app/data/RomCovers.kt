package com.feedlauncher.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLEncoder
import java.net.HttpURLConnection
import java.net.URL

/**
 * Finds cover art for ROMs. File names rarely match the official names exactly ("Super Mario World.sfc" vs
 * "Super Mario World (USA)"), so the official game list of the console (libretro database, downloaded once and cached)
 * is matched against the cleaned-up file name; the cover itself comes from the libretro-thumbnails repository.
 */
private const val DB_BASE = "https://raw.githubusercontent.com/libretro/libretro-database/master/metadat"
private const val THUMB_BASE = "https://raw.githubusercontent.com/libretro-thumbnails"
private const val INDEX_MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000

private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

private fun download(url: String): String? = try {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 15000
    conn.readTimeout = 30000
    if (conn.responseCode == 200) conn.inputStream.bufferedReader().use { it.readText() } else null
} catch (_: Exception) {
    null
}

/** Official game names of a console (from the libretro database dats), cached on disk; null when unavailable. */
private fun loadIndex(context: Context, console: RomConsole): List<String>? {
    val dir = File(context.cacheDir, "rom_covers").apply { mkdirs() }
    val cache = File(dir, "${console.id}.txt")
    if (cache.isFile && System.currentTimeMillis() - cache.lastModified() < INDEX_MAX_AGE_MS) {
        return cache.readLines().filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
    }
    val system = enc(console.thumbSystem)
    // Cartridge consoles are listed by No-Intro, disc consoles by Redump, some (PSP) by both under different spellings
    val names = listOf("no-intro", "redump").flatMap { db ->
        download("$DB_BASE/$db/$system.dat")?.lineSequence()
            ?.mapNotNull { Regex("^\\tname \"(.*)\"\\s*$").find(it)?.groupValues?.get(1) }
            ?.toList().orEmpty()
    }.distinct()
    if (names.isEmpty()) return cache.takeIf { it.isFile }?.readLines()?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }
    cache.writeText(names.joinToString("\n"))
    return names
}

private val Stopwords = setOf("the", "a", "an")

/** Comparable form of a title: no (tags) / [tags], no punctuation or articles, "&" = "and", lower case. */
internal fun normalizeTitle(name: String): String =
    name.replace(Regex("\\s*[\\(\\[][^\\)\\]]*[\\)\\]]"), " ")
        .lowercase()
        .replace("&", " and ")
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.isNotEmpty() && it !in Stopwords }
        .joinToString("")

/** Lower is better: prefers USA, then World / Europe releases, and plain releases over betas, prototypes, revisions. */
private fun releaseScore(name: String): Int {
    val lower = name.lowercase()
    var score = when {
        "(usa" in lower -> 0
        "(world" in lower -> 1
        "(europe" in lower -> 2
        else -> 3
    }
    for (bad in listOf("beta", "proto", "demo", "sample", "unl", "pirate", "(rev", "(alt", "kiosk", "promo")) {
        if (bad in lower) score += 10
    }
    return score
}

/** Official names that could belong to a ROM's file name, best first (at most [limit]). */
internal fun candidateOfficialNames(fileName: String, index: List<String>, limit: Int = 6): List<String> {
    val target = normalizeTitle(fileName)
    if (target.isEmpty()) return emptyList()
    val byNorm = index.groupBy { normalizeTitle(it) }
    val similar = byNorm[target] ?: byNorm.entries
        .filter { (k, _) -> k.startsWith(target) && target.length >= 6 }
        .flatMap { it.value }
    val ordered = similar.sortedWith(compareBy({ releaseScore(it) }, { it.length }))
    return (listOfNotNull(fileName.takeIf { it in index }) + ordered).distinct().take(limit)
}

/** Result of asking the thumbnail repository for a cover: the real image's name, or null if there is none. */
private fun probeCover(console: RomConsole, officialName: String, folder: String = "Named_Boxarts"): String? {
    // The repository stores some covers (e.g. every disc of a multi-disc game) as tiny link files whose text is the
    // name of the real image; a real image is far bigger than the 300 bytes read here.
    return try {
        val conn = URL(thumbUrl(console, officialName, folder)).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 30000
        if (conn.responseCode != 200) return null
        val buf = ByteArray(300)
        var n = 0
        conn.inputStream.use { input ->
            while (n < buf.size) {
                val r = input.read(buf, n, buf.size - n)
                if (r < 0) break
                n += r
            }
        }
        val text = if (n < buf.size) String(buf, 0, n, Charsets.UTF_8).trim() else ""
        if (text.endsWith(".png") && text.none { it.code < 32 }) text.removeSuffix(".png") else officialName
    } catch (_: Exception) {
        null
    }
}

private fun thumbUrl(console: RomConsole, officialName: String, folder: String = "Named_Boxarts"): String {
    val repo = console.thumbSystem.replace(' ', '_')
    val safe = officialName.replace(Regex("[&*/:`<>?\\\\|]"), "_")
    return "$THUMB_BASE/${enc(repo)}/master/$folder/${enc(safe)}.png"
}

private fun httpGet(url: String, bearer: String): String? = try {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 15000
    conn.readTimeout = 30000
    conn.setRequestProperty("Authorization", "Bearer $bearer")
    if (conn.responseCode == 200) conn.inputStream.bufferedReader().use { it.readText() } else null
} catch (_: Exception) {
    null
}

/** A logo (transparent PNG) for [title] from SteamGridDB, or null. Needs the user's API key. */
private fun steamGridDbLogo(title: String, key: String): String? {
    val term = title.replace(Regex("\\s*[\\(\\[][^\\)\\]]*[\\)\\]]"), " ").replace(Regex("\\s+"), " ").trim()
    if (term.isEmpty()) return null
    return try {
        val search = org.json.JSONObject(httpGet("https://www.steamgriddb.com/api/v2/search/autocomplete/${enc(term)}", key) ?: return null)
        val games = search.optJSONArray("data") ?: return null
        val id = (0 until games.length()).map { games.getJSONObject(it) }.firstOrNull()?.optInt("id", 0) ?: return null
        if (id == 0) return null
        val logos = org.json.JSONObject(
            httpGet("https://www.steamgriddb.com/api/v2/logos/game/$id?types=static&mimes=image/png", key) ?: return null
        ).optJSONArray("data") ?: return null
        if (logos.length() == 0) null else logos.getJSONObject(0).optString("url").takeIf { it.startsWith("http") }
    } catch (_: Exception) {
        null
    }
}

/** A cover (box art / grid) for [title] from SteamGridDB, or null. For consoles the libretro thumbnails do not cover (Switch). */
private fun steamGridDbCover(title: String, key: String): String? {
    val term = title.replace(Regex("\\s*[\\(\\[][^\\)\\]]*[\\)\\]]"), " ").replace(Regex("\\s+"), " ").trim()
    if (term.isEmpty()) return null
    return try {
        val games = org.json.JSONObject(httpGet("https://www.steamgriddb.com/api/v2/search/autocomplete/${enc(term)}", key) ?: return null)
            .optJSONArray("data") ?: return null
        val id = (0 until games.length()).map { games.getJSONObject(it) }.firstOrNull()?.optInt("id", 0) ?: return null
        if (id == 0) return null
        for (dims in listOf("600x900", "342x482,660x930", "512x512,1024x1024")) {
            val grids = org.json.JSONObject(
                httpGet("https://www.steamgriddb.com/api/v2/grids/game/$id?dimensions=$dims&types=static", key) ?: continue
            ).optJSONArray("data") ?: continue
            if (grids.length() > 0) return grids.getJSONObject(0).optString("url").takeIf { it.startsWith("http") }
        }
        null
    } catch (_: Exception) {
        null
    }
}

/** Logos from SteamGridDB for [title]: up to [limit] image URLs over the first few matching games. */
private fun steamGridDbLogos(title: String, key: String, limit: Int = 12): List<String> {
    val term = title.replace(Regex("\\s*[\\(\\[][^\\)\\]]*[\\)\\]]"), " ").replace(Regex("\\s+"), " ").trim()
    if (term.isEmpty()) return emptyList()
    return try {
        val games = org.json.JSONObject(httpGet("https://www.steamgriddb.com/api/v2/search/autocomplete/${enc(term)}", key) ?: return emptyList())
            .optJSONArray("data") ?: return emptyList()
        val out = LinkedHashSet<String>()
        for (i in 0 until minOf(games.length(), 3)) {
            val id = games.getJSONObject(i).optInt("id", 0).takeIf { it != 0 } ?: continue
            val logos = org.json.JSONObject(
                httpGet("https://www.steamgriddb.com/api/v2/logos/game/$id?types=static&mimes=image/png", key) ?: continue
            ).optJSONArray("data") ?: continue
            for (j in 0 until logos.length()) {
                logos.getJSONObject(j).optString("url").takeIf { it.startsWith("http") }?.let { out.add(it) }
                if (out.size >= limit) return out.toList()
            }
        }
        out.toList()
    } catch (_: Exception) {
        emptyList()
    }
}

/** A logo the user can pick: [source] says which repository it comes from. */
class LogoOption(val url: String, val source: String)

/** Every logo the available repositories offer for [rom]: libretro thumbnails, then SteamGridDB (with a key). */
suspend fun findLogoOptions(context: Context, rom: RomEntry): List<LogoOption> = withContext(Dispatchers.IO) {
    val console = RomConsoles.byId[rom.consoleId] ?: return@withContext emptyList()
    val out = ArrayList<LogoOption>()
    val index = loadIndex(context, console)
    val candidates = if (index != null) candidateOfficialNames(rom.fileName, index, 10) else listOf(rom.fileName)
    for (folder in listOf("Named_Logos", "Named_Titles")) {
        for (c in candidates) {
            val real = probeCover(console, c, folder) ?: continue
            val url = thumbUrl(console, real, folder)
            if (out.none { it.url == url }) out.add(LogoOption(url, if (folder == "Named_Logos") "libretro logo" else "libretro title"))
        }
    }
    val key = RomSettings.steamGridDbKey(context)
    if (key.isNotEmpty()) steamGridDbLogos(rom.displayName, key).forEach { out.add(LogoOption(it, "SteamGridDB")) }
    out
}

/** Artwork of a ROM: the box art, and the game's logo (transparent image) when the repository has one. */
class RomArt(val cover: String, val logo: String?)

/** Artwork for [roms] (path -> art); ROMs without a cover are left out. Does network and disk work. */
suspend fun resolveRomCovers(context: Context, roms: List<RomEntry>): Map<String, RomArt> =
    withContext(Dispatchers.IO) {
        val result = java.util.concurrent.ConcurrentHashMap<String, RomArt>()
        val dir = File(context.cacheDir, "rom_covers").apply { mkdirs() }
        for ((consoleId, group) in roms.groupBy { it.consoleId }) {
            val console = RomConsoles.byId[consoleId] ?: continue
            val index = loadIndex(context, console)
            // names found earlier (file name -> cover name, logo name or "-"), so the network is asked once per ROM
            val cache = File(dir, "art_${console.id}.txt")
            val known = HashMap<String, Pair<String, String>>()
            if (cache.isFile) cache.readLines().forEach { line ->
                val p = line.split('\t')
                if (p.size == 3) known[p[0]] = p[1] to p[2]
            }
            // logos found on SteamGridDB (file name -> url or "-"), used when the libretro repository has none
            val sgdbKey = RomSettings.steamGridDbKey(context)
            val sgdbCache = File(dir, "sgdb_${console.id}.txt")
            val sgdbKnown = HashMap<String, String>()
            if (sgdbCache.isFile) sgdbCache.readLines().forEach { line ->
                val p = line.split('\t')
                if (p.size == 2) sgdbKnown[p[0]] = p[1]
            }
            val sgdbCoverCache = File(dir, "sgdbc_${console.id}.txt")
            val sgdbCoverKnown = HashMap<String, String>()
            if (sgdbCoverCache.isFile) sgdbCoverCache.readLines().forEach { line ->
                val p = line.split('\t')
                if (p.size == 2) sgdbCoverKnown[p[0]] = p[1]
            }
            group.chunked(8).forEach { chunk ->
                chunk.map { rom ->
                    async {
                        val candidates = if (index != null) candidateOfficialNames(rom.fileName, index) else listOf(rom.fileName)
                        var entry = known[rom.fileName]
                        if (entry == null) {
                            val cover = candidates.firstNotNullOfOrNull { probeCover(console, it) }
                            if (cover != null) {
                                val logo = candidates.firstNotNullOfOrNull { probeCover(console, it, "Named_Logos") }
                                entry = cover to (logo ?: "-")
                                synchronized(cache) {
                                    try { cache.appendText("${rom.fileName}\t$cover\t${logo ?: "-"}\n") } catch (_: Exception) {}
                                }
                            }
                        }
                        if (entry == null && sgdbKey.isNotEmpty()) {
                            // no libretro cover: try SteamGridDB (needed for Switch, which libretro has no thumbnails for)
                            var c = sgdbCoverKnown[rom.fileName]
                            if (c == null) {
                                c = steamGridDbCover(rom.displayName, sgdbKey) ?: "-"
                                synchronized(sgdbCoverCache) {
                                    try { sgdbCoverCache.appendText("${rom.fileName}\t$c\n") } catch (_: Exception) {}
                                }
                            }
                            if (c != "-") {
                                val logo = RomSettings.logoOverride(context, rom.fileName)
                                    ?: sgdbKnown[rom.fileName]?.takeIf { it != "-" }
                                    ?: steamGridDbLogo(rom.displayName, sgdbKey)
                                result[rom.path] = RomArt(c, logo)
                            }
                        } else if (entry != null) {
                            var logoUrl = RomSettings.logoOverride(context, rom.fileName)
                                ?: entry.second.takeIf { it != "-" }?.let { thumbUrl(console, it, "Named_Logos") }
                            if (logoUrl == null && sgdbKey.isNotEmpty()) {
                                var found = sgdbKnown[rom.fileName]
                                if (found == null) {
                                    found = steamGridDbLogo(rom.displayName, sgdbKey) ?: "-"
                                    synchronized(sgdbCache) {
                                        try { sgdbCache.appendText("${rom.fileName}\t$found\n") } catch (_: Exception) {}
                                    }
                                }
                                logoUrl = found.takeIf { it != "-" }
                            }
                            result[rom.path] = RomArt(thumbUrl(console, entry.first), logoUrl)
                        }
                    }
                }.awaitAll()
            }
        }
        result.toMap()
    }
