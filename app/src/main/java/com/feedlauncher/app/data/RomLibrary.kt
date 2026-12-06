package com.feedlauncher.app.data

import android.content.Context
import java.io.File

/** A console whose ROMs the Games tab can list and launch. */
class RomConsole(
    val id: String,
    val label: String,
    /** Short tag shown on tiles that have no cover art. */
    val short: String,
    /** Lower-case folder names that mark this console's ROM folder (e.g. "snes", "superfamicom"). */
    val folders: Set<String>,
    /** Every file extension accepted inside this console's folder. */
    val exts: Set<String>,
    /** Extensions that identify the console on their own (used for files outside a console folder). */
    val uniqueExts: Set<String>,
    /** libretro core name (without suffix) for RetroArch, null when RetroArch has no usable core. */
    val core: String?,
    /** System name in the libretro-thumbnails server, used for cover art. */
    val thumbSystem: String
)

class RomEntry(
    val path: String,
    /** File name without extension (also used to find cover art). */
    val fileName: String,
    val consoleId: String
) {
    /** Name for display: the file name without "(USA)" / "[!]" style tags. */
    val displayName: String = fileName
        .replace(Regex("\\s*[\\(\\[][^\\)\\]]*[\\)\\]]"), "")
        .replace('_', ' ')
        .trim()
        .ifBlank { fileName }
}

/** An emulator the user can pick for a console. Platform code knows how to start it (see PlatformRoms / DesktopRoms). */
class EmulatorDef(val id: String, val label: String, val consoles: Set<String>)

object RomConsoles {
    private val archives = setOf("zip", "7z")
    private val discs = setOf("iso", "chd", "cue", "m3u", "img", "cso", "pbp")

