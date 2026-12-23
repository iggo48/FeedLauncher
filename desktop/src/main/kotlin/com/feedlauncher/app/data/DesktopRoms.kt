package com.feedlauncher.app.data

import android.content.Context
import com.feedlauncher.app.R
import com.feedlauncher.desktop.platform.Os
import java.io.File
import java.util.concurrent.TimeUnit

// Desktop: ROMs are started with the emulator's command line (native install first, then Flatpak).

private const val CUSTOM = "custom"

internal fun platformExtraEmulators(): List<EmulatorDef> =
    listOf(EmulatorDef(CUSTOM, "Custom command", RomConsoles.all.map { it.id }.toSet()))

internal fun defaultRomFolder(): String = File(System.getProperty("user.home"), "ROMs").path

/** One way to start an emulator; [flatpakApp] is set for Flatpak commands, which are only tried if that app is installed. */
private class Launch(val args: List<String>, val flatpakApp: String? = null)

private fun flatpakInstalled(app: String): Boolean = !Os.isWindows && try {
    val p = ProcessBuilder("flatpak", "info", app).redirectErrorStream(true)
        .redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
    p.waitFor(5, TimeUnit.SECONDS) && p.exitValue() == 0
} catch (_: Exception) {
    false
}

private fun nativeInstalled(exe: String): Boolean =
    File(exe).isFile || Os.findExecutable(listOf(exe)) != null

internal fun isEmulatorInstalled(context: Context, emulatorId: String): Boolean =
    emulatorId == CUSTOM || commandsFor(emulatorId, "", null).any {
        if (it.flatpakApp != null) flatpakInstalled(it.flatpakApp) else nativeInstalled(it.args.first())
    }

/** RetroArch's folder on Windows (portable install next to its exe, or the Program Files / AppData default). */
private fun retroArchDirs(): List<File> {
    val exe = Os.findExecutable(listOf("retroarch"), listOf("RetroArch-Win64", "RetroArch", "RetroArch-Win32"))
    return listOfNotNull(
        exe?.parentFile,
        System.getenv("APPDATA")?.let { File(it, "RetroArch") }
    )
}

private fun libretroCoreFile(core: String): File? {
    val home = System.getProperty("user.home")
    if (Os.isWindows) {
        return retroArchDirs().map { File(it, "cores/${core}_libretro.dll") }.firstOrNull { it.isFile }
    }
    val dirs = listOf(
        "$home/.config/retroarch/cores",
        "$home/.var/app/org.libretro.RetroArch/config/retroarch/cores",
        "/usr/lib/libretro", "/usr/lib64/libretro", "/usr/lib/x86_64-linux-gnu/libretro",
        "/usr/lib/retroarch/cores", "/usr/local/lib/libretro"
    )
    return dirs.map { File(it, "${core}_libretro.so") }.firstOrNull { it.isFile }
}

/** Native launch commands: every name is tried (PATH first, then the Windows install folders in [dirs]). */
private fun nat(names: List<String>, dirs: List<String>, vararg args: String): List<Launch> =
    names.map { name ->
        val exe = Os.findExecutable(listOf(name), dirs)?.path ?: name
        Launch(listOf(exe) + args)
    }

private fun flat(app: String, vararg args: String): List<Launch> =
    if (Os.isWindows) emptyList() else listOf(Launch(listOf("flatpak", "run", app) + args, app))

/** Programs the user pointed at (the emulator's executable), one per emulator id; they are tried before anything found by name. */
object EmulatorPaths {
    private val file get() = File(com.feedlauncher.desktop.platform.AppDirs.dataDir, "emulator-paths.properties")
    private val props = java.util.Properties().also { p -> try { if (file.isFile) file.inputStream().use { p.load(it) } } catch (_: Exception) {} }

    @Synchronized fun get(emulatorId: String): String = props.getProperty(emulatorId).orEmpty()

    @Synchronized fun set(emulatorId: String, path: String?) {
        if (path.isNullOrBlank()) props.remove(emulatorId) else props.setProperty(emulatorId, path.trim())
        try { file.outputStream().use { props.store(it, "emulator programs chosen by the user") } } catch (_: Exception) {}
    }
}

private fun commandsFor(emulatorId: String, rom: String, core: String?): List<Launch> {
    val found = commandsForAuto(emulatorId, rom, core)
    val own = EmulatorPaths.get(emulatorId).takeIf { it.isNotBlank() && File(it).isFile } ?: return found
    // the chosen program replaces the executable of the first native way of starting the emulator
    val template = found.firstOrNull { it.flatpakApp == null } ?: return found
    return listOf(Launch(listOf(own) + template.args.drop(1))) + found
}

