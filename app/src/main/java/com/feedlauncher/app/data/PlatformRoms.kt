package com.feedlauncher.app.data

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StrictMode
import android.provider.DocumentsContract
import android.util.Log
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
    "flycast" to listOf("com.flycast.emulator", "com.flycast.emulator.debug", "com.reicast.emulator"),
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

    if (emulatorId == ANY_APP) {
        return startFirst(context, label, listOf(Intent.createChooser(viewIntent(context, file, null), label)))
    }
    val pkg = installedPackage(context, emulatorId) ?: return context.getString(R.string.roms_err_not_installed, label)
    val attempts: List<Intent> = when (emulatorId) {
        "retroarch" -> {
            val core = console?.core ?: return context.getString(R.string.roms_err_no_core, label)
            listOf(Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName(pkg, "com.retroarch.browser.retroactivity.RetroActivityFuture")
                putExtra("ROM", file.absolutePath)
                putExtra("LIBRETRO", "/data/data/$pkg/cores/${core}_libretro_android.so")
                putExtra("CONFIGFILE", "${Environment.getExternalStorageDirectory()}/Android/data/$pkg/files/retroarch.cfg")
                putExtra("QUITFOCUS", "")
            })
        }
        "dolphin" -> listOf(viewIntent(context, file, pkg).apply {
            component = ComponentName(pkg, "org.dolphinemu.dolphinemu.ui.main.MainActivity")
            putExtra("AutoStartFile", file.absolutePath)
        })
        "pcsx2" -> listOf(Intent(Intent.ACTION_MAIN).apply {
            component = ComponentName(pkg, "xyz.aethersx2.android.EmulationActivity")
            putExtra("bootPath", file.absolutePath)
        })
        // Flycast opens a game through its MainActivity with ACTION_VIEW, and reads files only through Android's storage access
        // (the folder added in its settings): a foreign content:// URI is "Invalid URI", a raw path "Cannot open CDI file".
        // So it gets the document URI of the system storage provider, as a file manager would hand it over. An activity that
        // starts cannot be retried, hence this order (plain paths / our own provider are only fallbacks). No URI grant flag on
        // the system URI: we hold no grant for it, and asking the system to pass one on throws a SecurityException; Flycast uses
        // its own permission for that folder.
        "flycast" -> {
            val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.romprovider", file)
            listOfNotNull(
                storageDocumentUri(context, file)?.let { flycastIntent(pkg, it, null, grant = false) },
                flycastIntent(pkg, Uri.parse(file.absolutePath), null, grant = false),
                flycastIntent(pkg, contentUri, null, grant = true)
            )
        }
        else -> listOf(
            viewIntent(context, file, pkg),
            viewIntent(context, file, pkg, mime = null),
            Intent(Intent.ACTION_VIEW).apply { setPackage(pkg); data = Uri.fromFile(file) }
        )
    }
    return startFirst(context, label, attempts)
}

/** Tries each intent in turn until one starts; returns an error message when all of them fail. */
private fun startFirst(context: Context, label: String, attempts: List<Intent>): String? {
    // Plain file:// URIs are rejected by default for apps targeting N+; relax that while launching a ROM.
    relaxFileUriExposure()
    for (intent in attempts) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return null
        } catch (e: ActivityNotFoundException) {
            Log.w("PlatformRoms", "launch failed (no activity): $intent", e)
        } catch (e: Exception) {
            Log.w("PlatformRoms", "launch failed: $intent", e)
        }
    }
    return context.getString(R.string.roms_err_launch, label)
}

private fun relaxFileUriExposure() {
    try {
        StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().build())
    } catch (_: Exception) {
    }
    try {
        StrictMode::class.java.getMethod("disableDeathOnFileUriExposure").invoke(null)
    } catch (_: Throwable) {
    }
}

/**
 * `content://com.android.externalstorage.documents/tree/<root>/document/<file>` for a file on shared storage, where the tree is
 * the console folder under the ROM folder from settings. Null for files outside /storage/<volume>/.
 */
private fun storageDocumentUri(context: Context, file: File): Uri? {
    fun split(f: File): Pair<String, String>? {
        val parts = realCasePath(f).split('/').filter { it.isNotEmpty() }
        val volume = when {
            parts.size >= 3 && parts[0] == "storage" && parts[1] == "emulated" -> "primary"
            parts.size >= 2 && parts[0] == "storage" -> parts[1]
            else -> return null
        }
        val skip = if (volume == "primary" && parts[1] == "emulated") 3 else 2
        return volume to parts.drop(skip).joinToString("/")
    }
    val (volume, rel) = split(file) ?: return null
    // The tree is the console folder (first folder under the ROM folder), which is what Flycast's "Content Location" usually
    // points at (e.g. primary:Roms/Dreamcast); outside the ROM folder, the file's own folder.
    val rootRel = split(File(RomSettings.folder(context)))?.takeIf { it.first == volume && rel.startsWith(it.second + "/") }?.second
    val treeRel = if (rootRel != null) {
        val below = rel.removePrefix("$rootRel/").split('/')
        if (below.size >= 2) "$rootRel/${below[0]}" else rootRel
    } else {
        file.parentFile?.let { split(it)?.second } ?: return null
    }
    val authority = "com.android.externalstorage.documents"
    val tree = DocumentsContract.buildTreeDocumentUri(authority, "$volume:$treeRel")
    return DocumentsContract.buildDocumentUriUsingTree(tree, "$volume:$rel")
}

/**
 * Shared storage ignores letter case ("ROMs" opens the folder named "Roms"), but document ids are case-sensitive and must
 * match the real folder names, so rebuild the path with the names as they exist on disk.
 */
private fun realCasePath(f: File): String {
    val parts = f.absolutePath.split('/').filter { it.isNotEmpty() }
    var cur = File("/")
    for (name in parts) {
        val next = File(cur, name)
        val real = if (next.exists() && cur.list()?.contains(name) != false) name
        else cur.list()?.firstOrNull { it.equals(name, ignoreCase = true) } ?: name
        cur = File(cur, real)
    }
    return cur.path
}

private fun flycastIntent(pkg: String, uri: Uri, mime: String?, grant: Boolean): Intent =
    Intent(Intent.ACTION_VIEW).apply {
        if (mime == null) data = uri else setDataAndType(uri, mime)
        component = ComponentName(pkg, "com.flycast.emulator.MainActivity")
        if (grant) addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

private fun viewIntent(context: Context, file: File, pkg: String?, mime: String? = "application/octet-stream"): Intent {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.romprovider", file)
    return Intent(Intent.ACTION_VIEW).apply {
        if (mime == null) data = uri else setDataAndType(uri, mime)
        pkg?.let { setPackage(it) }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
