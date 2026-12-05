package com.feedlauncher.desktop.platform

import java.io.File

/** Small OS helpers for the platform-specific parts of the desktop app (Linux and Windows). */
object Os {
    val isWindows: Boolean = System.getProperty("os.name").orEmpty().lowercase().contains("win")

    private fun env(name: String): String? = System.getenv(name)?.takeIf { it.isNotBlank() }

    /** %USERPROFILE% / home folder. */
    val home: String get() = System.getProperty("user.home")

    /** Program Files folders that exist on this machine (Windows). */
    fun programDirs(): List<File> =
        listOfNotNull(env("ProgramFiles"), env("ProgramFiles(x86)"), env("ProgramW6432"), env("LOCALAPPDATA")?.let { "$it\\Programs" })
            .distinct().map { File(it) }.filter { it.isDirectory }

    /**
     * Finds an executable: first on the PATH, then in [dirs] (relative sub folders of the Program Files folders on
     * Windows, absolute folders otherwise). [names] are tried in order (".exe" is added on Windows).
     */
    fun findExecutable(names: List<String>, dirs: List<String> = emptyList()): File? {
        val suffix = if (isWindows) ".exe" else ""
        val pathDirs = System.getenv("PATH").orEmpty().split(File.pathSeparator).filter { it.isNotBlank() }.map { File(it) }
        val extra = if (isWindows) dirs.flatMap { rel -> programDirs().map { File(it, rel) } } else dirs.map { File(it) }
        for (name in names) {
            for (d in pathDirs + extra) {
                val f = File(d, name + suffix)
                if (f.isFile) return f
            }
        }
        return null
    }

    /** True when an mpv executable is available (otherwise podcasts use the built-in Java player). */
    fun hasMpv(): Boolean = mpv().let { it != "mpv" || findExecutable(listOf("mpv")) != null }

    /** mpv (podcasts, YouTube): PATH, or the usual Windows install folders. */
    fun mpv(): String = findExecutable(listOf("mpv"), listOf("mpv", "MPV Player", "scoop\\apps\\mpv\\current"))?.path
        ?: findExecutable(listOf("mpv"), listOf(home + "\\scoop\\apps\\mpv\\current"))?.path
        ?: "mpv"
}
