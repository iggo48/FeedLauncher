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
import com.feedlauncher.desktop.platform.Os
import com.feedlauncher.app.ui.gamepad.KeyScroll

/**
 * On Wayland the window runs through XWayland, where Skia's OpenGL renderer can leave stale pixels (hover overlays only
 * partly drawn, glitchy bars on buttons), so the software renderer is used there. Everywhere else the GPU renderer is
 * kept: the software renderer is far too slow for this UI on Windows. Override with FEEDLAUNCHER_RENDER_API=
 * SOFTWARE_FAST / OPENGL / DIRECT3D (or SKIKO_RENDER_API).
 */
private fun chooseRenderApi() {
    if (System.getProperty("skiko.renderApi") != null || !System.getenv("SKIKO_RENDER_API").isNullOrBlank()) return
    val forced = System.getenv("FEEDLAUNCHER_RENDER_API")?.takeIf { it.isNotBlank() }
    // Windows / X11 keep the GPU renderer (software rendering made the app laggy there); only Wayland needs the fallback
    val wayland = !Os.isWindows && (System.getenv("XDG_SESSION_TYPE") == "wayland" || !System.getenv("WAYLAND_DISPLAY").isNullOrBlank())
    val api = forced ?: if (wayland) "SOFTWARE_FAST" else return
    System.setProperty("skiko.renderApi", api)
}

fun main() {
    // an update downloaded earlier is installed before anything else (this process then ends and the new version starts)
    com.feedlauncher.desktop.platform.Updater.applyStagedAtStartup()
    chooseRenderApi()
    FeedLauncherApplication.appContext = FeedLauncherApplication()
    GamepadInput.start()
    com.feedlauncher.desktop.platform.Updater.start()
    application {
        val windowState = rememberWindowState(
            placement = if (DesktopWindowState.fullscreen) WindowPlacement.Fullscreen else WindowPlacement.Floating, // the saved "start in fullscreen" option
            size = DpSize(1280.dp, 720.dp) // opens in 16:9
        )
        // Keep the fullscreen switch (Settings, F11, gamepad) and the real window in sync
        LaunchedEffect(DesktopWindowState.fullscreen) {
            windowState.placement = if (DesktopWindowState.fullscreen) WindowPlacement.Fullscreen else WindowPlacement.Floating
        }
        LaunchedEffect(windowState) {
            snapshotFlow { windowState.placement }.collect { DesktopWindowState.fullscreen = it == WindowPlacement.Fullscreen }
        }
        // minimized on purpose while a game runs (DesktopWindowState.minimized), brought back by DesktopWindowState.restore()
        LaunchedEffect(DesktopWindowState.minimized) {
            if (DesktopWindowState.minimized) windowState.isMinimized = true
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
            LaunchedEffect(Unit) { window.minimumSize = java.awt.Dimension(900, 506); DesktopWindowState.window = window }
            // fullscreen = always on top (except while a game / another program is in use); the focus coming back ends the pause
            val onTop = DesktopWindowState.fullscreen && !DesktopWindowState.topmostSuspended
            LaunchedEffect(onTop) { window.isAlwaysOnTop = onTop }
            androidx.compose.runtime.DisposableEffect(window) {
                val listener = object : java.awt.event.WindowAdapter() {
                    override fun windowGainedFocus(e: java.awt.event.WindowEvent?) { DesktopWindowState.resumeTopmost() }
                }
                window.addWindowFocusListener(listener)
                onDispose { window.removeWindowFocusListener(listener) }
            }
            FeedLauncherDesktopApp()
        }
    }
}
