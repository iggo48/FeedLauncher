package com.feedlauncher.app.ui.screens

import com.feedlauncher.app.ui.theme.safeTopPadding
import com.feedlauncher.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import com.feedlauncher.app.ui.theme.LocalWindowWidth
import com.feedlauncher.app.ui.theme.RoundedCornerShape
import com.feedlauncher.app.ui.theme.isWideWindow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Brightness2
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerEventPass
import kotlin.math.roundToInt
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feedlauncher.app.data.AppThemeMode
import com.feedlauncher.app.data.BoardType
import com.feedlauncher.app.data.TabBarPosition
import com.feedlauncher.app.data.TabBarVisibility
import com.feedlauncher.app.data.Article
import com.feedlauncher.app.data.FeedCategory
import com.feedlauncher.app.data.FeedSubscription
import com.feedlauncher.app.data.FreshRssClient
import com.feedlauncher.app.data.MainTab
import com.feedlauncher.app.data.PodcastEpisode
import com.feedlauncher.app.data.PreferencesStore
import com.feedlauncher.app.data.PodcastSearchResult
import com.feedlauncher.app.data.Recipe
import com.feedlauncher.app.ui.FeedLauncherUiState
import com.feedlauncher.app.ui.theme.BrandAccentLight
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainFeedScreen(
    state: FeedLauncherUiState,
    onSelectTab: (MainTab) -> Unit,
    onOpenMenu: () -> Unit,
    onSelectStreamFilter: (String, String) -> Unit,
    onToggleUnreadOnly: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCycleTheme: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleDefaultFullArticle: () -> Unit,
    onOpenArticle: (Article) -> Unit,
    onToggleSave: (Article) -> Unit,
    onToggleRead: (Article) -> Unit,
    onShareArticle: (Article) -> Unit,
    onAddFeed: (String, String?) -> Unit,
    onCreateCategory: (String, Set<String>) -> Unit,
    onRenameCategory: (FeedCategory, String) -> Unit,
    onDeleteCategory: (FeedCategory) -> Unit,
    onAssignFeedCategory: (FeedSubscription, String?) -> Unit,
    onDeleteFeed: (FeedSubscription) -> Unit = {},
    onMoveSubscription: (String, Int) -> Unit = { _, _ -> },
    onMarkAllRead: () -> Unit,
    onLogout: () -> Unit,
    onClearStatusMessage: () -> Unit,
    onScrapeRecipe: (boardId: String, url: String) -> Unit,
    onClearRecipeError: () -> Unit,
    onOpenRecipe: (Recipe) -> Unit,
    onDeleteRecipe: (String) -> Unit,
    onSelectBoardFilter: (String?) -> Unit,
    onCreateSavedBoard: (String, BoardType) -> Unit,
    onRenameSavedBoard: (String, String) -> Unit,
    onDeleteSavedBoard: (String) -> Unit,
    onRemoveSavedArticle: (String) -> Unit,
    onRestoreBackup: () -> Unit = {},
    onSelectPodcastChannel: (String?) -> Unit = {},
    onTogglePodcastUnplayedOnly: () -> Unit = {},
    onSearchPodcasts: (String, Boolean) -> Unit = { _, _ -> },
    onClearPodcastSearch: () -> Unit = {},
    onAddPodcastFromSearchResult: (PodcastSearchResult) -> Unit = {},
    onAddPodcastUrl: (String) -> Unit = {},
    onConnectFeedAsPodcast: (FeedSubscription) -> Unit = {},
    onRemovePodcastChannel: (String) -> Unit = {},
    onMovePodcastChannel: (String, Int) -> Unit = { _, _ -> },
    onRefreshPodcasts: () -> Unit = {},
    onClearPodcastError: () -> Unit = {},
    onPlayPodcastEpisode: (PodcastEpisode) -> Unit = {},
    onPlayPodcastEpisodeFromStart: (PodcastEpisode) -> Unit = {},
    onTogglePodcastEpisodePlayed: (String) -> Unit = {},
    onSharePodcastEpisode: (PodcastEpisode) -> Unit = {},
    onOpenExternalUrl: (String) -> Unit = {},
    onOpenFullAudioPlayer: () -> Unit = {},
    onToggleAudioPlayPause: () -> Unit = {},
    onStopAudioPlayback: () -> Unit = {},
    onShowYouTubePlayer: () -> Unit = {},
    onToggleYouTubePlayPause: () -> Unit = {},
    onStopYouTube: () -> Unit = {},
    onLaunchGame: (com.feedlauncher.app.data.GameEntry) -> Unit = {},
    onLaunchRom: (com.feedlauncher.app.data.RomEntry) -> Unit = {},
    onRefreshGames: () -> Unit = {},
    onClockSettingsChanged: () -> Unit = {},
    onOpenWeather: () -> Unit = {},
    onToggleFavoriteApp: (String) -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val feedListState = rememberLazyStaggeredGridState()
    val coroutineScope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }

    val tabs = state.visibleTabs
    val initialPage = tabs.indexOf(state.currentTab).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { tabs.size })

    // Sync external tab changes -> smooth pager slide
    LaunchedEffect(state.currentTab, tabs) {
        val targetIdx = tabs.indexOf(state.currentTab).coerceAtLeast(0)
        if (pagerState.currentPage != targetIdx) {
            pagerState.animateScrollToPage(targetIdx)
        }
    }

    // Sync user swipe / settled pager page -> ViewModel tab state
    LaunchedEffect(pagerState.settledPage) {
        val pageTab = tabs.getOrElse(pagerState.settledPage) { MainTab.HOME }
        if (state.currentTab != pageTab) {
            onSelectTab(pageTab)
        }
    }

    var lastScrolledStreamId by remember { mutableStateOf(state.selectedStreamId) }
    var lastScrolledUnreadOnly by remember { mutableStateOf(state.unreadOnly) }
    LaunchedEffect(state.selectedStreamId, state.unreadOnly) {
        if (state.selectedStreamId != lastScrolledStreamId || state.unreadOnly != lastScrolledUnreadOnly) {
            lastScrolledStreamId = state.selectedStreamId
            lastScrolledUnreadOnly = state.unreadOnly
            feedListState.scrollToItem(0)
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearStatusMessage()
        }
    }

    val displayedArticles = remember(state.articles, state.unreadOnly, state.searchQuery) {
        val base = if (state.unreadOnly) {
            state.articles.filter { !it.isRead }
        } else {
            state.articles
        }
        val q = state.searchQuery.trim()
        if (q.isBlank()) {
            base
        } else {
            base.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.snippet.contains(q, ignoreCase = true) ||
                    it.sourceTitle.contains(q, ignoreCase = true)
            }
        }
    }

    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val prefs = remember(context) { PreferencesStore(context) }

    // Active wallpaper ambient colors (shared across bordering tabs & top tab bar glow)
    var ambientPalette by remember(colorScheme) {
        mutableStateOf(resolveBuiltInAmbientPalette(prefs.getClockWallpaperId(), colorScheme))
    }
    LaunchedEffect(colorScheme, state.clockSettingsSyncNonce) {
        val wpId = prefs.getClockWallpaperId()
        val fallback = resolveBuiltInAmbientPalette(wpId, colorScheme)
        ambientPalette = if (wpId == "custom") {
            extractCustomWallpaperAmbientPalette(prefs.getClockCustomWallpaperPath(), fallback)
        } else {
            fallback
        }
    }

    val activeTab = tabs.getOrElse(pagerState.currentPage) { state.currentTab }
    val homePageIndex = remember(tabs) { tabs.indexOf(MainTab.HOME) }
    // The pages directly left / right of Home pick up the wallpaper's edge glow (names kept from the old fixed layout)
    val podcastsPageIndex = remember(tabs) { if (homePageIndex > 0) homePageIndex - 1 else -1 }
    val recipesPageIndex = remember(tabs) { if (homePageIndex in 0 until tabs.lastIndex) homePageIndex + 1 else -1 }

    // Clean theme: the tab bar is always solid - no see-through bar, scrim or wallpaper glow over Home.
    val cleanTheme = true     // the clean layout is the base of every theme (white / dark / black)

    val homeProgress by remember(homePageIndex) {
        derivedStateOf {
            if (homePageIndex < 0) {
                0f
            } else {
                val currentPos = pagerState.currentPage + pagerState.currentPageOffsetFraction
                (1f - kotlin.math.abs(currentPos - homePageIndex)).coerceIn(0f, 1f)
            }
        }
    }

    val barBlend = if (cleanTheme) 0f else homeProgress

    // Separate weights for the two tabs bordering Home:
    // Podcasts (left of Home) -> right-edge glow matching Home's left edge
    // Recipes (right of Home) -> left-edge glow matching Home's right edge
    val podcastsWeight by remember(podcastsPageIndex, cleanTheme) {
        derivedStateOf {
            if (cleanTheme || podcastsPageIndex < 0) 0f else {
                val currentPos = pagerState.currentPage + pagerState.currentPageOffsetFraction
                (1f - kotlin.math.abs(currentPos - podcastsPageIndex)).coerceIn(0f, 1f)
            }
        }
    }
    val recipesWeight by remember(recipesPageIndex, cleanTheme) {
        derivedStateOf {
            if (cleanTheme || recipesPageIndex < 0) 0f else {
                val currentPos = pagerState.currentPage + pagerState.currentPageOffsetFraction
                (1f - kotlin.math.abs(currentPos - recipesPageIndex)).coerceIn(0f, 1f)
            }
        }
    }

    // Auto-hide top tab bar shortly after switching to Home; reveal on tap, swipe down, or horizontal swipe
    var homeControlsVisible by remember { mutableStateOf(false) }
    var isHomeTabBarVisible by remember { mutableStateOf(true) }
    var isHomeAppDrawerOpen by remember { mutableStateOf(false) }
    var homeBarRevealNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.homePressNonce) {
        if (state.homePressNonce > 0) {
            homeControlsVisible = false
            isHomeAppDrawerOpen = false
            isHomeTabBarVisible = true
            homeBarRevealNonce++
        }
    }

    // Auto-hide mode hides the tab bar on every tab: it shows for a moment after arriving on a tab, while swiping between
    // tabs and whenever the pointer touches the bar or its screen edge, then hides again.
    val autoHide = state.tabBarVisibility == TabBarVisibility.AUTO
    // A genuine swipe between tabs (not the tiny sideways nudge a touchpad adds while scrolling a list)
    val isSwipingTabs by remember {
        derivedStateOf { pagerState.isScrollInProgress && kotlin.math.abs(pagerState.currentPageOffsetFraction) > 0.08f }
    }
    LaunchedEffect(activeTab, isHomeAppDrawerOpen, isSwipingTabs, homeControlsVisible, homeBarRevealNonce, autoHide) {
        if (activeTab != MainTab.HOME) {
            homeControlsVisible = false
            isHomeAppDrawerOpen = false
        }
        if (isHomeAppDrawerOpen) {
            isHomeTabBarVisible = false
        } else if (isSwipingTabs) {
            isHomeTabBarVisible = true
        } else if (activeTab == MainTab.HOME && homeControlsVisible) {
            isHomeTabBarVisible = true
        } else if (activeTab != MainTab.HOME && !autoHide) {
            isHomeTabBarVisible = true
        } else {
            isHomeTabBarVisible = true
            delay(2200L)
            isHomeTabBarVisible = false
        }
    }

    // Pointer activity over the bar / its edge wakes the bar (throttled so it does not restart the timer every frame)
    val lastBarPing = remember { longArrayOf(0L) }
    val pingBar: () -> Unit = {
        val now = System.currentTimeMillis()
        if (now - lastBarPing[0] > 500L) {
            lastBarPing[0] = now
            homeBarRevealNonce++
        }
    }

    val shouldShowTopBar = when {
        isHomeAppDrawerOpen -> false
        state.tabBarVisibility == TabBarVisibility.NEVER -> false
        state.tabBarVisibility == TabBarVisibility.ALWAYS -> true
        isSwipingTabs -> true
        else -> isHomeTabBarVisible || homeControlsVisible
    }
    val topBarVisibility by animateFloatAsState(
        targetValue = if (shouldShowTopBar) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "homeTopBarVisibility"
    )

    val isYouTubeActive = state.openYouTubeEpisode != null
    val nowPlaying = buildNowPlaying(state.playbackState, state.openYouTubeEpisode, state.youTubePlayback)
    val openNowPlaying: () -> Unit = { if (isYouTubeActive) onShowYouTubePlayer() else onOpenFullAudioPlayer() }
    val toggleNowPlaying: () -> Unit = { if (isYouTubeActive) onToggleYouTubePlayPause() else onToggleAudioPlayPause() }
    val stopNowPlaying: () -> Unit = { if (isYouTubeActive) onStopYouTube() else onStopAudioPlayback() }

    val tabPosition = state.tabBarPosition
    // Bigger tab bar on wide windows (desktop, tablets, landscape)
    val barScale = if (LocalWindowWidth.current.isWideWindow) 1.3f else 1f

    // The five primary tabs, shared by the top / bottom bars and the side rails.
    @Composable
    fun NavTabItems(itemModifier: Modifier, indicator: PillIndicatorState? = null) {
        tabs.forEach { tab ->
            val (selectedIcon, unselectedIcon, labelRes) = when (tab) {
                MainTab.FEED -> Triple(Icons.Filled.RssFeed, Icons.Filled.RssFeed, R.string.tab_rss)
                MainTab.DISC -> Triple(Icons.Filled.Album, Icons.Outlined.Album, R.string.tab_disc)
                MainTab.PODCASTS -> Triple(Icons.Filled.Headphones, Icons.Outlined.Headphones, R.string.tab_podcasts)
                MainTab.HOME -> Triple(Icons.Filled.Home, Icons.Outlined.Home, R.string.tab_home)
                MainTab.SAVED -> Triple(Icons.Filled.Bookmark, Icons.Filled.BookmarkBorder, R.string.tab_saved)
                MainTab.GAMES -> Triple(Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports, R.string.tab_games)
            }
            FbTabItem(
                selected = activeTab == tab,
                selectedIcon = selectedIcon,
                unselectedIcon = unselectedIcon,
                contentDescription = stringResource(labelRes),
                label = if (state.showTabLabels) stringResource(labelRes) else null,
                wallpaperBlend = barBlend,
                pill = cleanTheme,
                scale = barScale,
                onHighlightBounds = indicator?.let { ind -> { r: Rect -> ind.bounds[tab] = r } },
                onClick = {
                    if (!shouldShowTopBar) return@FbTabItem
                    if (activeTab == tab) {
                        if (tab == MainTab.FEED) {
                            coroutineScope.launch { feedListState.animateScrollToItem(0) }
                        }
                    } else {
                        onSelectTab(tab)
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(tabs.indexOf(tab))
                        }
                    }
                },
                modifier = itemModifier
            )
        }
    }

    // Clean theme: a floating capsule that holds the tabs (horizontal for top / bottom, vertical for the side rails).
    @Composable
    fun PillBar(vertical: Boolean, modifier: Modifier = Modifier) {
        val indicator = remember { PillIndicatorState() }
        val target = indicator.bounds[activeTab]?.let { r -> indicator.container?.let { c -> r.translate(-c.left, -c.top) } }
        val rect = rememberSlidingRect(target)
        val density = androidx.compose.ui.platform.LocalDensity.current
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = modifier
        ) {
            Box(modifier = Modifier.onGloballyPositioned { indicator.container = it.boundsInWindow() }) {
                // the coloured highlight: one capsule that glides to the active tab
                if (rect != null) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                            .size(with(density) { rect.width.toDp() }, with(density) { rect.height.toDp() })
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
                if (vertical) {
                    Column(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        NavTabItems(Modifier.width(56.dp * barScale).height((if (state.showTabLabels) 58.dp else 46.dp) * barScale), indicator)
                    }
                } else {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NavTabItems(Modifier.weight(1f).height((if (state.showTabLabels) 58.dp else 46.dp) * barScale), indicator)
                    }
                }
            }
        }
    }

    // Tab bar styling for the bottom bar and side rails: opaque on normal tabs, a dark scrim over the Home wallpaper.
    val sideBarBackground = Modifier
        .background(MaterialTheme.colorScheme.surface.copy(alpha = (1f - barBlend).coerceIn(0f, 1f)))
        .background(Color.Black.copy(alpha = 0.40f * barBlend))

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            // (Playback lives in the Podcasts-tab widget and a pill on Home - there is no player bar.)
            if (tabPosition == TabBarPosition.BOTTOM && cleanTheme) {
                Box(
                    modifier = Modifier
                        .slideCollapse(fromTop = false) { topBarVisibility }
                        .onPointerActivity(pingBar)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PillBar(vertical = false, modifier = Modifier.widthIn(max = 480.dp * barScale).fillMaxWidth())
                }
            } else if (tabPosition == TabBarPosition.BOTTOM) {
                Column(
                    modifier = sideBarBackground
                        .onPointerActivity(pingBar)
                        .navigationBarsPadding()
                        .graphicsLayer { alpha = topBarVisibility }
                        .height(((if (state.showTabLabels) 80f else 64f) * barScale * topBarVisibility).dp + (1f * topBarVisibility).dp)
                        .clipToBounds()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .widthIn(max = 560.dp * barScale)
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NavTabItems(Modifier.weight(1f))
                    }
                }
            }
        },
        topBar = {
            val isAmoled = state.themeMode == AppThemeMode.AMOLED
            val solidTopAlpha = (1f - barBlend).coerceIn(0f, 1f)
            val anyBorderGlow = maxOf(podcastsWeight, recipesWeight)

            // Subtle directional glow strictly on the edge touching Home (~22% width)
            val podRightTopColor = lerp(ambientPalette.leftEdge.top, ambientPalette.leftEdge.upperMid, 0.30f)
            val recLeftTopColor = lerp(ambientPalette.rightEdge.top, ambientPalette.rightEdge.upperMid, 0.30f)

            val topBarBgModifier = Modifier
                .background(MaterialTheme.colorScheme.surface.copy(alpha = solidTopAlpha))
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.74f to Color.Transparent,
                            0.84f to podRightTopColor.copy(alpha = 0.14f * podcastsWeight),
                            0.93f to podRightTopColor.copy(alpha = 0.34f * podcastsWeight),
                            1.00f to podRightTopColor.copy(alpha = 0.62f * podcastsWeight)
                        )
                    )
                )
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to recLeftTopColor.copy(alpha = 0.62f * recipesWeight),
                            0.07f to recLeftTopColor.copy(alpha = 0.34f * recipesWeight),
                            0.16f to recLeftTopColor.copy(alpha = 0.14f * recipesWeight),
                            0.26f to Color.Transparent,
                            1.00f to Color.Transparent
                        )
                    )
                )
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.52f * barBlend),
                            Color.Black.copy(alpha = 0.24f * barBlend),
                            Color.Transparent
                        )
                    )
                )

            val baseDividerColor = lerp(
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                Color.White.copy(alpha = 0.16f),
                barBlend
            )
            val dividerLeftColor = lerp(baseDividerColor, recLeftTopColor.copy(alpha = 0.85f), recipesWeight)
            val dividerRightColor = lerp(baseDividerColor, podRightTopColor.copy(alpha = 0.85f), podcastsWeight)

            if (tabPosition == TabBarPosition.TOP && cleanTheme) {
                Box(
                    modifier = Modifier
                        .slideCollapse(fromTop = true) { topBarVisibility }
                        .onPointerActivity(pingBar)
                        .fillMaxWidth()
                        .safeTopPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PillBar(vertical = false, modifier = Modifier.widthIn(max = 480.dp * barScale).fillMaxWidth())
                }
            } else if (tabPosition == TabBarPosition.TOP) {
                Surface(
                    color = Color.Transparent,
                    shadowElevation = if (isAmoled || cleanTheme || homeProgress > 0.05f || anyBorderGlow > 0.05f) 0.dp else 2.dp,
                    modifier = Modifier
                        .slideCollapse(fromTop = true) { topBarVisibility }
                        .onPointerActivity(pingBar)
                ) {
                    Column(
                        modifier = topBarBgModifier.safeTopPadding()
                    ) {
                        // 5 centered primary navigation tabs:
                        // RSS (leftmost) | Podcasty | Home (center) | Przepisy | Zapisane (rightmost)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NavTabItems(Modifier.weight(1f))
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colorStops = arrayOf(
                                            0.00f to dividerLeftColor,
                                            0.24f to baseDividerColor,
                                            0.76f to baseDividerColor,
                                            1.00f to dividerRightColor
                                        )
                                    )
                                )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        // Side tab panel: only the panel slides in (over the content); the page keeps the full screen width.
        @Composable
        fun BoxScope.SideRail(fromStart: Boolean) {
            Box(
                modifier = Modifier
                    .align(if (fromStart) Alignment.CenterStart else Alignment.CenterEnd)
                    .onPointerActivity(pingBar)
                    .padding(innerPadding)
                    .padding(horizontal = 8.dp)
                    .graphicsLayer {
                        alpha = topBarVisibility
                        val travel = size.width + 16.dp.toPx()
                        translationX = (if (fromStart) -travel else travel) * (1f - topBarVisibility)
                    }
            ) {
                if (cleanTheme) {
                    PillBar(vertical = true)
                } else {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .then(sideBarBackground)
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        NavTabItems(Modifier.width(60.dp * barScale).height((if (state.showTabLabels) 72.dp else 60.dp) * barScale))
                    }
                }
            }
        }

        // Pages next to Home get the wallpaper's edge glow on the side facing Home; the other pages are plain.
        @Composable
        fun GlowPage(pageIndex: Int, content: @Composable (containerColor: Color) -> Unit) {
            // Other tabs shrink to make room for the side panel (Home keeps the full-bleed wallpaper under it).
            val roomForPanel = tabPosition == TabBarPosition.LEFT || tabPosition == TabBarPosition.RIGHT
            val pageActive = LocalPageActive.current
            val pageContent: @Composable (Color) -> Unit = { color ->
                // Off-screen pager pages must not take keyboard / gamepad focus (focusing them would scroll the pager)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .focusProperties { canFocus = pageActive }
                        .then(
                            if (roomForPanel) {
                                Modifier.sideInset(left = tabPosition == TabBarPosition.LEFT, panelWidth = 80.dp * barScale) { topBarVisibility }
                            } else {
                                Modifier
                            }
                        )
                ) { content(color) }
            }
            when {
                cleanTheme -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(innerPadding)
                ) { pageContent(MaterialTheme.colorScheme.background) }
                pageIndex == homePageIndex - 1 -> BorderingHomeWallpaperContainer(
                    edgeColors = ambientPalette.leftEdge,
                    glowOnRight = true,
                    innerPadding = innerPadding
                ) { pageContent(Color.Transparent) }
                pageIndex == homePageIndex + 1 -> BorderingHomeWallpaperContainer(
                    edgeColors = ambientPalette.rightEdge,
                    glowOnRight = false,
                    innerPadding = innerPadding
                ) { pageContent(Color.Transparent) }
                else -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(innerPadding)
                ) { pageContent(MaterialTheme.colorScheme.background) }
            }
        }
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize()) {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    userScrollEnabled = !isHomeAppDrawerOpen,
                    modifier = Modifier.fillMaxSize()
                ) { pageIndex ->
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalPageActive provides (pagerState.currentPage == pageIndex)
                    ) {
                        when (tabs[pageIndex]) {
                            MainTab.FEED -> {
                                GlowPage(pageIndex) { _ ->
                                    UnifiedArticleFeedPage(
                                        articles = displayedArticles,
                                        listState = feedListState,
                                        state = state,
                                        showLoadMore = state.continuation != null,
                                        onSelectStreamFilter = onSelectStreamFilter,
                                        onToggleUnreadOnly = onToggleUnreadOnly,
                                        onRefresh = onRefresh,
                                        onLoadMore = onLoadMore,
                                        onOpenArticle = onOpenArticle,
                                        onToggleSave = onToggleSave,
                                        onToggleRead = onToggleRead,
                                        onShareArticle = onShareArticle
                                    )
                                }
                            }

                            MainTab.PODCASTS -> {
                                GlowPage(pageIndex) { pageColor ->
                                    PodcastsScreen(
                                        channels = state.podcastChannels,
                                        episodes = state.podcastEpisodes,
                                        subscriptions = state.subscriptions,
                                        selectedChannelId = state.selectedPodcastChannelId,
                                        unplayedOnly = state.podcastUnplayedOnly,
                                        playedEpisodeIds = state.playedPodcastEpisodeIds,
                                        positionsMs = state.podcastPositionsMs,
                                        playbackState = state.playbackState,
                                        isAdding = state.isAddingPodcast,
                                        isRefreshing = state.isRefreshingPodcasts,
                                        errorMessage = state.podcastError,
                                        searchQuery = state.searchQuery,
                                        podcastSearchResults = state.podcastSearchResults,
                                        isSearchingPodcasts = state.isSearchingPodcasts,
                                        podcastSearchError = state.podcastSearchError,
                                        onSelectChannel = onSelectPodcastChannel,
                                        onToggleUnplayedOnly = onTogglePodcastUnplayedOnly,
                                        onSearchPodcasts = onSearchPodcasts,
                                        onClearPodcastSearch = onClearPodcastSearch,
                                        onAddFromSearchResult = onAddPodcastFromSearchResult,
                                        onAddChannelUrl = onAddPodcastUrl,
                                        onConnectExistingFeed = onConnectFeedAsPodcast,
                                        onRemoveChannel = onRemovePodcastChannel,
                                        onMoveChannel = onMovePodcastChannel,
                                        onRefreshPodcasts = onRefreshPodcasts,
                                        onClearError = onClearPodcastError,
                                        onPlayEpisode = onPlayPodcastEpisode,
                                        onPlayEpisodeFromStart = onPlayPodcastEpisodeFromStart,
                            youtubeEnabled = state.youtubeEnabled,
                                        nowPlaying = nowPlaying,
                                        onOpenNowPlaying = openNowPlaying,
                                        onToggleNowPlaying = toggleNowPlaying,
                                        onStopNowPlaying = stopNowPlaying,
                                        onToggleEpisodePlayed = onTogglePodcastEpisodePlayed,
                                        onShareEpisode = onSharePodcastEpisode,
                                        containerColor = pageColor
                                    )
                                }
                            }

                            MainTab.HOME -> {
                                ClockTabScreen(
                                    topContentPadding = innerPadding.calculateTopPadding(),
                                    bottomContentPadding = innerPadding.calculateBottomPadding(),
                                    controlsVisible = homeControlsVisible,
                                    homePressNonce = state.homePressNonce,
                                    onToggleControls = {
                                        val next = !homeControlsVisible
                                        homeControlsVisible = next
                                        isHomeTabBarVisible = next
                                    },
                                    onRevealTopBar = {
                                        isHomeTabBarVisible = true
                                        homeBarRevealNonce++
                                    },
                                    onOpenMenu = onOpenMenu,
                                    settingsSyncNonce = state.clockSettingsSyncNonce,
                                    onClockSettingsChanged = onClockSettingsChanged,
                                    onAppDrawerVisibilityChanged = { open -> isHomeAppDrawerOpen = open },
                                    onAmbientPaletteChanged = { pal -> ambientPalette = pal },
                                    nowPlayingTitle = if (MainTab.PODCASTS in tabs) nowPlaying?.episode?.title else null,
                                    isNowPlaying = nowPlaying?.isPlaying == true,
                                    onNowPlayingClick = { onSelectTab(MainTab.PODCASTS) },
                                    weatherLocation = state.weatherLocation,
                                    weather = state.weather,
                                    weatherFahrenheit = state.weatherFahrenheit,
                                    isWeatherLoading = state.isWeatherLoading,
                                    onWeatherClick = onOpenWeather,
                                    favoriteApps = state.favoriteApps,
                                    onToggleFavoriteApp = onToggleFavoriteApp
                                )
                            }


                            MainTab.SAVED -> {
                                GlowPage(pageIndex) { pageColor ->
                                    SavedBoardsScreen(
                                        boards = state.savedBoards,
                                        savedEntries = state.savedEntries,
                                        selectedBoardFilter = state.selectedBoardFilter,
                                        searchQuery = state.searchQuery,
                                        onSelectBoardFilter = onSelectBoardFilter,
                                        onCreateBoard = onCreateSavedBoard,
                                        onRenameBoard = onRenameSavedBoard,
                                        onDeleteBoard = onDeleteSavedBoard,
                                        onOpenArticle = onOpenArticle,
                                        onEditArticleBoards = onToggleSave,
                                        onRemoveSaved = onRemoveSavedArticle,
                                        recipes = state.recipes,
                                        isScrapingRecipe = state.isScrapingRecipe,
                                        recipeError = state.recipeError,
                                        onScrapeRecipe = onScrapeRecipe,
                                        onClearRecipeError = onClearRecipeError,
                                        onOpenRecipe = onOpenRecipe,
                                        onDeleteRecipe = onDeleteRecipe,
                                        containerColor = pageColor
                                    )
                                }
                            }

                            MainTab.DISC -> {
                                GlowPage(pageIndex) { pageColor ->
                                    DiscTabScreen(containerColor = pageColor)
                                }
                            }

                            MainTab.GAMES -> {
                                GlowPage(pageIndex) { pageColor ->
                                    GamesScreen(
                                        games = state.games,
                                        roms = state.roms,
                                        isLoading = state.isLoadingGames,
                                        onLaunchGame = onLaunchGame,
                                        onLaunchRom = onLaunchRom,
                                        onRefresh = onRefreshGames,
                                        containerColor = pageColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (tabPosition == TabBarPosition.LEFT) {
                SideRail(fromStart = true)
            }
            if (tabPosition == TabBarPosition.RIGHT) {
                SideRail(fromStart = false)
            }
            // Invisible strip along the bar's edge: touching / hovering it wakes an auto-hidden bar.
            if (autoHide) {
                val edgeModifier = when (tabPosition) {
                    TabBarPosition.TOP -> Modifier.align(Alignment.TopCenter).fillMaxWidth().height(14.dp)
                    TabBarPosition.BOTTOM -> Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(14.dp)
                    TabBarPosition.LEFT -> Modifier.align(Alignment.CenterStart).fillMaxHeight(0.7f).width(14.dp)
                    TabBarPosition.RIGHT -> Modifier.align(Alignment.CenterEnd).padding(end = 14.dp).fillMaxHeight(0.7f).width(14.dp)
                }
                Box(modifier = edgeModifier.onPointerActivity(pingBar))
            }
        }
    }

    if (showAddDialog) {
        AddFeedDialog(
            categories = state.categories,
            customCategories = state.customCategories,
            onDismiss = { showAddDialog = false },
            onAdd = { url, category ->
                showAddDialog = false
                onAddFeed(url, category)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnifiedArticleFeedPage(
    articles: List<Article>,
    listState: LazyStaggeredGridState,
    state: FeedLauncherUiState,
    showLoadMore: Boolean,
    onSelectStreamFilter: (String, String) -> Unit,
    onToggleUnreadOnly: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenArticle: (Article) -> Unit,
    onToggleSave: (Article) -> Unit,
    onToggleRead: (Article) -> Unit,
    onShareArticle: (Article) -> Unit
) {
    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        // One column on phones, several on wide windows (desktop, tablets, landscape)
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(400.dp),
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalItemSpacing = 8.dp
        ) {
            item(span = StaggeredGridItemSpan.FullLine) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Toggleable "Nieprzeczytane" filter chip (ON by default)
                        item {
                            FilterChip(
                                selected = state.unreadOnly,
                                onClick = onToggleUnreadOnly,
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (state.unreadOnly) Icons.Filled.MarkEmailUnread else Icons.Outlined.MarkEmailUnread,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(R.string.feed_unread_only),
                                        fontWeight = if (state.unreadOnly) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }

                        // Subtle visual separator between unread toggle and stream/category filters
                        item {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(20.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                        }

                        item {
                            val allLabel = stringResource(R.string.common_all)
                            val selected = state.selectedStreamId == FreshRssClient.STREAM_READING_LIST
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onSelectStreamFilter(FreshRssClient.STREAM_READING_LIST, allLabel)
                                },
                                label = { Text(allLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                        if (state.selectedStreamId.startsWith("feed/")) {
                            item {
                                val allLabel = stringResource(R.string.common_all)
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        onSelectStreamFilter(FreshRssClient.STREAM_READING_LIST, allLabel)
                                    },
                                    label = { Text("${state.selectedStreamTitle} ×") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                        items(state.categories, key = { it.id }) { cat ->
                            val selected = state.selectedStreamId == cat.id
                            val label = if (cat.unreadCount > 0) "${cat.label} (${cat.unreadCount})" else cat.label
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectStreamFilter(cat.id, cat.label) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            }

            if (state.isLoading && articles.isEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (articles.isEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (state.unreadOnly) stringResource(R.string.feed_all_read_title) else stringResource(R.string.feed_empty_title),
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (state.unreadOnly) {
                                    stringResource(R.string.feed_all_read_subtitle)
                                } else {
                                    stringResource(R.string.feed_empty_subtitle)
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                            if (state.unreadOnly) {
                                Spacer(modifier = Modifier.height(14.dp))
                                OutlinedButton(
                                    onClick = onToggleUnreadOnly,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(stringResource(R.string.feed_show_all_articles))
                                }
                            }
                        }
                    }
                }
            } else {
                items(articles, key = { it.id }) { article ->
                    PostCard(
                        article = article,
                        onOpenArticle = { onOpenArticle(article) },
                        onToggleSave = { onToggleSave(article) },
                        onToggleRead = { onToggleRead(article) },
                        onShare = { onShareArticle(article) }
                    )
                }

                if (showLoadMore) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 16.dp)
                                .gamepadItem(
                                    key = "feed_load_more",
                                    a = GamepadAction(R.string.feed_load_older, onLoadMore)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            OutlinedButton(
                                onClick = onLoadMore,
                                enabled = !state.isLoadingMore,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                if (state.isLoadingMore) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Text(stringResource(R.string.feed_load_older))
                                }
                            }
                        }
                    }
                }
            }
        }
        PlatformVerticalScrollbar(
            state = listState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(end = 2.dp)
        )
    }
}

/** Where the tabs of a pill bar are (window coordinates), so one highlight can glide between them. */
private class PillIndicatorState {
    val bounds = androidx.compose.runtime.mutableStateMapOf<MainTab, Rect>()
    var container by mutableStateOf<Rect?>(null)
}

/** [target], animated: the first value appears in place, later ones are reached with a soft spring. */
@Composable
private fun rememberSlidingRect(target: Rect?): Rect? {
    var anim by remember { mutableStateOf<androidx.compose.animation.core.Animatable<Rect, androidx.compose.animation.core.AnimationVector4D>?>(null) }
    androidx.compose.runtime.LaunchedEffect(target) {
        if (target == null) return@LaunchedEffect
        val a = anim
        if (a == null) {
            anim = androidx.compose.animation.core.Animatable(target, Rect.VectorConverter)
        } else {
            a.animateTo(target, androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 420f))
        }
    }
    return anim?.value
}

@Composable
private fun FbTabItem(
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    wallpaperBlend: Float = 0f,
    pill: Boolean = false,
    scale: Float = 1f,
    onHighlightBounds: ((Rect) -> Unit)? = null
) {
    if (pill) {
        // Clean theme: the selected tab is a filled capsule, no underline.
        Box(
            modifier = modifier.clip(CircleShape).clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .then(if (onHighlightBounds != null) Modifier.onGloballyPositioned { onHighlightBounds(it.boundsInWindow()) } else Modifier)
                    .clip(CircleShape)
                    // with a sliding highlight in the bar (onHighlightBounds) the item itself stays transparent
                    .background(if (selected && onHighlightBounds == null) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .padding(horizontal = (if (label != null) 10.dp else 18.dp) * scale, vertical = (if (label != null) 4.dp else 9.dp) * scale),
                contentAlignment = Alignment.Center
            ) {
                val tint by androidx.compose.animation.animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(220),
                    label = "tabTint"
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (selected) selectedIcon else unselectedIcon,
                        contentDescription = contentDescription,
                        tint = tint,
                        modifier = Modifier.size(22.dp * scale)
                    )
                    if (label != null) {
                        Text(label, color = tint, fontSize = 10.sp * scale, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        return
    }
    val activeColor = lerp(MaterialTheme.colorScheme.primary, Color.White, wallpaperBlend)
    val inactiveColor = lerp(MaterialTheme.colorScheme.onSurfaceVariant, Color.White.copy(alpha = 0.65f), wallpaperBlend)

    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = contentDescription,
            tint = if (selected) activeColor else inactiveColor,
            modifier = Modifier.size(24.dp * scale)
        )
        if (label != null) {
            Text(label, color = if (selected) activeColor else inactiveColor, fontSize = 10.sp * scale, maxLines = 1, softWrap = false)
        }
        Spacer(modifier = Modifier.height(if (label != null) 3.dp else 6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(if (selected) activeColor else Color.Transparent)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AddFeedDialog(
    categories: List<FeedCategory>,
    customCategories: Set<String>,
    onDismiss: () -> Unit,
    onAdd: (String, String?) -> Unit
) {
    var feedUrl by remember { mutableStateOf("") }
    var newCategoryName by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    val availableCategories = remember(categories, customCategories) {
        val map = linkedMapOf<String, String>()
        categories
            .filterNot {
                it.id.contains("reading-list", ignoreCase = true) ||
                    it.label.equals("Wszystkie", ignoreCase = true) ||
                    it.label.equals("Reading list", ignoreCase = true)
            }
            .forEach { map[it.label.lowercase()] = it.label }
        customCategories.forEach { label ->
            val clean = label.trim()
            if (clean.isNotBlank() && !map.containsKey(clean.lowercase())) {
                map[clean.lowercase()] = clean
            }
        }
        map.values.toList()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_feed_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = feedUrl,
                    onValueChange = { feedUrl = it },
                    label = { Text(stringResource(R.string.add_feed_url_label)) },
                    placeholder = { Text(stringResource(R.string.add_feed_url_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = stringResource(R.string.add_feed_category_optional),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (availableCategories.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableCategories.forEach { label ->
                            val isSelected = selectedCategory.equals(label, ignoreCase = true) && newCategoryName.isBlank()
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    newCategoryName = ""
                                    selectedCategory = if (isSelected) null else label
                                },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = {
                        newCategoryName = it
                        if (it.isNotBlank()) selectedCategory = null
                    },
                    label = { Text(stringResource(R.string.add_feed_new_category_label)) },
                    placeholder = { Text(stringResource(R.string.add_feed_new_category_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosenCategory = newCategoryName.trim().ifBlank { selectedCategory }
                    onAdd(feedUrl.trim(), chosenCategory)
                },
                enabled = feedUrl.isNotBlank()
            ) {
                Text(stringResource(R.string.common_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

@Composable
private fun BorderingHomeWallpaperContainer(
    edgeColors: WallpaperEdgeColors,
    glowOnRight: Boolean,
    innerPadding: PaddingValues,
    content: @Composable () -> Unit
) {
    val baseBg = MaterialTheme.colorScheme.background
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(baseBg)
            .clipToBounds()
    ) {
        // 1. Background directional edge bleed (~22% width on the Home-facing edge, opposite side pure black/background)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to edgeColors.top,
                        0.36f to edgeColors.upperMid,
                        0.68f to edgeColors.lowerMid,
                        1.00f to edgeColors.bottom
                    )
                )
            )
            val maskBrush = if (glowOnRight) {
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.76f to Color.Transparent,
                        0.85f to Color.Black.copy(alpha = 0.12f),
                        0.93f to Color.Black.copy(alpha = 0.32f),
                        1.00f to Color.Black.copy(alpha = 0.62f)
                    )
                )
            } else {
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Black.copy(alpha = 0.62f),
                        0.07f to Color.Black.copy(alpha = 0.32f),
                        0.15f to Color.Black.copy(alpha = 0.12f),
                        0.24f to Color.Transparent,
                        1.00f to Color.Transparent
                    )
                )
            }
            drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            content()
        }

        // 2. Delicate rim light (~15% width) on the Home-facing edge only (never blocks touches)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to edgeColors.top,
                        0.36f to edgeColors.upperMid,
                        0.68f to edgeColors.lowerMid,
                        1.00f to edgeColors.bottom
                    )
                )
            )
            val rimMask = if (glowOnRight) {
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.84f to Color.Transparent,
                        0.93f to Color.Black.copy(alpha = 0.07f),
                        1.00f to Color.Black.copy(alpha = 0.20f)
                    )
                )
            } else {
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Black.copy(alpha = 0.20f),
                        0.07f to Color.Black.copy(alpha = 0.07f),
                        0.16f to Color.Transparent,
                        1.00f to Color.Transparent
                    )
                )
            }
            drawRect(brush = rimMask, blendMode = BlendMode.DstIn)
        }
    }
}


/** Collapses the layout height with [visibility] (1 = fully shown) and slides the bar out towards the top or bottom edge. */
private fun Modifier.slideCollapse(fromTop: Boolean, visibility: () -> Float): Modifier = this
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val shown = visibility().coerceIn(0f, 1f)
        val h = (placeable.height * shown).roundToInt()
        layout(placeable.width, h) {
            placeable.placeRelative(0, if (fromTop) h - placeable.height else 0)
        }
    }
    .graphicsLayer { alpha = visibility().coerceIn(0f, 1f) }

/** Leaves room for the side panel: the content is narrower by [panelWidth] * visibility on the panel's side. */
private fun Modifier.sideInset(left: Boolean, panelWidth: Dp, visibility: () -> Float): Modifier = this.layout { measurable, constraints ->
    val inset = (panelWidth.toPx() * visibility().coerceIn(0f, 1f)).roundToInt()
    val width = (constraints.maxWidth - inset).coerceAtLeast(0)
    val placeable = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.placeRelative(if (left) inset else 0, 0)
    }
}


/**
 * Reports a pointer pressing, or really moving, over this element without consuming anything. Synthetic events (the
 * content scrolling under a stationary pointer) have an unchanged position and are ignored.
 */
private fun Modifier.onPointerActivity(onActivity: () -> Unit): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        var last: Offset? = null
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val pos = event.changes.firstOrNull()?.position
            val moved = pos != null && last != null && pos != last
            if (event.type == PointerEventType.Exit) last = null else if (pos != null) last = pos
            if (event.type == PointerEventType.Press || (event.type == PointerEventType.Move && moved)) {
                onActivity()
            }
        }
    }
}
