package com.feedlauncher.app.util

import com.feedlauncher.app.R
import com.feedlauncher.app.FeedLauncherApplication.Companion.str
import com.feedlauncher.app.data.PodcastChannel
import com.feedlauncher.app.data.PodcastEpisode
import com.feedlauncher.app.data.PodcastSearchResult
import com.feedlauncher.app.data.PodcastSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

object PodcastParser {

    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    data class ParsedPodcastFeed(
        val channel: PodcastChannel,
        val episodes: List<PodcastEpisode>
    )

    fun isYouTubeUrl(rawUrl: String): Boolean {
        val lower = rawUrl.trim().lowercase()
        return lower.startsWith("@") ||
            lower.contains("youtube.com") ||
            lower.contains("youtu.be/") ||
            lower.contains("m.youtube.com")
    }

    suspend fun searchPodcasts(query: String): List<PodcastSearchResult> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val url = "https://itunes.apple.com/search?media=podcast&entity=podcast&limit=25&term=$encoded"
        val body = fetchText(url)
        val root = JSONObject(body)
        val arr = root.optJSONArray("results") ?: return@withContext emptyList()
        val results = linkedMapOf<String, PodcastSearchResult>()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val feedUrl = obj.optString("feedUrl").trim()
            val title = obj.optString("collectionName").trim().ifBlank { obj.optString("trackName").trim() }
            if (feedUrl.isBlank() || title.isBlank()) continue
            val author = obj.optString("artistName").trim()
            val artwork = obj.optString("artworkUrl600").trim()
                .ifBlank { obj.optString("artworkUrl100").trim() }
                .takeIf { it.isNotBlank() }
            val genre = obj.optString("primaryGenreName").trim()
            val trackCount = obj.optInt("trackCount", 0)
            val subtitle = buildString {
                if (genre.isNotBlank()) append(genre)
                if (trackCount > 0) {
                    if (isNotEmpty()) append(" · ")
                    append(str(R.string.podcast_episodes_short, trackCount))
                }
            }
            val key = feedUrl.lowercase()
            if (!results.containsKey(key)) {
                results[key] = PodcastSearchResult(
                    id = obj.optString("collectionId").ifBlank { key },
                    title = title,
                    author = author,
                    feedUrl = feedUrl,
                    imageUrl = artwork,
                    subtitle = subtitle,
                    sourceType = PodcastSourceType.RSS_AUDIO
                )
            }
        }
        results.values.toList()
    }

    suspend fun searchYouTubeChannels(query: String): List<PodcastSearchResult> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")
        // sp=EgIQAg%3D%3D filters YouTube search results strictly to Channels
        val url = "https://www.youtube.com/results?search_query=$encoded&sp=EgIQAg%253D%253D"
        val html = fetchText(url, isYouTube = true)
        val jsonStr = extractYtInitialDataJson(html)
            ?: throw IOException(str(R.string.podcast_err_yt_search))
        val root = JSONObject(jsonStr)
        val found = linkedMapOf<String, PodcastSearchResult>()
        collectYouTubeChannelRenderers(root, found)
        found.values.toList()
    }

    private fun extractYtInitialDataJson(html: String): String? {
        val markers = listOf(
            "var ytInitialData = ",
            "window[\"ytInitialData\"] = ",
            "ytInitialData = "
        )
        for (marker in markers) {
            val idx = html.indexOf(marker)
            if (idx >= 0) {
                val startBrace = html.indexOf('{', idx + marker.length)
                if (startBrace >= 0) {
                    val extracted = extractBalancedJsonObject(html, startBrace)
                    if (!extracted.isNullOrBlank()) return extracted
                }
            }
        }
        return null
    }

    private fun extractBalancedJsonObject(text: String, startIdx: Int): String? {
        var depth = 0
        var inString = false
        var escaped = false
        var i = startIdx
        val n = text.length
        while (i < n) {
            val ch = text[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return text.substring(startIdx, i + 1)
                        }
                    }
                }
            }
            i++
        }
        return null
    }

    private fun readYtText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText").trim()
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().trim()
    }

    private fun collectYouTubeChannelRenderers(
        node: Any?,
        out: MutableMap<String, PodcastSearchResult>
    ) {
        if (out.size >= 25) return
        when (node) {
            is JSONObject -> {
                val renderer = node.optJSONObject("channelRenderer")
                if (renderer != null) {
                    val channelId = renderer.optString("channelId").trim()
                    val title = readYtText(renderer.optJSONObject("title"))
                    if (channelId.startsWith("UC") && title.isNotBlank() && !out.containsKey(channelId)) {
                        val handleText = readYtText(renderer.optJSONObject("subscriberCountText"))
                        val videoCountText = readYtText(renderer.optJSONObject("videoCountText"))
                        val descText = readYtText(renderer.optJSONObject("descriptionSnippet"))
                        val thumbs = renderer.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                        var avatarUrl: String? = null
                        if (thumbs != null && thumbs.length() > 0) {
                            val rawThumb = thumbs.optJSONObject(thumbs.length() - 1)?.optString("url").orEmpty().trim()
                            avatarUrl = when {
                                rawThumb.startsWith("//") -> "https:$rawThumb"
                                rawThumb.startsWith("http") -> rawThumb
                                else -> null
                            }
                        }
                        val subInfo = listOf(handleText, videoCountText)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                        out[channelId] = PodcastSearchResult(
                            id = channelId,
                            title = title,
                            author = subInfo.ifBlank { str(R.string.podcast_yt_channel_label) },
                            feedUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId",
                            imageUrl = avatarUrl,
                            subtitle = descText.take(120),
                            sourceType = PodcastSourceType.YOUTUBE
                        )
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    collectYouTubeChannelRenderers(node.opt(k), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectYouTubeChannelRenderers(node.opt(i), out)
                }
            }
        }
    }

    suspend fun resolveAndFetch(
        rawInput: String,
        fallbackImageUrl: String? = null
    ): ParsedPodcastFeed = withContext(Dispatchers.IO) {
        val normalized = normalizeInputUrl(rawInput)
        if (normalized.isBlank()) {
            throw IOException(str(R.string.podcast_err_empty_url))
        }

        // 1. YouTube channel / handle / playlist / video / feed
        if (isYouTubeUrl(normalized)) {
            return@withContext resolveAndFetchYouTube(normalized, fallbackImageUrl)
        }

        // 2. Apple Podcasts URL -> iTunes Lookup API
        if (normalized.contains("podcasts.apple.com", ignoreCase = true)) {
            val appleFeedUrl = resolveApplePodcastsFeedUrl(normalized)
            if (!appleFeedUrl.isNullOrBlank()) {
                return@withContext fetchAndParseRssFeed(appleFeedUrl, fallbackImageUrl)
            }
        }

        // 3. Direct RSS/Atom feed or HTML page with RSS auto-discovery
        val body = fetchText(normalized)
        val trimmedStart = body.trimStart()
        val looksLikeXml = trimmedStart.startsWith("<?xml", ignoreCase = true) ||
            trimmedStart.startsWith("<rss", ignoreCase = true) ||
            trimmedStart.startsWith("<feed", ignoreCase = true) ||
            (body.contains("<channel", ignoreCase = true) && body.contains("<item", ignoreCase = true))

        if (looksLikeXml) {
            return@withContext parseXmlFeed(normalized, body, fallbackAvatar = fallbackImageUrl)
        }

        // Discover <link rel="alternate" type="application/rss+xml"> from HTML page
        val htmlDoc = Jsoup.parse(body, normalized)
        val rssLink = htmlDoc.select(
            "link[rel~=alternate][type*=rss], link[rel~=alternate][type*=atom], link[rel~=alternate][type*=xml]"
        ).firstOrNull()?.absUrl("href").orEmpty()

        if (rssLink.isNotBlank()) {
            return@withContext fetchAndParseRssFeed(rssLink, fallbackImageUrl)
        }

        throw IOException(str(R.string.podcast_err_not_found))
    }

    suspend fun refreshChannel(channel: PodcastChannel): ParsedPodcastFeed = withContext(Dispatchers.IO) {
        val xml = fetchText(channel.feedUrl, isYouTube = channel.sourceType == PodcastSourceType.YOUTUBE)
        val parsed = parseXmlFeed(
            feedUrl = channel.feedUrl,
            xml = xml,
            fallbackAvatar = channel.imageUrl,
            forceType = channel.sourceType
        )
        val mergedChannel = parsed.channel.copy(
            id = channel.id,
            imageUrl = parsed.channel.imageUrl ?: channel.imageUrl,
            addedAtSeconds = channel.addedAtSeconds
        )
        val fixedEpisodes = parsed.episodes.map { ep ->
            ep.copy(
                channelId = mergedChannel.id,
                channelTitle = mergedChannel.title,
                imageUrl = ep.imageUrl ?: mergedChannel.imageUrl
            )
        }
        ParsedPodcastFeed(mergedChannel, fixedEpisodes)
    }

    private fun normalizeInputUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.startsWith("@")) {
            return "https://www.youtube.com/$trimmed"
        }
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    private fun fetchText(url: String, isYouTube: Boolean = false): String {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Accept-Language", "pl-PL,pl;q=0.9,en-US;q=0.8,en;q=0.7")
        if (isYouTube) {
            builder.header("Cookie", "CONSENT=YES+cb.20230531-07-p0.en+FX+999; SOCS=CAI")
        }
        httpClient.newCall(builder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException(str(R.string.podcast_err_http, resp.code, url))
            }
            return resp.body?.string().orEmpty()
        }
    }

    private fun resolveApplePodcastsFeedUrl(appleUrl: String): String? {
        val match = Regex("/id(\\d+)").find(appleUrl) ?: return null
        val podcastId = match.groupValues[1]
        return try {
            val jsonStr = fetchText("https://itunes.apple.com/lookup?id=$podcastId")
            val root = JSONObject(jsonStr)
            val results = root.optJSONArray("results") ?: return null
            if (results.length() == 0) return null
            results.optJSONObject(0)?.optString("feedUrl")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveAndFetchYouTube(rawUrl: String, fallbackImageUrl: String?): ParsedPodcastFeed {
        // Already an official YouTube XML feed
        if (rawUrl.contains("/feeds/videos.xml", ignoreCase = true)) {
            val xml = fetchText(rawUrl, isYouTube = true)
            val channelIdParam = Regex("[?&]channel_id=(UC[a-zA-Z0-9_-]{20,})").find(rawUrl)?.groupValues?.get(1)
            val avatar = fallbackImageUrl ?: channelIdParam?.let {
                tryExtractYouTubeAvatar("https://www.youtube.com/channel/$it")
            }
            return parseXmlFeed(rawUrl, xml, fallbackAvatar = avatar, forceType = PodcastSourceType.YOUTUBE)
        }

        // Direct playlist link (e.g. podcast playlist on YouTube)
        val playlistMatch = Regex("[?&]list=([a-zA-Z0-9_-]{10,})").find(rawUrl)
        if (rawUrl.contains("/playlist", ignoreCase = true) && playlistMatch != null) {
            val playlistId = playlistMatch.groupValues[1]
            val feedUrl = "https://www.youtube.com/feeds/videos.xml?playlist_id=${URLEncoder.encode(playlistId, "UTF-8")}"
            val xml = fetchText(feedUrl, isYouTube = true)
            return parseXmlFeed(feedUrl, xml, fallbackAvatar = fallbackImageUrl, forceType = PodcastSourceType.YOUTUBE)
        }

        // Direct /channel/UC... link
        val directChannelMatch = Regex("youtube\\.com/channel/(UC[a-zA-Z0-9_-]{20,})").find(rawUrl)
        if (directChannelMatch != null) {
            val channelId = directChannelMatch.groupValues[1]
            val avatar = fallbackImageUrl ?: tryExtractYouTubeAvatar("https://www.youtube.com/channel/$channelId")
            val feedUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"
            val xml = fetchText(feedUrl, isYouTube = true)
            return parseXmlFeed(feedUrl, xml, fallbackAvatar = avatar, forceType = PodcastSourceType.YOUTUBE)
        }

        // Fetch YouTube page (handles @handle, /c/, /user/, /watch?v=, youtu.be/, /shorts/, /live/)
        val html = fetchText(rawUrl, isYouTube = true)
        val channelId = extractYouTubeChannelIdFromHtml(html)
            ?: throw IOException(str(R.string.podcast_err_yt_id))
        val avatar = fallbackImageUrl ?: extractYouTubeAvatarFromHtml(html)
        val feedUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"
        val xml = fetchText(feedUrl, isYouTube = true)
        return parseXmlFeed(feedUrl, xml, fallbackAvatar = avatar, forceType = PodcastSourceType.YOUTUBE)
    }

    private fun tryExtractYouTubeAvatar(channelPageUrl: String): String? {
        return try {
            val html = fetchText(channelPageUrl, isYouTube = true)
            extractYouTubeAvatarFromHtml(html)
        } catch (_: Exception) {
            null
        }
    }

    private fun extractYouTubeChannelIdFromHtml(html: String): String? {
        val patterns = listOf(
            Regex("<meta\\s+itemprop=\"identifier\"\\s+content=\"(UC[a-zA-Z0-9_-]{20,})\""),
            Regex("<link\\s+rel=\"canonical\"\\s+href=\"https?://www\\.youtube\\.com/channel/(UC[a-zA-Z0-9_-]{20,})\""),
            Regex("\"externalId\"\\s*:\\s*\"(UC[a-zA-Z0-9_-]{20,})\""),
            Regex("\"channelId\"\\s*:\\s*\"(UC[a-zA-Z0-9_-]{20,})\""),
            Regex("\"browseId\"\\s*:\\s*\"(UC[a-zA-Z0-9_-]{20,})\""),
            Regex("https?://www\\.youtube\\.com/feeds/videos\\.xml\\?channel_id=(UC[a-zA-Z0-9_-]{20,})")
        )
        for (p in patterns) {
            val m = p.find(html)
            if (m != null) {
                val id = m.groupValues[1]
                if (id.startsWith("UC") && id.length >= 22) return id
            }
        }
        return null
    }

    private fun extractYouTubeAvatarFromHtml(html: String): String? {
        return try {
            val doc = Jsoup.parse(html)
            val ogImg = doc.selectFirst("meta[property=og:image]")?.attr("content")?.trim()
            if (!ogImg.isNullOrBlank() && ogImg.contains("yt3.", ignoreCase = true)) {
                return ogImg
            }
            val thumbRegex = Regex("https://yt3\\.(?:googleusercontent|ggpht)\\.com/[^\"'\\s\\\\]+")
            thumbRegex.find(html)?.value
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchAndParseRssFeed(feedUrl: String, fallbackImageUrl: String? = null): ParsedPodcastFeed {
        val xml = fetchText(feedUrl)
        return parseXmlFeed(feedUrl, xml, fallbackAvatar = fallbackImageUrl)
    }

    private fun parseXmlFeed(
        feedUrl: String,
        xml: String,
        fallbackAvatar: String?,
        forceType: PodcastSourceType? = null
    ): ParsedPodcastFeed {
        val doc: Document = Jsoup.parse(xml, feedUrl, Parser.xmlParser())
        val isAtom = doc.selectFirst("feed") != null && doc.selectFirst("channel") == null
        return if (isAtom) {
            parseAtomFeed(feedUrl, doc, fallbackAvatar, forceType)
        } else {
            parseRssFeed(feedUrl, doc, fallbackAvatar, forceType)
        }
    }

    private fun parseAtomFeed(
        feedUrl: String,
        doc: Document,
        fallbackAvatar: String?,
        forceType: PodcastSourceType?
    ): ParsedPodcastFeed {
        val feedEl = doc.selectFirst("feed")
            ?: throw IOException(str(R.string.podcast_err_atom))
        val hasYtTag = feedEl.select("*").any {
            it.tagName().equals("yt:videoId", true) || it.tagName().equals("yt:channelId", true)
        }
        val isYouTube = forceType == PodcastSourceType.YOUTUBE ||
            feedUrl.contains("youtube.com/feeds/videos.xml", ignoreCase = true) ||
            hasYtTag
        val sourceType = if (isYouTube) PodcastSourceType.YOUTUBE else PodcastSourceType.RSS_AUDIO

        val title = feedEl.children().firstOrNull { it.tagName().equals("title", true) }
            ?.text()?.trim()?.ifBlank { str(R.string.common_channel) } ?: str(R.string.common_channel)
        val author = feedEl.selectFirst("author > name")?.text()?.trim().orEmpty()
        val siteUrl = feedEl.children()
            .firstOrNull { it.tagName().equals("link", true) && it.attr("rel") != "self" }
            ?.attr("href").orEmpty()
        val feedIcon = fallbackAvatar
            ?: feedEl.selectFirst("logo, icon")?.text()?.trim()?.takeIf { it.isNotBlank() }

        val channelId = feedUrl.trim()
        val episodes = mutableListOf<PodcastEpisode>()
        var firstThumb: String? = null

        val entries = feedEl.select("entry")
        for (entry in entries) {
            val ytVideoId = entry.children().firstOrNull {
                it.tagName().equals("yt:videoId", true) || it.tagName().equals("videoId", true)
            }?.text()?.trim()?.takeIf { it.isNotBlank() }

            val entryTitle = entry.children().firstOrNull { it.tagName().equals("title", true) }
                ?.text()?.trim().orEmpty()
            if (entryTitle.isBlank()) continue

            val entryLink = entry.children()
                .firstOrNull { it.tagName().equals("link", true) && it.attr("rel") != "enclosure" }
                ?.attr("href").orEmpty()
            val enclosureEl = entry.children()
                .firstOrNull { it.tagName().equals("link", true) && it.attr("rel") == "enclosure" }
            val enclosureLink = enclosureEl?.attr("href")?.takeIf { it.isNotBlank() }
            val enclosureType = enclosureEl?.attr("type").orEmpty()
            val isVidEnc = !isYouTube && isVideoMediaUrlOrType(enclosureLink, enclosureType)

            val videoId = ytVideoId ?: extractYouTubeVideoId(entryLink)
            val videoUrl = when {
                !videoId.isNullOrBlank() -> "https://www.youtube.com/watch?v=$videoId"
                isYouTube && entryLink.isNotBlank() -> entryLink
                isVidEnc -> enclosureLink
                else -> null
            }

            val mediaThumb = entry.select("*").firstOrNull {
                it.tagName().equals("media:thumbnail", true) || it.tagName().equals("thumbnail", true)
            }?.attr("url")?.takeIf { it.isNotBlank() }
            val thumbUrl = mediaThumb
                ?: videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
                ?: feedIcon

            if (firstThumb == null && !thumbUrl.isNullOrBlank()) {
                firstThumb = thumbUrl
            }

            val rawDesc = entry.select("*").firstOrNull {
                it.tagName().equals("media:description", true)
            }?.text()?.trim()
                ?: entry.children().firstOrNull {
                    it.tagName().equals("summary", true) || it.tagName().equals("content", true)
                }?.text()?.trim()
                ?: ""
            val cleanDesc = cleanDescriptionText(rawDesc)

            val pubRaw = entry.children().firstOrNull {
                it.tagName().equals("published", true) || it.tagName().equals("updated", true)
            }?.text().orEmpty()
            val pubSec = parseDateToEpochSeconds(pubRaw)

            val rawId = entry.children().firstOrNull { it.tagName().equals("id", true) }
                ?.text()?.trim().orEmpty()
            val epId = rawId.ifBlank { videoId ?: enclosureLink ?: "${channelId}_${entryTitle.hashCode()}" }

            if (sourceType == PodcastSourceType.YOUTUBE || !enclosureLink.isNullOrBlank()) {
                episodes.add(
                    PodcastEpisode(
                        id = epId,
                        channelId = channelId,
                        channelTitle = title,
                        title = entryTitle,
                        description = cleanDesc,
                        audioUrl = if (sourceType == PodcastSourceType.RSS_AUDIO && !isVidEnc) enclosureLink else null,
                        videoUrl = videoUrl,
                        videoId = videoId,
                        imageUrl = thumbUrl,
                        publishedSeconds = pubSec,
                        durationSeconds = 0L,
                        sourceType = sourceType,
                        isVideoEnclosure = isVidEnc
                    )
                )
            }
        }

        val channel = PodcastChannel(
            id = channelId,
            title = title,
            feedUrl = feedUrl.trim(),
            siteUrl = siteUrl,
            author = author.ifBlank { title },
            description = if (isYouTube) str(R.string.podcast_yt_desc) else "",
            imageUrl = feedIcon ?: firstThumb,
            sourceType = sourceType
        )
        return ParsedPodcastFeed(channel, episodes)
    }

    private fun isVideoMediaUrlOrType(url: String?, mimeType: String?): Boolean {
        val t = mimeType?.trim()?.lowercase().orEmpty()
        if (t.startsWith("video/")) return true
        val u = url?.substringBefore("?")?.trim()?.lowercase().orEmpty()
        return u.endsWith(".mp4") || u.endsWith(".m4v") || u.endsWith(".webm") || u.endsWith(".mov")
    }

    private fun parseRssFeed(
        feedUrl: String,
        doc: Document,
        fallbackAvatar: String?,
        forceType: PodcastSourceType?
    ): ParsedPodcastFeed {
        val channelEl = doc.selectFirst("channel")
            ?: throw IOException(str(R.string.podcast_err_rss))

        val title = directChildText(channelEl, "title").ifBlank {
            try { URI(feedUrl).host?.removePrefix("www.").orEmpty() } catch (_: Exception) { "Podcast" }
        }
        val siteUrl = directChildText(channelEl, "link")
        val author = directChildText(channelEl, "itunes:author")
            .ifBlank { directChildText(channelEl, "author") }
            .ifBlank { title }
        val desc = cleanDescriptionText(
            directChildText(channelEl, "description").ifBlank { directChildText(channelEl, "itunes:summary") }
        )

        val itunesImg = channelEl.children().firstOrNull {
            it.tagName().equals("itunes:image", true)
        }?.attr("href")?.takeIf { it.isNotBlank() }
        val stdImg = channelEl.children().firstOrNull {
            it.tagName().equals("image", true)
        }?.selectFirst("url")?.text()?.trim()?.takeIf { it.isNotBlank() }
        val channelImage = itunesImg ?: stdImg ?: fallbackAvatar

        val channelId = feedUrl.trim()
        val episodes = mutableListOf<PodcastEpisode>()
        val items = channelEl.select("item")

        for (item in items) {
            val epTitle = directChildText(item, "title")
            if (epTitle.isBlank()) continue

            val enclosure = item.children().firstOrNull { it.tagName().equals("enclosure", true) }
            val encUrl = enclosure?.attr("url")?.trim()?.takeIf { it.isNotBlank() }
            val encType = enclosure?.attr("type").orEmpty()
            val mediaContent = item.children().firstOrNull {
                it.tagName().equals("media:content", true) &&
                    (it.attr("type").startsWith("audio", true) ||
                        it.attr("type").startsWith("video", true) ||
                        it.attr("medium").equals("audio", true) ||
                        it.attr("medium").equals("video", true) ||
                        it.attr("url").endsWith(".mp3", true) ||
                        it.attr("url").endsWith(".mp4", true))
            }
            val rawMediaUrl = encUrl ?: mediaContent?.attr("url")?.trim()?.takeIf { it.isNotBlank() }
            val rawMediaType = encType.ifBlank { mediaContent?.attr("type").orEmpty() }
            val isVidEnc = isVideoMediaUrlOrType(rawMediaUrl, rawMediaType)
            val audioUrl = if (!isVidEnc) rawMediaUrl else null

            val itemLink = directChildText(item, "link")
            val ytVideoId = extractYouTubeVideoId(itemLink)

            val isYtItem = forceType == PodcastSourceType.YOUTUBE || (rawMediaUrl == null && ytVideoId != null)
            if (rawMediaUrl == null && !isYtItem) continue

            val epImg = item.children().firstOrNull {
                it.tagName().equals("itunes:image", true)
            }?.attr("href")?.takeIf { it.isNotBlank() }
                ?: item.children().firstOrNull {
                    it.tagName().equals("media:thumbnail", true)
                }?.attr("url")?.takeIf { it.isNotBlank() }
                ?: ytVideoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
                ?: channelImage

            val rawDesc = directChildText(item, "itunes:summary")
                .ifBlank { directChildText(item, "content:encoded") }
                .ifBlank { directChildText(item, "description") }
            val epDesc = cleanDescriptionText(rawDesc)

            val durationSec = parseDurationToSeconds(directChildText(item, "itunes:duration"))
            val pubSec = parseDateToEpochSeconds(directChildText(item, "pubDate"))
            val guid = directChildText(item, "guid")
            val epId = guid.ifBlank { rawMediaUrl ?: itemLink.ifBlank { "${channelId}_${epTitle.hashCode()}" } }

            episodes.add(
                PodcastEpisode(
                    id = epId,
                    channelId = channelId,
                    channelTitle = title,
                    title = epTitle,
                    description = epDesc,
                    audioUrl = audioUrl,
                    videoUrl = when {
                        isYtItem && !ytVideoId.isNullOrBlank() -> "https://www.youtube.com/watch?v=$ytVideoId"
                        isVidEnc -> rawMediaUrl
                        else -> itemLink.takeIf { it.isNotBlank() }
                    },
                    videoId = ytVideoId,
                    imageUrl = epImg,
                    publishedSeconds = pubSec,
                    durationSeconds = durationSec,
                    sourceType = if (isYtItem) PodcastSourceType.YOUTUBE else PodcastSourceType.RSS_AUDIO,
                    isVideoEnclosure = isVidEnc
                )
            )
        }

        val resolvedType = forceType ?: if (episodes.isNotEmpty() && episodes.all { it.sourceType == PodcastSourceType.YOUTUBE }) {
            PodcastSourceType.YOUTUBE
        } else {
            PodcastSourceType.RSS_AUDIO
        }

        val channel = PodcastChannel(
            id = channelId,
            title = title,
            feedUrl = feedUrl.trim(),
            siteUrl = siteUrl,
            author = author,
            description = desc,
            imageUrl = channelImage,
            sourceType = resolvedType
        )
        return ParsedPodcastFeed(channel, episodes)
    }

    private fun directChildText(parent: Element, tagName: String): String {
        return parent.children().firstOrNull { it.tagName().equals(tagName, ignoreCase = true) }
            ?.text()?.trim().orEmpty()
    }

    private fun cleanDescriptionText(raw: String): String {
        if (raw.isBlank()) return ""
        return Jsoup.parse(raw).text().replace(Regex("\\s+"), " ").trim()
    }

    fun extractYouTubeVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val patterns = listOf(
            Regex("[?&]v=([a-zA-Z0-9_-]{11})"),
            Regex("youtu\\.be/([a-zA-Z0-9_-]{11})"),
            Regex("youtube\\.com/embed/([a-zA-Z0-9_-]{11})"),
            Regex("youtube\\.com/shorts/([a-zA-Z0-9_-]{11})"),
            Regex("youtube\\.com/live/([a-zA-Z0-9_-]{11})")
        )
        for (p in patterns) {
            val m = p.find(url)
            if (m != null) return m.groupValues[1]
        }
        return null
    }

    fun parseDurationToSeconds(raw: String): Long {
        val clean = raw.trim()
        if (clean.isBlank()) return 0L
        clean.toLongOrNull()?.let { return it.coerceAtLeast(0L) }
        val parts = clean.split(":").mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            3 -> parts[0] * 3600L + parts[1] * 60L + parts[2]
            2 -> parts[0] * 60L + parts[1]
            1 -> parts[0]
            else -> 0L
        }.coerceAtLeast(0L)
    }

    fun parseDateToEpochSeconds(raw: String): Long {
        val clean = raw.trim()
        if (clean.isBlank()) return System.currentTimeMillis() / 1000L
        try {
            return Instant.parse(clean).epochSecond
        } catch (_: Exception) {}
        try {
            return OffsetDateTime.parse(clean, DateTimeFormatter.ISO_OFFSET_DATE_TIME).toEpochSecond()
        } catch (_: Exception) {}
        try {
            return ZonedDateTime.parse(clean, DateTimeFormatter.RFC_1123_DATE_TIME).toEpochSecond()
        } catch (_: Exception) {}
        val fallbackPatterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, d MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd HH:mm:ss"
        )
        for (pattern in fallbackPatterns) {
            try {
                val fmt = DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH)
                return ZonedDateTime.parse(clean, fmt).toEpochSecond()
            } catch (_: Exception) {}
        }
        return System.currentTimeMillis() / 1000L
    }
}
