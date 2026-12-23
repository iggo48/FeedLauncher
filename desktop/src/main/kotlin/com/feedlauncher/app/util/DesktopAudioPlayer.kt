package com.feedlauncher.app.util

import android.content.Context
import com.feedlauncher.app.data.PodcastEpisode
import com.feedlauncher.app.data.PodcastPlaybackState
import com.feedlauncher.app.service.PlaybackControllerBridge
import com.feedlauncher.desktop.platform.AppDirs
import com.feedlauncher.desktop.platform.Os
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.SocketChannel
import java.util.concurrent.atomic.AtomicInteger

/** Connection to mpv's JSON IPC: a unix socket on Linux, a pair of named pipe connections on Windows. */
private interface MpvIpc {
    val input: java.io.InputStream
    /** Writes on the connection the events arrive on (only safe before reading starts). */
    fun writeFirst(bytes: ByteArray)
    fun write(bytes: ByteArray)
    fun close()
}

private class UnixIpc(private val ch: SocketChannel) : MpvIpc {
    override val input: java.io.InputStream = Channels.newInputStream(ch)
    override fun writeFirst(bytes: ByteArray) = write(bytes)
    override fun write(bytes: ByteArray) { ch.write(ByteBuffer.wrap(bytes)) }
    override fun close() { try { ch.close() } catch (_: Exception) {} }
}

/**
 * Windows named pipe. A synchronous pipe handle cannot be read and written at the same time from two threads, so
 * events are read from one connection and later commands go through a second one (whose replies are drained).
 */
private class PipeIpc(path: String) : MpvIpc {
    private val events = java.io.RandomAccessFile(path, "rw")
    private val commands = java.io.RandomAccessFile(path, "rw")
    override val input: java.io.InputStream = object : java.io.InputStream() {
        override fun read(): Int = events.read()
        override fun read(b: ByteArray, off: Int, len: Int): Int = events.read(b, off, len)
    }

    init {
        Thread({
            try {
                val buf = ByteArray(4096)
                while (commands.read(buf) >= 0) { /* replies are not needed */ }
            } catch (_: Exception) {}
        }, "mpv-ipc-drain").apply { isDaemon = true }.start()
    }

    override fun writeFirst(bytes: ByteArray) { events.write(bytes) }
    override fun write(bytes: ByteArray) { commands.write(bytes) }
    override fun close() {
        try { events.close() } catch (_: Exception) {}
        try { commands.close() } catch (_: Exception) {}
    }
}

/**
 * Desktop podcast/audio player. Same public API as the Android MediaPlayer-based class, but playback is
 * delegated to an `mpv` process controlled over its JSON IPC socket (install with `pacman -S mpv`).
 */
