package com.feedlauncher.desktop

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.Alignment
import com.feedlauncher.app.ui.theme.isWideWindow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import com.feedlauncher.app.ui.screens.DesktopVideo
import androidx.compose.ui.focus.focusProperties
import com.feedlauncher.app.ui.gamepad.GamepadActions
import com.feedlauncher.app.ui.gamepad.GamepadSelection
import com.feedlauncher.app.ui.screens.GamepadOverlay
import com.feedlauncher.desktop.platform.BackDispatcher
import com.feedlauncher.app.ui.screens.DesktopWindowState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.feedlauncher.app.R
import com.feedlauncher.app.data.Article
import com.feedlauncher.app.data.MainTab
import com.feedlauncher.app.data.PodcastEpisode
import com.feedlauncher.app.data.Recipe
import com.feedlauncher.app.ui.FeedLauncherViewModel
import com.feedlauncher.app.ui.screens.AddFeedDialog
import com.feedlauncher.app.ui.screens.ChannelsScreen
import com.feedlauncher.app.ui.screens.FullPodcastPlayerScreen
import com.feedlauncher.app.ui.screens.LoginScreen
import com.feedlauncher.app.ui.screens.MainFeedScreen
import com.feedlauncher.app.ui.screens.ReaderScreen
import com.feedlauncher.app.ui.screens.RecipeDetailScreen
import com.feedlauncher.app.ui.screens.SaveToBoardSheet
import com.feedlauncher.app.ui.screens.WeatherScreen
import com.feedlauncher.app.ui.screens.YouTubeEpisodePlayerScreen
import com.feedlauncher.app.ui.theme.FeedLauncherTheme
import com.feedlauncher.desktop.platform.DesktopActions.openInBrowser
import com.feedlauncher.desktop.platform.DesktopActions.copyToClipboard
import com.feedlauncher.desktop.platform.StringTable

