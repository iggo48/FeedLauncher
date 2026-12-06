package com.feedlauncher.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Fullscreen state of the desktop window (bound to the real window in Main.kt; toggled by F11, Settings or the pad). */
object DesktopWindowState {
    var fullscreen by mutableStateOf(false)

    fun toggleFullscreen() {
        fullscreen = !fullscreen
    }
}

internal const val FullscreenSupported = true

@Composable
internal fun isFullscreenWindow(): Boolean = DesktopWindowState.fullscreen

internal fun setFullscreenWindow(fullscreen: Boolean) {
    DesktopWindowState.fullscreen = fullscreen
}
