package com.feedlauncher.desktop.disc

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.CRC32
import kotlin.math.min

/** Rips the audio CD in the drive to FLAC files on the shelf, one file per track, bit for bit. */
object RipController {
    enum class Phase { IDLE, RIPPING, DONE, ERROR }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    var phase by mutableStateOf(Phase.IDLE); private set
    var track by mutableIntStateOf(0); private set
    var trackCount by mutableIntStateOf(0); private set
    var fraction by mutableFloatStateOf(0f); private set
    /** Tracks / unreadable sectors of the finished rip, or the reason it failed. */
    var resultTracks by mutableIntStateOf(0); private set
    var resultUnreadable by mutableIntStateOf(0); private set
    var error by mutableStateOf<String?>(null); private set
    var unsupported by mutableStateOf(false); private set

    @Volatile private var cancelled = false

    private const val SECTOR = 2352
    private const val CHUNK = 16

    fun cancel() { cancelled = true }
    fun dismiss() { if (phase != Phase.RIPPING) { phase = Phase.IDLE; error = null } }

    fun start(backend: DiscBackend, drive: String, toc: Toc, meta: DiscMeta?) {
        if (phase == Phase.RIPPING) return
        cancelled = false; error = null; unsupported = false
        phase = Phase.RIPPING
        track = 0; trackCount = toc.audioTracks.size; fraction = 0f
        scope.launch {
            try {
                rip(backend, drive, toc, meta)
            } catch (e: Throwable) {
                DiscLog.log("rip failed: $e")
                error = e.message ?: e.toString()
                phase = Phase.ERROR
            }
        }
    }

    private fun rip(backend: DiscBackend, drive: String, toc: Toc, meta: DiscMeta?) {
        val discId = DiscLookup.discId(toc)
        val audio = toc.audioTracks
        val title = meta?.title?.takeIf { it.isNotBlank() } ?: "Audio CD"
        val artist = meta?.artist?.takeIf { it.isNotBlank() } ?: "Unknown artist"
        val reader = backend.openReader(drive)
        if (reader == null) { unsupported = true; error = "this drive cannot be read for ripping"; phase = Phase.ERROR; return }

        // folder: <shelf>/<artist>/<album>; another disc with the same names gets the disc id in the name
        val artistDir = File(RipLibrary.root, RipLibrary.safeName(artist, "Unknown artist"))
        var dir = File(artistDir, RipLibrary.safeName(title, "Audio CD"))
        val existing = File(dir, "album.json")
        if (existing.isFile && !existing.readText().contains("\"discId\": \"$discId\"")) dir = File(artistDir, dir.name + " [" + discId.take(6) + "]")
        dir.mkdirs()
        if (!dir.isDirectory) throw java.io.IOException("cannot create ${dir.absolutePath}")

        val (cover, mime) = loadCover(meta?.coverUrl, meta?.artist, meta?.title) ?: Pair(null, null)
        var coverName: String? = null
        if (cover != null) { coverName = if (mime == "image/png") "cover.png" else "cover.jpg"; File(dir, coverName).writeBytes(cover) }

        val shelfTracks = ArrayList<ShelfTrack>()
        val crcs = ArrayList<Long>()
        val writers = ArrayList<FlacWriter>()
        var unreadable = 0
        try {
            for ((i, tr) in audio.withIndex()) {
                track = i + 1; fraction = 0f
                val name = meta?.trackTitles?.getOrNull(i)?.takeIf { it.isNotBlank() } ?: "Track %02d".format(tr.number)
                val file = File(dir, "%02d - %s.flac".format(tr.number, RipLibrary.safeName(name, "Track")))
                val tags = buildList {
                    add("TITLE" to name); add("ARTIST" to artist); add("ALBUMARTIST" to artist); add("ALBUM" to title)
                    add("TRACKNUMBER" to tr.number.toString()); add("TRACKTOTAL" to audio.size.toString())
                    add("MUSICBRAINZ_DISCID" to discId); add("COMMENT" to "Ripped with FeedLauncher")
                }
                val writer = FlacWriter(file, tags, cover, mime)
                writers += writer
                val first = tr.startFrame - 150
                val total = toc.lengthFrames(tr)
                var done = 0
                val crc = CRC32()
                while (done < total) {
                    if (cancelled) throw CancellationException()
                    val n = min(CHUNK, total - done)
                    val bad = IntArray(1)
                    val data = readChunk(reader, first + done, n, bad)
                    unreadable += bad[0]
                    writer.write(data)
                    crc.update(data)
                    done += n
                    fraction = done.toFloat() / total
                }
                writer.finish()
                writers.remove(writer)
                shelfTracks += ShelfTrack(tr.number, name, file, writer.samples * 1000 / 44100)
                crcs += crc.value
            }
            RipLibrary.writeAlbum(dir, title, artist, discId, shelfTracks, coverName, unreadable, crcs)
            resultTracks = shelfTracks.size; resultUnreadable = unreadable
            DiscLog.log("ripped ${shelfTracks.size} tracks to ${dir.absolutePath}, $unreadable unreadable sectors")
            RipLibrary.scan()
            phase = Phase.DONE
        } catch (_: CancellationException) {
            DiscLog.log("rip cancelled")
            writers.forEach { it.abort() }
            // a cancelled rip leaves nothing behind: the files of the tracks that were finished go too
            if (!File(dir, "album.json").exists()) dir.deleteRecursively()
            phase = Phase.IDLE
        } catch (e: Throwable) {
            writers.forEach { it.abort() }
            throw e
        } finally {
            try { reader.close() } catch (_: Throwable) {}
        }
    }

