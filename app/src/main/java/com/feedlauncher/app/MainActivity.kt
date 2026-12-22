package com.feedlauncher.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.feedlauncher.app.data.AppThemeMode
import com.feedlauncher.app.data.Article
import com.feedlauncher.app.data.MainTab
import com.feedlauncher.app.data.PodcastEpisode
import com.feedlauncher.app.data.Recipe
import com.feedlauncher.app.ui.FeedLauncherViewModel
import com.feedlauncher.app.ui.screens.LoginScreen
import com.feedlauncher.app.ui.screens.WeatherScreen
import com.feedlauncher.app.ui.screens.AddFeedDialog
import com.feedlauncher.app.ui.screens.ChannelsScreen
import com.feedlauncher.app.ui.screens.MainFeedScreen
import com.feedlauncher.app.ui.screens.ReaderScreen
import com.feedlauncher.app.ui.screens.RecipeDetailScreen
import com.feedlauncher.app.ui.screens.FullPodcastPlayerScreen
import com.feedlauncher.app.ui.screens.SaveToBoardSheet
import com.feedlauncher.app.ui.screens.YouTubeEpisodePlayerScreen
import com.feedlauncher.app.ui.gamepad.AndroidGamepad
import com.feedlauncher.app.ui.gamepad.GamepadActions
import com.feedlauncher.app.ui.gamepad.GamepadSelection
import com.feedlauncher.app.ui.screens.GamepadOverlay
import com.feedlauncher.app.ui.theme.FeedLauncherTheme
import android.view.KeyEvent
import android.view.MotionEvent

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Media notification controls become visible once granted */ }

    private fun hideSystemNavigationBar() /* hides status + navigation bars */ {
        try {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } catch (_: Exception) {}
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        AndroidGamepad.onKeyEvent(event) || super.dispatchKeyEvent(event)

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        AndroidGamepad.onMotionEvent(event) || super.dispatchGenericMotionEvent(event)

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        // Touching the screen hides the pad's selection ring again
        if (event.action == MotionEvent.ACTION_DOWN) GamepadSelection.itemsMode = false
        return super.dispatchTouchEvent(event)
    }

    override fun onDestroy() {
        AndroidGamepad.uninstall(this)
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        hideSystemNavigationBar()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemNavigationBar()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemNavigationBar()
        AndroidGamepad.install(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val vm: FeedLauncherViewModel = viewModel()
            activeViewModel = vm
            val state by vm.uiState.collectAsState()

            LaunchedEffect(Unit) {
                consumeIncomingIntent(intent, vm)
            }

            val systemDark = isSystemInDarkTheme()
            val isHomeWallpaperVisible = state.currentTab == MainTab.HOME &&
                !state.isMenuOpen &&
                state.openArticle == null &&
                state.openRecipe == null &&
                !state.youTubeScreenVisible &&
                !state.isFullAudioPlayerOpen &&
                !state.isWeatherOpen

            val isDarkSystemBars = when {
                isHomeWallpaperVisible -> true
                state.themeMode == AppThemeMode.AMOLED || state.themeMode == AppThemeMode.DARK -> true
                else -> false
            }

            LaunchedEffect(isDarkSystemBars) {
                if (isDarkSystemBars) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    )
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isStatusBarContrastEnforced = false
                    window.isNavigationBarContrastEnforced = false
                }
                hideSystemNavigationBar()
            }

            // Gamepad actions (see ui/gamepad/GamepadController.kt)
            SideEffect {
                GamepadActions.switchTab = { delta ->
                    val tabs = vm.uiState.value.visibleTabs
                    val index = tabs.indexOf(vm.uiState.value.currentTab).coerceAtLeast(0)
                    vm.selectTab(tabs[(index + delta + tabs.size) % tabs.size])
                }
                GamepadActions.goHome = { vm.selectTab(MainTab.HOME) }
                GamepadActions.openSettings = { vm.openMenu() }
                GamepadActions.back = { onBackPressedDispatcher.onBackPressed() }
            }

            FeedLauncherTheme(themeMode = state.themeMode, accentId = state.themeAccent) {
                val openArticle = state.openArticle
                val openRecipe = state.openRecipe
                val pendingSaveArticle = state.articlePendingBoardSave
                val activeYouTubeEpisode = state.openYouTubeEpisode
                val openYouTubeEpisode = activeYouTubeEpisode?.takeIf { state.youTubeScreenVisible }
                val isFullAudioPlayerOpen = state.isFullAudioPlayerOpen && state.playbackState.currentEpisode != null

                SideEffect {
                    GamepadSelection.enabled = !(state.isMenuOpen || openArticle != null || openRecipe != null ||
                        isFullAudioPlayerOpen || pendingSaveArticle != null || state.isWeatherOpen)
                }

                if (!state.isLoggedIn) {
                    LoginScreen(
                        isLoading = state.isLoading,
                        errorMessage = state.loginError,
                        onLogin = { url, user, pass -> vm.login(url, user, pass) },
                        onDemoClick = { vm.startDemoMode() }
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize().onSizeChanged { GamepadSelection.viewport = it }) {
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
                                onOpenLauncherSettings = { openDefaultLauncherSettings() },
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

    private fun shareRecipe(recipe: Recipe) {
        val text = buildString {
            append(recipe.title)
            if (recipe.ingredients.isNotEmpty()) {
                append(getString(R.string.share_recipe_ingredients_header))
                recipe.ingredients.forEach { ing ->
                    if (ing.isSectionHeader) {
                        append("\n${ing.text}:\n")
                    } else {
                        append("- ${ing.text}\n")
                    }
                }
            }
            if (recipe.sourceUrl.isNotBlank()) {
                append(getString(R.string.share_recipe_source_prefix))
                append(recipe.sourceUrl)
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, recipe.title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.share_recipe_chooser)))
    }


    private fun sharePodcastEpisode(episode: PodcastEpisode) {
        val text = buildString {
            append(episode.title)
            if (episode.channelTitle.isNotBlank()) {
                append(" — ")
                append(episode.channelTitle)
            }
            val url = episode.videoUrl ?: episode.audioUrl.orEmpty()
            if (url.isNotBlank()) {
                append("\n")
                append(url)
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, episode.title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.share_episode_chooser)))
    }

    private fun shareArticle(article: Article) {
        val text = buildString {
            append(article.title)
            if (article.link.isNotBlank()) {
                append("\n")
                append(article.link)
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, article.title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.share_article_chooser)))
    }


    private var activeViewModel: FeedLauncherViewModel? = null

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            activeViewModel?.goHome()
            return
        }
        activeViewModel?.let { consumeIncomingIntent(intent, it) }
    }

    private fun consumeIncomingIntent(intent: Intent?, vm: FeedLauncherViewModel) {
        if (intent == null) return
        val incomingText = when (intent.action) {
            Intent.ACTION_SEND -> {
                val extraText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                val extraSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
                if (extraText.isNotBlank() && extraSubject.isNotBlank() && !extraText.contains(extraSubject)) {
                    "$extraSubject $extraText"
                } else {
                    extraText.ifBlank { intent.dataString.orEmpty() }
                }
            }
            Intent.ACTION_VIEW -> intent.dataString.orEmpty()
            else -> ""
        }
        if (incomingText.isNotBlank()) {
            intent.action = null
            vm.saveSharedLink(incomingText)
        }
    }

    private fun openDefaultLauncherSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (_: Exception) {}
        }
    }

    private fun openInBrowser(url: String) {
        if (url.isBlank()) return
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        } catch (_: Exception) {
            // Ignore malformed URLs
        }
    }
}
