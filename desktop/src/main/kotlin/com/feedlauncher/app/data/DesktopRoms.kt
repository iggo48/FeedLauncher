package com.feedlauncher.app.data

import android.content.Context
import com.feedlauncher.app.R
import java.io.File
import java.util.concurrent.TimeUnit

// Desktop: ROMs are started with the emulator's command line (native install first, then Flatpak).

private const val CUSTOM = "custom"

internal fun platformExtraEmulators(): List<EmulatorDef> =
    listOf(EmulatorDef(CUSTOM, "Custom command", RomConsoles.all.map { it.id }.toSet()))

internal fun defaultRomFolder(): String = File(System.getProperty("user.home"), "ROMs").path

/** One way to start an emulator; [flatpakApp] is set for Flatpak commands, which are only tried if that app is installed. */
private class Launch(val args: List<String>, val flatpakApp: String? = null)

private fun flatpakInstalled(app: String): Boolean = try {
    val p = ProcessBuilder("flatpak", "info", app).redirectErrorStream(true)
        .redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
    p.waitFor(5, TimeUnit.SECONDS) && p.exitValue() == 0
} catch (_: Exception) {
    false
}

private fun onPath(exe: String): Boolean =
    System.getenv("PATH").orEmpty().split(File.pathSeparator).any { File(it, exe).canExecute() }

internal fun isEmulatorInstalled(context: Context, emulatorId: String): Boolean =
    emulatorId == CUSTOM || commandsFor(emulatorId, "", null).any {
        if (it.flatpakApp != null) flatpakInstalled(it.flatpakApp) else onPath(it.args.first())
    }

private fun libretroCoreFile(core: String): File? {
    val home = System.getProperty("user.home")
    val dirs = listOf(
        "$home/.config/retroarch/cores",
        "$home/.var/app/org.libretro.RetroArch/config/retroarch/cores",
        "/usr/lib/libretro", "/usr/lib64/libretro", "/usr/lib/x86_64-linux-gnu/libretro",
        "/usr/lib/retroarch/cores", "/usr/local/lib/libretro"
    )
    return dirs.map { File(it, "${core}_libretro.so") }.firstOrNull { it.isFile }
}

private fun commandsFor(emulatorId: String, rom: String, core: String?): List<Launch> = when (emulatorId) {
    "retroarch" -> {
        val so = core?.let { libretroCoreFile(it) }?.path ?: "${core}_libretro"
        listOf(
            Launch(listOf("retroarch", "-L", so, rom)),
            Launch(listOf("flatpak", "run", "org.libretro.RetroArch", "-L", so, rom), "org.libretro.RetroArch")
        )
    }
    "dolphin" -> listOf(
        Launch(listOf("dolphin-emu", "-b", "-e", rom)),
        Launch(listOf("flatpak", "run", "org.DolphinEmu.dolphin-emu", "-b", "-e", rom), "org.DolphinEmu.dolphin-emu")
    )
    "pcsx2" -> listOf(
        Launch(listOf("pcsx2-qt", "-batch", "--", rom)),
        Launch(listOf("pcsx2", "-batch", "--", rom)),
        Launch(listOf("flatpak", "run", "net.pcsx2.PCSX2", "-batch", "--", rom), "net.pcsx2.PCSX2")
    )
    "azahar" -> listOf(
        Launch(listOf("azahar", rom)),
        Launch(listOf("lime3ds", rom)),
        Launch(listOf("flatpak", "run", "org.azahar_emu.azahar", rom), "org.azahar_emu.azahar")
    )
    "eden" -> listOf(
        Launch(listOf("eden", "-g", rom)),
        Launch(listOf("yuzu", "-g", rom)),
        Launch(listOf("Ryujinx", rom)),
        Launch(listOf("flatpak", "run", "dev.eden_emu.eden", "-g", rom), "dev.eden_emu.eden")
    )
    "ppsspp" -> listOf(
        Launch(listOf("PPSSPPSDL", rom)),
        Launch(listOf("ppsspp", rom)),
        Launch(listOf("flatpak", "run", "org.ppsspp.PPSSPP", rom), "org.ppsspp.PPSSPP")
    )
    "duckstation" -> listOf(
        Launch(listOf("duckstation-qt", "-batch", "--", rom)),
        Launch(listOf("flatpak", "run", "org.duckstation.DuckStation", "-batch", "--", rom), "org.duckstation.DuckStation")
    )
    "flycast" -> listOf(
        Launch(listOf("flycast", rom)),
        Launch(listOf("flatpak", "run", "org.flycast.Flycast", rom), "org.flycast.Flycast")
    )
    "melonds" -> listOf(
        Launch(listOf("melonDS", rom)),
        Launch(listOf("flatpak", "run", "net.kuribo64.melonDS", rom), "net.kuribo64.melonDS")
    )
    else -> emptyList()
}

/** Splits a command line on spaces, keeping quoted parts together. */
private fun splitCommand(text: String): List<String> =
    Regex("\"([^\"]*)\"|'([^']*)'|(\\S+)").findAll(text).map { m ->
        m.groups[1]?.value ?: m.groups[2]?.value ?: m.groupValues[3]
    }.toList()

/** Starts [rom] in the emulator chosen for its console. Returns an error message, or null on success. */
internal fun launchRom(context: Context, rom: RomEntry): String? {
    if (!File(rom.path).isFile) return context.getString(R.string.roms_err_missing_file)
    val console = RomConsoles.byId[rom.consoleId]
    val emulatorId = RomSettings.emulatorFor(context, rom.consoleId)
    val label = RomEmulators.forConsole(rom.consoleId).firstOrNull { it.id == emulatorId }?.label ?: emulatorId

    val candidates: List<Launch> = if (emulatorId == CUSTOM) {
        val template = RomSettings.customCommand(context, rom.consoleId).trim()
        if (template.isBlank()) return context.getString(R.string.roms_err_no_command)
        val parts = splitCommand(template).map { it.replace("{rom}", rom.path) }
        val args = if (template.contains("{rom}")) parts else parts + rom.path
        listOf(Launch(args))
    } else {
        if (emulatorId == "retroarch") {
            val core = console?.core ?: return context.getString(R.string.roms_err_no_core, label)
            if (libretroCoreFile(core) == null) return context.getString(R.string.roms_err_core_missing, core)
        }
        commandsFor(emulatorId, rom.path, console?.core)
    }

    for (c in candidates) {
        if (c.flatpakApp != null && !flatpakInstalled(c.flatpakApp)) continue
        try {
            ProcessBuilder(c.args).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            return null
        } catch (_: Exception) {
            // not installed under this name: try the next way
        }
    }
    return context.getString(R.string.roms_err_not_installed, label)
}
