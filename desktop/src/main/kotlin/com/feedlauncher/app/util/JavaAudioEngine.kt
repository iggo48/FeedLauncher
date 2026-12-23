package com.feedlauncher.app.util

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine

/**
 * Built-in podcast audio playback (MP3 through JLayer / javax.sound), used when `mpv` is not installed so podcasts work
 * out of the box. The episode is downloaded to the cache first, then decoded and played; seeking re-opens the file and
 * skips ahead. The speed setting changes the sample rate (so pitch changes with it).
 */
internal class JavaAudioEngine(
    private val url: String,
    private val cacheDir: File,
    private val startMs: Long,
    @Volatile var speed: Float,
    private val callbacks: Callbacks,
    private val openLine: (AudioFormat) -> SourceDataLine = { f -> AudioSystem.getSourceDataLine(f).also { it.open(f) } }
) {
    interface Callbacks {
        fun onLoaded(durationMs: Long)
        fun onPosition(positionMs: Long)
        fun onPaused(paused: Boolean)
        fun onBuffering(buffering: Boolean)
        fun onEnded()
        fun onError(message: String)
    }

    @Volatile private var stopped = false
    @Volatile var paused = false
        private set
    @Volatile private var seekToMs = -1L
    @Volatile private var line: SourceDataLine? = null
    private val file = File(cacheDir, "podcast-${System.nanoTime()}.audio")

    val isRunning: Boolean get() = !stopped

    fun start() {
        Thread({ run() }, "java-audio").apply { isDaemon = true }.start()
    }

    fun setPaused(value: Boolean) {
        paused = value
        callbacks.onPaused(value)
        line?.let { if (value) it.stop() else it.start() }
    }

    fun seek(ms: Long) { seekToMs = ms.coerceAtLeast(0L) }

    fun stop() {
        stopped = true
        line?.let { try { it.stop(); it.flush(); it.close() } catch (_: Exception) {} }
        try { file.delete() } catch (_: Exception) {}
    }

    private fun download(): Boolean {
        var target = url
        for (hop in 0 until 8) {
            val conn = URL(target).openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 FeedLauncher")
            val code = conn.responseCode
            if (code in 300..399) {
                target = URL(URL(target), conn.getHeaderField("Location") ?: return false).toString()
                continue
            }
            if (code != 200) return false
            conn.inputStream.use { input -> file.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                while (!stopped) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
            } }
            return !stopped && file.length() > 0
        }
        return false
    }

    private fun run() {
        try {
            callbacks.onBuffering(true)
            cacheDir.mkdirs()
            if (!download()) {
                if (!stopped) callbacks.onError("Playback failed (download)")
                return
            }
            if (stopped) return
            val fileFormat = try { AudioSystem.getAudioFileFormat(file) } catch (_: Exception) { null }
            val durationUs = (fileFormat?.properties()?.get("duration") as? Long) ?: 0L
            var next = startMs
            var first = true
            while (!stopped) {
                val raw = try { AudioSystem.getAudioInputStream(file) } catch (_: Exception) {
                    callbacks.onError("This audio format needs mpv (not installed)")
                    return
                }
                val base = raw.format
                val pcm = AudioFormat(AudioFormat.Encoding.PCM_SIGNED, base.sampleRate, 16, base.channels,
                    base.channels * 2, base.sampleRate, false)
                val decoded = AudioSystem.getAudioInputStream(pcm, raw)
                val frameBytes = pcm.frameSize
                val bytesPerMs = pcm.sampleRate * frameBytes / 1000.0
                var skip = (next * bytesPerMs).toLong() / frameBytes * frameBytes
                val skipBuf = ByteArray(32 * 1024)
                while (skip > 0 && !stopped) {
                    val n = decoded.read(skipBuf, 0, minOf(skip, skipBuf.size.toLong()).toInt())
                    if (n < 0) break
                    skip -= n
                }
                val playFormat = AudioFormat(pcm.sampleRate * speed, 16, pcm.channels, true, false)
                val out = openLine(playFormat)
                line = out
                var appliedSpeed = speed
                var playedBytes = (next * bytesPerMs).toLong()
                if (first) {
                    callbacks.onBuffering(false)
                    callbacks.onLoaded(if (durationUs > 0) durationUs / 1000 else 0L)
                    first = false
                }
                if (!paused) out.start()
                val chunk = ByteArray(8 * 1024)
                var lastReport = 0L
                var seeking = false
                while (!stopped) {
                    val target = seekToMs
                    if (target >= 0) { seekToMs = -1L; next = target; seeking = true; break }
                    if (paused) { Thread.sleep(40); continue }
                    if (speed != appliedSpeed) {
                        // new sample rate: reopen the line at the same position
                        next = (playedBytes / bytesPerMs).toLong()
                        seeking = true
                        break
                    }
                    val n = decoded.read(chunk, 0, chunk.size)
                    if (n < 0) break
                    var off = 0
                    while (off < n && !stopped) {
                        off += out.write(chunk, off, n - off)
                    }
                    playedBytes += n
                    val now = System.currentTimeMillis()
                    if (now - lastReport > 250) {
                        lastReport = now
                        callbacks.onPosition((playedBytes / bytesPerMs).toLong())
                    }
                }
                if (!seeking && !stopped) {
                    out.drain()
                    callbacks.onEnded()
                }
                try { out.stop(); out.close() } catch (_: Exception) {}
                try { decoded.close() } catch (_: Exception) {}
                line = null
                if (!seeking) break
            }
        } catch (e: Exception) {
            System.err.println("JavaAudioEngine: $e")
            if (e is IllegalArgumentException || e is javax.sound.sampled.LineUnavailableException) {
                if (!stopped) callbacks.onError("No audio output device")
                return
            }
            if (!stopped) callbacks.onError("Playback failed")
        } finally {
            stopped = true
            try { file.delete() } catch (_: Exception) {}
        }
    }
}
