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

    /** The real window (set by Main.kt), used to bring the launcher back to the front after a game. */
    @Volatile var window: java.awt.Window? = null

    /** True while the launcher is minimized on purpose (a game is running). */
    var minimized by mutableStateOf(false)

    /** Puts the launcher back on the screen, in front of everything, and gives it the keyboard focus. */
    fun restore() {
        minimized = false
        val w = window ?: return
        java.awt.EventQueue.invokeLater {
            try {
                if (w is java.awt.Frame && w.state == java.awt.Frame.ICONIFIED) w.state = java.awt.Frame.NORMAL
                // a plain toFront() is often refused by Windows when another program has the focus: always-on-top for a moment gets round it
                val wasTop = w.isAlwaysOnTop
                w.isAlwaysOnTop = true
                w.toFront()
                w.requestFocus()
                w.isAlwaysOnTop = wasTop
            } catch (_: Exception) {}
        }
    }
}

internal const val FullscreenSupported = true

@Composable
internal fun isFullscreenWindow(): Boolean = DesktopWindowState.fullscreen

internal fun setFullscreenWindow(fullscreen: Boolean) {
    DesktopWindowState.fullscreen = fullscreen
}
