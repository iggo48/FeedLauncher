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
internal const val DefaultLauncherSettingSupported = false

internal suspend fun loadInstalledLauncherApps(context: Context): List<InstalledLauncherApp> = emptyList()

@Composable
internal fun AppDrawerOverlay(
    apps: List<InstalledLauncherApp>,
    isLoading: Boolean,
    onLaunchApp: (InstalledLauncherApp) -> Unit,
    onOpenAppInfo: (InstalledLauncherApp) -> Unit,
    favoriteKeys: Set<String>,
    favoritesFull: Boolean,
    onToggleFavorite: (InstalledLauncherApp) -> Unit,
    onDismiss: () -> Unit
) {
}

internal fun launchInstalledApp(context: Context, app: InstalledLauncherApp) {}
internal fun openAppDetailsSettings(context: Context, packageName: String) {}
internal fun openSystemClockApp(context: Context) {}

// --- YouTube -------------------------------------------------------------------------------------

private fun openInMpv(url: String) {
    try {
        val p = ProcessBuilder(com.feedlauncher.desktop.platform.Os.mpv(), "--force-window=immediate", "--ytdl-format=bestvideo[height<=1080]+bestaudio/best", "--", url)
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .start()
        // the video window must not open behind a launcher that stays on top
        DesktopWindowState.suspendTopmostFor(p)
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
 * Desktop video player. There is no separate screen: mpv (YouTube via yt-dlp) renders into the now-playing widget
 * on the Podcasts tab ([PlatformVideoSurface]). When that widget is not on screen only the audio keeps playing.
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
            video = true,
            ownerTag = "video_player_${episode.id}"
        )
    }
    val state by player.state.collectAsState()

    val windowId = DesktopVideo.windowId
    val mediaUrl = remember(episode.id) {
        episode.videoUrl?.takeIf { it.isNotBlank() }
            ?: episode.videoId?.takeIf { it.isNotBlank() }?.let { "https://www.youtube.com/watch?v=$it" }
            ?: episode.audioUrl
    }
    var started by remember(episode.id) { mutableStateOf(false) }
    var launchedWindowId by remember(episode.id) { mutableLongStateOf(-1L) }
    // Embedded video while the widget canvas exists, audio-only otherwise. The short delay lets the canvas appear
    // first, so starting an episode does not launch mpv twice.
    LaunchedEffect(episode.id, windowId) {
        val url = mediaUrl ?: return@LaunchedEffect
        kotlinx.coroutines.delay(350)
        if (started && launchedWindowId == windowId) return@LaunchedEffect   // already playing into this window
        val before = player.state.value
        val resumeMs = if (started) before.positionMs else startSeconds * 1000L
        // Switching between embedded video and audio-only restarts mpv; keep a paused video paused.
        val keepPaused = started && !before.isPlaying && !before.isBuffering
        started = true
        launchedWindowId = windowId
        player.playUrl(episode, url, resumeMs, windowId = windowId, audioOnly = windowId == 0L, paused = keepPaused)
    }
    DisposableEffect(episode.id) {
        onDispose { player.stop() }
    }
    LaunchedEffect(state.isPlaying, state.positionMs / 1000, state.durationMs / 1000) {
        onPlaybackSnapshot(state.isPlaying, (state.positionMs / 1000).toInt(), (state.durationMs / 1000).toInt())
    }
    // Tapping the widget asks to "open the player": the video is already in the widget, so just stay there.
    LaunchedEffect(visible) {
        if (visible) onBack()
    }
}
