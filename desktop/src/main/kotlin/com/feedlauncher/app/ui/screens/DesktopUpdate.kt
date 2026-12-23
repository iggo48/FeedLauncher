package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feedlauncher.app.R
import com.feedlauncher.desktop.platform.Updater

internal const val UpdatesSupported = true

/** Settings card of the self-update: the version, a check button, the progress and the "restart and update" button. */
@Composable
internal fun UpdateSettingsCard(border: BorderStroke?) {
    val phase = Updater.phase
    val latest = Updater.latest
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = border
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_update_title), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(
                        stringResource(R.string.settings_update_current, Updater.current),
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (Updater.supported) Switch(checked = Updater.autoUpdate, onCheckedChange = { Updater.setAuto(it) })
            }
            if (!Updater.supported) {
                Text(stringResource(R.string.settings_update_unsupported), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            Text(stringResource(R.string.settings_update_auto_hint), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val status = when (phase) {
                Updater.Phase.IDLE -> null
                Updater.Phase.NEED_LOGIN -> stringResource(R.string.settings_update_login_needed)
                Updater.Phase.CHECKING -> stringResource(R.string.settings_update_checking)
                Updater.Phase.UP_TO_DATE -> stringResource(R.string.settings_update_uptodate)
                Updater.Phase.DOWNLOADING -> stringResource(R.string.settings_update_downloading, latest ?: "", (Updater.progress * 100).toInt())
                Updater.Phase.READY -> stringResource(R.string.settings_update_ready, latest ?: "")
                Updater.Phase.ERROR -> stringResource(R.string.settings_update_error, Updater.error ?: "")
            }
            if (status != null) Text(status, fontSize = 13.sp, color = if (phase == Updater.Phase.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            if (phase == Updater.Phase.DOWNLOADING) LinearProgressIndicator(progress = { Updater.progress }, modifier = Modifier.fillMaxWidth())
            // the GitHub login: a personal access token with read access to this repository's Actions
            var token by remember { mutableStateOf("") }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = token, onValueChange = { token = it }, singleLine = true,
                    label = { Text(stringResource(if (Updater.savedToken.isNotEmpty()) R.string.settings_update_token_saved else R.string.settings_update_token)) },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = { Updater.setToken(token); token = "" }, enabled = token.isNotBlank()) { Text(stringResource(R.string.settings_update_token_save)) }
                if (Updater.savedToken.isNotEmpty()) OutlinedButton(onClick = { Updater.setToken("") }) { Text(stringResource(R.string.settings_update_token_remove)) }
            }
            Text(stringResource(R.string.settings_update_token_hint), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (phase == Updater.Phase.READY) Button(onClick = { Updater.installNow() }) { Text(stringResource(R.string.settings_update_restart)) }
                OutlinedButton(
                    onClick = { Updater.checkNow() },
                    enabled = phase != Updater.Phase.CHECKING && phase != Updater.Phase.DOWNLOADING
                ) { Text(stringResource(R.string.settings_update_check)) }
            }
        }
    }
}