    val all: List<RomConsole> = listOf(
        RomConsole("nes", "Nintendo NES", "NES", setOf("nes", "famicom", "fc"),
            setOf("nes", "fds", "unf", "unif") + archives, setOf("nes", "fds", "unf", "unif"),
            "fceumm", "Nintendo - Nintendo Entertainment System"),
        RomConsole("snes", "Super Nintendo", "SNES", setOf("snes", "sfc", "superfamicom", "super nintendo"),
            setOf("sfc", "smc", "swc", "fig") + archives, setOf("sfc", "smc", "swc", "fig"),
            "snes9x", "Nintendo - Super Nintendo Entertainment System"),
        RomConsole("gb", "Game Boy", "GB", setOf("gb", "gameboy"),
            setOf("gb") + archives, setOf("gb"), "gambatte", "Nintendo - Game Boy"),
        RomConsole("gbc", "Game Boy Color", "GBC", setOf("gbc", "gameboycolor"),
            setOf("gbc") + archives, setOf("gbc"), "gambatte", "Nintendo - Game Boy Color"),
        RomConsole("gba", "Game Boy Advance", "GBA", setOf("gba", "gameboyadvance"),
            setOf("gba") + archives, setOf("gba"), "mgba", "Nintendo - Game Boy Advance"),
        RomConsole("n64", "Nintendo 64", "N64", setOf("n64"),
            setOf("n64", "z64", "v64") + archives, setOf("n64", "z64", "v64"),
            "mupen64plus_next", "Nintendo - Nintendo 64"),
        RomConsole("nds", "Nintendo DS", "NDS", setOf("nds", "ds"),
            setOf("nds") + archives, setOf("nds"), "melonds", "Nintendo - Nintendo DS"),
        RomConsole("3ds", "Nintendo 3DS", "3DS", setOf("3ds", "n3ds"),
            setOf("3ds", "cci", "cxi", "3dsx"), setOf("3ds", "cci", "cxi", "3dsx"),
            null, "Nintendo - Nintendo 3DS"),
        RomConsole("gc", "GameCube", "GC", setOf("gc", "gamecube", "ngc"),
            setOf("gcm", "gcz", "rvz", "ciso", "iso"), setOf("gcm", "gcz", "ciso"),
            null, "Nintendo - GameCube"),
        RomConsole("wii", "Nintendo Wii", "Wii", setOf("wii"),
            setOf("wbfs", "wad", "wia", "rvz", "iso"), setOf("wbfs", "wad", "wia"),
            null, "Nintendo - Wii"),
        RomConsole("switch", "Nintendo Switch", "NSW", setOf("switch", "nsw"),
            setOf("nsp", "xci", "nca"), setOf("nsp", "xci", "nca"),
            null, "Nintendo - Switch"),
        RomConsole("genesis", "Sega Genesis / Mega Drive", "MD", setOf("genesis", "megadrive", "md", "mastersystem-md"),
            setOf("md", "gen", "smd", "32x") + archives, setOf("md", "gen", "smd", "32x"),
            "genesis_plus_gx", "Sega - Mega Drive - Genesis"),
        RomConsole("sms", "Sega Master System", "SMS", setOf("mastersystem", "sms"),
            setOf("sms") + archives, setOf("sms"), "genesis_plus_gx", "Sega - Master System - Mark III"),
        RomConsole("gg", "Sega Game Gear", "GG", setOf("gamegear", "gg"),
            setOf("gg") + archives, setOf("gg"), "genesis_plus_gx", "Sega - Game Gear"),
        RomConsole("dreamcast", "Sega Dreamcast", "DC", setOf("dreamcast", "dc"),
            setOf("cdi", "gdi", "chd", "cue"), setOf("cdi", "gdi"), "flycast", "Sega - Dreamcast"),
        RomConsole("psx", "PlayStation", "PS1", setOf("psx", "ps1", "playstation", "psone"),
            setOf("cue", "chd", "pbp", "m3u", "iso", "img"), setOf("pbp", "m3u"),
            "pcsx_rearmed", "Sony - PlayStation"),
        RomConsole("ps2", "PlayStation 2", "PS2", setOf("ps2", "playstation2"),
            setOf("iso", "chd", "cso", "bin", "cue"), emptySet(),
            null, "Sony - PlayStation 2"),
        RomConsole("psp", "PlayStation Portable", "PSP", setOf("psp"),
            setOf("iso", "cso", "pbp", "chd"), setOf("cso"), "ppsspp", "Sony - PlayStation Portable"),
        RomConsole("pce", "PC Engine", "PCE", setOf("pce", "pcengine", "tg16", "turbografx16"),
            setOf("pce", "sgx") + archives, setOf("pce", "sgx"),
            "mednafen_pce_fast", "NEC - PC Engine - TurboGrafx 16"),
        RomConsole("atari2600", "Atari 2600", "2600", setOf("atari2600", "a2600"),
            setOf("a26") + archives, setOf("a26"), "stella", "Atari - 2600"),
        RomConsole("arcade", "Arcade", "ARC", setOf("arcade", "mame", "fbneo", "neogeo", "fba"),
            archives, emptySet(), "fbneo", "FBNeo - Arcade Games")
    )

    val byId: Map<String, RomConsole> = all.associateBy { it.id }
    private val byFolder: Map<String, RomConsole> = all.flatMap { c -> c.folders.map { it to c } }.toMap()
    private val byUniqueExt: Map<String, RomConsole> = all.flatMap { c -> c.uniqueExts.map { it to c } }.toMap()

    fun forFolder(name: String): RomConsole? = byFolder[name.lowercase()]
    fun forUniqueExtension(ext: String): RomConsole? = byUniqueExt[ext.lowercase()]
}

/** Emulators the app knows (platform code supplies the launching part); the same ids are used on Android and desktop. */
object RomEmulators {
    val base: List<EmulatorDef> = listOf(
        EmulatorDef("retroarch", "RetroArch", RomConsoles.all.filter { it.core != null }.map { it.id }.toSet()),
        EmulatorDef("dolphin", "Dolphin", setOf("gc", "wii")),
        EmulatorDef("pcsx2", "NetherSX2 / PCSX2", setOf("ps2")),
        EmulatorDef("azahar", "Azahar / Citra", setOf("3ds")),
        EmulatorDef("eden", "Eden / Yuzu", setOf("switch")),
        EmulatorDef("ppsspp", "PPSSPP", setOf("psp")),
        EmulatorDef("duckstation", "DuckStation", setOf("psx")),
        EmulatorDef("flycast", "Flycast", setOf("dreamcast")),
        EmulatorDef("melonds", "melonDS", setOf("nds"))
    )

