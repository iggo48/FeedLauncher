package com.feedlauncher.desktop.disc

import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import java.io.File
import javax.swing.filechooser.FileSystemView

/** Windows: drives and audio CDs through MCI (winmm), the same API the old media players use. */
class WindowsDisc : DiscBackend {
    private interface WinMM : StdCallLibrary {
        fun mciSendStringW(command: WString, buffer: CharArray?, length: Int, hwnd: Long): Int
        fun mciGetErrorStringW(error: Int, buffer: CharArray, length: Int): Boolean
    }
    private interface Kernel32 : StdCallLibrary {
        fun GetDriveTypeW(root: WString): Int
        fun CreateFileW(name: WString, access: Int, share: Int, security: Pointer?, disposition: Int, flags: Int, template: Pointer?): Pointer?
        fun DeviceIoControl(h: Pointer, code: Int, inBuf: Pointer?, inSize: Int, outBuf: Pointer?, outSize: Int, returned: IntByReference, overlapped: Pointer?): Boolean
        fun CloseHandle(h: Pointer): Boolean
    }

    private val winmm: WinMM? = try { Native.load("winmm", WinMM::class.java) } catch (_: Throwable) { null }
    private val kernel: Kernel32? = try { Native.load("kernel32", Kernel32::class.java) } catch (_: Throwable) { null }

