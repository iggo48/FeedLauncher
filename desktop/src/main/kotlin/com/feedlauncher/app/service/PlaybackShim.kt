package com.feedlauncher.app.service

import android.content.Context

/** Hooks for hardware/lock-screen media controls. On desktop these are plain callbacks (no foreground service). */
object PlaybackControllerBridge {
    @Volatile var onPlayPause: (() -> Unit)? = null
    @Volatile var onRewind10: (() -> Unit)? = null
    @Volatile var onForward30: (() -> Unit)? = null
    @Volatile var onStop: (() -> Unit)? = null
    @Volatile var activeOwnerTag: String? = null

    fun register(
        ownerTag: String,
        onPlayPause: () -> Unit,
        onRewind10: () -> Unit,
        onForward30: () -> Unit,
        onStop: () -> Unit
    ) {
        this.activeOwnerTag = ownerTag
        this.onPlayPause = onPlayPause
        this.onRewind10 = onRewind10
        this.onForward30 = onForward30
        this.onStop = onStop
    }

    fun clearIfOwner(ownerTag: String) {
        if (activeOwnerTag == ownerTag) {
            activeOwnerTag = null
            onPlayPause = null
            onRewind10 = null
            onForward30 = null
            onStop = null
        }
    }
}

/** Android notification service stand-in: nothing to do on desktop. */
object PlaybackForegroundService {
    fun startOrUpdate(context: Context, title: String, subtitle: String, isPlaying: Boolean, artworkUrl: String?) {}
    fun stop(context: Context) {}
}
