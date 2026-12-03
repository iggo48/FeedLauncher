package com.feedlauncher.app.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object BackupManager {

    private const val BACKUP_FILENAME = "FeedLauncherBackup.json"
    private const val LEGACY_BACKUP_FILENAME = "FeedBookBackup.json"

    private fun legacyBackupFile(context: Context): File {
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val targetDir = if (downloadsDir != null) {
            if (!downloadsDir.exists()) downloadsDir.mkdirs()
            downloadsDir
        } else {
            context.getExternalFilesDir(null) ?: context.filesDir
        }
        return File(targetDir, BACKUP_FILENAME)
    }

    private fun appFallbackFile(context: Context): File {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        return File(dir, BACKUP_FILENAME)
    }

    fun hasBackupFile(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val uri = findMediaStoreBackupUri(context)
                if (uri != null) return true
            } catch (_: Exception) {
                // fallback
            }
        }
        val f = legacyBackupFile(context)
        if (f.exists() && f.length() > 10L) return true
        val fb = appFallbackFile(context)
        return fb.exists() && fb.length() > 10L
    }

    fun backupPath(context: Context): String = legacyBackupFile(context).absolutePath

    private fun findMediaStoreBackupUri(context: Context, filename: String = BACKUP_FILENAME): android.net.Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME)
        val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ?"
        val selectionArgs = arrayOf(filename)
        context.contentResolver.query(collection, projection, selection, selectionArgs, "${MediaStore.Downloads.DATE_MODIFIED} DESC")?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                val id = cursor.getLong(idCol)
                return ContentUris.withAppendedId(collection, id)
            }
        }
        return null
    }

    suspend fun exportBackup(
        context: Context,
        recipes: List<Recipe>,
        boards: List<SavedBoard>,
        entries: List<SavedArticleEntry>,
        podcastChannels: List<PodcastChannel> = emptyList(),
        playedPodcastIds: Set<String> = emptySet(),
        subscriptionOrder: List<String> = emptyList()
    ): String = withContext(Dispatchers.IO) {
        val root = JSONObject().apply {
            put("version", 1)
            put("exportedAtSeconds", System.currentTimeMillis() / 1000L)

            val boardsArr = JSONArray()
            boards.forEach { b ->
                boardsArr.put(JSONObject().apply {
                    put("id", b.id)
                    put("name", b.name)
                    put("createdAtSeconds", b.createdAtSeconds)
                    put("type", b.type.name)
                })
            }
            put("boards", boardsArr)

            val entriesArr = JSONArray()
            entries.forEach { e ->
                val bIds = JSONArray().apply { e.boardIds.forEach { put(it) } }
                entriesArr.put(JSONObject().apply {
                    put("boardIds", bIds)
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
                })
            }
            put("savedEntries", entriesArr)

            val recipesArr = JSONArray()
            recipes.forEach { r ->
                recipesArr.put(JSONObject().apply {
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
                        r.checkedIngredients.forEach { put(it) }
                    })
                })
            }
            put("recipes", recipesArr)

            val podcastsArr = JSONArray()
            podcastChannels.forEach { c ->
                podcastsArr.put(JSONObject().apply {
                    put("id", c.id)
                    put("title", c.title)
                    put("feedUrl", c.feedUrl)
                    put("siteUrl", c.siteUrl)
                    put("author", c.author)
                    put("description", c.description)
                    put("imageUrl", c.imageUrl.orEmpty())
                    put("sourceType", c.sourceType.name)
                    put("addedAtSeconds", c.addedAtSeconds)
                })
            }
            put("podcastChannels", podcastsArr)
            put("playedPodcastIds", JSONArray().apply { playedPodcastIds.forEach { put(it) } })
            put("subscriptionOrder", JSONArray().apply { subscriptionOrder.forEach { put(it) } })
        }

        val jsonText = root.toString(2)
        val bytes = jsonText.toByteArray(Charsets.UTF_8)

        // Always keep an app-local copy as fallback
        try {
            appFallbackFile(context).writeBytes(bytes)
        } catch (_: Exception) {
            // ignore
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val resolver = context.contentResolver
                val existingUri = findMediaStoreBackupUri(context)
                val targetUri = existingUri ?: resolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, BACKUP_FILENAME)
                        put(MediaStore.Downloads.MIME_TYPE, "application/json")
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                )
                if (targetUri != null) {
                    resolver.openOutputStream(targetUri, "wt")?.use { os ->
                        os.write(bytes)
                        os.flush()
                    }
                    return@withContext targetUri.toString()
                }
            } catch (_: Exception) {
                // Fall back to legacy file write below
            }
        }

        val file = legacyBackupFile(context)
        file.writeBytes(bytes)
        file.absolutePath
    }

    data class RestoredBackup(
        val recipes: List<Recipe>,
        val boards: List<SavedBoard>,
        val entries: List<SavedArticleEntry>,
        val podcastChannels: List<PodcastChannel> = emptyList(),
        val playedPodcastIds: Set<String> = emptySet(),
        val subscriptionOrder: List<String> = emptyList()
    )

    suspend fun importBackup(context: Context): RestoredBackup? = withContext(Dispatchers.IO) {
        var raw: String? = null

        val candidateNames = listOf(BACKUP_FILENAME, LEGACY_BACKUP_FILENAME)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            for (name in candidateNames) {
                if (!raw.isNullOrBlank()) break
                try {
                    val uri = findMediaStoreBackupUri(context, name)
                    if (uri != null) {
                        raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }
                } catch (_: Exception) {
                    // fallback
                }
            }
        }

        if (raw.isNullOrBlank()) {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            for (name in candidateNames) {
                if (!raw.isNullOrBlank()) break
                val file = if (downloadsDir != null) File(downloadsDir, name) else File(context.filesDir, name)
                if (file.exists() && file.length() > 10L) {
                    try {
                        raw = file.readText(Charsets.UTF_8)
                    } catch (_: Exception) {
                        // fallback
                    }
                }
            }
        }

        if (raw.isNullOrBlank()) {
            val fb = appFallbackFile(context)
            if (fb.exists() && fb.length() > 10L) {
                try {
                    raw = fb.readText(Charsets.UTF_8)
                } catch (_: Exception) {
                    // ignore
                }
            }
        }

        if (raw.isNullOrBlank()) return@withContext null
        val root = JSONObject(raw)

        val boards = mutableListOf<SavedBoard>()
        val boardsArr = root.optJSONArray("boards") ?: JSONArray()
        for (i in 0 until boardsArr.length()) {
            val obj = boardsArr.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val name = obj.optString("name")
            if (id.isNotBlank() && name.isNotBlank()) {
                boards.add(
                    SavedBoard(
                        id = id,
                        name = name,
                        createdAtSeconds = obj.optLong("createdAtSeconds", 0L),
                        type = runCatching { BoardType.valueOf(obj.optString("type")) }.getOrDefault(BoardType.ARTICLES)
                    )
                )
            }
        }

        val entries = mutableListOf<SavedArticleEntry>()
        val entriesArr = root.optJSONArray("savedEntries") ?: JSONArray()
        for (i in 0 until entriesArr.length()) {
            val obj = entriesArr.optJSONObject(i) ?: continue
            val aObj = obj.optJSONObject("article") ?: continue
            val id = aObj.optString("id")
            val title = aObj.optString("title")
            if (id.isBlank() || title.isBlank()) continue
            val bIdsArr = obj.optJSONArray("boardIds") ?: JSONArray()
            val bIds = (0 until bIdsArr.length()).mapNotNull { idx -> bIdsArr.optString(idx).takeIf { it.isNotBlank() } }.toSet()
            val art = Article(
                id = id,
                title = title,
                link = aObj.optString("link"),
                domain = aObj.optString("domain"),
                author = aObj.optString("author").takeIf { it.isNotBlank() },
                sourceTitle = aObj.optString("sourceTitle", context.getString(com.feedlauncher.app.R.string.common_saved)),
                sourceId = aObj.optString("sourceId", "saved"),
                sourceIconUrl = aObj.optString("sourceIconUrl").takeIf { it.isNotBlank() },
                publishedSeconds = aObj.optLong("publishedSeconds", 0L),
                snippet = aObj.optString("snippet"),
                htmlContent = aObj.optString("htmlContent"),
                imageUrl = aObj.optString("imageUrl").takeIf { it.isNotBlank() },
                isRead = aObj.optBoolean("isRead", false),
                isSaved = true
            )
            entries.add(SavedArticleEntry(article = art, boardIds = bIds, savedAtSeconds = obj.optLong("savedAtSeconds", 0L)))
        }

        val recipes = mutableListOf<Recipe>()
        val recipesArr = root.optJSONArray("recipes") ?: JSONArray()
        for (i in 0 until recipesArr.length()) {
            val obj = recipesArr.optJSONObject(i) ?: continue
            val title = obj.optString("title").trim()
            if (title.isBlank()) continue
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
            recipes.add(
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
            )
        }

        val podcastChannels = mutableListOf<PodcastChannel>()
        val podcastsArr = root.optJSONArray("podcastChannels") ?: JSONArray()
        for (i in 0 until podcastsArr.length()) {
            val obj = podcastsArr.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val feedUrl = obj.optString("feedUrl")
            if (id.isBlank() || feedUrl.isBlank()) continue
            val sourceType = try {
                PodcastSourceType.valueOf(obj.optString("sourceType", PodcastSourceType.RSS_AUDIO.name))
            } catch (_: Exception) {
                PodcastSourceType.RSS_AUDIO
            }
            podcastChannels.add(
                PodcastChannel(
                    id = id,
                    title = obj.optString("title").ifBlank { feedUrl },
                    feedUrl = feedUrl,
                    siteUrl = obj.optString("siteUrl"),
                    author = obj.optString("author"),
                    description = obj.optString("description"),
                    imageUrl = obj.optString("imageUrl").takeIf { it.isNotBlank() },
                    sourceType = sourceType,
                    addedAtSeconds = obj.optLong("addedAtSeconds", System.currentTimeMillis() / 1000L)
                )
            )
        }

        val playedArr = root.optJSONArray("playedPodcastIds") ?: JSONArray()
        val playedIds = (0 until playedArr.length())
            .mapNotNull { idx -> playedArr.optString(idx).takeIf { it.isNotBlank() } }
            .toSet()

        val subOrderArr = root.optJSONArray("subscriptionOrder") ?: JSONArray()
        val subOrder = (0 until subOrderArr.length())
            .mapNotNull { idx -> subOrderArr.optString(idx).takeIf { it.isNotBlank() } }

        RestoredBackup(
            recipes = recipes,
            boards = boards,
            entries = entries,
            podcastChannels = podcastChannels,
            playedPodcastIds = playedIds,
            subscriptionOrder = subOrder
        )
    }
}
