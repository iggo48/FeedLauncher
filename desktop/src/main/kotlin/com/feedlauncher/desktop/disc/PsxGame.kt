package com.feedlauncher.desktop.disc

import com.feedlauncher.desktop.platform.AppDirs
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** A PlayStation 1 or 2 game disc: [serial] like "SCUS-94163", the region it was made for and (once looked up) its name and box art. */
data class PsxGame(val serial: String, val region: String, val title: String? = null, val coverUrl: String? = null, val accent: Int? = null,
    /** A picture of the printed side of the disc (a file path or an address); null when none is known. */
    val discUrl: String? = null,
    /** A PlayStation 2 disc (its SYSTEM.CNF has BOOT2 instead of BOOT). */
    val ps2: Boolean = false)

object PsxDetect {
    private val serialRe = Regex("([A-Z]{4})[_-](\\d{3})\\.?(\\d{2})")

    /** Region of a game from the first letters of its serial. */
    fun regionOf(serial: String): String = when (serial.take(4)) {
        "SLUS", "SCUS", "PAPX" -> "USA"
        "SLES", "SCES", "SCED", "SLED" -> "Europe"
        "SLPS", "SLPM", "SCPS", "SCPM", "SIPS", "PCPX", "PBPX", "ESPM" -> "Japan"
        else -> ""
    }

    /** The PlayStation 1 serial of the SYSTEM.CNF text, or null (also null for PlayStation 2 discs, which use BOOT2). */
    fun serialFrom(systemCnf: String): String? = bootSerial(systemCnf, "BOOT=")

    /** The PlayStation 2 serial of the SYSTEM.CNF text (the BOOT2 line), or null. */
    fun ps2SerialFrom(systemCnf: String): String? = bootSerial(systemCnf, "BOOT2=")

    private fun bootSerial(systemCnf: String, key: String): String? {
        val boot = systemCnf.lineSequence().map { it.trim() }.firstOrNull { it.uppercase().replace(" ", "").startsWith(key) } ?: return null
        val m = serialRe.find(boot.uppercase()) ?: return null
        return "${m.groupValues[1]}-${m.groupValues[2]}${m.groupValues[3]}"
    }

    /** Reads SYSTEM.CNF of the disc and returns the game when it is a PlayStation 1 disc. */
    fun detect(backend: DiscBackend, drive: String): PsxGame? {
        val bytes = try { backend.readRootFile(drive, "SYSTEM.CNF") } catch (e: Throwable) { DiscLog.log("psx: reading SYSTEM.CNF failed: $e"); null }
        if (bytes == null) { DiscLog.log("psx: no SYSTEM.CNF on the disc in $drive"); return null }
        val text = String(bytes, Charsets.ISO_8859_1)
        val serial = serialFrom(text)
        if (serial != null) {
            DiscLog.log("psx: game disc $serial")
            return PsxGame(serial, regionOf(serial))
        }
        val serial2 = ps2SerialFrom(text)
        if (serial2 != null) {
            DiscLog.log("ps2: game disc $serial2")
            return PsxGame(serial2, regionOf(serial2), ps2 = true)
        }
        DiscLog.log("psx: SYSTEM.CNF is not a PlayStation one: " + text.take(80).replace('\n', ' '))
        return null
    }
}

/** Names of PlayStation 1 games by serial (from the libretro / Redump database, cached on disk), and where their box art lives. */
object PsxDb {
    private const val DAT = "https://raw.githubusercontent.com/libretro/libretro-database/master/metadat/redump/Sony%20-%20PlayStation.dat"
    private const val DAT2 = "https://raw.githubusercontent.com/libretro/libretro-database/master/metadat/redump/Sony%20-%20PlayStation%202.dat"
    private const val UA = "FeedLauncher ( https://github.com/iggo48/FeedLauncher )"
    private fun cacheFile(ps2: Boolean) = File(AppDirs.cacheDir, if (ps2) "ps2-games.tsv" else "psx-games.tsv")
    private val indexes = HashMap<Boolean, Map<String, String>>()

    /** The "(USA)"-style full name of the game with [serial], or null when the database does not know it (or cannot be fetched). */
    @Synchronized
    fun nameFor(serial: String, ps2: Boolean = false): String? {
        val map = indexes[ps2] ?: load(ps2).also { indexes[ps2] = it }
        return map[serial]
    }

