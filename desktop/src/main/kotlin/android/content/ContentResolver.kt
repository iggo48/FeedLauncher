package android.content

import android.net.Uri
import java.io.InputStream
import java.io.OutputStream

/** Not functional on desktop; exists so the shared BackupManager compiles. */
class ContentResolver {
    class StubCursor : java.io.Closeable {
        fun moveToFirst() = false
        fun getColumnIndexOrThrow(name: String) = 0
        fun getLong(i: Int) = 0L
        override fun close() {}
    }

    fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, sort: String?): StubCursor? = null
    fun insert(uri: Uri, values: ContentValues): Uri? = null
    fun openOutputStream(uri: Uri, mode: String): OutputStream? = null
    fun openInputStream(uri: Uri): InputStream? = try {
        uri.toFile()?.inputStream()
    } catch (e: Exception) {
        com.feedlauncher.desktop.disc.DiscLog.log("openInputStream failed for $uri: $e")
        null
    }
}