    /**
     * Every MCI command runs on this one thread. A cdaudio device belongs to the thread that opened it: commands sent from another
     * thread (the UI poll, a coroutine of the IO pool) answered "device not open" (263), which broke next / previous, the position
     * and the state of the player.
     */
    private val mciThread = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "mci").apply { isDaemon = true } }

    private fun mci(command: String): String? = try {
        mciThread.submit<String?> { mciNow(command) }.get()
    } catch (_: Exception) {
        null
    }

    /** Sends an MCI command; returns the reply text, or null when it failed. */
    private fun mciNow(command: String): String? {
        val lib = winmm ?: return null
        val buf = CharArray(256)
        val code = lib.mciSendStringW(WString(command), buf, buf.size, 0)
        if (code != 0) {
            val msg = CharArray(256)
            lib.mciGetErrorStringW(code, msg, msg.size)
            if (!command.startsWith("close") && !command.startsWith("stop")) {
                DiscLog.log("MCI '$command' failed ($code): " + String(msg).trim { it == '\u0000' || it.isWhitespace() })
            }
            return null
        }
        val reply = String(buf).trim { it == '\u0000' || it.isWhitespace() }
        // the commands that change something are traced (status questions are far too frequent)
        if (!command.startsWith("status")) DiscLog.trace("MCI '$command' ok" + if (reply.isNotEmpty()) " -> $reply" else "")
        return reply
    }

    override fun drives(): List<DriveInfo> {
        val k = kernel ?: return emptyList()
        val view = FileSystemView.getFileSystemView()
        return File.listRoots().filter { k.GetDriveTypeW(WString(it.path)) == 5 /* DRIVE_CDROM */ }.map { root ->
            val letter = root.path.take(2)
            DriveInfo(letter, view.getSystemDisplayName(root).ifBlank { letter })
        }
    }

    private fun alias(drive: String) = "fldisc" + drive.take(1).uppercase()

    /** Short-lived access for status / TOC / tray: its own alias, so it never closes the one a playing disc uses. */
    private fun <T> session(drive: String, block: (String) -> T): T? {
        val a = "flq" + drive.take(1).uppercase()
        mci("close $a")
        if (mci("open $drive type cdaudio alias $a shareable") == null) return null
        return try { block(a) } finally { mci("close $a") }
    }

    private fun msfToFrames(s: String?): Int? {
        val p = s?.split(':')?.mapNotNull { it.trim().toIntOrNull() } ?: return null
        if (p.size != 3) return null
        return (p[0] * 60 + p[1]) * 75 + p[2]
    }

    private fun framesToMsf(f: Int): String = "%d:%02d:%02d".format(f / 75 / 60, f / 75 % 60, f % 75)

    // ---- status and table of contents straight from the drive (DeviceIoControl), independent of MCI ----
    // MCI kept answering "problem with the media device" (262) after a disc was swapped, until the program was restarted.

    private fun <T> withVolume(drive: String, block: (Pointer) -> T): T? {
        val k = kernel ?: return null
        val h = try {
            k.CreateFileW(WString("\\\\.\\" + drive.take(2)), 0x80000000.toInt() /* GENERIC_READ */, 3, null, 3 /* OPEN_EXISTING */, 0, null)
        } catch (_: Throwable) { null } ?: return null
        if (Pointer.nativeValue(h) == -1L) return null
        return try { block(h) } finally { k.CloseHandle(h) }
    }

    private fun verify(h: Pointer): Boolean = kernel?.DeviceIoControl(h, 0x002D4800 /* IOCTL_STORAGE_CHECK_VERIFY */, null, 0, null, 0, IntByReference(), null) == true

    private fun readTocIoctl(h: Pointer): Toc? {
        val k = kernel ?: return null
        val buf = Memory(804)
        buf.clear()
        if (!k.DeviceIoControl(h, 0x00024000 /* IOCTL_CDROM_READ_TOC */, null, 0, buf, 804, IntByReference(), null)) return null
        val first = buf.getByte(2L).toInt() and 0xFF
        val last = buf.getByte(3L).toInt() and 0xFF
        if (first == 0 || last < first || last > 99) return null
        val tracks = ArrayList<TocTrack>()
        var leadOut = 0
        for (i in 0..(last - first + 1)) {
            val off = 4L + 8L * i
            val control = buf.getByte(off + 1L).toInt() and 0x0F
            val number = buf.getByte(off + 2L).toInt() and 0xFF
            val frames = ((buf.getByte(off + 5L).toInt() and 0xFF) * 60 + (buf.getByte(off + 6L).toInt() and 0xFF)) * 75 + (buf.getByte(off + 7L).toInt() and 0xFF)
            if (number == 0xAA) leadOut = frames else tracks += TocTrack(number, frames, (control and 4) == 0)
        }
        if (tracks.isEmpty() || leadOut <= 0) return null
        DiscLog.traceChanged("TOC (ioctl): " + tracks.joinToString { "${it.number}@${it.startFrame}" } + " leadout=$leadOut")
        return Toc(tracks.sortedBy { it.number }, leadOut)
    }

    override fun status(drive: String): DriveStatus {
        val viaDrive = withVolume(drive) { h ->
            if (!verify(h)) DriveStatus.NO_DISC
            else {
                val toc = readTocIoctl(h)
                when {
                    toc == null -> DriveStatus.NO_DISC
                    toc.tracks.any { it.isAudio } -> DriveStatus.AUDIO
                    else -> DriveStatus.DATA
                }
            }
        }
        return viaDrive ?: statusMci(drive)
    }

    override fun readToc(drive: String): Toc? = withVolume(drive) { h -> if (verify(h)) readTocIoctl(h) else null } ?: readTocMci(drive)

    private fun statusMci(drive: String): DriveStatus = session(drive) { a ->
        if (mci("status $a media present") != "true") return@session DriveStatus.NO_DISC
        val count = mci("status $a number of tracks")?.toIntOrNull() ?: return@session DriveStatus.NO_DISC
        val anyAudio = (1..count).any { mci("status $a type track $it") == "audio" }
        if (anyAudio) DriveStatus.AUDIO else DriveStatus.DATA
    } ?: DriveStatus.NO_DISC

    private fun readTocMci(drive: String): Toc? = session(drive) { a ->
        mci("set $a time format msf")
        val count = mci("status $a number of tracks")?.toIntOrNull() ?: return@session null
        val tracks = (1..count).map { n ->
            val start = msfToFrames(mci("status $a position track $n")) ?: return@session null
            TocTrack(n, start, mci("status $a type track $n") == "audio")
        }
        val lastLen = msfToFrames(mci("status $a length track $count")) ?: return@session null
        DiscLog.log("TOC (MCI): " + tracks.joinToString { "${it.number}@${it.startFrame}" } + " leadout=" + (tracks.last().startFrame + lastLen))
        Toc(tracks, tracks.last().startFrame + lastLen)
    }

    override fun quickMediaPresent(drive: String): Boolean? = try { File(drive.take(2) + "\\").exists() } catch (_: Throwable) { null }

    /** Raw CD-DA sectors with IOCTL_CDROM_RAW_READ: works for a normal user, no SCSI pass-through needed. */
    override fun openReader(drive: String): SectorReader? {
        val k = kernel ?: return null
        val h = try {
            k.CreateFileW(WString("\\\\.\\" + drive.take(2)), 0x80000000.toInt(), 3, null, 3, 0, null)
        } catch (_: Throwable) { null } ?: return null
        if (Pointer.nativeValue(h) == -1L) { DiscLog.log("cannot open $drive for ripping"); return null }
        return object : SectorReader {
            private val info = Memory(16)
            private val buf = Memory(2352L * 27)

            override fun read(lba: Int, count: Int): ByteArray? {
                if (count < 1 || count > 27) return null
                info.clear()
                info.setLong(0, lba.toLong() * 2048L)   // DiskOffset: in 2048 byte units, also for audio
                info.setInt(8, count)                   // SectorCount
                info.setInt(12, 2)                      // TrackMode = CDDA
                val got = IntByReference()
                val ok = k.DeviceIoControl(h, 0x0002403E /* IOCTL_CDROM_RAW_READ */, info, 16, buf, count * 2352, got, null)
                if (!ok || got.value < count * 2352) return null
                return buf.getByteArray(0, count * 2352)
            }

            override fun close() { k.CloseHandle(h) }
        }
    }

    override fun eject(drive: String) { session(drive) { a -> mci("set $a door open") } }
    override fun closeTray(drive: String) { session(drive) { a -> mci("set $a door closed") } }

    override fun open(drive: String, toc: Toc): DiscPlayer = object : DiscPlayer {
        private val a = alias(drive)
        private val lock = Any()
        private var track: TocTrack? = null
        private var offsetMs = 0L
        private var st = PlayerState.STOPPED
        private var lastPlayAt = 0L
        private var lastPos = 0L

        private fun openDevice() {
            mci("close $a")
            mci("open $drive type cdaudio alias $a shareable")
            mci("set $a time format msf")
        }

        init { openDevice() }

        override fun play(track: TocTrack, offsetMs: Long) = synchronized(lock) {
            this.track = track; this.offsetMs = offsetMs; lastPos = offsetMs
            val from = track.startFrame + (offsetMs * 75 / 1000).toInt()
            val to = track.startFrame + toc.lengthFrames(track)
            if (st == PlayerState.PLAYING || st == PlayerState.PAUSED) mci("stop $a")
            val cmd = "play $a from ${framesToMsf(from)} to ${framesToMsf(to)}"
            var ok = mci(cmd) != null
            if (!ok) { // the device was dropped (disc change, tray, sleep): open it again and retry once
                openDevice()
                ok = mci(cmd) != null
            }
            if (!ok) { // still refused: let MCI forget every device of this program and start clean
                mci("close all")
                openDevice()
                ok = mci(cmd) != null
            }
            lastPlayAt = System.currentTimeMillis()
            st = if (ok) PlayerState.PLAYING else PlayerState.STOPPED
        }
        override fun pause() = synchronized(lock) { if (st == PlayerState.PLAYING && mci("pause $a") != null) { lastPos = positionNow(); st = PlayerState.PAUSED } }
        override fun resume() = synchronized(lock) { if (st == PlayerState.PAUSED && mci("resume $a") != null) st = PlayerState.PLAYING }
        override fun stop() = synchronized(lock) { mci("stop $a"); st = PlayerState.STOPPED }

        private fun positionNow(): Long {
            val t = track ?: return 0
            val pos = msfToFrames(mci("status $a position")) ?: return lastPos
            return ((pos - t.startFrame) * 1000L / 75).coerceAtLeast(0).also { lastPos = it }
        }

        override val positionMs: Long get() = synchronized(lock) { if (st == PlayerState.PAUSED) lastPos else positionNow() }

        override val state: PlayerState
            get() = synchronized(lock) {
                val t = track
                val sinceStart = System.currentTimeMillis() - lastPlayAt
                // right after "play" the mode can still read "stopped": only believe it later, and only near the track end
                if (st == PlayerState.PLAYING && t != null && sinceStart > 2500 && mci("status $a mode") == "stopped") {
                    st = if (lastPos >= toc.lengthMs(t) - 3000) PlayerState.ENDED else if (sinceStart > 6000) PlayerState.STOPPED else st
                }
                st
            }
        override fun mediaPresent(): Boolean? = synchronized(lock) {
            // "open" is the mode of a drive with its tray out, "not ready" one without a readable disc
            val mode = mci("status $a mode")
            if (mode == "open" || mode == "not ready") false else mci("status $a media present")?.let { it == "true" }
        }
        override fun close() = synchronized(lock) { mci("stop $a"); mci("close $a"); st = PlayerState.STOPPED }
    }
}
