package com.feedlauncher.desktop.disc

/** A pretend drive with a three-track disc (FEEDLAUNCHER_FAKE_DISC=1): for trying the screen without hardware. */
class FakeDisc : DiscBackend {
    @Volatile private var trayOpen = false
    private val toc = Toc(
        listOf(TocTrack(1, 150, true), TocTrack(2, 150 + 75 * 200, true), TocTrack(3, 150 + 75 * 470, true)),
        150 + 75 * 640
    )

    /** Pretend answer of the online lookup, so the screen can be tried offline (FEEDLAUNCHER_FAKE_COVER = image file). */
    fun meta() = DiscMeta("Fake Album", "The Fakers", listOf("Opening", "Second Song", "Closing Time"), System.getenv("FEEDLAUNCHER_FAKE_COVER"), System.getenv("FEEDLAUNCHER_FAKE_PRINT"))

    /** FEEDLAUNCHER_FAKE_PSX = a serial like SCUS-94163 (or the path of an ISO image): the fake drive then holds a PlayStation game disc. */
    private val psx: String? = System.getenv("FEEDLAUNCHER_FAKE_PSX")?.takeIf { it.isNotBlank() }

    override fun readRootFile(drive: String, name: String): ByteArray? {
        val p = psx ?: return null
        if (!name.equals("SYSTEM.CNF", true) || drive != "fake0") return null
        if (p.contains('/') || p.contains('\\')) return DiscFiles.readFromImage(p, name)
        val boot = p.substring(0, 4) + "_" + p.substring(5, 8) + "." + p.substring(8)
        // FEEDLAUNCHER_FAKE_PS2=1 makes it a PlayStation 2 disc (BOOT2 line)
        if (System.getenv("FEEDLAUNCHER_FAKE_PS2") == "1")
            return "BOOT2 = cdrom0:\\$boot;1\r\nVER = 1.00\r\nVMODE = NTSC\r\n".toByteArray(Charsets.ISO_8859_1)
        return "BOOT = cdrom:\\$boot;1\r\nTCB = 4\r\nEVENT = 10\r\nSTACK = 801FFF00\r\n".toByteArray(Charsets.ISO_8859_1)
    }

    override fun drives() = listOf(DriveInfo("fake0", "Fake DVD writer"), DriveInfo("fake1", "Fake CD-ROM"))
    override fun status(drive: String) = when {
        drive == "fake1" -> DriveStatus.NO_DISC
        trayOpen -> DriveStatus.TRAY_OPEN
        psx != null -> DriveStatus.DATA
        else -> DriveStatus.AUDIO
    }
    override fun readToc(drive: String) = toc.takeIf { drive == "fake0" }
    override fun eject(drive: String) { trayOpen = true }
    override fun closeTray(drive: String) { trayOpen = false }

    /** Sectors of a test tone (a different pitch per track): lets ripping be tried without a drive. */
    override fun openReader(drive: String): SectorReader? = if (drive != "fake0") null else object : SectorReader {
        override fun read(lba: Int, count: Int): ByteArray? {
            val out = ByteArray(count * 2352)
            val track = toc.tracks.lastOrNull { it.startFrame - 150 <= lba } ?: toc.tracks.first()
            val hz = 220.0 * (1 + track.number * 0.25)
            for (i in 0 until count * 588) {
                val t = (lba.toLong() * 588 + i) / 44100.0
                val l = (9000 * Math.sin(2 * Math.PI * hz * t)).toInt()
                val r = (7000 * Math.sin(2 * Math.PI * hz * 1.5 * t)).toInt()
                out[i * 4] = l.toByte(); out[i * 4 + 1] = (l shr 8).toByte()
                out[i * 4 + 2] = r.toByte(); out[i * 4 + 3] = (r shr 8).toByte()
            }
            return out
        }
        override fun close() {}
    }

    override fun open(drive: String, toc: Toc): DiscPlayer = object : DiscPlayer {
        private var track: TocTrack? = null
        private var base = 0L
        private var startedAt = 0L
        private var st = PlayerState.STOPPED
        /** FEEDLAUNCHER_FAKE_SPEED: the pretend drive plays this many times faster (for testing the end of a track). */
        private val speed = System.getenv("FEEDLAUNCHER_FAKE_SPEED")?.toFloatOrNull() ?: 1f

        override fun play(track: TocTrack, offsetMs: Long) {
            this.track = track; base = offsetMs; startedAt = System.currentTimeMillis(); st = PlayerState.PLAYING
        }
        override fun pause() { if (st == PlayerState.PLAYING) { base = positionMs; st = PlayerState.PAUSED } }
        override fun resume() { if (st == PlayerState.PAUSED) { startedAt = System.currentTimeMillis(); st = PlayerState.PLAYING } }
        override fun stop() { st = PlayerState.STOPPED }
        override val positionMs: Long get() = if (st == PlayerState.PLAYING) base + ((System.currentTimeMillis() - startedAt) * speed).toLong() else base
        override val state: PlayerState
            get() {
                val t = track ?: return st
                if (st == PlayerState.PLAYING && positionMs >= toc.lengthMs(t)) st = PlayerState.ENDED
                return st
            }
        override fun close() { st = PlayerState.STOPPED }
    }
}
