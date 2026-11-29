package com.feedlauncher.app.data

import com.feedlauncher.app.R
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class WebDavSyncClient {

    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    data class SyncOutcome(
        val success: Boolean,
        val message: String,
        val syncedAtMs: Long = System.currentTimeMillis(),
        val wallpaperOrClockChanged: Boolean = false,
        val podcastsChanged: Boolean = false
    )

    suspend fun sync(
        context: Context,
        config: WebDavConfig,
        sqlite: LocalSqliteStore,
        prefs: PreferencesStore
    ): SyncOutcome = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(config.serverUrl)
        if (baseUrl.isBlank()) {
            return@withContext SyncOutcome(false, context.getString(R.string.webdav_no_url))
        }

        val authHeader = if (config.username.isNotBlank() || config.password.isNotBlank()) {
            Credentials.basic(config.username.trim(), config.password, Charsets.UTF_8)
        } else {
            null
        }

        val syncUrl = "$baseUrl/$SYNC_JSON_FILENAME"
        val wallpaperUrl = "$baseUrl/$WALLPAPER_FILENAME"
        val customWallpaperFile = File(context.filesDir, "clock_custom_wallpaper.jpg")

        if (customWallpaperFile.exists() && customWallpaperFile.length() > 0L) {
            val currentHash = sha256Hex(customWallpaperFile.readBytes())
            if (sqlite.getSetting(LocalSqliteStore.SETTING_WALLPAPER_HASH) != currentHash) {
                sqlite.putSetting(LocalSqliteStore.SETTING_WALLPAPER_HASH, currentHash)
            }
        }

        var mergeSummary: LocalSqliteStore.MergeSummary? = null
        var wallpaperDownloaded = false

        try {
            // 1. GET remote feedlauncher_sync.json
            val getReq = Request.Builder()
                .url(syncUrl)
                .apply { if (authHeader != null) header("Authorization", authHeader) }
                .get()
                .build()

            http.newCall(getReq).execute().use { resp ->
                when (resp.code) {
                    401, 403 -> {
                        return@withContext SyncOutcome(
                            false,
                            context.getString(R.string.webdav_auth_error, resp.code)
                        )
                    }
                    in 200..299 -> {
                        val body = resp.body?.string().orEmpty()
                        if (body.isNotBlank()) {
                            val remoteJson = JSONObject(body)
                            mergeSummary = sqlite.mergeRemoteSnapshotJson(remoteJson)
                        }
                    }
                    404 -> {
                        // First upload to empty WebDAV folder
                    }
                    else -> {
                        return@withContext SyncOutcome(
                            false,
                            context.getString(R.string.webdav_read_error, resp.code)
                        )
                    }
                }
            }

            // 2. Sync custom wallpaper binary (feedlauncher_wallpaper.jpg)
            val remoteWpHash = mergeSummary?.remoteWallpaperHash
            val remoteWpUpdated = mergeSummary?.remoteWallpaperUpdatedAt ?: 0L
            val localWpHash = sqlite.getSetting(LocalSqliteStore.SETTING_WALLPAPER_HASH)?.takeIf { it.isNotBlank() }
            val localWpUpdated = sqlite.getSettingUpdatedAt(LocalSqliteStore.SETTING_WALLPAPER_HASH)

            val shouldDownloadWallpaper = !remoteWpHash.isNullOrBlank() && (
                localWpHash == null ||
                    !customWallpaperFile.exists() ||
                    (remoteWpHash != localWpHash && remoteWpUpdated > localWpUpdated)
                )

            val shouldUploadWallpaper = customWallpaperFile.exists() && customWallpaperFile.length() > 0L && (
                remoteWpHash.isNullOrBlank() ||
                    (localWpHash != null && localWpHash != remoteWpHash && localWpUpdated >= remoteWpUpdated)
                )

            if (shouldDownloadWallpaper) {
                val wpGet = Request.Builder()
                    .url(wallpaperUrl)
                    .apply { if (authHeader != null) header("Authorization", authHeader) }
                    .get()
                    .build()
                http.newCall(wpGet).execute().use { wpResp ->
                    if (wpResp.isSuccessful) {
                        val bytes = wpResp.body?.bytes()
                        if (bytes != null && bytes.isNotEmpty()) {
                            customWallpaperFile.writeBytes(bytes)
                            val downloadedHash = sha256Hex(bytes)
                            sqlite.putSetting(
                                LocalSqliteStore.SETTING_WALLPAPER_HASH,
                                downloadedHash,
                                maxOf(remoteWpUpdated, System.currentTimeMillis())
                            )
                            prefs.saveClockCustomWallpaperPath(customWallpaperFile.absolutePath)
                            wallpaperDownloaded = true
                        }
                    }
                }
            } else if (shouldUploadWallpaper) {
                val bytes = customWallpaperFile.readBytes()
                val wpPut = Request.Builder()
                    .url(wallpaperUrl)
                    .apply { if (authHeader != null) header("Authorization", authHeader) }
                    .put(bytes.toRequestBody("image/jpeg".toMediaType()))
                    .build()
                http.newCall(wpPut).execute().use { /* best-effort wallpaper upload */ }
            }

            // 3. Export merged local SQLite snapshot and PUT to feedlauncher_sync.json
            val now = System.currentTimeMillis()
            val mergedJson = sqlite.exportSyncSnapshotJson(now)
            val payloadBytes = mergedJson.toString(2).toByteArray(Charsets.UTF_8)

            val putReq = Request.Builder()
                .url(syncUrl)
                .apply { if (authHeader != null) header("Authorization", authHeader) }
                .put(payloadBytes.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            http.newCall(putReq).execute().use { putResp ->
                if (!putResp.isSuccessful) {
                    return@withContext SyncOutcome(
                        false,
                        context.getString(R.string.webdav_write_error, putResp.code)
                    )
                }
            }

            val recipesCount = sqlite.getActiveRecipes().size
            val boardsCount = sqlite.getActiveBoards().size
            val podcastsCount = sqlite.getActivePodcastChannels().size

            SyncOutcome(
                success = true,
                message = context.getString(R.string.webdav_ok_summary, recipesCount, boardsCount, podcastsCount),
                syncedAtMs = now,
                wallpaperOrClockChanged = wallpaperDownloaded || (mergeSummary?.clockSettingsUpdated == true),
                podcastsChanged = mergeSummary?.podcastsUpdated == true
            )
        } catch (e: Exception) {
            SyncOutcome(
                success = false,
                message = context.getString(R.string.webdav_error_generic, e.message ?: e::class.simpleName.orEmpty())
            )
        }
    }

    companion object {
        const val SYNC_JSON_FILENAME = "feedlauncher_sync.json"
        const val WALLPAPER_FILENAME = "feedlauncher_wallpaper.jpg"

        fun normalizeBaseUrl(raw: String): String {
            var clean = raw.trim().trimEnd('/')
            if (clean.isBlank()) return ""
            if (!clean.startsWith("http://", ignoreCase = true) &&
                !clean.startsWith("https://", ignoreCase = true)
            ) {
                clean = "http://$clean"
            }
            return clean
        }

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
