package android.content

import com.feedlauncher.desktop.platform.StringTable
import com.feedlauncher.desktop.platform.AppDirs
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** Minimal desktop implementation of the parts of android.content.Context the shared code uses. */
open class Context {
    open val applicationContext: Context get() = this
    open val filesDir: File get() = AppDirs.dataDir
    open val cacheDir: File get() = AppDirs.cacheDir

    val contentResolver: ContentResolver = ContentResolver()
    fun unregisterReceiver(receiver: BroadcastReceiver) {}
    fun getExternalFilesDir(type: String?): File? = null

    fun getString(resId: Int): String = StringTable.get(resId)
    fun getString(resId: Int, vararg args: Any): String = StringTable.get(resId, *args)

    fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
        prefsCache.getOrPut(name) { FileSharedPreferences(File(AppDirs.dataDir, "prefs/$name.json")) }

    companion object {
        const val MODE_PRIVATE = 0
        private val prefsCache = ConcurrentHashMap<String, SharedPreferences>()
    }
}
