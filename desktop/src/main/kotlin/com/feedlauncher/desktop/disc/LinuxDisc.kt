package com.feedlauncher.desktop.disc

import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.NativeLong
import com.sun.jna.Pointer
import java.io.File
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine
import kotlin.concurrent.thread

/**
 * Linux: drive control with the cdrom ioctls and audio reading with SG_IO "READ CD" (raw 2352-byte CD-DA sectors),
 * played through javax.sound. No external programs needed; the user only needs read access to /dev/sr* (group "cdrom").
 */
class LinuxDisc : DiscBackend {
    private interface LibC : Library {
        fun open(path: String, flags: Int): Int
        fun close(fd: Int): Int
        fun ioctl(fd: Int, request: NativeLong, vararg args: Any?): Int
    }

    private val libc: LibC? = try { Native.load("c", LibC::class.java) } catch (_: Throwable) { null }

    private companion object {
        const val O_RDONLY = 0
        const val O_NONBLOCK = 0x800
        const val CDROMREADTOCHDR = 0x5305L
        const val CDROMREADTOCENTRY = 0x5306L
        const val CDROMEJECT = 0x5309L
        const val CDROMCLOSETRAY = 0x5319L
        const val CDROM_DRIVE_STATUS = 0x5326L
        const val CDROM_DISC_STATUS = 0x5327L
        const val CDS_AUDIO = 100
        const val CDS_DATA_1 = 101
        const val CDS_MIXED = 105
        const val CDROM_LBA = 1
        const val CDROM_LEADOUT = 0xAA
        const val SG_IO = 0x2285L
        const val SG_DXFER_FROM_DEV = -3
        const val SECTOR = 2352
        const val CHUNK = 16
    }

    override fun drives(): List<DriveInfo> =
        (0..7).map { "/dev/sr$it" }.filter { File(it).exists() }.map { dev ->
            val n = dev.removePrefix("/dev/")
            fun read(f: String) = try { File("/sys/class/block/$n/device/$f").readText().trim() } catch (_: Exception) { "" }
            val name = (read("vendor") + " " + read("model")).trim().ifEmpty { dev }
            DriveInfo(dev, if (name == dev) dev else "$name ($dev)")
        }

    private fun <T> withFd(dev: String, block: (Int) -> T): T? {
        val lib = libc ?: return null
        val fd = lib.open(dev, O_RDONLY or O_NONBLOCK)
        if (fd < 0) { DiscLog.log("cannot open $dev (errno ${Native.getLastError()}) - is your user in the 'cdrom' group?"); return null }
        return try { block(fd) } finally { lib.close(fd) }
    }

    private fun ioctl(fd: Int, req: Long, arg: Any? = null): Int =
        if (arg == null) libc!!.ioctl(fd, NativeLong(req)) else libc!!.ioctl(fd, NativeLong(req), arg)

    override fun status(drive: String): DriveStatus = withFd(drive) { fd ->
        when (ioctl(fd, CDROM_DRIVE_STATUS, 0)) {
            2 -> DriveStatus.TRAY_OPEN
            3 -> DriveStatus.NOT_READY
            4 -> when (ioctl(fd, CDROM_DISC_STATUS, 0)) {
                CDS_AUDIO, CDS_MIXED -> DriveStatus.AUDIO
                CDS_DATA_1, 102, 103 -> DriveStatus.DATA
                else -> DriveStatus.NO_DISC
            }
            1 -> DriveStatus.NOT_READY // drive status unknown: treat as busy, the next poll asks again
            else -> DriveStatus.NO_DISC
        }
    } ?: DriveStatus.NO_DISC