    private fun load(ps2: Boolean): Map<String, String> {
        val f = cacheFile(ps2)
        val stale = !f.isFile || System.currentTimeMillis() - f.lastModified() > 90L * 24 * 3600 * 1000
        if (stale) try { download(f, if (ps2) DAT2 else DAT) } catch (e: Exception) { DiscLog.log("psx: cannot download the game database: $e") }
        return try {
            if (!f.isFile) emptyMap() else f.readLines().mapNotNull { l -> l.split('\t').takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
        } catch (e: Exception) { DiscLog.log("psx: cannot read the game database: $e"); emptyMap() }
    }

    private fun download(target: File, address: String) {
        val c = URL(address).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 60000
        c.setRequestProperty("User-Agent", UA)
        if (c.responseCode != 200) throw java.io.IOException("HTTP ${c.responseCode}")
        val out = LinkedHashMap<String, String>()
        var name: String? = null
        c.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (line in lines) {
                // game-level fields have one tab of indent; the rom line carries its own copies
                if (line.startsWith("\tname \"")) name = line.removePrefix("\tname \"").removeSuffix("\"")
                else if (line.startsWith("\tserial \"")) {
                    val n = name ?: continue
                    for (s in line.removePrefix("\tserial \"").removeSuffix("\"").split(',')) {
                        val t = s.trim()
                        // "SCUS-94163-0" is the same disc as "SCUS-94163"
                        val base = if (Regex("^[A-Z]{4}-\\d{5}-\\d+$").matches(t)) t.substringBeforeLast('-') else t
                        if (base.isNotEmpty()) out.putIfAbsent(base, n)
                    }
                }
            }
        }
        if (out.size < 1000) throw java.io.IOException("the database looks empty (${out.size})")
        val tmp = File(target.path + ".part")
        tmp.writeText(out.entries.joinToString("\n") { it.key + "\t" + it.value })
        if (!tmp.renameTo(target)) { target.delete(); tmp.renameTo(target) }
        DiscLog.log("psx: game database saved (${out.size} serials)")
    }

    /** The libretro thumbnail file name of a game name: these characters are replaced by an underscore. */
    private fun thumbName(name: String) = name.replace(Regex("[&*/:`<>?\\\\|]"), "_")

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    /** The first box art (or title screen / screenshot, when there is no box) that exists for [name], or null. */
    fun coverFor(name: String, ps2: Boolean = false): String? {
        val file = enc(thumbName(name)) + ".png"
        val system = if (ps2) "Sony_-_PlayStation_2" else "Sony_-_PlayStation"
        for (kind in listOf("Named_Boxarts", "Named_Titles", "Named_Snaps")) {
            val urls = listOf(
                "https://raw.githubusercontent.com/libretro-thumbnails/$system/master/$kind/$file",
                "https://thumbnails.libretro.com/${system.replace("_", "%20")}/$kind/$file"
            )
            for (u in urls) if (exists(u)) return u
        }
        DiscLog.log("psx: no picture for \"$name\"")
        return null
    }

    /** Box art of a PlayStation 2 game by serial (xlenore/ps2-covers): the flat cover, else the 3D one; null when it has neither. */
    private fun ps2CoverBySerial(serial: String): String? {
        val base = "https://raw.githubusercontent.com/xlenore/ps2-covers/main/covers"
        for (u in listOf("$base/default/$serial.jpg", "$base/3d/$serial.png")) if (exists(u)) return u
        DiscLog.log("ps2: no picture for $serial")
        return null
    }

