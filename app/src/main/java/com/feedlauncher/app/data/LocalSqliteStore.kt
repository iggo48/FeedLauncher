package com.feedlauncher.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local SQLite database (feedlauncher.db) storing all non-RSS user data:
 * recipes, saved boards, saved articles, podcast/YouTube channels, episodes cache,
 * playback positions, played IDs, subscription order, and launcher/clock/wallpaper settings.
 *
 * Uses updated_at and deleted_at (tombstones) so WebDAV multi-device sync
 * (Android, future Desktop/TV) merges cleanly via Last-Write-Wins.
 */
class LocalSqliteStore private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS recipes (
                id TEXT PRIMARY KEY,
                source_url TEXT NOT NULL DEFAULT '',
                payload_json TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS saved_boards (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                created_at_seconds INTEGER NOT NULL,
                sort_order INTEGER NOT NULL DEFAULT 0,
                kind TEXT NOT NULL DEFAULT 'ARTICLES',
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS saved_articles (
                id TEXT PRIMARY KEY,
                link TEXT NOT NULL DEFAULT '',
                payload_json TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS podcast_channels (
                id TEXT PRIMARY KEY,
                feed_url TEXT NOT NULL,
                payload_json TEXT NOT NULL,
                sort_order INTEGER NOT NULL DEFAULT 0,
                updated_at INTEGER NOT NULL,
                deleted_at INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS podcast_episodes (
                id TEXT PRIMARY KEY,
                channel_id TEXT NOT NULL,
                payload_json TEXT NOT NULL,
                published_seconds INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS podcast_played (
                episode_id TEXT PRIMARY KEY,
                is_played INTEGER NOT NULL DEFAULT 1,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS podcast_positions (
                episode_id TEXT PRIMARY KEY,
                position_ms INTEGER NOT NULL DEFAULT 0,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS app_settings (
                setting_key TEXT PRIMARY KEY,
                setting_value TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
        if (oldVersion < 2) {
            // v2: boards can hold recipes (kind = RECIPES)
            try {
                db.execSQL("ALTER TABLE saved_boards ADD COLUMN kind TEXT NOT NULL DEFAULT 'ARTICLES'")
            } catch (_: Exception) {
            }
        }
    }

    // ------------------------------------------------------------------
    // App settings (clock, wallpaper, theme, subscription order, etc.)
    // ------------------------------------------------------------------
    @Synchronized
    fun getSetting(key: String): String? {
        readableDatabase.rawQuery(
            "SELECT setting_value FROM app_settings WHERE setting_key = ?",
            arrayOf(key)
        ).use { c ->
            return if (c.moveToFirst()) c.getString(0) else null
        }
    }

    @Synchronized
    fun getSettingUpdatedAt(key: String): Long {
        readableDatabase.rawQuery(
            "SELECT updated_at FROM app_settings WHERE setting_key = ?",
            arrayOf(key)
        ).use { c ->
            return if (c.moveToFirst()) c.getLong(0) else 0L
        }
    }

    @Synchronized
    fun putSetting(key: String, value: String, updatedAt: Long = System.currentTimeMillis()) {
        val cv = ContentValues().apply {
            put("setting_key", key)
            put("setting_value", value)
            put("updated_at", updatedAt)
        }
        writableDatabase.insertWithOnConflict("app_settings", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    // ------------------------------------------------------------------
    // Recipes
    // ------------------------------------------------------------------
    @Synchronized
    fun getActiveRecipes(): List<Recipe> {
        val out = mutableListOf<Recipe>()
        readableDatabase.rawQuery(
            "SELECT payload_json FROM recipes WHERE deleted_at IS NULL ORDER BY updated_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                parseRecipeJson(c.getString(0))?.let { out.add(it) }
            }
        }
        return out
    }

    @Synchronized
    fun saveRecipesList(recipes: List<Recipe>, now: Long = System.currentTimeMillis()) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val existingActive = mutableMapOf<String, String>()
            db.rawQuery("SELECT id, payload_json FROM recipes WHERE deleted_at IS NULL", null).use { c ->
                while (c.moveToNext()) {
                    existingActive[c.getString(0)] = c.getString(1)
                }
            }
            val newIds = recipes.map { it.id }.toSet()

            existingActive.keys.filterNot { it in newIds }.forEach { removedId ->
                val cv = ContentValues().apply {
                    put("deleted_at", now)
                    put("updated_at", now)
                }
                db.update("recipes", cv, "id = ?", arrayOf(removedId))
            }

            recipes.forEach { r ->
                val payload = recipeToJson(r).toString()
                val prevPayload = existingActive[r.id]
                if (prevPayload != payload) {
                    val cv = ContentValues().apply {
                        put("id", r.id)
                        put("source_url", r.sourceUrl)
                        put("payload_json", payload)
                        put("updated_at", now)
                        putNull("deleted_at")
                    }
                    db.insertWithOnConflict("recipes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ------------------------------------------------------------------
    // Saved Boards
    // ------------------------------------------------------------------
    @Synchronized
    fun getActiveBoards(): List<SavedBoard> {
        val out = mutableListOf<SavedBoard>()
        readableDatabase.rawQuery(
            "SELECT id, name, created_at_seconds, kind FROM saved_boards WHERE deleted_at IS NULL ORDER BY sort_order ASC, created_at_seconds DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    SavedBoard(
                        id = c.getString(0),
                        name = c.getString(1),
                        createdAtSeconds = c.getLong(2),
                        type = boardTypeOf(c.getString(3))
                    )
                )
            }
        }
        return out
    }

    @Synchronized
    fun saveBoardsList(boards: List<SavedBoard>, now: Long = System.currentTimeMillis()) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val existing = mutableMapOf<String, Pair<String, Int>>()
            db.rawQuery("SELECT id, name, sort_order FROM saved_boards WHERE deleted_at IS NULL", null).use { c ->
                while (c.moveToNext()) {
                    existing[c.getString(0)] = c.getString(1) to c.getInt(2)
                }
            }
            val newIds = boards.map { it.id }.toSet()
            existing.keys.filterNot { it in newIds }.forEach { removedId ->
                val cv = ContentValues().apply {
                    put("deleted_at", now)
                    put("updated_at", now)
                }
                db.update("saved_boards", cv, "id = ?", arrayOf(removedId))
            }
            boards.forEachIndexed { idx, b ->
                val prev = existing[b.id]
                if (prev == null || prev.first != b.name || prev.second != idx) {
                    val cv = ContentValues().apply {
                        put("id", b.id)
                        put("name", b.name)
                        put("created_at_seconds", b.createdAtSeconds)
                        put("sort_order", idx)
                        put("kind", b.type.name)
                        put("updated_at", now)
                        putNull("deleted_at")
                    }
                    db.insertWithOnConflict("saved_boards", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ------------------------------------------------------------------
    // Saved Articles
    // ------------------------------------------------------------------
    @Synchronized
    fun getActiveSavedArticles(): List<SavedArticleEntry> {
        val out = mutableListOf<SavedArticleEntry>()
        readableDatabase.rawQuery(
            "SELECT payload_json FROM saved_articles WHERE deleted_at IS NULL ORDER BY updated_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                parseSavedEntryJson(c.getString(0))?.let { out.add(it) }
            }
        }
        return out.sortedByDescending { it.savedAtSeconds }
    }

    @Synchronized
    fun saveSavedArticlesList(entries: List<SavedArticleEntry>, now: Long = System.currentTimeMillis()) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val existing = mutableMapOf<String, String>()
            db.rawQuery("SELECT id, payload_json FROM saved_articles WHERE deleted_at IS NULL", null).use { c ->
                while (c.moveToNext()) {
                    existing[c.getString(0)] = c.getString(1)
                }
            }
            val newIds = entries.map { it.article.id }.toSet()
            existing.keys.filterNot { it in newIds }.forEach { removedId ->
                val cv = ContentValues().apply {
                    put("deleted_at", now)
                    put("updated_at", now)
                }
                db.update("saved_articles", cv, "id = ?", arrayOf(removedId))
            }
            entries.forEach { entry ->
                val payload = savedEntryToJson(entry).toString()
                if (existing[entry.article.id] != payload) {
                    val cv = ContentValues().apply {
                        put("id", entry.article.id)
                        put("link", entry.article.link)
                        put("payload_json", payload)
                        put("updated_at", now)
                        putNull("deleted_at")
                    }
                    db.insertWithOnConflict("saved_articles", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ------------------------------------------------------------------
    // Podcast Channels
    // ------------------------------------------------------------------
    @Synchronized
    fun getActivePodcastChannels(): List<PodcastChannel> {
        val out = mutableListOf<PodcastChannel>()
        readableDatabase.rawQuery(
            "SELECT payload_json FROM podcast_channels WHERE deleted_at IS NULL ORDER BY sort_order ASC, updated_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                parsePodcastChannelJson(c.getString(0))?.let { out.add(it) }
            }
        }
        return out
    }

    @Synchronized
    fun savePodcastChannelsList(channels: List<PodcastChannel>, now: Long = System.currentTimeMillis()) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val existing = mutableMapOf<String, Pair<String, Int>>()
            db.rawQuery("SELECT id, payload_json, sort_order FROM podcast_channels WHERE deleted_at IS NULL", null).use { c ->
                while (c.moveToNext()) {
                    existing[c.getString(0)] = c.getString(1) to c.getInt(2)
                }
            }
            val newIds = channels.map { it.id }.toSet()
            existing.keys.filterNot { it in newIds }.forEach { removedId ->
                val cv = ContentValues().apply {
                    put("deleted_at", now)
                    put("updated_at", now)
                }
                db.update("podcast_channels", cv, "id = ?", arrayOf(removedId))
            }
            channels.forEachIndexed { idx, ch ->
                val payload = podcastChannelToJson(ch).toString()
                val prev = existing[ch.id]
                if (prev == null || prev.first != payload || prev.second != idx) {
                    val cv = ContentValues().apply {
                        put("id", ch.id)
                        put("feed_url", ch.feedUrl)
                        put("payload_json", payload)
                        put("sort_order", idx)
                        put("updated_at", now)
                        putNull("deleted_at")
                    }
                    db.insertWithOnConflict("podcast_channels", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ------------------------------------------------------------------
    // Podcast Episodes (local cache)
    // ------------------------------------------------------------------
    @Synchronized
    fun getPodcastEpisodes(): List<PodcastEpisode> {
        val out = mutableListOf<PodcastEpisode>()
        readableDatabase.rawQuery(
            "SELECT payload_json FROM podcast_episodes ORDER BY published_seconds DESC LIMIT 450",
            null
        ).use { c ->
            while (c.moveToNext()) {
                parsePodcastEpisodeJson(c.getString(0))?.let { out.add(it) }
            }
        }
        return out
    }

    @Synchronized
    fun savePodcastEpisodesList(episodes: List<PodcastEpisode>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("podcast_episodes", null, null)
            episodes.take(450).forEach { ep ->
                val cv = ContentValues().apply {
                    put("id", ep.id)
                    put("channel_id", ep.channelId)
                    put("payload_json", podcastEpisodeToJson(ep).toString())
                    put("published_seconds", ep.publishedSeconds)
                }
                db.insertWithOnConflict("podcast_episodes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ------------------------------------------------------------------
    // Podcast Played IDs & Playback Positions (synced via WebDAV)
    // ------------------------------------------------------------------
    @Synchronized
    fun getPlayedPodcastIds(): Set<String> {
        val out = mutableSetOf<String>()
        readableDatabase.rawQuery(
            "SELECT episode_id FROM podcast_played WHERE is_played = 1",
            null
        ).use { c ->
            while (c.moveToNext()) out.add(c.getString(0))
        }
        return out
    }

    @Synchronized
    fun savePlayedPodcastIds(ids: Set<String>, now: Long = System.currentTimeMillis()) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val existingPlayed = mutableSetOf<String>()
            db.rawQuery("SELECT episode_id FROM podcast_played WHERE is_played = 1", null).use { c ->
                while (c.moveToNext()) existingPlayed.add(c.getString(0))
            }
            (existingPlayed - ids).forEach { id ->
                val cv = ContentValues().apply {
                    put("episode_id", id)
                    put("is_played", 0)
                    put("updated_at", now)
                }
                db.insertWithOnConflict("podcast_played", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            (ids - existingPlayed).forEach { id ->
                val cv = ContentValues().apply {
                    put("episode_id", id)
                    put("is_played", 1)
                    put("updated_at", now)
                }
                db.insertWithOnConflict("podcast_played", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun getPodcastPositions(): Map<String, Long> {
        val out = mutableMapOf<String, Long>()
        readableDatabase.rawQuery(
            "SELECT episode_id, position_ms FROM podcast_positions WHERE position_ms > 0",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out[c.getString(0)] = c.getLong(1)
            }
        }
        return out
    }

    @Synchronized
    fun savePodcastPositions(positions: Map<String, Long>, now: Long = System.currentTimeMillis()) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val existing = mutableMapOf<String, Long>()
            db.rawQuery("SELECT episode_id, position_ms FROM podcast_positions", null).use { c ->
                while (c.moveToNext()) existing[c.getString(0)] = c.getLong(1)
            }
            positions.entries.toList().takeLast(300).forEach { (id, pos) ->
                if (existing[id] != pos) {
                    val cv = ContentValues().apply {
                        put("episode_id", id)
                        put("position_ms", pos)
                        put("updated_at", now)
                    }
                    db.insertWithOnConflict("podcast_positions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ------------------------------------------------------------------
    // WebDAV Sync Snapshot Export & Last-Write-Wins Merge
    // ------------------------------------------------------------------
    data class MergeSummary(
        val remoteWallpaperHash: String?,
        val remoteWallpaperUpdatedAt: Long,
        val localWallpaperHash: String?,
        val localWallpaperUpdatedAt: Long,
        val clockSettingsUpdated: Boolean,
        val podcastsUpdated: Boolean
    )

    @Synchronized
    fun exportSyncSnapshotJson(now: Long = System.currentTimeMillis()): JSONObject {
        val db = readableDatabase
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("app", "FeedLauncher")
        root.put("exportedAt", now)

        val wpHash = getSetting(SETTING_WALLPAPER_HASH).orEmpty()
        val wpUpdated = getSettingUpdatedAt(SETTING_WALLPAPER_HASH)
        root.put("wallpaperHash", wpHash)
        root.put("wallpaperUpdatedAt", wpUpdated)

        val recipesArr = JSONArray()
        db.rawQuery("SELECT id, source_url, payload_json, updated_at, deleted_at FROM recipes", null).use { c ->
            while (c.moveToNext()) {
                recipesArr.put(JSONObject().apply {
                    put("id", c.getString(0))
                    put("sourceUrl", c.getString(1))
                    put("payload", JSONObject(c.getString(2)))
                    put("updatedAt", c.getLong(3))
                    if (!c.isNull(4)) put("deletedAt", c.getLong(4))
                })
            }
        }
        root.put("recipes", recipesArr)

        val boardsArr = JSONArray()
        db.rawQuery("SELECT id, name, created_at_seconds, sort_order, updated_at, deleted_at, kind FROM saved_boards", null).use { c ->
            while (c.moveToNext()) {
                boardsArr.put(JSONObject().apply {
                    put("id", c.getString(0))
                    put("name", c.getString(1))
                    put("createdAtSeconds", c.getLong(2))
                    put("sortOrder", c.getInt(3))
                    put("kind", c.getString(6))
                    put("updatedAt", c.getLong(4))
                    if (!c.isNull(5)) put("deletedAt", c.getLong(5))
                })
            }
        }
        root.put("boards", boardsArr)

        val entriesArr = JSONArray()
        db.rawQuery("SELECT id, link, payload_json, updated_at, deleted_at FROM saved_articles", null).use { c ->
            while (c.moveToNext()) {
                entriesArr.put(JSONObject().apply {
                    put("id", c.getString(0))
                    put("link", c.getString(1))
                    put("payload", JSONObject(c.getString(2)))
                    put("updatedAt", c.getLong(3))
                    if (!c.isNull(4)) put("deletedAt", c.getLong(4))
                })
            }
        }
        root.put("savedArticles", entriesArr)

        val channelsArr = JSONArray()
        db.rawQuery("SELECT id, feed_url, payload_json, sort_order, updated_at, deleted_at FROM podcast_channels", null).use { c ->
            while (c.moveToNext()) {
                channelsArr.put(JSONObject().apply {
                    put("id", c.getString(0))
                    put("feedUrl", c.getString(1))
                    put("payload", JSONObject(c.getString(2)))
                    put("sortOrder", c.getInt(3))
                    put("updatedAt", c.getLong(4))
                    if (!c.isNull(5)) put("deletedAt", c.getLong(5))
                })
            }
        }
        root.put("podcastChannels", channelsArr)

        val playedArr = JSONArray()
        db.rawQuery("SELECT episode_id, is_played, updated_at FROM podcast_played", null).use { c ->
            while (c.moveToNext()) {
                playedArr.put(JSONObject().apply {
                    put("episodeId", c.getString(0))
                    put("isPlayed", c.getInt(1) == 1)
                    put("updatedAt", c.getLong(2))
                })
            }
        }
        root.put("podcastPlayed", playedArr)

        val posArr = JSONArray()
        db.rawQuery("SELECT episode_id, position_ms, updated_at FROM podcast_positions", null).use { c ->
            while (c.moveToNext()) {
                posArr.put(JSONObject().apply {
                    put("episodeId", c.getString(0))
                    put("positionMs", c.getLong(1))
                    put("updatedAt", c.getLong(2))
                })
            }
        }
        root.put("podcastPositions", posArr)

        val settingsArr = JSONArray()
        db.rawQuery("SELECT setting_key, setting_value, updated_at FROM app_settings", null).use { c ->
            while (c.moveToNext()) {
                val key = c.getString(0)
                if (key !in LOCAL_ONLY_SETTINGS) {
                    settingsArr.put(JSONObject().apply {
                        put("key", key)
                        put("value", c.getString(1))
                        put("updatedAt", c.getLong(2))
                    })
                }
            }
        }
        root.put("settings", settingsArr)

        return root
    }

    @Synchronized
    fun mergeRemoteSnapshotJson(remote: JSONObject): MergeSummary {
        val db = writableDatabase
        val localWpHashBefore = getSetting(SETTING_WALLPAPER_HASH)?.takeIf { it.isNotBlank() }
        val localWpUpdatedBefore = getSettingUpdatedAt(SETTING_WALLPAPER_HASH)
        val remoteWpHash = remote.optString("wallpaperHash").takeIf { it.isNotBlank() }
        val remoteWpUpdated = remote.optLong("wallpaperUpdatedAt", 0L)
        var clockUpdated = false
        var podcastsUpdated = false

        db.beginTransaction()
        try {
            val recipesArr = remote.optJSONArray("recipes") ?: JSONArray()
            for (i in 0 until recipesArr.length()) {
                val obj = recipesArr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val payload = obj.optJSONObject("payload") ?: continue
                val rUpdated = obj.optLong("updatedAt", 0L)
                if (id.isBlank()) continue
                val localUpdated = queryUpdatedAt(db, "recipes", "id", id)
                if (localUpdated == null || rUpdated > localUpdated) {
                    val cv = ContentValues().apply {
                        put("id", id)
                        put("source_url", obj.optString("sourceUrl"))
                        put("payload_json", payload.toString())
                        put("updated_at", rUpdated)
                        if (obj.has("deletedAt") && !obj.isNull("deletedAt")) {
                            put("deleted_at", obj.optLong("deletedAt"))
                        } else {
                            putNull("deleted_at")
                        }
                    }
                    db.insertWithOnConflict("recipes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }

            val boardsArr = remote.optJSONArray("boards") ?: JSONArray()
            for (i in 0 until boardsArr.length()) {
                val obj = boardsArr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val name = obj.optString("name")
                val rUpdated = obj.optLong("updatedAt", 0L)
                if (id.isBlank() || name.isBlank()) continue
                val localUpdated = queryUpdatedAt(db, "saved_boards", "id", id)
                if (localUpdated == null || rUpdated > localUpdated) {
                    val cv = ContentValues().apply {
                        put("id", id)
                        put("name", name)
                        put("created_at_seconds", obj.optLong("createdAtSeconds", 0L))
                        put("sort_order", obj.optInt("sortOrder", 0))
                        put("kind", boardTypeOf(obj.optString("kind")).name)
                        put("updated_at", rUpdated)
                        if (obj.has("deletedAt") && !obj.isNull("deletedAt")) {
                            put("deleted_at", obj.optLong("deletedAt"))
                        } else {
                            putNull("deleted_at")
                        }
                    }
                    db.insertWithOnConflict("saved_boards", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }

            val entriesArr = remote.optJSONArray("savedArticles") ?: JSONArray()
            for (i in 0 until entriesArr.length()) {
                val obj = entriesArr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val payload = obj.optJSONObject("payload") ?: continue
                val rUpdated = obj.optLong("updatedAt", 0L)
                if (id.isBlank()) continue
                val localUpdated = queryUpdatedAt(db, "saved_articles", "id", id)
                if (localUpdated == null || rUpdated > localUpdated) {
                    val cv = ContentValues().apply {
                        put("id", id)
                        put("link", obj.optString("link"))
                        put("payload_json", payload.toString())
                        put("updated_at", rUpdated)
                        if (obj.has("deletedAt") && !obj.isNull("deletedAt")) {
                            put("deleted_at", obj.optLong("deletedAt"))
                        } else {
                            putNull("deleted_at")
                        }
                    }
                    db.insertWithOnConflict("saved_articles", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }

            val channelsArr = remote.optJSONArray("podcastChannels") ?: JSONArray()
            for (i in 0 until channelsArr.length()) {
                val obj = channelsArr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val feedUrl = obj.optString("feedUrl")
                val payload = obj.optJSONObject("payload") ?: continue
                val rUpdated = obj.optLong("updatedAt", 0L)
                if (id.isBlank() || feedUrl.isBlank()) continue
                val localUpdated = queryUpdatedAt(db, "podcast_channels", "id", id)
                if (localUpdated == null || rUpdated > localUpdated) {
                    podcastsUpdated = true
                    val cv = ContentValues().apply {
                        put("id", id)
                        put("feed_url", feedUrl)
                        put("payload_json", payload.toString())
                        put("sort_order", obj.optInt("sortOrder", 0))
                        put("updated_at", rUpdated)
                        if (obj.has("deletedAt") && !obj.isNull("deletedAt")) {
                            put("deleted_at", obj.optLong("deletedAt"))
                        } else {
                            putNull("deleted_at")
                        }
                    }
                    db.insertWithOnConflict("podcast_channels", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }

            val playedArr = remote.optJSONArray("podcastPlayed") ?: JSONArray()
            for (i in 0 until playedArr.length()) {
                val obj = playedArr.optJSONObject(i) ?: continue
                val epId = obj.optString("episodeId")
                val rUpdated = obj.optLong("updatedAt", 0L)
                if (epId.isBlank()) continue
                val localUpdated = queryUpdatedAt(db, "podcast_played", "episode_id", epId)
                if (localUpdated == null || rUpdated > localUpdated) {
                    val cv = ContentValues().apply {
                        put("episode_id", epId)
                        put("is_played", if (obj.optBoolean("isPlayed", true)) 1 else 0)
                        put("updated_at", rUpdated)
                    }
                    db.insertWithOnConflict("podcast_played", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }

            val posArr = remote.optJSONArray("podcastPositions") ?: JSONArray()
            for (i in 0 until posArr.length()) {
                val obj = posArr.optJSONObject(i) ?: continue
                val epId = obj.optString("episodeId")
                val rUpdated = obj.optLong("updatedAt", 0L)
                if (epId.isBlank()) continue
                val localUpdated = queryUpdatedAt(db, "podcast_positions", "episode_id", epId)
                if (localUpdated == null || rUpdated > localUpdated) {
                    val cv = ContentValues().apply {
                        put("episode_id", epId)
                        put("position_ms", obj.optLong("positionMs", 0L))
                        put("updated_at", rUpdated)
                    }
                    db.insertWithOnConflict("podcast_positions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }

            val settingsArr = remote.optJSONArray("settings") ?: JSONArray()
            for (i in 0 until settingsArr.length()) {
                val obj = settingsArr.optJSONObject(i) ?: continue
                val key = obj.optString("key")
                val value = obj.optString("value")
                val rUpdated = obj.optLong("updatedAt", 0L)
                if (key.isBlank() || key in LOCAL_ONLY_SETTINGS || key == SETTING_WALLPAPER_HASH) continue
                val localUpdated = queryUpdatedAt(db, "app_settings", "setting_key", key)
                if (localUpdated == null || rUpdated > localUpdated) {
                    val cv = ContentValues().apply {
                        put("setting_key", key)
                        put("setting_value", value)
                        put("updated_at", rUpdated)
                    }
                    db.insertWithOnConflict("app_settings", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                    if (key.startsWith("clock_")) {
                        clockUpdated = true
                    }
                }
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        return MergeSummary(
            remoteWallpaperHash = remoteWpHash,
            remoteWallpaperUpdatedAt = remoteWpUpdated,
            localWallpaperHash = localWpHashBefore,
            localWallpaperUpdatedAt = localWpUpdatedBefore,
            clockSettingsUpdated = clockUpdated,
            podcastsUpdated = podcastsUpdated
        )
    }

    private fun queryUpdatedAt(db: SQLiteDatabase, table: String, keyCol: String, keyVal: String): Long? {
        db.rawQuery("SELECT updated_at FROM $table WHERE $keyCol = ?", arrayOf(keyVal)).use { c ->
            return if (c.moveToFirst()) c.getLong(0) else null
        }
    }

    private fun recipeToJson(r: Recipe): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("title", r.title)
        put("sourceUrl", r.sourceUrl)
        put("domain", r.domain)
        put("imageUrl", r.imageUrl.orEmpty())
        put("description", r.description)
        put("prepTime", r.prepTime)
        put("cookTime", r.cookTime)
        put("totalTime", r.totalTime)
        put("servings", r.servings)
        put("addedAtSeconds", r.addedAtSeconds)
        put("boardId", r.boardId.orEmpty())
        put("ingredients", JSONArray().apply {
            r.ingredients.forEach { ing ->
                put(JSONObject().apply {
                    put("text", ing.text)
                    put("isSectionHeader", ing.isSectionHeader)
                })
            }
        })
        put("steps", JSONArray().apply {
            r.steps.forEach { st ->
                put(JSONObject().apply {
                    put("number", st.number)
                    put("text", st.text)
                    put("isSectionHeader", st.isSectionHeader)
                })
            }
        })
        put("checkedIngredients", JSONArray().apply {
            r.checkedIngredients.sorted().forEach { put(it) }
        })
    }

    private fun boardTypeOf(raw: String?): BoardType =
        runCatching { BoardType.valueOf(raw ?: "") }.getOrDefault(BoardType.ARTICLES)

    private fun parseRecipeJson(raw: String): Recipe? = try {
        val obj = JSONObject(raw)
        val title = obj.optString("title")
        if (title.isBlank()) null else {
            val ingArr = obj.optJSONArray("ingredients") ?: JSONArray()
            val ingredients = (0 until ingArr.length()).mapNotNull { idx ->
                val ingObj = ingArr.optJSONObject(idx) ?: return@mapNotNull null
                val txt = ingObj.optString("text")
                if (txt.isBlank()) null else RecipeIngredient(txt, ingObj.optBoolean("isSectionHeader", false))
            }
            val stepsArr = obj.optJSONArray("steps") ?: JSONArray()
            val steps = (0 until stepsArr.length()).mapNotNull { idx ->
                val stObj = stepsArr.optJSONObject(idx) ?: return@mapNotNull null
                val txt = stObj.optString("text")
                if (txt.isBlank()) null else RecipeStep(stObj.optInt("number", idx + 1), txt, stObj.optBoolean("isSectionHeader", false))
            }
            val chArr = obj.optJSONArray("checkedIngredients") ?: JSONArray()
            val checked = (0 until chArr.length()).map { chArr.optInt(it) }.toSet()
            Recipe(
                id = obj.optString("id"),
                title = title,
                sourceUrl = obj.optString("sourceUrl"),
                domain = obj.optString("domain"),
                imageUrl = obj.optString("imageUrl").takeIf { it.isNotBlank() },
                description = obj.optString("description"),
                prepTime = obj.optString("prepTime"),
                cookTime = obj.optString("cookTime"),
                totalTime = obj.optString("totalTime"),
                servings = obj.optString("servings"),
                ingredients = ingredients,
                steps = steps,
                checkedIngredients = checked,
                addedAtSeconds = obj.optLong("addedAtSeconds", System.currentTimeMillis() / 1000L),
                boardId = obj.optString("boardId").takeIf { it.isNotBlank() }
            )
        }
    } catch (_: Exception) {
        null
    }

    private fun savedEntryToJson(e: SavedArticleEntry): JSONObject = JSONObject().apply {
        put("boardIds", JSONArray().apply { e.boardIds.sorted().forEach { put(it) } })
        put("savedAtSeconds", e.savedAtSeconds)
        put("article", JSONObject().apply {
            put("id", e.article.id)
            put("title", e.article.title)
            put("link", e.article.link)
            put("domain", e.article.domain)
            put("author", e.article.author.orEmpty())
            put("sourceTitle", e.article.sourceTitle)
            put("sourceId", e.article.sourceId)
            put("sourceIconUrl", e.article.sourceIconUrl.orEmpty())
            put("publishedSeconds", e.article.publishedSeconds)
            put("snippet", e.article.snippet)
            put("htmlContent", e.article.htmlContent)
            put("imageUrl", e.article.imageUrl.orEmpty())
            put("isRead", e.article.isRead)
        })
    }

    private fun parseSavedEntryJson(raw: String): SavedArticleEntry? {
        return try {
        val obj = JSONObject(raw)
        val aObj = obj.optJSONObject("article") ?: return null
        val id = aObj.optString("id")
        val title = aObj.optString("title")
        if (id.isBlank() || title.isBlank()) return null
        val bIdsArr = obj.optJSONArray("boardIds") ?: JSONArray()
        val bIds = (0 until bIdsArr.length()).mapNotNull { idx ->
            bIdsArr.optString(idx).takeIf { it.isNotBlank() }
        }.toSet()
        SavedArticleEntry(
            article = Article(
                id = id,
                title = title,
                link = aObj.optString("link"),
                domain = aObj.optString("domain"),
                author = aObj.optString("author").takeIf { it.isNotBlank() },
                sourceTitle = aObj.optString("sourceTitle", com.feedlauncher.app.FeedLauncherApplication.str(com.feedlauncher.app.R.string.common_saved)),
                sourceId = aObj.optString("sourceId", "saved"),
                sourceIconUrl = aObj.optString("sourceIconUrl").takeIf { it.isNotBlank() },
                publishedSeconds = aObj.optLong("publishedSeconds", 0L),
                snippet = aObj.optString("snippet"),
                htmlContent = aObj.optString("htmlContent"),
                imageUrl = aObj.optString("imageUrl").takeIf { it.isNotBlank() },
                isRead = aObj.optBoolean("isRead", false),
                isSaved = true
            ),
            boardIds = bIds,
            savedAtSeconds = obj.optLong("savedAtSeconds", 0L)
        )
        } catch (_: Exception) {
            null
        }
    }

    private fun podcastChannelToJson(c: PodcastChannel): JSONObject = JSONObject().apply {
        put("id", c.id)
        put("title", c.title)
        put("feedUrl", c.feedUrl)
        put("siteUrl", c.siteUrl)
        put("author", c.author)
        put("description", c.description)
        put("imageUrl", c.imageUrl.orEmpty())
        put("sourceType", c.sourceType.name)
        put("addedAtSeconds", c.addedAtSeconds)
    }

    private fun parsePodcastChannelJson(raw: String): PodcastChannel? = try {
        val obj = JSONObject(raw)
        val id = obj.optString("id")
        val feedUrl = obj.optString("feedUrl")
        if (id.isBlank() || feedUrl.isBlank()) null else {
            val type = try {
                PodcastSourceType.valueOf(obj.optString("sourceType", PodcastSourceType.RSS_AUDIO.name))
            } catch (_: Exception) {
                PodcastSourceType.RSS_AUDIO
            }
            PodcastChannel(
                id = id,
                title = obj.optString("title").ifBlank { feedUrl },
                feedUrl = feedUrl,
                siteUrl = obj.optString("siteUrl"),
                author = obj.optString("author"),
                description = obj.optString("description"),
                imageUrl = obj.optString("imageUrl").takeIf { it.isNotBlank() },
                sourceType = type,
                addedAtSeconds = obj.optLong("addedAtSeconds", System.currentTimeMillis() / 1000L)
            )
        }
    } catch (_: Exception) {
        null
    }

    private fun podcastEpisodeToJson(e: PodcastEpisode): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("channelId", e.channelId)
        put("channelTitle", e.channelTitle)
        put("title", e.title)
        put("description", e.description)
        put("audioUrl", e.audioUrl.orEmpty())
        put("videoUrl", e.videoUrl.orEmpty())
        put("videoId", e.videoId.orEmpty())
        put("imageUrl", e.imageUrl.orEmpty())
        put("publishedSeconds", e.publishedSeconds)
        put("durationSeconds", e.durationSeconds)
        put("sourceType", e.sourceType.name)
        put("isVideoEnclosure", e.isVideoEnclosure)
    }

    private fun parsePodcastEpisodeJson(raw: String): PodcastEpisode? = try {
        val obj = JSONObject(raw)
        val id = obj.optString("id")
        val title = obj.optString("title")
        if (id.isBlank() || title.isBlank()) null else {
            val type = try {
                PodcastSourceType.valueOf(obj.optString("sourceType", PodcastSourceType.RSS_AUDIO.name))
            } catch (_: Exception) {
                PodcastSourceType.RSS_AUDIO
            }
            PodcastEpisode(
                id = id,
                channelId = obj.optString("channelId"),
                channelTitle = obj.optString("channelTitle"),
                title = title,
                description = obj.optString("description"),
                audioUrl = obj.optString("audioUrl").takeIf { it.isNotBlank() },
                videoUrl = obj.optString("videoUrl").takeIf { it.isNotBlank() },
                videoId = obj.optString("videoId").takeIf { it.isNotBlank() },
                imageUrl = obj.optString("imageUrl").takeIf { it.isNotBlank() },
                publishedSeconds = obj.optLong("publishedSeconds", 0L),
                durationSeconds = obj.optLong("durationSeconds", 0L),
                sourceType = type,
                isVideoEnclosure = obj.optBoolean("isVideoEnclosure", false)
            )
        }
    } catch (_: Exception) {
        null
    }

    companion object {
        private const val DB_NAME = "feedlauncher.db"
        private const val DB_VERSION = 2

        const val SETTING_WALLPAPER_HASH = "clock_wallpaper_hash"
        const val SETTING_WALLPAPER_LOCAL_PATH = "clock_custom_wallpaper_path"

        private val LOCAL_ONLY_SETTINGS = setOf(
            SETTING_WALLPAPER_LOCAL_PATH
        )

        @Volatile
        private var INSTANCE: LocalSqliteStore? = null

        fun getInstance(context: Context): LocalSqliteStore {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocalSqliteStore(context).also { INSTANCE = it }
            }
        }
    }
}
