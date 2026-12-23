package com.feedlauncher.app.ui.screens

import com.feedlauncher.app.ui.theme.safeTopPadding
import com.feedlauncher.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Image
import com.feedlauncher.app.ui.theme.ThemeAccent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.feedlauncher.app.ui.theme.ThemeAccents
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.hoverable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.horizontalScroll
import com.feedlauncher.app.ui.theme.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Brightness2
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Checkbox
import androidx.compose.material3.RadioButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feedlauncher.app.data.AppThemeMode
import com.feedlauncher.app.data.MainTab
import com.feedlauncher.app.data.TabBarPosition
import com.feedlauncher.app.data.TabBarVisibility
import com.feedlauncher.app.data.FeedCategory
import com.feedlauncher.app.data.FeedSubscription
import com.feedlauncher.app.data.FreshRssClient
import com.feedlauncher.app.data.ServerConfig
import com.feedlauncher.app.data.WebDavConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.net.URI

@Composable
fun ChannelsScreen(
    config: ServerConfig?,
    themeMode: AppThemeMode,
    defaultFullArticle: Boolean,
    categories: List<FeedCategory>,
    subscriptions: List<FeedSubscription>,
    onSelectStream: (streamId: String, title: String) -> Unit,
    onAddFeedClick: () -> Unit,
    onCreateCategory: (label: String, initialFeedIds: Set<String>) -> Unit,
    onRenameCategory: (category: FeedCategory, newLabel: String) -> Unit,
    onDeleteCategory: (category: FeedCategory) -> Unit,
    onAssignFeedCategory: (subscription: FeedSubscription, selectedCategoryLabel: String?) -> Unit,
    onDeleteFeed: (subscription: FeedSubscription) -> Unit = {},
    onMoveSubscription: (subscriptionId: String, delta: Int) -> Unit = { _, _ -> },
    onMarkAllRead: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    themeAccent: String = "graphite",
    onSelectThemeAccent: (String) -> Unit = {},
    tabBarPosition: TabBarPosition = TabBarPosition.TOP,
    onSelectTabBarPosition: (TabBarPosition) -> Unit = {},
    showTabLabels: Boolean = false,
    onToggleTabLabels: (Boolean) -> Unit = {},
    tabBarVisibility: TabBarVisibility = TabBarVisibility.AUTO,
    onSelectTabBarVisibility: (TabBarVisibility) -> Unit = {},
    youtubeEnabled: Boolean = true,
    onToggleYoutubeEnabled: (Boolean) -> Unit = {},
    tabOrder: List<MainTab> = MainTab.entries,
    disabledTabs: Set<MainTab> = emptySet(),
    onToggleTab: (MainTab, Boolean) -> Unit = { _, _ -> },
    onMoveTab: (MainTab, Int) -> Unit = { _, _ -> },
    onToggleDefaultFullArticle: () -> Unit,
    webDavConfig: WebDavConfig = WebDavConfig(),
    isWebDavSyncing: Boolean = false,
    lastWebDavSyncMs: Long = 0L,
    webDavSyncMessage: String? = null,
    onSaveWebDavConfig: (serverUrl: String, username: String, password: String, enabled: Boolean) -> Unit = { _, _, _, _ -> },
    onSyncWebDavNow: () -> Unit = {},
    onRestoreBackup: () -> Unit = {},
    onOpenLauncherSettings: () -> Unit = {},
    onLogout: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val isAmoled = themeMode == AppThemeMode.AMOLED
    val isCustomAccent = com.feedlauncher.app.ui.theme.parseCustomAccent(themeAccent) != null
    var showCustomAccentDialog by remember { mutableStateOf(false) }
    val cardBorder = if (isAmoled) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
    var showCreateCategoryDialog by remember { mutableStateOf(false) }
    var showWebDavDialog by remember { mutableStateOf(false) }
    var isEditingCategories by remember { mutableStateOf(false) }
    if (showCustomAccentDialog) {
        CustomAccentDialog(
            initial = com.feedlauncher.app.ui.theme.parseCustomAccent(themeAccent)
                ?: com.feedlauncher.app.ui.theme.accentColorFor(themeAccent, AppThemeMode.CLEAN),
            onApply = { onSelectThemeAccent(com.feedlauncher.app.ui.theme.customAccentId(it)); showCustomAccentDialog = false },
            onDismiss = { showCustomAccentDialog = false }
        )
    }
    var isEditingSubscriptions by remember { mutableStateOf(false) }
    val visibleTabs = SettingsTab.entries.filter {
        it != SettingsTab.APP || FullscreenSupported || DisplayModeSupported || AutostartSupported || UpdatesSupported || GamepadSupported || DefaultLauncherSettingSupported
    }
    var settingsTabIndex by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    val settingsTab = visibleTabs.getOrElse(settingsTabIndex) { visibleTabs.first() }
    var renamingCategory by remember { mutableStateOf<FeedCategory?>(null) }
    var deletingCategory by remember { mutableStateOf<FeedCategory?>(null) }
    var editingSubscription by remember { mutableStateOf<FeedSubscription?>(null) }
    var deletingSubscription by remember { mutableStateOf<FeedSubscription?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (onBack != null) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (isAmoled) 0.dp else 2.dp
            ) {
                Column(modifier = Modifier.safeTopPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_back),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.menu_title),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
            }
        }

        SettingsTabBar(
            tabs = visibleTabs,
            selected = settingsTab,
            onSelect = { settingsTabIndex = visibleTabs.indexOf(it) },
            modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 760.dp).fillMaxWidth()
        )

        androidx.compose.runtime.key(settingsTab) {
        ScrollableLazyColumn(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        if (settingsTab == SettingsTab.SYNC) {
            item { SettingsSectionHeader(stringResource(R.string.settings_section_sync)) }
            item { SettingsSubLabel(stringResource(R.string.settings_rss_login)) }
            // Server Account Card
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SourceAvatar(
                                title = config?.username ?: "U",
                                iconUrl = null,
                                sizeDp = 44
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (config?.isDemo == true) stringResource(R.string.menu_demo_mode) else config?.username.orEmpty(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                )
                                Text(
                                    text = if (config?.isDemo == true) stringResource(R.string.menu_demo_subtitle) else config?.serverUrl.orEmpty(),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onLogout)
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.menu_logout),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            item { SettingsSubLabel(stringResource(R.string.settings_webdav_login)) }
            item {
                val isConfigured = webDavConfig.isConfigured()
                val lastSyncLabel = if (lastWebDavSyncMs > 0L) {
                    val formattedDate = remember(lastWebDavSyncMs) {
                        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(lastWebDavSyncMs))
                    }
                    stringResource(R.string.menu_webdav_last_sync, formattedDate)
                } else {
                    stringResource(R.string.menu_webdav_never_synced)
                }
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isConfigured) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = if (isConfigured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.menu_webdav_title),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = if (isConfigured) {
                                        "${webDavConfig.serverUrl} · $lastSyncLabel"
                                    } else {
                                        stringResource(R.string.menu_webdav_subtitle_default)
                                    },
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (!webDavSyncMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = webDavSyncMessage,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showWebDavDialog = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isConfigured) stringResource(R.string.common_settings) else stringResource(R.string.menu_webdav_configure), fontSize = 13.sp)
                            }

                            Button(
                                onClick = {
                                    if (isConfigured) onSyncWebDavNow() else showWebDavDialog = true
                                },
                                enabled = !isWebDavSyncing,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                if (isWebDavSyncing) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.menu_webdav_syncing), fontSize = 13.sp)
                                } else {
                                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.menu_webdav_sync_now), fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onRestoreBackup)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Backup,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.menu_restore_backup_title),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = stringResource(R.string.menu_restore_backup_subtitle),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
        if (settingsTab == SettingsTab.APPEARANCE) {
            item { SettingsSectionHeader(stringResource(R.string.settings_section_appearance)) }
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder
                ) {
                    Column {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = when (themeMode) {
                                        AppThemeMode.AMOLED -> Icons.Filled.Brightness2
                                        AppThemeMode.DARK -> Icons.Filled.DarkMode
                                        AppThemeMode.CLEAN -> Icons.Filled.LightMode
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.menu_theme_title),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AppThemeMode.entries.chunked(3).forEach { rowModes ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowModes.forEach { mode ->
                                            val selected = themeMode == mode
                                            val chipIcon = when (mode) {
                                                AppThemeMode.AMOLED -> Icons.Filled.Brightness2
                                                AppThemeMode.DARK -> Icons.Filled.DarkMode
                                                AppThemeMode.CLEAN -> Icons.Filled.LightMode
                                            }
                                            FilterChip(
                                                selected = selected,
                                                onClick = { onSelectThemeMode(mode) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = chipIcon,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = stringResource(mode.labelRes),
                                                        fontSize = 12.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                ),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (rowModes.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.settings_accent_title),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            // The accent palette: tap a colour to use it everywhere (selected tab, switches, buttons).
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                              (ThemeAccents.map<ThemeAccent, ThemeAccent?> { it } + null).chunked(6).forEach { accentRow ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                accentRow.forEach { entry ->
                                    // null = the "custom colour" swatch; a saved custom colour is shown on it
                                    val accent = entry ?: ThemeAccent(
                                        if (isCustomAccent) themeAccent else "custom",
                                        com.feedlauncher.app.ui.theme.parseCustomAccent(themeAccent) ?: Color.Transparent
                                    )
                                    val shown = if (entry == null && !isCustomAccent) Color.Transparent
                                        else com.feedlauncher.app.ui.theme.accentColorFor(accent.id, themeMode)
                                    val chosen = accent.id == themeAccent
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .then(
                                                if (entry == null && !isCustomAccent) Modifier.background(
                                                    androidx.compose.ui.graphics.Brush.sweepGradient(
                                                        listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                                                    )
                                                ) else Modifier.background(shown)
                                            )
                                            .border(
                                                width = if (chosen) 3.dp else 1.dp,
                                                color = if (chosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                                shape = CircleShape
                                            )
                                            .clickable(role = androidx.compose.ui.semantics.Role.RadioButton) {
                                                if (entry == null) showCustomAccentDialog = true else onSelectThemeAccent(accent.id)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (accent.id == com.feedlauncher.app.ui.theme.WALLPAPER_ACCENT && !chosen) {
                                            Icon(
                                                Icons.Filled.Image, contentDescription = stringResource(R.string.settings_accent_wallpaper),
                                                tint = if (shown.luminance() > 0.55f) Color(0xFF101114) else Color.White, modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        if (entry == null && !chosen) {
                                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.settings_accent_custom), tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                        if (chosen) {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = if (shown.luminance() > 0.55f) Color(0xFF101114) else Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                }
                              }
                            }
                        }


                    }
                }
            }
        }
        if (settingsTab == SettingsTab.GAMES) {
            item { SettingsSectionHeader(stringResource(R.string.settings_section_roms)) }
            item { RomSettingsCard() }
        }
        if (settingsTab == SettingsTab.APPEARANCE) {
            item { SettingsSectionHeader(stringResource(R.string.settings_section_layout)) }
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder
                ) {
                    Column {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_tabbar_position_title),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsChoiceRow(
                                options = TabBarPosition.entries,
                                selected = tabBarPosition,
                                label = { stringResource(it.labelRes) },
                                onSelect = onSelectTabBarPosition
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_tabbar_visibility_title),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsChoiceRow(
                                options = TabBarVisibility.entries,
                                selected = tabBarVisibility,
                                label = { stringResource(it.labelRes) },
                                onSelect = onSelectTabBarVisibility
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleTabLabels(!showTabLabels) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_tab_labels_title),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = stringResource(R.string.settings_tab_labels_subtitle),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = showTabLabels, onCheckedChange = onToggleTabLabels)
                        }
                    }
                }
            }
        }
        if (settingsTab == SettingsTab.APP) {
            if (FullscreenSupported) {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = cardBorder
                    ) {
                        val fullscreen = isFullscreenWindow()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { setFullscreenWindow(!fullscreen) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fullscreen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_fullscreen_title),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = stringResource(R.string.settings_fullscreen_subtitle),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = fullscreen,
                                onCheckedChange = { setFullscreenWindow(it) }
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        var startFullscreen by remember { mutableStateOf(startInFullscreen()) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { startFullscreen = !startFullscreen; setStartInFullscreen(startFullscreen) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fullscreen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_start_fullscreen_title),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = stringResource(R.string.settings_start_fullscreen_subtitle),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = startFullscreen,
                                onCheckedChange = { startFullscreen = it; setStartInFullscreen(it) }
                            )
                        }
                    }
                }
            }
            if (DisplayModeSupported) {
                item { DisplayModeSettingsCard(cardBorder) }
            }
            if (AutostartSupported) {
                item { AutostartSettingsCard(cardBorder) }
            }
            if (UpdatesSupported) {
                item { UpdateSettingsCard(cardBorder) }
            }
            if (GamepadSupported) {
                item { GamepadLegendCard() }
            }
        }
        if (settingsTab == SettingsTab.APPEARANCE) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder
                ) {
                    Column {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Text(
                                text = stringResource(R.string.settings_layout_tabs_title),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = stringResource(R.string.settings_layout_tabs_hint),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        val tabInfo = mapOf(
                            MainTab.FEED to (Icons.Filled.RssFeed to R.string.tab_rss),
                            MainTab.DISC to (Icons.Filled.Album to R.string.tab_disc),
                            MainTab.PODCASTS to (Icons.Filled.Headphones to R.string.tab_podcasts),
                            MainTab.HOME to (Icons.Filled.Home to R.string.tab_home),
                            MainTab.SAVED to (Icons.Filled.Bookmark to R.string.tab_saved),
                            MainTab.GAMES to (Icons.Filled.SportsEsports to R.string.tab_games)
                        )
                        tabOrder.filter { it != MainTab.DISC || DiscTabSupported }.forEachIndexed { index, tab ->
                            val info = tabInfo[tab] ?: return@forEachIndexed
                            val enabled = tab == MainTab.HOME || tab !in disabledTabs
                            if (index > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = info.first,
                                    contentDescription = null,
                                    tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(info.second),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                    )
                                    if (tab == MainTab.HOME) {
                                        Text(
                                            text = stringResource(R.string.settings_layout_home_always),
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { onMoveTab(tab, -1) }, enabled = index > 0) {
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowUp,
                                        contentDescription = stringResource(R.string.settings_layout_move_up_cd)
                                    )
                                }
                                IconButton(onClick = { onMoveTab(tab, 1) }, enabled = index < tabOrder.lastIndex) {
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.settings_layout_move_down_cd)
                                    )
                                }
                                if (tab == MainTab.HOME) {
                                    Spacer(modifier = Modifier.width(52.dp))
                                } else {
                                    Switch(
                                        checked = enabled,
                                        onCheckedChange = { onToggleTab(tab, it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (settingsTab == SettingsTab.APP) {
            if (DefaultLauncherSettingSupported) {
                item { SettingsSectionHeader(stringResource(R.string.settings_section_defaults)) }
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = cardBorder
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenLauncherSettings)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Home,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.menu_default_launcher_title),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = stringResource(R.string.menu_default_launcher_subtitle),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                }
            }
        }
        if (settingsTab == SettingsTab.RSS) {
            item { SettingsSectionHeader(stringResource(R.string.settings_section_rss)) }
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder
                ) {
                    Column {
                        Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onAddFeedClick,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.menu_add_rss), fontSize = 13.sp)
                            }

                            OutlinedButton(
                                onClick = onMarkAllRead,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.menu_mark_all_read), fontSize = 13.sp)
                            }
                        }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onToggleDefaultFullArticle)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Article,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.menu_default_full_article_title),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = stringResource(R.string.menu_default_full_article_subtitle),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = defaultFullArticle,
                                onCheckedChange = { onToggleDefaultFullArticle() }
                            )
                        }
                    }
                }
            }

            // Folders / Categories header with "Edytuj" toggle and "Nowa kategoria" action
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.menu_folders_header, categories.size),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (categories.isNotEmpty()) {
                            TextButton(
                                onClick = { isEditingCategories = !isEditingCategories },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = if (isEditingCategories) Icons.Filled.Check else Icons.Filled.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isEditingCategories) stringResource(R.string.common_done) else stringResource(R.string.common_edit),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        TextButton(
                            onClick = { showCreateCategoryDialog = true },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CreateNewFolder,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.menu_new_category),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder
                ) {
                    val allChannelsTitle = stringResource(R.string.common_all)
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectStream(FreshRssClient.STREAM_READING_LIST, allChannelsTitle) }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RssFeed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.menu_all_channels),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        categories.forEach { cat ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectStream(cat.id, cat.label) }
                                    .padding(
                                        start = 14.dp,
                                        top = if (isEditingCategories) 8.dp else 14.dp,
                                        bottom = if (isEditingCategories) 8.dp else 14.dp,
                                        end = if (isEditingCategories) 4.dp else 14.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = cat.label,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (cat.unreadCount > 0) {
                                    UnreadPill(cat.unreadCount)
                                    if (isEditingCategories) {
                                        Spacer(modifier = Modifier.width(2.dp))
                                    }
                                }
                                if (isEditingCategories) {
                                    IconButton(onClick = { renamingCategory = cat }) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = stringResource(R.string.dialog_rename_category_title),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(onClick = { deletingCategory = cat }) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = stringResource(R.string.dialog_delete_category_title),
                                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Individual feeds header with "Edytuj" toggle (matching FOLDERY)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.menu_subscriptions_header, subscriptions.size),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (subscriptions.isNotEmpty()) {
                        TextButton(
                            onClick = { isEditingSubscriptions = !isEditingSubscriptions },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (isEditingSubscriptions) Icons.Filled.Check else Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isEditingSubscriptions) stringResource(R.string.common_done) else stringResource(R.string.common_edit),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            itemsIndexed(subscriptions, key = { _, it -> it.id }) { subIndex, sub ->
                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectStream(sub.id, sub.title) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 12.dp,
                                top = 10.dp,
                                bottom = 10.dp,
                                end = if (isEditingSubscriptions) 4.dp else 12.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val subDomain = try {
                            URI(sub.htmlUrl.ifBlank { sub.url }).host?.removePrefix("www.")
                        } catch (_: Exception) {
                            null
                        }
                        SourceAvatar(
                            title = sub.title,
                            iconUrl = sub.iconUrl,
                            domain = subDomain,
                            sizeDp = 36
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sub.title,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (sub.categories.isNotEmpty()) {
                                    sub.categories.joinToString(", ") { it.label }
                                } else {
                                    stringResource(R.string.menu_no_category)
                                },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (sub.unreadCount > 0) {
                            UnreadPill(sub.unreadCount)
                            if (isEditingSubscriptions) {
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                        }
                        if (isEditingSubscriptions) {
                            IconButton(
                                onClick = { onMoveSubscription(sub.id, -1) },
                                enabled = subIndex > 0,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowUp,
                                    contentDescription = stringResource(R.string.menu_move_up),
                                    tint = if (subIndex > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { onMoveSubscription(sub.id, 1) },
                                enabled = subIndex < subscriptions.lastIndex,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.menu_move_down),
                                    tint = if (subIndex < subscriptions.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { editingSubscription = sub },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FolderOpen,
                                    contentDescription = stringResource(R.string.menu_assign_category),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { deletingSubscription = sub },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = stringResource(R.string.menu_delete_feed_cd),
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }

        }
        if (settingsTab == SettingsTab.PODCASTS) {
            item { SettingsSectionHeader(stringResource(R.string.settings_section_playback)) }
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleYoutubeEnabled(!youtubeEnabled) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SmartDisplay,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_youtube_title),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = stringResource(R.string.settings_youtube_subtitle),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = youtubeEnabled,
                                onCheckedChange = { onToggleYoutubeEnabled(it) }
                            )
                        }
                    }
                }
            }

        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
        }
        }
    }

    if (showWebDavDialog) {
        WebDavConfigDialog(
            initialConfig = webDavConfig,
            onDismiss = { showWebDavDialog = false },
            onSave = { url, user, pass, enabled ->
                showWebDavDialog = false
                onSaveWebDavConfig(url, user, pass, enabled)
            }
        )
    }

    if (showCreateCategoryDialog) {
        CreateCategoryDialog(
            subscriptions = subscriptions,
            onDismiss = { showCreateCategoryDialog = false },
            onConfirm = { label, selectedFeedIds ->
                showCreateCategoryDialog = false
                onCreateCategory(label, selectedFeedIds)
            }
        )
    }

    val subToEdit = editingSubscription
    if (subToEdit != null) {
        AssignCategoryDialog(
            subscription = subToEdit,
            allCategories = categories,
            onDismiss = { editingSubscription = null },
            onConfirm = { chosenLabel ->
                editingSubscription = null
                onAssignFeedCategory(subToEdit, chosenLabel)
            }
        )
    }

    val subToDelete = deletingSubscription
    if (subToDelete != null) {
        DeleteFeedDialog(
            subscription = subToDelete,
            onDismiss = { deletingSubscription = null },
            onConfirm = {
                deletingSubscription = null
                onDeleteFeed(subToDelete)
            }
        )
    }

    val catToRename = renamingCategory
    if (catToRename != null) {
        RenameCategoryDialog(
            category = catToRename,
            onDismiss = { renamingCategory = null },
            onConfirm = { newName ->
                renamingCategory = null
                onRenameCategory(catToRename, newName)
            }
        )
    }

    val catToDelete = deletingCategory
    if (catToDelete != null) {
        DeleteCategoryDialog(
            category = catToDelete,
            onDismiss = { deletingCategory = null },
            onConfirm = {
                deletingCategory = null
                onDeleteCategory(catToDelete)
            }
        )
    }
}

