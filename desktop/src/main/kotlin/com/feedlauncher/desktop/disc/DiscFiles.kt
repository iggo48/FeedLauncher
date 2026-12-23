package com.feedlauncher.desktop.disc

import com.feedlauncher.desktop.platform.Os
import java.io.File
import java.io.RandomAccessFile

/** A tiny ISO 9660 reader: finds a file in the root directory of a disc (or image) and returns its bytes. */
class Iso9660(private val readSector: (Int) -> ByteArray?) {
    private fun le32(b: ByteArray, o: Int) =
        (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8) or ((b[o + 2].toInt() and 0xFF) shl 16) or ((b[o + 3].toInt() and 0xFF) shl 24)

    /** The label of the volume, or null when this is no ISO 9660 disc. */
    fun volumeLabel(): String? {
        val pvd = readSector(16) ?: return null
        if (!isPvd(pvd)) return null
        return String(pvd, 40, 32, Charsets.US_ASCII).trim()
    }

    private fun isPvd(pvd: ByteArray) = pvd.size >= 2048 && pvd[0].toInt() == 1 && String(pvd, 1, 5, Charsets.US_ASCII) == "CD001"

    fun readRootFile(name: String, maxBytes: Int = 1 shl 20): ByteArray? {
        val pvd = readSector(16) ?: return null
        if (!isPvd(pvd)) return null
        var lba = le32(pvd, 156 + 2)
        var remaining = le32(pvd, 156 + 10)
        while (remaining > 0) {
            val sec = readSector(lba++) ?: return null
            var off = 0
            while (off + 34 < 2048) {
                val len = sec[off].toInt() and 0xFF
                if (len == 0) break
                val nameLen = sec[off + 32].toInt() and 0xFF
                val id = String(sec, off + 33, nameLen, Charsets.US_ASCII).substringBefore(';')
                if (id.equals(name, ignoreCase = true)) {
                    val extent = le32(sec, off + 2)
                    val size = le32(sec, off + 10)
                    if (size <= 0 || size > maxBytes) return null
                    val out = java.io.ByteArrayOutputStream()
                    var left = size
                    var s = extent
                    while (left > 0) {
                        val data = readSector(s++) ?: return null
                        out.write(data, 0, minOf(left, 2048))
                        left -= 2048
                    }
                    return out.toByteArray()
                }
                off += len
            }
            remaining -= 2048
        }
        return null
    }
}

/** Reads files from the root of the disc in a drive: through the mounted file system when there is one, else straight from the device. */
object DiscFiles {
    fun readRootFile(drive: String, name: String): ByteArray? {
        mountPoint(drive)?.let { dir ->
            val f = dir.listFiles()?.firstOrNull { it.name.substringBefore(';').equals(name, ignoreCase = true) }
            if (f != null && f.isFile) try { return f.readBytes() } catch (e: Exception) { DiscLog.log("disc: reading ${f.path} failed: $e") }
        }
        val device = if (Os.isWindows) "\\\\.\\" + drive.trimEnd('\\', '/') else drive
        return readFromImage(device, name)
    }

    /** [path] is an image file or a raw device; sectors are read as 2048 bytes of user data. */
    fun readFromImage(path: String, name: String): ByteArray? = try {
        RandomAccessFile(path, "r").use { raf ->
            Iso9660 { lba ->
                try { raf.seek(lba * 2048L); ByteArray(2048).also { raf.readFully(it) } } catch (_: Exception) { null }
            }.readRootFile(name)
        }
    } catch (e: Exception) {
        DiscLog.log("disc: cannot read $name from $path: $e")
        null
    }

    private fun mountPoint(drive: String): File? {
        if (Os.isWindows) return File(drive.trimEnd('\\', '/') + "\\").takeIf { it.exists() }
        return try {
            val real = File(drive).canonicalPath
            File("/proc/mounts").readLines().map { it.split(' ') }
                .firstOrNull { it.size > 1 && (it[0] == drive || it[0] == real) }
                ?.get(1)?.replace("\\040", " ")?.let { File(it) }?.takeIf { it.isDirectory }
        } catch (_: Exception) { null }
    }
}
