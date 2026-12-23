package com.feedlauncher.app.data

import androidx.annotation.StringRes
import com.feedlauncher.app.R

data class ServerConfig(
    val serverUrl: String = "",
    val username: String = "",
    val apiPassword: String = "",
    val authToken: String = "",
    val isDemo: Boolean = false
)

data class FeedCategory(
    val id: String,
    val label: String,
    val unreadCount: Int = 0
)

data class FeedSubscription(
    val id: String,
    val title: String,
    val url: String,
    val htmlUrl: String,
    val iconUrl: String?,
    val categories: List<FeedCategory>,
    val unreadCount: Int = 0
)

data class Article(
    val id: String,
    val title: String,
    val link: String,
    val domain: String,
    val author: String?,
    val sourceTitle: String,
    val sourceId: String,
    val sourceIconUrl: String?,
    val publishedSeconds: Long,
    val snippet: String,
    val htmlContent: String,
    val imageUrl: String?,
    val isRead: Boolean,
    val isSaved: Boolean = false
)

/** The base look is "clean white"; the other modes keep the same layout in dark or pure black (AMOLED). Old stored values map to CLEAN. */
enum class AppThemeMode(@StringRes val labelRes: Int) {
    CLEAN(R.string.theme_clean),
    DARK(R.string.theme_dark),
    AMOLED(R.string.theme_amoled)
}

enum class TabBarPosition(@StringRes val labelRes: Int) {
    TOP(R.string.tabbar_position_top),
    BOTTOM(R.string.tabbar_position_bottom),
    LEFT(R.string.tabbar_position_left),
    RIGHT(R.string.tabbar_position_right)
}

enum class TabBarVisibility(@StringRes val labelRes: Int) {
    ALWAYS(R.string.tabbar_visibility_always),
    AUTO(R.string.tabbar_visibility_auto),
    NEVER(R.string.tabbar_visibility_never)
}

enum class MainTab {
    FEED,
    /** Desktop only: audio CD player. */
    DISC,
    PODCASTS,
    HOME,
    SAVED,
    GAMES
}

data class RecipeIngredient(
    val text: String,
    val isSectionHeader: Boolean = false
)

data class RecipeStep(
    val number: Int,
    val text: String,
    val isSectionHeader: Boolean = false
)

data class Recipe(
    val id: String,
    val title: String,
    val sourceUrl: String,
    val domain: String,
    val imageUrl: String?,
    val description: String = "",
    val prepTime: String = "",
    val cookTime: String = "",
    val totalTime: String = "",
    val servings: String = "",
    val ingredients: List<RecipeIngredient> = emptyList(),
    val steps: List<RecipeStep> = emptyList(),
    val checkedIngredients: Set<Int> = emptySet(),
    val addedAtSeconds: Long = System.currentTimeMillis() / 1000L,
    /** The recipe board this recipe lives in (null only for legacy recipes before migration). */
    val boardId: String? = null
)

sealed class ReaderBlock {
    data class Heading(val text: String) : ReaderBlock()
    data class Paragraph(val text: String) : ReaderBlock()
    data class Quote(val text: String) : ReaderBlock()
    data class Image(val url: String, val caption: String? = null) : ReaderBlock()
}

/** What a board holds: saved articles, or recipes imported from URLs. */
enum class BoardType { ARTICLES, RECIPES }

/** A game shown in the Games tab: an installed Android game, or a Steam game on desktop. */
data class GameEntry(
    val id: String,
    val name: String,
    /** Ready bitmap icon (Android app icons). */
    val icon: androidx.compose.ui.graphics.ImageBitmap? = null,
    /** Image URL or local file path (Steam artwork). */
    val iconSource: String? = null,
    /** Short text shown behind the image while there is no cover (ROM console tag). */
    val badge: String? = null,
    /** Transparent game logo drawn centred over a darkened, blurred [iconSource] (ROM covers). */
    val logoSource: String? = null,
    /** Android: package name. Steam: app id. */
    val launchTarget: String = id
)

data class SavedBoard(
    val id: String,
    val name: String,
    val createdAtSeconds: Long = System.currentTimeMillis() / 1000L,
    val type: BoardType = BoardType.ARTICLES
)

data class SavedArticleEntry(
    val article: Article,
    val boardIds: Set<String> = emptySet(),
    val savedAtSeconds: Long = System.currentTimeMillis() / 1000L
)

data class StreamResponse(
    val items: List<Article>,
    val continuation: String?
)

enum class PodcastSourceType {
    RSS_AUDIO,
    YOUTUBE
}

data class PodcastChannel(
    val id: String,
    val title: String,
    val feedUrl: String,
    val siteUrl: String = "",
    val author: String = "",
    val description: String = "",
    val imageUrl: String? = null,
    val sourceType: PodcastSourceType = PodcastSourceType.RSS_AUDIO,
    val addedAtSeconds: Long = System.currentTimeMillis() / 1000L
)

data class PodcastEpisode(
    val id: String,
    val channelId: String,
    val channelTitle: String,
    val title: String,
    val description: String = "",
    val audioUrl: String? = null,
    val videoUrl: String? = null,
    val videoId: String? = null,
    val imageUrl: String? = null,
    val publishedSeconds: Long = 0L,
    val durationSeconds: Long = 0L,
    val sourceType: PodcastSourceType = PodcastSourceType.RSS_AUDIO,
    val isVideoEnclosure: Boolean = false
)

data class PodcastSearchResult(
    val id: String,
    val title: String,
    val author: String,
    val feedUrl: String,
    val imageUrl: String? = null,
    val subtitle: String = "",
    val sourceType: PodcastSourceType = PodcastSourceType.RSS_AUDIO
)

data class PodcastPlaybackState(
    val currentEpisode: PodcastEpisode? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: String? = null
)

data class WebDavConfig(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val enabled: Boolean = false
) {
    fun isConfigured(): Boolean = enabled && serverUrl.isNotBlank()
}
