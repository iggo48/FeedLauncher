package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feedlauncher.app.R
import com.feedlauncher.app.data.RomConsole
import com.feedlauncher.app.data.RomConsoles
import com.feedlauncher.app.data.RomEmulators
import com.feedlauncher.app.data.RomSettings
import com.feedlauncher.app.data.isEmulatorInstalled
import com.feedlauncher.app.ui.theme.RoundedCornerShape

/** Settings card for the Games tab's ROM support: ROM folder and the emulator used for each console. */
@Composable
internal fun RomSettingsCard() {
    val context = LocalContext.current
    var folder by remember { mutableStateOf(RomSettings.folder(context)) }
    val pickFolder = rememberFolderPicker { picked ->
        folder = picked
        RomSettings.setFolder(context, picked)
    }
    var showConsoles by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(stringResource(R.string.roms_folder_title), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(
                text = stringResource(R.string.roms_folder_hint),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = folder,
                    onValueChange = {
                        folder = it
                        RomSettings.setFolder(context, it)
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = pickFolder) { Text(stringResource(R.string.roms_browse)) }
            }
            Spacer(Modifier.height(8.dp))
            RomStorageAccessRow()

            Spacer(Modifier.height(12.dp))
            var sgdbKey by remember { mutableStateOf(RomSettings.steamGridDbKey(context)) }
            Text(stringResource(R.string.roms_sgdb_title), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(
                text = stringResource(R.string.roms_sgdb_hint),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = sgdbKey,
                onValueChange = {
                    sgdbKey = it
                    RomSettings.setSteamGridDbKey(context, it)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            var tgdbKey by remember { mutableStateOf(RomSettings.theGamesDbKey(context)) }
            Text(stringResource(R.string.roms_tgdb_title), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(
                text = stringResource(R.string.roms_tgdb_hint),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = tgdbKey,
                onValueChange = {
                    tgdbKey = it
                    RomSettings.setTheGamesDbKey(context, it)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.roms_emulators_title), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(
                        text = stringResource(R.string.roms_emulators_hint),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = { showConsoles = !showConsoles }) {
                    Text(stringResource(if (showConsoles) R.string.roms_hide else R.string.roms_show))
                }
            }
            if (showConsoles) {
                Spacer(Modifier.height(8.dp))
                RomConsoles.all.forEach { console -> ConsoleEmulatorRow(console) }
            }
        }
    }
}

@Composable
private fun ConsoleEmulatorRow(console: RomConsole) {
    val context = LocalContext.current
    val choices = remember(console.id) { RomEmulators.forConsole(console.id) }
    val selected = remember(console.id) { mutableStateOf(RomSettings.emulatorFor(context, console.id)) }
    val commands = remember { mutableStateMapOf<String, String>() }
    var open by remember { mutableStateOf(false) }
    val selectedLabel = choices.firstOrNull { it.id == selected.value }?.label ?: selected.value

    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(console.label, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Box {
                OutlinedButton(onClick = { open = true }) { Text(selectedLabel, fontSize = 13.sp) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    choices.forEach { emulator ->
                        val installed = remember(emulator.id) { isEmulatorInstalled(context, emulator.id) }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (installed) emulator.label
                                    else emulator.label + " " + stringResource(R.string.roms_not_installed)
                                )
                            },
                            onClick = {
                                selected.value = emulator.id
                                RomSettings.setEmulator(context, console.id, emulator.id)
                                open = false
                            }
                        )
                    }
                }
            }
        }
        EmulatorPathRow(selected.value)
        if (selected.value == "custom") {
            val text = commands[console.id] ?: RomSettings.customCommand(context, console.id)
            OutlinedTextField(
                value = text,
                onValueChange = {
                    commands[console.id] = it
                    RomSettings.setCustomCommand(context, console.id, it)
                },
                label = { Text(stringResource(R.string.roms_custom_command_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
