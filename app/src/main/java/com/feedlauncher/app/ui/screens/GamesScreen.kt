package com.feedlauncher.app.ui.screens

import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.feedlauncher.app.data.RomConsoles
import com.feedlauncher.app.data.RomEntry
import com.feedlauncher.app.data.RomArt
import com.feedlauncher.app.data.resolveRomCovers
import androidx.compose.ui.draw.blur
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.feedlauncher.app.ui.gamepad.GamepadSelection
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import com.feedlauncher.app.ui.theme.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.feedlauncher.app.R
import com.feedlauncher.app.data.GameEntry
import com.feedlauncher.app.data.GameArt
import com.feedlauncher.app.data.RecompEntry
import com.feedlauncher.app.data.RecompStore
import com.feedlauncher.app.data.launchRecomp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Memory
import com.feedlauncher.app.data.GamesEmptyHintRes
import com.feedlauncher.app.data.GamesAreSteam

/** Session-wide cache of ROM art (path -> art), so switching consoles does not reload covers. */
internal object RomCoverMemory {
    val map = java.util.concurrent.ConcurrentHashMap<String, RomArt>()
    fun forPaths(paths: List<String>): Map<String, RomArt> = paths.mapNotNull { p -> map[p]?.let { p to it } }.toMap()
    @Volatile var handledVersion = 0
    private val tried: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    fun putAll(items: Map<String, RomArt>, asked: List<RomEntry>) { map.putAll(items); asked.forEach { tried.add(it.path) } }
    fun allTried(roms: List<RomEntry>): Boolean = roms.all { tried.contains(it.path) }
    fun clear(paths: List<String>) { paths.forEach { map.remove(it); tried.remove(it) } }
}

private const val RECOMPS = "recomps"