@Composable
private fun RenameCategoryDialog(
    category: FeedCategory,
    onDismiss: () -> Unit,
    onConfirm: (newLabel: String) -> Unit
) {
    var nameInput by remember(category) { mutableStateOf(category.label) }
    val trimmed = nameInput.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_rename_category_title), fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text(stringResource(R.string.dialog_new_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(trimmed) },
                enabled = trimmed.isNotBlank() && trimmed != category.label
            ) {
                Text(stringResource(R.string.common_save))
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
private fun DeleteFeedDialog(
    subscription: FeedSubscription,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_delete_feed_title), fontWeight = FontWeight.Bold) },
        text = {
            Text(
                text = stringResource(R.string.dialog_delete_feed_body, subscription.title),
                fontSize = 14.sp
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(stringResource(R.string.common_delete))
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
private fun DeleteCategoryDialog(
    category: FeedCategory,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_delete_category_title), fontWeight = FontWeight.Bold) },
        text = {
            Text(
                text = stringResource(R.string.dialog_delete_category_body, category.label),
                fontSize = 14.sp
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(stringResource(R.string.common_delete))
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
private fun CreateCategoryDialog(
    subscriptions: List<FeedSubscription>,
    onDismiss: () -> Unit,
    onConfirm: (label: String, initialFeedIds: Set<String>) -> Unit
) {
    var categoryName by remember { mutableStateOf("") }
    var selectedFeedIds by remember { mutableStateOf(emptySet<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_create_category_title), fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = categoryName,
                    onValueChange = { categoryName = it },
                    label = { Text(stringResource(R.string.dialog_category_name_label)) },
                    placeholder = { Text(stringResource(R.string.dialog_category_name_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (subscriptions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.dialog_assign_feeds_optional),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        subscriptions.forEach { sub ->
                            val checked = selectedFeedIds.contains(sub.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedFeedIds = if (checked) {
                                            selectedFeedIds - sub.id
                                        } else {
                                            selectedFeedIds + sub.id
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedFeedIds = if (isChecked) {
                                            selectedFeedIds + sub.id
                                        } else {
                                            selectedFeedIds - sub.id
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = sub.title,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(categoryName.trim(), selectedFeedIds) },
                enabled = categoryName.isNotBlank()
            ) {
                Text(stringResource(R.string.common_create))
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
private fun AssignCategoryDialog(
    subscription: FeedSubscription,
    allCategories: List<FeedCategory>,
    onDismiss: () -> Unit,
    onConfirm: (selectedCategoryLabel: String?) -> Unit
) {
    val availableLabels = remember(allCategories, subscription) {
        val list = mutableStateListOf<String>()
        val seen = mutableSetOf<String>()
        allCategories.forEach { cat ->
            if (seen.add(cat.label.lowercase())) {
                list.add(cat.label)
            }
        }
        subscription.categories.forEach { cat ->
            if (seen.add(cat.label.lowercase())) {
                list.add(cat.label)
            }
        }
        list
    }

    var selectedLabel by remember(subscription) {
        mutableStateOf<String?>(subscription.categories.firstOrNull()?.label)
    }
    var newCategoryInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(stringResource(R.string.dialog_feed_category_title), fontWeight = FontWeight.Bold)
                Text(
                    text = subscription.title,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column {
                // Inline quick-create new category row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newCategoryInput,
                        onValueChange = { newCategoryInput = it },
                        placeholder = { Text(stringResource(R.string.dialog_new_category_placeholder)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            val clean = newCategoryInput.trim()
                            if (clean.isNotBlank()) {
                                if (availableLabels.none { it.equals(clean, ignoreCase = true) }) {
                                    availableLabels.add(clean)
                                }
                                selectedLabel = clean
                                newCategoryInput = ""
                            }
                        },
                        enabled = newCategoryInput.isNotBlank()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.dialog_add_category_cd),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Option: No category
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedLabel = null }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedLabel == null,
                            onClick = { selectedLabel = null }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.menu_no_category),
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    availableLabels.forEach { label ->
                        val isSelected = selectedLabel.equals(label, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedLabel = label }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedLabel = label }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                fontSize = 15.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pending = newCategoryInput.trim()
                    val finalSelection = if (pending.isNotBlank()) pending else selectedLabel
                    onConfirm(finalSelection)
                }
            ) {
                Text(stringResource(R.string.common_save))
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
private fun UnreadPill(count: Int) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
private fun WebDavConfigDialog(
    initialConfig: WebDavConfig,
    onDismiss: () -> Unit,
    onSave: (serverUrl: String, username: String, password: String, enabled: Boolean) -> Unit
) {
    var serverUrl by remember(initialConfig) {
        mutableStateOf(initialConfig.serverUrl.ifBlank { "http://" })
    }
    var username by remember(initialConfig) { mutableStateOf(initialConfig.username) }
    var password by remember(initialConfig) { mutableStateOf(initialConfig.password) }
    var enabled by remember(initialConfig) {
        mutableStateOf(if (initialConfig.serverUrl.isBlank()) true else initialConfig.enabled)
    }
    var showPass by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_webdav_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.dialog_webdav_desc),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.dialog_webdav_auto_sync),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text(stringResource(R.string.dialog_webdav_url_label)) },
                    placeholder = { Text(stringResource(R.string.dialog_webdav_url_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(stringResource(R.string.dialog_webdav_username_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.dialog_webdav_password_label)) },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(
                                imageVector = if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = stringResource(R.string.common_show_password)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(serverUrl.trim(), username.trim(), password, enabled) },
                enabled = !enabled || serverUrl.trim().length > 7
            ) {
                Text(if (enabled) stringResource(R.string.dialog_webdav_save_and_sync) else stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}


private enum class SettingsTab(val labelRes: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    APPEARANCE(R.string.settings_tab_appearance, Icons.Filled.Palette),
    SYNC(R.string.settings_tab_sync, Icons.Filled.Sync),
    RSS(R.string.settings_tab_rss, Icons.Filled.RssFeed),
    PODCASTS(R.string.settings_tab_podcasts, Icons.Filled.Headphones),
    GAMES(R.string.settings_tab_games, Icons.Filled.SportsEsports),
    APP(R.string.settings_tab_app, Icons.Filled.Tune)
}

/** The row of pills that splits Settings into separate pages. */
@Composable
private fun SettingsTabBar(tabs: List<SettingsTab>, selected: SettingsTab, onSelect: (SettingsTab) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { tab ->
            val isSelected = tab == selected
            val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val container = interactiveFill(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, source)
            val content = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(container)
                    .border(1.dp, if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .hoverable(source)
                    .pointerHoverIcon(androidx.compose.ui.input.pointer.PointerIcon.Hand)
                    .selectable(selected = isSelected, role = androidx.compose.ui.semantics.Role.Tab, interactionSource = source, indication = null, onClick = { onSelect(tab) })
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(imageVector = tab.icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(tab.labelRes),
                    color = content,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 14.dp)
    )
}

@Composable
private fun SettingsSubLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp)
    )
}

/** Single-choice chips laid out in rows of two. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> SettingsChoiceRow(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        options.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { option ->
                    val isSelected = option == selected
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelect(option) },
                        label = {
                            Text(
                                text = label(option),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}
