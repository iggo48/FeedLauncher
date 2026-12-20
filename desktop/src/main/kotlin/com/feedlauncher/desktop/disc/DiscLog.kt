package com.feedlauncher.desktop.disc

import com.feedlauncher.desktop.platform.AppDirs
import java.io.File

/** A small log of what the disc code does (cache folder / disc.log), so problems with a real drive can be diagnosed. */
object DiscLog {
    val file: File by lazy { File(AppDirs.cacheDir, "disc.log").also { it.parentFile?.mkdirs() } }
    @Volatile var last: String = ""

    fun log(message: String) {
        last = message
        try {
            if (file.length() > 200_000) file.writeText("")
            file.appendText("${java.time.LocalTime.now().withNano(0)} $message\n")
        } catch (_: Exception) {
        }
        System.err.println("[disc] $message")
    }
}
