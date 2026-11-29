package com.feedlauncher.app.util

import com.feedlauncher.app.R
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.PowerManager
import com.feedlauncher.app.data.PodcastEpisode
import com.feedlauncher.app.data.PodcastPlaybackState
import com.feedlauncher.app.service.PlaybackControllerBridge
import com.feedlauncher.app.service.PlaybackForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PodcastAudioPlayer(
    context: Context,
    private val scope: CoroutineScope,
    private val onProgressUpdate: (episodeId: String, positionMs: Long, durationMs: Long) -> Unit,
    private val onEpisodeCompleted: (episodeId: String) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var isPrepared: Boolean = false
    private var resumeAfterTransientLoss: Boolean = false

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        val mp = mediaPlayer ?: return@OnAudioFocusChangeListener
        if (!isPrepared) return@OnAudioFocusChangeListener
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeAfterTransientLoss = false
                if (mp.isPlaying) togglePlayPause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (mp.isPlaying) {
                    resumeAfterTransientLoss = true
                    togglePlayPause()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                try { mp.setVolume(0.25f, 0.25f) } catch (_: Exception) {}
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                try { mp.setVolume(1.0f, 1.0f) } catch (_: Exception) {}
                if (resumeAfterTransientLoss && !mp.isPlaying) {
                    resumeAfterTransientLoss = false
                    togglePlayPause()
                }
            }
        }
    }

    private val audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(audioAttributes)
        .setAcceptsDelayedFocusGain(true)
        .setOnAudioFocusChangeListener(focusChangeListener)
        .build()

    private val _state = MutableStateFlow(PodcastPlaybackState())
    val state: StateFlow<PodcastPlaybackState> = _state.asStateFlow()

    fun playEpisode(episode: PodcastEpisode, startPositionMs: Long = 0L) {
        val url = episode.audioUrl
        if (url.isNullOrBlank()) {
            _state.update {
                it.copy(
                    currentEpisode = episode,
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = appContext.getString(R.string.audio_no_stream)
                )
            }
            return
        }

        if (_state.value.currentEpisode?.id == episode.id && mediaPlayer != null && isPrepared) {
            togglePlayPause()
            return
        }

        releaseMediaPlayerInternal(stopService = false)
        registerMediaControlsBridge()

        val desiredSpeed = _state.value.playbackSpeed
        _state.value = PodcastPlaybackState(
            currentEpisode = episode,
            isPlaying = false,
            isBuffering = true,
            positionMs = startPositionMs,
            durationMs = episode.durationSeconds * 1000L,
            playbackSpeed = desiredSpeed,
            errorMessage = null
        )

        PlaybackForegroundService.startOrUpdate(
            context = appContext,
            title = episode.title,
            subtitle = episode.channelTitle.ifBlank { "Podcast" },
            isPlaying = true,
            artworkUrl = episode.imageUrl
        )

        val mp = MediaPlayer()
        mediaPlayer = mp
        try {
            mp.setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK)
            mp.setAudioAttributes(audioAttributes)
            mp.setDataSource(url)
            mp.setOnPreparedListener { player ->
                isPrepared = true
                val realDuration = player.duration.toLong().coerceAtLeast(episode.durationSeconds * 1000L)
                if (startPositionMs > 1500L && (realDuration <= 0L || startPositionMs < realDuration - 5000L)) {
                    try {
                        player.seekTo(startPositionMs.toInt())
                    } catch (_: Exception) {}
                }
                requestAudioFocus()
                applySpeedSafely(player, _state.value.playbackSpeed)
                player.start()
                _state.update {
                    it.copy(
                        isPlaying = true,
                        isBuffering = false,
                        durationMs = realDuration,
                        positionMs = player.currentPosition.toLong(),
                        errorMessage = null
                    )
                }
                PlaybackForegroundService.startOrUpdate(
                    context = appContext,
                    title = episode.title,
                    subtitle = episode.channelTitle.ifBlank { "Podcast" },
                    isPlaying = true,
                    artworkUrl = episode.imageUrl
                )
                startProgressLoop()
            }
            mp.setOnCompletionListener {
                progressJob?.cancel()
                val ep = _state.value.currentEpisode
                abandonAudioFocus()
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        positionMs = it.durationMs
                    )
                }
                if (ep != null) {
                    PlaybackForegroundService.startOrUpdate(
                        context = appContext,
                        title = ep.title,
                        subtitle = ep.channelTitle.ifBlank { "Podcast" },
                        isPlaying = false,
                        artworkUrl = ep.imageUrl
                    )
                    onEpisodeCompleted(ep.id)
                }
            }
            mp.setOnErrorListener { _, what, extra ->
                progressJob?.cancel()
                isPrepared = false
                abandonAudioFocus()
                PlaybackForegroundService.stop(appContext)
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = appContext.getString(R.string.audio_playback_error, what, extra)
                    )
                }
                true
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            releaseMediaPlayerInternal(stopService = true)
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = e.message ?: appContext.getString(R.string.audio_start_error)
                )
            }
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        val ep = _state.value.currentEpisode
        try {
            if (mp.isPlaying) {
                mp.pause()
                progressJob?.cancel()
                val pos = mp.currentPosition.toLong()
                val dur = mp.duration.toLong().coerceAtLeast(0L)
                _state.update { it.copy(isPlaying = false, positionMs = pos) }
                if (ep != null) {
                    onProgressUpdate(ep.id, pos, dur)
                    PlaybackForegroundService.startOrUpdate(
                        context = appContext,
                        title = ep.title,
                        subtitle = ep.channelTitle.ifBlank { "Podcast" },
                        isPlaying = false,
                        artworkUrl = ep.imageUrl
                    )
                }
            } else {
                registerMediaControlsBridge()
                requestAudioFocus()
                applySpeedSafely(mp, _state.value.playbackSpeed)
                mp.start()
                _state.update { it.copy(isPlaying = true, errorMessage = null) }
                if (ep != null) {
                    PlaybackForegroundService.startOrUpdate(
                        context = appContext,
                        title = ep.title,
                        subtitle = ep.channelTitle.ifBlank { "Podcast" },
                        isPlaying = true,
                        artworkUrl = ep.imageUrl
                    )
                }
                startProgressLoop()
            }
        } catch (_: Exception) {}
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        val maxDur = mp.duration.toLong().coerceAtLeast(_state.value.durationMs)
        val clamped = if (maxDur > 0L) positionMs.coerceIn(0L, maxDur) else positionMs.coerceAtLeast(0L)
        try {
            mp.seekTo(clamped.toInt())
            _state.update { it.copy(positionMs = clamped) }
            _state.value.currentEpisode?.let { onProgressUpdate(it.id, clamped, maxDur) }
        } catch (_: Exception) {}
    }

    fun seekBy(deltaMs: Long) {
        seekTo(_state.value.positionMs + deltaMs)
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        _state.update { it.copy(playbackSpeed = clamped) }
        val mp = mediaPlayer
        if (mp != null && isPrepared) {
            applySpeedSafely(mp, clamped)
        }
    }

    fun stop() {
        val mp = mediaPlayer
        if (mp != null && isPrepared) {
            try {
                val pos = mp.currentPosition.toLong()
                val dur = mp.duration.toLong().coerceAtLeast(0L)
                _state.value.currentEpisode?.let { onProgressUpdate(it.id, pos, dur) }
            } catch (_: Exception) {}
        }
        releaseMediaPlayerInternal(stopService = true)
        _state.value = PodcastPlaybackState(playbackSpeed = _state.value.playbackSpeed)
    }

    fun release() {
        releaseMediaPlayerInternal(stopService = true)
    }

    private fun registerMediaControlsBridge() {
        PlaybackControllerBridge.register(
            ownerTag = OWNER_TAG,
            onPlayPause = { togglePlayPause() },
            onRewind10 = { seekBy(-10_000L) },
            onForward30 = { seekBy(30_000L) },
            onStop = { stop() }
        )
    }

    private fun requestAudioFocus() {
        try {
            audioManager.requestAudioFocus(audioFocusRequest)
        } catch (_: Exception) {}
    }

    private fun abandonAudioFocus() {
        try {
            audioManager.abandonAudioFocusRequest(audioFocusRequest)
        } catch (_: Exception) {}
    }

    private fun applySpeedSafely(mp: MediaPlayer, speed: Float) {
        try {
            val wasPlaying = mp.isPlaying
            val params: PlaybackParams = mp.playbackParams
            params.speed = speed
            mp.playbackParams = params
            if (!wasPlaying && mp.isPlaying) {
                mp.pause()
            }
        } catch (_: Exception) {}
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch(Dispatchers.Main) {
            var tick = 0
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null && isPrepared) {
                    try {
                        val playing = mp.isPlaying
                        val pos = mp.currentPosition.toLong()
                        val dur = mp.duration.toLong().coerceAtLeast(_state.value.durationMs)
                        _state.update {
                            it.copy(
                                isPlaying = playing,
                                positionMs = pos,
                                durationMs = dur
                            )
                        }
                        if (tick % 6 == 0) {
                            _state.value.currentEpisode?.let { ep ->
                                onProgressUpdate(ep.id, pos, dur)
                            }
                        }
                    } catch (_: Exception) {}
                }
                tick++
                delay(500L)
            }
        }
    }

    private fun releaseMediaPlayerInternal(stopService: Boolean) {
        progressJob?.cancel()
        progressJob = null
        isPrepared = false
        resumeAfterTransientLoss = false
        abandonAudioFocus()
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.reset()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null
        if (stopService) {
            PlaybackControllerBridge.clearIfOwner(OWNER_TAG)
            PlaybackForegroundService.stop(appContext)
        }
    }

    companion object {
        private const val OWNER_TAG = "podcast_audio_player"
    }
}
