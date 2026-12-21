package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.feedlauncher.app.R
import com.feedlauncher.desktop.disc.RipLibrary
import com.feedlauncher.desktop.disc.ShelfAlbum
import com.feedlauncher.desktop.disc.ShelfController
import com.feedlauncher.desktop.disc.ShelfTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import javax.swing.JFileChooser
import javax.swing.SwingUtilities

/** The two views of the Discs tab: the drive with its player, and the shelf of ripped albums. */
@Composable
internal fun ModeToggle() {
    Row(
        modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)).padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        @Composable
        fun segment(label: Int, selected: Boolean, onClick: () -> Unit) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    stringResource(label), fontSize = 12.sp, fontWeight = FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
        segment(R.string.disc_mode_player, !ShelfController.showShelf) { ShelfController.showShelf = false }
        segment(R.string.disc_mode_shelf, ShelfController.showShelf) { ShelfController.showShelf = true }
    }
}

@Composable
private fun rememberLibraryFolderPicker(onPicked: (File) -> Unit): () -> Unit {
    val callback = rememberUpdatedState(onPicked)
    return remember {
        {
            SwingUtilities.invokeLater {
                val chooser = JFileChooser(RipLibrary.root.takeIf { it.isDirectory } ?: File(System.getProperty("user.home"))).apply {
                    fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                }
                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) callback.value(chooser.selectedFile)
            }
        }
    }
}

@Composable
internal fun ShelfScreen(containerColor: Color) {
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { RipLibrary.scan() } }
    val album = ShelfController.current
    Column(modifier = Modifier.fillMaxSize().background(containerColor)) {
        ShelfHeader(album)
        if (album == null) ShelfGrid() else ShelfNowPlaying(album, containerColor)
    }
}

@Composable
private fun ShelfHeader(album: ShelfAlbum?) {
    val pickFolder = rememberLibraryFolderPicker { RipLibrary.setRoot(it) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (album != null) {
            IconButton(onClick = { ShelfController.close() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.shelf_back))
            }
        } else Spacer(Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.shelf_title), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
                stringResource(R.string.shelf_folder, RipLibrary.root.absolutePath),
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        ModeToggle()
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = pickFolder) {
            Icon(Icons.Filled.FolderOpen, contentDescription = stringResource(R.string.shelf_change_folder), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { RipLibrary.scan() }) {
            Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.shelf_refresh), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ShelfGrid() {
    val albums = RipLibrary.albums
    var toDelete by remember { mutableStateOf<ShelfAlbum?>(null) }
    toDelete?.let { a ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            text = { Text(stringResource(R.string.shelf_delete_confirm, a.title)) },
            confirmButton = {
                TextButton(onClick = { RipLibrary.delete(a); toDelete = null }) {
                    Text(stringResource(R.string.shelf_delete_yes), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.disc_close)) } }
        )
    }
    if (albums.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Album, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.shelf_empty), fontSize = 14.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(170.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(albums, key = { it.dir.absolutePath }) { album -> AlbumOnShelf(album, onDelete = { toDelete = album }) }
    }
}

/** One album standing on a board of the shelf. */
@Composable
private fun AlbumOnShelf(album: ShelfAlbum, onDelete: () -> Unit) {
    val open = { ShelfController.open(album) }
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Box(
            modifier = Modifier
                .padding(horizontal = 14.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .shadow(8.dp, RoundedCornerShape(3.dp))
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .gamepadItem(key = "shelf_" + album.dir.name, a = GamepadAction(R.string.disc_play) { open() })
                .clickable(onClick = open)
        ) {
            if (album.cover != null) {
                AsyncImage(model = album.cover, contentDescription = album.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Filled.Album, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.Center).size(48.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.align(Alignment.TopEnd).size(30.dp)) {
                Icon(
                    Icons.Filled.Delete, contentDescription = stringResource(R.string.shelf_delete),
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)).padding(4.dp)
                )
            }
        }
        // the board of the shelf
        Box(
            modifier = Modifier.fillMaxWidth().height(9.dp)
                .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f), MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))))
        )
        Text(
            album.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp)
        )
        Text(
            album.artist, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp)
        )
    }
}