class PodcastAudioPlayer(
    context: Context,
    private val scope: CoroutineScope,
    private val onProgressUpdate: (episodeId: String, positionMs: Long, durationMs: Long) -> Unit,
    private val onEpisodeCompleted: (episodeId: String) -> Unit,
    private val video: Boolean = false,
    private val ownerTag: String = "podcast_audio"
) {
    private val _state = MutableStateFlow(PodcastPlaybackState())
    val state: StateFlow<PodcastPlaybackState> = _state.asStateFlow()

    private val session = AtomicInteger(0)
    @Volatile private var process: Process? = null
    @Volatile private var channel: MpvIpc? = null
    @Volatile private var lastSavedAtMs = 0L
    @Volatile private var loaded = false
    @Volatile private var videoWindowId = 0L
    @Volatile private var videoAudioOnly = false
    @Volatile private var startPaused = false
    @Volatile private var engine: JavaAudioEngine? = null

    fun playEpisode(episode: PodcastEpisode, startPositionMs: Long = 0L) {
        val url = episode.audioUrl
        if (url.isNullOrBlank()) {
            _state.update { it.copy(currentEpisode = episode, isPlaying = false, isBuffering = false, errorMessage = "No audio stream") }
            return
        }
        if (_state.value.currentEpisode?.id == episode.id && process?.isAlive == true && loaded) {
            togglePlayPause()
            return
        }
        startPaused = false
        launch(episode, url, startPositionMs)
    }

    /** Plays an arbitrary URL (e.g. a YouTube page handled by mpv's yt-dlp hook) for the given episode. */
    fun playUrl(
        episode: PodcastEpisode,
        url: String,
        startPositionMs: Long = 0L,
        windowId: Long = 0L,
        audioOnly: Boolean = false,
        paused: Boolean = false
    ) {
        videoWindowId = windowId
        videoAudioOnly = audioOnly
        startPaused = paused
        launch(episode, url, startPositionMs)
    }

    private fun launch(episode: PodcastEpisode, url: String, startPositionMs: Long) {
        killProcess()
        val id = session.incrementAndGet()
        loaded = false
        registerMediaControlsBridge()
        val speed = _state.value.playbackSpeed
        _state.value = PodcastPlaybackState(
            currentEpisode = episode,
            isPlaying = false,
            isBuffering = true,
            positionMs = startPositionMs,
            durationMs = episode.durationSeconds * 1000L,
            playbackSpeed = speed,
            errorMessage = null
        )

        if (!video && !Os.hasMpv()) {
            startBuiltInEngine(id, episode, url, startPositionMs, speed)
            return
        }

        val sock = File(AppDirs.cacheDir, "mpv-$id-${ProcessHandle.current().pid()}.sock")
        sock.delete()
        // Linux: unix socket file; Windows: named pipe
        val pipeName = "\\\\.\\pipe\\feedlauncher-mpv-$id-${ProcessHandle.current().pid()}"
        val ipcTarget = if (Os.isWindows) pipeName else sock.absolutePath
        val cmd = mutableListOf(Os.mpv(), "--no-terminal", "--input-ipc-server=$ipcTarget", "--speed=$speed")
        if (video && videoAudioOnly) {
            // minimized video: keep the sound, drop the picture
            cmd += listOf("--no-video", "--force-window=no", "--ytdl-format=bestaudio/best")
        } else if (video && videoWindowId != 0L) {
            // video embedded into the app window (X11 window id / Windows HWND of an AWT canvas)
            if (!Os.isWindows) cmd += "--gpu-context=x11egl"
            cmd += listOf("--wid=$videoWindowId", "--force-window=yes", "--keep-open=no", "--osc=no",
                "--input-default-bindings=no", "--input-vo-keyboard=no", "--no-input-cursor", "--cursor-autohide=no",
                "--ytdl-format=bestvideo[height<=1080]+bestaudio/best")
        } else if (video) {
            cmd += listOf("--force-window=immediate", "--keep-open=no", "--title=${episode.title}",
                "--ytdl-format=bestvideo[height<=1080]+bestaudio/best")
        } else {
            val agent = if (Os.isWindows) "Windows NT 10.0; Win64; x64" else "X11; Linux x86_64"
            cmd += listOf("--no-video", "--force-window=no", "--audio-display=no",
                "--user-agent=Mozilla/5.0 ($agent) FeedLauncher")
        }
        if (startPositionMs > 1500L) cmd += "--start=${startPositionMs / 1000.0}"
        if (startPaused) cmd += "--pause=yes"
        cmd += "--"
        cmd += url

        val p = try {
            ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        } catch (e: Exception) {
            _state.update {
                it.copy(isBuffering = false, isPlaying = false, errorMessage = if (Os.isWindows) "mpv is not installed (winget install mpv yt-dlp)" else "mpv is not installed (sudo pacman -S mpv yt-dlp)")
            }
            return
        }
        process = p

        Thread({ runSession(id, p, sock, episode, pipeName) }, "mpv-ipc-$id").apply { isDaemon = true }.start()
    }

    /** No mpv installed: play podcast audio with the built-in Java engine. */
    private fun startBuiltInEngine(id: Int, episode: PodcastEpisode, url: String, startMs: Long, speed: Float) {
        val eng = JavaAudioEngine(url, File(AppDirs.cacheDir, "podcast-audio"), startMs, speed, object : JavaAudioEngine.Callbacks {
            override fun onLoaded(durationMs: Long) {
                if (id != session.get()) return
                loaded = true
                _state.update { it.copy(isBuffering = false, isPlaying = true, errorMessage = null,
                    durationMs = if (durationMs > 0) durationMs else it.durationMs) }
            }
            override fun onPosition(positionMs: Long) {
                if (id != session.get()) return
                _state.update { it.copy(positionMs = positionMs) }
                val now = System.currentTimeMillis()
                if (_state.value.isPlaying && now - lastSavedAtMs > 5000) {
                    lastSavedAtMs = now
                    onProgressUpdate(episode.id, positionMs, _state.value.durationMs)
                }
            }
            override fun onPaused(paused: Boolean) {
                if (id != session.get()) return
                _state.update { it.copy(isPlaying = !paused) }
                if (paused) onProgressUpdate(episode.id, _state.value.positionMs, _state.value.durationMs)
            }
            override fun onBuffering(buffering: Boolean) {
                if (id != session.get()) return
                _state.update { it.copy(isBuffering = buffering) }
            }
            override fun onEnded() {
                if (id != session.get()) return
                val dur = _state.value.durationMs
                _state.update { it.copy(isPlaying = false, isBuffering = false, positionMs = if (dur > 0) dur else it.positionMs) }
                onEpisodeCompleted(episode.id)
            }
            override fun onError(message: String) {
                if (id != session.get()) return
                _state.update { it.copy(isPlaying = false, isBuffering = false, errorMessage = message) }
            }
        })
        engine = eng
        eng.start()
    }

    private fun runSession(id: Int, p: Process, sock: File, episode: PodcastEpisode, pipeName: String) {
        var ch: MpvIpc? = null
        val deadline = System.currentTimeMillis() + 8000
        while (id == session.get() && p.isAlive && System.currentTimeMillis() < deadline && ch == null) {
            try {
                if (Os.isWindows) {
                    ch = PipeIpc(pipeName)
                } else if (sock.exists()) {
                    val channel = SocketChannel.open(StandardProtocolFamily.UNIX)
                    try {
                        channel.connect(UnixDomainSocketAddress.of(sock.toPath()))
                    } catch (e: Exception) {
                        try { channel.close() } catch (_: Exception) {}
                        throw e
                    }
                    ch = UnixIpc(channel)
                }
            } catch (_: Exception) {
                try { ch?.close() } catch (_: Exception) {}
                ch = null
            }
            if (ch == null) Thread.sleep(80)
        }
        if (ch == null || id != session.get()) {
            if (id == session.get()) {
                _state.update { it.copy(isBuffering = false, isPlaying = false, errorMessage = "Could not control mpv") }
            }
            return
        }
        channel = ch
        sendFirst("observe_property", 1, "time-pos")
        sendFirst("observe_property", 2, "duration")
        sendFirst("observe_property", 3, "pause")
        sendFirst("observe_property", 4, "paused-for-cache")

        try {
            BufferedReader(InputStreamReader(ch.input, Charsets.UTF_8)).use { r ->
                while (id == session.get()) {
                    val line = r.readLine() ?: break
                    handleEvent(id, episode, JSONObject(line))
                }
            }
        } catch (_: Exception) {
        }
        if (id == session.get()) {
            if (!loaded) {
                val hint = if (video) "Playback failed (is yt-dlp installed?)" else "Playback failed"
                _state.update { it.copy(isBuffering = false, isPlaying = false, errorMessage = hint) }
            } else {
                // mpv exited (e.g. the video window was closed)
                _state.update { it.copy(isBuffering = false, isPlaying = false) }
            }
        }
        try { sock.delete() } catch (_: Exception) {}
    }

    private fun handleEvent(id: Int, episode: PodcastEpisode, o: JSONObject) {
        when (o.optString("event")) {
            "file-loaded" -> {
                loaded = true
                _state.update { it.copy(isBuffering = false, isPlaying = !startPaused, errorMessage = null) }
            }
            "end-file" -> {
                val reason = o.optString("reason")
                if (reason == "eof") {
                    val dur = _state.value.durationMs
                    _state.update { it.copy(isPlaying = false, isBuffering = false, positionMs = dur) }
                    onEpisodeCompleted(episode.id)
                } else if (reason == "error") {
                    _state.update { it.copy(isPlaying = false, isBuffering = false, errorMessage = "Playback error") }
                }
            }
            "property-change" -> {
                val v = o.opt("data")
                when (o.optString("name")) {
                    "time-pos" -> if (v is Number) {
                        val pos = (v.toDouble() * 1000).toLong()
                        _state.update { it.copy(positionMs = pos) }
                        val now = System.currentTimeMillis()
                        if (_state.value.isPlaying && now - lastSavedAtMs > 5000) {
                            lastSavedAtMs = now
                            onProgressUpdate(episode.id, pos, _state.value.durationMs)
                        }
                    }
                    "duration" -> if (v is Number) {
                        val d = (v.toDouble() * 1000).toLong()
                        _state.update { it.copy(durationMs = maxOf(d, 0L)) }
                    }
                    "pause" -> if (v is Boolean && loaded) {
                        _state.update { it.copy(isPlaying = !v) }
                        if (v) onProgressUpdate(episode.id, _state.value.positionMs, _state.value.durationMs)
                    }
                    "paused-for-cache" -> if (v is Boolean && loaded) {
                        _state.update { it.copy(isBuffering = v) }
                    }
                }
            }
        }
    }

    private fun send(vararg command: Any) = sendOn(false, command)

    /** First commands, sent on the connection the events arrive on. */
    private fun sendFirst(vararg command: Any) = sendOn(true, command)

    private fun sendOn(first: Boolean, command: Array<out Any>) {
        val ch = channel ?: return
        try {
            val json = JSONObject().put("command", org.json.JSONArray(command.toList())).toString() + "\n"
            val bytes = json.toByteArray(Charsets.UTF_8)
            synchronized(this) { if (first) ch.writeFirst(bytes) else ch.write(bytes) }
        } catch (_: Exception) {
        }
    }

    fun togglePlayPause() {
        val ep = _state.value.currentEpisode ?: return
        engine?.let { eng ->
            if (eng.isRunning && loaded) {
                eng.setPaused(!eng.paused)
                registerMediaControlsBridge()
                return
            }
        }
        if (process?.isAlive != true && !(engine?.isRunning == true)) {
            // finished or crashed: start over from the saved position (or the beginning when completed)
            val url = ep.audioUrl ?: return
            val st = _state.value
            val restartAt = if (st.durationMs > 0 && st.positionMs >= st.durationMs - 1000) 0L else st.positionMs
            launch(ep, url, restartAt)
            return
        }
        if (engine != null) return
        if (!loaded) return
        send("cycle", "pause")
        registerMediaControlsBridge()
    }

    fun seekTo(positionMs: Long) {
        if (!loaded) return
        val max = _state.value.durationMs
        val clamped = if (max > 0) positionMs.coerceIn(0L, max) else positionMs.coerceAtLeast(0L)
        engine?.seek(clamped) ?: send("seek", clamped / 1000.0, "absolute")
        _state.update { it.copy(positionMs = clamped) }
        _state.value.currentEpisode?.let { onProgressUpdate(it.id, clamped, max) }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(_state.value.positionMs + deltaMs)
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        _state.update { it.copy(playbackSpeed = clamped) }
        engine?.let { it.speed = clamped } ?: send("set_property", "speed", clamped.toDouble())
    }

    fun stop() {
        _state.value.currentEpisode?.let { onProgressUpdate(it.id, _state.value.positionMs, _state.value.durationMs) }
        killProcess()
        _state.value = PodcastPlaybackState(playbackSpeed = _state.value.playbackSpeed)
        PlaybackControllerBridge.clearIfOwner(ownerTag)
    }

    fun release() {
        killProcess()
        PlaybackControllerBridge.clearIfOwner(ownerTag)
    }

    private fun killProcess() {
        session.incrementAndGet()
        engine?.stop()
        engine = null
        try { send("quit") } catch (_: Exception) {}
        try { channel?.close() } catch (_: Exception) {}
        channel = null
        process?.let { p ->
            Thread {
                try {
                    if (!p.waitFor(800, java.util.concurrent.TimeUnit.MILLISECONDS)) p.destroyForcibly()
                } catch (_: Exception) {}
            }.apply { isDaemon = true }.start()
        }
        process = null
        loaded = false
    }

    private fun registerMediaControlsBridge() {
        PlaybackControllerBridge.register(
            ownerTag = ownerTag,
            onPlayPause = { togglePlayPause() },
            onRewind10 = { seekBy(-10_000L) },
            onForward30 = { seekBy(30_000L) },
            onStop = { stop() }
        )
    }

}