    /** All emulators that can run [consoleId], including the platform's extra choices. */
    fun forConsole(consoleId: String): List<EmulatorDef> =
        (base + platformExtraEmulators()).filter { consoleId in it.consoles }

    fun default(consoleId: String): String =
        if (RomConsoles.byId[consoleId]?.core != null) "retroarch" else forConsole(consoleId).firstOrNull()?.id ?: "retroarch"
}

/** User choices for ROMs: the folder and the emulator per console. */
object RomSettings {
    private fun prefs(context: Context) = context.getSharedPreferences("rom_settings", Context.MODE_PRIVATE)

    fun folder(context: Context): String =
        prefs(context).getString("folder", null)
            ?: defaultRomFolder().takeIf { File(it).isDirectory }.orEmpty()

    fun setFolder(context: Context, path: String) {
        prefs(context).edit().putString("folder", path.trim()).apply()
    }

    private fun logoPrefs(context: Context) = context.getSharedPreferences("rom_logos", Context.MODE_PRIVATE)

    /** A logo (URL or image path) the user picked for a ROM file name, or null. */
    fun logoOverride(context: Context, fileName: String): String? = logoPrefs(context).getString(fileName, null)

    fun setLogoOverride(context: Context, fileName: String, logo: String?) {
        logoPrefs(context).edit().apply { if (logo.isNullOrBlank()) remove(fileName) else putString(fileName, logo.trim()) }.apply()
    }

    /** SteamGridDB API key (optional): used to look up a game logo when the libretro thumbnails have none. */
    fun steamGridDbKey(context: Context): String = prefs(context).getString("sgdb_key", null).orEmpty()

    fun setSteamGridDbKey(context: Context, key: String) {
        prefs(context).edit().putString("sgdb_key", key.trim()).apply()
    }

    /** TheGamesDB API key (optional): box art / logos for consoles the libretro thumbnails do not cover (Switch). */
    fun theGamesDbKey(context: Context): String = prefs(context).getString("tgdb_key", null).orEmpty()

    fun setTheGamesDbKey(context: Context, key: String) {
        prefs(context).edit().putString("tgdb_key", key.trim()).apply()
    }

    fun emulatorFor(context: Context, consoleId: String): String {
        val saved = prefs(context).getString("emu_$consoleId", null)
        return saved?.takeIf { id -> RomEmulators.forConsole(consoleId).any { it.id == id } }
            ?: RomEmulators.default(consoleId)
    }

    fun setEmulator(context: Context, consoleId: String, emulatorId: String) {
        prefs(context).edit().putString("emu_$consoleId", emulatorId).apply()
    }

    /** Desktop "custom command" per console; {rom} is replaced by the ROM path. */
    fun customCommand(context: Context, consoleId: String): String =
        prefs(context).getString("cmd_$consoleId", null).orEmpty()

    fun setCustomCommand(context: Context, consoleId: String, command: String) {
        prefs(context).edit().putString("cmd_$consoleId", command).apply()
    }
}

private const val MAX_DEPTH = 4

/**
 * Scans [root] for ROMs. A sub folder named like a console ("snes", "gba", "ps2"...) decides the console of everything
 * inside it; files elsewhere are recognised by their (unambiguous) extension.
 */
fun scanRoms(root: File): List<RomEntry> {
    if (!root.isDirectory) return emptyList()
    val found = linkedMapOf<String, RomEntry>()

    fun walk(dir: File, console: RomConsole?, depth: Int) {
        val children = try { dir.listFiles() } catch (_: Exception) { null } ?: return
        for (f in children) {
            if (f.name.startsWith(".")) continue
            if (f.isDirectory) {
                if (depth < MAX_DEPTH) walk(f, RomConsoles.forFolder(f.name) ?: console, depth + 1)
                continue
            }
            val ext = f.extension.lowercase()
            val c = if (console != null) console.takeIf { ext in it.exts } else RomConsoles.forUniqueExtension(ext)
            if (c != null) found.putIfAbsent(f.absolutePath, RomEntry(f.absolutePath, f.nameWithoutExtension, c.id))
        }
    }
    walk(root, null, 0)
    return found.values.sortedWith(compareBy({ RomConsoles.all.indexOfFirst { c -> c.id == it.consoleId } }, { it.displayName.lowercase() }))
}
