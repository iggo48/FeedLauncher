package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feedlauncher.app.R
import com.feedlauncher.app.data.RecompEntry
import com.feedlauncher.app.data.RecompStore

/** Add (existing == null) or edit / delete a recomp. [onChanged] is called after a save or delete. */
@Composable
internal fun RecompDialog(existing: RecompEntry?, onDismiss: () -> Unit, onChanged: () -> Unit, onArt: (() -> Unit)? = null) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var target by remember { mutableStateOf(existing?.target.orEmpty()) }
    var cover by remember { mutableStateOf(existing?.cover.orEmpty()) }
    var choosingApp by remember { mutableStateOf(false) }
    val pickFile = rememberFilePicker { path ->
        target = path
        if (name.isBlank()) name = java.io.File(path).nameWithoutExtension
    }
    val pickCover = rememberImagePicker { cover = it }

    if (choosingApp) {
        val apps = remember { com.feedlauncher.app.data.installedAppChoices(context) }
        AlertDialog(
            onDismissRequest = { choosingApp = false },
            title = { Text(stringResource(R.string.recomp_choose_app)) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    items(apps.size) { i ->
                        val (label, pkg) = apps[i]
                        Text(
                            text = label,
                            fontSize = 15.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    target = pkg
                                    if (name.isBlank()) name = label
                                    choosingApp = false
                                }
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { choosingApp = false }) { Text(stringResource(R.string.recomp_cancel)) } }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.recomp_add else R.string.recomp_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.recomp_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it },
                        label = {
                            Text(stringResource(if (com.feedlauncher.app.data.RecompTargetIsApp) R.string.recomp_package else R.string.recomp_program))
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { if (com.feedlauncher.app.data.RecompTargetIsApp) choosingApp = true else pickFile() }) {
                        Text(stringResource(if (com.feedlauncher.app.data.RecompTargetIsApp) R.string.recomp_choose_app_short else R.string.roms_browse))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cover,
                        onValueChange = { cover = it },
                        label = { Text(stringResource(R.string.recomp_cover)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = pickCover) { Text(stringResource(R.string.roms_browse)) }
                }
                Text(
                    text = stringResource(R.string.recomp_hint),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && target.isNotBlank(),
                onClick = {
                    RecompStore.put(
                        context,
                        RecompEntry(existing?.id ?: System.currentTimeMillis().toString(), name.trim(), target.trim(), cover.trim())
                    )
                    onChanged()
                    onDismiss()
                }
            ) { Text(stringResource(R.string.recomp_save)) }
        },
        dismissButton = {
            Row {
                if (existing != null && onArt != null) {
                    TextButton(onClick = { onDismiss(); onArt() }) { Text(stringResource(R.string.recomp_art)) }
                }
                if (existing != null) {
                    TextButton(onClick = {
                        RecompStore.remove(context, existing.id)
                        onChanged()
                        onDismiss()
                    }) { Text(stringResource(R.string.recomp_delete), color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.recomp_cancel)) }
            }
        }
    )
}
