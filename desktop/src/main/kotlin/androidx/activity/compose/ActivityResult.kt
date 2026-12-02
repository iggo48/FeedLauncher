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
                val dialog = FileDialog(null as Frame?, "Choose image", FileDialog.LOAD)
                dialog.isVisible = true
                val name = dialog.file
                @Suppress("UNCHECKED_CAST")
                val result = if (name == null) null else Uri.fromFile(File(dialog.directory, name))
                javax.swing.SwingUtilities.invokeLater { callback.value(result as O) }
            }.start()
        }
    }
}
