package com.feedlauncher.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Surface where the desktop version renders video inside the now-playing widget. Android has its own WebView player. */
@Composable
internal fun PlatformVideoSurface(modifier: Modifier = Modifier) {
}

/** True where [PlatformVideoSurface] actually renders something. */
internal const val PlatformVideoSurfaceSupported = false
