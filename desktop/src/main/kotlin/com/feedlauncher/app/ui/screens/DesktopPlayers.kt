package com.feedlauncher.app.ui.screens

import android.content.Context
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.feedlauncher.app.R
import com.feedlauncher.app.data.PodcastEpisode
import com.feedlauncher.app.util.PodcastAudioPlayer

// ---------------------------------------------------------------------------------------------
// Desktop counterparts of the Android-only declarations in AppDrawer.kt and PodcastsWebPlayers.kt.
// ---------------------------------------------------------------------------------------------

internal const val YouTubeAccountSupported = false

internal fun isYouTubeSignedIn(): Boolean = false
internal fun signOutOfYouTube() {}

@Composable
internal fun YouTubeSignInDialog(onDismiss: () -> Unit, onSignedIn: () -> Unit) {
    // Not offered on desktop (YouTubeAccountSupported = false); mpv uses yt-dlp configuration instead.
    LaunchedEffect(Unit) { onDismiss() }
}

// --- app drawer: intentionally not part of the desktop version -----------------------------------

internal const val AppDrawerSupported = false

internal suspend fun loadInstalledLauncherApps(context: Context): List<InstalledLauncherApp> = emptyList()

@Composable
internal fun AppDrawerOverlay(
    apps: List<InstalledLauncherApp>,
    isLoading: Boolean,
    onLaunchApp: (InstalledLauncherApp) -> Unit,
    onOpenAppInfo: (InstalledLauncherApp) -> Unit,
    onDismiss: () -> Unit
) {
}

internal fun launchInstalledApp(context: Context, app: InstalledLauncherApp) {}
internal fun openAppDetailsSettings(context: Context, packageName: String) {}
internal fun openSystemClockApp(context: Context) {}

// --- YouTube -------------------------------------------------------------------------------------

private fun openInMpv(url: String) {
    try {
        ProcessBuilder("mpv", "--force-window=immediate", "--ytdl-format=bestvideo[height<=1080]+bestaudio/best", "--", url)
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .start()
    } catch (_: Exception) {
    }
}

/** Reader-screen YouTube embed: a thumbnail that opens the video in an mpv window (no WebView on desktop). */
@Composable
fun InAppYouTubePlayerBox(
    videoId: String,
    useMobileFallback: Boolean,
    startSeconds: Int = 0,
    onTimeUpdate: (Int) -> Unit = {},
    onDurationUpdate: (Int) -> Unit = {},
    onEmbedRestrictedError: (Int) -> Unit,
    onPlayStateChanged: (Boolean) -> Unit,
    onWebViewReady: (WebView) -> Unit,
    onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black)
            .clickable { openInMpv("https://www.youtube.com/watch?v=$videoId") },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Surface(color = Color.Black.copy(alpha = 0.65f), shape = CircleShape, modifier = Modifier.size(64.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
            }
        }
    }
}

/**
 * Desktop video player screen: mpv (YouTube via yt-dlp) renders the video into a canvas inside this window and is
 * controlled from the same transport UI as podcasts. While the screen is minimized only the audio keeps playing.
 */
@Composable
fun YouTubeEpisodePlayerScreen(
    episode: PodcastEpisode,
    startSeconds: Int = 0,
    onProgress: (positionMs: Long, durationMs: Long) -> Unit = { _, _ -> },
    visible: Boolean = true,
    onPlaybackSnapshot: (isPlaying: Boolean, positionSec: Int, durationSec: Int) -> Unit = { _, _, _ -> },
    onStop: () -> Unit = {},
    isPlayed: Boolean,
    onBack: () -> Unit,
    onTogglePlayed: () -> Unit,
    onShare: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val player = remember(episode.id) {
        PodcastAudioPlayer(
            context = context,
            scope = scope,
            onProgressUpdate = { _, pos, dur -> onProgress(pos, dur) },
            onEpisodeCompleted = { onProgress(episode.durationSeconds * 1000L, episode.durationSeconds * 1000L) },
            video = true
        )
    }
    val state by player.state.collectAsState()

    // X11 window id of the in-app video canvas (0 = none yet, e.g. while minimized).
    var windowId by remember { mutableLongStateOf(0L) }
    val mediaUrl = remember(episode.id) {
        episode.videoUrl?.takeIf { it.isNotBlank() }
            ?: episode.videoId?.takeIf { it.isNotBlank() }?.let { "https://www.youtube.com/watch?v=$it" }
            ?: episode.audioUrl
    }
    var started by remember(episode.id) { mutableStateOf(false) }
    // Embedded video while the screen is visible; audio-only while minimized (the canvas is gone then).
    // `mode` is -1 while minimized (so losing the canvas does not restart playback twice), else the canvas id.
    val mode = if (visible) windowId else -1L
    LaunchedEffect(episode.id, mode) {
        val url = mediaUrl ?: return@LaunchedEffect
        if (visible && windowId == 0L) return@LaunchedEffect   // wait for the canvas
        val resumeMs = if (started) player.state.value.positionMs else startSeconds * 1000L
        started = true
        player.playUrl(episode, url, resumeMs, windowId = if (visible) windowId else 0L, audioOnly = !visible)
    }
    DisposableEffect(episode.id) {
        onDispose { player.stop() }
    }
    LaunchedEffect(state.isPlaying, state.positionMs / 1000, state.durationMs / 1000) {
        onPlaybackSnapshot(state.isPlaying, (state.positionMs / 1000).toInt(), (state.durationMs / 1000).toInt())
    }

    if (!visible) return

    val artwork = episode.imageUrl?.takeIf { it.isNotBlank() }
        ?: episode.videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            PlayerTopBar(
                channelTitle = episode.channelTitle,
                isPlayed = isPlayed,
                playedContentDescription = stringResource(R.string.podcasts_watched_cd),
                onBack = onBack,
                onTogglePlayed = onTogglePlayed,
                onShare = onShare
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // The video is rendered by mpv straight into this canvas, inside the app window.
            SwingPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp)),
                factory = {
                    object : java.awt.Canvas() {
                        override fun addNotify() {
                            super.addNotify()
                            val id = try { com.sun.jna.Native.getComponentID(this) } catch (_: Throwable) { 0L }
                            javax.swing.SwingUtilities.invokeLater { windowId = id }
                        }

                        override fun removeNotify() {
                            windowId = 0L
                            super.removeNotify()
                        }
                    }.apply { background = java.awt.Color.BLACK }
                }
            )

            androidx.compose.foundation.layout.Spacer(Modifier.size(width = 0.dp, height = 14.dp))

            PlayerTitleBlock(episode = episode, centered = true)

            if (!state.errorMessage.isNullOrBlank()) {
                androidx.compose.foundation.layout.Spacer(Modifier.size(width = 0.dp, height = 10.dp))
                Text(
                    text = state.errorMessage.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }

            androidx.compose.foundation.layout.Spacer(Modifier.size(width = 0.dp, height = 18.dp))

            PlayerTransportControls(
                resetKey = episode.id,
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                isPlaying = state.isPlaying,
                isBuffering = state.isBuffering,
                playbackSpeed = state.playbackSpeed,
                onTogglePlayPause = { player.togglePlayPause() },
                onSeekTo = { player.seekTo(it) },
                onSeekBy = { player.seekBy(it) },
                onCycleSpeed = {
                    val speeds = listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
                    val idx = speeds.indexOfFirst { kotlin.math.abs(it - state.playbackSpeed) < 0.05f }
                    player.setSpeed(speeds[(idx + 1) % speeds.size])
                }
            )

            PlayerDescription(
                header = stringResource(R.string.podcasts_episode_desc),
                text = episode.description
            )
        }
    }
}
