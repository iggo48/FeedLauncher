package com.feedlauncher.desktop.platform

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.feedlauncher.desktop.disc.DiscLog
import java.io.File

/**
 * Start with the system: Windows writes a value into the current user's Run key, Linux an autostart .desktop file.
 * Only the installed app can do it (a development run is `java`, not the feedlauncher launcher).
 */
object Autostart {
    private const val RUN_KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run"
    private const val VALUE = "FeedLauncher"

    /** The launcher executable of the running app, or null for a development run. */
    private val exe: File? by lazy {
        System.getenv("FEEDLAUNCHER_FAKE_EXE")?.let { return@lazy File(it) }
        ProcessHandle.current().info().command().orElse(null)?.let { File(it) }
            ?.takeIf { it.name.startsWith("feedlauncher", ignoreCase = true) }
    }
    val supported: Boolean get() = exe != null

    var enabled by mutableStateOf(false); private set

    private val desktopFile: File get() {
        val base = System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() } ?: (System.getProperty("user.home") + "/.config")
        return File(base, "autostart/feedlauncher.desktop")
    }

    private fun reg(vararg args: String): Int = try {
        ProcessBuilder(listOf("reg") + args).redirectErrorStream(true).start().also { it.inputStream.readBytes() }.waitFor()
    } catch (e: Exception) { DiscLog.log("autostart: reg failed: $e"); -1 }

    private fun registered(): Boolean =
        if (Os.isWindows) reg("query", RUN_KEY, "/v", VALUE) == 0 else desktopFile.isFile

    /** Reads the current state (and re-writes the entry when the app was moved). Blocking: call off the UI thread. */
    fun refresh() {
        val on = registered()
        enabled = on
        if (on && supported) write()      // keep it pointing at this install after the app folder was moved or updated
    }

    fun set(on: Boolean) {
        if (on && !supported) return
        if (on) write() else remove()
        enabled = registered()
        DiscLog.log("autostart: ${if (enabled) "on" else "off"}")
    }

    private fun write() {
        val target = exe ?: return
        try {
            if (Os.isWindows) {
                reg("add", RUN_KEY, "/v", VALUE, "/t", "REG_SZ", "/d", "\"${target.absolutePath}\"", "/f")
            } else {
                desktopFile.parentFile?.mkdirs()
                desktopFile.writeText(
                    "[Desktop Entry]\nType=Application\nName=FeedLauncher\nComment=Start FeedLauncher with the system\n" +
                        "Exec=\"${target.absolutePath}\"\nTerminal=false\nX-GNOME-Autostart-enabled=true\n"
                )
            }
        } catch (e: Exception) { DiscLog.log("autostart: could not write: $e") }
    }

    private fun remove() {
        try {
            if (Os.isWindows) reg("delete", RUN_KEY, "/v", VALUE, "/f") else desktopFile.delete()
        } catch (e: Exception) { DiscLog.log("autostart: could not remove: $e") }
    }
}
