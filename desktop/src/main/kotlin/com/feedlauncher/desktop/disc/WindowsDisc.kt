package com.feedlauncher.desktop.disc

import com.sun.jna.Native
import com.sun.jna.WString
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
    }

    private val winmm: WinMM? = try { Native.load("winmm", WinMM::class.java) } catch (_: Throwable) { null }
    private val kernel: Kernel32? = try { Native.load("kernel32", Kernel32::class.java) } catch (_: Throwable) { null }

    /** Sends an MCI command; returns the reply text, or null when it failed. */
    private fun mci(command: String): String? {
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
        return String(buf).trim { it == '\u0000' || it.isWhitespace() }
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

    override fun status(drive: String): DriveStatus = session(drive) { a ->
        if (mci("status $a media present") != "true") return@session DriveStatus.NO_DISC
        val count = mci("status $a number of tracks")?.toIntOrNull() ?: return@session DriveStatus.NO_DISC
        val anyAudio = (1..count).any { mci("status $a type track $it") == "audio" }
        if (anyAudio) DriveStatus.AUDIO else DriveStatus.DATA
    } ?: DriveStatus.NO_DISC

    override fun readToc(drive: String): Toc? = session(drive) { a ->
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

    override fun eject(drive: String) { session(drive) { a -> mci("set $a door open") } }
    override fun closeTray(drive: String) { session(drive) { a -> mci("set $a door closed") } }

    override fun open(drive: String, toc: Toc): DiscPlayer = object : DiscPlayer {
        private val a = alias(drive)
        private var track: TocTrack? = null
        private var offsetMs = 0L
        private var st = PlayerState.STOPPED

        init {
            mci("close $a")
            mci("open $drive type cdaudio alias $a shareable")
            mci("set $a time format msf")
        }

        override fun play(track: TocTrack, offsetMs: Long) {
            this.track = track; this.offsetMs = offsetMs
            val from = track.startFrame + (offsetMs * 75 / 1000).toInt()
            val to = track.startFrame + toc.lengthFrames(track)
            st = if (mci("play $a from ${framesToMsf(from)} to ${framesToMsf(to)}") != null) PlayerState.PLAYING else PlayerState.STOPPED
        }
        override fun pause() { if (st == PlayerState.PLAYING && mci("pause $a") != null) st = PlayerState.PAUSED }
        override fun resume() { if (st == PlayerState.PAUSED && mci("resume $a") != null) st = PlayerState.PLAYING }
        override fun stop() { mci("stop $a"); st = PlayerState.STOPPED }
        override val positionMs: Long
            get() {
                val t = track ?: return 0
                val pos = msfToFrames(mci("status $a position")) ?: return offsetMs
                return ((pos - t.startFrame) * 1000L / 75).coerceAtLeast(0)
            }
        override val state: PlayerState
            get() {
                if (st == PlayerState.PLAYING && mci("status $a mode") == "stopped") st = PlayerState.ENDED
                return st
            }
        override fun close() { mci("stop $a"); mci("close $a"); st = PlayerState.STOPPED }
    }
}
