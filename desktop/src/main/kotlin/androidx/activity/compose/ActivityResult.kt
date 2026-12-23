package androidx.activity.compose

import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

class ManagedActivityResultLauncher<I, O>(private val onLaunch: (I) -> Unit) {
    fun launch(input: I) = onLaunch(input)
}

/** Desktop stand-in: GetContent opens a native file chooser. */
@Composable
fun <I, O> rememberLauncherForActivityResult(
    contract: ActivityResultContract<I, O>,
    onResult: (O) -> Unit
): ManagedActivityResultLauncher<I, O> {
    val callback = rememberUpdatedState(onResult)
    return remember {
        ManagedActivityResultLauncher<I, O> { _ ->
            Thread {
                var picked: Uri? = null
                try {
                    // Owned by the app window, so the chooser opens in front of it (also when the window is full screen).
                    val owner = Frame.getFrames().firstOrNull { it.isShowing }
                    val dialog = FileDialog(owner, "Choose image", FileDialog.LOAD)
                    // Windows: a file-type pattern in the name box limits the list to pictures (JPG, PNG, ...).
                    if (System.getProperty("os.name").orEmpty().startsWith("Windows")) dialog.file = "*.jpg;*.jpeg;*.jfif;*.png;*.webp;*.bmp;*.gif"
                    // the launcher is always on top in fullscreen: step back while the chooser is open
                    com.feedlauncher.app.ui.screens.DesktopWindowState.whileTopmostSuspended { dialog.isVisible = true }
                    val name = dialog.file
                    if (name != null && !name.contains('*')) {
                        picked = Uri.fromFile(File(dialog.directory.orEmpty(), name))
                        com.feedlauncher.desktop.disc.DiscLog.log("file chooser: picked ${File(dialog.directory.orEmpty(), name)}")
                    }
                } catch (e: Throwable) {
                    com.feedlauncher.desktop.disc.DiscLog.log("file chooser failed: $e")
                }
                @Suppress("UNCHECKED_CAST")
                val result = picked as O
                javax.swing.SwingUtilities.invokeLater { callback.value(result) }
            }.start()
        }
    }
}
