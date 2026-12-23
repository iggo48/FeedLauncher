package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.feedlauncher.app.R
import com.feedlauncher.desktop.disc.DiscController
import com.feedlauncher.desktop.disc.DiscHit
import com.feedlauncher.desktop.disc.DiscLookup
import com.feedlauncher.desktop.disc.DiscMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Coil model of a cover that is either a web address or a file on this computer. */
internal fun discImageModel(value: String): Any = if (value.startsWith("http://") || value.startsWith("https://")) value else java.io.File(value)

/**
 * Searches MusicBrainz, Deezer and iTunes for the album of the disc in the drive. The album picked here is saved under the disc's
 * signature, so it comes back by itself the next time this disc is put in.
 */
@Composable
internal fun DiscSearchDialog(onDismiss: () -> Unit, onManual: () -> Unit) {
    val scope = rememberCoroutineScope()
    val toc = DiscController.toc
    val discTracks = toc?.audioTracks?.size ?: 0
    val current = DiscController.meta
    var query by remember { mutableStateOf(listOfNotNull(current?.artist?.takeIf { it.isNotBlank() }, current?.title?.takeIf { it.isNotBlank() }).joinToString(" ")) }
    var results by remember { mutableStateOf<List<DiscHit>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var applying by remember { mutableStateOf<DiscHit?>(null) }
    var failed by remember { mutableStateOf(false) }

    fun search() {
        if (query.isBlank() || searching) return
        searching = true; failed = false
        scope.launch {
            results = withContext(Dispatchers.IO) { DiscLookup.searchAlbums(query) }
            searching = false
        }
    }

    fun pick(hit: DiscHit) {
        if (applying != null) return
        applying = hit; failed = false
        scope.launch {
            val meta = withContext(Dispatchers.IO) { DiscLookup.resolve(hit, discTracks) }
            applying = null
            if (meta != null) { DiscController.assignMeta(meta); onDismiss() } else failed = true
        }
    }

    AlertDialog(
        onDismissRequest = { if (applying == null) onDismiss() },
        title = { Text(stringResource(R.string.disc_find_title)) },
        text = {
            Column(modifier = Modifier.widthIn(min = 420.dp, max = 560.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(stringResource(R.string.disc_find_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { search() }),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { search() }, enabled = query.isNotBlank() && !searching && applying == null) {
                        Text(stringResource(R.string.disc_find_go))
                    }
                }
                Text(
                    stringResource(R.string.disc_find_remember),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                when {
                    searching || applying != null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(stringResource(if (applying != null) R.string.disc_find_applying else R.string.disc_find_searching), fontSize = 13.sp)
                    }
                    failed -> Text(stringResource(R.string.disc_find_failed), fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                    results != null && results!!.isEmpty() -> Text(stringResource(R.string.disc_find_none), fontSize = 13.sp)
                }
                val list = results.orEmpty()
                if (list.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                        items(list) { hit -> HitRow(hit, discTracks, enabled = applying == null) { pick(hit) } }
                    }
                }
            }
        },
        confirmButton = {
            Row {
                if (toc != null) TextButton(onClick = { onDismiss(); onManual() }, enabled = applying == null) { Text(stringResource(R.string.disc_manual)) }
                if (DiscController.metaSaved) {
                    TextButton(onClick = { DiscController.forgetMeta(); onDismiss() }, enabled = applying == null) {
                        Text(stringResource(R.string.disc_forget), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss, enabled = applying == null) { Text(stringResource(R.string.disc_close)) }
            }
        }
    )
}

@Composable
private fun HitRow(hit: DiscHit, discTracks: Int, enabled: Boolean, onClick: () -> Unit) {
    val fits = hit.trackCount == 0 || discTracks == 0 || hit.trackCount == discTracks
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (hit.coverUrl != null) AsyncImage(model = hit.coverUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().size(52.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(hit.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(hit.artist, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val details = buildList {
                if (hit.year.isNotBlank()) add(hit.year)
                if (hit.trackCount > 0) add(if (fits) stringResource(R.string.disc_hit_tracks, hit.trackCount) else stringResource(R.string.disc_hit_tracks_mismatch, hit.trackCount, discTracks))
                add(hit.source)
            }.joinToString(" · ")
            Text(
                details, fontSize = 11.sp,
                color = if (fits) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Type the album data by hand (title, artist, cover and track names); saved for this disc like a search result. */
@Composable
internal fun DiscManualDialog(onDismiss: () -> Unit) {
    val toc = DiscController.toc ?: run { onDismiss(); return }
    val current = DiscController.meta
    val tracks = toc.audioTracks
    var title by remember { mutableStateOf(current?.title.orEmpty()) }
    var artist by remember { mutableStateOf(current?.artist.orEmpty()) }
    var cover by remember { mutableStateOf(current?.coverUrl.orEmpty()) }
    val names = remember { mutableStateListOf<String>().also { l -> tracks.indices.forEach { l.add(current?.trackTitles?.getOrNull(it).orEmpty()) } } }
    val pickCover = rememberImagePicker { cover = it }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.disc_manual_title)) },
        text = {
            Column(modifier = Modifier.widthIn(min = 420.dp, max = 560.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.disc_field_title)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(artist, { artist = it }, label = { Text(stringResource(R.string.disc_field_artist)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(cover, { cover = it }, label = { Text(stringResource(R.string.disc_field_cover)) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = pickCover) { Text(stringResource(R.string.roms_browse)) }
                }
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(tracks) { i, track ->
                        OutlinedTextField(
                            value = names[i],
                            onValueChange = { names[i] = it },
                            label = { Text(stringResource(R.string.disc_track, track.number)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                DiscController.assignMeta(
                    DiscMeta(
                        title.trim(), artist.trim(), names.map { it.trim() },
                        cover.trim().takeIf { it.isNotEmpty() }, current?.printUrl
                    )
                )
                onDismiss()
            }) { Text(stringResource(R.string.disc_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.disc_close)) } }
    )
}
