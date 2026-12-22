package com.feedlauncher.app.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.feedlauncher.app.R

/** Android: opens the system folder picker and reports the chosen folder as a plain path. */
@Composable
internal fun rememberFolderPicker(onPicked: (String) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) treeUriToPath(uri)?.let(onPicked)
    }
    return { launcher.launch(null) }
}

/** Android: opens the system image picker; the chosen image is copied into the app's files and reported as a path. */
@Composable
internal fun rememberImagePicker(onPicked: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val dir = java.io.File(context.filesDir, "rom_logos").apply { mkdirs() }
                val target = java.io.File(dir, "logo_${System.currentTimeMillis()}.img")
                context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } }
                if (target.length() > 0) onPicked(target.absolutePath)
            } catch (_: Exception) {
            }
        }
    }
    return { launcher.launch("image/*") }
}

/** Android: recomps are picked from the installed apps, so there is no file dialog. */
@Composable
internal fun rememberFilePicker(onPicked: (String) -> Unit): () -> Unit = {}

/** Android: emulators are apps, there is no program path to choose. */
@Composable
internal fun EmulatorPathRow(emulatorId: String) {}

/** Android: a bundled logo from assets/logos (null if the file does not exist), as an image model for coil. */
@Composable
internal fun rememberBundledLogo(name: String): Any? {
    val context = LocalContext.current
    return remember(name) {
        try {
            context.assets.open("logos/$name").close()
            "file:///android_asset/logos/$name"
        } catch (_: Exception) {
            null
        }
    }
}

private fun treeUriToPath(uri: Uri): String? {
    val docId = try { DocumentsContract.getTreeDocumentId(uri) } catch (_: Exception) { return null }
    val parts = docId.split(":", limit = 2)
    val volume = parts.firstOrNull().orEmpty()
    val relative = parts.getOrNull(1).orEmpty()
    val base = if (volume == "primary") Environment.getExternalStorageDirectory().path else "/storage/$volume"
    return if (relative.isBlank()) base else "$base/$relative"
}

private fun hasStorageAccess(context: android.content.Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
    else ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED

/** Android: reading ROM folders needs "all files access"; shows a button to grant it until it is granted. */
@Composable
internal fun RomStorageAccessRow() {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasStorageAccess(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = hasStorageAccess(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val legacyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = hasStorageAccess(context)
    }
    if (granted) return
    Column {
        Text(
            text = stringResource(R.string.roms_permission_desc),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
                try {
                    context.startActivity(intent)
                } catch (_: Exception) {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            } else {
                legacyLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }) { Text(stringResource(R.string.roms_permission_button)) }
    }
}
