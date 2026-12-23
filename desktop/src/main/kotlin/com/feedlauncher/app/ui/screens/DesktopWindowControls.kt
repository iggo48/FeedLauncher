package com.feedlauncher.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Window options kept between runs: whether the launcher opens in fullscreen. */
object WindowPrefs {
    private val file get() = java.io.File(com.feedlauncher.desktop.platform.AppDirs.dataDir, "window.properties")
    private val props = java.util.Properties().also { p -> try { if (file.isFile) file.inputStream().use { p.load(it) } } catch (_: Exception) {} }

    @Synchronized private fun save() { try { file.outputStream().use { props.store(it, "window options") } } catch (_: Exception) {} }

    var startFullscreen: Boolean
        get() = props.getProperty("start_fullscreen") == "true"
        set(value) { props.setProperty("start_fullscreen", value.toString()); save() }

    /** The display mode chosen last ("desktop" or "tv"), or null when none was chosen yet. */
    var displayMode: String?
        get() = props.getProperty("display_mode")?.takeIf { it == "desktop" || it == "tv" }
        set(value) { if (value == null) props.remove("display_mode") else props.setProperty("display_mode", value); save() }

    /** Whether the display mode picker is shown at startup (on unless switched off). */
    var askDisplayMode: Boolean
        get() = props.getProperty("ask_display_mode") != "false"
        set(value) { props.setProperty("ask_display_mode", value.toString()); save() }

    /** Fullscreen or window at startup: the last display mode decides (TV = fullscreen, Desktop = window), else the saved option. */
    fun initialFullscreen(): Boolean = when (displayMode) {
        "tv" -> true
        "desktop" -> false
        else -> startFullscreen
    }
}

/** Fullscreen state of the desktop window (bound to the real window in Main.kt; toggled by F11, Settings or the pad). */
object DesktopWindowState {
    // the mode picker (when it opens at startup) is always shown fullscreen
    var fullscreen by mutableStateOf(DisplayModes.pickerOpen || WindowPrefs.initialFullscreen())

    /**
     * In fullscreen the launcher stays on top of every other window (Main.kt), except while a game or another program is
     * in use: starting one suspends it, until that program ends (if it ran a while) or the launcher gets the focus back.
     */
    var topmostSuspended by mutableStateOf(false)

    fun suspendTopmost() { topmostSuspended = true }
    fun resumeTopmost() { topmostSuspended = false }

    /** Suspends staying on top for the life of [process] (a program that ended at once, like a launcher stub, only resumes on the focus). */
    fun suspendTopmostFor(process: Process) {
        suspendTopmost()
        Thread {
            val started = System.nanoTime()
            try { process.waitFor() } catch (_: Exception) {}
            if (System.nanoTime() - started > 10_000_000_000L) resumeTopmost()
        }.apply { isDaemon = true; start() }
    }

    /** Runs a blocking dialog (a file chooser of the system) with the launcher not on top, so the dialog is not hidden behind it. */
    fun <T> whileTopmostSuspended(block: () -> T): T {
        suspendTopmost()
        try { return block() } finally { resumeTopmost() }
    }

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
            // After a minimize the GPU renderer (Direct3D on Windows) can come back with a black surface until the window
            // is resized or redrawn: rebuild the surface a moment later with a 1 px resize (or a fullscreen off/on).
            val t = javax.swing.Timer(350) { redrawAfterRestore(w) }
            t.isRepeats = false
            t.start()
        }
    }

    private fun redrawAfterRestore(w: java.awt.Window) {
        try {
            if (fullscreen) {
                fullscreen = false
                val back = javax.swing.Timer(250) { fullscreen = true }
                back.isRepeats = false
                back.start()
            } else if (w is java.awt.Frame && (w.extendedState and java.awt.Frame.MAXIMIZED_BOTH) == 0) {
                val size = w.size
                w.setSize(size.width + 1, size.height)
                java.awt.EventQueue.invokeLater { w.setSize(size) }
            }
            w.invalidate(); w.validate(); w.repaint()
        } catch (_: Exception) {}
    }
}

internal const val FullscreenSupported = true

@Composable
internal fun isFullscreenWindow(): Boolean = DesktopWindowState.fullscreen

internal fun setFullscreenWindow(fullscreen: Boolean) {
    DesktopWindowState.fullscreen = fullscreen
}

/** Whether the launcher opens in fullscreen (a saved option). */
internal fun startInFullscreen(): Boolean = WindowPrefs.startFullscreen

internal fun setStartInFullscreen(on: Boolean) {
    WindowPrefs.startFullscreen = on
}
