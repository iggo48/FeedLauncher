package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feedlauncher.app.R
import com.feedlauncher.app.ui.theme.LocalWindowWidth

/** Key of an installed app in the favorites list. */
internal fun InstalledLauncherApp.favoriteKey(): String = "$packageName/$activityName"

/**
 * Favorite apps as round icons in a row at the bottom of Home. Tap launches; long-press offers removing the app from
 * the favorites or opening its system info.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FavoriteAppsRow(
    apps: List<InstalledLauncherApp>,
    onLaunch: (InstalledLauncherApp) -> Unit,
    onRemove: (InstalledLauncherApp) -> Unit,
    onInfo: (InstalledLauncherApp) -> Unit,
    modifier: Modifier = Modifier
) {
    if (apps.isEmpty()) return
    val haptics = LocalHapticFeedback.current
    var menuKey by remember { mutableStateOf<String?>(null) }
    val gap = 12.dp
    // icons shrink a little on narrow screens so that a full row of favorites always fits
    val iconSize: Dp = ((LocalWindowWidth.current - 40.dp - gap * (apps.size - 1)) / apps.size).coerceIn(40.dp, 58.dp)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        apps.forEach { app ->
            val key = app.favoriteKey()
            Box {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .combinedClickable(
                            onClick = { onLaunch(app) },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuKey = key
                            }
                        )
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (app.icon != null) {
                        Image(
                            bitmap = app.icon,
                            contentDescription = app.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(iconSize).clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(iconSize)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = app.label.firstOrNull()?.uppercaseChar()?.toString() ?: "A",
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                        }
                    }
                }
                DropdownMenu(expanded = menuKey == key, onDismissRequest = { menuKey = null }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.fav_remove)) },
                        onClick = { menuKey = null; onRemove(app) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.fav_app_info)) },
                        onClick = { menuKey = null; onInfo(app) }
                    )
                }
            }
        }
    }
}
