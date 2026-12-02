package com.feedlauncher.desktop.platform

import java.io.File

/** XDG-style locations for the desktop app's data (SQLite DB, prefs, wallpaper) and cache. */
object AppDirs {
    val dataDir: File by lazy {
        val base = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
            ?: (System.getProperty("user.home") + "/.local/share")
        File(base, "feedlauncher").also { it.mkdirs() }
    }
    val cacheDir: File by lazy {
        val base = System.getenv("XDG_CACHE_HOME")?.takeIf { it.isNotBlank() }
            ?: (System.getProperty("user.home") + "/.cache")
        File(base, "feedlauncher").also { it.mkdirs() }
    }
}
