package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.feedlauncher.app.R
import com.feedlauncher.app.util.WallpaperHit
import com.feedlauncher.app.util.searchWallpapers
import kotlinx.coroutines.launch

private data class Topic(val labelRes: Int, val query: String)

private val Topics = listOf(
    Topic(R.string.wp_topic_nature, "nature"), Topic(R.string.wp_topic_space, "space"), Topic(R.string.wp_topic_city, "city"),
    Topic(R.string.wp_topic_abstract, "abstract"), Topic(R.string.wp_topic_minimal, "minimalism"), Topic(R.string.wp_topic_dark, "dark"),
    Topic(R.string.wp_topic_animals, "animals"), Topic(R.string.wp_topic_cars, "cars"), Topic(R.string.wp_topic_mountains, "mountains")
)

/**
 * A wallpaper catalogue to search in: a search box, sorting and topic chips, an endless grid of previews. Choosing a picture
 * calls [onChoose] (which downloads and applies it) and closes the window when that worked.
 */
@Composable
internal fun WallpaperBrowserDialog(portrait: Boolean, onDismiss: () -> Unit, onChoose: suspend (WallpaperHit) -> Boolean) {
    var input by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var sorting by remember { mutableStateOf("toplist") }
    val hits = remember { mutableStateListOf<WallpaperHit>() }
    var page by remember { mutableIntStateOf(0) }
    var lastPage by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf<String?>(null) }
    var chooseFailed by remember { mutableStateOf(false) }
    var generation by remember { mutableIntStateOf(0) }
    var seed by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    fun loadNext() {
        if (loading || (page >= lastPage && page > 0)) return
        loading = true
        val gen = generation
        scope.launch {
            val result = searchWallpapers(query, sorting, portrait, page + 1, seed)
            if (gen != generation) return@launch          // a newer search replaced this one
            if (result == null) failed = true else {
                failed = false
                page += 1
                lastPage = result.lastPage
                hits.addAll(result.hits.filter { h -> hits.none { it.id == h.id } })
            }
            loading = false
        }
    }

    // a new search / sorting starts from the first page
    LaunchedEffect(query, sorting) {
        generation++
        hits.clear(); page = 0; lastPage = 1; failed = false; loading = false
        seed = (1..6).map { "abcdefghijklmnopqrstuvwxyz0123456789".random() }.joinToString("")
        loadNext()
    }
    // endless scrolling: more pictures when the end of the list comes near
    LaunchedEffect(gridState) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }.collect { last ->
            if (last >= 0 && last >= hits.size - 8) loadNext()
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.92f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.wp_browse_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.common_cancel)) }
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.wp_search_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { query = input.trim() }),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
                    items(listOf("toplist" to R.string.wp_sort_popular, "date_added" to R.string.wp_sort_latest, "random" to R.string.wp_sort_random)) { (key, label) ->
                        FilterChip(selected = sorting == key, onClick = { sorting = key }, label = { Text(stringResource(label), fontSize = 12.sp) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
                    items(Topics) { topic ->
                        val text = stringResource(topic.labelRes)
                        FilterChip(
                            selected = query == topic.query,
                            onClick = { if (query == topic.query) { query = ""; input = "" } else { query = topic.query; input = text } },
                            label = { Text(text, fontSize = 12.sp) }
                        )
                    }
                }
                if (chooseFailed) Text(stringResource(R.string.wp_apply_failed), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(if (portrait) 110.dp else 170.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(hits, key = { it.id }) { hit ->
                            Box(
                                modifier = Modifier
                                    .aspectRatio(if (portrait) 9f / 16f else 16f / 10f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background0()
                                    .clickable(enabled = choosing == null) {
                                        choosing = hit.id; chooseFailed = false
                                        scope.launch {
                                            val ok = onChoose(hit)
                                            choosing = null
                                            if (ok) onDismiss() else chooseFailed = true
                                        }
                                    }
                            ) {
                                AsyncImage(
                                    model = hit.thumb,
                                    contentDescription = hit.resolution,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (choosing == hit.id) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                                    }
                                }
                            }
                        }
                    }
                    when {
                        hits.isEmpty() && loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                        hits.isEmpty() && failed -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.wp_load_failed), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.size(8.dp))
                            OutlinedButton(onClick = { loadNext() }) { Text(stringResource(R.string.wp_retry)) }
                        }
                        hits.isEmpty() && !loading && page > 0 -> Text(stringResource(R.string.wp_no_results), Modifier.align(Alignment.Center), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(stringResource(R.string.wp_credit), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun Modifier.background0(): Modifier = this.then(Modifier.background(androidx.compose.ui.graphics.Color(0x22808080)))
