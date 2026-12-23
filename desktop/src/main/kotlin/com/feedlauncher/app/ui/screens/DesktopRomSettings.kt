package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import java.io.File
import javax.swing.JFileChooser
import javax.swing.SwingUtilities

/** Desktop: opens a folder chooser dialog and reports the chosen folder. */
@Composable
internal fun rememberFolderPicker(onPicked: (String) -> Unit): () -> Unit {
    val callback = rememberUpdatedState(onPicked)
    return remember {
        {
            SwingUtilities.invokeLater {
                val chooser = JFileChooser(File(System.getProperty("user.home"))).apply {
                    fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                }
                if (DesktopWindowState.whileTopmostSuspended { chooser.showOpenDialog(null) } == JFileChooser.APPROVE_OPTION) {
                    callback.value(chooser.selectedFile.absolutePath)
                }
            }
        }
    }
}

/** Desktop: ROM folders are plain folders, nothing to grant. */
@Composable
internal fun RomStorageAccessRow() {}

/** Desktop: opens a file chooser for an image and reports the chosen file path. */
@Composable
internal fun rememberImagePicker(onPicked: (String) -> Unit): () -> Unit {
    val callback = rememberUpdatedState(onPicked)
    return remember {
        {
            SwingUtilities.invokeLater {
                val chooser = JFileChooser(File(System.getProperty("user.home"))).apply {
                    fileFilter = javax.swing.filechooser.FileNameExtensionFilter("Images", "png", "jpg", "jpeg", "webp", "gif")
                }
                if (DesktopWindowState.whileTopmostSuspended { chooser.showOpenDialog(null) } == JFileChooser.APPROVE_OPTION) {
                    callback.value(chooser.selectedFile.absolutePath)
                }
            }
        }
    }
}

/** Desktop: opens a file chooser for any file (a recomp's program) and reports its path. */
@Composable
internal fun rememberFilePicker(onPicked: (String) -> Unit): () -> Unit {
    val callback = rememberUpdatedState(onPicked)
    return remember {
        {
            SwingUtilities.invokeLater {
                val chooser = JFileChooser(File(System.getProperty("user.home")))
                if (DesktopWindowState.whileTopmostSuspended { chooser.showOpenDialog(null) } == JFileChooser.APPROVE_OPTION) {
                    callback.value(chooser.selectedFile.absolutePath)
                }
            }
        }
    }
}

/** Desktop: the program of an emulator: found automatically, or chosen by the user (a file chooser). */
@Composable
internal fun EmulatorPathRow(emulatorId: String) {
    if (emulatorId == "custom") return
    val context = androidx.compose.ui.platform.LocalContext.current
    var path by remember(emulatorId) { androidx.compose.runtime.mutableStateOf(com.feedlauncher.app.data.EmulatorPaths.get(emulatorId)) }
    var installed by remember(emulatorId) { androidx.compose.runtime.mutableStateOf(com.feedlauncher.app.data.isEmulatorInstalled(context, emulatorId)) }
    val pick = rememberFilePicker {
        com.feedlauncher.app.data.EmulatorPaths.set(emulatorId, it); path = it
        installed = com.feedlauncher.app.data.isEmulatorInstalled(context, emulatorId)
    }
    androidx.compose.foundation.layout.Row(
        modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(bottom = 4.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        androidx.compose.material3.Text(
            text = if (path.isNotBlank()) path else androidx.compose.ui.res.stringResource(
                if (installed) com.feedlauncher.app.R.string.roms_path_auto else com.feedlauncher.app.R.string.roms_path_missing
            ),
            fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            color = if (path.isBlank() && !installed) androidx.compose.material3.MaterialTheme.colorScheme.error else androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = androidx.compose.ui.Modifier.weight(1f)
        )
        androidx.compose.material3.TextButton(onClick = pick) { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(com.feedlauncher.app.R.string.roms_path_choose), fontSize = 12.sp) }
        if (path.isNotBlank()) androidx.compose.material3.TextButton(onClick = {
            com.feedlauncher.app.data.EmulatorPaths.set(emulatorId, null); path = ""
            installed = com.feedlauncher.app.data.isEmulatorInstalled(context, emulatorId)
        }) { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(com.feedlauncher.app.R.string.roms_path_clear), fontSize = 12.sp) }
    }
}

/** Desktop: a bundled logo from the resources' logos folder (null if the file does not exist), as image bytes for coil. */
@Composable
internal fun rememberBundledLogo(name: String): Any? = remember(name) {
    object {}.javaClass.getResourceAsStream("/logos/$name")?.use { it.readBytes() }
}
