package com.feedlauncher.app.data

import android.content.Context
import com.feedlauncher.app.R
import com.feedlauncher.desktop.platform.Os
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator
import java.util.Locale

// Desktop: the Games tab lists the games installed through Steam (read straight from the Steam library files).
// The Android build has its own implementation of these declarations (installed apps classified as games).

internal val GamesEmptyHintRes = R.string.games_empty_desktop

/** Android lists installed games; desktop lists Steam games (shown with the Steam logo). */
internal const val GamesAreSteam = true

private val HIDDEN_STEAM_APP_IDS = setOf("228980") // Steamworks Common Redistributables
private val HIDDEN_NAME_PREFIXES = listOf("Proton", "Steam Linux Runtime", "Steamworks Common", "SteamVR")

/** Possible Steam installation roots (Linux: native, legacy symlink and Flatpak; Windows: registry and Program Files). */
internal fun steamRoots(): List<File> {
    val home = System.getProperty("user.home")
    if (Os.isWindows) {
        val fromRegistry = windowsSteamPath()
        val candidates = listOfNotNull(
            fromRegistry?.let { File(it) },
            System.getenv("ProgramFiles(x86)")?.let { File(it, "Steam") },
            System.getenv("ProgramFiles")?.let { File(it, "Steam") },
            File("C:\\Program Files (x86)\\Steam")
        )
        return candidates.distinct().filter { File(it, "steamapps").isDirectory }
    }
    val xdg = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
    return listOfNotNull(
        xdg?.let { File(it, "Steam") },
        File(home, ".local/share/Steam"),
        File(home, ".steam/steam"),
        File(home, ".var/app/com.valvesoftware.Steam/.local/share/Steam")
    ).filter { File(it, "steamapps").isDirectory }
}

/** Steam's install folder from the Windows registry (`reg query`), or null. */
private fun windowsSteamPath(): String? = try {
    val p = ProcessBuilder("reg", "query", "HKCU\\Software\\Valve\\Steam", "/v", "SteamPath")
        .redirectErrorStream(true).start()
    val out = p.inputStream.bufferedReader().readText()
    p.waitFor()
    Regex("SteamPath\\s+REG_SZ\\s+(.+)").find(out)?.groupValues?.get(1)?.trim()?.replace('/', '\\')
} catch (_: Exception) {
    null
}

internal fun libraryDirs(root: File): List<File> {
    val dirs = linkedSetOf(File(root, "steamapps"))
    val vdf = File(root, "steamapps/libraryfolders.vdf")
    if (vdf.isFile) {
        Regex("\"path\"\\s+\"([^\"]+)\"").findAll(vdf.readText()).forEach { m ->
            val lib = File(m.groupValues[1].replace("\\\\", "/"), "steamapps")
            if (lib.isDirectory) dirs.add(lib)
        }
    }
    return dirs.toList()
}

/** The game's cover (600x900 library art) from Steam's local library cache, if Steam has downloaded it. */
internal fun localSteamCover(root: File, appId: String): File? {
    val cache = File(root, "appcache/librarycache")
    // Older layout: flat files named <appid>_library_600x900.jpg
    File(cache, "${appId}_library_600x900.jpg").takeIf { it.isFile && it.length() > 1000 }?.let { return it }
    // Newer layout: a folder per app (artwork may sit in hash-named subfolders)
    val dir = File(cache, appId)
    if (dir.isDirectory) {
        dir.walkTopDown()
            .firstOrNull { it.isFile && it.name.equals("library_600x900.jpg", true) && it.length() > 1000 }
            ?.let { return it }
    }
    return null
}

/** The game's transparent logo from Steam's local library cache (shown over the blurred cover on hover), if present. */
internal fun localSteamLogo(root: File, appId: String): File? {
    val cache = File(root, "appcache/librarycache")
    File(cache, "${appId}_logo.png").takeIf { it.isFile && it.length() > 500 }?.let { return it }
    val dir = File(cache, appId)
    if (dir.isDirectory) {
        dir.walkTopDown()
            .firstOrNull { it.isFile && it.name.equals("logo.png", true) && it.length() > 500 }
            ?.let { return it }
    }
    return null
}

suspend fun loadInstalledGames(context: Context): List<GameEntry> = withContext(Dispatchers.IO) {
    val games = linkedMapOf<String, GameEntry>()
    for (root in steamRoots()) {
        for (lib in libraryDirs(root)) {
            val manifests = lib.listFiles { f -> f.isFile && f.name.startsWith("appmanifest_") && f.name.endsWith(".acf") }
                ?: continue
            for (mf in manifests) {
                val text = try { mf.readText() } catch (_: Exception) { continue }
                val appId = Regex("\"appid\"\\s+\"(\\d+)\"").find(text)?.groupValues?.get(1) ?: continue
                val name = Regex("\"name\"\\s+\"([^\"]+)\"").find(text)?.groupValues?.get(1)?.trim() ?: continue
                val flags = Regex("\"StateFlags\"\\s+\"(\\d+)\"").find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 4L
                if (flags and 4L == 0L) continue // not fully installed
                if (appId in HIDDEN_STEAM_APP_IDS || HIDDEN_NAME_PREFIXES.any { name.startsWith(it) }) continue
                if (games.containsKey(appId)) continue
                // Cover art: Steam's local cache first, otherwise fetched from Steam's CDN (and cached by the image loader)
                val source = localSteamCover(root, appId)?.absolutePath
                    ?: "https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/library_600x900.jpg"
                val logo = localSteamLogo(root, appId)?.absolutePath
                    ?: "https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/logo.png"
                games[appId] = GameEntry(id = appId, name = name, iconSource = source, logoSource = logo, launchTarget = appId)
            }
        }
    }
    val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
    games.values.sortedWith { a, b -> collator.compare(a.name, b.name) }
}

/** Desktop: a recomp is a program / script / AppImage, chosen with a file dialog. */
internal const val RecompTargetIsApp = false

internal fun installedAppChoices(context: Context): List<Pair<String, String>> = emptyList()

/** Starts a recomp (path of a program) in its own folder. Returns false when it could not be started. */
internal fun launchRecomp(context: Context, target: String): Boolean {
    val file = java.io.File(target)
    if (!file.isFile) return false
    val cmds = if (Os.isWindows) {
        if (file.extension.equals("exe", true)) listOf(listOf(file.absolutePath)) else listOf(listOf("cmd", "/c", "start", "", file.absolutePath))
    } else {
        file.setExecutable(true)
        listOf(listOf(file.absolutePath), listOf("xdg-open", file.absolutePath))
    }
    for (cmd in cmds) {
        try {
            val p = ProcessBuilder(cmd).directory(file.parentFile).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            com.feedlauncher.app.ui.screens.DesktopWindowState.suspendTopmostFor(p)
            return true
        } catch (_: Exception) {
        }
    }
    return false
}

fun launchGame(context: Context, game: GameEntry) {
    val url = "steam://rungameid/${game.launchTarget}"
    val commands = if (Os.isWindows) {
        listOf(listOf("rundll32", "url.dll,FileProtocolHandler", url), listOf("cmd", "/c", "start", "", url))
    } else {
        listOf(listOf("xdg-open", url), listOf("steam", url))
    }
    for (cmd in commands) {
        try {
            ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            // Steam starts the game itself: the launcher steps back until the focus returns to it
            com.feedlauncher.app.ui.screens.DesktopWindowState.suspendTopmost()
            return
        } catch (_: Exception) {
        }
    }
}