// Desktop port of MainActivity's content: same screens and wiring, minus Android system-bar / intent handling
// and the app drawer.

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun FeedLauncherDesktopApp() {
    val vm: FeedLauncherViewModel = viewModel()
    val state by vm.uiState.collectAsState()

    // Gamepad actions (see platform/Gamepad.kt)
    SideEffect {
        GamepadActions.switchTab = { delta ->
            val tabs = vm.uiState.value.visibleTabs
            val index = tabs.indexOf(vm.uiState.value.currentTab).coerceAtLeast(0)
            vm.selectTab(tabs[(index + delta + tabs.size) % tabs.size])
        }
        GamepadActions.goHome = { vm.selectTab(MainTab.HOME) }
        GamepadActions.openSettings = { vm.openMenu() }
        GamepadActions.toggleFullscreen = { DesktopWindowState.toggleFullscreen() }
        GamepadActions.back = { BackDispatcher.dispatch() }
    }

    fun shareRecipe(recipe: Recipe) {
        val text = buildString {
            append(recipe.title)
            if (recipe.ingredients.isNotEmpty()) {
                append(StringTable.get(R.string.share_recipe_ingredients_header))
                recipe.ingredients.forEach { ing ->
                    if (ing.isSectionHeader) append("\n${ing.text}:\n") else append("- ${ing.text}\n")
                }
            }
            if (recipe.sourceUrl.isNotBlank()) {
                append(StringTable.get(R.string.share_recipe_source_prefix))
                append(recipe.sourceUrl)
            }
        }
        copyToClipboard(text)
    }

    fun sharePodcastEpisode(episode: PodcastEpisode) {
        val text = buildString {
            append(episode.title)
            if (episode.channelTitle.isNotBlank()) append(" — ").append(episode.channelTitle)
            val url = episode.videoUrl ?: episode.audioUrl.orEmpty()
            if (url.isNotBlank()) append("\n").append(url)
        }
        copyToClipboard(text)
    }

    fun shareArticle(article: Article) {
        val text = buildString {
            append(article.title)
            if (article.link.isNotBlank()) append("\n").append(article.link)
        }
        copyToClipboard(text)
    }

        // No ripple / hover state layers on desktop: they were repainted only partly (half-lit chips on Windows)
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalRippleConfiguration provides null) {
        FeedLauncherTheme(themeMode = state.themeMode, accentId = state.themeAccent) {
            val openArticle = state.openArticle
            val openRecipe = state.openRecipe
            val pendingSaveArticle = state.articlePendingBoardSave
            val activeYouTubeEpisode = state.openYouTubeEpisode
            val openYouTubeEpisode = activeYouTubeEpisode?.takeIf { state.youTubeScreenVisible }
            val isFullAudioPlayerOpen = state.isFullAudioPlayerOpen && state.playbackState.currentEpisode != null
        val windowSize = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
        androidx.compose.runtime.SideEffect {
            GamepadSelection.viewport = windowSize
            GamepadSelection.enabled = !(state.isMenuOpen || openArticle != null || openRecipe != null ||
                isFullAudioPlayerOpen || pendingSaveArticle != null || state.isWeatherOpen)
        }
        androidx.compose.runtime.SideEffect {
            com.feedlauncher.app.ui.screens.DesktopVideo.suppressed = state.isMenuOpen || openArticle != null ||
                openRecipe != null || isFullAudioPlayerOpen || pendingSaveArticle != null || state.isWeatherOpen
        }

            if (!state.isLoggedIn) {
                LoginScreen(
                    isLoading = state.isLoading,
                    errorMessage = state.loginError,
                    onLogin = { url, user, pass -> vm.login(url, user, pass) },
                    onDemoClick = { vm.startDemoMode() }
                )
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    BackHandler(
                        enabled = !state.isMenuOpen &&
                            pendingSaveArticle == null &&
                            openRecipe == null &&
                            openArticle == null &&
                            openYouTubeEpisode == null &&
                            !isFullAudioPlayerOpen &&
                            !state.isWeatherOpen
                    ) {
                        if (state.currentTab != MainTab.HOME) {
                            vm.selectTab(MainTab.HOME)
                        }
                        // When on Home tab, consume Back silently (launcher behavior)
                    }

                    Box(modifier = Modifier.focusProperties { canFocus = !DesktopVideo.suppressed }) {
                        MainFeedScreen(
                            state = state,
                            onSelectTab = { vm.selectTab(it) },
                            onOpenMenu = { vm.openMenu() },
                            onSelectStreamFilter = { id, title -> vm.selectStreamFilter(id, title) },
                            onToggleUnreadOnly = { vm.toggleUnreadOnly() },
                            onRefresh = { vm.refreshAll() },
                            onLoadMore = { vm.loadStream(reset = false) },
                            onToggleSearch = { vm.toggleSearchVisibility() },
                            onSearchQueryChange = { vm.updateSearchQuery(it) },
                            onCycleTheme = { vm.cycleThemeMode() },
                            onSelectThemeMode = { vm.setThemeMode(it) },
                            onToggleDefaultFullArticle = { vm.toggleDefaultFullArticle() },
                            onOpenArticle = { vm.openArticle(it) },
                            onToggleSave = { vm.toggleSaved(it) },
                            onToggleRead = { vm.toggleRead(it) },
                            onShareArticle = { shareArticle(it) },
                            onAddFeed = { url, category -> vm.addFeed(url, category) },
                            onCreateCategory = { label, feedIds -> vm.createCategory(label, feedIds) },
                            onRenameCategory = { cat, newLabel -> vm.renameCategory(cat, newLabel) },
                            onDeleteCategory = { cat -> vm.deleteCategory(cat) },
                            onAssignFeedCategory = { sub, label -> vm.assignCategoryToFeed(sub, label) },
                            onDeleteFeed = { sub -> vm.deleteFeed(sub) },
                            onMoveSubscription = { id, delta -> vm.moveSubscription(id, delta) },
                            onMarkAllRead = { vm.markAllAsRead() },
                            onLogout = { vm.logout() },
                            onClearStatusMessage = { vm.clearStatusMessage() },
                            onScrapeRecipe = { boardId, url -> vm.scrapeAndSaveRecipe(url, boardId) },
                            onClearRecipeError = { vm.clearRecipeError() },
                            onOpenRecipe = { vm.openRecipe(it) },
                            onDeleteRecipe = { vm.deleteRecipe(it) },
                            onSelectBoardFilter = { vm.selectBoardFilter(it) },
                            onCreateSavedBoard = { name, type -> vm.createSavedBoard(name, type = type) },
                            onRenameSavedBoard = { id, name -> vm.renameSavedBoard(id, name) },
                            onDeleteSavedBoard = { vm.deleteSavedBoard(it) },
                            onRemoveSavedArticle = { vm.removeFromSaved(it) },
                            onRestoreBackup = { vm.restoreFromBackup(manual = true) },
                            onSelectPodcastChannel = { vm.selectPodcastChannelFilter(it) },
                            onTogglePodcastUnplayedOnly = { vm.togglePodcastUnplayedOnly() },
                            onSearchPodcasts = { q, isYt -> vm.searchPodcastsByName(q, isYt) },
                            onClearPodcastSearch = { vm.clearPodcastSearch() },
                            onAddPodcastFromSearchResult = { vm.addPodcastFromSearchResult(it) },
                            onAddPodcastUrl = { vm.addPodcastOrYouTubeChannel(it) },
                            onConnectFeedAsPodcast = { vm.addExistingFeedAsPodcast(it) },
                            onRemovePodcastChannel = { vm.removePodcastChannel(it) },
                            onMovePodcastChannel = { id, delta -> vm.movePodcastChannel(id, delta) },
                            onRefreshPodcasts = { vm.refreshPodcasts() },
                            onClearPodcastError = { vm.clearPodcastError() },
                            onPlayPodcastEpisode = { vm.playPodcastEpisode(it) },
                            onPlayPodcastEpisodeFromStart = { vm.playPodcastEpisode(it, fromStart = true) },
                            onTogglePodcastEpisodePlayed = { vm.togglePodcastEpisodePlayed(it) },
                            onSharePodcastEpisode = { sharePodcastEpisode(it) },
                            onOpenExternalUrl = { openInBrowser(it) },
                            onOpenFullAudioPlayer = { vm.openFullAudioPlayer() },
                            onToggleAudioPlayPause = { vm.toggleAudioPlayPause() },
                            onStopAudioPlayback = { vm.stopAudioPlayback() },
                            onShowYouTubePlayer = { vm.showYouTubePlayer() },
                            onToggleYouTubePlayPause = { vm.toggleYouTubePlayPause() },
                            onStopYouTube = { vm.closeYouTubeEpisode() },
                            onLaunchGame = { vm.launchGameEntry(it) },
                            onLaunchRom = { vm.launchRomEntry(it) },
                                onRefreshGames = { vm.loadGames() },
                                onClockSettingsChanged = { vm.onClockOrWallpaperChanged() },
                                onOpenWeather = { vm.openWeather() },
                                onToggleFavoriteApp = { vm.toggleFavoriteApp(it) }
                        )
                    }


                    // Settings: a small button in the bottom-left corner of the window, on every tab (the full-screen pages below cover it)
                    if (!state.isMenuOpen) {
                        // Same size as a tab button of the tab bar (a 22 dp icon in a 58 x 40 dp capsule, scaled like the bar).
                        val barScale = if (com.feedlauncher.app.ui.theme.LocalWindowWidth.current.isWideWindow) 1.3f else 1f
                        androidx.compose.material3.Surface(
                            onClick = { vm.openMenu() },
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            shadowElevation = 3.dp,
                            modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 14.dp)
                                .size(width = 58.dp * barScale, height = 40.dp * barScale)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                androidx.compose.material3.Icon(
                                    androidx.compose.material.icons.Icons.Filled.Settings,
                                    contentDescription = stringResource(R.string.settings_open_cd),
                                    tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp * barScale)
                                )
                            }
                        }
                    }

                    // Power options: top-left corner, on every tab (full-screen pages cover it)
                    if (!state.isMenuOpen) {
                        com.feedlauncher.app.ui.screens.PowerMenuButton(Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 14.dp))
                    }

                    var showMenuAddFeedDialog by remember { mutableStateOf(false) }

                    if (state.isMenuOpen) {
                        BackHandler { vm.closeMenu() }
                        ChannelsScreen(
                            config = state.config,
                            themeMode = state.themeMode,
                            defaultFullArticle = state.defaultFullArticle,
                            categories = state.categories,
                            subscriptions = state.subscriptions,
                            onSelectStream = { id, title -> vm.selectStreamFilter(id, title) },
                            onAddFeedClick = { showMenuAddFeedDialog = true },
                            onCreateCategory = { label, feedIds -> vm.createCategory(label, feedIds) },
                            onRenameCategory = { cat, newLabel -> vm.renameCategory(cat, newLabel) },
                            onDeleteCategory = { cat -> vm.deleteCategory(cat) },
                            onAssignFeedCategory = { sub, label -> vm.assignCategoryToFeed(sub, label) },
                            onDeleteFeed = { sub -> vm.deleteFeed(sub) },
                            onMoveSubscription = { id, delta -> vm.moveSubscription(id, delta) },
                            onMarkAllRead = { vm.markAllAsRead() },
                            onSelectThemeMode = { vm.setThemeMode(it) },
                            themeAccent = state.themeAccent,
                            onSelectThemeAccent = { vm.setThemeAccent(it) },
                            tabBarPosition = state.tabBarPosition,
                            onSelectTabBarPosition = { vm.setTabBarPosition(it) },
                            showTabLabels = state.showTabLabels,
                            onToggleTabLabels = { vm.setTabLabels(it) },
                            tabBarVisibility = state.tabBarVisibility,
                            onSelectTabBarVisibility = { vm.setTabBarVisibility(it) },
                            youtubeEnabled = state.youtubeEnabled,
                            onToggleYoutubeEnabled = { vm.setYoutubeEnabled(it) },
                                tabOrder = state.tabOrder,
                                disabledTabs = state.disabledTabs,
                                onToggleTab = { tab, on -> vm.setTabEnabled(tab, on) },
                                onMoveTab = { tab, delta -> vm.moveTab(tab, delta) },
                            onToggleDefaultFullArticle = { vm.toggleDefaultFullArticle() },
                            webDavConfig = state.webDavConfig,
                            isWebDavSyncing = state.isWebDavSyncing,
                            lastWebDavSyncMs = state.lastWebDavSyncMs,
                            webDavSyncMessage = state.webDavSyncMessage,
                            onSaveWebDavConfig = { url, user, pass, enabled ->
                                vm.saveWebDavConfig(url, user, pass, enabled)
                            },
                            onSyncWebDavNow = { vm.syncWithWebDav(manual = true) },
                            onRestoreBackup = { vm.restoreFromBackup(manual = true) },
                            onOpenLauncherSettings = { },
                            onLogout = {
                                vm.closeMenu()
                                vm.logout()
                            },
                            onBack = { vm.closeMenu() }
                        )
                    }

                    if (showMenuAddFeedDialog) {
                        AddFeedDialog(
                            categories = state.categories,
                            customCategories = state.customCategories,
                            onDismiss = { showMenuAddFeedDialog = false },
                            onAdd = { url, category ->
                                showMenuAddFeedDialog = false
                                vm.addFeed(url, category)
                            }
                        )
                    }

                    if (pendingSaveArticle != null) {
                        SaveToBoardSheet(
                            article = pendingSaveArticle,
                            boards = state.savedBoards,
                            savedEntries = state.savedEntries,
                            onDismiss = { vm.dismissSaveToBoardPicker() },
                            onQuickSaveWithoutBoard = { vm.saveArticleQuick(pendingSaveArticle) },
                            onToggleBoard = { boardId -> vm.toggleArticleInBoard(pendingSaveArticle, boardId) },
                            onCreateBoardAndAssign = { name -> vm.createSavedBoard(name, autoAssignToPendingArticle = true) },
                            onRemoveSaved = { vm.removeFromSaved(pendingSaveArticle.id) }
                        )
                    }


                    if (state.isWeatherOpen) {
                        BackHandler { vm.closeWeather() }
                        WeatherScreen(
                            location = state.weatherLocation,
                            weather = state.weather,
                            isLoading = state.isWeatherLoading,
                            error = state.weatherError,
                            fahrenheit = state.weatherFahrenheit,
                            searchResults = state.weatherSearchResults,
                            isSearching = state.isWeatherSearching,
                            searchError = state.weatherSearchError,
                            onBack = { vm.closeWeather() },
                            onRefresh = { vm.refreshWeather(force = true) },
                            onSearch = { vm.searchWeatherCity(it) },
                            onClearSearch = { vm.clearWeatherSearch() },
                            onSelectLocation = { vm.selectWeatherLocation(it) },
                            onSetFahrenheit = { vm.setWeatherFahrenheit(it) }
                        )
                    }

                    if (isFullAudioPlayerOpen) {
                        val playingEp = state.playbackState.currentEpisode
                        if (playingEp != null) {
                            BackHandler { vm.closeFullAudioPlayer() }
                            FullPodcastPlayerScreen(
                                playbackState = state.playbackState,
                                isPlayed = state.playedPodcastEpisodeIds.contains(playingEp.id),
                                onBack = { vm.closeFullAudioPlayer() },
                                onTogglePlayPause = { vm.toggleAudioPlayPause() },
                                onSeekTo = { vm.seekAudioTo(it) },
                                onSeekBy = { vm.seekAudioBy(it) },
                                onCycleSpeed = { vm.cycleAudioSpeed() },
                                onTogglePlayed = { vm.togglePodcastEpisodePlayed(playingEp.id) },
                                onShare = { sharePodcastEpisode(playingEp) }
                            )
                        }
                    }

                    if (activeYouTubeEpisode != null) {
                        // Stays composed while minimized so the video keeps playing; shown full-screen only when visible.
                        BackHandler(enabled = state.youTubeScreenVisible) { vm.minimizeYouTubePlayer() }
                        key(state.youTubeSessionNonce) {
                            YouTubeEpisodePlayerScreen(
                                episode = activeYouTubeEpisode,
                                startSeconds = state.openYouTubeStartSeconds,
                                onProgress = { posMs, durMs -> vm.recordPodcastProgress(activeYouTubeEpisode.id, posMs, durMs) },
                                visible = state.youTubeScreenVisible,
                                onPlaybackSnapshot = { playing, pos, dur -> vm.onYouTubePlaybackChanged(playing, pos, dur) },
                                onStop = { vm.closeYouTubeEpisode() },
                                isPlayed = state.playedPodcastEpisodeIds.contains(activeYouTubeEpisode.id),
                                onBack = { vm.minimizeYouTubePlayer() },
                                onTogglePlayed = { vm.togglePodcastEpisodePlayed(activeYouTubeEpisode.id) },
                                onShare = { sharePodcastEpisode(activeYouTubeEpisode) }
                            )
                        }
                    }

                    if (openRecipe != null) {
                        BackHandler { vm.closeRecipe() }
                        RecipeDetailScreen(
                            recipe = openRecipe,
                            onBack = { vm.closeRecipe() },
                            onToggleIngredient = { idx -> vm.toggleRecipeIngredient(openRecipe.id, idx) },
                            onClearChecked = { vm.clearCheckedRecipeIngredients(openRecipe.id) },
                            onShare = { shareRecipe(openRecipe) },
                            onOpenOriginal = { openInBrowser(openRecipe.sourceUrl) },
                            onDelete = { vm.deleteRecipe(openRecipe.id) }
                        )
                    }

                    if (openArticle != null) {
                        BackHandler { vm.closeArticle() }
                        val cachedFullHtml = state.fullHtmlCache[openArticle.id]
                        ReaderScreen(
                            article = openArticle,
                            extractedHtml = cachedFullHtml,
                            isExtracting = state.isExtractingFullText,
                            extractError = state.fullTextError,
                            showFullText = state.showFullText,
                            onToggleFullText = { vm.toggleFullTextMode() },
                            onRetryExtract = { vm.fetchFullArticle(openArticle) },
                            onBack = { vm.closeArticle() },
                            onToggleSave = { vm.toggleSaved(openArticle) },
                            onShare = { shareArticle(openArticle) },
                            onOpenOriginal = { openInBrowser(openArticle.link) }
                        )
                    }

                    GamepadOverlay()
                }
            }
        }
        }
}
