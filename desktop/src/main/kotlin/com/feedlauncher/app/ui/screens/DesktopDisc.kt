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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Eject
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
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
import com.feedlauncher.desktop.disc.TocTrack
import kotlin.math.min

internal const val DiscTabSupported = true

private const val SPEED_LOADING = 620f   // degrees per second while the disc is being read: fast
private const val SPEED_PLAYING = 32f    // slow while music plays

@Composable
internal fun DiscTabScreen(containerColor: Color) {
    val active = LocalPageActive.current
    DisposableEffect(active) {
        DiscController.setVisible(active)
        onDispose { DiscController.setVisible(false) }
    }
    val phase = DiscController.phase
    val meta = DiscController.meta
    val tocNow = DiscController.toc
    val spinning = phase == DiscPhase.LOADING
    val speed = when {
        spinning -> SPEED_LOADING
        DiscController.playing -> SPEED_PLAYING
        else -> 0f
    }
    val face = meta?.printUrl ?: meta?.coverUrl

    Column(modifier = Modifier.fillMaxSize().background(containerColor)) {
        DiscHeader()
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wide = maxWidth > 760.dp
            val discSize = min(if (wide) maxWidth.value * 0.42f else maxWidth.value - 48f, if (wide) maxHeight.value - 24f else 300f).coerceAtLeast(160f).dp
            val disc: @Composable () -> Unit = {
                SpinningDisc(
                    face = face,
                    speed = speed,
                    ghost = phase != DiscPhase.LOADING && phase != DiscPhase.READY,
                    background = containerColor,
                    modifier = Modifier.size(discSize)
                )
            }
            if (wide) {
                Row(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Box(modifier = Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) { disc() }
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) { DiscInfoPanel(tocNow != null && phase == DiscPhase.READY) }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(8.dp))
                    disc()
                    Spacer(Modifier.height(12.dp))
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) { DiscInfoPanel(tocNow != null && phase == DiscPhase.READY) }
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
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.tab_disc), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            if (selected != null) {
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
        if (selected != null) {
            val tray = DiscController.phase == DiscPhase.TRAY_OPEN
            IconButton(onClick = { DiscController.eject() }) {
                Icon(
                    Icons.Filled.Eject,
                    contentDescription = stringResource(if (tray) R.string.disc_close_tray else R.string.disc_eject),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = { DiscController.refresh() }) {
            Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.disc_refresh_cd), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The disc: [face] is the print of the disc or the album cover; spins at [speed] degrees per second (eased when it changes). */
@Composable
private fun SpinningDisc(face: String?, speed: Float, ghost: Boolean, background: Color, modifier: Modifier = Modifier) {
    val easedSpeed by animateFloatAsState(speed, animationSpec = tween(1600, easing = FastOutSlowInEasing), label = "discSpeed")
    val speedNow by rememberUpdatedState(easedSpeed)
    val angle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { t ->
                if (last != 0L) angle.floatValue = (angle.floatValue + speedNow * (t - last) / 1_000_000_000f) % 360f
                last = t
            }
        }
    }
    val alpha by animateFloatAsState(if (ghost) 0.35f else 1f, animationSpec = tween(500), label = "discAlpha")
    Box(modifier = modifier.aspectRatio(1f).alpha(alpha), contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = angle.floatValue }.clip(CircleShape)) {
            if (face != null) {
                AsyncImage(model = discImageModel(face), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = center
                    val r = size.minDimension / 2
                    drawCircle(Brush.sweepGradient(
                        listOf(
                            Color(0xFFE7E9EE), Color(0xFFBFE6F2), Color(0xFFF3C8E4), Color(0xFFE7E9EE),
                            Color(0xFFF6EBB5), Color(0xFFC6F0D3), Color(0xFFE7E9EE), Color(0xFFBFE6F2), Color(0xFFE7E9EE)
                        ), c
                    ), radius = r, center = c)
                    // tracks of a record, only seen through the rotation of the shine
                    var rr = r * 0.34f
                    while (rr < r * 0.98f) {
                        drawCircle(Color.Black.copy(alpha = 0.05f), radius = rr, center = c, style = Stroke(1.2f))
                        rr += r * 0.045f
                    }
                }
            }
        }
        // fixed light on top: a shine that does not turn with the disc, so the rotation looks real
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = center
            val r = size.minDimension / 2
            drawCircle(
                Brush.sweepGradient(
                    listOf(
                        Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0f),
                        Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0f)
                    ), c
                ),
                radius = r, center = c
            )
            drawCircle(Color.Black.copy(alpha = 0.22f), radius = r - 1f, center = c, style = Stroke(2f))
            drawCircle(Color.White.copy(alpha = 0.55f), radius = r * 0.24f, center = c)          // hub
            drawCircle(Color.Black.copy(alpha = 0.18f), radius = r * 0.24f, center = c, style = Stroke(1.5f))
            drawCircle(background, radius = r * 0.085f, center = c)                               // hole
            drawCircle(Color.Black.copy(alpha = 0.25f), radius = r * 0.085f, center = c, style = Stroke(1.5f))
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
