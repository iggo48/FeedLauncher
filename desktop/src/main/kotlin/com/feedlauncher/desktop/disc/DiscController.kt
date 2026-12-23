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
enum class DiscPhase { NO_DRIVE, TRAY_OPEN, NO_DISC, LOADING, READY, DATA_DISC, PSX_GAME, ERROR }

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
    /** True when [meta] is what the user picked or typed for this disc (saved under its signature). */
    var metaSaved by mutableStateOf(false); private set
    /** Why the album was not found (last line of the lookup log), for the screen. */
    var lookupNote by mutableStateOf<String?>(null); private set
    /** The PlayStation 1 game in the drive while the phase is PSX_GAME (its name and box art arrive a moment later). */
    var psx by mutableStateOf<PsxGame?>(null); private set

    /** The user picked their own print for the disc in the drive (null clears it, back to the downloaded / drawn one). */
    fun setPsxPrint(source: java.io.File?) {
        val game = psx ?: return
        Thread {
            val path = if (source == null) { PsxDb.clearCustomPrint(game.serial); null } else PsxDb.setCustomPrint(game.serial, source)
            if (source != null && path == null) return@Thread
            // without a chosen print: whatever the collection offers again
            val updated = if (source == null) PsxDb.resolve(game.copy(discUrl = null)) else game.copy(discUrl = path)
            if (psx?.serial == game.serial) psx = psx?.copy(discUrl = updated.discUrl)
        }.apply { isDaemon = true; start() }
    }
    var psxLooking by mutableStateOf(false); private set
    /** True while the emulator that was started from here is running. */
    var psxRunning by mutableStateOf(false); private set
    var psxError by mutableStateOf<String?>(null); private set
    /** The PlayStation's lid is shut (clicking the console toggles it); by default it stays open so the printed disc can be seen. */
    var psxLidShut by mutableStateOf(false)
    var currentTrack by mutableStateOf<TocTrack?>(null); private set
    var playing by mutableStateOf(false); private set
    var positionMs by mutableLongStateOf(0L); private set

    /** The last thing that went wrong (shown under the track list; the full story is in disc.log). */
    var problem by mutableStateOf<String?>(null); private set

    @Volatile private var visible = false
    private var player: DiscPlayer? = null
    private var pollJob: Job? = null
    private var loadedKey: String? = null
    private var swapTick = 0
    private var lastSeen = ""

    private fun tocKey(t: Toc) = t.leadOutFrame.toString() + ":" + t.tracks.joinToString(",") { it.startFrame.toString() }
    /** True once the drive was seen empty / busy (or another disc was loaded): a disc found after that starts playing by itself. */
    private var armedForAutoplay = false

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
                // keep watching the drive while music plays too: the tray may be opened with the button on the drive
                if (tick % 6 == 0 && phase != DiscPhase.LOADING) refreshDrive()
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
        toc = null; meta = null; metaLoading = false; metaSaved = false; currentTrack = null; loadedKey = null; positionMs = 0
        psx = null; psxLooking = false; psxError = null; psxLidShut = false
    }

    private fun refreshDrive(force: Boolean = false) {
        try {
            val found = backend.drives()
            if (found != drives) drives = found
            if (found.isEmpty()) { phase = DiscPhase.NO_DRIVE; return }
            var sel = selectedDrive
            if (sel == null || found.none { it.id == sel }) { sel = found.first().id; selectedDrive = sel; resetDisc() }
            if (phase == DiscPhase.LOADING) return
            val p = player
            val quick = backend.quickMediaPresent(sel)
            val status = when {
                // nothing in the drive, whatever the drive's own status says (it can lag behind a swapped disc)
                quick == false -> DriveStatus.NO_DISC
                // while music plays do not open another session on the drive: ask the playing one
                p != null && p.state == PlayerState.PLAYING -> when (p.mediaPresent()) {
                    false -> DriveStatus.NO_DISC
                    true -> return            // still the disc that is playing
                    null -> backend.status(sel)
                }
                else -> backend.status(sel)
            }
            val seen = "$status/$quick/$phase"
            if (seen != lastSeen) { lastSeen = seen; DiscLog.log("drive $sel: status=$status present=$quick phase=$phase") }
            when (status) {
                DriveStatus.TRAY_OPEN -> { stopPlayback(); resetDisc(); armedForAutoplay = true; phase = DiscPhase.TRAY_OPEN }
                DriveStatus.NO_DISC -> { stopPlayback(); resetDisc(); armedForAutoplay = true; phase = DiscPhase.NO_DISC }
                DriveStatus.NOT_READY -> if (phase != DiscPhase.READY) { armedForAutoplay = true; phase = DiscPhase.LOADING }
                DriveStatus.DATA -> if (force || (phase != DiscPhase.DATA_DISC && phase != DiscPhase.PSX_GAME)) { stopPlayback(); resetDisc(); loadDataDisc(sel) }
                DriveStatus.AUDIO -> if (phase == DiscPhase.PSX_GAME && !force) { /* a mixed-mode game disc that is already recognised */ }
                    else if (force || phase != DiscPhase.READY || toc == null) loadDisc(sel) else if (player == null && ++swapTick % 3 == 0) {
                    // a disc put in while the drive still reported "audio" (quick swap): look at the table of contents
                    val t = backend.readToc(sel)
                    if (t != null && t.audioTracks.isNotEmpty() && tocKey(t) != loadedKey) loadDisc(sel)
                }
            }
        } catch (e: Throwable) {
            DiscLog.log("drive check failed: $e")
            phase = DiscPhase.ERROR
        }
    }

    /** A disc with data only: a PlayStation 1 game when its SYSTEM.CNF says so, else just a data disc. */
    private fun loadDataDisc(drive: String) {
        phase = DiscPhase.LOADING
        val started = System.currentTimeMillis()
        val game = PsxDetect.detect(backend, drive)
        val rest = 1500 - (System.currentTimeMillis() - started)
        if (rest > 0) Thread.sleep(rest)
        if (game == null) { phase = DiscPhase.DATA_DISC; return }
        showPsx(game)
    }

    private fun showPsx(game: PsxGame) {
        psx = game; psxError = null; psxLooking = true
        phase = DiscPhase.PSX_GAME
        // the name and box art come from the internet: the screen is shown first
        scope.launch {
            val full = try { PsxDb.resolve(game) } catch (e: Throwable) { DiscLog.log("psx: lookup failed: $e"); game }
            if (psx?.serial == game.serial) { psx = full; psxLooking = false }
        }
    }

    /** Starts the game in the disc drive in DuckStation. */
    fun playPsx() {
        val drive = selectedDrive ?: return
        if (psxRunning) return
        psxError = null
        scope.launch {
            // FEEDLAUNCHER_FAKE_TARGET: tests the Windows-style drive path on any system
            val target = System.getenv("FEEDLAUNCHER_FAKE_TARGET")?.takeIf { it.isNotBlank() }
                ?: if (com.feedlauncher.desktop.platform.Os.isWindows) "\\\\.\\" + drive.trimEnd('\\', '/') else drive
            val emulator = if (psx?.ps2 == true) "pcsx2" else "duckstation"
            val proc = com.feedlauncher.app.data.startEmulator(emulator, target)
            if (proc == null) { psxError = "notfound"; DiscLog.log("psx: $emulator could not be started for $target"); return@launch }
            com.feedlauncher.app.ui.screens.DesktopWindowState.suspendTopmost()
            DiscLog.log("psx: $emulator started for $target")
            psxRunning = true
            // the lid shuts, then the launcher steps aside for the game
            psxLidShut = true
            try { Thread.sleep(1300) } catch (_: InterruptedException) {}
            com.feedlauncher.app.ui.screens.DesktopWindowState.minimized = true
            try { proc.waitFor() } catch (_: Exception) {}
            psxRunning = false
            // the game is over: the lid opens again and the launcher comes back in front
            DiscLog.log("psx: the game ended, bringing the launcher back")
            psxLidShut = false
            com.feedlauncher.app.ui.screens.DesktopWindowState.resumeTopmost()
            com.feedlauncher.app.ui.screens.DesktopWindowState.restore()
        }
    }

    private fun loadDisc(drive: String) {
        phase = DiscPhase.LOADING
        val started = System.currentTimeMillis()
        val t = backend.readToc(drive)
        // a disc whose first track is data may be a PlayStation 1 game (with music tracks behind the data)
        if (t != null && t.tracks.firstOrNull()?.isAudio == false) {
            val game = PsxDetect.detect(backend, drive)
            if (game != null) {
                stopPlayback(); resetDisc()
                val rest = 1500 - (System.currentTimeMillis() - started)
                if (rest > 0) Thread.sleep(rest)
                showPsx(game)
                return
            }
        }
        if (t == null || t.audioTracks.isEmpty()) { DiscLog.log("could not read the table of contents of $drive"); phase = DiscPhase.ERROR; return }
        // let the "reading disc" animation be seen for a moment even when the drive answers at once
        val rest = 1500 - (System.currentTimeMillis() - started)
        if (rest > 0) Thread.sleep(rest)
        val key = tocKey(t)
        val loadedKeyBefore = loadedKey
        var autoplay = false
        if (key != loadedKey) {
            stopPlayback()
            autoplay = armedForAutoplay || loadedKey != null
            loadedKey = key
            toc = t
            meta = null
            metaSaved = false
            currentTrack = t.audioTracks.first()
            positionMs = 0
            if (loadedKeyBefore != null) armedForAutoplay = true
            lookupNote = null
            val saved = try { DiscMetaStore.get(t) } catch (_: Throwable) { null }
            if (saved != null) {
                // what the user assigned to this disc before wins over any online guess
                meta = saved; metaSaved = true; metaLoading = false
                DiscLog.log("using the saved album: ${saved.title} / ${saved.artist}")
                // covers saved from a small thumbnail are replaced by a sharper one when there is one
                scope.launch {
                    val cover = try { DiscLookup.upgradeCover(saved.coverUrl) } catch (_: Throwable) { saved.coverUrl }
                    val print = try { DiscLookup.upgradeCover(saved.printUrl) } catch (_: Throwable) { saved.printUrl }
                    if (cover != saved.coverUrl || print != saved.printUrl) {
                        val better = DiscMeta(saved.title, saved.artist, saved.trackTitles, cover, print)
                        DiscMetaStore.put(t, better)
                        if (loadedKey == key) meta = better
                    }
                }
            } else {
                metaLoading = true
                scope.launch {
                    val m = try { (backend as? FakeDisc)?.meta() ?: DiscLookup.lookup(t) } catch (_: Throwable) { null }
                    if (loadedKey == key) { meta = m; metaLoading = false; lookupNote = if (m == null) DiscLog.last else null }
                }
            }
        }
        phase = DiscPhase.READY
        if (autoplay) { armedForAutoplay = false; currentTrack?.let { playTrack(it) } }
    }

    /** Remembers [value] as the album of the disc in the drive (until the user changes it). */
    fun assignMeta(value: DiscMeta) {
        val t = toc ?: return
        DiscMetaStore.put(t, value)
        meta = value; metaSaved = true; metaLoading = false; lookupNote = null
    }

    /** Drops the saved album of this disc and asks the online databases again. */
    fun forgetMeta() {
        val t = toc ?: return
        val key = loadedKey
        DiscMetaStore.remove(t)
        meta = null; metaSaved = false; metaLoading = true; lookupNote = null
        scope.launch {
            val m = try { DiscLookup.lookup(t) } catch (_: Throwable) { null }
            if (loadedKey == key) { meta = m; metaLoading = false; lookupNote = if (m == null) DiscLog.last else null }
        }
    }

    private var lastPlayerState: PlayerState? = null
    private var lastAdvance = 0L

    private fun updatePlayback() {
        val p = player ?: return
        val st = p.state
        if (st != lastPlayerState) { lastPlayerState = st; DiscLog.trace("player state -> $st") }
        when (st) {
            PlayerState.PLAYING -> {
                playing = true; positionMs = p.positionMs
                // the drive normally reports "ended", but not every drive / driver does: the track is over when its position gets to its end
                val len = currentTrack?.let { toc?.lengthMs(it) } ?: 0L
                if (len > 0 && positionMs >= len - 300) advanceAfterEnd("position ${positionMs} of ${len} ms")
            }
            PlayerState.PAUSED -> { playing = false; positionMs = p.positionMs }
            PlayerState.ENDED -> advanceAfterEnd("player state ENDED")
            PlayerState.STOPPED -> {
                val len = currentTrack?.let { toc?.lengthMs(it) } ?: 0L
                // stopped on its own within the last seconds of the track: it played to its end
                if (playing && len > 0 && positionMs >= len - 5000) advanceAfterEnd("stopped at ${positionMs} of ${len} ms")
                else { if (playing) problem = DiscLog.last; playing = false }
            }
        }
    }

    /** The track played to its end: start the next one, once (the player keeps reporting the end until the next track has really started). */
    private fun advanceAfterEnd(why: String) {
        val now = System.currentTimeMillis()
        if (now - lastAdvance <= 2500) return
        lastAdvance = now
        DiscLog.log("track ${currentTrack?.number} is over ($why): next track")
        next(auto = true)
    }

    private fun ensurePlayer(): DiscPlayer? {
        player?.let { return it }
        val drive = selectedDrive ?: return null
        val t = toc ?: return null
        return backend.open(drive, t).also { player = it }
    }

    fun playTrack(track: TocTrack, offsetMs: Long = 0, startPaused: Boolean = false) {
        if (RipController.phase == RipController.Phase.RIPPING) return   // the drive is busy reading the disc to files
        ShelfController.stopForDisc()
        DiscLog.trace("UI: play track ${track.number} from ${offsetMs} ms (paused=$startPaused)")
        currentTrack = track
        positionMs = offsetMs
        scope.launch {
            val p = ensurePlayer() ?: return@launch
            problem = null
            p.play(track, offsetMs)
            if (p.state == PlayerState.STOPPED) {
                // could not start (disc swapped behind our back?): drop the player and look at the drive again
                problem = DiscLog.last
                stopPlayback()
                refreshDrive(force = true)
                return@launch
            }
            if (startPaused) { p.pause(); playing = false } else playing = true
            ensurePolling()
        }
    }

    fun togglePlay() {
        val p = player
        DiscLog.trace("UI: toggle play (player state ${p?.state})")
        val track = currentTrack ?: toc?.audioTracks?.firstOrNull() ?: return
        if (p == null || p.state == PlayerState.STOPPED || p.state == PlayerState.ENDED) { playTrack(track); return }
        scope.launch {
            if (p.state == PlayerState.PLAYING) { p.pause(); playing = false } else { p.resume(); playing = true }
        }
    }

    fun next(auto: Boolean = false) {
        DiscLog.trace("UI: next (auto=$auto, current ${currentTrack?.number})")
        val t = toc ?: return
        val audio = t.audioTracks
        val i = audio.indexOf(currentTrack)
        val n = audio.getOrNull(i + 1)
        if (n != null) playTrack(n)
        else { stopPlayback(); currentTrack = audio.firstOrNull(); positionMs = 0 }
    }

    fun previous() {
        DiscLog.trace("UI: previous (current ${currentTrack?.number}, ${positionMs} ms)")
        val t = toc ?: return
        val audio = t.audioTracks
        val i = audio.indexOf(currentTrack)
        if (positionMs > 3000 || i <= 0) currentTrack?.let { playTrack(it) } else playTrack(audio[i - 1])
    }

    fun seekTo(ms: Long) {
        DiscLog.trace("UI: seek to $ms ms")
        val track = currentTrack ?: return
        val st = player?.state
        if (st == PlayerState.PLAYING || st == PlayerState.PAUSED) playTrack(track, ms, startPaused = st == PlayerState.PAUSED) else positionMs = ms
    }

    fun stopPlayback() {
        player?.close(); player = null
        playing = false
    }

    /** Rips the disc in the drive to FLAC files on the shelf. */
    fun startRip() {
        val drive = selectedDrive ?: return
        val t = toc ?: return
        stopPlayback()
        ShelfController.stopForDisc()
        RipController.start(backend, drive, t, meta)
    }

    fun eject() {
        val drive = selectedDrive ?: return
        RipController.cancel()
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
