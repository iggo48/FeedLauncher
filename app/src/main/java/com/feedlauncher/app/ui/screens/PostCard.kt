package com.feedlauncher.app.ui.screens

import com.feedlauncher.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import com.feedlauncher.app.ui.theme.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.feedlauncher.app.data.AppThemeMode
import com.feedlauncher.app.data.Article
import com.feedlauncher.app.data.FreshRssClient
import com.feedlauncher.app.ui.theme.LocalThemeMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * A post in the feed, laid out like a social-media timeline: avatar + name + time on top, the content under it, a big
 * rounded picture, and an icon-only action row, with posts separated by hairlines instead of boxed cards.
 */
@Composable
fun PostCard(
    article: Article,
    onOpenArticle: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleRead: () -> Unit,
    onShare: () -> Unit
) {
    val contentAlpha = if (article.isRead) 0.72f else 1f

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp)
        ) {
            // Author line: avatar, source name (+ unread dot), "domain · time"
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceAvatar(
                    title = article.sourceTitle,
                    iconUrl = article.sourceIconUrl,
                    domain = article.domain,
                    sizeDp = 44
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = article.sourceTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!article.isRead) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            if (article.domain.isNotBlank()) append(article.domain.removePrefix("www.")).append(" · ")
                            append(formatRelativeTimePl(article.publishedSeconds))
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Content: tap anywhere to open the article
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenArticle)
                    .alpha(contentAlpha)
            ) {
                Text(
                    text = article.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (article.snippet.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = article.snippet,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!article.imageUrl.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    AsyncImage(
                        model = article.imageUrl,
                        contentDescription = article.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                }
            }

            // Action row (icons only, like like / comment / share): read, save, share ... mark read
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PostActionIcon(
                    icon = Icons.Filled.MenuBook,
                    description = stringResource(R.string.post_action_read),
                    active = false,
                    onClick = onOpenArticle
                )
                PostActionIcon(
                    icon = if (article.isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    description = if (article.isSaved) stringResource(R.string.post_action_saved) else stringResource(R.string.post_action_save),
                    active = article.isSaved,
                    onClick = onToggleSave
                )
                PostActionIcon(
                    icon = Icons.Filled.Share,
                    description = stringResource(R.string.common_share),
                    active = false,
                    onClick = onShare
                )
                Spacer(modifier = Modifier.weight(1f))
                PostActionIcon(
                    icon = if (article.isRead) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                    description = if (article.isRead) stringResource(R.string.post_mark_unread) else stringResource(R.string.post_mark_read),
                    active = article.isRead,
                    onClick = onToggleRead
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    }
}

@Composable
private fun PostActionIcon(
    icon: ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun SourceAvatar(
    title: String,
    iconUrl: String?,
    domain: String? = null,
    sizeDp: Int = 40
) {
    val avatarColors = listOf(
        Color(0xFF1877F2),
        Color(0xFF42B72A),
        Color(0xFFE41E3F),
        Color(0xFFF7B928),
        Color(0xFF9360F7),
        Color(0xFF00A4A6)
    )
    val bgColor = avatarColors[abs(title.hashCode()) % avatarColors.size]
    val initial = title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "R"

    val candidateUrls = remember(iconUrl, domain) {
        buildList {
            if (!iconUrl.isNullOrBlank()) add(iconUrl.trim())
            val cleanDomain = domain?.trim()?.removePrefix("www.")?.takeIf {
                it.contains(".") && !FreshRssClient.isPrivateOrLocalHost(it) && !it.startsWith("100.")
            }
            if (cleanDomain != null) {
                add("https://www.google.com/s2/favicons?domain=$cleanDomain&sz=128")
                add("https://icons.duckduckgo.com/ip3/$cleanDomain.ico")
            }
        }
    }

    var currentIndex by remember(candidateUrls) { mutableIntStateOf(0) }
    var imageLoaded by remember(candidateUrls) { mutableStateOf(false) }
    val activeUrl = candidateUrls.getOrNull(currentIndex)

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (imageLoaded) Color.White else bgColor),
        contentAlignment = Alignment.Center
    ) {
        if (!imageLoaded) {
            Text(
                text = initial,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (sizeDp * 0.42f).sp
            )
        }
        if (activeUrl != null) {
            AsyncImage(
                model = activeUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                onSuccess = { imageLoaded = true },
                onError = {
                    imageLoaded = false
                    if (currentIndex + 1 < candidateUrls.size) {
                        currentIndex += 1
                    }
                },
                modifier = Modifier
                    .size(sizeDp.dp)
                    .clip(CircleShape)
            )
        }
    }
}

fun formatRelativeTimePl(publishedSeconds: Long): String {
    val nowSeconds = System.currentTimeMillis() / 1000L
    val diff = (nowSeconds - publishedSeconds).coerceAtLeast(0L)
    return when {
        diff < 60 -> com.feedlauncher.app.FeedLauncherApplication.str(R.string.time_just_now)
        diff < 3600 -> com.feedlauncher.app.FeedLauncherApplication.str(R.string.time_minutes_ago, (diff / 60).toInt())
        diff < 86400 -> com.feedlauncher.app.FeedLauncherApplication.str(R.string.time_hours_ago, (diff / 3600).toInt())
        diff < 172800 -> com.feedlauncher.app.FeedLauncherApplication.str(R.string.time_yesterday)
        diff < 604800 -> com.feedlauncher.app.FeedLauncherApplication.str(R.string.time_days_ago, (diff / 86400).toInt())
        else -> {
            val fmt = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
            fmt.format(Date(publishedSeconds * 1000L))
        }
    }
}
