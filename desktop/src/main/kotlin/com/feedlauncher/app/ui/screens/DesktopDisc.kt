package com.feedlauncher.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Eject
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.delay
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.feedlauncher.app.R
import com.feedlauncher.desktop.disc.DiscController
import com.feedlauncher.desktop.disc.DiscPhase
import com.feedlauncher.desktop.disc.RipController
import com.feedlauncher.desktop.disc.ShelfController
import com.feedlauncher.desktop.disc.TocTrack
import kotlin.math.min

internal const val DiscTabSupported = true

internal const val SPEED_LOADING = 620f   // degrees per second while the disc is being read: fast
internal const val SPEED_PLAYING = 32f    // slow while music plays

@Composable
internal fun DiscTabScreen(containerColor: Color) {
    val active = LocalPageActive.current
    DisposableEffect(active) {
        DiscController.setVisible(active)
        onDispose { DiscController.setVisible(false) }
    }
    if (ShelfController.showShelf) { ShelfScreen(containerColor); return }
    // an album picked on the shelf sits in the player as a virtual disc until it is ejected
    val virtual = ShelfController.current
    if (virtual != null) {
        Column(modifier = Modifier.fillMaxSize().background(containerColor)) {
            DiscHeader()
            ShelfNowPlaying(virtual, containerColor)
        }
        return
    }
    val phase = DiscController.phase
    val meta = DiscController.meta
    val tocNow = DiscController.toc
    val isPsx = phase == DiscPhase.PSX_GAME
    val psxGame = DiscController.psx
    val face = if (isPsx) psxGame?.discUrl else meta?.printUrl ?: meta?.coverUrl

    // Before a disc is in, and while it is read, only the bare disc is shown (spinning fast while it is read). Once the disc is
    // recognised and its picture is in, it settles into the right player: the CD player or the PlayStation.
    val hasDisc = phase == DiscPhase.LOADING || phase == DiscPhase.READY || phase == DiscPhase.DATA_DISC || phase == DiscPhase.PSX_GAME
    val discKey = when (phase) {
        DiscPhase.READY -> "cd:" + (DiscController.toc?.leadOutFrame ?: 0)
        DiscPhase.PSX_GAME -> "psx:" + (psxGame?.serial ?: "")
        DiscPhase.DATA_DISC -> "data"
        else -> null
    }
    val lookupDone = when (phase) {
        DiscPhase.READY -> !DiscController.metaLoading
        DiscPhase.PSX_GAME -> !DiscController.psxLooking
        else -> true
    }
    val facePainter = face?.let {
        coil3.compose.rememberAsyncImagePainter(
            model = coil3.request.ImageRequest.Builder(coil3.compose.LocalPlatformContext.current).data(discImageModel(it)).size(1024).build()
        )
    }
    val faceLoading = if (facePainter != null) {
        val st by facePainter.state.collectAsState()
        st is coil3.compose.AsyncImagePainter.State.Loading || st is coil3.compose.AsyncImagePainter.State.Empty
    } else false
    val ready = lookupDone && !faceLoading
    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(discKey, ready) {
        if (discKey == null) { placed = false; return@LaunchedEffect }
        // wait for the name and the picture, but not for ever
        if (ready) delay(300) else delay(8000)
        placed = true
    }
    val speed = when {
        hasDisc && !placed -> SPEED_LOADING
        DiscController.playing || DiscController.psxRunning -> SPEED_PLAYING
        else -> 0f
    }
    val psxPrint = if (isPsx && psxGame != null) DiscPrint(
        ps2 = psxGame.ps2,
        title = psxGame.title?.let { shortGameTitle(it) } ?: psxGame.serial,
        serial = psxGame.serial, region = psxGame.region,
        accent = psxGame.accent?.let { Color(it) } ?: Color(0xFF8A8A96)
    ) else null
    val info: @Composable () -> Unit = {
        if (isPsx) PsxInfoPanel() else DiscInfoPanel(tocNow != null && phase == DiscPhase.READY)
    }

    Column(modifier = Modifier.fillMaxSize().background(containerColor)) {
        DiscHeader()
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wide = maxWidth > 760.dp
            val discSize = min(if (wide) maxWidth.value * 0.42f else maxWidth.value - 48f, if (wide) maxHeight.value - 24f else 300f).coerceAtLeast(160f).dp
            val disc: @Composable () -> Unit = {
                DiscPlayerScene(
                    face = face,
                    discInside = placed,
                    standalone = !placed,
                    waiting = phase == DiscPhase.NO_DISC || phase == DiscPhase.TRAY_OPEN,
                    waitingLabel = stringResource(R.string.disc_insert_label),
                    console = isPsx && psxGame?.ps2 != true,
                    ps2 = isPsx && psxGame?.ps2 == true,
                    print = psxPrint,
                    // the PlayStation's lid stays open, so the printed disc can be seen turning
                    trayOpen = placed && isPsx && !DiscController.psxLidShut,
                    ghost = phase == DiscPhase.NO_DRIVE || phase == DiscPhase.ERROR,
                    speed = speed,
                    readout = {
                        val cur = DiscController.currentTrack
                        when (DiscController.phase) {
                            DiscPhase.READY -> if (cur != null) "CD %d  %02d:%02d".format(cur.number, DiscController.positionMs / 60000, DiscController.positionMs / 1000 % 60) else "CD"
                            DiscPhase.LOADING -> "READING"
                            DiscPhase.TRAY_OPEN -> "OPEN"
                            DiscPhase.PSX_GAME -> DiscController.psx?.serial ?: "PS1"
                            DiscPhase.DATA_DISC -> "DATA"
                            DiscPhase.ERROR -> "ERROR"
                            DiscPhase.NO_DRIVE -> "- - -"
                            else -> "NO DISC"
                        }
                    },
                    modifier = (if (wide) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(260.dp)).let {
                        // a click on the PlayStation shuts / opens its lid
                        if (isPsx && placed) it.clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { DiscController.psxLidShut = !DiscController.psxLidShut } else it
                    }
                )
            }
            if (wide) {
                Row(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Box(modifier = Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) { disc() }
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) { info() }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(8.dp))
                    disc()
                    Spacer(Modifier.height(12.dp))
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) { info() }
                }
            }
        }
    }
}

