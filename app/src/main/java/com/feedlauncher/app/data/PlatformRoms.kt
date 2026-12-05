package com.feedlauncher.app.data

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.core.content.FileProvider
import com.feedlauncher.app.R
import java.io.File

// Android: ROMs are started by handing the file to the chosen emulator app. Launch recipes (intent extras / classes) are
// best effort per emulator; "any app" lets Android's chooser pick one.

private const val ANY_APP = "any"

internal fun platformExtraEmulators(): List<EmulatorDef> =
    listOf(EmulatorDef(ANY_APP, "Android chooser", RomConsoles.all.map { it.id }.toSet()))

internal fun defaultRomFolder(): String = File(Environment.getExternalStorageDirectory(), "ROMs").path

/** Package names of an emulator's app (first installed one wins). */
private val EmulatorPackages = mapOf(
    "retroarch" to listOf("com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32"),
    "dolphin" to listOf("org.dolphinemu.dolphinemu", "org.dolphinemu.mmjr"),
    "pcsx2" to listOf("xyz.aethersx2.android"),
    "azahar" to listOf("org.azahar_emu.azahar", "io.github.lime3ds.android", "org.citra.citra_emu", "org.citra.emu"),
    "eden" to listOf("dev.eden.eden_emulator", "org.yuzu.yuzu_emu", "org.yuzu.yuzu_emu.ea"),
    "ppsspp" to listOf("org.ppsspp.ppsspp", "org.ppsspp.ppssppgold"),
    "duckstation" to listOf("com.github.stenzek.duckstation"),
    "flycast" to listOf("com.flycast.emulator"),
    "melonds" to listOf("me.magnum.melonds", "me.magnum.melonds.nightly")
)

private fun installedPackage(context: Context, emulatorId: String): String? =
    EmulatorPackages[emulatorId].orEmpty().firstOrNull { pkg ->
        try {
            context.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

internal fun isEmulatorInstalled(context: Context, emulatorId: String): Boolean =
    emulatorId == ANY_APP || installedPackage(context, emulatorId) != null

/** Starts [rom] in the emulator chosen for its console. Returns an error message, or null on success. */
internal fun launchRom(context: Context, rom: RomEntry): String? {
    val file = File(rom.path)
    if (!file.isFile) return context.getString(R.string.roms_err_missing_file)
    val console = RomConsoles.byId[rom.consoleId]
    val emulatorId = RomSettings.emulatorFor(context, rom.consoleId)
    val label = RomEmulators.forConsole(rom.consoleId).firstOrNull { it.id == emulatorId }?.label ?: emulatorId

    val intent: Intent = if (emulatorId == ANY_APP) {
        Intent.createChooser(viewIntent(context, file, null), label)
    } else {
        val pkg = installedPackage(context, emulatorId)
            ?: return context.getString(R.string.roms_err_not_installed, label)
        when (emulatorId) {
            "retroarch" -> {
                val core = console?.core ?: return context.getString(R.string.roms_err_no_core, label)
                Intent(Intent.ACTION_MAIN).apply {
                    component = ComponentName(pkg, "com.retroarch.browser.retroactivity.RetroActivityFuture")
                    putExtra("ROM", file.absolutePath)
                    putExtra("LIBRETRO", "/data/data/$pkg/cores/${core}_libretro_android.so")
                    putExtra("CONFIGFILE", "${Environment.getExternalStorageDirectory()}/Android/data/$pkg/files/retroarch.cfg")
                    putExtra("QUITFOCUS", "")
                }
            }
            "dolphin" -> viewIntent(context, file, pkg).apply {
                component = ComponentName(pkg, "org.dolphinemu.dolphinemu.ui.main.MainActivity")
                putExtra("AutoStartFile", file.absolutePath)
            }
            "pcsx2" -> Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName(pkg, "xyz.aethersx2.android.EmulationActivity")
                putExtra("bootPath", file.absolutePath)
            }
            else -> viewIntent(context, file, pkg)
        }
    }
    return try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        null
    } catch (_: ActivityNotFoundException) {
        context.getString(R.string.roms_err_launch, label)
    } catch (_: Exception) {
        context.getString(R.string.roms_err_launch, label)
    }
}

private fun viewIntent(context: Context, file: File, pkg: String?): Intent {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.romprovider", file)
    return Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/octet-stream")
        pkg?.let { setPackage(it) }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