    private class CancellationException : RuntimeException()

    /** Reads [n] sectors; retries, then reads sector by sector; what cannot be read becomes silence and is counted in [bad]. */
    private fun readChunk(reader: SectorReader, lba: Int, n: Int, bad: IntArray): ByteArray {
        repeat(3) { attempt ->
            reader.read(lba, n)?.let { return it }
            Thread.sleep(60L * (attempt + 1))
        }
        val out = ByteArray(n * SECTOR)
        for (s in 0 until n) {
            var d: ByteArray? = null
            repeat(3) { if (d == null) d = reader.read(lba + s, 1) }
            if (d != null) System.arraycopy(d!!, 0, out, s * SECTOR, SECTOR) else { bad[0]++; DiscLog.log("unreadable sector ${lba + s}") }
        }
        return out
    }

    /** The cover picture as bytes (a web address or a file), with its mime type; null when there is none or it is no JPEG / PNG. */
    internal fun loadCover(url: String?, artist: String?, album: String?): Pair<ByteArray, String>? {
        val candidates = ArrayList<String>()
        if (!url.isNullOrBlank()) candidates += url
        // nothing usable from the lookup: ask iTunes for the album art as a last resort
        val tried = HashSet<String>()
        var i = 0
        while (true) {
            if (i >= candidates.size) {
                if (!tried.add("itunes") || artist.isNullOrBlank() || album.isNullOrBlank()) return null
                val extra = try { DiscLookup.coverFor(artist, album) } catch (_: Throwable) { null }
                if (extra.isNullOrBlank() || extra in candidates) return null
                DiscLog.log("cover: trying the iTunes cover instead")
                candidates += extra
            }
            val c = candidates[i++]
            val bytes = fetchCover(c)
            val sniffed = bytes?.let { sniffImage(it) }
            if (sniffed != null) return sniffed
            if (bytes != null) DiscLog.log("cover: ${c.take(110)} is not a JPEG or PNG (${bytes.size} bytes)")
        }
    }

    private fun sniffImage(bytes: ByteArray): Pair<ByteArray, String>? = when {
        bytes.size > 4 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> Pair(bytes, "image/jpeg")
        bytes.size > 8 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() -> Pair(bytes, "image/png")
        else -> null
    }

    /** Downloads [url] or reads the file; follows redirects by hand, because HttpURLConnection will not go from http to https. */
    private fun fetchCover(url: String): ByteArray? {
        if (!(url.startsWith("http://") || url.startsWith("https://"))) {
            val f = File(url)
            if (!f.isFile) DiscLog.log("cover: file $url not found")
            return f.takeIf { it.isFile }?.readBytes()
        }
        var cur = url
        try {
            repeat(8) {
                val c = URL(cur).openConnection() as HttpURLConnection
                c.connectTimeout = 10000; c.readTimeout = 20000
                c.instanceFollowRedirects = false
                c.setRequestProperty("User-Agent", "FeedLauncher/1.0 ( https://github.com/iggo48/FeedLauncher )")
                val code = c.responseCode
                if (code == 200) return c.inputStream.use { it.readBytes() }
                if (code in 300..399) {
                    val loc = c.getHeaderField("Location")
                    if (loc.isNullOrBlank()) { DiscLog.log("cover: HTTP $code without a Location from ${cur.take(110)}"); return null }
                    cur = URL(URL(cur), loc).toString()
                } else { DiscLog.log("cover: ${cur.take(110)} -> HTTP $code"); return null }
            }
            DiscLog.log("cover: too many redirects from ${url.take(110)}")
        } catch (e: Exception) { DiscLog.log("cover: ${cur.take(110)} failed: $e") }
        return null
    }
}
