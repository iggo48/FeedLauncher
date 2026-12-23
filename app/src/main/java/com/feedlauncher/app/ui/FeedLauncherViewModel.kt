package com.feedlauncher.app.ui

import com.feedlauncher.app.R
import com.feedlauncher.app.FeedLauncherApplication.Companion.str
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.feedlauncher.app.data.AppThemeMode
import com.feedlauncher.app.data.BoardType
import com.feedlauncher.app.data.GameEntry
import com.feedlauncher.app.data.WeatherClient
import com.feedlauncher.app.data.WeatherData
import com.feedlauncher.app.data.WeatherLocation
import com.feedlauncher.app.data.launchGame
import com.feedlauncher.app.data.loadInstalledGames
import com.feedlauncher.app.data.TabBarPosition
import com.feedlauncher.app.data.TabBarVisibility
import com.feedlauncher.app.data.Article
import com.feedlauncher.app.data.DemoData
import com.feedlauncher.app.data.BackupManager
import com.feedlauncher.app.data.FeedCategory
import com.feedlauncher.app.data.FeedSubscription
import com.feedlauncher.app.data.FreshRssClient
import com.feedlauncher.app.data.MainTab
import com.feedlauncher.app.data.PreferencesStore
import com.feedlauncher.app.data.PodcastChannel
import com.feedlauncher.app.data.PodcastEpisode
import com.feedlauncher.app.data.PodcastPlaybackState
import com.feedlauncher.app.data.PodcastSearchResult
import com.feedlauncher.app.data.PodcastSourceType
import com.feedlauncher.app.data.Recipe
import com.feedlauncher.app.data.SavedArticleEntry
import com.feedlauncher.app.data.SavedBoard
import java.util.UUID
import com.feedlauncher.app.data.ServerConfig
import com.feedlauncher.app.data.WebDavConfig
import com.feedlauncher.app.data.WebDavSyncClient
import com.feedlauncher.app.util.ArticleExtractor
import com.feedlauncher.app.service.PlaybackControllerBridge
import com.feedlauncher.app.util.PodcastAudioPlayer
import com.feedlauncher.app.util.PodcastParser
import com.feedlauncher.app.util.RecipeExtractor
import org.jsoup.Jsoup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class YouTubePlaybackSnapshot(
    val isPlaying: Boolean = false,
    val positionSec: Int = 0,
    val durationSec: Int = 0
)

data class FeedLauncherUiState(
    val isLoggedIn: Boolean = false,
    val config: ServerConfig? = null,
    val themeMode: AppThemeMode = AppThemeMode.CLEAN,
    val themeAccent: String = "graphite",
    val tabBarPosition: TabBarPosition = TabBarPosition.TOP,
    val showTabLabels: Boolean = false,
    val tabBarVisibility: TabBarVisibility = TabBarVisibility.AUTO,
    val youtubeEnabled: Boolean = true,
    /** All tabs in display order, including disabled ones (shown dimmed in Settings -> Layout). */
    val tabOrder: List<MainTab> = MainTab.entries,
    val disabledTabs: Set<MainTab> = emptySet(),
    val games: List<GameEntry> = emptyList(),
    val roms: List<com.feedlauncher.app.data.RomEntry> = emptyList(),
    val isLoadingGames: Boolean = false,
    /** Weather (Home pill + weather screen; the screen is only reachable from the pill). */
    val weatherLocation: WeatherLocation? = null,
    val weather: WeatherData? = null,
    val isWeatherLoading: Boolean = false,
    val weatherError: String? = null,
    val weatherFahrenheit: Boolean = false,
    val isWeatherOpen: Boolean = false,
    val weatherSearchResults: List<WeatherLocation> = emptyList(),
    val isWeatherSearching: Boolean = false,
    val weatherSearchError: String? = null,
    /** Favorite apps shown as round icons at the bottom of Home ("package/activity" keys). */
    val favoriteApps: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loginError: String? = null,
    val statusMessage: String? = null,
    val currentTab: MainTab = MainTab.HOME,
    val isMenuOpen: Boolean = false,
    val homePressNonce: Int = 0,
    val selectedStreamId: String = FreshRssClient.STREAM_READING_LIST,
    val selectedStreamTitle: String = "",
    val unreadOnly: Boolean = true,
    val searchQuery: String = "",
    val isSearchVisible: Boolean = false,
    val subscriptions: List<FeedSubscription> = emptyList(),
    val categories: List<FeedCategory> = emptyList(),
    val articles: List<Article> = emptyList(),
    val continuation: String? = null,
    val savedIds: Set<String> = emptySet(),
    val openArticle: Article? = null,
    val fullHtmlCache: Map<String, String> = emptyMap(),
    val isExtractingFullText: Boolean = false,
    val fullTextError: String? = null,
    val showFullText: Boolean = true,
    val defaultFullArticle: Boolean = true,
    val customCategories: Set<String> = emptySet(),
    val recipes: List<Recipe> = emptyList(),
    val openRecipe: Recipe? = null,
    val isScrapingRecipe: Boolean = false,
    val recipeError: String? = null,
    val savedBoards: List<SavedBoard> = emptyList(),
    val savedEntries: List<SavedArticleEntry> = emptyList(),
    val selectedBoardFilter: String? = null,
    val articlePendingBoardSave: Article? = null,
    val podcastChannels: List<PodcastChannel> = emptyList(),
    val podcastEpisodes: List<PodcastEpisode> = emptyList(),
    val selectedPodcastChannelId: String? = null,
    val podcastUnplayedOnly: Boolean = false,
    val playedPodcastEpisodeIds: Set<String> = emptySet(),
    val podcastPositionsMs: Map<String, Long> = emptyMap(),
    val isAddingPodcast: Boolean = false,
    val isRefreshingPodcasts: Boolean = false,
    val podcastError: String? = null,
    val playbackState: PodcastPlaybackState = PodcastPlaybackState(),
    val isFullAudioPlayerOpen: Boolean = false,
    val openYouTubeEpisode: PodcastEpisode? = null,
    val openYouTubeStartSeconds: Int = 0,
    /** True while the YouTube player screen is shown; false = minimized (playback continues, widget shown). */
    val youTubeScreenVisible: Boolean = false,
    /** Bumped to force a fresh YouTube player session (e.g. "play from start" on the active video). */
    val youTubeSessionNonce: Int = 0,
    val youTubePlayback: YouTubePlaybackSnapshot = YouTubePlaybackSnapshot(),
    val podcastSearchResults: List<PodcastSearchResult> = emptyList(),
    val isSearchingPodcasts: Boolean = false,
    val podcastSearchError: String? = null,
    val webDavConfig: WebDavConfig = WebDavConfig(),
    val isWebDavSyncing: Boolean = false,
    val lastWebDavSyncMs: Long = 0L,
    val webDavSyncMessage: String? = null,
    val clockSettingsSyncNonce: Int = 0
) {
    /** Tabs actually shown, in order. Home is always shown. */
    val visibleTabs: List<MainTab>
        get() = tabOrder.filter { (it != MainTab.DISC || com.feedlauncher.app.ui.screens.DiscTabSupported) && (it == MainTab.HOME || it !in disabledTabs) }
}

private const val DEFAULT_RECIPE_BOARD_ID = "recipes-default"

private const val WEATHER_MAX_AGE_MS = 30 * 60 * 1000L

/** Number of favorite apps that fit in the Home row. */
const val MAX_FAVORITE_APPS = 6

class FeedLauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesStore(application)
    private val client = FreshRssClient()
    private val webDavClient = WebDavSyncClient()
    private var thumbnailEnrichJob: Job? = null
    private var webDavSyncJob: Job? = null
    private var debouncedWebDavSyncJob: Job? = null
    private var podcastSearchJob: Job? = null
    private var prefetchArticlesJob: Job? = null
    private val checkedNoThumbnailLinks = mutableSetOf<String>()
    private val weatherClient = WeatherClient()
    private var weatherJob: Job? = null
    private var weatherSearchJob: Job? = null
    private val initialWeatherLocation = prefs.getWeatherLocation()

    private val _uiState = MutableStateFlow(
        FeedLauncherUiState(
            weatherLocation = initialWeatherLocation,
            weather = loadCachedWeather(initialWeatherLocation),
            weatherFahrenheit = prefs.isWeatherFahrenheit(),
            favoriteApps = prefs.getFavoriteApps(),
            themeMode = prefs.getThemeMode(),
            themeAccent = prefs.getThemeAccent(),
            tabBarPosition = prefs.getTabBarPosition(),
            showTabLabels = prefs.getTabLabels(),
            tabBarVisibility = prefs.getTabBarVisibility(),
            youtubeEnabled = prefs.isYoutubeEnabled(),
            tabOrder = prefs.getTabOrder(),
            disabledTabs = prefs.getDisabledTabs(),
            savedIds = prefs.getSavedIds(),
            defaultFullArticle = prefs.isDefaultFullArticle(),
            showFullText = prefs.isDefaultFullArticle(),
            customCategories = prefs.getCustomCategories(),
            recipes = prefs.getRecipes(),
            savedBoards = prefs.getSavedBoards(),
            savedEntries = prefs.getSavedArticles(),
            podcastChannels = prefs.getPodcastChannels(),
            podcastEpisodes = prefs.getPodcastEpisodes(),
            playedPodcastEpisodeIds = prefs.getPlayedPodcastIds(),
            podcastPositionsMs = prefs.getPodcastPositions(),
            webDavConfig = prefs.loadWebDavConfig(),
            lastWebDavSyncMs = prefs.getLastWebDavSyncMs()
        )
    )
    val uiState: StateFlow<FeedLauncherUiState> = _uiState.asStateFlow()

    private val audioPlayer = PodcastAudioPlayer(
        context = application,
        scope = viewModelScope,
        onProgressUpdate = { episodeId, positionMs, durationMs ->
            recordPodcastProgress(episodeId, positionMs, durationMs)
        },
        onEpisodeCompleted = { episodeId ->
            markPodcastEpisodePlayedInternal(episodeId, played = true)
        }
    )

    override fun onCleared() {
        super.onCleared()
        audioPlayer.release()
    }


    init {
        // Keep the Home weather fresh while the app is running (fetches only when the data is older than 30 minutes)
        viewModelScope.launch {
            while (true) {
                refreshWeather()
                delay(10 * 60 * 1000L)
            }
        }
        viewModelScope.launch {
            audioPlayer.state.collect { pb ->
                _uiState.update { it.copy(playbackState = pb) }
            }
        }
        // Recipes live in recipe boards: move any recipe that has no board yet (legacy data, sync from older devices) into
        // the default recipe board.
        viewModelScope.launch {
            _uiState
                .map { st -> st.recipes.any { it.boardId.isNullOrBlank() } }
                .distinctUntilChanged()
                .collect { hasOrphans -> if (hasOrphans) ensureRecipeBoard() }
        }
        restoreFromBackup(manual = false)
        if (prefs.loadWebDavConfig().isConfigured()) {
            syncWithWebDav(manual = false)
        }
        val savedConfig = prefs.loadConfig()
        if (savedConfig != null) {
            _uiState.update { cur ->
                val rewrittenSaved = if (!savedConfig.isDemo && savedConfig.serverUrl.isNotBlank()) {
                    cur.savedEntries.map { entry ->
                        val rewrittenIcon = FreshRssClient.rewriteIconUrlForServer(
                            savedConfig.serverUrl,
                            entry.article.sourceIconUrl
                        )
                        if (rewrittenIcon != entry.article.sourceIconUrl) {
                            entry.copy(article = entry.article.copy(sourceIconUrl = rewrittenIcon))
                        } else entry
                    }
                } else cur.savedEntries
                cur.copy(isLoggedIn = true, config = savedConfig, savedEntries = rewrittenSaved)
            }
            if (savedConfig.isDemo) {
                loadDemoData()
            } else {
                refreshAll()
            }
        }
    }

    fun cycleThemeMode() {
        val next = when (_uiState.value.themeMode) {
            AppThemeMode.CLEAN -> AppThemeMode.DARK
            AppThemeMode.DARK -> AppThemeMode.AMOLED
            AppThemeMode.AMOLED -> AppThemeMode.CLEAN
        }
        setThemeMode(next)
    }

    fun setThemeAccent(id: String) {
        prefs.setThemeAccent(id)
        _uiState.update { it.copy(themeAccent = id) }
        scheduleWebDavSync()
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.setThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
        scheduleWebDavSync()
    }

    fun setTabEnabled(tab: MainTab, enabled: Boolean) {
        if (tab == MainTab.HOME) return
        val next = if (enabled) _uiState.value.disabledTabs - tab else _uiState.value.disabledTabs + tab
        prefs.setDisabledTabs(next)
        _uiState.update { it.copy(disabledTabs = next, currentTab = if (!enabled && it.currentTab == tab) MainTab.HOME else it.currentTab) }
        if (!enabled && tab == MainTab.PODCASTS) {
            // its player widget would be unreachable, so stop what is playing
            stopAudioPlayback()
            closeYouTubeEpisode()
        }
    }

    /** Moves [tab] one step earlier (delta = -1) or later (delta = +1) in the order. */
    fun moveTab(tab: MainTab, delta: Int) {
        val order = _uiState.value.tabOrder.toMutableList()
        val from = order.indexOf(tab)
        val to = (from + delta).coerceIn(0, order.lastIndex)
        if (from < 0 || from == to) return
        order.removeAt(from)
        order.add(to, tab)
        prefs.setTabOrder(order)
        _uiState.update { it.copy(tabOrder = order) }
    }

    fun setTabLabels(value: Boolean) {
        prefs.setTabLabels(value)
        _uiState.update { it.copy(showTabLabels = value) }
    }

    fun setTabBarPosition(value: TabBarPosition) {
        prefs.setTabBarPosition(value)
        _uiState.update { it.copy(tabBarPosition = value) }
    }

    fun setTabBarVisibility(value: TabBarVisibility) {
        prefs.setTabBarVisibility(value)
        _uiState.update { it.copy(tabBarVisibility = value) }
    }

    // --- Weather ---

    private fun loadCachedWeather(location: WeatherLocation?): WeatherData? {
        if (location == null) return null
        val (raw, fetchedAt) = prefs.getWeatherCache() ?: return null
        return try {
            WeatherClient.parse(raw, location, fetchedAt)
        } catch (_: Exception) {
            null
        }
    }

    /** Fetches the forecast for the chosen city; skipped while the data is fresh unless [force]. */
    fun refreshWeather(force: Boolean = false) {
        val location = _uiState.value.weatherLocation ?: return
        val age = System.currentTimeMillis() - (_uiState.value.weather?.fetchedAtMs ?: 0L)
        if (!force && age < WEATHER_MAX_AGE_MS) return
        if (weatherJob?.isActive == true) return
        weatherJob = viewModelScope.launch {
            _uiState.update { it.copy(isWeatherLoading = true, weatherError = null) }
            try {
                val raw = weatherClient.fetchRaw(location)
                val now = System.currentTimeMillis()
                val data = WeatherClient.parse(raw, location, now)
                prefs.setWeatherCache(raw, now)
                _uiState.update {
                    if (it.weatherLocation == location) it.copy(weather = data, isWeatherLoading = false)
                    else it.copy(isWeatherLoading = false)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isWeatherLoading = false, weatherError = str(R.string.weather_error)) }
            }
        }
    }

    fun searchWeatherCity(query: String) {
        weatherSearchJob?.cancel()
        val q = query.trim()
        if (q.length < 2) {
            _uiState.update { it.copy(weatherSearchResults = emptyList(), isWeatherSearching = false, weatherSearchError = null) }
            return
        }
        weatherSearchJob = viewModelScope.launch {
            delay(350L)
            _uiState.update { it.copy(isWeatherSearching = true, weatherSearchError = null) }
            try {
                val results = weatherClient.searchCity(q, java.util.Locale.getDefault().language)
                _uiState.update {
                    it.copy(
                        weatherSearchResults = results,
                        isWeatherSearching = false,
                        weatherSearchError = if (results.isEmpty()) str(R.string.weather_no_results) else null
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isWeatherSearching = false, weatherSearchError = str(R.string.weather_error)) }
            }
        }
    }

    fun selectWeatherLocation(location: WeatherLocation) {
        prefs.setWeatherLocation(location)
        _uiState.update {
            it.copy(
                weatherLocation = location,
                weather = null,
                weatherError = null,
                weatherSearchResults = emptyList(),
                weatherSearchError = null
            )
        }
        refreshWeather(force = true)
    }

    fun clearWeatherLocation() {
        prefs.setWeatherLocation(null)
        _uiState.update { it.copy(weatherLocation = null, weather = null, weatherError = null) }
    }

    fun clearWeatherSearch() {
        weatherSearchJob?.cancel()
        _uiState.update { it.copy(weatherSearchResults = emptyList(), isWeatherSearching = false, weatherSearchError = null) }
    }

    fun setWeatherFahrenheit(value: Boolean) {
        prefs.setWeatherFahrenheit(value)
        _uiState.update { it.copy(weatherFahrenheit = value) }
    }

    fun openWeather() {
        _uiState.update { it.copy(isWeatherOpen = true) }
        refreshWeather()
    }

    fun closeWeather() {
        _uiState.update { it.copy(isWeatherOpen = false, weatherSearchResults = emptyList(), weatherSearchError = null) }
    }

    // --- Favorite apps on Home ---

    /** Adds / removes an app ("package/activity") from the Home favorites (at most [MAX_FAVORITE_APPS]). */
    fun toggleFavoriteApp(key: String) {
        val current = _uiState.value.favoriteApps
        val next = when {
            key in current -> current - key
            current.size >= MAX_FAVORITE_APPS -> current
            else -> current + key
        }
        if (next == current) return
        prefs.setFavoriteApps(next)
        _uiState.update { it.copy(favoriteApps = next) }
    }

    fun setYoutubeEnabled(value: Boolean) {
        prefs.setYoutubeEnabled(value)
        _uiState.update {
            // turning YouTube off also stops any running video
            if (!value && it.openYouTubeEpisode != null) {
                it.copy(
                    youtubeEnabled = false,
                    openYouTubeEpisode = null,
                    openYouTubeStartSeconds = 0,
                    youTubeScreenVisible = false,
                    youTubePlayback = YouTubePlaybackSnapshot()
                )
            } else {
                it.copy(youtubeEnabled = value)
            }
        }
    }

    fun toggleDefaultFullArticle() {
        val next = !_uiState.value.defaultFullArticle
        prefs.setDefaultFullArticle(next)
        _uiState.update { it.copy(defaultFullArticle = next, showFullText = next) }
        scheduleWebDavSync()
    }

    fun onClockOrWallpaperChanged() {
        scheduleWebDavSync()
    }

    fun saveWebDavConfig(
        serverUrl: String,
        username: String,
        password: String,
        enabled: Boolean
    ) {
        val cfg = WebDavConfig(
            serverUrl = serverUrl.trim(),
            username = username.trim(),
            password = password,
            enabled = enabled
        )
        prefs.saveWebDavConfig(cfg)
        _uiState.update {
            it.copy(
                webDavConfig = cfg,
                webDavSyncMessage = if (enabled) str(R.string.webdav_saved) else str(R.string.webdav_disabled)
            )
        }
        if (cfg.isConfigured()) {
            syncWithWebDav(manual = true)
        }
    }

    private fun scheduleWebDavSync(delayMs: Long = 2200L) {
        if (!_uiState.value.webDavConfig.isConfigured()) return
        debouncedWebDavSyncJob?.cancel()
        debouncedWebDavSyncJob = viewModelScope.launch {
            delay(delayMs)
            syncWithWebDav(manual = false)
        }
    }

    fun syncWithWebDav(manual: Boolean = true) {
        val cfg = _uiState.value.webDavConfig
        if (!cfg.isConfigured()) {
            if (manual) {
                _uiState.update {
                    it.copy(
                        webDavSyncMessage = str(R.string.webdav_missing_url),
                        statusMessage = str(R.string.webdav_configure_first)
                    )
                }
            }
            return
        }
        if (webDavSyncJob?.isActive == true) return
        webDavSyncJob = viewModelScope.launch {
            _uiState.update { it.copy(isWebDavSyncing = true) }
            try {
                val outcome = webDavClient.sync(getApplication(), cfg, prefs.sqlite, prefs)
                if (outcome.success) {
                    prefs.saveLastWebDavSyncMs(outcome.syncedAtMs)
                    val freshRecipes = prefs.getRecipes()
                    val freshBoards = prefs.getSavedBoards()
                    val freshEntries = prefs.getSavedArticles()
                    val freshChannels = prefs.getPodcastChannels()
                    val freshPlayed = prefs.getPlayedPodcastIds()
                    val freshPositions = prefs.getPodcastPositions()
                    val freshTheme = prefs.getThemeMode()
                    val freshFullDefault = prefs.isDefaultFullArticle()
                    val freshCustomCats = prefs.getCustomCategories()
                    val freshSavedIds = freshEntries.map { it.article.id }.toSet()

                    _uiState.update { cur ->
                        val updatedOpenRecipe = cur.openRecipe?.let { open ->
                            freshRecipes.find { it.id == open.id }
                        }
                        cur.copy(
                            themeMode = freshTheme,
                            themeAccent = prefs.getThemeAccent(),
                            defaultFullArticle = freshFullDefault,
                            customCategories = freshCustomCats,
                            recipes = freshRecipes,
                            openRecipe = updatedOpenRecipe ?: cur.openRecipe,
                            savedBoards = freshBoards,
                            savedEntries = freshEntries,
                            savedIds = freshSavedIds,
                            podcastChannels = freshChannels,
                            playedPodcastEpisodeIds = freshPlayed,
                            podcastPositionsMs = freshPositions,
                            isWebDavSyncing = false,
                            lastWebDavSyncMs = outcome.syncedAtMs,
                            webDavSyncMessage = outcome.message,
                            clockSettingsSyncNonce = if (outcome.wallpaperOrClockChanged) {
                                cur.clockSettingsSyncNonce + 1
                            } else cur.clockSettingsSyncNonce,
                            statusMessage = if (manual) outcome.message else cur.statusMessage
                        )
                    }
                    if ((outcome.podcastsChanged || _uiState.value.podcastEpisodes.isEmpty()) && freshChannels.isNotEmpty()) {
                        refreshPodcasts()
                    }
                } else {
                    _uiState.update { cur ->
                        cur.copy(
                            isWebDavSyncing = false,
                            webDavSyncMessage = outcome.message,
                            statusMessage = if (manual) outcome.message else cur.statusMessage
                        )
                    }
                }
            } catch (e: Exception) {
                val msg = str(R.string.webdav_sync_error, e.message ?: "error")
                _uiState.update { cur ->
                    cur.copy(
                        isWebDavSyncing = false,
                        webDavSyncMessage = msg,
                        statusMessage = if (manual) msg else cur.statusMessage
                    )
                }
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun login(serverUrl: String, username: String, apiPassword: String) {
        if (serverUrl.isBlank() || username.isBlank() || apiPassword.isBlank()) {
            _uiState.update { it.copy(loginError = str(R.string.login_error_empty)) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loginError = null) }
            try {
                val normalized = serverUrl.trim().trimEnd('/')
                val token = client.login(normalized, username.trim(), apiPassword)
                val config = ServerConfig(
                    serverUrl = normalized,
                    username = username.trim(),
                    apiPassword = apiPassword,
                    authToken = token,
                    isDemo = false
                )
                prefs.saveConfig(config)
                _uiState.update { cur ->
                    val rewrittenSaved = cur.savedEntries.map { entry ->
                        val rewrittenIcon = FreshRssClient.rewriteIconUrlForServer(
                            config.serverUrl,
                            entry.article.sourceIconUrl
                        )
                        if (rewrittenIcon != entry.article.sourceIconUrl) {
                            entry.copy(article = entry.article.copy(sourceIconUrl = rewrittenIcon))
                        } else entry
                    }
                    cur.copy(
                        isLoggedIn = true,
                        config = config,
                        savedEntries = rewrittenSaved,
                        isLoading = false,
                        loginError = null
                    )
                }
                refreshAll()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loginError = e.message ?: str(R.string.login_error_connect)
                    )
                }
            }
        }
    }

    fun startDemoMode() {
        val demoConfig = ServerConfig(isDemo = true, username = "Demo")
        prefs.saveConfig(demoConfig)
        _uiState.update {
            it.copy(
                isLoggedIn = true,
                config = demoConfig,
                loginError = null
            )
        }
        loadDemoData()
    }

    private fun mergeWithCustomCategories(
        serverCategories: List<FeedCategory>,
        customLabels: Set<String>
    ): List<FeedCategory> {
        val byLabel = linkedMapOf<String, FeedCategory>()
        serverCategories
            .filterNot { FreshRssClient.isInternalFeedBookLabel(it.label) || FreshRssClient.isInternalFeedBookLabel(it.id) }
            .forEach { cat ->
                byLabel[cat.label.lowercase()] = cat
            }
        customLabels.forEach { rawLabel ->
            val clean = rawLabel.trim()
            if (clean.isNotBlank() && !FreshRssClient.isInternalFeedBookLabel(clean) && !byLabel.containsKey(clean.lowercase())) {
                byLabel[clean.lowercase()] = FeedCategory(
                    id = FreshRssClient.labelToCategoryId(clean),
                    label = clean,
                    unreadCount = 0
                )
            }
        }
        return byLabel.values.sortedBy { it.label.lowercase() }
    }

    private fun loadDemoData() {
        val savedIds = _uiState.value.savedIds
        val subs = applySubscriptionOrder(_uiState.value.subscriptions.ifEmpty { DemoData.subscriptions })
        val serverCats = subs.flatMap { it.categories }.distinctBy { it.label.lowercase() }
        val cats = mergeWithCustomCategories(serverCats, _uiState.value.customCategories)
        val demoArticles = DemoData.articles().map { it.copy(isSaved = savedIds.contains(it.id)) }
        _uiState.update {
            it.copy(
                subscriptions = subs,
                categories = cats,
                articles = demoArticles,
                continuation = null,
                isLoading = false,
                isRefreshing = false
            )
        }
    }

    fun logout() {
        prefs.clearConfig()
        _uiState.update {
            FeedLauncherUiState(
                themeMode = it.themeMode,
                themeAccent = it.themeAccent,
                tabBarPosition = it.tabBarPosition,
                showTabLabels = it.showTabLabels,
                tabBarVisibility = it.tabBarVisibility,
                youtubeEnabled = it.youtubeEnabled,
                tabOrder = it.tabOrder,
                disabledTabs = it.disabledTabs,
                weatherLocation = it.weatherLocation,
                weather = it.weather,
                weatherFahrenheit = it.weatherFahrenheit,
                favoriteApps = it.favoriteApps,
                savedIds = it.savedIds,
                recipes = it.recipes,
                savedBoards = it.savedBoards,
                savedEntries = it.savedEntries,
                podcastChannels = it.podcastChannels,
                podcastEpisodes = it.podcastEpisodes,
                playedPodcastEpisodeIds = it.playedPodcastEpisodeIds,
                podcastPositionsMs = it.podcastPositionsMs,
                webDavConfig = it.webDavConfig,
                lastWebDavSyncMs = it.lastWebDavSyncMs,
                clockSettingsSyncNonce = it.clockSettingsSyncNonce
            )
        }
    }

    fun openMenu() {
        _uiState.update { it.copy(isMenuOpen = true) }
    }

    fun closeMenu() {
        _uiState.update { it.copy(isMenuOpen = false) }
    }

    fun goHome() {
        _uiState.update {
            it.copy(
                currentTab = MainTab.HOME,
                isMenuOpen = false,
                openArticle = null,
                openRecipe = null,
                youTubeScreenVisible = false,
                isFullAudioPlayerOpen = false,
                articlePendingBoardSave = null,
                isWeatherOpen = false,
                homePressNonce = it.homePressNonce + 1
            )
        }
    }

    fun selectTab(tab: MainTab) {
        val current = _uiState.value
        _uiState.update { it.copy(currentTab = tab) }
        // reload at most once a minute when switching tabs; the refresh button forces it
        if (tab == MainTab.GAMES) loadGames(force = false)

        if (tab == MainTab.PODCASTS && current.podcastChannels.isNotEmpty() && current.podcastEpisodes.isEmpty()) {
            refreshPodcasts()
            return
        }
        if (current.config?.isDemo == true) return
        if (tab == MainTab.FEED && current.articles.isEmpty()) {
            loadStream(reset = true)
        }
    }

    private var gamesJob: Job? = null

    /** (Re)loads the Games tab: installed games on Android, the Steam library on desktop. */
    private var gamesLoadedAt = 0L

    fun loadGames(force: Boolean = true) {
        if (gamesJob?.isActive == true) return
        val state = _uiState.value
        if (!force && (state.games.isNotEmpty() || state.roms.isNotEmpty()) &&
            System.currentTimeMillis() - gamesLoadedAt < 60_000L) return
        gamesJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingGames = true) }
            val loaded = try {
                loadInstalledGames(getApplication())
            } catch (_: Exception) {
                emptyList()
            }
            val roms = try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.feedlauncher.app.data.scanRoms(
                        java.io.File(com.feedlauncher.app.data.RomSettings.folder(getApplication()))
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
            gamesLoadedAt = System.currentTimeMillis()
            // keep the old lists when nothing changed so the Games tab does not recompose / reload covers for nothing
            _uiState.update {
                it.copy(
                    games = if (it.games.map { g -> g.id } == loaded.map { g -> g.id }) it.games else loaded,
                    roms = if (it.roms.map { r -> r.path } == roms.map { r -> r.path }) it.roms else roms,
                    isLoadingGames = false
                )
            }
        }
    }

    /** Starts a ROM in the emulator chosen for its console; failures are reported as a status message. */
    fun launchRomEntry(rom: com.feedlauncher.app.data.RomEntry) {
        val error = com.feedlauncher.app.data.launchRom(getApplication(), rom)
        if (error != null) _uiState.update { it.copy(statusMessage = error) }
    }

    fun launchGameEntry(game: GameEntry) {
        launchGame(getApplication(), game)
    }

    fun toggleUnreadOnly() {
        _uiState.update { it.copy(unreadOnly = !it.unreadOnly) }
        if (_uiState.value.config?.isDemo != true) {
            loadStream(reset = true)
        }
    }

    fun selectStreamFilter(streamId: String, title: String) {
        _uiState.update {
            it.copy(
                currentTab = MainTab.FEED,
                isMenuOpen = false,
                selectedStreamId = streamId,
                selectedStreamTitle = title
            )
        }
        if (_uiState.value.config?.isDemo != true) {
            loadStream(reset = true)
        }
    }

    fun toggleSearchVisibility() {
        _uiState.update {
            val next = !it.isSearchVisible
            it.copy(
                isSearchVisible = next,
                searchQuery = if (!next) "" else it.searchQuery
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun refreshAll() {
        val cfg = _uiState.value.config ?: return
        if (cfg.isDemo) {
            loadDemoData()
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            try {
                val snapshot = client.fetchSubscriptionsSnapshot(cfg.serverUrl, cfg.authToken)
                val subs = applySubscriptionOrder(snapshot.subscriptions)
                val categories = mergeWithCustomCategories(
                    snapshot.serverCategories,
                    _uiState.value.customCategories
                )
                val iconMap = subs.associate { it.id to it.iconUrl }

                val state = _uiState.value
                val streamId = state.selectedStreamId
                val unreadOnly = state.unreadOnly

                val streamResp = client.fetchStream(
                    serverUrl = cfg.serverUrl,
                    authToken = cfg.authToken,
                    streamId = streamId,
                    unreadOnly = unreadOnly,
                    continuation = null,
                    iconByFeedId = iconMap,
                    savedIds = state.savedIds
                )

                val cachedThumbs = prefs.getThumbnailCache()
                val hydratedItems = streamResp.items.map { art ->
                    if (art.imageUrl.isNullOrBlank() && art.link.isNotBlank()) {
                        cachedThumbs[art.link]?.let { art.copy(imageUrl = it) } ?: art
                    } else {
                        art
                    }
                }

                _uiState.update {
                    it.copy(
                        subscriptions = subs,
                        categories = categories,
                        articles = hydratedItems,
                        continuation = streamResp.continuation,
                        isRefreshing = false,
                        isLoading = false
                    )
                }
                enrichMissingThumbnails(hydratedItems)
                if (_uiState.value.webDavConfig.isConfigured()) {
                    syncWithWebDav(manual = false)
                }
                if (_uiState.value.defaultFullArticle) {
                    prefetchTopFullArticles(hydratedItems)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        isLoading = false,
                        statusMessage = e.message ?: str(R.string.vm_freshrss_sync_error)
                    )
                }
            }
        }
    }

    fun loadStream(reset: Boolean) {
        val cfg = _uiState.value.config ?: return
        if (cfg.isDemo) return

        val state = _uiState.value
        val cont = if (reset) null else state.continuation
        if (!reset && (cont == null || state.isLoadingMore)) return

        viewModelScope.launch {
            _uiState.update {
                if (reset) it.copy(isLoading = true) else it.copy(isLoadingMore = true)
            }
            try {
                val iconMap = _uiState.value.subscriptions.associate { it.id to it.iconUrl }
                val streamId = _uiState.value.selectedStreamId
                val unreadOnly = _uiState.value.unreadOnly

                val resp = client.fetchStream(
                    serverUrl = cfg.serverUrl,
                    authToken = cfg.authToken,
                    streamId = streamId,
                    unreadOnly = unreadOnly,
                    continuation = cont,
                    iconByFeedId = iconMap,
                    savedIds = _uiState.value.savedIds
                )

                val cachedThumbs = prefs.getThumbnailCache()
                val hydratedRespItems = resp.items.map { art ->
                    if (art.imageUrl.isNullOrBlank() && art.link.isNotBlank()) {
                        cachedThumbs[art.link]?.let { art.copy(imageUrl = it) } ?: art
                    } else {
                        art
                    }
                }

                _uiState.update { cur ->
                    val merged = if (reset) {
                        hydratedRespItems
                    } else {
                        val existingIds = cur.articles.mapTo(HashSet()) { it.id }
                        cur.articles + hydratedRespItems.filterNot { existingIds.contains(it.id) }
                    }
                    cur.copy(
                        articles = merged,
                        continuation = resp.continuation,
                        isLoading = false,
                        isLoadingMore = false
                    )
                }
                enrichMissingThumbnails(hydratedRespItems)
                if (_uiState.value.defaultFullArticle) {
                    prefetchTopFullArticles(hydratedRespItems)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        statusMessage = e.message ?: str(R.string.vm_load_stream_error)
                    )
                }
            }
        }
    }

    fun openArticle(article: Article) {
        val cached = _uiState.value.fullHtmlCache[article.id]
        val preferFull = _uiState.value.defaultFullArticle
        val canFetch = _uiState.value.config?.isDemo != true &&
            article.link.startsWith("http", ignoreCase = true)
        val shouldAutoFetch = preferFull && cached == null && canFetch

        _uiState.update {
            it.copy(
                openArticle = article,
                isExtractingFullText = shouldAutoFetch,
                fullTextError = null,
                showFullText = preferFull
            )
        }

        if (!article.isRead) {
            toggleRead(article, forceRead = true)
        }

        if (shouldAutoFetch) {
            fetchFullArticle(article)
        }
    }

    fun fetchFullArticle(article: Article) {
        if (article.link.isBlank()) return
        val existing = _uiState.value.fullHtmlCache[article.id]
        if (existing != null) {
            _uiState.update {
                it.copy(
                    isExtractingFullText = false,
                    fullTextError = null,
                    showFullText = true
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isExtractingFullText = true,
                    fullTextError = null,
                    showFullText = true
                )
            }
            try {
                val extractedHtml = ArticleExtractor.fetchFullArticleHtml(article.link)
                val extractedLen = Jsoup.parse(extractedHtml).text().trim().length
                val rssLen = Jsoup.parse(article.htmlContent).text().trim().length
                val bestHtml = if (rssLen > 1200 && extractedLen < rssLen * 0.7) {
                    article.htmlContent
                } else {
                    extractedHtml
                }
                _uiState.update { cur ->
                    cur.copy(
                        fullHtmlCache = cur.fullHtmlCache + (article.id to bestHtml),
                        isExtractingFullText = false,
                        fullTextError = null,
                        showFullText = true
                    )
                }
            } catch (e: Exception) {
                _uiState.update { cur ->
                    cur.copy(
                        isExtractingFullText = false,
                        fullTextError = e.message ?: str(R.string.vm_full_article_error)
                    )
                }
            }
        }
    }

    private fun prefetchTopFullArticles(items: List<Article>) {
        if (_uiState.value.config?.isDemo == true) return
        val cacheSnapshot = _uiState.value.fullHtmlCache
        val candidates = items.filter {
            !cacheSnapshot.containsKey(it.id) &&
                it.link.startsWith("http", ignoreCase = true)
        }.take(6)

        if (candidates.isEmpty()) return

        prefetchArticlesJob?.cancel()
        prefetchArticlesJob = viewModelScope.launch {
            val semaphore = Semaphore(2)
            val fetchedPairs = coroutineScope {
                candidates.map { article ->
                    async {
                        semaphore.withPermit {
                            try {
                                val html = ArticleExtractor.fetchFullArticleHtml(article.link)
                                val extractedLen = Jsoup.parse(html).text().trim().length
                                val rssLen = Jsoup.parse(article.htmlContent).text().trim().length
                                val best = if (rssLen > 1200 && extractedLen < rssLen * 0.7) {
                                    article.htmlContent
                                } else {
                                    html
                                }
                                article.id to best
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }
                }.awaitAll().filterNotNull().toMap()
            }

            if (fetchedPairs.isNotEmpty()) {
                _uiState.update { cur ->
                    val mergedCache = cur.fullHtmlCache + fetchedPairs
                    val currentlyOpenId = cur.openArticle?.id
                    val openNowReady = currentlyOpenId != null && fetchedPairs.containsKey(currentlyOpenId)
                    cur.copy(
                        fullHtmlCache = mergedCache,
                        isExtractingFullText = if (openNowReady) false else cur.isExtractingFullText,
                        fullTextError = if (openNowReady) null else cur.fullTextError
                    )
                }
            }
        }
    }

    fun toggleFullTextMode() {
        val cur = _uiState.value
        val article = cur.openArticle ?: return
        if (!cur.showFullText) {
            val cached = cur.fullHtmlCache[article.id]
            if (cached != null) {
                _uiState.update { it.copy(showFullText = true, fullTextError = null) }
            } else {
                fetchFullArticle(article)
            }
        } else {
            _uiState.update { it.copy(showFullText = false) }
        }
    }

    fun closeArticle() {
        _uiState.update {
            it.copy(
                openArticle = null,
                isExtractingFullText = false,
                fullTextError = null
            )
        }
    }

    fun toggleRead(article: Article, forceRead: Boolean? = null) {
        val newRead = forceRead ?: !article.isRead
        updateArticleLocally(article.id) { it.copy(isRead = newRead) }

        val cfg = _uiState.value.config ?: return
        if (cfg.isDemo) return

        viewModelScope.launch {
            try {
                client.editTag(
                    serverUrl = cfg.serverUrl,
                    authToken = cfg.authToken,
                    articleId = article.id,
                    tag = FreshRssClient.TAG_READ,
                    add = newRead
                )
            } catch (e: Exception) {
                updateArticleLocally(article.id) { it.copy(isRead = !newRead) }
                _uiState.update { it.copy(statusMessage = str(R.string.vm_toggle_read_error)) }
            }
        }
    }

    fun openSaveToBoardPicker(article: Article) {
        _uiState.update { it.copy(articlePendingBoardSave = article) }
    }

    fun dismissSaveToBoardPicker() {
        _uiState.update { it.copy(articlePendingBoardSave = null) }
    }


    private fun persistAndBackupLocalData(
        recipes: List<Recipe> = _uiState.value.recipes,
        boards: List<SavedBoard> = _uiState.value.savedBoards,
        entries: List<SavedArticleEntry> = _uiState.value.savedEntries,
        podcastChannels: List<PodcastChannel> = _uiState.value.podcastChannels,
        playedPodcastIds: Set<String> = _uiState.value.playedPodcastEpisodeIds,
        subscriptionOrder: List<String> = prefs.getSubscriptionOrder()
    ) {
        prefs.saveRecipes(recipes)
        prefs.saveSavedBoards(boards)
        prefs.saveSavedArticles(entries)
        prefs.savePodcastChannels(podcastChannels)
        prefs.savePlayedPodcastIds(playedPodcastIds)
        if (subscriptionOrder.isNotEmpty()) {
            prefs.saveSubscriptionOrder(subscriptionOrder)
        }
        viewModelScope.launch {
            try {
                BackupManager.exportBackup(
                    context = getApplication(),
                    recipes = recipes,
                    boards = boards,
                    entries = entries,
                    podcastChannels = podcastChannels,
                    playedPodcastIds = playedPodcastIds,
                    subscriptionOrder = subscriptionOrder
                )
            } catch (_: Exception) {
                // Ignore storage permission or external dir errors
            }
        }
        scheduleWebDavSync()
    }

    fun restoreFromBackup(manual: Boolean = true) {
        viewModelScope.launch {
            try {
                val restored: BackupManager.RestoredBackup? = BackupManager.importBackup(getApplication())
                if (restored == null) {
                    if (manual) {
                        _uiState.update { it.copy(statusMessage = str(R.string.vm_backup_not_found)) }
                    }
                    return@launch
                }
                val cur = _uiState.value
                val backupRecipes: List<Recipe> = restored.recipes
                val backupBoards: List<SavedBoard> = restored.boards
                val backupEntries: List<SavedArticleEntry> = restored.entries

                val mergedRecipes: List<Recipe> = (cur.recipes + backupRecipes).distinctBy { r: Recipe ->
                    r.sourceUrl.trim().lowercase().ifBlank { r.id }
                }
                val mergedBoards: List<SavedBoard> = (cur.savedBoards + backupBoards).distinctBy { b: SavedBoard ->
                    b.name.trim().lowercase()
                }
                val boardIdMap = mutableMapOf<String, String>()
                backupBoards.forEach { oldB: SavedBoard ->
                    val match: SavedBoard? = mergedBoards.find { newB: SavedBoard ->
                        newB.name.equals(oldB.name, ignoreCase = true)
                    }
                    if (match != null) {
                        boardIdMap[oldB.id] = match.id
                    }
                }
                val remappedBackupEntries: List<SavedArticleEntry> = backupEntries.map { e: SavedArticleEntry ->
                    val mappedBoards: Set<String> = e.boardIds.map { id: String -> boardIdMap[id] ?: id }.toSet()
                    e.copy(boardIds = mappedBoards, article = e.article.copy(isSaved = true))
                }
                val groupedByKey: Map<String, List<SavedArticleEntry>> =
                    (cur.savedEntries + remappedBackupEntries).groupBy { entry: SavedArticleEntry ->
                        entry.article.link.trim().lowercase().ifBlank { entry.article.id }
                    }
                val mergedEntries: List<SavedArticleEntry> = groupedByKey.values.map { group: List<SavedArticleEntry> ->
                    val primary: SavedArticleEntry = group.first()
                    val allBoards: Set<String> = group.flatMap { g: SavedArticleEntry -> g.boardIds }.toSet()
                    primary.copy(boardIds = allBoards, article = primary.article.copy(isSaved = true))
                }

                val mergedPodcastChannels: List<PodcastChannel> =
                    (cur.podcastChannels + restored.podcastChannels).distinctBy { c: PodcastChannel ->
                        c.feedUrl.trim().lowercase()
                    }
                val mergedPlayedPodcasts: Set<String> = cur.playedPodcastEpisodeIds + restored.playedPodcastIds

                prefs.saveRecipes(mergedRecipes)
                prefs.saveSavedBoards(mergedBoards)
                prefs.saveSavedArticles(mergedEntries)
                if (restored.subscriptionOrder.isNotEmpty() && prefs.getSubscriptionOrder().isEmpty()) {
                    prefs.saveSubscriptionOrder(restored.subscriptionOrder)
                }
                prefs.savePodcastChannels(mergedPodcastChannels)
                prefs.savePlayedPodcastIds(mergedPlayedPodcasts)
                _uiState.update { state: FeedLauncherUiState ->
                    state.copy(
                        recipes = mergedRecipes,
                        savedBoards = mergedBoards,
                        savedEntries = mergedEntries,
                        savedIds = mergedEntries.map { entry: SavedArticleEntry -> entry.article.id }.toSet(),
                        podcastChannels = mergedPodcastChannels,
                        playedPodcastEpisodeIds = mergedPlayedPodcasts,
                        statusMessage = if (manual) {
                            str(R.string.vm_backup_restored, mergedRecipes.size, mergedBoards.size, mergedPodcastChannels.size)
                        } else state.statusMessage
                    )
                }
                if (mergedPodcastChannels.isNotEmpty() && cur.podcastEpisodes.isEmpty()) {
                    refreshPodcasts()
                }
                if (manual) {
                    scheduleWebDavSync(delayMs = 500L)
                }
            } catch (e: Exception) {
                if (manual) {
                    _uiState.update { it.copy(statusMessage = str(R.string.vm_backup_error, e.message.orEmpty())) }
                }
            }
        }
    }

    private fun ensureRecipeBoard() {
        val cur = _uiState.value
        val orphans = cur.recipes.filter { it.boardId.isNullOrBlank() }
        if (orphans.isEmpty()) return
        val board = cur.savedBoards.find { it.id == DEFAULT_RECIPE_BOARD_ID }
            ?: SavedBoard(id = DEFAULT_RECIPE_BOARD_ID, name = str(R.string.tab_recipes), type = BoardType.RECIPES)
        val boards = if (cur.savedBoards.any { it.id == board.id }) cur.savedBoards else cur.savedBoards + board
        val recipes = cur.recipes.map { if (it.boardId.isNullOrBlank()) it.copy(boardId = board.id) else it }
        persistAndBackupLocalData(recipes = recipes, boards = boards)
        _uiState.update { it.copy(recipes = recipes, savedBoards = boards) }
    }

    fun selectBoardFilter(boardId: String?) {
        _uiState.update { it.copy(selectedBoardFilter = boardId) }
    }

    fun createSavedBoard(
        name: String,
        autoAssignToPendingArticle: Boolean = false,
        type: BoardType = BoardType.ARTICLES
    ): SavedBoard? {
        val clean = name.trim()
        if (clean.isBlank()) return null
        val existing = _uiState.value.savedBoards.find { it.name.equals(clean, ignoreCase = true) && it.type == type }
        if (existing != null) {
            if (autoAssignToPendingArticle) {
                _uiState.value.articlePendingBoardSave?.let { pending ->
                    toggleArticleInBoard(pending, existing.id)
                }
            }
            return existing
        }
        val newBoard = SavedBoard(
            id = UUID.randomUUID().toString(),
            name = clean,
            type = type
        )
        val updatedBoards = listOf(newBoard) + _uiState.value.savedBoards
        persistAndBackupLocalData(boards = updatedBoards)
        _uiState.update {
            it.copy(
                savedBoards = updatedBoards,
                statusMessage = str(R.string.vm_board_created, newBoard.name)
            )
        }
        if (autoAssignToPendingArticle) {
            _uiState.value.articlePendingBoardSave?.let { pending ->
                toggleArticleInBoard(pending, newBoard.id)
            }
        }
        return newBoard
    }

    fun renameSavedBoard(boardId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        val oldBoard = _uiState.value.savedBoards.find { it.id == boardId }
        val updatedBoards = _uiState.value.savedBoards.map {
            if (it.id == boardId) it.copy(name = clean) else it
        }
        persistAndBackupLocalData(boards = updatedBoards)
        _uiState.update {
            it.copy(
                savedBoards = updatedBoards,
                statusMessage = str(R.string.vm_board_renamed, clean)
            )
        }

    }

    fun deleteSavedBoard(boardId: String) {
        val deletedBoard = _uiState.value.savedBoards.find { it.id == boardId }
        val updatedBoards = _uiState.value.savedBoards.filterNot { it.id == boardId }
        val updatedEntries = _uiState.value.savedEntries.map { entry ->
            if (entry.boardIds.contains(boardId)) {
                entry.copy(boardIds = entry.boardIds - boardId)
            } else {
                entry
            }
        }
        // Deleting a recipe board deletes the recipes in it; deleting an article board only unpins the articles.
        val updatedRecipes = if (deletedBoard?.type == BoardType.RECIPES) {
            _uiState.value.recipes.filterNot { it.boardId == boardId }
        } else {
            _uiState.value.recipes
        }
        persistAndBackupLocalData(boards = updatedBoards, entries = updatedEntries, recipes = updatedRecipes)
        _uiState.update {
            it.copy(
                savedBoards = updatedBoards,
                savedEntries = updatedEntries,
                recipes = updatedRecipes,
                openRecipe = if (it.openRecipe != null && it.openRecipe.boardId == boardId && deletedBoard?.type == BoardType.RECIPES) null else it.openRecipe,
                selectedBoardFilter = if (it.selectedBoardFilter == boardId) null else it.selectedBoardFilter,
                statusMessage = str(R.string.vm_board_deleted)
            )
        }

    }

    fun saveArticleQuick(article: Article, boardIds: Set<String> = emptySet()) {
        val existingIdx = _uiState.value.savedEntries.indexOfFirst { it.article.id == article.id }
        val updatedEntries = if (existingIdx >= 0) {
            _uiState.value.savedEntries.mapIndexed { idx, entry ->
                if (idx == existingIdx) {
                    entry.copy(
                        article = article.copy(isSaved = true),
                        boardIds = if (boardIds.isNotEmpty()) boardIds else entry.boardIds
                    )
                } else entry
            }
        } else {
            listOf(
                SavedArticleEntry(
                    article = article.copy(isSaved = true),
                    boardIds = boardIds
                )
            ) + _uiState.value.savedEntries
        }
        persistAndBackupLocalData(entries = updatedEntries)
        val updatedIds = updatedEntries.map { it.article.id }.toSet()
        _uiState.update {
            it.copy(
                savedEntries = updatedEntries,
                savedIds = updatedIds,
                articlePendingBoardSave = null,
                statusMessage = str(R.string.vm_article_saved)
            )
        }
        updateArticleLocally(article.id) { it.copy(isSaved = true) }

    }

    fun toggleArticleInBoard(article: Article, boardId: String) {
        val existing = _uiState.value.savedEntries.find { it.article.id == article.id }
        val updatedEntries = if (existing != null) {
            val nextBoards = if (existing.boardIds.contains(boardId)) {
                existing.boardIds - boardId
            } else {
                existing.boardIds + boardId
            }
            _uiState.value.savedEntries.map {
                if (it.article.id == article.id) {
                    it.copy(article = article.copy(isSaved = true), boardIds = nextBoards)
                } else it
            }
        } else {
            listOf(
                SavedArticleEntry(
                    article = article.copy(isSaved = true),
                    boardIds = setOf(boardId)
                )
            ) + _uiState.value.savedEntries
        }
        persistAndBackupLocalData(entries = updatedEntries)
        val updatedIds = updatedEntries.map { it.article.id }.toSet()
        _uiState.update {
            it.copy(
                savedEntries = updatedEntries,
                savedIds = updatedIds
            )
        }
        updateArticleLocally(article.id) { it.copy(isSaved = true) }

    }

    fun removeFromSaved(articleId: String) {
        val removedEntry = _uiState.value.savedEntries.find { it.article.id == articleId }
        val updatedEntries = _uiState.value.savedEntries.filterNot { it.article.id == articleId }
        persistAndBackupLocalData(entries = updatedEntries)
        val updatedIds = updatedEntries.map { it.article.id }.toSet()
        _uiState.update {
            it.copy(
                savedEntries = updatedEntries,
                savedIds = updatedIds,
                articlePendingBoardSave = if (it.articlePendingBoardSave?.id == articleId) null else it.articlePendingBoardSave,
                statusMessage = str(R.string.vm_article_removed)
            )
        }
        updateArticleLocally(articleId) { it.copy(isSaved = false) }

    }

    fun toggleSaved(article: Article) {
        openSaveToBoardPicker(article)
    }

    private fun extractFirstHttpUrl(raw: String): String? {
        val marker = "http"
        var idx = raw.indexOf(marker, ignoreCase = true)
        while (idx >= 0) {
            val candidateSub = raw.substring(idx)
            val isHttp = candidateSub.startsWith("http://", ignoreCase = true) ||
                candidateSub.startsWith("https://", ignoreCase = true)
            if (isHttp) {
                val endIdx = candidateSub.indexOfFirst { ch ->
                    ch.isWhitespace() || ch == '<' || ch == '>' || ch == '"' || ch.code == 39
                }
                val token = if (endIdx >= 0) candidateSub.substring(0, endIdx) else candidateSub
                val cleaned = token.trim().trimEnd('.', ',', ';', ')', ']')
                if (cleaned.length > 8) return cleaned
            }
            idx = raw.indexOf(marker, startIndex = idx + 4, ignoreCase = true)
        }
        return null
    }

    private fun collapseWhitespace(raw: String): String {
        val sb = StringBuilder(raw.length)
        var inSpace = false
        for (ch in raw) {
            if (ch.isWhitespace()) {
                if (!inSpace) {
                    sb.append(' ')
                    inSpace = true
                }
            } else {
                sb.append(ch)
                inSpace = false
            }
        }
        return sb.toString().trim()
    }

    fun saveSharedLink(rawText: String) {
        val cleanUrl = extractFirstHttpUrl(rawText).orEmpty()
        if (cleanUrl.isBlank() || (!cleanUrl.startsWith("http://", ignoreCase = true) && !cleanUrl.startsWith("https://", ignoreCase = true))) {
            _uiState.update { it.copy(statusMessage = str(R.string.vm_shared_link_invalid)) }
            return
        }

        val existingEntry = _uiState.value.savedEntries.find {
            it.article.link.equals(cleanUrl, ignoreCase = true)
        }
        val existingArticle = _uiState.value.articles.find {
            it.link.equals(cleanUrl, ignoreCase = true)
        }

        val baseArticle = existingEntry?.article ?: existingArticle ?: run {
            val uri = try { java.net.URI(cleanUrl) } catch (_: Exception) { null }
            val host = uri?.host?.removePrefix("www.").orEmpty()
            val titleFromText = collapseWhitespace(rawText.replace(cleanUrl, ""))
                .trim(' ', '-', '|', ':')
                .takeIf { it.length >= 3 }
                ?: host.ifBlank { cleanUrl }
            val id = "shared_${cleanUrl.hashCode()}"
            Article(
                id = id,
                title = titleFromText,
                link = cleanUrl,
                domain = host,
                author = null,
                sourceTitle = host.ifBlank { str(R.string.vm_shared_link_source) },
                sourceId = "shared_link",
                sourceIconUrl = null,
                publishedSeconds = System.currentTimeMillis() / 1000L,
                snippet = str(R.string.vm_shared_link_snippet),
                htmlContent = "<p><a href=\"$cleanUrl\">$cleanUrl</a></p>",
                imageUrl = null,
                isRead = false,
                isSaved = true
            )
        }

        val initialEntry = SavedArticleEntry(
            article = baseArticle.copy(isSaved = true),
            boardIds = existingEntry?.boardIds ?: emptySet()
        )
        val updatedEntries = listOf(initialEntry) + _uiState.value.savedEntries.filterNot {
            it.article.id == baseArticle.id || it.article.link.equals(cleanUrl, ignoreCase = true)
        }
        persistAndBackupLocalData(entries = updatedEntries)
        val updatedIds = updatedEntries.map { it.article.id }.toSet()

        _uiState.update {
            it.copy(
                savedEntries = updatedEntries,
                savedIds = updatedIds,
                articlePendingBoardSave = baseArticle.copy(isSaved = true),
                statusMessage = str(R.string.vm_shared_link_captured)
            )
        }
        updateArticleLocally(baseArticle.id) { it.copy(isSaved = true) }


        viewModelScope.launch {
            try {
                val previewImg = ArticleExtractor.fetchPreviewImageUrl(cleanUrl)
                val extractedHtml = try {
                    ArticleExtractor.fetchFullArticleHtml(cleanUrl)
                } catch (_: Exception) {
                    null
                }
                val docTitle = if (baseArticle.sourceTitle == str(R.string.vm_shared_link_source) || baseArticle.title == baseArticle.domain) {
                    try {
                        val doc = Jsoup.connect(cleanUrl)
                            .userAgent("Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                            .timeout(10000)
                            .get()
                        collapseWhitespace(doc.select("meta[property=og:title]").attr("content").ifBlank { doc.title() })
                    } catch (_: Exception) {
                        ""
                    }
                } else ""

                val enrichedArticle = baseArticle.copy(
                    title = if (docTitle.isNotBlank()) docTitle else baseArticle.title,
                    imageUrl = previewImg ?: baseArticle.imageUrl,
                    htmlContent = if (!extractedHtml.isNullOrBlank()) extractedHtml else baseArticle.htmlContent,
                    snippet = if (!extractedHtml.isNullOrBlank()) {
                        collapseWhitespace(Jsoup.parse(extractedHtml).text()).take(240)
                    } else baseArticle.snippet,
                    isSaved = true
                )

                val refreshedEntries = _uiState.value.savedEntries.map { entry ->
                    if (entry.article.id == baseArticle.id || entry.article.link.equals(cleanUrl, ignoreCase = true)) {
                        entry.copy(article = enrichedArticle)
                    } else entry
                }
                persistAndBackupLocalData(entries = refreshedEntries)
                _uiState.update { cur ->
                    val nextPending = if (cur.articlePendingBoardSave?.link.equals(cleanUrl, ignoreCase = true)) {
                        enrichedArticle
                    } else cur.articlePendingBoardSave
                    cur.copy(
                        savedEntries = refreshedEntries,
                        articlePendingBoardSave = nextPending,
                        fullHtmlCache = if (!extractedHtml.isNullOrBlank()) {
                            cur.fullHtmlCache + (enrichedArticle.id to extractedHtml)
                        } else cur.fullHtmlCache
                    )
                }
            } catch (_: Exception) {
                // Keep basic saved link entry
            }
        }
    }


    fun markAllAsRead() {
        val cfg = _uiState.value.config ?: return
        val streamId = _uiState.value.selectedStreamId

        if (cfg.isDemo) {
            _uiState.update { cur ->
                cur.copy(
                    articles = cur.articles.map { it.copy(isRead = true) },
                    statusMessage = str(R.string.vm_marked_all_read_demo)
                )
            }
            return
        }

        viewModelScope.launch {
            try {
                client.markAllAsRead(cfg.serverUrl, cfg.authToken, streamId)
                _uiState.update { cur ->
                    cur.copy(
                        articles = cur.articles.map { it.copy(isRead = true) },
                        statusMessage = str(R.string.vm_marked_all_read)
                    )
                }
                refreshAll()
            } catch (e: Exception) {
                _uiState.update { it.copy(statusMessage = e.message ?: str(R.string.vm_mark_all_read_error)) }
            }
        }
    }

    fun addFeed(feedUrl: String, categoryLabel: String? = null) {
        val trimmed = feedUrl.trim()
        if (trimmed.isBlank()) return
        val cleanCategory = categoryLabel?.trim()?.takeIf { it.isNotBlank() }
        val cfg = _uiState.value.config ?: return

        if (cleanCategory != null) {
            val updatedCustom = prefs.addCustomCategory(cleanCategory)
            _uiState.update { cur ->
                cur.copy(
                    customCategories = updatedCustom,
                    categories = mergeWithCustomCategories(cur.categories, updatedCustom)
                )
            }
        }

        if (cfg.isDemo) {
            val newId = "feed/demo-${System.currentTimeMillis()}"
            val assignedCats = if (cleanCategory != null) {
                listOf(FeedCategory(FreshRssClient.labelToCategoryId(cleanCategory), cleanCategory, 0))
            } else {
                emptyList()
            }
            val newSub = FeedSubscription(
                id = newId,
                title = trimmed.removePrefix("https://").removePrefix("http://").substringBefore("/"),
                url = trimmed,
                htmlUrl = trimmed,
                iconUrl = null,
                categories = assignedCats,
                unreadCount = 0
            )
            _uiState.update { cur ->
                val updatedSubs = (cur.subscriptions + newSub).sortedBy { it.title.lowercase() }
                cur.copy(
                    subscriptions = updatedSubs,
                    statusMessage = if (cleanCategory != null) {
                        str(R.string.vm_feed_added_cat_demo, cleanCategory)
                    } else {
                        str(R.string.vm_feed_added_demo)
                    }
                )
            }
            return
        }

        viewModelScope.launch {
            try {
                client.quickAddFeed(
                    serverUrl = cfg.serverUrl,
                    authToken = cfg.authToken,
                    feedUrl = trimmed,
                    categoryLabel = cleanCategory,
                    knownCategories = _uiState.value.categories
                )
                _uiState.update {
                    it.copy(
                        statusMessage = if (cleanCategory != null) {
                            str(R.string.vm_feed_added_cat, cleanCategory)
                        } else {
                            str(R.string.vm_feed_added)
                        }
                    )
                }
                refreshAll()
            } catch (e: Exception) {
                _uiState.update { it.copy(statusMessage = e.message ?: str(R.string.vm_feed_add_error)) }
            }
        }
    }



    private fun applySubscriptionOrder(subs: List<FeedSubscription>): List<FeedSubscription> {
        val savedOrder = prefs.getSubscriptionOrder()
        if (savedOrder.isEmpty()) return subs
        val rank = savedOrder.withIndex().associate { (idx, id) -> id to idx }
        return subs.sortedWith(
            compareBy<FeedSubscription> { rank[it.id] ?: Int.MAX_VALUE }
                .thenBy { it.title.lowercase() }
        )
    }

    fun moveSubscription(subscriptionId: String, delta: Int) {
        val current = _uiState.value.subscriptions.toMutableList()
        val idx = current.indexOfFirst { it.id == subscriptionId }
        if (idx < 0) return
        val targetIdx = (idx + delta).coerceIn(0, current.lastIndex)
        if (targetIdx == idx) return
        val item = current.removeAt(idx)
        current.add(targetIdx, item)
        val newOrder = current.map { it.id }
        prefs.saveSubscriptionOrder(newOrder)
        persistAndBackupLocalData(subscriptionOrder = newOrder)
        _uiState.update { it.copy(subscriptions = current) }
    }

    fun movePodcastChannel(channelId: String, delta: Int) {
        val current = _uiState.value.podcastChannels.toMutableList()
        val idx = current.indexOfFirst { it.id == channelId }
        if (idx < 0) return
        val targetIdx = (idx + delta).coerceIn(0, current.lastIndex)
        if (targetIdx == idx) return
        val item = current.removeAt(idx)
        current.add(targetIdx, item)
        persistAndBackupLocalData(podcastChannels = current)
        _uiState.update { it.copy(podcastChannels = current) }
    }

    fun deleteFeed(subscription: FeedSubscription) {
        val cfg = _uiState.value.config ?: return
        if (cfg.isDemo) {
            _uiState.update { cur ->
                val remainingSubs = cur.subscriptions.filterNot { it.id == subscription.id }
                val remainingArticles = cur.articles.filterNot { it.sourceId == subscription.id }
                val resetStream = cur.selectedStreamId == subscription.id
                cur.copy(
                    subscriptions = remainingSubs,
                    articles = remainingArticles,
                    selectedStreamId = if (resetStream) FreshRssClient.STREAM_READING_LIST else cur.selectedStreamId,
                    selectedStreamTitle = if (resetStream) str(R.string.common_all) else cur.selectedStreamTitle,
                    statusMessage = str(R.string.vm_feed_deleted_demo, subscription.title)
                )
            }
            return
        }

        viewModelScope.launch {
            try {
                client.unsubscribeFeed(
                    serverUrl = cfg.serverUrl,
                    authToken = cfg.authToken,
                    subscriptionId = subscription.id
                )
                _uiState.update { cur ->
                    val remainingSubs = cur.subscriptions.filterNot { it.id == subscription.id }
                    val remainingArticles = cur.articles.filterNot { it.sourceId == subscription.id }
                    val resetStream = cur.selectedStreamId == subscription.id
                    cur.copy(
                        subscriptions = remainingSubs,
                        articles = remainingArticles,
                        selectedStreamId = if (resetStream) FreshRssClient.STREAM_READING_LIST else cur.selectedStreamId,
                        selectedStreamTitle = if (resetStream) str(R.string.common_all) else cur.selectedStreamTitle,
                        statusMessage = str(R.string.vm_feed_deleted, subscription.title)
                    )
                }
                refreshAll()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(statusMessage = e.message ?: str(R.string.vm_feed_delete_error))
                }
            }
        }
    }

    fun createCategory(label: String, initialFeedIds: Set<String> = emptySet()) {
        val cleanLabel = label.trim()
        if (cleanLabel.isBlank()) return
        val cfg = _uiState.value.config ?: return

        val updatedCustom = prefs.addCustomCategory(cleanLabel)
        val newCatId = FreshRssClient.resolveCategoryId(cleanLabel, _uiState.value.categories)

        _uiState.update { cur ->
            cur.copy(
                customCategories = updatedCustom,
                categories = mergeWithCustomCategories(cur.categories, updatedCustom)
            )
        }

        if (cfg.isDemo) {
            if (initialFeedIds.isNotEmpty()) {
                val newCat = FeedCategory(newCatId, cleanLabel, 0)
                _uiState.update { cur ->
                    val updatedSubs = cur.subscriptions.map { sub ->
                        if (initialFeedIds.contains(sub.id)) {
                            sub.copy(categories = listOf(newCat))
                        } else {
                            sub
                        }
                    }
                    cur.copy(
                        subscriptions = updatedSubs,
                        statusMessage = str(R.string.vm_cat_created, cleanLabel)
                    )
                }
            } else {
                _uiState.update { it.copy(statusMessage = str(R.string.vm_cat_created, cleanLabel)) }
            }
            return
        }

        if (initialFeedIds.isEmpty()) {
            _uiState.update {
                it.copy(statusMessage = str(R.string.vm_cat_created_assign_hint, cleanLabel))
            }
            return
        }

        viewModelScope.launch {
            try {
                val subsById = _uiState.value.subscriptions.associateBy { it.id }
                for (feedId in initialFeedIds) {
                    val sub = subsById[feedId] ?: continue
                    client.setFeedCategory(
                        serverUrl = cfg.serverUrl,
                        authToken = cfg.authToken,
                        subscription = sub,
                        targetCategoryLabel = cleanLabel,
                        knownCategories = _uiState.value.categories
                    )
                }
                _uiState.update {
                    it.copy(statusMessage = str(R.string.vm_cat_created_assigned, cleanLabel))
                }
                refreshAll()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(statusMessage = e.message ?: str(R.string.vm_cat_assign_error))
                }
            }
        }
    }

    fun assignCategoryToFeed(
        subscription: FeedSubscription,
        targetCategoryLabel: String?
    ) {
        val cfg = _uiState.value.config ?: return
        val cleanTarget = targetCategoryLabel?.trim()?.takeIf { it.isNotBlank() }

        if (cleanTarget != null) {
            val updatedCustom = prefs.addCustomCategory(cleanTarget)
            _uiState.update { cur ->
                cur.copy(
                    customCategories = updatedCustom,
                    categories = mergeWithCustomCategories(cur.categories, updatedCustom)
                )
            }
        }

        val currentLabel = subscription.categories.firstOrNull()?.label
        if (currentLabel.equals(cleanTarget, ignoreCase = true) && (currentLabel != null || cleanTarget == null)) {
            return
        }

        if (cfg.isDemo) {
            val updatedCats = if (cleanTarget != null) {
                val cat = _uiState.value.categories.firstOrNull { it.label.equals(cleanTarget, ignoreCase = true) }
                    ?: FeedCategory(FreshRssClient.labelToCategoryId(cleanTarget), cleanTarget, 0)
                listOf(cat)
            } else {
                emptyList()
            }
            _uiState.update { cur ->
                val updatedSubs = cur.subscriptions.map { sub ->
                    if (sub.id == subscription.id) sub.copy(categories = updatedCats) else sub
                }
                cur.copy(
                    subscriptions = updatedSubs,
                    statusMessage = if (cleanTarget != null) {
                        str(R.string.vm_feed_assigned_cat, subscription.title, cleanTarget)
                    } else {
                        str(R.string.vm_feed_moved_uncat, subscription.title)
                    }
                )
            }
            return
        }

        viewModelScope.launch {
            try {
                client.setFeedCategory(
                    serverUrl = cfg.serverUrl,
                    authToken = cfg.authToken,
                    subscription = subscription,
                    targetCategoryLabel = cleanTarget,
                    knownCategories = _uiState.value.categories
                )
                _uiState.update {
                    it.copy(
                        statusMessage = if (cleanTarget != null) {
                            str(R.string.vm_feed_assigned_cat, subscription.title, cleanTarget)
                        } else {
                            str(R.string.vm_feed_moved_uncat, subscription.title)
                        }
                    )
                }
                refreshAll()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(statusMessage = e.message ?: str(R.string.vm_cat_save_error))
                }
            }
        }
    }

    private fun enrichMissingThumbnails(items: List<Article>) {
        if (_uiState.value.config?.isDemo == true) return
        val targets = items.filter {
            it.imageUrl.isNullOrBlank() &&
                it.link.startsWith("http", ignoreCase = true) &&
                !checkedNoThumbnailLinks.contains(it.link)
        }.take(25)

        if (targets.isEmpty()) return

        thumbnailEnrichJob?.cancel()
        thumbnailEnrichJob = viewModelScope.launch {
            val semaphore = Semaphore(4)
            val resolvedMap = coroutineScope {
                targets.map { article ->
                    async {
                        semaphore.withPermit {
                            val img = ArticleExtractor.fetchPreviewImageUrl(article.link)
                            if (!img.isNullOrBlank()) {
                                prefs.putThumbnailCache(article.link, img)
                                article.id to img
                            } else {
                                checkedNoThumbnailLinks.add(article.link)
                                null
                            }
                        }
                    }
                }.awaitAll().filterNotNull().toMap()
            }

            if (resolvedMap.isNotEmpty()) {
                _uiState.update { cur ->
                    val updatedArticles = cur.articles.map { art ->
                        val found = resolvedMap[art.id]
                        if (found != null && art.imageUrl.isNullOrBlank()) {
                            art.copy(imageUrl = found)
                        } else {
                            art
                        }
                    }
                    val updatedOpen = cur.openArticle?.let { open ->
                        val found = resolvedMap[open.id]
                        if (found != null && open.imageUrl.isNullOrBlank()) {
                            open.copy(imageUrl = found)
                        } else {
                            open
                        }
                    }
                    cur.copy(articles = updatedArticles, openArticle = updatedOpen)
                }
            }
        }
    }

    fun renameCategory(category: FeedCategory, newLabel: String) {
        val cleanNew = newLabel.trim()
        if (cleanNew.isBlank() || cleanNew == category.label) return
        val cfg = _uiState.value.config ?: return

        val updatedCustom = prefs.renameCustomCategory(category.label, cleanNew)
        val prefix = if (category.id.contains("/label/")) {
            category.id.substringBefore("/label/") + "/label/"
        } else {
            FreshRssClient.LABEL_PREFIX
        }
        val newCatId = "$prefix$cleanNew"

        if (cfg.isDemo) {
            _uiState.update { cur ->
                val updatedSubs = cur.subscriptions.map { sub ->
                    val updatedCats = sub.categories.map { c ->
                        if (c.id == category.id || c.label.equals(category.label, ignoreCase = true)) {
                            c.copy(id = newCatId, label = cleanNew)
                        } else {
                            c
                        }
                    }
                    sub.copy(categories = updatedCats)
                }
                val serverCats = updatedSubs.flatMap { it.categories }.distinctBy { it.label.lowercase() }
                cur.copy(
                    subscriptions = updatedSubs,
                    customCategories = updatedCustom,
                    categories = mergeWithCustomCategories(serverCats, updatedCustom),
                    selectedStreamId = if (cur.selectedStreamId == category.id) newCatId else cur.selectedStreamId,
                    selectedStreamTitle = if (cur.selectedStreamId == category.id) cleanNew else cur.selectedStreamTitle,
                    statusMessage = str(R.string.vm_cat_renamed_demo, cleanNew)
                )
            }
            return
        }

        val hasAssignedFeeds = _uiState.value.subscriptions.any { sub ->
            sub.categories.any { it.id == category.id || it.label.equals(category.label, ignoreCase = true) }
        }

        viewModelScope.launch {
            try {
                if (hasAssignedFeeds) {
                    client.renameCategory(
                        serverUrl = cfg.serverUrl,
                        authToken = cfg.authToken,
                        category = category,
                        newLabel = cleanNew
                    )
                } else {
                    // Empty custom category might not exist on FreshRSS until a feed is assigned
                    try {
                        client.renameCategory(
                            serverUrl = cfg.serverUrl,
                            authToken = cfg.authToken,
                            category = category,
                            newLabel = cleanNew
                        )
                    } catch (_: Exception) {
                        // Ignore if empty folder wasn't persisted server-side yet
                    }
                }

                _uiState.update { cur ->
                    val replacedCats = cur.categories.map { c ->
                        if (c.id == category.id || c.label.equals(category.label, ignoreCase = true)) {
                            c.copy(id = newCatId, label = cleanNew)
                        } else {
                            c
                        }
                    }
                    cur.copy(
                        customCategories = updatedCustom,
                        categories = mergeWithCustomCategories(replacedCats, updatedCustom),
                        selectedStreamId = if (cur.selectedStreamId == category.id) newCatId else cur.selectedStreamId,
                        selectedStreamTitle = if (cur.selectedStreamId == category.id) cleanNew else cur.selectedStreamTitle,
                        statusMessage = str(R.string.vm_cat_renamed, cleanNew)
                    )
                }
                refreshAll()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(statusMessage = e.message ?: str(R.string.vm_cat_rename_error))
                }
            }
        }
    }

    fun deleteCategory(category: FeedCategory) {
        val cfg = _uiState.value.config ?: return
        val updatedCustom = prefs.removeCustomCategory(category.label)

        if (cfg.isDemo) {
            _uiState.update { cur ->
                val updatedSubs = cur.subscriptions.map { sub ->
                    sub.copy(
                        categories = sub.categories.filterNot {
                            it.id == category.id || it.label.equals(category.label, ignoreCase = true)
                        }
                    )
                }
                val serverCats = updatedSubs.flatMap { it.categories }.distinctBy { it.label.lowercase() }
                val resetStream = cur.selectedStreamId == category.id
                cur.copy(
                    subscriptions = updatedSubs,
                    customCategories = updatedCustom,
                    categories = mergeWithCustomCategories(serverCats, updatedCustom),
                    selectedStreamId = if (resetStream) FreshRssClient.STREAM_READING_LIST else cur.selectedStreamId,
                    selectedStreamTitle = if (resetStream) str(R.string.common_all) else cur.selectedStreamTitle,
                    statusMessage = str(R.string.vm_cat_deleted_demo, category.label)
                )
            }
            return
        }

        val hasAssignedFeeds = _uiState.value.subscriptions.any { sub ->
            sub.categories.any { it.id == category.id || it.label.equals(category.label, ignoreCase = true) }
        }

        viewModelScope.launch {
            try {
                if (hasAssignedFeeds) {
                    client.deleteCategory(
                        serverUrl = cfg.serverUrl,
                        authToken = cfg.authToken,
                        category = category
                    )
                } else {
                    try {
                        client.deleteCategory(
                            serverUrl = cfg.serverUrl,
                            authToken = cfg.authToken,
                            category = category
                        )
                    } catch (_: Exception) {
                        // Ignore if empty local-only folder wasn't on server
                    }
                }

                _uiState.update { cur ->
                    val remainingCats = cur.categories.filterNot {
                        it.id == category.id || it.label.equals(category.label, ignoreCase = true)
                    }
                    val resetStream = cur.selectedStreamId == category.id
                    cur.copy(
                        customCategories = updatedCustom,
                        categories = mergeWithCustomCategories(remainingCats, updatedCustom),
                        selectedStreamId = if (resetStream) FreshRssClient.STREAM_READING_LIST else cur.selectedStreamId,
                        selectedStreamTitle = if (resetStream) str(R.string.common_all) else cur.selectedStreamTitle,
                        statusMessage = str(R.string.vm_cat_deleted, category.label)
                    )
                }
                refreshAll()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(statusMessage = e.message ?: str(R.string.vm_cat_delete_error))
                }
            }
        }
    }

    private fun updateArticleLocally(id: String, transform: (Article) -> Article) {
        _uiState.update { cur ->
            val updatedList = cur.articles.map { if (it.id == id) transform(it) else it }
            val updatedOpen = cur.openArticle?.let { if (it.id == id) transform(it) else it }
            cur.copy(articles = updatedList, openArticle = updatedOpen)
        }
    }

    private suspend fun enrichSyncedRecipeBlocking(recipe: Recipe) {
        if (recipe.ingredients.isNotEmpty() || recipe.sourceUrl.isBlank()) return
        try {
            val full = RecipeExtractor.scrapeRecipe(recipe.sourceUrl).copy(
                id = recipe.id.ifBlank { recipe.sourceUrl },
                checkedIngredients = recipe.checkedIngredients,
                addedAtSeconds = recipe.addedAtSeconds,
                boardId = recipe.boardId
            )
            val updatedList = _uiState.value.recipes.map { item: Recipe ->
                if (item.id == recipe.id || item.sourceUrl.equals(recipe.sourceUrl, ignoreCase = true)) full else item
            }
            persistAndBackupLocalData(recipes = updatedList)
            _uiState.update { state: FeedLauncherUiState ->
                state.copy(
                    recipes = updatedList,
                    openRecipe = if (state.openRecipe?.id == recipe.id || state.openRecipe?.sourceUrl.equals(recipe.sourceUrl, ignoreCase = true)) {
                        full
                    } else {
                        state.openRecipe
                    }
                )
            }
        } catch (_: Exception) {
            // Keep basic recipe metadata if scraping fails
        }
    }

    fun scrapeAndSaveRecipe(url: String, boardId: String? = null) {
        if (url.isBlank()) {
            _uiState.update { it.copy(recipeError = str(R.string.vm_recipe_url_empty)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isScrapingRecipe = true, recipeError = null) }
            try {
                val scraped = RecipeExtractor.scrapeRecipe(url).copy(boardId = boardId)
                val updated = listOf(scraped) + _uiState.value.recipes.filterNot {
                    it.sourceUrl.equals(scraped.sourceUrl, ignoreCase = true)
                }
                persistAndBackupLocalData(recipes = updated)
                _uiState.update {
                    it.copy(
                        recipes = updated,
                        openRecipe = scraped,
                        isScrapingRecipe = false,
                        recipeError = null,
                        statusMessage = str(R.string.vm_recipe_saved, scraped.title)
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isScrapingRecipe = false,
                        recipeError = e.message ?: str(R.string.vm_recipe_scrape_error)
                    )
                }
            }
        }
    }

    fun clearRecipeError() {
        _uiState.update { it.copy(recipeError = null) }
    }

    fun enrichSyncedRecipeIfNeeded(recipe: Recipe) {
        if (recipe.ingredients.isNotEmpty() || recipe.sourceUrl.isBlank()) return
        viewModelScope.launch {
            enrichSyncedRecipeBlocking(recipe)
        }
    }

    fun openRecipe(recipe: Recipe) {
        _uiState.update { it.copy(openRecipe = recipe) }
        enrichSyncedRecipeIfNeeded(recipe)
    }

    fun closeRecipe() {
        _uiState.update { it.copy(openRecipe = null) }
    }

    fun deleteRecipe(recipeId: String) {
        val targetRecipe = _uiState.value.recipes.find { it.id == recipeId }
        val updated = _uiState.value.recipes.filterNot { it.id == recipeId }
        persistAndBackupLocalData(recipes = updated)
        _uiState.update {
            it.copy(
                recipes = updated,
                openRecipe = if (it.openRecipe?.id == recipeId) null else it.openRecipe,
                statusMessage = str(R.string.vm_recipe_deleted)
            )
        }

    }

    fun toggleRecipeIngredient(recipeId: String, index: Int) {
        var modifiedRecipe: Recipe? = null
        val updatedList = _uiState.value.recipes.map { r ->
            if (r.id != recipeId) r else {
                val nextChecked = if (r.checkedIngredients.contains(index)) {
                    r.checkedIngredients - index
                } else {
                    r.checkedIngredients + index
                }
                val next = r.copy(checkedIngredients = nextChecked)
                modifiedRecipe = next
                next
            }
        }
        persistAndBackupLocalData(recipes = updatedList)
        val updatedOpen = updatedList.find { it.id == _uiState.value.openRecipe?.id }
        _uiState.update {
            it.copy(
                recipes = updatedList,
                openRecipe = updatedOpen ?: it.openRecipe
            )
        }
    }

    fun clearCheckedRecipeIngredients(recipeId: String) {
        var modifiedRecipe: Recipe? = null
        val updatedList = _uiState.value.recipes.map { r ->
            if (r.id == recipeId) {
                val next = r.copy(checkedIngredients = emptySet())
                modifiedRecipe = next
                next
            } else r
        }
        persistAndBackupLocalData(recipes = updatedList)
        val updatedOpen = updatedList.find { it.id == _uiState.value.openRecipe?.id }
        _uiState.update {
            it.copy(
                recipes = updatedList,
                openRecipe = updatedOpen ?: it.openRecipe
            )
        }
    }

    // =========================================================================
    // Podcasts & YouTube Channels
    // =========================================================================

    fun selectPodcastChannelFilter(channelId: String?) {
        _uiState.update { it.copy(selectedPodcastChannelId = channelId) }
    }

    fun togglePodcastUnplayedOnly() {
        _uiState.update { it.copy(podcastUnplayedOnly = !it.podcastUnplayedOnly) }
    }

    fun clearPodcastError() {
        _uiState.update { it.copy(podcastError = null) }
    }

    fun searchPodcastsByName(query: String, searchYouTube: Boolean) {
        val clean = query.trim()
        if (clean.isBlank()) {
            _uiState.update {
                it.copy(
                    podcastSearchResults = emptyList(),
                    isSearchingPodcasts = false,
                    podcastSearchError = str(R.string.vm_podcast_search_empty)
                )
            }
            return
        }
        podcastSearchJob?.cancel()
        podcastSearchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearchingPodcasts = true,
                    podcastSearchError = null
                )
            }
            try {
                val results = if (searchYouTube) {
                    PodcastParser.searchYouTubeChannels(clean)
                } else {
                    PodcastParser.searchPodcasts(clean)
                }
                _uiState.update {
                    it.copy(
                        podcastSearchResults = results,
                        isSearchingPodcasts = false,
                        podcastSearchError = if (results.isEmpty()) {
                            if (searchYouTube) str(R.string.vm_podcast_search_yt_none, clean)
                            else str(R.string.vm_podcast_search_pod_none, clean)
                        } else null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSearchingPodcasts = false,
                        podcastSearchError = e.message ?: str(R.string.vm_podcast_search_error)
                    )
                }
            }
        }
    }

    fun clearPodcastSearch() {
        podcastSearchJob?.cancel()
        _uiState.update {
            it.copy(
                podcastSearchResults = emptyList(),
                isSearchingPodcasts = false,
                podcastSearchError = null
            )
        }
    }

    fun addPodcastFromSearchResult(result: PodcastSearchResult) {
        addPodcastOrYouTubeChannel(result.feedUrl, fallbackImageUrl = result.imageUrl)
    }

    fun addPodcastOrYouTubeChannel(rawInput: String, fallbackImageUrl: String? = null) {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            _uiState.update { it.copy(podcastError = str(R.string.vm_podcast_url_empty)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAddingPodcast = true, podcastError = null) }
            try {
                val parsed = PodcastParser.resolveAndFetch(trimmed, fallbackImageUrl = fallbackImageUrl)
                val channel = parsed.channel
                val updatedChannels = (listOf(channel) + _uiState.value.podcastChannels.filterNot {
                    it.feedUrl.equals(channel.feedUrl, ignoreCase = true) || it.id == channel.id
                })
                val updatedEpisodes = mergePodcastEpisodes(_uiState.value.podcastEpisodes, parsed.episodes, channel.id)

                prefs.savePodcastEpisodes(updatedEpisodes)
                persistAndBackupLocalData(podcastChannels = updatedChannels)

                val kindLabel = if (channel.sourceType == PodcastSourceType.YOUTUBE) str(R.string.vm_podcast_kind_yt) else str(R.string.vm_podcast_kind_rss)
                _uiState.update {
                    it.copy(
                        podcastChannels = updatedChannels,
                        podcastEpisodes = updatedEpisodes,
                        isAddingPodcast = false,
                        podcastError = null,
                        statusMessage = str(R.string.vm_podcast_added, kindLabel, channel.title, parsed.episodes.size)
                    )
                }


            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isAddingPodcast = false,
                        podcastError = e.message ?: str(R.string.vm_podcast_add_error)
                    )
                }
            }
        }
    }

    fun addExistingFeedAsPodcast(subscription: FeedSubscription) {
        val targetUrl = subscription.url.ifBlank { subscription.htmlUrl }
        if (targetUrl.isNotBlank()) {
            addPodcastOrYouTubeChannel(targetUrl)
        }
    }

    fun removePodcastChannel(channelId: String) {
        val target = _uiState.value.podcastChannels.find { it.id == channelId }
        val updatedChannels = _uiState.value.podcastChannels.filterNot { it.id == channelId }
        val updatedEpisodes = _uiState.value.podcastEpisodes.filterNot { it.channelId == channelId }

        if (_uiState.value.playbackState.currentEpisode?.channelId == channelId) {
            audioPlayer.stop()
        }

        prefs.savePodcastEpisodes(updatedEpisodes)
        persistAndBackupLocalData(podcastChannels = updatedChannels)

        _uiState.update { cur ->
            cur.copy(
                podcastChannels = updatedChannels,
                podcastEpisodes = updatedEpisodes,
                selectedPodcastChannelId = if (cur.selectedPodcastChannelId == channelId) null else cur.selectedPodcastChannelId,
                openYouTubeEpisode = if (cur.openYouTubeEpisode?.channelId == channelId) null else cur.openYouTubeEpisode,
                youTubeScreenVisible = if (cur.openYouTubeEpisode?.channelId == channelId) false else cur.youTubeScreenVisible,
                statusMessage = target?.let { str(R.string.vm_podcast_removed_named, it.title) } ?: str(R.string.vm_podcast_removed)
            )
        }


    }

    fun refreshPodcasts() {
        val channels = _uiState.value.podcastChannels
        if (channels.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingPodcasts = true) }
            try {
                val sem = Semaphore(4)
                val refreshedResults = coroutineScope {
                    channels.map { ch ->
                        async {
                            sem.withPermit {
                                try {
                                    PodcastParser.refreshChannel(ch)
                                } catch (_: Exception) {
                                    null
                                }
                            }
                        }
                    }.awaitAll()
                }

                val refreshedById = refreshedResults.filterNotNull().associateBy { it.channel.id }
                var mergedEpisodes = _uiState.value.podcastEpisodes
                refreshedResults.filterNotNull().forEach { parsed ->
                    mergedEpisodes = mergePodcastEpisodes(mergedEpisodes, parsed.episodes, parsed.channel.id)
                }
                val finalChannels = _uiState.value.podcastChannels.map { existing ->
                    refreshedById[existing.id]?.channel ?: existing
                }
                prefs.savePodcastEpisodes(mergedEpisodes)
                persistAndBackupLocalData(podcastChannels = finalChannels)

                _uiState.update {
                    it.copy(
                        podcastChannels = finalChannels,
                        podcastEpisodes = mergedEpisodes,
                        isRefreshingPodcasts = false
                    )
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isRefreshingPodcasts = false) }
            }
        }
    }

    private fun mergePodcastEpisodes(
        existing: List<PodcastEpisode>,
        incoming: List<PodcastEpisode>,
        channelId: String
    ): List<PodcastEpisode> {
        val otherChannelEpisodes = existing.filterNot { it.channelId == channelId }
        val dedupIncoming = incoming.distinctBy { it.id }
        return (dedupIncoming + otherChannelEpisodes)
            .sortedByDescending { it.publishedSeconds }
            .take(300)
    }

    /** Shared progress sink for both audio and in-app YouTube/video playback. */
    fun recordPodcastProgress(episodeId: String, positionMs: Long, durationMs: Long) {
        val nextPositions = _uiState.value.podcastPositionsMs.toMutableMap()
        nextPositions[episodeId] = positionMs
        prefs.savePodcastPositions(nextPositions)
        _uiState.update { it.copy(podcastPositionsMs = nextPositions) }
        scheduleWebDavSync(delayMs = 15_000L)
        if (durationMs > 30_000L && positionMs >= durationMs - 15_000L) {
            markPodcastEpisodePlayedInternal(episodeId, played = true)
        }
    }

    fun playPodcastEpisode(episode: PodcastEpisode, fromStart: Boolean = false) {
        val savedPos = if (fromStart) 0L else (_uiState.value.podcastPositionsMs[episode.id] ?: 0L)
        if (episode.sourceType == PodcastSourceType.YOUTUBE || episode.isVideoEnclosure || episode.audioUrl.isNullOrBlank()) {
            // Pause audio player if switching to YouTube video
            if (_uiState.value.playbackState.isPlaying) {
                audioPlayer.togglePlayPause()
            }
            if (fromStart) recordPodcastProgress(episode.id, 0L, 0L)
            _uiState.update {
                val sameActive = it.openYouTubeEpisode?.id == episode.id
                if (sameActive && !fromStart) {
                    // Already loaded (minimized): just bring the player back.
                    it.copy(youTubeScreenVisible = true)
                } else {
                    it.copy(
                        openYouTubeEpisode = episode,
                        openYouTubeStartSeconds = (savedPos / 1000L).toInt(),
                        youTubeScreenVisible = true,
                        youTubeSessionNonce = it.youTubeSessionNonce + 1,
                        youTubePlayback = YouTubePlaybackSnapshot(positionSec = (savedPos / 1000L).toInt())
                    )
                }
            }
            return
        }
        // Only one thing plays at a time: starting audio stops any in-app YouTube/video session.
        if (_uiState.value.openYouTubeEpisode != null) closeYouTubeEpisode()
        if (fromStart) {
            val current = _uiState.value.playbackState
            if (current.currentEpisode?.id == episode.id) {
                // Already loaded: rewind and make sure it is playing.
                audioPlayer.seekTo(0L)
                if (!current.isPlaying) audioPlayer.togglePlayPause()
                return
            }
            recordPodcastProgress(episode.id, 0L, 0L)
        }
        audioPlayer.playEpisode(episode, startPositionMs = savedPos)
    }

    fun toggleAudioPlayPause() {
        audioPlayer.togglePlayPause()
    }

    fun seekAudioTo(positionMs: Long) {
        audioPlayer.seekTo(positionMs)
    }

    fun seekAudioBy(deltaMs: Long) {
        audioPlayer.seekBy(deltaMs)
    }

    fun cycleAudioSpeed() {
        val speeds = listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        val current = _uiState.value.playbackState.playbackSpeed
        val idx = speeds.indexOfFirst { kotlin.math.abs(it - current) < 0.05f }
        val next = speeds[(idx + 1) % speeds.size]
        audioPlayer.setSpeed(next)
    }

    fun stopAudioPlayback() {
        audioPlayer.stop()
        _uiState.update { it.copy(isFullAudioPlayerOpen = false) }
    }

    fun openFullAudioPlayer() {
        if (_uiState.value.playbackState.currentEpisode != null) {
            _uiState.update { it.copy(isFullAudioPlayerOpen = true) }
        }
    }

    fun closeFullAudioPlayer() {
        _uiState.update { it.copy(isFullAudioPlayerOpen = false) }
    }

    /** Stops YouTube playback and removes the player entirely. */
    fun closeYouTubeEpisode() {
        _uiState.update {
            it.copy(
                openYouTubeEpisode = null,
                openYouTubeStartSeconds = 0,
                youTubeScreenVisible = false,
                youTubePlayback = YouTubePlaybackSnapshot()
            )
        }
    }

    /** Hides the YouTube player screen but keeps the video playing (shown as the now-playing widget). */
    fun minimizeYouTubePlayer() {
        _uiState.update { it.copy(youTubeScreenVisible = false) }
    }

    fun showYouTubePlayer() {
        _uiState.update { if (it.openYouTubeEpisode != null) it.copy(youTubeScreenVisible = true) else it }
    }

    fun toggleYouTubePlayPause() {
        if (PlaybackControllerBridge.activeOwnerTag?.startsWith("video_player_") == true) {
            PlaybackControllerBridge.onPlayPause?.invoke()
        }
    }

    fun onYouTubePlaybackChanged(isPlaying: Boolean, positionSec: Int, durationSec: Int) {
        _uiState.update {
            if (it.openYouTubeEpisode == null) it
            else it.copy(youTubePlayback = YouTubePlaybackSnapshot(isPlaying, positionSec, durationSec))
        }
    }

    fun togglePodcastEpisodePlayed(episodeId: String) {
        val currentlyPlayed = _uiState.value.playedPodcastEpisodeIds.contains(episodeId)
        markPodcastEpisodePlayedInternal(episodeId, played = !currentlyPlayed)
    }

    private fun markPodcastEpisodePlayedInternal(episodeId: String, played: Boolean) {
        val nextSet = if (played) {
            _uiState.value.playedPodcastEpisodeIds + episodeId
        } else {
            _uiState.value.playedPodcastEpisodeIds - episodeId
        }
        persistAndBackupLocalData(playedPodcastIds = nextSet)
        _uiState.update { it.copy(playedPodcastEpisodeIds = nextSet) }
    }

}
