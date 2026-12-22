package com.feedlauncher.desktop.disc

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine
import kotlin.concurrent.thread

/**
 * Plays the ripped albums of the shelf. A track is decoded into memory (fast: a few hundred milliseconds), then played through
 * javax.sound; seeking is a jump inside that buffer. Like [DiscController] it is a singleton, so the music goes on while the
 * user looks at other tabs.
 */
object ShelfController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** True while the shelf (the album picker) is shown instead of the player. */
    var showShelf by mutableStateOf(false)
    var current by mutableStateOf<ShelfAlbum?>(null); private set
    var trackIndex by mutableIntStateOf(0); private set
    var playing by mutableStateOf(false); private set
    var loading by mutableStateOf(false); private set
    var positionMs by mutableLongStateOf(0L); private set
    var problem by mutableStateOf<String?>(null); private set

    val track: ShelfTrack? get() = current?.tracks?.getOrNull(trackIndex)
    val lengthMs: Long get() = track?.durationMs ?: 0L

    // playback state; one generation per started playback, so an older thread notices that it was replaced
    @Volatile private var generation = 0
    @Volatile private var pcm: FlacDecode.Pcm? = null
    @Volatile private var line: SourceDataLine? = null
    @Volatile private var paused = false
    @Volatile private var baseMs = 0L
    @Volatile private var ended = false
    private var ticker: Job? = null

    /** Takes [album] off the shelf and puts it into the player as a virtual disc, then starts it (or only loads it when [autoplay] is false). */
    fun open(album: ShelfAlbum, autoplay: Boolean = true) {
        DiscController.stopPlayback()
        current = album
        showShelf = false
        playTrack(0, autoplay = autoplay)
        ensureTicker()
    }

    /** Ejects the virtual disc: the music stops and the player shows the drive again. */
    fun close() {
        stopSound()
        current = null
        playing = false; loading = false; positionMs = 0
    }

    fun playTrack(index: Int, offsetMs: Long = 0, autoplay: Boolean = true) {
        val album = current ?: return
        val tr = album.tracks.getOrNull(index) ?: return
        DiscController.stopPlayback()
        stopSound()
        trackIndex = index
        positionMs = offsetMs
        problem = null
        loading = true
        val gen = ++generation
        scope.launch {
            val decoded = FlacDecode.decode(tr.file)
            if (gen != generation) return@launch
            loading = false
            if (decoded == null || decoded.data.isEmpty()) { problem = tr.file.name; playing = false; return@launch }
            pcm = decoded
            paused = !autoplay
            playing = autoplay
            startSound(gen, decoded, offsetMs)
        }
    }

    private fun startSound(gen: Int, p: FlacDecode.Pcm, offsetMs: Long) {
        baseMs = offsetMs
        ended = false
        thread(name = "shelf-player", isDaemon = true) {
            val format = AudioFormat(p.sampleRate.toFloat(), p.bits, p.channels, true, false)
            val frameSize = p.channels * p.bits / 8
            var out: SourceDataLine? = null
            try {
                out = AudioSystem.getSourceDataLine(format)
                out.open(format, p.sampleRate * frameSize / 2)
                line = out
                out.start()
                var pos = ((offsetMs * p.sampleRate / 1000).toInt() * frameSize).coerceIn(0, p.data.size)
                val chunk = 8192 - 8192 % frameSize
                while (gen == generation && pos < p.data.size) {
                    if (paused) { out.stop(); while (paused && gen == generation) Thread.sleep(40); if (gen != generation) break; out.start() }
                    val n = minOf(chunk, p.data.size - pos)
                    out.write(p.data, pos, n)
                    pos += n
                }
                if (gen == generation) { out.drain(); ended = true }
            } catch (e: Throwable) {
                DiscLog.log("shelf playback failed: $e")
                if (gen == generation) { problem = e.message ?: e.toString(); playing = false }
            } finally {
                try { out?.stop(); out?.close() } catch (_: Throwable) {}
                if (line === out) line = null
            }
        }
    }

    /** A real disc starts playing: the virtual disc is ejected, so the player shows the real one. */
    fun stopForDisc() {
        if (current == null) return
        close()
    }

    private fun stopSound() {
        generation++
        paused = false
        pcm = null
    }

    fun togglePlay() {
        if (current == null || loading) return
        if (line == null && !ended) { playTrack(trackIndex, positionMs); return }
        if (ended) { playTrack(trackIndex); return }
        paused = !paused
        playing = !paused
    }

    fun next() {
        val album = current ?: return
        if (trackIndex + 1 < album.tracks.size) playTrack(trackIndex + 1)
        else { stopSound(); playing = false; trackIndex = 0; positionMs = 0 }
    }

    fun previous() {
        if (positionMs > 3000 || trackIndex == 0) playTrack(trackIndex) else playTrack(trackIndex - 1)
    }

    fun seekTo(ms: Long) {
        if (current == null || loading) return
        playTrack(trackIndex, ms.coerceIn(0, lengthMs), autoplay = playing)
    }

    private fun ensureTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                val l = line
                val p = pcm
                if (l != null && p != null && !loading) positionMs = (baseMs + l.longFramePosition * 1000L / p.sampleRate).coerceAtMost(lengthMs)
                if (ended) { ended = false; next() }
                if (current == null) break
                delay(250)
            }
        }
    }
}
