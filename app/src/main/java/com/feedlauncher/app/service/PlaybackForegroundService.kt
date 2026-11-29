package com.feedlauncher.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.feedlauncher.app.MainActivity
import com.feedlauncher.app.R
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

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

class PlaybackForegroundService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val artworkExecutor = Executors.newSingleThreadExecutor()
    private val artworkCache = LinkedHashMap<String, Bitmap>(8, 0.75f, true)

    private var mediaSession: MediaSession? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var noisyReceiverRegistered = false

    private var currentTitle: String = "FeedLauncher"
    private var currentSubtitle: String = ""
    private var currentPlaying: Boolean = true
    private var currentArtworkUrl: String? = null
    private var currentArtworkBitmap: Bitmap? = null

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && currentPlaying) {
                mainHandler.post { PlaybackControllerBridge.onPlayPause?.invoke() }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        initMediaSession()
        registerNoisyReceiver()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_UPDATE
        when (action) {
            ACTION_UPDATE -> {
                currentTitle = intent?.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: currentTitle
                currentSubtitle = intent?.getStringExtra(EXTRA_SUBTITLE)?.takeIf { it.isNotBlank() } ?: currentSubtitle.ifBlank { getString(R.string.notif_bg_playback) }
                currentPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, true) ?: true

                val incomingArtUrl = intent?.getStringExtra(EXTRA_ARTWORK_URL)?.trim()?.takeIf { it.isNotBlank() }
                if (incomingArtUrl != currentArtworkUrl) {
                    currentArtworkUrl = incomingArtUrl
                    if (incomingArtUrl == null) {
                        currentArtworkBitmap = null
                    } else {
                        val cached = synchronized(artworkCache) { artworkCache[incomingArtUrl] }
                        if (cached != null) {
                            currentArtworkBitmap = cached
                        } else {
                            currentArtworkBitmap = null
                            fetchArtworkAsync(incomingArtUrl)
                        }
                    }
                }

                updateWakeLock(currentPlaying)
                updateMediaSession(currentTitle, currentSubtitle, currentPlaying, currentArtworkBitmap)
                promoteToForeground(buildNotification(currentTitle, currentSubtitle, currentPlaying, currentArtworkBitmap))
            }
            ACTION_TOGGLE_PLAY -> {
                mainHandler.post { PlaybackControllerBridge.onPlayPause?.invoke() }
            }
            ACTION_REWIND_10 -> {
                mainHandler.post { PlaybackControllerBridge.onRewind10?.invoke() }
            }
            ACTION_FORWARD_30 -> {
                mainHandler.post { PlaybackControllerBridge.onForward30?.invoke() }
            }
            ACTION_STOP_AND_DISMISS -> {
                mainHandler.post { PlaybackControllerBridge.onStop?.invoke() }
                stopSelfCleanly()
            }
            ACTION_STOP -> {
                stopSelfCleanly()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        unregisterNoisyReceiver()
        releaseWakeLock()
        try {
            artworkExecutor.shutdownNow()
        } catch (_: Exception) {}
        try {
            mediaSession?.isActive = false
            mediaSession?.release()
        } catch (_: Exception) {}
        mediaSession = null
        super.onDestroy()
    }

    private fun fetchArtworkAsync(url: String) {
        try {
            artworkExecutor.execute {
                val bmp = downloadScaledBitmap(url)
                if (bmp != null) {
                    synchronized(artworkCache) {
                        artworkCache[url] = bmp
                        if (artworkCache.size > 12) {
                            val oldestKey = artworkCache.entries.firstOrNull()?.key
                            if (oldestKey != null) artworkCache.remove(oldestKey)
                        }
                    }
                    mainHandler.post {
                        if (currentArtworkUrl == url) {
                            currentArtworkBitmap = bmp
                            updateMediaSession(currentTitle, currentSubtitle, currentPlaying, bmp)
                            val notif = buildNotification(currentTitle, currentSubtitle, currentPlaying, bmp)
                            try {
                                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                                nm.notify(NOTIFICATION_ID, notif)
                            } catch (_: Exception) {}
                        }
                    }
                }
            }
        } catch (_: Exception) {}
    }

    private fun downloadScaledBitmap(urlStr: String): Bitmap? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 10000
                instanceFollowRedirects = true
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                )
            }
            if (conn.responseCode !in 200..299) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) return null

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
            val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 512) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null

            // Cap final bitmap dimensions so Notification IPC never exceeds Binder limit
            val w = decoded.width
            val h = decoded.height
            if (w > 512 || h > 512) {
                val scale = 512f / maxOf(w, h).toFloat()
                val scaledW = (w * scale).toInt().coerceAtLeast(1)
                val scaledH = (h * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(decoded, scaledW, scaledH, true)
                if (scaled != decoded) decoded.recycle()
                scaled
            } else {
                decoded
            }
        } catch (_: Exception) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }

    private fun stopSelfCleanly() {
        currentPlaying = false
        releaseWakeLock()
        try {
            mediaSession?.isActive = false
        } catch (_: Exception) {}
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {}
        stopSelf()
    }

    private fun initMediaSession() {
        try {
            val session = MediaSession(this, "FeedLauncherPlaybackSession")
            session.setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    if (!currentPlaying) {
                        mainHandler.post { PlaybackControllerBridge.onPlayPause?.invoke() }
                    }
                }

                override fun onPause() {
                    if (currentPlaying) {
                        mainHandler.post { PlaybackControllerBridge.onPlayPause?.invoke() }
                    }
                }

                override fun onFastForward() {
                    mainHandler.post { PlaybackControllerBridge.onForward30?.invoke() }
                }

                override fun onRewind() {
                    mainHandler.post { PlaybackControllerBridge.onRewind10?.invoke() }
                }

                override fun onStop() {
                    mainHandler.post { PlaybackControllerBridge.onStop?.invoke() }
                    stopSelfCleanly()
                }
            })
            session.isActive = true
            mediaSession = session
        } catch (_: Exception) {}
    }

    private fun updateMediaSession(title: String, subtitle: String, isPlaying: Boolean, artwork: Bitmap?) {
        val session = mediaSession ?: return
        try {
            val metaBuilder = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, subtitle)
            if (artwork != null) {
                metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
                metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, artwork)
            }
            session.setMetadata(metaBuilder.build())

            val actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_REWIND or
                PlaybackState.ACTION_FAST_FORWARD or
                PlaybackState.ACTION_STOP

            val stateCode = if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
            val pbState = PlaybackState.Builder()
                .setActions(actions)
                .setState(stateCode, PlaybackState.PLAYBACK_POSITION_UNKNOWN, if (isPlaying) 1.0f else 0f)
                .build()
            session.setPlaybackState(pbState)
            session.isActive = true
        } catch (_: Exception) {}
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val existing = nm.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun promoteToForeground(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            try {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, notification)
            } catch (_: Exception) {}
        }
    }

    private fun serviceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, PlaybackForegroundService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildNotification(
        title: String,
        subtitle: String,
        isPlaying: Boolean,
        artwork: Bitmap?
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val rewindAction = Notification.Action.Builder(
            android.R.drawable.ic_media_rew,
            "-10s",
            serviceActionPendingIntent(ACTION_REWIND_10, 101)
        ).build()

        val playPauseAction = Notification.Action.Builder(
            if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            if (isPlaying) getString(R.string.common_pause) else getString(R.string.common_play),
            serviceActionPendingIntent(ACTION_TOGGLE_PLAY, 102)
        ).build()

        val forwardAction = Notification.Action.Builder(
            android.R.drawable.ic_media_ff,
            "+30s",
            serviceActionPendingIntent(ACTION_FORWARD_30, 103)
        ).build()

        val stopAction = Notification.Action.Builder(
            android.R.drawable.ic_menu_close_clear_cancel,
            getString(R.string.notif_stop),
            serviceActionPendingIntent(ACTION_STOP_AND_DISMISS, 104)
        ).build()

        val mediaStyle = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        mediaSession?.sessionToken?.let { token ->
            mediaStyle.setMediaSession(token)
        }

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(contentPendingIntent)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .addAction(rewindAction)
            .addAction(playPauseAction)
            .addAction(forwardAction)
            .addAction(stopAction)
            .setStyle(mediaStyle)

        if (artwork != null) {
            builder.setLargeIcon(artwork)
        }

        return builder.build()
    }

    private fun updateWakeLock(keepAwake: Boolean) {
        if (keepAwake) {
            if (wakeLock == null) {
                try {
                    val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                    wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FeedLauncher:PlaybackWakeLock").apply {
                        setReferenceCounted(false)
                    }
                } catch (_: Exception) {}
            }
            try {
                if (wakeLock?.isHeld == false) {
                    wakeLock?.acquire(4L * 60L * 60L * 1000L)
                }
            } catch (_: Exception) {}
        } else {
            releaseWakeLock()
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {}
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        try {
            ContextCompat.registerReceiver(
                this,
                becomingNoisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyReceiverRegistered = true
        } catch (_: Exception) {}
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        try {
            unregisterReceiver(becomingNoisyReceiver)
        } catch (_: Exception) {}
        noisyReceiverRegistered = false
    }

    companion object {
        private const val CHANNEL_ID = "feedlauncher_media_playback_channel"
        private const val NOTIFICATION_ID = 4201

        private const val ACTION_UPDATE = "com.feedlauncher.app.action.PLAYBACK_UPDATE"
        private const val ACTION_STOP = "com.feedlauncher.app.action.PLAYBACK_STOP"
        private const val ACTION_TOGGLE_PLAY = "com.feedlauncher.app.action.PLAYBACK_TOGGLE"
        private const val ACTION_REWIND_10 = "com.feedlauncher.app.action.PLAYBACK_REWIND_10"
        private const val ACTION_FORWARD_30 = "com.feedlauncher.app.action.PLAYBACK_FORWARD_30"
        private const val ACTION_STOP_AND_DISMISS = "com.feedlauncher.app.action.PLAYBACK_STOP_DISMISS"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_IS_PLAYING = "extra_is_playing"
        private const val EXTRA_ARTWORK_URL = "extra_artwork_url"

        fun startOrUpdate(
            context: Context,
            title: String,
            subtitle: String,
            isPlaying: Boolean,
            artworkUrl: String? = null
        ) {
            val intent = Intent(context.applicationContext, PlaybackForegroundService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_IS_PLAYING, isPlaying)
                if (!artworkUrl.isNullOrBlank()) {
                    putExtra(EXTRA_ARTWORK_URL, artworkUrl.trim())
                }
            }
            try {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            } catch (_: Exception) {
                try {
                    context.applicationContext.startService(intent)
                } catch (_: Exception) {}
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context.applicationContext, PlaybackForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.applicationContext.startService(intent)
            } catch (_: Exception) {}
        }
    }
}