/** Games tab: square icons with the game name underneath. */
@Composable
fun GamesScreen(
    games: List<GameEntry>,
    isLoading: Boolean,
    onLaunchGame: (GameEntry) -> Unit,
    roms: List<RomEntry> = emptyList(),
    onLaunchRom: (RomEntry) -> Unit = {},
    onRefresh: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.background
) {
    // Filter: the installed / Steam games or one console's ROMs. "" = games, null = nothing chosen yet.
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val consoles = remember(roms) {
        val present = roms.map { it.consoleId }.toSet()
        RomConsoles.all.filter { it.id in present }
    }
    val filter = chosen?.takeIf { it.isEmpty() || it == RECOMPS || consoles.any { c -> c.id == it } }
        ?: if (games.isEmpty() && consoles.isNotEmpty()) consoles.first().id else ""
    val context = LocalContext.current
    // Recomps: ports / recompilations the user added by hand
    var recompVersion by remember { mutableStateOf(0) }
    val recomps = remember(recompVersion) { RecompStore.all(context) }
    var recompDialog by remember { mutableStateOf<RecompEntry?>(null) }
    var addingRecomp by remember { mutableStateOf(false) }
    // Cover art: matched against the console's official game list, so it appears a moment after the tiles
    var coversVersion by remember { mutableStateOf(0) }
    // Covers are kept in memory for the whole session: switching consoles shows them at once, and the other consoles are
    // resolved in the background after the visible one.
    val romPaths = remember(roms) { roms.map { it.path } }
    val covers by produceState(
        initialValue = if (filter.isEmpty() || filter == RECOMPS) emptyMap() else RomCoverMemory.forPaths(roms.filter { it.consoleId == filter }.map { it.path }),
        romPaths, filter, coversVersion
    ) {
        if (coversVersion != RomCoverMemory.handledVersion) {
            RomCoverMemory.handledVersion = coversVersion
            RomCoverMemory.clear(roms.map { it.path })
        }
        if (filter.isEmpty() || filter == RECOMPS) { value = emptyMap(); return@produceState }
        val visible = roms.filter { it.consoleId == filter }
        value = RomCoverMemory.forPaths(visible.map { it.path })
        if (!RomCoverMemory.allTried(visible)) {
            RomCoverMemory.putAll(resolveRomCovers(context, visible), visible)
            value = RomCoverMemory.forPaths(visible.map { it.path })
        }
        for (other in roms.map { it.consoleId }.distinct().filter { it != filter }) {
            val group = roms.filter { it.consoleId == other }
            if (RomCoverMemory.allTried(group)) continue
            RomCoverMemory.putAll(resolveRomCovers(context, group), group)
        }
    }
    val baseGames: List<GameEntry> = if (filter == RECOMPS) recomps.map {
        GameEntry(id = "recomp_" + it.id, name = it.name, iconSource = it.cover.takeIf { c -> c.isNotBlank() }, badge = "RE", launchTarget = it.id)
    } else if (filter.isEmpty()) games else remember(roms, filter, covers) {
        roms.filter { it.consoleId == filter }.map { rom ->
            GameEntry(
                id = rom.path,
                name = rom.displayName,
                iconSource = covers[rom.path]?.cover,
                logoSource = covers[rom.path]?.logo,
                badge = RomConsoles.byId[rom.consoleId]?.short,
                launchTarget = rom.path
            )
        }
    }
    // Which game an entry is, for the per-game cover / logo the user chose
    val artKeyOf: (GameEntry) -> String = { entry ->
        when {
            filter == RECOMPS -> "recomp_" + entry.launchTarget
            filter.isEmpty() -> (if (GamesAreSteam) "steam_" else "app_") + entry.launchTarget
            else -> roms.firstOrNull { it.path == entry.launchTarget }?.fileName ?: entry.launchTarget
        }
    }
    var artVersion by remember { mutableStateOf(0) }
    var artEntry by remember { mutableStateOf<GameEntry?>(null) }
    val shownGames: List<GameEntry> = remember(baseGames, artVersion, filter) {
        baseGames.map { g ->
            val key = artKeyOf(g)
            val cover = GameArt.cover(context, key)
            val logo = GameArt.logo(context, key)
            if (cover == null && logo == null) g else g.copy(
                icon = if (cover != null) null else g.icon,
                iconSource = cover ?: g.iconSource,
                logoSource = logo ?: g.logoSource
            )
        }
    }
    val launch: (GameEntry) -> Unit = { entry ->
        if (filter == RECOMPS) {
            recomps.firstOrNull { it.id == entry.launchTarget }?.let { launchRecomp(context, it.target) }
        } else if (filter.isEmpty()) onLaunchGame(entry)
        else roms.firstOrNull { it.path == entry.launchTarget }?.let(onLaunchRom)
    }
    val editLogo: ((GameEntry) -> Unit)? = if (filter == RECOMPS) { entry ->
        recompDialog = recomps.firstOrNull { it.id == entry.launchTarget }
    } else { entry -> artEntry = entry }
    if (addingRecomp || recompDialog != null) {
        RecompDialog(
            existing = recompDialog,
            onDismiss = { addingRecomp = false; recompDialog = null },
            onChanged = { recompVersion++ },
            onArt = recompDialog?.let { r -> { artEntry = baseGames.firstOrNull { it.launchTarget == r.id } } }
        )
    }
    artEntry?.let { entry ->
        GameArtDialog(
            artKey = artKeyOf(entry),
            title = entry.name,
            rom = if (filter.isEmpty() || filter == RECOMPS) null else roms.firstOrNull { it.path == entry.launchTarget },
            steamAppId = if (filter.isEmpty() && GamesAreSteam) entry.launchTarget else null,
            onDismiss = { artEntry = null },
            onChanged = { artVersion++ }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.games_title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    text = stringResource(R.string.games_count, shownGames.size),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isLoading) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.size(width = 10.dp, height = 0.dp))
            }
            if (filter == RECOMPS) {
                IconButton(onClick = { addingRecomp = true }) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.games_add_recomp_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.games_refresh_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        run {
            val rowState = androidx.compose.foundation.lazy.rememberLazyListState()
            val rowScope = rememberCoroutineScope()
            androidx.compose.runtime.DisposableEffect(rowState) {
                val hook: (Boolean) -> Unit = { right ->
                    rowScope.launch { rowState.animateScrollBy(if (right) 400f else -400f) }
                }
                com.feedlauncher.app.ui.gamepad.GamepadSelection.sideScroll = hook
                onDispose { if (com.feedlauncher.app.ui.gamepad.GamepadSelection.sideScroll === hook) com.feedlauncher.app.ui.gamepad.GamepadSelection.sideScroll = null }
            }
            LazyRow(
                state = rowState,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    val steamLogo = if (GamesAreSteam) rememberBundledLogo("steam.png") else null
                    PlatformChip(
                        selected = filter.isEmpty(),
                        onClick = { chosen = "" },
                        padKey = "steam",
                        label = stringResource(if (GamesAreSteam) R.string.games_steam else R.string.games_title),
                        logo = steamLogo,
                        fallbackIcon = if (GamesAreSteam) ({ SteamLogo(Modifier.size(28.dp)) }) else null
                    )
                }
                item(key = RECOMPS) {
                    PlatformChip(
                        selected = filter == RECOMPS,
                        onClick = { chosen = RECOMPS },
                        label = stringResource(R.string.games_recomps),
                        logo = null,
                        fallbackIcon = { Icon(Icons.Filled.Memory, contentDescription = null, modifier = Modifier.size(24.dp)) },
                        padKey = RECOMPS
                    )
                }
                items(consoles.size, key = { consoles[it].id }) { i ->
                    val c = consoles[i]
                    val logo = rememberBundledLogo(c.id + ".png")
                    PlatformChip(
                        selected = filter == c.id,
                        onClick = { chosen = c.id },
                        padKey = c.id,
                        label = c.label,
                        logo = logo,
                        fallbackIcon = { ConsoleLogo(c, Modifier.size(32.dp)) }
                    )
                }
            }
        }

        if (shownGames.isEmpty() && !isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.SportsEsports,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.games_empty_title),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(if (filter == RECOMPS) R.string.games_recomps_empty else GamesEmptyHintRes),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            // Fixed grid: 2 columns in portrait, 4 in landscape
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val columns = if (maxWidth > maxHeight) 4 else 2
                ScrollableGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(shownGames.size, key = { shownGames[it].id }) { index ->
                        GameTile(
                            game = shownGames[index],
                            onClick = { launch(shownGames[index]) },
                            onLongClick = editLogo?.let { edit -> { edit(shownGames[index]) } }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun GameTile(game: GameEntry, onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    // Covers stay plain; hovering (mouse), pressing or selecting a tile with the pad blurs the cover and shows the logo
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val padSelected = GamepadSelection.itemsMode && GamepadSelection.enabled &&
        GamepadSelection.selected?.id == "game_" + game.id
    var logoFailed by remember(game.logoSource) { mutableStateOf(false) }
    val reveal by animateFloatAsState(
        targetValue = if (hovered || pressed || padSelected) 1f else 0f,
        animationSpec = tween(220),
        label = "logoReveal"
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .gamepadItem(key = "game_" + game.id, a = GamepadAction(R.string.pad_launch, onClick))
            .combinedClickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick, onLongClick = onLongClick)
            .padding(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (game.badge != null) {
                Text(
                    text = game.badge,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
            when {
                game.icon != null -> Image(
                    bitmap = game.icon,
                    contentDescription = game.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                game.iconSource != null -> Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = game.iconSource,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            // the blur layer is only created while the effect is visible (a blur layer per tile is costly)
                            .then(
                                if (reveal > 0.01f) Modifier.blur((14f * reveal).dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)
                                else Modifier
                            )
                    )
                    if (reveal > 0.01f) {
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f * reveal)))
                    }
                    if (game.logoSource != null && !logoFailed) {
                        AsyncImage(
                            model = game.logoSource,
                            contentDescription = game.name,
                            contentScale = ContentScale.Fit,
                            alpha = reveal,
                            onError = { logoFailed = true },
                            modifier = Modifier.fillMaxSize().padding(14.dp)
                        )
                    } else {
                        // No logo available: show the title over the blurred cover instead
                        Text(
                            text = game.name,
                            color = Color.White.copy(alpha = reveal),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.Center).padding(14.dp)
                        )
                    }
                }
                else -> Icon(
                    imageVector = Icons.Filled.SportsEsports,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = game.name,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