@Composable
private fun ShelfNowPlaying(album: ShelfAlbum, containerColor: Color) {
    // the disc is put into the player a moment after the screen appears, so the loading animation is seen
    var inside by remember(album) { mutableStateOf(false) }
    LaunchedEffect(album) { delay(250); inside = true }
    val speed = when {
        ShelfController.loading -> SPEED_LOADING
        ShelfController.playing -> SPEED_PLAYING
        else -> 0f
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth > 760.dp
        val scene: @Composable () -> Unit = {
            DiscPlayerScene(
                face = album.cover?.absolutePath,
                discInside = inside,
                trayOpen = false,
                ghost = false,
                speed = speed,
                readout = {
                    val t = ShelfController.track
                    if (ShelfController.loading) "LOADING"
                    else if (t != null) "FLAC %d  %02d:%02d".format(t.number, ShelfController.positionMs / 60000, ShelfController.positionMs / 1000 % 60)
                    else "FLAC"
                },
                modifier = if (wide) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(260.dp)
            )
        }
        if (wide) {
            Row(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Box(modifier = Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) { scene() }
                Box(modifier = Modifier.weight(1f).fillMaxSize()) { ShelfInfoPanel(album) }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(8.dp))
                scene()
                Spacer(Modifier.height(12.dp))
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) { ShelfInfoPanel(album) }
            }
        }
    }
}

@Composable
private fun ShelfInfoPanel(album: ShelfAlbum) {
    val current = ShelfController.track
    Column(modifier = Modifier.fillMaxSize()) {
        Text(album.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(album.artist, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (album.unreadable > 0) {
            Text(stringResource(R.string.shelf_unreadable, album.unreadable), fontSize = 10.sp, color = MaterialTheme.colorScheme.error)
        } else {
            Text("FLAC · " + stringResource(R.string.shelf_tracks, album.tracks.size), fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(12.dp))
        if (current != null) {
            val length = ShelfController.lengthMs.coerceAtLeast(1)
            var scrub by remember { mutableStateOf<Float?>(null) }
            Slider(
                value = scrub ?: (ShelfController.positionMs.coerceIn(0, length).toFloat() / length),
                onValueChange = { scrub = it },
                onValueChangeFinished = { scrub?.let { ShelfController.seekTo((it * length).toLong()) }; scrub = null }
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(shelfTime(ShelfController.positionMs), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(shelfTime(length), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { ShelfController.previous() }) { Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.disc_prev)) }
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = { ShelfController.togglePlay() },
                modifier = Modifier.size(56.dp).gamepadItem(key = "shelf_play", a = GamepadAction(R.string.disc_play) { ShelfController.togglePlay() })
            ) {
                Icon(
                    if (ShelfController.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(if (ShelfController.playing) R.string.disc_pause else R.string.disc_play),
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { ShelfController.next() }) { Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.disc_next)) }
        }
        if (ShelfController.loading) Text(stringResource(R.string.shelf_decoding), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ShelfController.problem?.let {
            Text(stringResource(R.string.shelf_cannot_play, it), fontSize = 12.sp, color = MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            items(album.tracks, key = { it.number }) { t -> ShelfTrackRow(t, selected = t == current) { ShelfController.playTrack(album.tracks.indexOf(t)) } }
        }
    }
}

@Composable
private fun ShelfTrackRow(track: ShelfTrack, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .gamepadItem(key = "shelf_track_" + track.number, a = GamepadAction(R.string.disc_play) { onClick() })
            .clickable(onClick = onClick)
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
            track.title, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
        )
        Text(shelfTime(track.durationMs), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun shelfTime(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}
