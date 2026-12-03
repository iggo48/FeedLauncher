package com.feedlauncher.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class PreferencesStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("feedlauncher_prefs", Context.MODE_PRIVATE)
    val sqlite: LocalSqliteStore = LocalSqliteStore.getInstance(appContext)

    fun saveConfig(config: ServerConfig) {
        prefs.edit()
            .putString(KEY_SERVER_URL, config.serverUrl)
            .putString(KEY_USERNAME, config.username)
            .putString(KEY_API_PASSWORD, config.apiPassword)
            .putString(KEY_AUTH_TOKEN, config.authToken)
            .putBoolean(KEY_IS_DEMO, config.isDemo)
            .apply()
    }

    fun loadConfig(): ServerConfig? {
        val isDemo = prefs.getBoolean(KEY_IS_DEMO, false)
        val serverUrl = prefs.getString(KEY_SERVER_URL, "").orEmpty()
        val username = prefs.getString(KEY_USERNAME, "").orEmpty()
        val apiPassword = prefs.getString(KEY_API_PASSWORD, "").orEmpty()
        val authToken = prefs.getString(KEY_AUTH_TOKEN, "").orEmpty()

        if (isDemo) {
            return ServerConfig(isDemo = true, username = "Demo")
        }
        if (serverUrl.isBlank() || username.isBlank() || authToken.isBlank()) {
            return null
        }
        return ServerConfig(
            serverUrl = serverUrl,
            username = username,
            apiPassword = apiPassword,
            authToken = authToken,
            isDemo = false
        )
    }

    fun clearConfig() {
        prefs.edit()
            .remove(KEY_SERVER_URL)
            .remove(KEY_USERNAME)
            .remove(KEY_API_PASSWORD)
            .remove(KEY_AUTH_TOKEN)
            .remove(KEY_IS_DEMO)
            .apply()
    }

    fun saveWebDavConfig(config: WebDavConfig) {
        prefs.edit()
            .putString(KEY_WEBDAV_URL, config.serverUrl.trim())
            .putString(KEY_WEBDAV_USER, config.username.trim())
            .putString(KEY_WEBDAV_PASS, config.password)
            .putBoolean(KEY_WEBDAV_ENABLED, config.enabled)
            .apply()
    }

    fun loadWebDavConfig(): WebDavConfig {
        return WebDavConfig(
            serverUrl = prefs.getString(KEY_WEBDAV_URL, "").orEmpty(),
            username = prefs.getString(KEY_WEBDAV_USER, "").orEmpty(),
            password = prefs.getString(KEY_WEBDAV_PASS, "").orEmpty(),
            enabled = prefs.getBoolean(KEY_WEBDAV_ENABLED, false)
        )
    }

    fun getLastWebDavSyncMs(): Long = prefs.getLong(KEY_WEBDAV_LAST_SYNC, 0L)

    fun saveLastWebDavSyncMs(ms: Long) {
        prefs.edit().putLong(KEY_WEBDAV_LAST_SYNC, ms).apply()
    }

    fun getThemeMode(): AppThemeMode {
        val stored = sqlite.getSetting(KEY_THEME_MODE)
        if (!stored.isNullOrBlank()) {
            return try {
                AppThemeMode.valueOf(stored)
            } catch (_: Exception) {
                AppThemeMode.AMOLED
            }
        }
        return AppThemeMode.AMOLED
    }

    fun setThemeMode(mode: AppThemeMode) {
        sqlite.putSetting(KEY_THEME_MODE, mode.name)
    }

    // Device-local layout / feature preferences (not synced between devices)
    fun getTabBarPosition(): TabBarPosition =
        runCatching { TabBarPosition.valueOf(prefs.getString(KEY_TAB_BAR_POSITION, null) ?: "") }.getOrDefault(TabBarPosition.TOP)

    fun setTabBarPosition(value: TabBarPosition) {
        prefs.edit().putString(KEY_TAB_BAR_POSITION, value.name).apply()
    }

    fun getTabBarVisibility(): TabBarVisibility =
        runCatching { TabBarVisibility.valueOf(prefs.getString(KEY_TAB_BAR_VISIBILITY, null) ?: "") }.getOrDefault(TabBarVisibility.AUTO)

    fun setTabBarVisibility(value: TabBarVisibility) {
        prefs.edit().putString(KEY_TAB_BAR_VISIBILITY, value.name).apply()
    }

    /** All tabs in display order (disabled tabs included); always contains every [MainTab] exactly once. */
    fun getTabOrder(): List<MainTab> {
        val stored = prefs.getString(KEY_TAB_ORDER, null).orEmpty()
            .split(",")
            .mapNotNull { name -> runCatching { MainTab.valueOf(name.trim()) }.getOrNull() }
            .distinct()
        return stored + MainTab.entries.filterNot { it in stored }
    }

    fun setTabOrder(order: List<MainTab>) {
        prefs.edit().putString(KEY_TAB_ORDER, order.joinToString(",") { it.name }).apply()
    }

    /** Tabs the user switched off. Home can never be disabled. */
    fun getDisabledTabs(): Set<MainTab> =
        prefs.getString(KEY_DISABLED_TABS, null).orEmpty()
            .split(",")
            .mapNotNull { name -> runCatching { MainTab.valueOf(name.trim()) }.getOrNull() }
            .filter { it != MainTab.HOME }
            .toSet()

    fun setDisabledTabs(tabs: Set<MainTab>) {
        prefs.edit().putString(KEY_DISABLED_TABS, tabs.filter { it != MainTab.HOME }.joinToString(",") { it.name }).apply()
    }

    fun isYoutubeEnabled(): Boolean = prefs.getBoolean(KEY_YOUTUBE_ENABLED, true)

    fun setYoutubeEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_YOUTUBE_ENABLED, value).apply()
    }

    fun isDefaultFullArticle(): Boolean =
        sqlite.getSetting(KEY_DEFAULT_FULL_ARTICLE)?.toBooleanStrictOrNull() ?: true

    fun setDefaultFullArticle(enabled: Boolean) {
        sqlite.putSetting(KEY_DEFAULT_FULL_ARTICLE, enabled.toString())
    }

    fun getSavedIds(): Set<String> = getSavedArticles().map { it.article.id }.toSet()

    fun getSavedBoards(): List<SavedBoard> = sqlite.getActiveBoards()

    fun saveSavedBoards(boards: List<SavedBoard>) {
        sqlite.saveBoardsList(boards)
    }

    fun getSavedArticles(): List<SavedArticleEntry> = sqlite.getActiveSavedArticles()

    fun saveSavedArticles(entries: List<SavedArticleEntry>) {
        sqlite.saveSavedArticlesList(entries)
    }

    fun getCustomCategories(): Set<String> {
        val raw = sqlite.getSetting(KEY_CUSTOM_CATEGORIES) ?: return emptySet()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun saveCustomCategories(cats: Set<String>) {
        val arr = JSONArray()
        cats.sorted().forEach { arr.put(it) }
        sqlite.putSetting(KEY_CUSTOM_CATEGORIES, arr.toString())
    }

    fun addCustomCategory(label: String): Set<String> {
        val clean = label.trim()
        val updated = getCustomCategories().toMutableSet()
        if (clean.isNotBlank()) {
            updated.add(clean)
            saveCustomCategories(updated)
        }
        return updated
    }

    fun renameCustomCategory(oldLabel: String, newLabel: String): Set<String> {
        val cleanNew = newLabel.trim()
        val updated = getCustomCategories().toMutableSet()
        updated.removeAll { it.equals(oldLabel.trim(), ignoreCase = true) }
        if (cleanNew.isNotBlank()) {
            updated.add(cleanNew)
        }
        saveCustomCategories(updated)
        return updated
    }

    fun removeCustomCategory(label: String): Set<String> {
        val updated = getCustomCategories().toMutableSet()
        updated.removeAll { it.equals(label.trim(), ignoreCase = true) }
        saveCustomCategories(updated)
        return updated
    }

    fun getRecipes(): List<Recipe> = sqlite.getActiveRecipes()

    fun saveRecipes(recipes: List<Recipe>) {
        sqlite.saveRecipesList(recipes)
    }

    fun getThumbnailCache(): Map<String, String> {
        val raw = prefs.getString(KEY_THUMBNAIL_CACHE, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k)
                if (k.isNotBlank() && v.isNotBlank()) {
                    result[k] = v
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun putThumbnailCache(articleLink: String, imageUrl: String) {
        if (articleLink.isBlank() || imageUrl.isBlank()) return
        try {
            val current = getThumbnailCache().toMutableMap()
            current[articleLink] = imageUrl
            val trimmed = if (current.size > 400) {
                current.entries.toList().takeLast(350).associate { it.key to it.value }
            } else {
                current
            }
            val obj = JSONObject()
            trimmed.forEach { (k, v) -> obj.put(k, v) }
            prefs.edit().putString(KEY_THUMBNAIL_CACHE, obj.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getPodcastChannels(): List<PodcastChannel> = sqlite.getActivePodcastChannels()

    fun savePodcastChannels(channels: List<PodcastChannel>) {
        sqlite.savePodcastChannelsList(channels)
    }

    fun getPodcastEpisodes(): List<PodcastEpisode> = sqlite.getPodcastEpisodes()

    fun savePodcastEpisodes(episodes: List<PodcastEpisode>) {
        sqlite.savePodcastEpisodesList(episodes)
    }

    fun getPlayedPodcastIds(): Set<String> = sqlite.getPlayedPodcastIds()

    fun savePlayedPodcastIds(ids: Set<String>) {
        sqlite.savePlayedPodcastIds(ids)
    }

    fun getPodcastPositions(): Map<String, Long> = sqlite.getPodcastPositions()

    fun savePodcastPositions(positions: Map<String, Long>) {
        sqlite.savePodcastPositions(positions)
    }

    fun getSubscriptionOrder(): List<String> {
        val raw = sqlite.getSetting(KEY_SUBSCRIPTION_ORDER) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveSubscriptionOrder(ids: List<String>) {
        try {
            val arr = JSONArray()
            ids.forEach { if (it.isNotBlank()) arr.put(it) }
            sqlite.putSetting(KEY_SUBSCRIPTION_ORDER, arr.toString())
        } catch (_: Exception) {}
    }

    fun getClockWallpaperId(): String =
        sqlite.getSetting(KEY_CLOCK_WALLPAPER_ID).orEmpty().ifBlank { "aurora" }

    fun saveClockWallpaperId(id: String) {
        sqlite.putSetting(KEY_CLOCK_WALLPAPER_ID, id)
    }

    fun getClockCustomWallpaperPath(): String? {
        val saved = sqlite.getSetting(LocalSqliteStore.SETTING_WALLPAPER_LOCAL_PATH)?.takeIf { it.isNotBlank() }
        if (saved != null && File(saved).exists()) return saved
        val defaultFile = File(appContext.filesDir, "clock_custom_wallpaper.jpg")
        return if (defaultFile.exists() && defaultFile.length() > 0L) defaultFile.absolutePath else null
    }

    fun saveClockCustomWallpaperPath(path: String?) {
        sqlite.putSetting(LocalSqliteStore.SETTING_WALLPAPER_LOCAL_PATH, path.orEmpty())
        if (!path.isNullOrBlank()) {
            try {
                val f = File(path)
                if (f.exists() && f.length() > 0L) {
                    val hash = WebDavSyncClient.sha256Hex(f.readBytes())
                    sqlite.putSetting(LocalSqliteStore.SETTING_WALLPAPER_HASH, hash)
                }
            } catch (_: Exception) {}
        }
    }

    fun getClockStyle(): String =
        sqlite.getSetting(KEY_CLOCK_STYLE).orEmpty().ifBlank { "STACKED" }

    fun saveClockStyle(style: String) {
        sqlite.putSetting(KEY_CLOCK_STYLE, style)
    }

    fun isClockShowSeconds(): Boolean =
        sqlite.getSetting(KEY_CLOCK_SHOW_SECONDS)?.toBooleanStrictOrNull() ?: true

    fun saveClockShowSeconds(show: Boolean) {
        sqlite.putSetting(KEY_CLOCK_SHOW_SECONDS, show.toString())
    }

    fun getClockScrimAlpha(): Float =
        (sqlite.getSetting(KEY_CLOCK_SCRIM_ALPHA)?.toFloatOrNull() ?: 0.22f).coerceIn(0f, 0.75f)

    fun saveClockScrimAlpha(alpha: Float) {
        sqlite.putSetting(KEY_CLOCK_SCRIM_ALPHA, alpha.coerceIn(0f, 0.75f).toString())
    }

    companion object {
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_TAB_BAR_POSITION = "tab_bar_position"
        private const val KEY_TAB_BAR_VISIBILITY = "tab_bar_visibility"
        private const val KEY_YOUTUBE_ENABLED = "youtube_enabled"
        private const val KEY_TAB_ORDER = "tab_order"
        private const val KEY_DISABLED_TABS = "disabled_tabs"
        private const val KEY_USERNAME = "username"
        private const val KEY_API_PASSWORD = "api_password"
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_IS_DEMO = "is_demo"
        private const val KEY_WEBDAV_URL = "webdav_url"
        private const val KEY_WEBDAV_USER = "webdav_user"
        private const val KEY_WEBDAV_PASS = "webdav_pass"
        private const val KEY_WEBDAV_ENABLED = "webdav_enabled"
        private const val KEY_WEBDAV_LAST_SYNC = "webdav_last_sync_ms"

        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DEFAULT_FULL_ARTICLE = "default_full_article"
        private const val KEY_CUSTOM_CATEGORIES = "custom_categories"
        private const val KEY_THUMBNAIL_CACHE = "thumbnail_cache"
        private const val KEY_SUBSCRIPTION_ORDER = "subscription_order_json"
        private const val KEY_CLOCK_WALLPAPER_ID = "clock_wallpaper_id"
        private const val KEY_CLOCK_STYLE = "clock_style"
        private const val KEY_CLOCK_SHOW_SECONDS = "clock_show_seconds"
        private const val KEY_CLOCK_SCRIM_ALPHA = "clock_scrim_alpha"
    }
}
