package com.feedlauncher.app.data

import android.content.Context
import com.feedlauncher.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator
import java.util.Locale

// Desktop: the Games tab lists the games installed through Steam (read straight from the Steam library files).
// The Android build has its own implementation of these declarations (installed apps classified as games).

internal val GamesEmptyHintRes = R.string.games_empty_desktop

private val HIDDEN_STEAM_APP_IDS = setOf("228980") // Steamworks Common Redistributables
private val HIDDEN_NAME_PREFIXES = listOf("Proton", "Steam Linux Runtime", "Steamworks Common", "SteamVR")

/** Possible Steam installation roots (native, legacy symlink and Flatpak). */
internal fun steamRoots(): List<File> {
    val home = System.getProperty("user.home")
    val xdg = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
    return listOfNotNull(
        xdg?.let { File(it, "Steam") },
        File(home, ".local/share/Steam"),
        File(home, ".steam/steam"),
        File(home, ".var/app/com.valvesoftware.Steam/.local/share/Steam")
    ).filter { File(it, "steamapps").isDirectory }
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

/** Best square-ish artwork available locally in Steam's library cache, if any. */
internal fun localSteamArt(root: File, appId: String): File? {
    val cache = File(root, "appcache/librarycache")
    // Older layout: flat files named <appid>_<type>.jpg
    listOf("${appId}_icon.jpg", "${appId}_library_600x900.jpg", "${appId}_header.jpg")
        .map { File(cache, it) }
        .firstOrNull { it.isFile && it.length() > 1000 }
        ?.let { return it }
    // Newer layout: a folder per app; the hash-named .jpg is the game's icon, plus library_600x900.jpg / header.jpg
    val dir = File(cache, appId)
    if (dir.isDirectory) {
        val jpgs = dir.walkTopDown().filter { it.isFile && it.extension.equals("jpg", true) && it.length() > 1000 }.toList()
        jpgs.firstOrNull { Regex("[0-9a-f]{40}\\.jpg", RegexOption.IGNORE_CASE).matches(it.name) }?.let { return it }
        jpgs.firstOrNull { it.name.equals("library_600x900.jpg", true) }?.let { return it }
        jpgs.firstOrNull { it.name.equals("header.jpg", true) }?.let { return it }
        jpgs.firstOrNull()?.let { return it }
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
                val art = localSteamArt(root, appId)
                val source = art?.absolutePath
                    ?: "https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/library_600x900.jpg"
                games[appId] = GameEntry(id = appId, name = name, iconSource = source, launchTarget = appId)
            }
        }
    }
    val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
    games.values.sortedWith { a, b -> collator.compare(a.name, b.name) }
}

fun launchGame(context: Context, game: GameEntry) {
    val url = "steam://rungameid/${game.launchTarget}"
    val commands = listOf(listOf("xdg-open", url), listOf("steam", url))
    for (cmd in commands) {
        try {
            ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            return
        } catch (_: Exception) {
        }
    }
}
