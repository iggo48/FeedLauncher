package com.feedlauncher.app.data

import com.feedlauncher.app.R
import com.feedlauncher.app.FeedLauncherApplication.Companion.str
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class FreshRssClient {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile
    private var cachedAnchorItemId: String? = null

    private fun encodeStreamPath(streamId: String): String {
        return streamId.split("/").joinToString("/") { segment ->
            URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
        }
    }

    fun normalizeApiBase(rawUrl: String): String {
        var cleaned = rawUrl.trim().trimEnd('/')
        if (!cleaned.startsWith("http://", ignoreCase = true) &&
            !cleaned.startsWith("https://", ignoreCase = true)
        ) {
            cleaned = "http://$cleaned"
        }
        return if (cleaned.endsWith("/api/greader.php", ignoreCase = true)) {
            cleaned
        } else {
            "$cleaned/api/greader.php"
        }
    }

    private fun extractServerOrigin(apiBase: String): String {
        return try {
            val uri = URI(apiBase)
            val portPart = if (uri.port != -1) ":${uri.port}" else ""
            "${uri.scheme}://${uri.host}$portPart"
        } catch (_: Exception) {
            apiBase.substringBefore("/api/greader.php")
        }
    }

    private fun resolveUrl(apiBase: String, raw: String?): String? {
        return rewriteIconUrlForApiBase(apiBase, raw)
    }

    suspend fun login(serverUrl: String, username: String, apiPassword: String): String =
        withContext(Dispatchers.IO) {
            val apiBase = normalizeApiBase(serverUrl)
            val body = FormBody.Builder()
                .add("Email", username.trim())
                .add("Passwd", apiPassword)
                .build()

            val request = Request.Builder()
                .url("$apiBase/accounts/ClientLogin")
                .post(body)
                .build()

            httpClient.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException(str(R.string.freshrss_err_login, response.code))
                }
                val authLine = text.lineSequence()
                    .firstOrNull { it.startsWith("Auth=") }
                    ?.substringAfter("Auth=")
                    ?.trim()

                if (authLine.isNullOrBlank()) {
                    throw IOException(str(R.string.freshrss_err_no_auth))
                }
                authLine
            }
        }

    private suspend fun getActionToken(apiBase: String, authToken: String): String =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$apiBase/reader/api/0/token")
                .header("Authorization", "GoogleLogin auth=$authToken")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException(str(R.string.freshrss_err_token, response.code))
                }
                response.body?.string()?.trim().orEmpty()
            }
        }

    data class SubscriptionsSnapshot(
        val subscriptions: List<FeedSubscription>,
        val unreadCounts: Map<String, Int>,
        val serverCategories: List<FeedCategory>
    )

    suspend fun fetchSubscriptionsSnapshot(
        serverUrl: String,
        authToken: String
    ): SubscriptionsSnapshot = withContext(Dispatchers.IO) {
        val apiBase = normalizeApiBase(serverUrl)

        val unreadCounts = fetchUnreadCountsInternal(apiBase, authToken)
        val tagCategories = fetchTagCategoriesInternal(apiBase, authToken, unreadCounts)

        val request = Request.Builder()
            .url("$apiBase/reader/api/0/subscription/list?output=json")
            .header("Authorization", "GoogleLogin auth=$authToken")
            .get()
            .build()

        val subscriptions = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException(str(R.string.freshrss_err_subs, response.code))
            }
            val json = JSONObject(response.body?.string().orEmpty())
            val array = json.optJSONArray("subscriptions") ?: JSONArray()
            val list = mutableListOf<FeedSubscription>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val catsArr = obj.optJSONArray("categories") ?: JSONArray()
                val cats = mutableListOf<FeedCategory>()
                for (c in 0 until catsArr.length()) {
                    val catObj = catsArr.optJSONObject(c) ?: continue
                    val catId = catObj.optString("id")
                    val catLabel = catObj.optString("label")
                    if (catId.isNotBlank() && catLabel.isNotBlank() && !isInternalFeedBookLabel(catLabel) && !isInternalFeedBookLabel(catId)) {
                        cats.add(
                            FeedCategory(
                                id = catId,
                                label = catLabel,
                                unreadCount = unreadCounts[catId] ?: 0
                            )
                        )
                    }
                }
                list.add(
                    FeedSubscription(
                        id = id,
                        title = obj.optString("title", str(R.string.common_untitled)),
                        url = obj.optString("url"),
                        htmlUrl = obj.optString("htmlUrl"),
                        iconUrl = resolveUrl(apiBase, obj.optString("iconUrl")),
                        categories = cats,
                        unreadCount = unreadCounts[id] ?: 0
                    )
                )
            }
            list.sortedBy { it.title.lowercase() }
        }

        val mergedCatsByLabel = linkedMapOf<String, FeedCategory>()
        tagCategories.forEach { cat ->
            mergedCatsByLabel[cat.label.lowercase()] = cat
        }
        subscriptions.forEach { sub ->
            sub.categories.filterNot { isInternalFeedBookLabel(it.label) || isInternalFeedBookLabel(it.id) }.forEach { cat ->
                mergedCatsByLabel[cat.label.lowercase()] = cat.copy(
                    unreadCount = unreadCounts[cat.id] ?: cat.unreadCount
                )
            }
        }

        SubscriptionsSnapshot(
            subscriptions = subscriptions,
            unreadCounts = unreadCounts,
            serverCategories = mergedCatsByLabel.values.sortedBy { it.label.lowercase() }
        )
    }

    private fun fetchTagCategoriesInternal(
        apiBase: String,
        authToken: String,
        unreadCounts: Map<String, Int>
    ): List<FeedCategory> {
        val request = Request.Builder()
            .url("$apiBase/reader/api/0/tag/list?output=json")
            .header("Authorization", "GoogleLogin auth=$authToken")
            .get()
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val json = JSONObject(response.body?.string().orEmpty())
                val arr = json.optJSONArray("tags") ?: JSONArray()
                val result = mutableListOf<FeedCategory>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    if (id.contains("/label/")) {
                        val label = id.substringAfter("/label/").trim()
                        if (label.isNotBlank() && !isInternalFeedBookLabel(label)) {
                            result.add(
                                FeedCategory(
                                    id = id,
                                    label = label,
                                    unreadCount = unreadCounts[id] ?: 0
                                )
                            )
                        }
                    }
                }
                result
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun fetchUnreadCountsInternal(apiBase: String, authToken: String): Map<String, Int> {
        val request = Request.Builder()
            .url("$apiBase/reader/api/0/unread-count?output=json")
            .header("Authorization", "GoogleLogin auth=$authToken")
            .get()
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyMap()
                val json = JSONObject(response.body?.string().orEmpty())
                val arr = json.optJSONArray("unreadcounts") ?: JSONArray()
                val map = mutableMapOf<String, Int>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val count = obj.optInt("count", 0)
                    if (id.isNotBlank()) {
                        map[id] = count
                    }
                }
                map
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun fetchStream(
        serverUrl: String,
        authToken: String,
        streamId: String = STREAM_READING_LIST,
        unreadOnly: Boolean = false,
        continuation: String? = null,
        count: Int = 30,
        iconByFeedId: Map<String, String?> = emptyMap(),
        savedIds: Set<String> = emptySet()
    ): StreamResponse = withContext(Dispatchers.IO) {
        val apiBase = normalizeApiBase(serverUrl)
        val encodedStream = streamId.split("/").joinToString("/") { segment ->
            URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
        }
        val urlBuilder = StringBuilder("$apiBase/reader/api/0/stream/contents/$encodedStream?output=json&n=$count")
        if (unreadOnly) {
            urlBuilder.append("&xt=").append(URLEncoder.encode(TAG_READ, "UTF-8"))
        }
        if (!continuation.isNullOrBlank()) {
            urlBuilder.append("&c=").append(URLEncoder.encode(continuation, "UTF-8"))
        }

        val request = Request.Builder()
            .url(urlBuilder.toString())
            .header("Authorization", "GoogleLogin auth=$authToken")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException(str(R.string.freshrss_err_stream, response.code))
            }
            val json = JSONObject(response.body?.string().orEmpty())
            val nextCont = json.optString("continuation").takeIf { it.isNotBlank() }
            val itemsArr = json.optJSONArray("items") ?: JSONArray()
            val articles = mutableListOf<Article>()

            for (i in 0 until itemsArr.length()) {
                val obj = itemsArr.optJSONObject(i) ?: continue
                articles.add(parseArticle(obj, iconByFeedId, savedIds))
            }

            if (articles.isNotEmpty() && cachedAnchorItemId.isNullOrBlank()) {
                articles.firstOrNull { it.id.isNotBlank() }?.let { cachedAnchorItemId = it.id }
            }
            StreamResponse(items = articles, continuation = nextCont)
        }
    }

    private fun parseArticle(
        obj: JSONObject,
        iconByFeedId: Map<String, String?>,
        savedIds: Set<String>
    ): Article {
        val id = obj.optString("id")
        val rawTitle = obj.optString("title", str(R.string.common_untitled))
        val title = Jsoup.parse(rawTitle).text().ifBlank { str(R.string.common_untitled) }

        val link = extractLink(obj)
        val origin = obj.optJSONObject("origin")
        val originHtmlUrl = origin?.optString("htmlUrl").orEmpty()
        val domain = extractDomain(link).ifBlank { extractDomain(originHtmlUrl) }

        val sourceId = origin?.optString("streamId").orEmpty()
        val sourceTitle = origin?.optString("title")?.takeIf { it.isNotBlank() } ?: domain.ifBlank { "RSS" }

        val author = obj.optString("author").takeIf { it.isNotBlank() }
        val published = obj.optLong("published", System.currentTimeMillis() / 1000L)

        val contentHtml = obj.optJSONObject("content")?.optString("content")
            ?.takeIf { it.isNotBlank() }
            ?: obj.optJSONObject("summary")?.optString("content").orEmpty()

        val doc = Jsoup.parse(contentHtml, link)
        val plainText = doc.text().replace(Regex("\\s+"), " ").trim()
        val snippet = if (plainText.length > 240) {
            plainText.take(237).trimEnd() + "…"
        } else {
            plainText
        }

        val imageUrl = extractImage(obj, doc)

        val catsArr = obj.optJSONArray("categories") ?: JSONArray()
        var isRead = false
        for (c in 0 until catsArr.length()) {
            val tag = catsArr.optString(c)
            if (tag.endsWith("/state/com.google/read")) isRead = true
        }

        return Article(
            id = id,
            title = title,
            link = link,
            domain = domain,
            author = author,
            sourceTitle = sourceTitle,
            sourceId = sourceId,
            sourceIconUrl = iconByFeedId[sourceId],
            publishedSeconds = published,
            snippet = snippet,
            htmlContent = contentHtml,
            imageUrl = imageUrl,
            isRead = isRead,
            isSaved = savedIds.contains(id)
        )
    }

    private fun extractLink(obj: JSONObject): String {
        val canonical = obj.optJSONArray("canonical")
        if (canonical != null && canonical.length() > 0) {
            val href = canonical.optJSONObject(0)?.optString("href").orEmpty()
            if (href.isNotBlank()) return href
        }
        val alternate = obj.optJSONArray("alternate")
        if (alternate != null && alternate.length() > 0) {
            val href = alternate.optJSONObject(0)?.optString("href").orEmpty()
            if (href.isNotBlank()) return href
        }
        return ""
    }

    private fun extractImage(obj: JSONObject, doc: org.jsoup.nodes.Document): String? {
        // 1. Check FreshRSS / Google Reader JSON visual or thumbnail objects
        val visualUrl = obj.optJSONObject("visual")?.optString("url").orEmpty()
        if (visualUrl.startsWith("http", ignoreCase = true) && !visualUrl.equals("none", ignoreCase = true)) {
            return visualUrl
        }
        val thumbUrl = obj.optJSONObject("thumbnail")?.optString("url").orEmpty()
        if (thumbUrl.startsWith("http", ignoreCase = true)) {
            return thumbUrl
        }

        // 2. Check enclosures (strip ?query before checking extension — fixes WordPress VIP / THR ?w=1296 URLs)
        val enclosures = obj.optJSONArray("enclosure")
        if (enclosures != null) {
            for (i in 0 until enclosures.length()) {
                val enc = enclosures.optJSONObject(i) ?: continue
                val type = enc.optString("type")
                val href = enc.optString("href").trim()
                val cleanPath = href.substringBefore("?").substringBefore("#").lowercase()
                if (href.startsWith("http", ignoreCase = true) && (type.startsWith("image/") ||
                        cleanPath.endsWith(".jpg") ||
                        cleanPath.endsWith(".jpeg") ||
                        cleanPath.endsWith(".png") ||
                        cleanPath.endsWith(".webp") ||
                        cleanPath.endsWith(".avif"))
                ) {
                    return href
                }
            }
        }

        // 3. Check <img> tags including lazy-loaded attributes (data-lazy-src, data-src, srcset)
        val images = doc.select("img")
        for (img in images) {
            val candidates = listOf(
                img.absUrl("data-lazy-src"),
                img.absUrl("data-src"),
                img.absUrl("data-orig-file"),
                img.absUrl("data-original"),
                img.absUrl("src"),
                img.attr("data-lazy-src"),
                img.attr("data-src"),
                img.attr("data-orig-file"),
                img.attr("data-original"),
                img.attr("src")
            )
            var resolved = candidates.firstOrNull {
                it.trim().startsWith("http://", ignoreCase = true) ||
                    it.trim().startsWith("https://", ignoreCase = true)
            }?.trim()

            if (resolved.isNullOrBlank()) {
                val srcset = img.attr("srcset").ifBlank { img.attr("data-srcset") }
                if (srcset.isNotBlank()) {
                    val candidate = srcset.split(",").lastOrNull()?.trim()?.substringBefore(" ")?.trim().orEmpty()
                    if (candidate.startsWith("http://", ignoreCase = true) ||
                        candidate.startsWith("https://", ignoreCase = true)
                    ) {
                        resolved = candidate
                    }
                }
            }

            if (!resolved.isNullOrBlank() &&
                !resolved.contains("gravatar.com", ignoreCase = true) &&
                !resolved.contains("feedburner.com", ignoreCase = true) &&
                !resolved.contains("pixel", ignoreCase = true) &&
                !resolved.contains("1x1", ignoreCase = true)
            ) {
                val widthAttr = img.attr("width").toIntOrNull()
                val heightAttr = img.attr("height").toIntOrNull()
                if ((widthAttr != null && widthAttr < 60) || (heightAttr != null && heightAttr < 60)) {
                    continue
                }
                return resolved
            }
        }

        // 4. Check <picture><source srcset="...">
        val sources = doc.select("picture source[srcset], source[data-srcset]")
        for (source in sources) {
            val srcset = source.attr("srcset").ifBlank { source.attr("data-srcset") }
            val candidate = srcset.split(",").firstOrNull()?.trim()?.substringBefore(" ")?.trim().orEmpty()
            if (candidate.startsWith("http://", ignoreCase = true) ||
                candidate.startsWith("https://", ignoreCase = true)
            ) {
                return candidate
            }
        }

        return null
    }

    private fun extractDomain(url: String): String {
        return try {
            URI(url).host?.removePrefix("www.").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    suspend fun editTag(
        serverUrl: String,
        authToken: String,
        articleId: String,
        tag: String,
        add: Boolean
    ) = withContext(Dispatchers.IO) {
        val apiBase = normalizeApiBase(serverUrl)
        val actionToken = getActionToken(apiBase, authToken)

        val formBuilder = FormBody.Builder()
            .add("T", actionToken)
            .add("i", articleId)

        if (add) {
            formBuilder.add("a", tag)
        } else {
            formBuilder.add("r", tag)
        }

        val request = Request.Builder()
            .url("$apiBase/reader/api/0/edit-tag")
            .header("Authorization", "GoogleLogin auth=$authToken")
            .post(formBuilder.build())
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException(str(R.string.freshrss_err_edit_tag, response.code))
            }
        }
    }

    suspend fun markAllAsRead(
        serverUrl: String,
        authToken: String,
        streamId: String
    ) = withContext(Dispatchers.IO) {
        val apiBase = normalizeApiBase(serverUrl)
        val actionToken = getActionToken(apiBase, authToken)
        val tsMicros = (System.currentTimeMillis() * 1000L).toString()

        val body = FormBody.Builder()
            .add("T", actionToken)
            .add("s", streamId)
            .add("ts", tsMicros)
            .build()

        val request = Request.Builder()
            .url("$apiBase/reader/api/0/mark-all-as-read")
            .header("Authorization", "GoogleLogin auth=$authToken")
            .post(body)
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException(str(R.string.freshrss_err_mark_all, response.code))
            }
        }
    }

    suspend fun quickAddFeed(
        serverUrl: String,
        authToken: String,
        feedUrl: String,
        categoryLabel: String? = null,
        knownCategories: List<FeedCategory> = emptyList()
    ) = withContext(Dispatchers.IO) {
        val apiBase = normalizeApiBase(serverUrl)
        val actionToken = getActionToken(apiBase, authToken)
        val trimmedUrl = feedUrl.trim()

        val body = FormBody.Builder()
            .add("T", actionToken)
            .add("quickadd", trimmedUrl)
            .build()

        val request = Request.Builder()
            .url("$apiBase/reader/api/0/subscription/quickadd")
            .header("Authorization", "GoogleLogin auth=$authToken")
            .post(body)
            .build()

        val createdStreamId = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException(str(R.string.freshrss_err_add_feed, response.code))
            }
            val raw = response.body?.string().orEmpty()
            try {
                JSONObject(raw).optString("streamId").takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            }
        }

        val cleanCategory = categoryLabel?.trim().orEmpty()
        if (cleanCategory.isNotBlank()) {
            val snapshot = fetchSubscriptionsSnapshot(serverUrl, authToken)
            val matchedSub = if (!createdStreamId.isNullOrBlank()) {
                snapshot.subscriptions.firstOrNull { it.id == createdStreamId }
            } else {
                snapshot.subscriptions.firstOrNull {
                    it.url.equals(trimmedUrl, ignoreCase = true) ||
                        it.htmlUrl.equals(trimmedUrl, ignoreCase = true)
                }
            }
            val targetStreamId = createdStreamId ?: matchedSub?.id
            if (!targetStreamId.isNullOrBlank()) {
                val allKnown = snapshot.serverCategories + knownCategories
                val targetCategoryId = resolveCategoryId(cleanCategory, allKnown)
                editSubscriptionCategoryInternal(
                    apiBase = apiBase,
                    authToken = authToken,
                    subscriptionId = targetStreamId,
                    feedTitle = matchedSub?.title,
                    categoryId = targetCategoryId,
                    add = true
                )
            }
        }
    }

    /**
     * FreshRSS stores a single category per feed.
     * - When targetCategoryLabel is non-blank: send ONLY `a=<categoryId>` (do NOT send `r=`, because
     *   in FreshRSS `r=` unconditionally resets the feed category back to null / "Brak kategorii").
     * - When targetCategoryLabel is null/blank: send `r=<currentCategoryId>` to move the feed to "Brak kategorii".
     */
    suspend fun unsubscribeFeed(
        serverUrl: String,
        authToken: String,
        subscriptionId: String
    ) = withContext(Dispatchers.IO) {
        val cleanId = subscriptionId.trim()
        if (cleanId.isBlank()) throw IOException(str(R.string.freshrss_err_no_feed_id))

        val apiBase = normalizeApiBase(serverUrl)
        val actionToken = getActionToken(apiBase, authToken)

        val body = FormBody.Builder()
            .add("T", actionToken)
            .add("ac", "unsubscribe")
            .add("s", cleanId)
            .build()

        val request = Request.Builder()
            .url("$apiBase/reader/api/0/subscription/edit")
            .header("Authorization", "GoogleLogin auth=$authToken")
            .post(body)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyText = response.body?.string()?.trim().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(str(R.string.freshrss_err_unsub, response.code))
            }
            if (bodyText.isNotEmpty() && !bodyText.equals("OK", ignoreCase = true)) {
                throw IOException(str(R.string.freshrss_err_unsub_rejected, bodyText))
            }
        }
    }

    suspend fun setFeedCategory(
        serverUrl: String,
        authToken: String,
        subscription: FeedSubscription,
        targetCategoryLabel: String?,
        knownCategories: List<FeedCategory>
    ) = withContext(Dispatchers.IO) {
        val apiBase = normalizeApiBase(serverUrl)
        val cleanTarget = targetCategoryLabel?.trim()?.takeIf { it.isNotBlank() }

        if (cleanTarget != null) {
            val targetCatId = resolveCategoryId(cleanTarget, knownCategories + subscription.categories)
            editSubscriptionCategoryInternal(
                apiBase = apiBase,
                authToken = authToken,
                subscriptionId = subscription.id,
                feedTitle = subscription.title,
                categoryId = targetCatId,
                add = true
            )
        } else {
            val existingCat = subscription.categories.firstOrNull() ?: return@withContext
            editSubscriptionCategoryInternal(
                apiBase = apiBase,
                authToken = authToken,
                subscriptionId = subscription.id,
                feedTitle = subscription.title,
                categoryId = existingCat.id,
                add = false
            )
        }
    }

    private suspend fun editSubscriptionCategoryInternal(
        apiBase: String,
        authToken: String,
        subscriptionId: String,
        feedTitle: String?,
        categoryId: String,
        add: Boolean
    ) = withContext(Dispatchers.IO) {
        val actionToken = getActionToken(apiBase, authToken)
        val formBuilder = FormBody.Builder()
            .add("T", actionToken)
            .add("ac", "edit")
            .add("s", subscriptionId)

        if (!feedTitle.isNullOrBlank()) {
            formBuilder.add("t", feedTitle)
        }

        if (add) {
            formBuilder.add("a", categoryId)
        } else {
            formBuilder.add("r", categoryId)
        }

        val request = Request.Builder()
            .url("$apiBase/reader/api/0/subscription/edit")
            .header("Authorization", "GoogleLogin auth=$authToken")
            .post(formBuilder.build())
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyText = response.body?.string()?.trim().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(str(R.string.freshrss_err_cat_update, response.code))
            }
            if (bodyText.isNotEmpty() && !bodyText.equals("OK", ignoreCase = true)) {
                throw IOException(str(R.string.freshrss_err_cat_rejected, bodyText))
            }
        }
    }

    suspend fun renameCategory(
        serverUrl: String,
        authToken: String,
        category: FeedCategory,
        newLabel: String
    ) = withContext(Dispatchers.IO) {
        val cleanNew = newLabel.trim()
        if (cleanNew.isBlank()) throw IOException(str(R.string.freshrss_err_cat_empty))

        val apiBase = normalizeApiBase(serverUrl)
        val actionToken = getActionToken(apiBase, authToken)
        val prefix = if (category.id.contains("/label/")) {
            category.id.substringBefore("/label/") + "/label/"
        } else {
            LABEL_PREFIX
        }
        val destId = "$prefix$cleanNew"

        val body = FormBody.Builder()
            .add("T", actionToken)
            .add("s", category.id)
            .add("dest", destId)
            .build()

        val request = Request.Builder()
            .url("$apiBase/reader/api/0/rename-tag")
            .header("Authorization", "GoogleLogin auth=$authToken")
            .post(body)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyText = response.body?.string()?.trim().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(str(R.string.freshrss_err_cat_rename, response.code))
            }
            if (bodyText.isNotEmpty() && !bodyText.equals("OK", ignoreCase = true)) {
                throw IOException(str(R.string.freshrss_err_cat_rename_rejected, bodyText))
            }
        }
    }

    suspend fun deleteCategory(
        serverUrl: String,
        authToken: String,
        category: FeedCategory
    ) = withContext(Dispatchers.IO) {
        val apiBase = normalizeApiBase(serverUrl)
        val actionToken = getActionToken(apiBase, authToken)

        val body = FormBody.Builder()
            .add("T", actionToken)
            .add("s", category.id)
            .build()

        val request = Request.Builder()
            .url("$apiBase/reader/api/0/disable-tag")
            .header("Authorization", "GoogleLogin auth=$authToken")
            .post(body)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyText = response.body?.string()?.trim().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(str(R.string.freshrss_err_cat_delete, response.code))
            }
            if (bodyText.isNotEmpty() && !bodyText.equals("OK", ignoreCase = true)) {
                throw IOException(str(R.string.freshrss_err_cat_delete_rejected, bodyText))
            }
        }
    }

    companion object {
        const val STREAM_READING_LIST = "user/-/state/com.google/reading-list"
        const val TAG_READ = "user/-/state/com.google/read"
        const val TAG_STARRED = "user/-/state/com.google/starred"
        const val LABEL_PREFIX = "user/-/label/"
        const val TAG_RECIPES = "user/-/label/FeedBookRecipes"
        const val BOARD_TAG_PREFIX = "FB_Board_"
        const val RECIPE_TAG_PREFIX = "FB_R_"
        const val RECIPE_CHUNK_PREFIX = "FB_RC_"
        const val LINK_TAG_PREFIX = "FB_L_"
        const val LINK_CHUNK_PREFIX = "FB_LC_"
        const val PODCAST_TAG_PREFIX = "FB_P_"
        const val PODCAST_CHUNK_PREFIX = "FB_PC_"

        fun isPrivateOrLocalHost(host: String?): Boolean {
            val h = host?.trim()?.lowercase().orEmpty()
            if (h.isBlank()) return true
            if (h == "localhost" || h.endsWith(".local") || h.endsWith(".lan") ||
                h.endsWith(".home") || h.endsWith(".internal") || h.endsWith(".home.arpa")
            ) {
                return true
            }
            if (h.startsWith("127.") || h.startsWith("10.") || h.startsWith("192.168.")) {
                return true
            }
            if (h.startsWith("172.")) {
                val secondOctet = h.removePrefix("172.").substringBefore(".").toIntOrNull()
                if (secondOctet != null && secondOctet in 16..31) return true
            }
            return false
        }

        fun rewriteIconUrlForServer(serverUrl: String?, raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            if (serverUrl.isNullOrBlank()) return raw.trim()
            var cleaned = serverUrl.trim().trimEnd('/')
            if (!cleaned.startsWith("http://", ignoreCase = true) &&
                !cleaned.startsWith("https://", ignoreCase = true)
            ) {
                cleaned = "http://$cleaned"
            }
            val apiBase = if (cleaned.endsWith("/api/greader.php", ignoreCase = true)) {
                cleaned
            } else {
                "$cleaned/api/greader.php"
            }
            return rewriteIconUrlForApiBase(apiBase, raw)
        }

        fun rewriteIconUrlForApiBase(apiBase: String, raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val trimmed = raw.trim()
            val freshRssRoot = apiBase.substringBefore("/api/greader.php").trimEnd('/')
            val serverOrigin = try {
                val u = URI(apiBase)
                val portPart = if (u.port != -1) ":${u.port}" else ""
                "${u.scheme}://${u.host}$portPart"
            } catch (_: Exception) {
                freshRssRoot
            }

            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                return try {
                    val parsed = URI(trimmed)
                    val rawPath = parsed.rawPath.orEmpty()
                    val rawQuery = parsed.rawQuery?.let { "?$it" }.orEmpty()
                    val lowerPath = rawPath.lowercase()
                    val fPhpIdx = lowerPath.indexOf("/f.php")
                    val faviconsIdx = lowerPath.indexOf("/favicons/")

                    when {
                        fPhpIdx >= 0 -> {
                            val suffix = rawPath.substring(fPhpIdx)
                            "$freshRssRoot$suffix$rawQuery"
                        }
                        faviconsIdx >= 0 -> {
                            val suffix = rawPath.substring(faviconsIdx)
                            "$freshRssRoot$suffix$rawQuery"
                        }
                        isPrivateOrLocalHost(parsed.host) -> {
                            val pathPart = if (rawPath.startsWith("/")) rawPath else "/$rawPath"
                            "$serverOrigin$pathPart$rawQuery"
                        }
                        else -> trimmed
                    }
                } catch (_: Exception) {
                    trimmed
                }
            }

            if (trimmed.startsWith("//")) {
                return "https:$trimmed"
            }

            return try {
                val lower = trimmed.lowercase()
                val fPhpIdx = lower.indexOf("f.php")
                val faviconsIdx = lower.indexOf("favicons/")
                when {
                    fPhpIdx >= 0 -> "$freshRssRoot/${trimmed.substring(fPhpIdx)}"
                    faviconsIdx >= 0 -> "$freshRssRoot/${trimmed.substring(faviconsIdx)}"
                    trimmed.startsWith("../") -> URI(apiBase).resolve(trimmed).toString()
                    else -> URI("$freshRssRoot/").resolve(trimmed).toString()
                }
            } catch (_: Exception) {
                if (trimmed.startsWith("/")) "$serverOrigin$trimmed" else "$freshRssRoot/$trimmed"
            }
        }

        fun isInternalFeedBookLabel(rawLabel: String): Boolean {
            val clean = rawLabel.substringAfterLast("/label/").trim()
            return clean.equals("FeedBookRecipes", ignoreCase = true) ||
                clean.startsWith(BOARD_TAG_PREFIX, ignoreCase = true) ||
                clean.startsWith(RECIPE_TAG_PREFIX, ignoreCase = true) ||
                clean.startsWith(RECIPE_CHUNK_PREFIX, ignoreCase = true) ||
                clean.startsWith(LINK_TAG_PREFIX, ignoreCase = true) ||
                clean.startsWith(LINK_CHUNK_PREFIX, ignoreCase = true) ||
                clean.startsWith(PODCAST_TAG_PREFIX, ignoreCase = true) ||
                clean.startsWith(PODCAST_CHUNK_PREFIX, ignoreCase = true)
        }

        fun labelToCategoryId(label: String, prefix: String = LABEL_PREFIX): String {
            val clean = label.trim()
            return if (clean.contains("/label/")) clean else "$prefix$clean"
        }

        fun resolveCategoryId(label: String, knownCategories: List<FeedCategory>): String {
            val clean = label.trim()
            if (clean.contains("/label/")) return clean

            val existing = knownCategories.firstOrNull {
                it.label.equals(clean, ignoreCase = true) && it.id.contains("/label/")
            }
            if (existing != null) return existing.id

            val detectedPrefix = knownCategories
                .firstOrNull { it.id.contains("/label/") }
                ?.id
                ?.substringBefore("/label/")
                ?.plus("/label/")
                ?: LABEL_PREFIX

            return "$detectedPrefix$clean"
        }
    }
}