    override fun readToc(drive: String): Toc? = withFd(drive) { fd ->
        val hdr = Memory(8)
        if (ioctl(fd, CDROMREADTOCHDR, hdr) != 0) return@withFd null
        val first = hdr.getByte(0).toInt() and 0xFF
        val last = hdr.getByte(1).toInt() and 0xFF
        fun entry(track: Int): Pair<Int, Boolean>? {
            val e = Memory(16).also { it.clear() }
            e.setByte(0, track.toByte())
            e.setByte(2, CDROM_LBA.toByte())
            if (ioctl(fd, CDROMREADTOCENTRY, e) != 0) return null
            val ctrl = (e.getByte(1).toInt() and 0xF0) shr 4
            return (e.getInt(4) + 150) to (ctrl and 0x4 == 0)
        }
        val tracks = (first..last).map { n -> val (frame, audio) = entry(n) ?: return@withFd null; TocTrack(n, frame, audio) }
        val leadOut = entry(CDROM_LEADOUT)?.first ?: return@withFd null
        DiscLog.log("TOC (ioctl): " + tracks.joinToString { "${it.number}@${it.startFrame}" } + " leadout=$leadOut")
        Toc(tracks, leadOut)
    }

    override fun eject(drive: String) { withFd(drive) { ioctl(it, CDROMEJECT, 0) } }
    override fun closeTray(drive: String) { withFd(drive) { ioctl(it, CDROMCLOSETRAY, 0) } }

    override fun open(drive: String, toc: Toc): DiscPlayer = SgPlayer(drive, toc)

    override fun openReader(drive: String): SectorReader? {
        val lib = libc ?: return null
        val fd = lib.open(drive, O_RDONLY or O_NONBLOCK)
        if (fd < 0) { DiscLog.log("cannot open $drive for ripping (errno ${Native.getLastError()})"); return null }
        return object : SectorReader {
            private val hdr = Memory(88); private val cdb = Memory(12); private val sense = Memory(32)
            private val data = Memory((SECTOR * CHUNK).toLong())

            override fun read(lba: Int, count: Int): ByteArray? {
                if (count < 1 || count > CHUNK) return null
                cdb.clear(); hdr.clear(); sense.clear()
                cdb.setByte(0, 0xBE.toByte())
                cdb.setByte(1, 0x04)   // CD-DA sectors
                cdb.setByte(2, (lba ushr 24).toByte()); cdb.setByte(3, (lba ushr 16).toByte())
                cdb.setByte(4, (lba ushr 8).toByte()); cdb.setByte(5, lba.toByte())
                cdb.setByte(6, (count ushr 16).toByte()); cdb.setByte(7, (count ushr 8).toByte()); cdb.setByte(8, count.toByte())
                cdb.setByte(9, 0x10)   // user data only
                hdr.setInt(0, 'S'.code)
                hdr.setInt(4, SG_DXFER_FROM_DEV)
                hdr.setByte(8, 12); hdr.setByte(9, 32)
                hdr.setInt(12, count * SECTOR)
                hdr.setPointer(16, data); hdr.setPointer(24, cdb); hdr.setPointer(32, sense)
                hdr.setInt(40, 20000)
                if (lib.ioctl(fd, NativeLong(SG_IO), hdr) != 0) return null
                if (hdr.getByte(64).toInt() != 0 || hdr.getShort(68).toInt() != 0) return null
                return data.getByteArray(0, count * SECTOR)
            }

            override fun close() { lib.close(fd) }
        }
    }

