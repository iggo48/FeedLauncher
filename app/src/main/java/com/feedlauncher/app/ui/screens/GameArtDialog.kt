package com.feedlauncher.app.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.feedlauncher.app.R
import com.feedlauncher.app.data.GameArt
import com.feedlauncher.app.data.LogoOption
import com.feedlauncher.app.data.RomEntry
import com.feedlauncher.app.data.RomSettings
import com.feedlauncher.app.data.findCoverOptions
import com.feedlauncher.app.data.findGameLogoOptions
import com.feedlauncher.app.ui.theme.RoundedCornerShape

/**
 * Lets the user choose the cover and the logo of any game: one found in the repositories (libretro thumbnails, Steam,
 * SteamGridDB, TheGamesDB), an image URL / file path, or a file from the device. [onChanged] is called after every change.
 */
@Composable
internal fun GameArtDialog(
    artKey: String,
    title: String,
    rom: RomEntry?,
    steamAppId: String?,
    onDismiss: () -> Unit,
    onChanged: () -> Unit
) {
    val context = LocalContext.current
    var coverTab by remember { mutableStateOf(true) }
    var coverOptions by remember(artKey) { mutableStateOf<List<LogoOption>?>(null) }
    var logoOptions by remember(artKey) { mutableStateOf<List<LogoOption>?>(null) }
    var coverManual by remember(artKey) { mutableStateOf(GameArt.cover(context, artKey).orEmpty()) }
    var logoManual by remember(artKey) { mutableStateOf(GameArt.logo(context, artKey).orEmpty()) }
    val hasKeys = remember {
        RomSettings.steamGridDbKey(context).isNotEmpty() || RomSettings.theGamesDbKey(context).isNotEmpty()
    }
    LaunchedEffect(artKey) { coverOptions = findCoverOptions(context, title, rom, steamAppId) }
    LaunchedEffect(artKey) { logoOptions = findGameLogoOptions(context, title, rom, steamAppId) }

    fun choose(value: String?) {
        if (coverTab) GameArt.setCover(context, artKey, value) else GameArt.setLogo(context, artKey, value)
        onChanged()
        onDismiss()
    }
    val pickFile = rememberImagePicker { path -> choose(path) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.art_title, title), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = coverTab, onClick = { coverTab = true }, label = { Text(stringResource(R.string.art_cover)) })
                    FilterChip(selected = !coverTab, onClick = { coverTab = false }, label = { Text(stringResource(R.string.art_logo)) })
                }
                Spacer(Modifier.height(10.dp))
                val list = if (coverTab) coverOptions else logoOptions
                if (list == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(10.dp))
                        Text(stringResource(R.string.roms_logo_searching), fontSize = 13.sp)
                    }
                } else if (list.isEmpty()) {
                    Text(
                        stringResource(if (hasKeys) R.string.art_none else R.string.art_none_no_key),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(list) { option ->
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(if (coverTab) 0.75f else 1.6f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF3A3A3F))
                                        .clickable { choose(option.url) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = option.url,
                                        contentDescription = option.source,
                                        contentScale = if (coverTab) ContentScale.Crop else ContentScale.Fit,
                                        modifier = Modifier.fillMaxWidth().then(if (coverTab) Modifier else Modifier.padding(6.dp))
                                    )
                                }
                                Text(option.source, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                val manual = if (coverTab) coverManual else logoManual
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = manual,
                        onValueChange = { if (coverTab) coverManual = it else logoManual = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.roms_logo_manual), fontSize = 12.sp) },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { choose(manual) }, enabled = manual.isNotBlank()) {
                        Text(stringResource(R.string.roms_logo_use))
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = pickFile) { Text(stringResource(R.string.roms_logo_file)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.roms_logo_close)) } },
        dismissButton = { TextButton(onClick = { choose(null) }) { Text(stringResource(R.string.roms_logo_reset)) } }
    )
}