private fun commandsForAuto(emulatorId: String, rom: String, core: String?): List<Launch> = when (emulatorId) {
    "retroarch" -> {
        val so = core?.let { libretroCoreFile(it) }?.path ?: "${core}_libretro"
        nat(listOf("retroarch"), listOf("RetroArch-Win64", "RetroArch", "RetroArch-Win32"), "-L", so, rom) +
            flat("org.libretro.RetroArch", "-L", so, rom)
    }
    "dolphin" -> nat(listOf("dolphin-emu", "Dolphin"), listOf("Dolphin-x64", "Dolphin", "Dolphin Emulator"), "-b", "-e", rom) +
        flat("org.DolphinEmu.dolphin-emu", "-b", "-e", rom)
    "pcsx2" -> {
        // a disc drive (F: / F:\\ / \\.\F: / /dev/sr0) is a source of its own for PCSX2 (-disc, in the form of its drive list: F:\\, which PCSX2 turns into \\.\F: itself); a file is the boot path
        val bare = rom.removePrefix("\\\\.\\")   // \\.\F: -> F:
        val drive = bare.takeIf { Regex("""^[A-Za-z]:\\?$""").matches(it) }?.take(2)?.plus("\\") ?: rom.takeIf { it.startsWith("/dev/") }
        val args = if (drive != null) arrayOf("-batch", "-disc", drive) else arrayOf("-batch", "--", rom)
        nat(listOf("pcsx2-qt", "pcsx2"), listOf("PCSX2", "PCSX2 Nightly", "PCSX2-Qt"), *args) + flat("net.pcsx2.PCSX2", *args)
    }
    "azahar" -> nat(listOf("azahar", "lime3ds"), listOf("Azahar", "Lime3DS"), rom) +
        flat("org.azahar_emu.azahar", rom)
    "eden" -> nat(listOf("eden", "yuzu", "Ryujinx"), listOf("Eden", "yuzu", "Ryujinx"), "-g", rom) +
        flat("dev.eden_emu.eden", "-g", rom)
    "ppsspp" -> nat(listOf("PPSSPPSDL", "ppsspp", "PPSSPPWindows64", "PPSSPPWindows"), listOf("PPSSPP"), rom) +
        flat("org.ppsspp.PPSSPP", rom)
    "duckstation" -> nat(
        listOf("duckstation-qt", "duckstation-qt-x64-ReleaseLTCG", "duckstation-nogui-x64-ReleaseLTCG"),
        listOf("DuckStation"), "-batch", "--", rom
    ) + flat("org.duckstation.DuckStation", "-batch", "--", rom)
    "flycast" -> nat(listOf("flycast"), listOf("Flycast"), rom) + flat("org.flycast.Flycast", rom)
    "melonds" -> nat(listOf("melonDS"), listOf("melonDS"), rom) + flat("net.kuribo64.melonDS", rom)
    else -> emptyList()
}

/** Splits a command line on spaces, keeping quoted parts together. */
private fun splitCommand(text: String): List<String> =
    Regex("\"([^\"]*)\"|'([^']*)'|(\\S+)").findAll(text).map { m ->
        m.groups[1]?.value ?: m.groups[2]?.value ?: m.groupValues[3]
    }.toList()

/** Starts [emulatorId] on [target] (an image file or a disc drive). Returns the running process, or null when no way of starting it worked. */
internal fun startEmulator(emulatorId: String, target: String): Process? {
    for (c in commandsFor(emulatorId, target, null)) {
        if (c.flatpakApp != null && !flatpakInstalled(c.flatpakApp)) continue
        try {
            val p = ProcessBuilder(c.args).redirectErrorStream(true).start()
            com.feedlauncher.desktop.disc.DiscLog.log("emulator command: " + c.args.joinToString(" ") { if (' ' in it) "\"$it\"" else it })
            // what the emulator says goes to the disc log (an error that shows nowhere else), and the pipe is kept drained
            Thread {
                try {
                    var n = 0
                    p.inputStream.bufferedReader().forEachLine { line ->
                        if (n++ < 80 && line.isNotBlank()) com.feedlauncher.desktop.disc.DiscLog.trace("emulator: " + line.take(300))
                    }
                    com.feedlauncher.desktop.disc.DiscLog.trace("emulator ended with code " + p.waitFor())
                } catch (_: Exception) {}
            }.apply { isDaemon = true; start() }
            return p
        } catch (_: Exception) {
            // not installed under this name: try the next way
        }
    }
    return null
}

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
            val p = ProcessBuilder(c.args).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            com.feedlauncher.app.ui.screens.DesktopWindowState.suspendTopmostFor(p)
            return null
        } catch (_: Exception) {
            // not installed under this name: try the next way
        }
    }
    return context.getString(R.string.roms_err_not_installed, label)
}
