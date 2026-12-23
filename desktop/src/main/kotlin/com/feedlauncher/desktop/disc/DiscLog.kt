package com.feedlauncher.desktop.disc

import com.feedlauncher.desktop.platform.AppDirs
import java.io.File

/** A small log of what the disc code does (cache folder / disc.log), so problems with a real drive can be diagnosed. */
object DiscLog {
    val file: File by lazy { File(AppDirs.cacheDir, "disc.log").also { it.parentFile?.mkdirs() } }
    @Volatile var last: String = ""

    /** Like [log] but does not become the "last problem" shown on the screen: for the normal flow of commands. */
    fun trace(message: String) = write(message)

    private var lastRepeated: String? = null

    /** Like [trace], but a line identical to the one before is not written again (polling the same disc over and over). */
    fun traceChanged(message: String) {
        if (message == lastRepeated) return
        lastRepeated = message
        write(message)
    }

    /** The end of the log plus a few lines about the machine, for pasting into a bug report. */
    fun diagnostics(lines: Int = 160): String {
        val tail = try { file.readLines().takeLast(lines).joinToString("\n") } catch (_: Exception) { "(no log)" }
        return "FeedLauncher disc log\nOS: ${System.getProperty("os.name")} ${System.getProperty("os.version")}\n$tail"
    }

    fun log(message: String) {
        last = message
        write(message)
    }

    private fun write(message: String) {
        try {
            if (file.length() > 200_000) file.writeText("")
            file.appendText("${java.time.LocalTime.now().withNano(0)} $message\n")
        } catch (_: Exception) {
        }
        System.err.println("[disc] $message")
    }
}
