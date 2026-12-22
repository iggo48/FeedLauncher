package com.feedlauncher.desktop.disc

import com.feedlauncher.desktop.platform.Os

/** An optical drive: [id] is what the backend needs (Linux: /dev/sr0, Windows: "E:"), [label] what the user sees. */
data class DriveInfo(val id: String, val label: String)

enum class DriveStatus { NO_DISC, TRAY_OPEN, NOT_READY, AUDIO, DATA }

/** One track of the table of contents. [startFrame] is absolute (LBA + 150), 75 frames make a second. */
data class TocTrack(val number: Int, val startFrame: Int, val isAudio: Boolean)

class Toc(val tracks: List<TocTrack>, val leadOutFrame: Int) {
    val audioTracks: List<TocTrack> get() = tracks.filter { it.isAudio }

    /** Length in frames of an audio track (the gap before a trailing data track of an enhanced CD is left out). */
    fun lengthFrames(track: TocTrack): Int {
        val i = tracks.indexOf(track)
        val next = tracks.getOrNull(i + 1)
        val end = next?.startFrame ?: leadOutFrame
        return (if (next != null && !next.isAudio) end - 11400 else end) - track.startFrame
    }

    fun lengthMs(track: TocTrack): Long = lengthFrames(track) * 1000L / 75
}

enum class PlayerState { PLAYING, PAUSED, STOPPED, ENDED }

/** Plays the audio tracks of one disc. All positions are inside the current track. */
interface DiscPlayer {
    fun play(track: TocTrack, offsetMs: Long = 0)
    fun pause()
    fun resume()
    fun stop()
    val positionMs: Long
    val state: PlayerState
    /** Whether the drive still holds a disc, asked through the playing session; null when this player cannot tell. */
    fun mediaPresent(): Boolean? = null
    fun close()
}

/** Raw audio sectors of a CD (2352 bytes of 16 bit stereo PCM each), for ripping. */
interface SectorReader : AutoCloseable {
    /** [count] sectors from logical block address [lba], or null when the drive could not read them. */
    fun read(lba: Int, count: Int): ByteArray?
}

/** Platform access to optical drives (Linux: ioctl / SG_IO, Windows: MCI). */
interface DiscBackend {
    fun drives(): List<DriveInfo>
    fun status(drive: String): DriveStatus
    /** The table of contents of the disc in [drive], or null when it cannot be read. */
    fun readToc(drive: String): Toc?
    /**
     * A cheap, independent check whether the drive holds a disc at all (Windows: the drive root can be opened). null when the
     * backend has no such check. Needed because the drive's own status can lag behind a swapped disc.
     */
    fun quickMediaPresent(drive: String): Boolean? = null
    fun eject(drive: String)
    fun closeTray(drive: String)
    fun open(drive: String, toc: Toc): DiscPlayer
    /** A reader of raw audio sectors, or null when this platform / drive cannot do that. */
    fun openReader(drive: String): SectorReader? = null
    /** A file from the root directory of the (data) disc in [drive], for recognising game discs; null when it cannot be read. */
    fun readRootFile(drive: String, name: String): ByteArray? = DiscFiles.readRootFile(drive, name)
}

fun createDiscBackend(): DiscBackend = when {
    System.getenv("FEEDLAUNCHER_FAKE_DISC") != null -> FakeDisc()
    Os.isWindows -> WindowsDisc()
    else -> LinuxDisc()
}
