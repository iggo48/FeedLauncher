package com.feedlauncher.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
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

private fun download(url: String, maxBytes: Int = Int.MAX_VALUE): String? = try {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 15000
    conn.readTimeout = 30000
    if (conn.responseCode != 200) null
    else if (maxBytes == Int.MAX_VALUE) conn.inputStream.bufferedReader().use { it.readText() }
    else conn.inputStream.use { input ->
        // only the start is needed (a link file is tiny; a real image is binary and gets discarded)
        val buf = ByteArray(maxBytes)
        var n = 0
        while (n < maxBytes) {
            val r = input.read(buf, n, maxBytes - n)
            if (r < 0) break
            n += r
        }
        if (n >= maxBytes) "" else String(buf, 0, n, Charsets.UTF_8)
    }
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
    val text = download("$DB_BASE/no-intro/$system.dat") ?: download("$DB_BASE/redump/$system.dat")
    val names = text?.lineSequence()
        ?.mapNotNull { Regex("^\\tname \"(.*)\"\\s*$").find(it)?.groupValues?.get(1) }
        ?.distinct()?.toList().orEmpty()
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

/** Best official name for a ROM's file name, or null. */
internal fun matchOfficialName(fileName: String, index: List<String>): String? {
    if (fileName in index) return fileName
    val target = normalizeTitle(fileName)
    if (target.isEmpty()) return null
    val byNorm = index.groupBy { normalizeTitle(it) }
    val exact = byNorm[target]
    val candidates = exact ?: byNorm.entries
        .filter { (k, _) -> k.startsWith(target) && target.length >= 6 }
        .flatMap { it.value }
    return candidates.minWithOrNull(compareBy({ releaseScore(it) }, { it.length }))
}

/**
 * The thumbnail repository stores some covers (e.g. every disc of a multi-disc game) as tiny link files whose text is the
 * name of the real image. Returns the real file name for such a cover, or the name itself.
 */
private fun followLink(context: Context, console: RomConsole, officialName: String): String {
    if ("(Disc " !in officialName) return officialName
    val dir = File(context.cacheDir, "rom_covers").apply { mkdirs() }
    val cache = File(dir, "links_${console.id}.txt")
    val known = if (cache.isFile) cache.readLines().mapNotNull {
        it.split('\t', limit = 2).takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] }
    }.toMap() else emptyMap()
    known[officialName]?.let { return it }
    val body = download(thumbUrl(console, officialName), maxBytes = 300) ?: return officialName
    // a real PNG starts with a signature byte; link files are short plain text ending in ".png"
    val target = if (body.length < 300 && body.trim().endsWith(".png")) body.trim().removeSuffix(".png") else officialName
    try { cache.appendText("$officialName\t$target\n") } catch (_: Exception) {}
    return target
}

private fun thumbUrl(console: RomConsole, officialName: String): String {
    val repo = console.thumbSystem.replace(' ', '_')
    val safe = officialName.replace(Regex("[&*/:`<>?\\\\|]"), "_")
    return "$THUMB_BASE/${enc(repo)}/master/Named_Boxarts/${enc(safe)}.png"
}

/** Cover image URLs for [roms] (path -> url); ROMs without a match are left out. Does network and disk work. */
suspend fun resolveRomCovers(context: Context, roms: List<RomEntry>): Map<String, String> =
    withContext(Dispatchers.IO) {
        val result = HashMap<String, String>()
        for ((consoleId, group) in roms.groupBy { it.consoleId }) {
            val console = RomConsoles.byId[consoleId] ?: continue
            val index = loadIndex(context, console)
            for (rom in group) {
                val official = if (index != null) matchOfficialName(rom.fileName, index) else rom.fileName
                if (official != null) result[rom.path] = thumbUrl(console, followLink(context, console, official))
            }
        }
        result
    }