@Composable
private fun DiscHeader() {
    var menu by remember { mutableStateOf(false) }
    val drives = DiscController.drives
    val selected = drives.firstOrNull { it.id == DiscController.selectedDrive }
    val virtual = ShelfController.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.tab_disc), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            if (virtual != null) {
                Text(stringResource(R.string.disc_virtual), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else if (selected != null) {
                if (drives.size > 1) {
                    Box {
                        Row(
                            modifier = Modifier.clip(CircleShape).clickable { menu = true }.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(selected.label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = stringResource(R.string.disc_drive), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            drives.forEach { d ->
                                DropdownMenuItem(text = { Text(d.label) }, onClick = { menu = false; DiscController.selectDrive(d.id) })
                            }
                        }
                    }
                } else {
                    Text(selected.label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        ModeToggle()
        Spacer(Modifier.width(4.dp))
        if (virtual != null) {
            IconButton(onClick = { ShelfController.close() }) {
                Icon(Icons.Filled.Eject, contentDescription = stringResource(R.string.disc_eject), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (selected != null) {
            val tray = DiscController.phase == DiscPhase.TRAY_OPEN
            IconButton(onClick = { DiscController.eject() }) {
                Icon(
                    Icons.Filled.Eject,
                    contentDescription = stringResource(if (tray) R.string.disc_close_tray else R.string.disc_eject),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        var copied by remember { mutableStateOf(false) }
        LaunchedEffect(copied) { if (copied) { kotlinx.coroutines.delay(2500); copied = false } }
        if (copied) Text(stringResource(R.string.disc_copied), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
        IconButton(onClick = {
            try {
                java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(com.feedlauncher.desktop.disc.DiscLog.diagnostics()), null)
                copied = true
            } catch (_: Throwable) {}
        }) {
            Icon(Icons.Filled.BugReport, contentDescription = stringResource(R.string.disc_copy_log), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { DiscController.refresh() }) {
            Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.disc_refresh_cd), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "Final Fantasy VII (USA) (Disc 1)" -> "Final Fantasy VII (Disc 1)": the region tags are not on the disc. */
private fun shortGameTitle(name: String): String = name.replace(Regex("\\s*\\((?!Disc )[^)]*\\)"), "").trim().ifEmpty { name }

/** A PlayStation 1 game disc: its name, region and serial, and the way to play it in DuckStation. */
@Composable
private fun PsxInfoPanel() {
    val game = DiscController.psx ?: return
    val ps2 = game.ps2
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text(stringResource(if (ps2) R.string.disc_ps2_badge else R.string.disc_psx_badge), fontSize = 11.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        Text(
            game.title ?: stringResource(if (DiscController.psxLooking) R.string.disc_psx_lookup else if (ps2) R.string.disc_ps2_unknown else R.string.disc_psx_unknown),
            fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            listOf(game.region, game.serial).filter { it.isNotBlank() }.joinToString(" · "),
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        val running = DiscController.psxRunning
        androidx.compose.material3.Button(
            onClick = { DiscController.playPsx() },
            enabled = !running,
            modifier = Modifier.gamepadItem(key = "psx_play", a = GamepadAction(if (ps2) R.string.disc_ps2_play else R.string.disc_psx_play) { DiscController.playPsx() })
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(if (running) (if (ps2) R.string.disc_ps2_running else R.string.disc_psx_running) else (if (ps2) R.string.disc_ps2_play else R.string.disc_psx_play)), fontSize = 14.sp)
        }
        // the print of the disc: PlayStation 2 has no collection to download it from, so it can be chosen by hand (kept per game)
        run {
            val pickPrint = rememberFilePicker { DiscController.setPsxPrint(java.io.File(it)) }
            val hasCustom = com.feedlauncher.desktop.disc.PsxDb.customPrint(game.serial) != null
            Row(modifier = Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.OutlinedButton(onClick = pickPrint) {
                    Text(stringResource(R.string.disc_print_choose), fontSize = 12.sp)
                }
                if (hasCustom) {
                    androidx.compose.material3.TextButton(onClick = { DiscController.setPsxPrint(null) }) {
                        Text(stringResource(R.string.disc_print_reset), fontSize = 12.sp)
                    }
                }
            }
        }
        if (DiscController.psxError != null) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(if (ps2) R.string.disc_ps2_no_emu else R.string.disc_psx_no_duck), fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            // no emulator found by name: let the user point at its program, then start the game
            val choose = rememberFilePicker {
                com.feedlauncher.app.data.EmulatorPaths.set(if (ps2) "pcsx2" else "duckstation", it)
                DiscController.playPsx()
            }
            androidx.compose.material3.OutlinedButton(onClick = choose, modifier = Modifier.padding(top = 6.dp)) {
                Text(stringResource(R.string.disc_choose_emulator), fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun DiscInfoPanel(hasDisc: Boolean) {
    val phase = DiscController.phase
    if (!hasDisc) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.Album, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(
                    when (phase) {
                        DiscPhase.NO_DRIVE -> R.string.disc_no_drive
                        DiscPhase.TRAY_OPEN -> R.string.disc_tray_open
                        DiscPhase.NO_DISC -> R.string.disc_no_disc
                        DiscPhase.DATA_DISC -> R.string.disc_data
                        DiscPhase.ERROR -> R.string.disc_error
                        else -> R.string.disc_loading
                    }
                ),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
            if (phase == DiscPhase.ERROR || phase == DiscPhase.NO_DISC || phase == DiscPhase.NO_DRIVE) {
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.disc_hint_perm),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 360.dp)
                )
            }
            if (phase == DiscPhase.TRAY_OPEN) {
                TextButton(onClick = { DiscController.eject() }) { Text(stringResource(R.string.disc_close_tray)) }
            }
        }
        return
    }
    val toc = DiscController.toc ?: return
    val meta = DiscController.meta
    val current = DiscController.currentTrack
    Column(modifier = Modifier.fillMaxSize()) {
        var searching by remember { mutableStateOf(false) }
        var manual by remember { mutableStateOf(false) }
        if (searching) DiscSearchDialog(onDismiss = { searching = false }, onManual = { manual = true })
        if (manual) DiscManualDialog(onDismiss = { manual = false })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                meta?.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.disc_unknown_album),
                fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            IconButton(
                onClick = { searching = true },
                modifier = Modifier.gamepadItem(key = "disc_edit", a = GamepadAction(R.string.disc_edit) { searching = true })
            ) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.disc_edit), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            when {
                meta != null -> meta.artist.ifBlank { stringResource(R.string.disc_unknown_artist) }
                DiscController.metaLoading -> stringResource(R.string.disc_looking)
                else -> stringResource(R.string.disc_unknown_artist)
            },
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        if (meta == null && !DiscController.metaLoading) {
            DiscController.lookupNote?.let {
                Text(it, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            TextButton(onClick = { searching = true }) { Text(stringResource(R.string.disc_find_album)) }
        } else if (DiscController.metaSaved) {
            Text(stringResource(R.string.disc_saved_for_disc), fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(12.dp))
        if (current != null) {
            val length = toc.lengthMs(current).coerceAtLeast(1)
            var scrub by remember { mutableStateOf<Float?>(null) }
            Slider(
                value = scrub ?: (DiscController.positionMs.coerceIn(0, length).toFloat() / length),
                onValueChange = { scrub = it },
                onValueChangeFinished = { scrub?.let { DiscController.seekTo((it * length).toLong()) }; scrub = null }
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(formatTime(DiscController.positionMs), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(formatTime(length), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { DiscController.previous() }) { Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.disc_prev)) }
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = { DiscController.togglePlay() },
                modifier = Modifier.size(56.dp).gamepadItem(key = "disc_play", a = GamepadAction(R.string.disc_play) { DiscController.togglePlay() })
            ) {
                Icon(
                    if (DiscController.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(if (DiscController.playing) R.string.disc_pause else R.string.disc_play),
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { DiscController.next() }) { Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.disc_next)) }
        }
        RipSection(hasAlbum = meta != null)
        DiscController.problem?.let { msg ->
            Text(
                stringResource(R.string.disc_problem, msg),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.error, maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            items(toc.audioTracks, key = { it.number }) { track ->
                TrackRow(track, toc.lengthMs(track), selected = track == current)
            }
        }
    }
}

@Composable
private fun TrackRow(track: TocTrack, lengthMs: Long, selected: Boolean) {
    val title = DiscController.meta?.trackTitles?.getOrNull(DiscController.toc?.audioTracks?.indexOf(track) ?: -1)
        ?.takeIf { it.isNotBlank() } ?: stringResource(R.string.disc_track, track.number)
    val bg = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
            .gamepadItem(key = "disc_track_" + track.number, a = GamepadAction(R.string.disc_play) { DiscController.playTrack(track) })
            .clickable { DiscController.playTrack(track) }
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "%02d".format(track.number), fontSize = 13.sp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(30.dp)
        )
        Text(
            title, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
        )
        Text(formatTime(lengthMs), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatTime(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

/** Rip button, progress and result of ripping the disc to FLAC. */
@Composable
private fun RipSection(hasAlbum: Boolean) {
    val phase = RipController.phase
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        when (phase) {
            RipController.Phase.IDLE -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { DiscController.startRip() }) {
                        Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.disc_rip), fontSize = 13.sp)
                    }
                    if (!hasAlbum) {
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.disc_rip_hint), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    }
                }
            }
            RipController.Phase.RIPPING -> {
                val overall = ((RipController.track - 1).coerceAtLeast(0) + RipController.fraction) / RipController.trackCount.coerceAtLeast(1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.disc_rip_progress, RipController.track, RipController.trackCount), fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { RipController.cancel() }) { Text(stringResource(R.string.disc_rip_cancel)) }
                }
                LinearProgressIndicator(progress = { overall.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            }
            RipController.Phase.DONE -> {
                Text(
                    if (RipController.resultUnreadable > 0) stringResource(R.string.disc_rip_done_issues, RipController.resultTracks, RipController.resultUnreadable)
                    else stringResource(R.string.disc_rip_done, RipController.resultTracks),
                    fontSize = 12.sp, color = if (RipController.resultUnreadable > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                Row {
                    TextButton(onClick = { RipController.dismiss(); ShelfController.showShelf = true }) { Text(stringResource(R.string.disc_rip_show)) }
                    TextButton(onClick = { RipController.dismiss() }) { Text(stringResource(R.string.disc_rip_ok)) }
                }
            }
            RipController.Phase.ERROR -> {
                Text(stringResource(R.string.disc_rip_error, RipController.error.orEmpty()), fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { RipController.dismiss() }) { Text(stringResource(R.string.disc_rip_ok)) }
            }
        }
    }
}
