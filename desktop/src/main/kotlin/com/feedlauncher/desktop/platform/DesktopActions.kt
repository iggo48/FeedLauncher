package com.feedlauncher.desktop.platform

import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.net.URI

object DesktopActions {
    fun openInBrowser(url: String) {
        if (url.isBlank()) return
        // the browser must not open behind a launcher that stays on top
        com.feedlauncher.app.ui.screens.DesktopWindowState.suspendTopmost()
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI(url))
                return
            }
        } catch (_: Exception) {
        }
        try {
            if (Os.isWindows) ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start()
            else ProcessBuilder("xdg-open", url).start()
        } catch (_: Exception) {
        }
    }

    /** "Share" on desktop = copy to clipboard. */
    fun copyToClipboard(text: String) {
        try {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        } catch (_: Exception) {
        }
    }
}
