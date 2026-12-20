package com.feedlauncher.desktop.disc

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** What the disc screen shows. */
enum class DiscPhase { NO_DRIVE, TRAY_OPEN, NO_DISC, LOADING, READY, DATA_DISC, ERROR }

/**
 * State + logic of the disc player tab. A singleton so the music keeps playing when the user changes tabs. Drive polling
 * only runs while the screen is visible or something is playing.
 */
object DiscController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val backend: DiscBackend by lazy { createDiscBackend() }

    var drives by mutableStateOf<List<DriveInfo>>(emptyList()); private set
    var selectedDrive by mutableStateOf<String?>(null); private set
    var phase by mutableStateOf(DiscPhase.NO_DRIVE); private set
    var toc by mutableStateOf<Toc?>(null); private set
    var meta by mutableStateOf<DiscMeta?>(null); private set
    var metaLoading by mutableStateOf(false); private set
    /** Why the album was not found (last line of the lookup log), for the screen. */
    var lookupNote by mutableStateOf<String?>(null); private set
    var currentTrack by mutableStateOf<TocTrack?>(null); private set
    var playing by mutableStateOf(false); private set
    var positionMs by mutableLongStateOf(0L); private set

    /** The last thing that went wrong (shown under the track list; the full story is in disc.log). */
    var problem by mutableStateOf<String?>(null); private set

    @Volatile private var visible = false
    private var player: DiscPlayer? = null
    private var pollJob: Job? = null
    private var loadedKey: String? = null

    fun setVisible(value: Boolean) {
        visible = value
        if (value) ensurePolling()
    }

    private fun ensurePolling() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            var tick = 0
            while (isActive) {
                if (!visible && !playing) { delay(1000); if (!visible && !playing) break else continue }
                if (tick % 6 == 0 && phase != DiscPhase.LOADING && player == null) refreshDrive()
                tick++
                updatePlayback()
                delay(250)
            }
        }
    }

    fun refresh() { scope.launch { refreshDrive(force = true) } }

    fun selectDrive(id: String) {
        if (id == selectedDrive) return
        stopPlayback()
        selectedDrive = id
        resetDisc()
        scope.launch { refreshDrive(force = true) }
    }

    private fun resetDisc() {
        toc = null; meta = null; metaLoading = false; currentTrack = null; loadedKey = null; positionMs = 0
    }

    private fun refreshDrive(force: Boolean = false) {
        try {
            val found = backend.drives()
            if (found != drives) drives = found
            if (found.isEmpty()) { phase = DiscPhase.NO_DRIVE; return }
            var sel = selectedDrive
            if (sel == null || found.none { it.id == sel }) { sel = found.first().id; selectedDrive = sel; resetDisc() }
            if (phase == DiscPhase.LOADING) return
            when (backend.status(sel)) {
                DriveStatus.TRAY_OPEN -> { stopPlayback(); resetDisc(); phase = DiscPhase.TRAY_OPEN }
                DriveStatus.NO_DISC -> { stopPlayback(); resetDisc(); phase = DiscPhase.NO_DISC }
                DriveStatus.NOT_READY -> if (phase != DiscPhase.READY) phase = DiscPhase.LOADING
                DriveStatus.DATA -> { stopPlayback(); resetDisc(); phase = DiscPhase.DATA_DISC }
                DriveStatus.AUDIO -> if (force || phase != DiscPhase.READY || toc == null) loadDisc(sel)
            }
        } catch (_: Throwable) {
            phase = DiscPhase.ERROR
        }
    }

    private fun loadDisc(drive: String) {
        phase = DiscPhase.LOADING
        val started = System.currentTimeMillis()
        val t = backend.readToc(drive)
        if (t == null || t.audioTracks.isEmpty()) { DiscLog.log("could not read the table of contents of $drive"); phase = DiscPhase.ERROR; return }
        // let the "reading disc" animation be seen for a moment even when the drive answers at once
        val rest = 1500 - (System.currentTimeMillis() - started)
        if (rest > 0) Thread.sleep(rest)
        val key = t.leadOutFrame.toString() + ":" + t.tracks.joinToString(",") { it.startFrame.toString() }
        if (key != loadedKey) {
            stopPlayback()
            loadedKey = key
            toc = t
            meta = null
            currentTrack = t.audioTracks.first()
            positionMs = 0
            metaLoading = true
            lookupNote = null
            scope.launch {
                val m = try { (backend as? FakeDisc)?.meta() ?: DiscLookup.lookup(t) } catch (_: Throwable) { null }
                if (loadedKey == key) { meta = m; metaLoading = false; lookupNote = if (m == null) DiscLog.last else null }
            }
        }
        phase = DiscPhase.READY
    }

    private fun updatePlayback() {
        val p = player ?: return
        when (p.state) {
            PlayerState.PLAYING -> { playing = true; positionMs = p.positionMs }
            PlayerState.PAUSED -> { playing = false; positionMs = p.positionMs }
            PlayerState.ENDED -> next(auto = true)
            PlayerState.STOPPED -> { if (playing) problem = DiscLog.last; playing = false }
        }
    }

    private fun ensurePlayer(): DiscPlayer? {
        player?.let { return it }
        val drive = selectedDrive ?: return null
        val t = toc ?: return null
        return backend.open(drive, t).also { player = it }
    }

    fun playTrack(track: TocTrack, offsetMs: Long = 0) {
        scope.launch {
            val p = ensurePlayer() ?: return@launch
            currentTrack = track
            positionMs = offsetMs
            problem = null
            p.play(track, offsetMs)
            playing = true
            ensurePolling()
        }
    }

    fun togglePlay() {
        val p = player
        val track = currentTrack ?: toc?.audioTracks?.firstOrNull() ?: return
        if (p == null || p.state == PlayerState.STOPPED || p.state == PlayerState.ENDED) { playTrack(track); return }
        scope.launch {
            if (p.state == PlayerState.PLAYING) { p.pause(); playing = false } else { p.resume(); playing = true }
        }
    }

    fun next(auto: Boolean = false) {
        val t = toc ?: return
        val audio = t.audioTracks
        val i = audio.indexOf(currentTrack)
        val n = audio.getOrNull(i + 1)
        if (n != null) playTrack(n)
        else { stopPlayback(); currentTrack = audio.firstOrNull(); positionMs = 0 }
    }

    fun previous() {
        val t = toc ?: return
        val audio = t.audioTracks
        val i = audio.indexOf(currentTrack)
        if (positionMs > 3000 || i <= 0) currentTrack?.let { playTrack(it) } else playTrack(audio[i - 1])
    }

    fun seekTo(ms: Long) {
        val track = currentTrack ?: return
        if (player?.state == PlayerState.PLAYING || player?.state == PlayerState.PAUSED) playTrack(track, ms) else positionMs = ms
    }

    fun stopPlayback() {
        player?.close(); player = null
        playing = false
    }

    fun eject() {
        val drive = selectedDrive ?: return
        scope.launch {
            stopPlayback()
            try {
                if (phase == DiscPhase.TRAY_OPEN) backend.closeTray(drive) else backend.eject(drive)
            } catch (_: Throwable) {}
            resetDisc()
            phase = if (phase == DiscPhase.TRAY_OPEN) DiscPhase.LOADING else DiscPhase.TRAY_OPEN
            delay(1500)
            refreshDrive(force = true)
        }
    }

    fun trackTitle(track: TocTrack): String {
        val idx = toc?.audioTracks?.indexOf(track) ?: -1
        return meta?.trackTitles?.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: "%02d".format(track.number)
    }
}
