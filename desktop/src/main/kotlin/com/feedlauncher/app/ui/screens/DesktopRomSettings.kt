package com.feedlauncher.app.ui.screens

import androidx.compose.runtime.Composable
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
                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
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
                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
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
                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                    callback.value(chooser.selectedFile.absolutePath)
                }
            }
        }
    }
}

/** Desktop: a bundled logo from the resources' logos folder (null if the file does not exist), as image bytes for coil. */
@Composable
internal fun rememberBundledLogo(name: String): Any? = remember(name) {
    object {}.javaClass.getResourceAsStream("/logos/$name")?.use { it.readBytes() }
}
