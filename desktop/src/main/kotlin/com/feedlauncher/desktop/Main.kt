package com.feedlauncher.desktop

import androidx.compose.runtime.LaunchedEffect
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
    application {
        val windowState = rememberWindowState(size = DpSize(1280.dp, 720.dp)) // opens in 16:9
        Window(
            onCloseRequest = ::exitApplication,
            title = "FeedLauncher",
            state = windowState,
            onPreviewKeyEvent = { e ->
                // Escape acts as the Android "back" button.
                e.type == KeyEventType.KeyDown && (
                    (e.key == Key.Escape && BackDispatcher.dispatch()) || KeyScroll.onKey(e.key)
                )
            }
        ) {
            LaunchedEffect(Unit) { window.minimumSize = java.awt.Dimension(900, 506) }
            FeedLauncherDesktopApp()
        }
    }
}
