package com.feedlauncher.app.ui.screens

import com.feedlauncher.app.ui.theme.safeTopPadding
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.Settings
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.activity.compose.BackHandler
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.delay
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.core.graphics.drawable.toBitmap
import com.feedlauncher.app.R
import com.feedlauncher.app.ui.MAX_FAVORITE_APPS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

// Android-only: installed-app drawer, launching apps, and opening the system clock app.
// (Not used by the desktop build, which has no app drawer.)

internal const val AppDrawerSupported = true

/** "Set as default launcher" only makes sense on Android. */
internal const val DefaultLauncherSettingSupported = true

internal suspend fun loadInstalledLauncherApps(context: Context): List<InstalledLauncherApp> =
    withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = try {
            pm.queryIntentActivities(mainIntent, 0)
        } catch (_: Exception) {
            emptyList()
        }
        val myPkg = context.packageName
        val collator = Collator.getInstance(Locale.getDefault()).apply {
            strength = Collator.PRIMARY
        }

        val unique = linkedMapOf<String, InstalledLauncherApp>()
        for (ri in resolved) {
            val actInfo = ri.activityInfo ?: continue
            val pkg = actInfo.packageName ?: continue
            val actName = actInfo.name ?: continue
            if (pkg == myPkg) continue
            val key = "$pkg/$actName"
            if (unique.containsKey(key)) continue
            val label = try {
                ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
            } catch (_: Exception) {
                pkg
            }
            val iconBitmap = try {
                val drawable = ri.loadIcon(pm)
                drawable?.toBitmap(width = 120, height = 120)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
            unique[key] = InstalledLauncherApp(
                packageName = pkg,
                activityName = actName,
                label = label,
                icon = iconBitmap
            )
        }

        unique.values.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppDrawerOverlay(
    apps: List<InstalledLauncherApp>,
    isLoading: Boolean,
    onLaunchApp: (InstalledLauncherApp) -> Unit,
    onOpenAppInfo: (InstalledLauncherApp) -> Unit,
    favoriteKeys: Set<String>,
    favoritesFull: Boolean,
    onToggleFavorite: (InstalledLauncherApp) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var menuAppKey by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var isSearchExpanded by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            delay(80L)
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {}
        }
    }

    BackHandler {
        if (query.isNotBlank() || isSearchExpanded) {
            query = ""
            isSearchExpanded = false
        } else {
            onDismiss()
        }
    }

    val filteredApps = remember(apps, query) {
        val q = query.trim()
        if (q.isBlank()) {
            apps
        } else {
            apps.filter {
                it.label.contains(q, ignoreCase = true) ||
                    it.packageName.contains(q, ignoreCase = true)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.84f))
            .safeTopPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top swipe-down handle + header with search magnifying glass
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var dragDown = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragDown = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                dragDown += dragAmount
                                if (dragDown > 85f) {
                                    onDismiss()
                                }
                            }
                        )
                    }
                    .padding(top = 10.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.35f))
                        .clickable(onClick = onDismiss)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSearchExpanded) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.drawer_search_placeholder),
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 14.sp
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.85f)
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        if (query.isNotBlank()) {
                                            query = ""
                                        } else {
                                            isSearchExpanded = false
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.common_clear),
                                        tint = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (filteredApps.size == 1) {
                                        onLaunchApp(filteredApps.first())
                                    }
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
                                focusedContainerColor = Color.White.copy(alpha = 0.10f),
                                unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
                                cursorColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Apps,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.drawer_apps_count, apps.size),
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            onClick = { isSearchExpanded = true },
                            color = Color.White.copy(alpha = 0.14f),
                            shape = CircleShape,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = stringResource(R.string.drawer_search_cd),
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            onClick = onDismiss,
                            color = Color.White.copy(alpha = 0.14f),
                            shape = CircleShape,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.drawer_close_cd),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isLoading && apps.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color.White)
                }
            } else if (filteredApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (query.isNotBlank()) stringResource(R.string.drawer_not_found, query) else stringResource(R.string.drawer_empty),
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 10.dp,
                        bottom = 28.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = filteredApps,
                        key = { "${it.packageName}/${it.activityName}" }
                    ) { app ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .combinedClickable(
                                    onClick = { onLaunchApp(app) },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        menuAppKey = "${app.packageName}/${app.activityName}"
                                    }
                                )
                                .padding(vertical = 6.dp, horizontal = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (app.icon != null) {
                                    Image(
                                        bitmap = app.icon,
                                        contentDescription = app.label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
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
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = app.label,
                                color = Color.White,
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            // Long-press menu: favorites (round icons on Home) and app info
                            val appKey = "${app.packageName}/${app.activityName}"
                            DropdownMenu(
                                expanded = menuAppKey == appKey,
                                onDismissRequest = { menuAppKey = null }
                            ) {
                                val isFavorite = appKey in favoriteKeys
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (isFavorite) stringResource(R.string.fav_remove)
                                            else if (favoritesFull) stringResource(R.string.fav_full, MAX_FAVORITE_APPS)
                                            else stringResource(R.string.fav_add)
                                        )
                                    },
                                    enabled = isFavorite || !favoritesFull,
                                    onClick = {
                                        menuAppKey = null
                                        onToggleFavorite(app)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.fav_app_info)) },
                                    onClick = {
                                        menuAppKey = null
                                        onOpenAppInfo(app)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun launchInstalledApp(context: Context, app: InstalledLauncherApp) {
    try {
        val explicit = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        context.startActivity(explicit)
        return
    } catch (_: Exception) {}

    try {
        val fallback = context.packageManager.getLaunchIntentForPackage(app.packageName)
        if (fallback != null) {
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
        }
    } catch (_: Exception) {}
}

internal fun openAppDetailsSettings(context: Context, packageName: String) {
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {}
}

internal fun openSystemClockApp(context: Context) {
    val standardActions = listOf(
        AlarmClock.ACTION_SHOW_ALARMS,
        AlarmClock.ACTION_SHOW_TIMERS
    )
    for (action in standardActions) {
        try {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return
        } catch (_: Exception) {}
    }

    val clockPackages = listOf(
        "com.google.android.deskclock",
        "com.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock",
        "com.coloros.alarmclock",
        "com.huawei.deskclock",
        "com.asus.deskclock",
        "com.motorola.timeweatherwidget"
    )
    val pm = context.packageManager
    for (pkg in clockPackages) {
        try {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return
            }
        } catch (_: Exception) {}
    }
}
