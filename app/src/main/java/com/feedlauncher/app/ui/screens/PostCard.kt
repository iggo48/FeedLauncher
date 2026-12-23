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

@Composable
fun PostCard(
    article: Article,
    onOpenArticle: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleRead: () -> Unit,
    onShare: () -> Unit
) {
    val contentAlpha = if (article.isRead) 0.78f else 1f
    val themeMode = LocalThemeMode.current
    val isAmoled = themeMode == AppThemeMode.AMOLED

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = if (isAmoled) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .gamepadItem(
                key = article.id,
                a = GamepadAction(R.string.pad_open, onOpenArticle),
                x = GamepadAction(if (article.isSaved) R.string.pad_unsave else R.string.pad_save, onToggleSave),
                y = GamepadAction(if (article.isRead) R.string.pad_mark_unread else R.string.pad_mark_read, onToggleRead)
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Post header (Source avatar, title, timestamp, read toggle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SourceAvatar(
                    title = article.sourceTitle,
                    iconUrl = article.sourceIconUrl,
                    domain = article.domain
                )

                Spacer(modifier = Modifier.width(10.dp))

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

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = formatRelativeTimePl(article.publishedSeconds),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = " · ",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = Icons.Filled.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                IconButton(onClick = onToggleRead) {
                    Icon(
                        imageVector = if (article.isRead) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                        contentDescription = if (article.isRead) stringResource(R.string.post_mark_unread) else stringResource(R.string.post_mark_read),
                        tint = if (article.isRead) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Clickable article content + link preview
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenArticle)
                    .alpha(contentAlpha)
            ) {
                Text(
                    text = article.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                if (article.snippet.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = article.snippet,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!article.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = article.imageUrl,
                        contentDescription = article.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .aspectRatio(16f / 9f)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                }

                if (article.domain.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = article.domain.uppercase(Locale.getDefault()),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Status strip (only when saved)
            if (article.isSaved) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.post_saved_for_later),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            // Facebook-style bottom reaction bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                PostActionButton(
                    icon = Icons.Filled.MenuBook,
                    label = stringResource(R.string.post_action_read),
                    active = false,
                    onClick = onOpenArticle,
                    modifier = Modifier.weight(1f)
                )
                PostActionButton(
                    icon = if (article.isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    label = if (article.isSaved) stringResource(R.string.post_action_saved) else stringResource(R.string.post_action_save),
                    active = article.isSaved,
                    onClick = onToggleSave,
                    modifier = Modifier.weight(1f)
                )
                PostActionButton(
                    icon = Icons.Filled.Share,
                    label = stringResource(R.string.common_share),
                    active = false,
                    onClick = onShare,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PostActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
