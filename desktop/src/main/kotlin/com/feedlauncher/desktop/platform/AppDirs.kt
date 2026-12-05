package com.feedlauncher.desktop.platform

import java.io.File

/**
 * Locations for the desktop app's data (SQLite DB, prefs, wallpaper) and cache: XDG folders on Linux,
 * %APPDATA% / %LOCALAPPDATA% on Windows.
 */
object AppDirs {
    private fun env(name: String): String? = System.getenv(name)?.takeIf { it.isNotBlank() }

    val dataDir: File by lazy {
        val base = if (Os.isWindows) {
            env("APPDATA") ?: (Os.home + "\\AppData\\Roaming")
        } else {
            env("XDG_DATA_HOME") ?: (Os.home + "/.local/share")
        }
        File(base, if (Os.isWindows) "FeedLauncher" else "feedlauncher").also { it.mkdirs() }
    }
    val cacheDir: File by lazy {
        val base = if (Os.isWindows) {
            env("LOCALAPPDATA") ?: (Os.home + "\\AppData\\Local")
        } else {
            env("XDG_CACHE_HOME") ?: (Os.home + "/.cache")
        }
        File(base, if (Os.isWindows) "FeedLauncher\\Cache" else "feedlauncher").also { it.mkdirs() }
    }
}
