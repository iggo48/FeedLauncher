package com.feedlauncher.desktop.disc

import com.feedlauncher.desktop.platform.AppDirs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Album data the user picked or typed for a disc, kept per disc signature (the MusicBrainz disc id, which is computed from the
 * table of contents, so the same CD is recognised in any drive). A saved entry always wins over the online lookup.
 */
object DiscMetaStore {
    private val file: File get() = File(AppDirs.dataDir, "disc-meta.json")

    private fun readAll(): JSONObject = try {
        if (file.exists()) JSONObject(file.readText()) else JSONObject()
    } catch (_: Exception) {
        JSONObject()
    }

    @Synchronized
    fun get(toc: Toc): DiscMeta? {
        val o = readAll().optJSONObject(DiscLookup.discId(toc)) ?: return null
        val tracks = o.optJSONArray("tracks")
        return DiscMeta(
            title = o.optString("title"),
            artist = o.optString("artist"),
            trackTitles = tracks?.let { t -> (0 until t.length()).map { t.optString(it) } }.orEmpty(),
            coverUrl = o.optString("cover").takeIf { it.isNotBlank() },
            printUrl = o.optString("print").takeIf { it.isNotBlank() }
        )
    }

    @Synchronized
    fun put(toc: Toc, meta: DiscMeta) {
        val all = readAll()
        all.put(DiscLookup.discId(toc), JSONObject().apply {
            put("title", meta.title)
            put("artist", meta.artist)
            put("tracks", JSONArray(meta.trackTitles))
            put("cover", meta.coverUrl.orEmpty())
            put("print", meta.printUrl.orEmpty())
        })
        write(all)
    }

    @Synchronized
    fun remove(toc: Toc) {
        val all = readAll()
        if (all.remove(DiscLookup.discId(toc)) != null) write(all)
    }

    private fun write(all: JSONObject) {
        try {
            val tmp = File(file.parentFile, "disc-meta.json.tmp")
            tmp.writeText(all.toString(1))
            java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        } catch (e: Exception) {
            DiscLog.log("could not save disc-meta.json: $e")
        }
    }
}
