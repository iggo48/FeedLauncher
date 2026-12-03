package com.feedlauncher.app.util

import android.content.Context
import com.feedlauncher.app.data.PodcastEpisode
import com.feedlauncher.app.data.PodcastPlaybackState
import com.feedlauncher.app.service.PlaybackControllerBridge
import com.feedlauncher.desktop.platform.AppDirs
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
    @Volatile private var channel: SocketChannel? = null
    @Volatile private var lastSavedAtMs = 0L
    @Volatile private var loaded = false
    @Volatile private var videoWindowId = 0L
    @Volatile private var videoAudioOnly = false
    @Volatile private var startPaused = false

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

        val sock = File(AppDirs.cacheDir, "mpv-$id-${ProcessHandle.current().pid()}.sock")
        sock.delete()
        val cmd = mutableListOf("mpv", "--no-terminal", "--input-ipc-server=${sock.absolutePath}", "--speed=$speed")
        if (video && videoAudioOnly) {
            // minimized video: keep the sound, drop the picture
            cmd += listOf("--no-video", "--force-window=no", "--ytdl-format=bestaudio/best")
        } else if (video && videoWindowId != 0L) {
            // video embedded into the app window (X11 window id of an AWT canvas)
            cmd += listOf("--wid=$videoWindowId", "--gpu-context=x11egl", "--force-window=yes", "--keep-open=no", "--osc=no",
                "--input-default-bindings=no", "--input-vo-keyboard=no", "--no-input-cursor", "--cursor-autohide=no",
                "--ytdl-format=bestvideo[height<=1080]+bestaudio/best")
        } else if (video) {
            cmd += listOf("--force-window=immediate", "--keep-open=no", "--title=${episode.title}",
                "--ytdl-format=bestvideo[height<=1080]+bestaudio/best")
        } else {
            cmd += listOf("--no-video", "--force-window=no", "--audio-display=no",
                "--user-agent=Mozilla/5.0 (X11; Linux x86_64) FeedLauncher")
        }
        if (startPositionMs > 1500L) cmd += "--start=${startPositionMs / 1000.0}"
        if (startPaused) cmd += "--pause=yes"
        cmd += "--"
        cmd += url

        val p = try {
            ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        } catch (e: Exception) {
            _state.update {
                it.copy(isBuffering = false, isPlaying = false, errorMessage = "mpv is not installed (sudo pacman -S mpv yt-dlp)")
            }
            return
        }
        process = p

        Thread({ runSession(id, p, sock, episode) }, "mpv-ipc-$id").apply { isDaemon = true }.start()
    }

    private fun runSession(id: Int, p: Process, sock: File, episode: PodcastEpisode) {
        var ch: SocketChannel? = null
        val deadline = System.currentTimeMillis() + 8000
        while (id == session.get() && p.isAlive && System.currentTimeMillis() < deadline && ch == null) {
            try {
                if (sock.exists()) {
                    ch = SocketChannel.open(StandardProtocolFamily.UNIX)
                    ch.connect(UnixDomainSocketAddress.of(sock.toPath()))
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
        send("observe_property", 1, "time-pos")
        send("observe_property", 2, "duration")
        send("observe_property", 3, "pause")
        send("observe_property", 4, "paused-for-cache")

        try {
            BufferedReader(InputStreamReader(Channels.newInputStream(ch), Charsets.UTF_8)).use { r ->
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

    private fun send(vararg command: Any) {
        val ch = channel ?: return
        try {
            val json = JSONObject().put("command", org.json.JSONArray(command.toList())).toString() + "\n"
            synchronized(this) { ch.write(ByteBuffer.wrap(json.toByteArray(Charsets.UTF_8))) }
        } catch (_: Exception) {
        }
    }

    fun togglePlayPause() {
        val ep = _state.value.currentEpisode ?: return
        if (process?.isAlive != true) {
            // finished or crashed: start over from the saved position (or the beginning when completed)
            val url = ep.audioUrl ?: return
            val st = _state.value
            val restartAt = if (st.durationMs > 0 && st.positionMs >= st.durationMs - 1000) 0L else st.positionMs
            launch(ep, url, restartAt)
            return
        }
        if (!loaded) return
        send("cycle", "pause")
        registerMediaControlsBridge()
    }

    fun seekTo(positionMs: Long) {
        if (!loaded) return
        val max = _state.value.durationMs
        val clamped = if (max > 0) positionMs.coerceIn(0L, max) else positionMs.coerceAtLeast(0L)
        send("seek", clamped / 1000.0, "absolute")
        _state.update { it.copy(positionMs = clamped) }
        _state.value.currentEpisode?.let { onProgressUpdate(it.id, clamped, max) }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(_state.value.positionMs + deltaMs)
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        _state.update { it.copy(playbackSpeed = clamped) }
        send("set_property", "speed", clamped.toDouble())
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
