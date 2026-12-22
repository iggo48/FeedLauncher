package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.feedlauncher.app.R
import com.feedlauncher.app.ui.theme.isWideWindow
import com.feedlauncher.desktop.platform.PowerAction
import com.feedlauncher.desktop.platform.PowerActions

/**
 * Power options in the top-left corner: sleep, lock, sign out, restart, shut down, and quit the launcher.
 * Sleep and lock run at once; the others ask first because they can lose unsaved work in other programs.
 */
@Composable
fun PowerMenuButton(modifier: Modifier = Modifier) {
    val barScale = if (com.feedlauncher.app.ui.theme.LocalWindowWidth.current.isWideWindow) 1.3f else 1f
    var open by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<PowerAction?>(null) }

    Box(modifier = modifier) {
        Surface(
            onClick = { open = true },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            shadowElevation = 3.dp,
            modifier = Modifier.size(width = 58.dp * barScale, height = 40.dp * barScale)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    Icons.Filled.PowerSettingsNew,
                    contentDescription = stringResource(R.string.power_open_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp * barScale)
                )
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            PowerItem(Icons.Filled.Bedtime, R.string.power_sleep) { open = false; PowerActions.run(PowerAction.SLEEP) }
            PowerItem(Icons.Filled.Lock, R.string.power_lock) { open = false; PowerActions.run(PowerAction.LOCK) }
            PowerItem(Icons.Filled.Logout, R.string.power_sign_out) { open = false; confirm = PowerAction.SIGN_OUT }
            PowerItem(Icons.Filled.RestartAlt, R.string.power_restart) { open = false; confirm = PowerAction.RESTART }
            PowerItem(Icons.Filled.PowerSettingsNew, R.string.power_shut_down) { open = false; confirm = PowerAction.SHUT_DOWN }
            PowerItem(Icons.Filled.Close, R.string.power_quit_launcher) {
                open = false
                DesktopWindowState.window?.dispatchEvent(java.awt.event.WindowEvent(DesktopWindowState.window, java.awt.event.WindowEvent.WINDOW_CLOSING))
            }
        }
    }

    confirm?.let { action ->
        val (title, text) = when (action) {
            PowerAction.SIGN_OUT -> R.string.power_sign_out to R.string.power_confirm_sign_out
            PowerAction.RESTART -> R.string.power_restart to R.string.power_confirm_restart
            else -> R.string.power_shut_down to R.string.power_confirm_shut_down
        }
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(title)) },
            text = { Text(stringResource(text)) },
            confirmButton = { TextButton(onClick = { confirm = null; PowerActions.run(action) }) { Text(stringResource(title)) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }
}

@Composable
private fun PowerItem(icon: ImageVector, label: Int, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(10.dp))
                Text(stringResource(label))
            }
        },
        onClick = onClick
    )
}
