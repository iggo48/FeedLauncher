package com.feedlauncher.app.ui.screens

import com.feedlauncher.app.ui.theme.safeTopPadding
import com.feedlauncher.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import com.feedlauncher.app.ui.theme.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.feedlauncher.app.data.AppThemeMode
import com.feedlauncher.app.data.Article
import com.feedlauncher.app.ui.theme.LocalThemeMode
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import com.feedlauncher.app.data.ReaderBlock
import android.webkit.WebView
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.feedlauncher.app.service.PlaybackControllerBridge
import com.feedlauncher.app.service.PlaybackForegroundService
import com.feedlauncher.app.util.PodcastParser
import com.feedlauncher.app.util.ArticleExtractor

@Composable
fun ReaderScreen(
    article: Article,
    extractedHtml: String?,
    isExtracting: Boolean,
    extractError: String?,
    showFullText: Boolean,
    onToggleFullText: () -> Unit,
    onRetryExtract: () -> Unit,
    onBack: () -> Unit,
    onToggleSave: () -> Unit,
    onShare: () -> Unit,
    onOpenOriginal: () -> Unit
) {
    val activeHtml = if (showFullText && !extractedHtml.isNullOrBlank()) {
        extractedHtml
    } else {
        article.htmlContent
    }
    val isShowingFull = showFullText && !extractedHtml.isNullOrBlank()

    val blocks = remember(article.id, activeHtml) {
        ArticleExtractor.parseHtmlToBlocks(
            html = activeHtml,
            baseUrl = article.link,
            heroImageUrl = article.imageUrl,
            articleTitle = article.title,
            fallbackLead = if (isShowingFull) article.snippet else ""
        )
    }

    val isAmoled = LocalThemeMode.current == AppThemeMode.AMOLED
    val readerContext = LocalContext.current
    val ytVideoId = remember(article.link) { PodcastParser.extractYouTubeVideoId(article.link) }
    val readerArtworkUrl = remember(article.id, article.imageUrl, ytVideoId) {
        article.imageUrl?.takeIf { it.isNotBlank() }
            ?: ytVideoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
    }
    var useYtMobileInReader by remember(article.id) { mutableStateOf(false) }
    var readerYtPlaying by remember(article.id) { mutableStateOf(false) }
    var readerYtWebView by remember(article.id) { mutableStateOf<WebView?>(null) }
    var readerYtResumeSec by remember(article.id) { mutableIntStateOf(0) }
    var readerYtLastSec by remember(article.id) { mutableIntStateOf(0) }

    LaunchedEffect(article.id, ytVideoId, readerYtPlaying, readerYtWebView, readerArtworkUrl) {
        if (!ytVideoId.isNullOrBlank() && readerYtPlaying) {
            PlaybackControllerBridge.register(
                ownerTag = "reader_yt_${article.id}",
                onPlayPause = {
                    readerYtWebView?.evaluateJavascript("if(window.fbTogglePlay) window.fbTogglePlay();", null)
                },
                onRewind10 = {
                    readerYtWebView?.evaluateJavascript("if(window.fbSeekBy) window.fbSeekBy(-10);", null)
                },
                onForward30 = {
                    readerYtWebView?.evaluateJavascript("if(window.fbSeekBy) window.fbSeekBy(30);", null)
                },
                onStop = {
                    onBack()
                }
            )
            PlaybackForegroundService.startOrUpdate(
                context = readerContext,
                title = article.title,
                subtitle = article.sourceTitle.ifBlank { "YouTube" },
                isPlaying = true,
                artworkUrl = readerArtworkUrl
            )
        } else if (!ytVideoId.isNullOrBlank() && PlaybackControllerBridge.activeOwnerTag == "reader_yt_${article.id}") {
            PlaybackForegroundService.startOrUpdate(
                context = readerContext,
                title = article.title,
                subtitle = article.sourceTitle.ifBlank { "YouTube" },
                isPlaying = false,
                artworkUrl = readerArtworkUrl
            )
        }
    }

    DisposableEffect(article.id) {
        onDispose {
            val tag = "reader_yt_${article.id}"
            val wasOwner = PlaybackControllerBridge.activeOwnerTag == tag
            PlaybackControllerBridge.clearIfOwner(tag)
            if (wasOwner) {
                PlaybackForegroundService.stop(readerContext)
            }
        }
    }
    var readerFsView by remember { mutableStateOf<View?>(null) }
    var readerFsCb by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val exitReaderFullscreen: () -> Unit = {
        try { readerFsCb?.onCustomViewHidden() } catch (_: Exception) {}
        readerFsView = null
        readerFsCb = null
    }

    BackHandler(enabled = readerFsView != null) {
        exitReaderFullscreen()
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (isAmoled) 0.dp else 2.dp
            ) {
                Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .safeTopPadding()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = article.sourceTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (article.domain.isNotBlank()) {
                            Text(
                                text = article.domain,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (article.link.isNotBlank()) {
                        FilterChip(
                            selected = isShowingFull,
                            onClick = onToggleFullText,
                            enabled = !isExtracting,
                            label = {
                                Text(
                                    text = if (isShowingFull) stringResource(R.string.reader_full_article) else stringResource(R.string.reader_rss_version),
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isShowingFull) Icons.AutoMirrored.Filled.Article else Icons.Filled.RssFeed,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }

                    IconButton(onClick = onOpenOriginal) {
                        Icon(
                            imageVector = Icons.Filled.OpenInBrowser,
                            contentDescription = stringResource(R.string.common_open_in_browser)
                        )
                    }
                }
                if (isAmoled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (isAmoled) 0.dp else 6.dp
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onToggleSave) {
                            Icon(
                                imageVector = if (article.isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = stringResource(R.string.common_save),
                                tint = if (article.isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onShare) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = stringResource(R.string.common_share),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onOpenOriginal,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.OpenInBrowser,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.reader_original), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        SelectionContainer {
            val readerScrollState = rememberScrollState()
            Box(modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = 840.dp)
                        .fillMaxSize()
                        .verticalScroll(readerScrollState)
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = article.title,
                        fontSize = 23.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
    
                    Spacer(modifier = Modifier.height(10.dp))
    
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SourceAvatar(
                            title = article.sourceTitle,
                            iconUrl = article.sourceIconUrl,
                            domain = article.domain,
                            sizeDp = 32
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = buildString {
                                    append(article.sourceTitle)
                                    if (!article.author.isNullOrBlank() && article.author != article.sourceTitle) {
                                        append(" · ")
                                        append(article.author)
                                    }
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = formatRelativeTimePl(article.publishedSeconds),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
    
                    // Status banner when extracting full article from web page
                    if (isExtracting) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.reader_extracting),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else if (!extractError.isNullOrBlank() && extractedHtml.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = extractError,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onRetryExtract) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.common_retry), fontSize = 12.sp)
                            }
                        }
                    }
    
                    if (!ytVideoId.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        InAppYouTubePlayerBox(
                            videoId = ytVideoId,
                            useMobileFallback = useYtMobileInReader,
                            startSeconds = readerYtResumeSec,
                            onTimeUpdate = { sec -> readerYtLastSec = sec },
                            onEmbedRestrictedError = { _ ->
                                readerYtResumeSec = readerYtLastSec
                                useYtMobileInReader = true
                            },
                            onPlayStateChanged = { playing -> readerYtPlaying = playing },
                            onWebViewReady = { wv -> readerYtWebView = wv },
                            onEnterFullscreen = { v, cb ->
                                readerFsView = v
                                readerFsCb = cb
                            },
                            onExitFullscreen = exitReaderFullscreen,
                            modifier = (if (useYtMobileInReader) Modifier.height(380.dp) else Modifier)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else if (!article.imageUrl.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        AsyncImage(
                            model = article.imageUrl,
                            contentDescription = article.title,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                    }
    
                    Spacer(modifier = Modifier.height(18.dp))
    
                    if (blocks.isEmpty()) {
                        Text(
                            text = article.snippet.ifBlank { stringResource(R.string.reader_no_content_fallback) },
                            fontSize = 16.sp,
                            lineHeight = 25.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        blocks.forEach { block ->
                            when (block) {
                                is ReaderBlock.Heading -> {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = block.text,
                                        fontSize = 19.sp,
                                        lineHeight = 26.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                is ReaderBlock.Paragraph -> {
                                    Text(
                                        text = block.text,
                                        fontSize = 16.sp,
                                        lineHeight = 25.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                }
                                is ReaderBlock.Quote -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                            .padding(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(40.dp)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = block.text,
                                            fontSize = 15.sp,
                                            lineHeight = 23.sp,
                                            fontStyle = FontStyle.Italic,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                is ReaderBlock.Image -> {
                                    AsyncImage(
                                        model = block.url,
                                        contentDescription = block.caption,
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                }
                            }
                        }
                    }
    
                    // Bottom action button when still viewing short RSS snippet
                    if (!isShowingFull && !isExtracting && article.link.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onRetryExtract,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Article,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.reader_fetch_full_button), fontWeight = FontWeight.SemiBold)
                        }
                    }
    
                    Spacer(modifier = Modifier.height(24.dp))
                }
                PlatformVerticalScrollbar(
                    state = readerScrollState,
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 2.dp)
                )
            }
        }
    }

        val fsView = readerFsView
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