    private fun exists(url: String): Boolean = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "HEAD"; c.connectTimeout = 8000; c.readTimeout = 8000
        c.setRequestProperty("User-Agent", UA)
        c.responseCode == 200
    } catch (_: Exception) { false }

    /** Name and picture of the game, as far as they can be found. */
    fun resolve(game: PsxGame): PsxGame {
        val name = nameFor(game.serial, game.ps2)
        if (name == null && !game.ps2) { DiscLog.log("psx: ${game.serial} is not in the game database"); return game }
        if (name == null) DiscLog.log("ps2: ${game.serial} is not in the game database")
        // the file name carries the region and disc number ("Final Fantasy VII (USA) (Disc 1)"): shown as it is, the box art uses it
        var url = name?.let { coverFor(it, game.ps2) }
        // PlayStation 2 box art is also kept by serial in a community collection (it also knows games the name database does not)
        if (url == null && game.ps2) url = ps2CoverBySerial(game.serial)
        val local = url?.let { cached(it, game.serial, "") }
        // the collection of printed discs covers PlayStation 1 only: a PlayStation 2 disc is drawn instead
        // a print the user chose for this serial always wins
        // PlayStation 1: the "PSX1G1B1C1D" collection of printed discs (by game name); PlayStation 2: a collection of disc fronts by serial
        val disc = customPrint(game.serial) ?: if (game.ps2) ps2DiscBySerial(game.serial)?.let { cached(it, game.serial, "-disc") }
            else if (name == null) null else discFor(name)?.let { cached(it, game.serial, "-disc") }
        return game.copy(title = name, coverUrl = local ?: url, accent = local?.let { accentOf(File(it)) }, discUrl = disc)
    }

    private fun printDir() = File(AppDirs.dataDir, "disc-prints").also { it.mkdirs() }

    /** The disc print chosen by the user for [serial] (kept in the data folder, so it stays), or null. */
    fun customPrint(serial: String): String? =
        printDir().listFiles { f -> f.isFile && f.nameWithoutExtension == serial && f.length() > 0 }?.firstOrNull()?.absolutePath

    /** Keeps [source] as the disc print of [serial]; returns its new path, or null when it is not a readable picture. */
    fun setCustomPrint(serial: String, source: File): String? {
        try {
            if (javax.imageio.ImageIO.read(source) == null) return null
            clearCustomPrint(serial)
            val target = File(printDir(), serial + "." + (source.extension.lowercase().ifBlank { "png" }))
            source.copyTo(target, overwrite = true)
            DiscLog.log("disc print of $serial set by the user: $source")
            return target.absolutePath
        } catch (e: Exception) { DiscLog.log("cannot use the disc print $source: $e"); return null }
    }

    fun clearCustomPrint(serial: String) {
        printDir().listFiles { f -> f.nameWithoutExtension == serial }?.forEach { it.delete() }
    }

    /**
     * The disc front of a PlayStation 2 game by serial (dancingdeadboysclub/PS1-PS2-DISC-ART, ScreenScraper / ABeezy scans, 256 px;
     * files are named like SLES_500.09.png for SLES-50009); null when the collection has none.
     */
    private fun ps2DiscBySerial(serial: String): String? {
        val m = Regex("^([A-Z]{4})[-_]?(\\d{3})\\.?(\\d{2})$").find(serial.uppercase()) ?: return null
        val url = "https://raw.githubusercontent.com/dancingdeadboysclub/PS1-PS2-DISC-ART/main/PS2/${m.groupValues[1]}_${m.groupValues[2]}.${m.groupValues[3]}.png"
        if (exists(url)) return url
        DiscLog.log("ps2: no disc print for $serial")
        return null
    }

    /** The scan of the printed disc: the "PSX1G1B1C1D" collection has one for nearly every game, named like the Redump entry. */
    private val REGIONS = listOf("USA", "Europe", "Japan", "Australia", "Germany", "France", "Spain", "Italy")

    fun discFor(name: String): String? {
        val base = "https://raw.githubusercontent.com/UnluckyForSome/PSX1G1B1C1D/main/library/disc/"
        // the exact entry first, then without the revision tags, then the same game and disc as sold in other regions
        val tags = Regex("\\(([^)]*)\\)").findAll(name).map { it.groupValues[1] }.toList()
        val title = name.substringBefore("(").trim()
        val disc = tags.firstOrNull { it.startsWith("Disc ") }
        val own = tags.firstOrNull { it in REGIONS || it.startsWith("Europe") }
        val names = linkedSetOf(name, name.replace(Regex("\\s*\\((Rev \\w+|Greatest Hits|Platinum|Long Box|Demo)\\)"), "").trim())
        for (r in listOfNotNull(own) + REGIONS) names += title + " (" + r + ")" + (disc?.let { " ($it)" } ?: "")
        for ((i, n) in names.withIndex()) {
            val url = base + enc(n) + ".png"
            if (exists(url)) {
                if (i >= 2) DiscLog.log("psx: no print of \"$name\" in the collection, using \"$n\"")
                return url
            }
        }
        DiscLog.log("psx: no disc print for \"$name\"")
        return null
    }

    /** The most colourful tone of the picture (ARGB), for the accent on the printed disc; null when the picture cannot be read. */
    private fun accentOf(file: File): Int? = try {
        val img = javax.imageio.ImageIO.read(file) ?: return null
        var sr = 0.0; var sg = 0.0; var sb = 0.0; var sw = 0.0
        val n = 32
        for (yy in 0 until n) for (xx in 0 until n) {
            val rgb = img.getRGB(xx * img.width / n, yy * img.height / n)
            val r = (rgb shr 16 and 0xFF) / 255.0; val g = (rgb shr 8 and 0xFF) / 255.0; val b = (rgb and 0xFF) / 255.0
            val mx = maxOf(r, g, b); val mn = minOf(r, g, b)
            val sat = if (mx == 0.0) 0.0 else (mx - mn) / mx
            val w = sat * sat * mx           // vivid and not too dark
            sr += r * w; sg += g * w; sb += b * w; sw += w
        }
        if (sw < 1e-6) null else {
            // keep it bright enough to show on a black disc
            var r = sr / sw; var g = sg / sw; var b = sb / sw
            val mx = maxOf(r, g, b, 0.01)
            val lift = if (mx < 0.75) 0.75 / mx else 1.0
            r = minOf(1.0, r * lift); g = minOf(1.0, g * lift); b = minOf(1.0, b * lift)
            (0xFF shl 24) or ((r * 255).toInt() shl 16) or ((g * 255).toInt() shl 8) or (b * 255).toInt()
        }
    } catch (_: Exception) { null }

    /** The picture is kept on disk (one file per game), so the next time the disc is put in it shows up at once, offline too. */
    private fun cached(url: String, serial: String, suffix: String): String? {
        val file = File(File(AppDirs.cacheDir, "psx-covers").also { it.mkdirs() }, "$serial$suffix.png")
        if (file.isFile && file.length() > 0) return file.absolutePath
        return try {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 10000; c.readTimeout = 30000
            c.setRequestProperty("User-Agent", UA)
            if (c.responseCode != 200) return null
            val bytes = c.inputStream.use { it.readBytes() }
            if (bytes.size < 100) return null
            file.writeBytes(bytes)
            file.absolutePath
        } catch (e: Exception) { DiscLog.log("psx: cannot download the picture: $e"); null }
    }
}
