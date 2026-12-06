package com.feedlauncher.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp

internal const val PlatformVideoSurfaceSupported = true

/** X11 window id of the video canvas shown in the now-playing widget (0 = no canvas on screen). */
object DesktopVideo {
    var windowId by mutableLongStateOf(0L)

    /** Set while an overlay (menu, reader, ...) is open: a heavyweight canvas would be drawn on top of it. */
    var suppressed by mutableStateOf(false)
}

@Composable
internal fun PlatformVideoSurface(modifier: Modifier = Modifier) {
    // A native canvas is drawn above all Compose content, so while another tab or an overlay is showing it is shrunk to a
    // single pixel instead of being removed: mpv keeps playing into it and does not have to restart.
    val shown = LocalPageActive.current && !DesktopVideo.suppressed
    SwingPanel(
        modifier = if (shown) modifier else Modifier.size(1.dp),
        background = Color.Black,
        factory = {
            object : java.awt.Canvas() {
                override fun addNotify() {
                    super.addNotify()
                    val id = try { com.sun.jna.Native.getComponentID(this) } catch (_: Throwable) { 0L }
                    javax.swing.SwingUtilities.invokeLater { DesktopVideo.windowId = id }
                }

                override fun removeNotify() {
                    javax.swing.SwingUtilities.invokeLater { DesktopVideo.windowId = 0L }
                    super.removeNotify()
                }
            }.apply { background = java.awt.Color.BLACK }
        }
    )
}
