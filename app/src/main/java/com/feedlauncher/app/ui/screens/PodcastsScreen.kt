package com.feedlauncher.app.ui.screens

import com.feedlauncher.app.R
import androidx.compose.ui.res.stringResource
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.feedlauncher.app.data.AppThemeMode
import com.feedlauncher.app.data.FeedSubscription
import com.feedlauncher.app.data.PodcastChannel
import com.feedlauncher.app.data.PodcastEpisode
import com.feedlauncher.app.data.PodcastPlaybackState
import com.feedlauncher.app.data.PodcastSearchResult
import com.feedlauncher.app.data.PodcastSourceType
import com.feedlauncher.app.service.PlaybackControllerBridge
import com.feedlauncher.app.ui.YouTubePlaybackSnapshot
import com.feedlauncher.app.service.PlaybackForegroundService
import com.feedlauncher.app.ui.theme.LocalThemeMode

private val YouTubeAccentRed = Color(0xFFFF0000)

private class YtPlayerJsBridge(
    private val onEmbedError: (Int) -> Unit,
    private val onStateChanged: (Int) -> Unit,
    private val onTimeUpdate: (Int) -> Unit = {},
    private val onDurationUpdate: (Int) -> Unit = {}
) {
    @JavascriptInterface
    fun onError(code: Int) {
        onEmbedError(code)
    }

    @JavascriptInterface
    fun onPlayState(state: Int) {
        onStateChanged(state)
    }

    @JavascriptInterface
    fun onDuration(seconds: Int) {
        if (seconds > 0) {
            onDurationUpdate(seconds)
        }
    }

    @JavascriptInterface
    fun onTime(seconds: Int) {
        if (seconds >= 0) {
            onTimeUpdate(seconds)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PodcastsScreen(
    channels: List<PodcastChannel>,
    episodes: List<PodcastEpisode>,
    subscriptions: List<FeedSubscription>,
    selectedChannelId: String?,
    unplayedOnly: Boolean,
    playedEpisodeIds: Set<String>,
    positionsMs: Map<String, Long>,
    playbackState: PodcastPlaybackState,
    isAdding: Boolean,
    isRefreshing: Boolean,
    errorMessage: String?,
    searchQuery: String,
    podcastSearchResults: List<PodcastSearchResult>,
    isSearchingPodcasts: Boolean,
    podcastSearchError: String?,
    onSelectChannel: (String?) -> Unit,
    onToggleUnplayedOnly: () -> Unit,
    onSearchPodcasts: (query: String, searchYouTube: Boolean) -> Unit,
    onClearPodcastSearch: () -> Unit,
    onAddFromSearchResult: (PodcastSearchResult) -> Unit,
    onAddChannelUrl: (String) -> Unit,
    onConnectExistingFeed: (FeedSubscription) -> Unit,
    onRemoveChannel: (String) -> Unit,
    onMoveChannel: (channelId: String, delta: Int) -> Unit = { _, _ -> },
    onRefreshPodcasts: () -> Unit,
    onClearError: () -> Unit,
    onPlayEpisode: (PodcastEpisode) -> Unit,
    onPlayEpisodeFromStart: (PodcastEpisode) -> Unit = {},
    nowPlaying: NowPlayingInfo? = null,
    onOpenNowPlaying: () -> Unit = {},
    onToggleNowPlaying: () -> Unit = {},
    onStopNowPlaying: () -> Unit = {},
    onToggleEpisodePlayed: (String) -> Unit,
    onShareEpisode: (PodcastEpisode) -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.background
) {
    val isAmoled = LocalThemeMode.current == AppThemeMode.AMOLED
    val cardBorder = if (isAmoled) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null

    var showDiscoverDialog by remember { mutableStateOf(false) }
    var initialDiscoverTab by remember { mutableIntStateOf(0) }
    var isEditingChannels by remember { mutableStateOf(false) }
    var channelToDelete by remember { mutableStateOf<PodcastChannel?>(null) }
    var showYouTubeSignIn by remember { mutableStateOf(false) }
    var youTubeSignedIn by remember { mutableStateOf(isYouTubeSignedIn()) }

    val q = searchQuery.trim()
    val filteredEpisodes = remember(episodes, selectedChannelId, unplayedOnly, playedEpisodeIds, q) {
        val byChannel = if (selectedChannelId.isNullOrBlank()) {
            episodes
        } else {
            episodes.filter { it.channelId == selectedChannelId }
        }
        val byPlayed = if (unplayedOnly) {
            byChannel.filterNot { playedEpisodeIds.contains(it.id) }
        } else {
            byChannel
        }
        if (q.isBlank()) {
            byPlayed
        } else {
            byPlayed.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.channelTitle.contains(q, ignoreCase = true) ||
                    it.description.contains(q, ignoreCase = true)
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefreshPodcasts,
        modifier = Modifier
            .fillMaxSize()
            .background(containerColor)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top actions + quick search launcher card
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Headphones,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.podcasts_header_title),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (channels.isEmpty()) {
                                        stringResource(R.string.podcasts_header_empty_subtitle)
                                    } else {
                                        stringResource(R.string.podcasts_header_stats, channels.size, episodes.size)
                                    },
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onRefreshPodcasts,
                                enabled = !isRefreshing && channels.isNotEmpty()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.podcasts_refresh_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        NowPlayingWidget(
                            info = nowPlaying,
                            onOpen = onOpenNowPlaying,
                            onTogglePlayPause = onToggleNowPlaying,
                            onStop = onStopNowPlaying
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        YouTubeAccountRow(
                            signedIn = youTubeSignedIn,
                            onSignIn = { showYouTubeSignIn = true },
                            onSignOut = {
                                signOutOfYouTube()
                                youTubeSignedIn = false
                            }
                        )

                        if (isAdding) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.podcasts_adding_progress),
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = errorMessage,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontSize = 12.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = onClearError,
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.podcasts_dismiss_error_cd),
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Channels strip + Edit toggle (always shown: it hosts the "Add" button)
            run {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.podcasts_your_channels, channels.size),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (channels.isNotEmpty()) TextButton(
                                onClick = { isEditingChannels = !isEditingChannels },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = if (isEditingChannels) Icons.Filled.Check else Icons.Filled.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isEditingChannels) stringResource(R.string.common_done) else stringResource(R.string.common_edit),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp)
                        ) {
                            item {
                                PodcastAddChannelChip(
                                    onClick = {
                                        onClearError()
                                        onClearPodcastSearch()
                                        initialDiscoverTab = 0
                                        showDiscoverDialog = true
                                    }
                                )
                            }
                            if (channels.isNotEmpty()) item {
                                PodcastChannelAvatarChip(
                                    title = stringResource(R.string.common_all),
                                    imageUrl = null,
                                    isYouTube = false,
                                    isAllChip = true,
                                    selected = selectedChannelId == null,
                                    isEditing = false,
                                    onClick = { onSelectChannel(null) },
                                    onDeleteClick = {}
                                )
                            }
                            itemsIndexed(channels, key = { _, it -> it.id }) { chIndex, ch ->
                                PodcastChannelAvatarChip(
                                    title = ch.title,
                                    imageUrl = ch.imageUrl,
                                    isYouTube = ch.sourceType == PodcastSourceType.YOUTUBE,
                                    isAllChip = false,
                                    selected = selectedChannelId == ch.id,
                                    isEditing = isEditingChannels,
                                    canMoveLeft = chIndex > 0,
                                    canMoveRight = chIndex < channels.lastIndex,
                                    onMoveLeft = { onMoveChannel(ch.id, -1) },
                                    onMoveRight = { onMoveChannel(ch.id, 1) },
                                    onClick = {
                                        if (!isEditingChannels) {
                                            onSelectChannel(if (selectedChannelId == ch.id) null else ch.id)
                                        }
                                    },
                                    onDeleteClick = { channelToDelete = ch }
                                )
                            }
                        }
                    }
                }

                // Filter strip (Unplayed only)
                if (channels.isNotEmpty()) item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = unplayedOnly,
                            onClick = onToggleUnplayedOnly,
                            leadingIcon = {
                                Icon(
                                    imageVector = if (unplayedOnly) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.podcasts_unplayed_only),
                                    fontSize = 12.sp,
                                    fontWeight = if (unplayedOnly) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                        if (selectedChannelId != null) {
                            val selectedTitle = channels.find { it.id == selectedChannelId }?.title.orEmpty()
                            if (selectedTitle.isNotBlank()) {
                                FilterChip(
                                    selected = true,
                                    onClick = { onSelectChannel(null) },
                                    label = {
                                        Text(
                                            text = "$selectedTitle ×",
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Empty state or episodes list
            if (channels.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = cardBorder
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Headphones,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.podcasts_empty_title),
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.podcasts_empty_subtitle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onClearError()
                                        onClearPodcastSearch()
                                        initialDiscoverTab = 0
                                        showDiscoverDialog = true
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.podcasts_search_podcast_btn))
                                }
                                OutlinedButton(
                                    onClick = {
                                        onClearError()
                                        onClearPodcastSearch()
                                        initialDiscoverTab = 1
                                        showDiscoverDialog = true
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SmartDisplay,
                                        contentDescription = null,
                                        tint = YouTubeAccentRed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.podcasts_search_yt_btn))
                                }
                            }
                        }
                    }
                }
            } else if (filteredEpisodes.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = cardBorder
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (unplayedOnly) stringResource(R.string.podcasts_all_played_title) else stringResource(R.string.podcasts_no_episodes_title),
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.podcasts_pull_refresh_hint),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (unplayedOnly) {
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(onClick = onToggleUnplayedOnly) {
                                    Text(stringResource(R.string.podcasts_show_all_episodes))
                                }
                            }
                        }
                    }
                }
            } else {
                items(filteredEpisodes, key = { it.id }) { ep ->
                    val isCurrent = playbackState.currentEpisode?.id == ep.id
                    val isPlayingNow = isCurrent && playbackState.isPlaying
                    val isBufferingNow = isCurrent && playbackState.isBuffering
                    val isPlayed = playedEpisodeIds.contains(ep.id)
                    val savedPosMs = if (isCurrent) playbackState.positionMs else (positionsMs[ep.id] ?: 0L)
                    val totalMs = if (isCurrent && playbackState.durationMs > 0L) {
                        playbackState.durationMs
                    } else {
                        ep.durationSeconds * 1000L
                    }

                    PodcastEpisodeCard(
                        episode = ep,
                        cardBorder = cardBorder,
                        isPlaying = isPlayingNow,
                        isBuffering = isBufferingNow,
                        isPlayed = isPlayed,
                        positionMs = savedPosMs,
                        durationMs = totalMs,
                        onPlay = { onPlayEpisode(ep) },
                        onPlayFromStart = { onPlayEpisodeFromStart(ep) },
                        onTogglePlayed = { onToggleEpisodePlayed(ep.id) },
                        onShare = { onShareEpisode(ep) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    if (showDiscoverDialog) {
        DiscoverAndAddPodcastDialog(
            initialTab = initialDiscoverTab,
            subscriptions = subscriptions,
            existingChannels = channels,
            searchResults = podcastSearchResults,
            isSearching = isSearchingPodcasts,
            searchError = podcastSearchError,
            isAdding = isAdding,
            onDismiss = {
                showDiscoverDialog = false
                onClearPodcastSearch()
            },
            onSearch = onSearchPodcasts,
            onClearSearch = onClearPodcastSearch,
            onAddSearchResult = { result ->
                onAddFromSearchResult(result)
            },
            onAddUrl = { url ->
                showDiscoverDialog = false
                onAddChannelUrl(url)
            },
            onConnectFeed = { sub ->
                showDiscoverDialog = false
                onConnectExistingFeed(sub)
            }
        )
    }

    if (showYouTubeSignIn) {
        YouTubeSignInDialog(
            onDismiss = {
                showYouTubeSignIn = false
                youTubeSignedIn = isYouTubeSignedIn()
            },
            onSignedIn = {
                showYouTubeSignIn = false
                youTubeSignedIn = true
            }
        )
    }

    val delCh = channelToDelete
    if (delCh != null) {
        AlertDialog(
            onDismissRequest = { channelToDelete = null },
            title = { Text(stringResource(R.string.podcasts_delete_channel_title), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = stringResource(R.string.podcasts_delete_channel_body, delCh.title),
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        channelToDelete = null
                        onRemoveChannel(delCh.id)
                    }
                ) {
                    Text(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { channelToDelete = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun PodcastAddChannelChip(onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .border(1.dp, MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.podcasts_add_cd),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.common_add),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PodcastChannelAvatarChip(
    title: String,
    imageUrl: String?,
    isYouTube: Boolean,
    isAllChip: Boolean,
    selected: Boolean,
    isEditing: Boolean,
    canMoveLeft: Boolean = false,
    canMoveRight: Boolean = false,
    onMoveLeft: () -> Unit = {},
    onMoveRight: () -> Unit = {},
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val borderColor = when {
        isEditing -> MaterialTheme.colorScheme.error
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .border(if (selected || isEditing) 2.dp else 1.dp, borderColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isAllChip) {
                    Icon(
                        imageVector = Icons.Filled.Headphones,
                        contentDescription = title,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                } else if (!imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                } else {
                    Text(
                        text = title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (!isAllChip) {
                if (isEditing) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error)
                            .clickable(onClick = onDeleteClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.common_delete),
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                } else if (isYouTube) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(YouTubeAccentRed),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "YouTube",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        if (isEditing && !isAllChip) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onMoveLeft,
                    enabled = canMoveLeft,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.ChevronLeft,
                            contentDescription = stringResource(R.string.podcasts_move_left_cd),
                            tint = if (canMoveLeft) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Surface(
                    onClick = onMoveRight,
                    enabled = canMoveRight,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = stringResource(R.string.podcasts_move_right_cd),
                            tint = if (canMoveRight) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PodcastEpisodeCard(
    episode: PodcastEpisode,
    cardBorder: BorderStroke?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isPlayed: Boolean,
    positionMs: Long,
    durationMs: Long,
    onPlay: () -> Unit,
    onPlayFromStart: () -> Unit,
    onTogglePlayed: () -> Unit,
    onShare: () -> Unit
) {
    val isYt = episode.sourceType == PodcastSourceType.YOUTUBE
    val isVideo = isYt || episode.isVideoEnclosure
    var expandedDesc by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (isVideo && !episode.imageUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    AsyncImage(
                        model = episode.imageUrl,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.podcasts_play_in_app_cd),
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Surface(
                        color = if (isYt) YouTubeAccentRed else MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isYt) Icons.Filled.SmartDisplay else Icons.Filled.Videocam,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (isYt) stringResource(R.string.common_youtube) else stringResource(R.string.podcasts_video_badge),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                if (!isVideo) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!episode.imageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = episode.imageUrl,
                                contentDescription = episode.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Headphones,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = episode.channelTitle,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = " · ${formatRelativeTimePl(episode.publishedSeconds)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = episode.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        color = if (isPlayed) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (episode.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = episode.description,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (expandedDesc) 10 else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { expandedDesc = !expandedDesc }
                        )
                    }
                }
            }

            if (!isVideo && positionMs > 1000L && durationMs > 0L) {
                Spacer(modifier = Modifier.height(8.dp))
                val progress = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onPlay,
                    shape = RoundedCornerShape(20.dp),
                    color = if (isPlaying) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isBuffering) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            Icon(
                                imageVector = when {
                                    isPlaying -> Icons.Filled.Pause
                                    isVideo -> Icons.Filled.PlayCircle
                                    else -> Icons.Filled.PlayArrow
                                },
                                contentDescription = null,
                                tint = if (isPlaying) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        val label = when {
                            isBuffering -> stringResource(R.string.common_loading)
                            isPlaying -> stringResource(R.string.common_pause)
                            isVideo -> stringResource(R.string.podcasts_play_video)
                            positionMs > 5000L && durationMs > 0L ->
                                stringResource(R.string.podcasts_resume_left, formatDurationMs((durationMs - positionMs).coerceAtLeast(0L)))
                            episode.durationSeconds > 0L ->
                                stringResource(R.string.podcasts_listen_duration, formatDurationMs(episode.durationSeconds * 1000L))
                            else -> stringResource(R.string.podcasts_listen)
                        }
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isPlaying) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }

                if (positionMs > 5000L || isPlaying) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        onClick = onPlayFromStart,
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Replay,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.podcasts_play_from_start),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                IconButton(
                    onClick = onTogglePlayed,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (isPlayed) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                        contentDescription = if (isPlayed) stringResource(R.string.podcasts_mark_unplayed_cd) else stringResource(R.string.podcasts_mark_played_cd),
                        tint = if (isPlayed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onShare,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = stringResource(R.string.share_episode_chooser),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun DiscoverAndAddPodcastDialog(
    initialTab: Int,
    subscriptions: List<FeedSubscription>,
    existingChannels: List<PodcastChannel>,
    searchResults: List<PodcastSearchResult>,
    isSearching: Boolean,
    searchError: String?,
    isAdding: Boolean,
    onDismiss: () -> Unit,
    onSearch: (query: String, searchYouTube: Boolean) -> Unit,
    onClearSearch: () -> Unit,
    onAddSearchResult: (PodcastSearchResult) -> Unit,
    onAddUrl: (String) -> Unit,
    onConnectFeed: (FeedSubscription) -> Unit
) {
    // 0 = Search Podcasts (RSS/iTunes), 1 = Search YouTube channels, 2 = URL / FreshRSS
    var activeMode by remember(initialTab) { mutableIntStateOf(initialTab) }
    var searchInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }

    val existingFeedUrls = remember(existingChannels) {
        existingChannels.map { it.feedUrl.trim().lowercase() }.toSet()
    }

    val connectableSubs = remember(subscriptions, existingFeedUrls) {
        subscriptions
            .filterNot { existingFeedUrls.contains(it.url.trim().lowercase()) }
            .sortedByDescending { sub ->
                val lower = (sub.url + " " + sub.htmlUrl + " " + sub.title).lowercase()
                when {
                    lower.contains("youtube.com") || lower.contains("youtu.be") -> 3
                    lower.contains("podcast") || lower.contains("anchor.fm") || lower.contains("buzzsprout") ||
                        lower.contains("spreaker") || lower.contains("libsyn") || lower.contains("podbean") ||
                        lower.contains("megaphone") || lower.contains("simplecast") -> 2
                    else -> 1
                }
            }
            .take(12)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.podcasts_discover_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Mode selector chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = activeMode == 0,
                        onClick = {
                            if (activeMode != 0) {
                                activeMode = 0
                                onClearSearch()
                                if (searchInput.isNotBlank()) onSearch(searchInput, false)
                            }
                        },
                        label = { Text(stringResource(R.string.tab_podcasts), fontSize = 12.sp, maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = activeMode == 1,
                        onClick = {
                            if (activeMode != 1) {
                                activeMode = 1
                                onClearSearch()
                                if (searchInput.isNotBlank()) onSearch(searchInput, true)
                            }
                        },
                        label = { Text("YouTube", fontSize = 12.sp, maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = activeMode == 2,
                        onClick = { activeMode = 2 },
                        label = { Text("URL / RSS", fontSize = 12.sp, maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (activeMode == 0 || activeMode == 1) {
                    val isYtMode = activeMode == 1
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = searchInput,
                            onValueChange = { searchInput = it },
                            placeholder = {
                                Text(
                                    text = if (isYtMode) stringResource(R.string.podcasts_search_yt_placeholder) else stringResource(R.string.podcasts_search_pod_placeholder),
                                    fontSize = 13.sp
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (searchInput.isNotBlank()) {
                                        onSearch(searchInput, isYtMode)
                                    }
                                }
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onSearch(searchInput, isYtMode) },
                            enabled = searchInput.isNotBlank() && !isSearching,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = stringResource(R.string.common_search),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (isSearching) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                        }
                    } else if (!searchError.isNullOrBlank()) {
                        Text(
                            text = searchError,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (searchResults.isEmpty()) {
                        Text(
                            text = if (isYtMode) {
                                stringResource(R.string.podcasts_search_yt_hint)
                            } else {
                                stringResource(R.string.podcasts_search_pod_hint)
                            },
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 310.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(searchResults, key = { it.feedUrl }) { item ->
                                val alreadyAdded = existingFeedUrls.contains(item.feedUrl.trim().lowercase())
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(if (isYtMode) CircleShape else RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.surface),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (!item.imageUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = item.imageUrl,
                                                    contentDescription = item.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = if (isYtMode) Icons.Filled.SmartDisplay else Icons.Filled.Headphones,
                                                    contentDescription = null,
                                                    tint = if (isYtMode) YouTubeAccentRed else MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (item.author.isNotBlank()) {
                                                Text(
                                                    text = item.author,
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (item.subtitle.isNotBlank()) {
                                                Text(
                                                    text = item.subtitle,
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        if (alreadyAdded) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = stringResource(R.string.podcasts_added_cd),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        } else {
                                            Button(
                                                onClick = { onAddSearchResult(item) },
                                                enabled = !isAdding,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(stringResource(R.string.common_add), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Mode 2: Manual URL + Existing FreshRSS feeds
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = { Text(stringResource(R.string.podcasts_url_label)) },
                            placeholder = { Text(stringResource(R.string.podcasts_url_placeholder)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = stringResource(R.string.podcasts_url_hint),
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (connectableSubs.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Text(
                                text = stringResource(R.string.podcasts_connect_freshrss),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                connectableSubs.forEach { sub ->
                                    val isYt = sub.url.contains("youtube.com", ignoreCase = true) ||
                                        sub.htmlUrl.contains("youtube.com", ignoreCase = true)
                                    FilterChip(
                                        selected = false,
                                        onClick = { onConnectFeed(sub) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isYt) Icons.Filled.SmartDisplay else Icons.Filled.RssFeed,
                                                contentDescription = null,
                                                tint = if (isYt) YouTubeAccentRed else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = sub.title,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (activeMode == 2) {
                Button(
                    onClick = { onAddUrl(urlInput.trim()) },
                    enabled = urlInput.isNotBlank()
                ) {
                    Text(stringResource(R.string.common_add))
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.common_done))
                }
            }
        },
        dismissButton = {
            if (activeMode == 2) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        }
    )
}

/** What is currently playing: either the podcast audio player or the in-app YouTube/video player. */
data class NowPlayingInfo(
    val episode: PodcastEpisode,
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val errorMessage: String? = null,
    val isVideo: Boolean = false
)

fun buildNowPlaying(
    audio: PodcastPlaybackState,
    youTubeEpisode: PodcastEpisode?,
    youTube: YouTubePlaybackSnapshot
): NowPlayingInfo? {
    if (youTubeEpisode != null) {
        return NowPlayingInfo(
            episode = youTubeEpisode,
            isPlaying = youTube.isPlaying,
            isBuffering = false,
            positionMs = youTube.positionSec * 1000L,
            durationMs = youTube.durationSec * 1000L,
            isVideo = true
        )
    }
    val ep = audio.currentEpisode ?: return null
    return NowPlayingInfo(
        episode = ep,
        isPlaying = audio.isPlaying,
        isBuffering = audio.isBuffering,
        positionMs = audio.positionMs,
        durationMs = audio.durationMs,
        errorMessage = audio.errorMessage
    )
}

@Composable
fun NowPlayingBar(
    info: NowPlayingInfo,
    onOpenFullPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit
) {
    val episode = info.episode

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenFullPlayer)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (info.durationMs > 0L) {
                val progress = (info.positionMs.toFloat() / info.durationMs.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            } else if (info.isBuffering) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    if (!episode.imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = episode.imageUrl,
                            contentDescription = episode.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Headphones,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = episode.title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (!info.errorMessage.isNullOrBlank()) {
                            info.errorMessage
                        } else if (info.isBuffering) {
                            stringResource(R.string.podcasts_buffering)
                        } else {
                            "${episode.channelTitle} · ${formatDurationMs(info.positionMs)}"
                        },
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (!info.errorMessage.isNullOrBlank()) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                IconButton(onClick = onTogglePlayPause) {
                    if (info.isBuffering) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (info.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (info.isPlaying) stringResource(R.string.common_pause) else stringResource(R.string.common_play),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                IconButton(onClick = onStop) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.podcasts_close_player_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/** Shared top bar used by the podcast and YouTube/video players. */
@Composable
private fun PlayerTopBar(
    channelTitle: String,
    isPlayed: Boolean,
    playedContentDescription: String,
    onBack: () -> Unit,
    onTogglePlayed: () -> Unit,
    onShare: () -> Unit
) {
    val isAmoled = LocalThemeMode.current == AppThemeMode.AMOLED
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isAmoled) 0.dp else 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.common_back)
                )
            }
            Text(
                text = channelTitle,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onTogglePlayed) {
                Icon(
                    imageVector = if (isPlayed) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                    contentDescription = playedContentDescription,
                    tint = if (isPlayed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onShare) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = stringResource(R.string.common_share)
                )
            }
        }
    }
}

/** Title + "channel · age" block shared by both players. */
@Composable
private fun PlayerTitleBlock(episode: PodcastEpisode, centered: Boolean) {
    val align = if (centered) TextAlign.Center else TextAlign.Start
    Text(
        text = episode.title,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        textAlign = align,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "${episode.channelTitle} · ${formatRelativeTimePl(episode.publishedSeconds)}",
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
        modifier = Modifier.fillMaxWidth()
    )
}

/** Seek slider, time labels and speed / -10 / play-pause / +30 row shared by both players. */
@Composable
private fun PlayerTransportControls(
    resetKey: Any,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    isBuffering: Boolean,
    playbackSpeed: Float,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onCycleSpeed: () -> Unit
) {
    val totalMs = durationMs.coerceAtLeast(1L)
    var sliderDragPos by remember(resetKey) { mutableStateOf<Float?>(null) }
    val displayPosMs = sliderDragPos?.toLong() ?: positionMs.coerceIn(0L, totalMs)

    Column(modifier = Modifier.fillMaxWidth()) {
            Slider(
                value = displayPosMs.toFloat(),
                onValueChange = { sliderDragPos = it },
                onValueChangeFinished = {
                    sliderDragPos?.let { onSeekTo(it.toLong()) }
                    sliderDragPos = null
                },
                valueRange = 0f..totalMs.toFloat(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDurationMs(displayPosMs),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatDurationMs(durationMs),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onCycleSpeed,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Speed,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${playbackSpeed}x",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                IconButton(
                    onClick = { onSeekBy(-10_000L) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Replay10,
                        contentDescription = stringResource(R.string.podcasts_rewind_10_cd),
                        modifier = Modifier.size(30.dp)
                    )
                }

                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isBuffering) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(28.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) stringResource(R.string.common_pause) else stringResource(R.string.common_play),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { onSeekBy(30_000L) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Forward30,
                        contentDescription = stringResource(R.string.podcasts_forward_30_cd),
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
    }
}

/** Description block shared by both players. */
@Composable
private fun PlayerDescription(header: String, text: String) {
    if (text.isBlank()) return
    Spacer(modifier = Modifier.height(24.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    Spacer(modifier = Modifier.height(14.dp))
    Text(
        text = header,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = text,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth()
    )
}

/** Now-playing widget shown at the top of the Podcasts tab; same player for podcasts and YouTube. */
@Composable
private fun NowPlayingWidget(
    info: NowPlayingInfo?,
    onOpen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (info == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Headphones,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.podcasts_nothing_playing),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Box(modifier = Modifier.clip(RoundedCornerShape(12.dp))) {
                NowPlayingBar(
                    info = info,
                    onOpenFullPlayer = onOpen,
                    onTogglePlayPause = onTogglePlayPause,
                    onStop = onStop
                )
            }
        }
    }
}

private fun isYouTubeSignedIn(): Boolean {
    return try {
        val cookies = CookieManager.getInstance().getCookie("https://www.youtube.com").orEmpty()
        cookies.contains("SAPISID=") || cookies.contains("__Secure-3PSID=")
    } catch (_: Exception) {
        false
    }
}

private fun signOutOfYouTube() {
    try {
        val cm = CookieManager.getInstance()
        cm.removeAllCookies(null)
        cm.flush()
    } catch (_: Exception) {}
}

/** Small row under the widget: YouTube account state (needed so watched videos land in YouTube history). */
@Composable
private fun YouTubeAccountRow(
    signedIn: Boolean,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.SmartDisplay,
            contentDescription = null,
            tint = if (signedIn) YouTubeAccentRed else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(
                if (signedIn) R.string.podcasts_yt_account_signed_in else R.string.podcasts_yt_account_signed_out
            ),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        TextButton(
            onClick = if (signedIn) onSignOut else onSignIn,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                text = stringResource(if (signedIn) R.string.podcasts_yt_sign_out else R.string.podcasts_yt_sign_in),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/** Full-screen Google sign-in inside a WebView; the session cookies are shared with the in-app YouTube players. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubeSignInDialog(onDismiss: () -> Unit, onSignedIn: () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.common_close)
                        )
                    }
                    Text(
                        text = stringResource(R.string.podcasts_yt_sign_in_title),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                }
                Text(
                    text = stringResource(R.string.podcasts_yt_sign_in_hint),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.userAgentString = buildCleanMobileUserAgent(ctx)
                            seedYouTubeConsentCookies(this)
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    val host = try { android.net.Uri.parse(url).host.orEmpty() } catch (_: Exception) { "" }
                                    if (host.endsWith("youtube.com") && isYouTubeSignedIn()) {
                                        CookieManager.getInstance().flush()
                                        onSignedIn()
                                    }
                                }
                            }
                            loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F")
                        }
                    },
                    onRelease = { wv ->
                        try {
                            wv.stopLoading()
                            wv.destroy()
                        } catch (_: Exception) {}
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun FullPodcastPlayerScreen(
    playbackState: PodcastPlaybackState,
    isPlayed: Boolean,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onCycleSpeed: () -> Unit,
    onTogglePlayed: () -> Unit,
    onShare: () -> Unit
) {
    val episode = playbackState.currentEpisode ?: return

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            PlayerTopBar(
                channelTitle = episode.channelTitle,
                isPlayed = isPlayed,
                playedContentDescription = stringResource(R.string.podcasts_played_cd),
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
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (!episode.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = episode.imageUrl,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Headphones,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(72.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            PlayerTitleBlock(episode = episode, centered = true)

            if (!playbackState.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = playbackState.errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            PlayerTransportControls(
                resetKey = episode.id,
                positionMs = playbackState.positionMs,
                durationMs = playbackState.durationMs,
                isPlaying = playbackState.isPlaying,
                isBuffering = playbackState.isBuffering,
                playbackSpeed = playbackState.playbackSpeed,
                onTogglePlayPause = onTogglePlayPause,
                onSeekTo = onSeekTo,
                onSeekBy = onSeekBy,
                onCycleSpeed = onCycleSpeed
            )

            PlayerDescription(
                header = stringResource(R.string.podcasts_episode_desc),
                text = episode.description
            )
        }
    }
}

/**
 * Custom WebView that keeps media playback running when the app moves to the background
 * or the screen is locked by overriding Chromium's window visibility / focus signals.
 */
class BackgroundPlayWebView(context: android.content.Context) : WebView(context) {
    var allowBackgroundPlayback: Boolean = true

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (allowBackgroundPlayback && visibility != View.VISIBLE) {
            super.onWindowVisibilityChanged(View.VISIBLE)
            return
        }
        super.onWindowVisibilityChanged(visibility)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        if (allowBackgroundPlayback && !hasWindowFocus) {
            super.onWindowFocusChanged(true)
            return
        }
        super.onWindowFocusChanged(hasWindowFocus)
    }
}

private val BACKGROUND_VISIBILITY_BYPASS_JS = """
    (function() {
        if (window.__fbBgPatched) return;
        window.__fbBgPatched = true;
        try {
            Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
            Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
            Object.defineProperty(document, 'webkitHidden', { get: function() { return false; }, configurable: true });
            Object.defineProperty(document, 'webkitVisibilityState', { get: function() { return 'visible'; }, configurable: true });
        } catch (_) {}
        var blockEvent = function(e) {
            try {
                e.stopImmediatePropagation();
                e.stopPropagation();
            } catch (_) {}
        };
        ['visibilitychange', 'webkitvisibilitychange', 'pagehide', 'freeze', 'blur'].forEach(function(evt) {
            window.addEventListener(evt, blockEvent, true);
            document.addEventListener(evt, blockEvent, true);
        });
    })();
""".trimIndent()

private fun buildMobileYtBridgeAndCleanupJs(initialStartSeconds: Int): String = """
    (function() {
        try {
            var style = document.getElementById('fb-yt-clean') || document.createElement('style');
            style.id = 'fb-yt-clean';
            style.innerHTML = 'ytm-app-banner, .open-app-button, ytm-pivot-bar-renderer, .mobile-topbar-header-endpoint { display: none !important; }';
            document.head.appendChild(style);
        } catch (_) {}

        window.__fbDesiredStart = $initialStartSeconds;
        window.fbTogglePlay = function() {
            var v = document.querySelector('video');
            if (!v) return;
            if (v.paused) v.play();
            else v.pause();
        };
        window.fbSeekBy = function(sec) {
            var v = document.querySelector('video');
            if (!v) return;
            var next = Math.max(0, (v.currentTime || 0) + sec);
            if (!isNaN(v.duration) && v.duration > 0) next = Math.min(v.duration, next);
            v.currentTime = next;
        };
        window.fbSeekTo = function(sec) {
            var v = document.querySelector('video');
            if (!v) return;
            var next = Math.max(0, sec);
            if (!isNaN(v.duration) && v.duration > 0) next = Math.min(v.duration, next);
            v.currentTime = next;
        };
        window.fbSetRate = function(rate) {
            var v = document.querySelector('video');
            if (!v) return;
            v.playbackRate = rate;
        };
        window.fbGetTime = function() {
            var v = document.querySelector('video');
            if (!v || isNaN(v.currentTime)) return 0;
            return Math.floor(v.currentTime || 0);
        };

        var applyStartSeek = function(v) {
            if (!v || window.__fbStartApplied || window.__fbDesiredStart <= 2) return;
            try {
                if (!isNaN(v.duration) && v.duration > 0 && v.currentTime < window.__fbDesiredStart - 2) {
                    v.currentTime = Math.min(window.__fbDesiredStart, Math.max(0, v.duration - 2));
                    window.__fbStartApplied = true;
                } else if (v.currentTime >= window.__fbDesiredStart - 2) {
                    window.__fbStartApplied = true;
                }
            } catch (_) {}
        };

        var attachVideoListeners = function() {
            var v = document.querySelector('video');
            if (!v) return;
            applyStartSeek(v);
            if (v.__fbHooked) return;
            v.__fbHooked = true;
            v.addEventListener('loadedmetadata', function() { applyStartSeek(v); });
            v.addEventListener('canplay', function() { applyStartSeek(v); });
            v.addEventListener('play', function() {
                applyStartSeek(v);
                if (window.AndroidBridge) window.AndroidBridge.onPlayState(1);
            });
            v.addEventListener('pause', function() {
                if (window.AndroidBridge) {
                    window.AndroidBridge.onPlayState(2);
                    if (!isNaN(v.currentTime) && v.currentTime > 0) {
                        window.AndroidBridge.onTime(Math.floor(v.currentTime));
                    }
                }
            });
            v.addEventListener('ended', function() {
                if (window.AndroidBridge) window.AndroidBridge.onPlayState(0);
            });
            v.addEventListener('timeupdate', function() {
                if (window.AndroidBridge && !isNaN(v.duration) && v.duration > 0 && window.__fbLastDur !== Math.floor(v.duration)) {
                    window.__fbLastDur = Math.floor(v.duration);
                    window.AndroidBridge.onDuration(window.__fbLastDur);
                }
                if (window.AndroidBridge && !isNaN(v.currentTime) && v.currentTime > 0) {
                    var sec = Math.floor(v.currentTime);
                    if (sec !== window.__fbLastReportedSec) {
                        window.__fbLastReportedSec = sec;
                        window.AndroidBridge.onTime(sec);
                    }
                }
            });
            if (!v.paused && window.AndroidBridge) {
                window.AndroidBridge.onPlayState(1);
            }
        };
        attachVideoListeners();
        if (!window.__fbVideoObserver) {
            window.__fbVideoObserver = setInterval(attachVideoListeners, 1000);
        }
    })();
""".trimIndent()

private fun buildCleanMobileUserAgent(context: android.content.Context): String {
    return try {
        val defaultUa = WebSettings.getDefaultUserAgent(context)
        defaultUa
            .replace("; wv)", ")")
            .replace("; wv;", ";")
            .replace("Version/4.0 ", "")
    } catch (_: Exception) {
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
    }
}

private fun seedYouTubeConsentCookies(webView: WebView) {
    try {
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(webView, true)
        val cookies = listOf(
            "SOCS=CAESEwgDEgk2ODE3MTM5MjQaAmVuIAEaBgiA_LyaBg; domain=.youtube.com; path=/; Secure",
            "CONSENT=YES+cb.20230531-07-p0.en+FX+999; domain=.youtube.com; path=/; Secure",
            "PREF=f6=40000000&hl=pl; domain=.youtube.com; path=/; Secure"
        )
        for (c in cookies) {
            cm.setCookie("https://www.youtube.com", c)
            cm.setCookie("https://m.youtube.com", c)
            cm.setCookie("https://www.youtube-nocookie.com", c)
        }
        cm.flush()
    } catch (_: Exception) {}
}

@SuppressLint("SetJavaScriptEnabled")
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
    val appOrigin = "https://com.feedlauncher.app"
    val encodedOrigin = "https%3A%2F%2Fcom.feedlauncher.app"
    val safeStart = startSeconds.coerceAtLeast(0)

    val embedHtml = remember(videoId, useMobileFallback, safeStart) {
        val startParam = if (safeStart > 0) "&start=$safeStart" else ""
        """
        <!DOCTYPE html>
        <html>
        <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            <meta name="referrer" content="strict-origin-when-cross-origin">
            <style>
                html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
                #ytframe { width: 100%; height: 100%; border: 0; display: block; }
            </style>
            <script>
                $BACKGROUND_VISIBILITY_BYPASS_JS
            </script>
        </head>
        <body>
            <iframe
                id="ytframe"
                src="https://www.youtube.com/embed/$videoId?enablejsapi=1&playsinline=1&rel=0&modestbranding=1&fs=1&origin=$encodedOrigin&widget_referrer=$encodedOrigin$startParam"
                referrerpolicy="strict-origin-when-cross-origin"
                allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share; fullscreen"
                allowfullscreen>
            </iframe>
            <script src="https://www.youtube.com/iframe_api"></script>
            <script>
                var ytPlayer = null;
                var __fbLastSec = -1;
                var __fbLastDur = -1;
                var __fbTimer = null;
                function __fbReportTime() {
                    try {
                        if (ytPlayer && ytPlayer.getDuration && window.AndroidBridge) {
                            var d = Math.floor(ytPlayer.getDuration() || 0);
                            if (d > 0 && d !== __fbLastDur) {
                                __fbLastDur = d;
                                window.AndroidBridge.onDuration(d);
                            }
                        }
                        if (ytPlayer && ytPlayer.getCurrentTime && window.AndroidBridge) {
                            var t = Math.floor(ytPlayer.getCurrentTime() || 0);
                            if (t > 0 && t !== __fbLastSec) {
                                __fbLastSec = t;
                                window.AndroidBridge.onTime(t);
                            }
                        }
                    } catch (_) {}
                }
                function onYouTubeIframeAPIReady() {
                    try {
                        ytPlayer = new YT.Player('ytframe', {
                            events: {
                                onReady: function(e) {
                                    try {
                                        if ($safeStart > 0 && e.target.seekTo) {
                                            e.target.seekTo($safeStart, true);
                                        }
                                        e.target.playVideo();
                                    } catch (_) {}
                                    if (!__fbTimer) {
                                        __fbTimer = setInterval(__fbReportTime, 1000);
                                    }
                                },
                                onStateChange: function(e) {
                                    __fbReportTime();
                                    if (window.AndroidBridge) {
                                        window.AndroidBridge.onPlayState(e.data);
                                    }
                                },
                                onError: function(e) {
                                    if (window.AndroidBridge) {
                                        window.AndroidBridge.onError(e.data);
                                    }
                                }
                            }
                        });
                    } catch (_) {}
                }
                window.fbTogglePlay = function() {
                    if (!ytPlayer || !ytPlayer.getPlayerState) return;
                    if (ytPlayer.getPlayerState() === 1) ytPlayer.pauseVideo();
                    else ytPlayer.playVideo();
                };
                window.fbSeekBy = function(sec) {
                    if (!ytPlayer || !ytPlayer.getCurrentTime) return;
                    var t = Math.max(0, ytPlayer.getCurrentTime() + sec);
                    ytPlayer.seekTo(t, true);
                    __fbReportTime();
                };
                window.fbSeekTo = function(sec) {
                    if (!ytPlayer || !ytPlayer.seekTo) return;
                    ytPlayer.seekTo(Math.max(0, sec), true);
                    __fbReportTime();
                };
                window.fbSetRate = function(rate) {
                    if (!ytPlayer || !ytPlayer.setPlaybackRate) return;
                    ytPlayer.setPlaybackRate(rate);
                };
                window.fbGetTime = function() {
                    try {
                        if (ytPlayer && ytPlayer.getCurrentTime) {
                            return Math.floor(ytPlayer.getCurrentTime() || 0);
                        }
                    } catch (_) {}
                    return __fbLastSec > 0 ? __fbLastSec : $safeStart;
                };
            </script>
        </body>
        </html>
        """.trimIndent()
    }

    val boxModifier = if (useMobileFallback) {
        modifier
            .fillMaxWidth()
            .background(Color.Black)
    } else {
        modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black)
    }

    Box(modifier = boxModifier) {
        key(videoId, useMobileFallback) {
            AndroidView(
                factory = { ctx ->
                    val startAtMount = safeStart
                    val mobileBridgeJs = buildMobileYtBridgeAndCleanupJs(startAtMount)
                    BackgroundPlayWebView(ctx).apply {
                        allowBackgroundPlayback = true
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(android.graphics.Color.BLACK)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.setSupportMultipleWindows(false)
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.userAgentString = buildCleanMobileUserAgent(ctx)

                        seedYouTubeConsentCookies(this)

                        addJavascriptInterface(
                            YtPlayerJsBridge(
                                onEmbedError = { code ->
                                    if (code == 101 || code == 150 || code == 152 || code == 153 || code == 5) {
                                        post { onEmbedRestrictedError(code) }
                                    }
                                },
                                onStateChanged = { st ->
                                    post { onPlayStateChanged(st == 1) }
                                },
                                onTimeUpdate = { sec ->
                                    post { onTimeUpdate(sec) }
                                },
                                onDurationUpdate = { sec ->
                                    post { onDurationUpdate(sec) }
                                }
                            ),
                            "AndroidBridge"
                        )

                        webChromeClient = object : WebChromeClient() {
                            override fun getDefaultVideoPoster(): Bitmap {
                                return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                            }

                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                if (view != null && callback != null) {
                                    onEnterFullscreen(view, callback)
                                }
                            }

                            override fun onHideCustomView() {
                                onExitFullscreen()
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val target = request?.url?.toString().orEmpty()
                                val lower = target.lowercase()
                                if (target.isBlank()) return true
                                if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
                                    return true
                                }
                                if (useMobileFallback) {
                                    val allowed = lower.contains("youtube.com") ||
                                        lower.contains("youtu.be") ||
                                        lower.contains("google.com") ||
                                        lower.contains("gstatic.com") ||
                                        lower.contains("googlevideo.com") ||
                                        lower.contains("ytimg.com")
                                    return !allowed
                                }
                                if (lower.contains("youtube.com/embed/") || lower.contains("youtube-nocookie.com/embed/")) {
                                    return false
                                }
                                return true
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                view?.evaluateJavascript(BACKGROUND_VISIBILITY_BYPASS_JS, null)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                view?.evaluateJavascript(BACKGROUND_VISIBILITY_BYPASS_JS, null)
                                if (useMobileFallback && view != null) {
                                    view.evaluateJavascript(mobileBridgeJs, null)
                                }
                            }
                        }

                        if (useMobileFallback) {
                            val mobileUrl = if (startAtMount > 0) {
                                "https://m.youtube.com/watch?v=$videoId&t=${startAtMount}s"
                            } else {
                                "https://m.youtube.com/watch?v=$videoId"
                            }
                            loadUrl(mobileUrl)
                        } else {
                            loadDataWithBaseURL(
                                "$appOrigin/",
                                embedHtml,
                                "text/html",
                                "utf-8",
                                null
                            )
                        }

                        onWebViewReady(this)
                    }
                },
                onRelease = { wv ->
                    try {
                        wv.allowBackgroundPlayback = false
                        wv.onPause()
                        wv.stopLoading()
                        wv.loadUrl("about:blank")
                        wv.removeAllViews()
                        wv.destroy()
                    } catch (_: Exception) {}
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun InAppHtml5VideoPlayerBox(
    videoUrl: String,
    posterUrl: String?,
    onPlayStateChanged: (Boolean) -> Unit,
    onWebViewReady: (WebView) -> Unit,
    onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safePosterAttr = if (!posterUrl.isNullOrBlank()) "poster=\"$posterUrl\"" else ""
    val html = remember(videoUrl, posterUrl) {
        """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0">
            <style>
                html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; display: flex; align-items: center; justify-content: center; }
                video { width: 100%; height: 100%; background: #000; }
            </style>
            <script>
                $BACKGROUND_VISIBILITY_BYPASS_JS
            </script>
        </head>
        <body>
            <video id="fbvid" src="$videoUrl" $safePosterAttr controls autoplay playsinline controlsList="nodownload"></video>
            <script>
                var v = document.getElementById('fbvid');
                if (v) {
                    v.addEventListener('play', function() { if (window.AndroidBridge) window.AndroidBridge.onPlayState(1); });
                    v.addEventListener('pause', function() { if (window.AndroidBridge) window.AndroidBridge.onPlayState(2); });
                    v.addEventListener('ended', function() { if (window.AndroidBridge) window.AndroidBridge.onPlayState(0); });
                }
                window.fbTogglePlay = function() {
                    if (!v) return;
                    if (v.paused) v.play(); else v.pause();
                };
                window.fbSeekBy = function(sec) {
                    if (!v) return;
                    v.currentTime = Math.max(0, (v.currentTime || 0) + sec);
                };
            </script>
        </body>
        </html>
        """.trimIndent()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black)
    ) {
        key(videoUrl) {
            AndroidView(
                factory = { ctx ->
                    BackgroundPlayWebView(ctx).apply {
                        allowBackgroundPlayback = true
                        setBackgroundColor(android.graphics.Color.BLACK)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        addJavascriptInterface(
                            YtPlayerJsBridge(
                                onEmbedError = {},
                                onStateChanged = { st -> post { onPlayStateChanged(st == 1) } }
                            ),
                            "AndroidBridge"
                        )
                        webChromeClient = object : WebChromeClient() {
                            override fun getDefaultVideoPoster(): Bitmap {
                                return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                            }

                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                if (view != null && callback != null) {
                                    onEnterFullscreen(view, callback)
                                }
                            }

                            override fun onHideCustomView() {
                                onExitFullscreen()
                            }
                        }
                        webViewClient = WebViewClient()
                        loadDataWithBaseURL(videoUrl, html, "text/html", "utf-8", null)
                        onWebViewReady(this)
                    }
                },
                onRelease = { wv ->
                    try {
                        wv.allowBackgroundPlayback = false
                        wv.onPause()
                        wv.stopLoading()
                        wv.loadUrl("about:blank")
                        wv.removeAllViews()
                        wv.destroy()
                    } catch (_: Exception) {}
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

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
    val context = LocalContext.current
    val videoId = episode.videoId
    val isYouTube = !videoId.isNullOrBlank()
    val artworkUrl = remember(episode.id, episode.imageUrl, videoId) {
        episode.imageUrl?.takeIf { it.isNotBlank() }
            ?: videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
    }

    var useMobileFallback by remember(episode.id) { mutableStateOf(false) }
    var isVideoPlaying by remember(episode.id) { mutableStateOf(true) }
    var videoSpeed by remember(episode.id) { mutableFloatStateOf(1.0f) }
    var activeWebView by remember(episode.id) { mutableStateOf<WebView?>(null) }
    var embedFallbackNotice by remember(episode.id) { mutableStateOf<String?>(null) }
    var resumeSeconds by remember(episode.id) { mutableIntStateOf(startSeconds) }
    var lastReportedSeconds by remember(episode.id) { mutableIntStateOf(startSeconds) }
    var durationSeconds by remember(episode.id) { mutableIntStateOf(0) }
    var lastSavedSeconds by remember(episode.id) { mutableIntStateOf(startSeconds) }

    val currentOnProgress by rememberUpdatedState(onProgress)
    val saveProgressNow: () -> Unit = {
        lastSavedSeconds = lastReportedSeconds
        currentOnProgress(lastReportedSeconds * 1000L, durationSeconds * 1000L)
    }
    // Same bookkeeping the audio player does: persist position regularly so the card can resume it.
    val handleTimeUpdate: (Int) -> Unit = { sec ->
        lastReportedSeconds = sec
        if (kotlin.math.abs(sec - lastSavedSeconds) >= 5) saveProgressNow()
    }
    LaunchedEffect(isVideoPlaying) {
        if (!isVideoPlaying && lastReportedSeconds > 0) saveProgressNow()
    }

    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val switchPlayerModePreservingTime: (Boolean, String?) -> Unit = { targetMobile, notice ->
        val wv = activeWebView
        if (wv != null) {
            try {
                wv.evaluateJavascript("window.fbGetTime ? window.fbGetTime() : 0;") { raw ->
                    val parsed = raw?.trim()?.trim('"')?.toDoubleOrNull()?.toInt() ?: 0
                    val chosen = maxOf(parsed, lastReportedSeconds)
                    resumeSeconds = chosen
                    embedFallbackNotice = notice
                    useMobileFallback = targetMobile
                }
            } catch (_: Exception) {
                resumeSeconds = lastReportedSeconds
                embedFallbackNotice = notice
                useMobileFallback = targetMobile
            }
        } else {
            resumeSeconds = lastReportedSeconds
            embedFallbackNotice = notice
            useMobileFallback = targetMobile
        }
    }

    // Keep Foreground Service (mediaPlayback + WakeLock + thumbnail + lock screen controls) alive
    LaunchedEffect(episode.id, isVideoPlaying, activeWebView, artworkUrl) {
        PlaybackControllerBridge.register(
            ownerTag = "video_player_${episode.id}",
            onPlayPause = {
                activeWebView?.evaluateJavascript("if(window.fbTogglePlay) window.fbTogglePlay();", null)
            },
            onRewind10 = {
                activeWebView?.evaluateJavascript("if(window.fbSeekBy) window.fbSeekBy(-10);", null)
            },
            onForward30 = {
                activeWebView?.evaluateJavascript("if(window.fbSeekBy) window.fbSeekBy(30);", null)
            },
            onStop = {
                onStop()
            }
        )
        PlaybackForegroundService.startOrUpdate(
            context = context,
            title = episode.title,
            subtitle = episode.channelTitle.ifBlank { "YouTube" },
            isPlaying = isVideoPlaying,
            artworkUrl = artworkUrl
        )
    }

    DisposableEffect(episode.id) {
        onDispose {
            if (lastReportedSeconds > 0) saveProgressNow()
            val tag = "video_player_${episode.id}"
            val wasOwner = PlaybackControllerBridge.activeOwnerTag == tag
            PlaybackControllerBridge.clearIfOwner(tag)
            if (wasOwner) {
                PlaybackForegroundService.stop(context)
            }
        }
    }

    val exitFullscreen: () -> Unit = {
        try {
            fullscreenCallback?.onCustomViewHidden()
        } catch (_: Exception) {}
        fullscreenView = null
        fullscreenCallback = null
    }

    BackHandler(enabled = visible && fullscreenView != null) {
        exitFullscreen()
    }

    // Let the now-playing widget mirror this player's state.
    LaunchedEffect(isVideoPlaying, lastReportedSeconds, durationSeconds) {
        onPlaybackSnapshot(isVideoPlaying, lastReportedSeconds, durationSeconds)
    }
    LaunchedEffect(visible) {
        if (!visible) exitFullscreen()
    }

    // When minimized the player stays composed (so the video keeps playing) but is moved off-screen.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (visible) Modifier else Modifier.offset(x = 5000.dp))
    ) {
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
            if (isYouTube && videoId != null && useMobileFallback) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.podcasts_player_mode_label),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { switchPlayerModePreservingTime(false, null) },
                                    label = { Text(stringResource(R.string.podcasts_mode_light), fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = true,
                                    onClick = {},
                                    label = { Text(stringResource(R.string.podcasts_mode_full_yt), fontSize = 11.sp) }
                                )
                            }
                            if (!embedFallbackNotice.isNullOrBlank()) {
                                Text(
                                    text = embedFallbackNotice.orEmpty(),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    InAppYouTubePlayerBox(
                        videoId = videoId,
                        useMobileFallback = true,
                        startSeconds = resumeSeconds,
                        onTimeUpdate = handleTimeUpdate,
                        onDurationUpdate = { durationSeconds = it },
                        onEmbedRestrictedError = {},
                        onPlayStateChanged = { playing -> isVideoPlaying = playing },
                        onWebViewReady = { wv -> activeWebView = wv },
                        onEnterFullscreen = { view, cb ->
                            fullscreenView = view
                            fullscreenCallback = cb
                        },
                        onExitFullscreen = exitFullscreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                ) {
                    if (isYouTube && videoId != null) {
                        InAppYouTubePlayerBox(
                            videoId = videoId,
                            useMobileFallback = false,
                            startSeconds = resumeSeconds,
                            onTimeUpdate = handleTimeUpdate,
                            onDurationUpdate = { durationSeconds = it },
                            onEmbedRestrictedError = { code ->
                                switchPlayerModePreservingTime(
                                    true,
                                    context.getString(R.string.podcasts_yt_fallback_notice, code)
                                )
                            },
                            onPlayStateChanged = { playing -> isVideoPlaying = playing },
                            onWebViewReady = { wv -> activeWebView = wv },
                            onEnterFullscreen = { view, cb ->
                                fullscreenView = view
                                fullscreenCallback = cb
                            },
                            onExitFullscreen = exitFullscreen
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            PlayerTitleBlock(episode = episode, centered = true)

                            Spacer(modifier = Modifier.height(18.dp))

                            PlayerTransportControls(
                                resetKey = episode.id,
                                positionMs = lastReportedSeconds * 1000L,
                                durationMs = durationSeconds * 1000L,
                                isPlaying = isVideoPlaying,
                                isBuffering = false,
                                playbackSpeed = videoSpeed,
                                onTogglePlayPause = {
                                    activeWebView?.evaluateJavascript("window.fbTogglePlay();", null)
                                },
                                onSeekTo = { ms ->
                                    val sec = (ms / 1000L).toInt()
                                    lastReportedSeconds = sec
                                    activeWebView?.evaluateJavascript("window.fbSeekTo($sec);", null)
                                    saveProgressNow()
                                },
                                onSeekBy = { deltaMs ->
                                    val deltaSec = (deltaMs / 1000L).toInt()
                                    lastReportedSeconds = (lastReportedSeconds + deltaSec).coerceAtLeast(0)
                                    activeWebView?.evaluateJavascript("window.fbSeekBy($deltaSec);", null)
                                },
                                onCycleSpeed = {
                                    val rates = listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
                                    val idx = rates.indexOfFirst { kotlin.math.abs(it - videoSpeed) < 0.05f }
                                    val next = rates[(idx + 1) % rates.size]
                                    videoSpeed = next
                                    activeWebView?.evaluateJavascript("window.fbSetRate($next);", null)
                                }
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.podcasts_player_mode_label),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FilterChip(
                                    selected = true,
                                    onClick = {},
                                    label = { Text(stringResource(R.string.podcasts_mode_light), fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { switchPlayerModePreservingTime(true, null) },
                                    label = { Text(stringResource(R.string.podcasts_mode_full_yt), fontSize = 11.sp) }
                                )
                            }

                            PlayerDescription(
                                header = stringResource(R.string.podcasts_episode_desc),
                                text = episode.description
                            )
                        }
                    } else if (!episode.videoUrl.isNullOrBlank()) {
                        InAppHtml5VideoPlayerBox(
                            videoUrl = episode.videoUrl,
                            posterUrl = episode.imageUrl,
                            onPlayStateChanged = { playing -> isVideoPlaying = playing },
                            onWebViewReady = { wv -> activeWebView = wv },
                            onEnterFullscreen = { view, cb ->
                                fullscreenView = view
                                fullscreenCallback = cb
                            },
                            onExitFullscreen = exitFullscreen
                        )
                    }

                    if (!(isYouTube && videoId != null)) Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = episode.title,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            lineHeight = 24.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "${episode.channelTitle} · ${formatRelativeTimePl(episode.publishedSeconds)}",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (episode.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.podcasts_desc_header),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = episode.description,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        val fsView = fullscreenView
        if (fsView != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            (fsView.parent as? ViewGroup)?.removeView(fsView)
                            addView(
                                fsView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}
