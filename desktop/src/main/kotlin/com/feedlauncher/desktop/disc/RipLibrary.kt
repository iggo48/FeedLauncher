package com.feedlauncher.desktop.disc

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.feedlauncher.desktop.platform.AppDirs
import com.feedlauncher.desktop.platform.Os
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class ShelfTrack(val number: Int, val title: String, val file: File, val durationMs: Long)

/** An album ripped to FLAC: a folder with one file per track, a cover and an album.json that describes it. */
class ShelfAlbum(
    val dir: File,
    val title: String,
    val artist: String,
    val discId: String,
    val tracks: List<ShelfTrack>,
    val cover: File?,
    /** Sectors the drive could not read while ripping (they are silence in the files); 0 for a clean rip. */
    val unreadable: Int
) {
    val totalMs: Long get() = tracks.sumOf { it.durationMs }
}

/** The ripped albums ("the shelf"): where they are kept and which ones exist. */
object RipLibrary {
    private val settingFile get() = File(AppDirs.dataDir, "disc-library.txt")

    var albums by mutableStateOf<List<ShelfAlbum>>(emptyList()); private set

    /** The folder the albums are ripped to: ~/Music/FeedLauncher unless the user chose another one. */
    var root: File = defaultRoot(); private set

    private fun defaultRoot(): File {
        val saved = try { settingFile.takeIf { it.exists() }?.readText()?.trim() } catch (_: Exception) { null }
        return File(saved?.takeIf { it.isNotEmpty() } ?: (Os.home + File.separator + "Music" + File.separator + "FeedLauncher"))
    }

    fun setRoot(dir: File) {
        root = dir
        try { settingFile.writeText(dir.absolutePath) } catch (_: Exception) {}
        scan()
    }

    /** Reads the shelf from disk (cheap: only the album.json files are opened). */
    fun scan() {
        val found = ArrayList<ShelfAlbum>()
        fun walk(dir: File, depth: Int) {
            val json = File(dir, "album.json")
            if (json.isFile) { readAlbum(dir, json)?.let { found += it }; return }
            if (depth >= 3) return
            dir.listFiles { f -> f.isDirectory }?.forEach { walk(it, depth + 1) }
        }
        if (root.isDirectory) walk(root, 0)
        albums = found.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
        fillMissingCovers()
    }

    private val coverTried = HashSet<String>()

    /** Albums ripped without a cover (none was found then, or it could not be downloaded) get one looked up in the background, once per session. */
    private fun fillMissingCovers() {
        val todo = albums.filter { it.cover == null && it.artist.isNotBlank() && coverTried.add(it.dir.absolutePath) }
        if (todo.isEmpty()) return
        Thread {
            var changed = false
            for (a in todo) {
                try {
                    val (bytes, mime) = RipController.loadCover(null, a.artist, a.title) ?: continue
                    val name = if (mime == "image/png") "cover.png" else "cover.jpg"
                    File(a.dir, name).writeBytes(bytes)
                    val json = File(a.dir, "album.json")
                    val o = JSONObject(json.readText()); o.put("cover", name); json.writeText(o.toString(1))
                    DiscLog.log("shelf: added the missing cover to ${a.dir.name}")
                    changed = true
                } catch (e: Exception) { DiscLog.log("shelf: no cover for ${a.dir.name}: $e") }
            }
            if (changed) scan()
        }.also { it.isDaemon = true; it.name = "shelf-covers" }.start()
    }

    private fun readAlbum(dir: File, json: File): ShelfAlbum? = try {
        val o = JSONObject(json.readText())
        val arr = o.getJSONArray("tracks")
        val tracks = (0 until arr.length()).map { i ->
            val t = arr.getJSONObject(i)
            ShelfTrack(t.getInt("number"), t.optString("title"), File(dir, t.getString("file")), t.optLong("ms"))
        }.filter { it.file.isFile }
        if (tracks.isEmpty()) null
        else ShelfAlbum(
            dir, o.optString("title", dir.name), o.optString("artist"), o.optString("discId"), tracks,
            o.optString("cover").takeIf { it.isNotBlank() }?.let { File(dir, it) }?.takeIf { it.isFile },
            o.optInt("unreadable")
        )
    } catch (e: Exception) {
        DiscLog.log("bad album.json in ${dir.name}: $e")
        null
    }

    fun writeAlbum(dir: File, title: String, artist: String, discId: String, tracks: List<ShelfTrack>, cover: String?, unreadable: Int, crcs: List<Long>) {
        val o = JSONObject()
        o.put("title", title); o.put("artist", artist); o.put("discId", discId)
        o.put("cover", cover.orEmpty()); o.put("unreadable", unreadable)
        o.put("rippedAt", System.currentTimeMillis())
        o.put("ripper", "FeedLauncher")
        o.put("tracks", JSONArray().also { arr ->
            tracks.forEachIndexed { i, t ->
                arr.put(JSONObject().put("number", t.number).put("title", t.title).put("file", t.file.name).put("ms", t.durationMs).put("crc32", crcs.getOrNull(i) ?: 0L))
            }
        })
        File(dir, "album.json").writeText(o.toString(1))
    }

    fun delete(album: ShelfAlbum) {
        try {
            album.dir.deleteRecursively()
            // Drop the artist folder too once nothing is left in it (never the library root itself).
            val parent = album.dir.parentFile
            if (parent != null && parent != root && parent.isDirectory && parent.list().isNullOrEmpty()) parent.delete()
        } catch (_: Exception) {}
        scan()
    }

    /** A name that is safe as a file or folder name on Windows and Linux. */
    fun safeName(s: String, fallback: String): String {
        val cleaned = s.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim().trim('.').take(80).trim()
        return cleaned.ifEmpty { fallback }
    }
}
