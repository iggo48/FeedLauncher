package com.feedlauncher.desktop

import androidx.compose.runtime.LaunchedEffect
import com.feedlauncher.desktop.platform.GamepadInput
import com.feedlauncher.app.ui.screens.DesktopWindowState
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.feedlauncher.app.FeedLauncherApplication
import com.feedlauncher.desktop.platform.BackDispatcher
import com.feedlauncher.desktop.platform.KeyScroll

fun main() {
    FeedLauncherApplication.appContext = FeedLauncherApplication()
    GamepadInput.start()
    application {
        val windowState = rememberWindowState(size = DpSize(1280.dp, 720.dp)) // opens in 16:9
        // Keep the fullscreen switch (Settings, F11, gamepad) and the real window in sync
        LaunchedEffect(DesktopWindowState.fullscreen) {
            windowState.placement = if (DesktopWindowState.fullscreen) WindowPlacement.Fullscreen else WindowPlacement.Floating
        }
        LaunchedEffect(windowState) {
            snapshotFlow { windowState.placement }.collect { DesktopWindowState.fullscreen = it == WindowPlacement.Fullscreen }
        }
        Window(
            onCloseRequest = ::exitApplication,
            title = "FeedLauncher",
            state = windowState,
            onPreviewKeyEvent = { e ->
                // Escape = Android "back"; F11 = fullscreen; arrows / Page Up / Page Down scroll the visible list.
                e.type == KeyEventType.KeyDown && (
                    (e.key == Key.F11 && run { DesktopWindowState.toggleFullscreen(); true }) ||
                        (e.key == Key.Escape && BackDispatcher.dispatch()) ||
                        KeyScroll.onKey(e.key)
                )
            }
        ) {
            LaunchedEffect(Unit) { window.minimumSize = java.awt.Dimension(900, 506) }
            FeedLauncherDesktopApp()
        }
    }
}
