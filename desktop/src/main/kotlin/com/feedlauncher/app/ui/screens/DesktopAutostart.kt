package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feedlauncher.app.R
import com.feedlauncher.desktop.platform.Autostart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val AutostartSupported = true

/** Settings card: start FeedLauncher when the user signs in to the computer. */
@Composable
internal fun AutostartSettingsCard(border: BorderStroke?) {
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { Autostart.refresh() } }
    val supported = Autostart.supported
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = border
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_autostart_title), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(
                    stringResource(if (supported) R.string.settings_autostart_subtitle else R.string.settings_autostart_unsupported),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = Autostart.enabled,
                enabled = supported,
                onCheckedChange = { on -> Thread { Autostart.set(on) }.start() }
            )
        }
    }
}