    private inner class SgPlayer(private val dev: String, private val toc: Toc) : DiscPlayer {
        @Volatile private var generation = 0
        @Volatile private var st = PlayerState.STOPPED
        @Volatile private var paused = false
        @Volatile private var line: SourceDataLine? = null
        @Volatile private var offsetMs = 0L
        private val format = AudioFormat(44100f, 16, 2, true, false)

        override val state: PlayerState get() = st
        override val positionMs: Long
            get() = offsetMs + (line?.longFramePosition ?: 0L) * 1000 / 44100

        override fun play(track: TocTrack, offsetMs: Long) {
            stop()
            val gen = ++generation
            this.offsetMs = offsetMs
            st = PlayerState.PLAYING
            paused = false
            thread(name = "disc-player", isDaemon = true) { run(gen, track, offsetMs) }
        }

        private fun run(gen: Int, track: TocTrack, offset: Long) {
            val lib = libc ?: run { st = PlayerState.STOPPED; return }
            val fd = lib.open(dev, O_RDONLY or O_NONBLOCK)
            if (fd < 0) { DiscLog.log("cannot open $dev for playback"); st = PlayerState.STOPPED; return }
            var out: SourceDataLine? = null
            try {
                out = AudioSystem.getSourceDataLine(format)
                out.open(format, 44100 * 4 / 2)
                line = out
                out.start()
                var lba = track.startFrame - 150 + (offset * 75 / 1000).toInt()
                val end = track.startFrame - 150 + toc.lengthFrames(track)
                val hdr = Memory(88); val cdb = Memory(12); val sense = Memory(32); val data = Memory((SECTOR * CHUNK).toLong())
                var failures = 0
                while (gen == generation && lba < end) {
                    if (paused) { out.stop(); while (paused && gen == generation) Thread.sleep(40); if (gen != generation) break; out.start() }
                    val n = minOf(CHUNK, end - lba)
                    if (readCd(fd, hdr, cdb, sense, data, lba, n)) {
                        failures = 0
                        val bytes = data.getByteArray(0, n * SECTOR)
                        out.write(bytes, 0, bytes.size)
                    } else if (++failures > 5) {
                        DiscLog.log("giving up on track ${track.number}")
                        break // unreadable (scratched / drive busy): give up on this track
                    } else {
                        Thread.sleep(50); continue
                    }
                    lba += n
                }
                if (gen == generation) { out.drain(); st = if (lba >= end) PlayerState.ENDED else PlayerState.STOPPED }
            } catch (e: Throwable) {
                DiscLog.log("playback failed: $e")
                if (gen == generation) st = PlayerState.STOPPED
            } finally {
                try { out?.stop(); out?.close() } catch (_: Throwable) {}
                if (line === out) line = null
                lib.close(fd)
            }
        }

        private fun readCd(fd: Int, hdr: Memory, cdb: Memory, sense: Memory, data: Memory, lba: Int, count: Int): Boolean {
            cdb.clear(); hdr.clear(); sense.clear()
            cdb.setByte(0, 0xBE.toByte())
            cdb.setByte(1, 0x04) // expected sector type: CD-DA
            cdb.setByte(2, (lba ushr 24).toByte()); cdb.setByte(3, (lba ushr 16).toByte())
            cdb.setByte(4, (lba ushr 8).toByte()); cdb.setByte(5, lba.toByte())
            cdb.setByte(6, (count ushr 16).toByte()); cdb.setByte(7, (count ushr 8).toByte()); cdb.setByte(8, count.toByte())
            cdb.setByte(9, 0x10) // user data only
            hdr.setInt(0, 'S'.code)                  // interface_id
            hdr.setInt(4, SG_DXFER_FROM_DEV)         // dxfer_direction
            hdr.setByte(8, 12)                       // cmd_len
            hdr.setByte(9, 32)                       // mx_sb_len
            hdr.setInt(12, count * SECTOR)           // dxfer_len
            hdr.setPointer(16, data)                 // dxferp
            hdr.setPointer(24, cdb)                  // cmdp
            hdr.setPointer(32, sense)                // sbp
            hdr.setInt(40, 20000)                    // timeout (ms)
            if (libc!!.ioctl(fd, NativeLong(SG_IO), hdr) != 0) {
                DiscLog.log("SG_IO ioctl failed at lba $lba (errno ${Native.getLastError()})")
                return false
            }
            val ok = hdr.getByte(64).toInt() == 0 && hdr.getShort(68).toInt() == 0 // SCSI status good, host status ok
            if (!ok) DiscLog.log("READ CD failed at lba $lba: scsi status ${hdr.getByte(64)}, host ${hdr.getShort(68)}, driver ${hdr.getShort(70)}, sense key ${sense.getByte(2).toInt() and 0xF}")
            return ok
        }

        override fun pause() { if (st == PlayerState.PLAYING) { paused = true; st = PlayerState.PAUSED } }
        override fun resume() { if (st == PlayerState.PAUSED) { paused = false; st = PlayerState.PLAYING } }
        override fun stop() { generation++; paused = false; st = PlayerState.STOPPED }
        override fun close() = stop()
    }
}
