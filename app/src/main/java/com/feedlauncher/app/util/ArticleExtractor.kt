package com.feedlauncher.app.util

import com.feedlauncher.app.R
import com.feedlauncher.app.FeedLauncherApplication.Companion.str
import com.feedlauncher.app.data.ReaderBlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Entities
import java.io.IOException
import java.util.concurrent.TimeUnit

object ArticleExtractor {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val noiseSelector = listOf(
        "script", "style", "nav", "header", "footer", "aside", "form", "iframe", "noscript",
        "button", "svg", "input", "select", "textarea",
        "[role=navigation]", "[role=banner]", "[role=complementary]", "[role=dialog]",
        "[aria-hidden=true]",
        ".comments", "#comments", ".comment-list", ".disqus",
        ".related", ".related-posts", ".related-articles", ".recommended", ".see-also",
        ".relatedNews", ".related-news", ".newsRelated", ".news-related", ".moreNews",
        ".share", ".social", ".social-share", ".share-buttons",
        ".newsletter", ".subscribe", ".subscription",
        ".ads", ".ad", ".advert", ".advertisement", ".adSlot", ".ad-slot",
        ".cookie", ".cookies", ".gdpr", ".consent", ".popup", ".modal",
        ".breadcrumbs", ".breadcrumb", ".tags", ".tag-list", ".post-tags",
        ".author-bio", ".author-box", ".post-meta", ".article-meta", ".entry-meta", ".byline",
        ".navigation", ".pagination", ".pager", ".prev-next",
        // Filmweb-specific non-article widgets
        ".filmwebBanner", ".news__tags", ".news__entities", ".newsEntities",
        ".entityList", ".news__source", ".newsAuthor", ".news__author",
        ".newsGallery", ".newsVideo", ".videoPlayer", "[data-source=related]",
        "[class*=googleNews]", "[class*=GoogleNews]", "[class*=preferredSource]",
        "[class*=relatedNews]", "[class*=moreNews]", "[class*=entityCard]"
    ).joinToString(", ")

    private val contentSelectors = listOf(
        // Filmweb specific article body containers
        ".newsMainSection__text",
        ".newsMainSection__description",
        ".newsContent__text",
        ".newsContent",
        ".newsText",
        ".news__text",
        ".news__description",
        ".filmwebNews__text",
        ".page__text",
        "[data-target=newsContent]",
        // Standard schema & CMS article body containers
        "[itemprop=articleBody]",
        "article .entry-content",
        "article .post-content",
        "article .article-content",
        "article .article__content",
        "article .article-body",
        "article .article__body",
        "article .content__body",
        ".entry-content",
        ".post-content",
        ".article-content",
        ".article__content",
        ".article-body",
        ".article__body",
        ".story-body",
        ".td-post-content",
        ".single-content",
        ".post-body",
        ".news-content",
        ".text-content",
        "article",
        "main"
    )

    private val noiseTextPrefixes = listOf(
        "dodaj filmweb jako preferowane",
        "zobacz również:",
        "zobacz także:",
        "czytaj również:",
        "czytaj także:",
        "polecamy:",
        "najnowsze newsy",
        "powiązane newsy",
        "powiązane artykuły",
        "źródło:",
        "autor:",
        "reklama",
        "wideo:",
        "zwiastun gry",
        "zwiastun filmu"
    )

    private fun normalizeSpaces(raw: String): String {
        return raw.replace(' ', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Heuristic: returns true when RSS feed only included a headline + short lead/teaser.
     */
    fun looksTruncated(htmlContent: String, snippet: String): Boolean {
        val text = if (htmlContent.isNotBlank()) {
            normalizeSpaces(Jsoup.parse(htmlContent).text())
        } else {
            normalizeSpaces(snippet)
        }
        if (text.length < 650) return true
        if (text.endsWith("...") || text.endsWith("…") || text.endsWith("[…]")) return true
        val lower = text.lowercase()
        if (lower.endsWith("czytaj dalej") || lower.endsWith("czytaj więcej") || lower.endsWith("read more")) {
            return true
        }
        return false
    }

    /**
     * Lightweight thumbnail fetcher for feeds (such as The Hollywood Reporter) that omit
     * post images in RSS XML but expose og:image / twitter:image in the page metadata.
     */
    suspend fun fetchPreviewImageUrl(url: String): String? = withContext(Dispatchers.IO) {
        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            return@withContext null
        }

        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            )
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val rawHtml = response.body?.string().orEmpty()
                if (rawHtml.isBlank()) return@withContext null
                val doc = Jsoup.parse(rawHtml, url)

                val metaSelectors = listOf(
                    "meta[property=og:image]",
                    "meta[property=og:image:secure_url]",
                    "meta[name=twitter:image]",
                    "meta[name=twitter:image:src]",
                    "meta[itemprop=image]",
                    "link[rel=image_src]"
                )
                for (sel in metaSelectors) {
                    val el = doc.selectFirst(sel) ?: continue
                    val raw = el.absUrl("content").ifBlank {
                        el.absUrl("href").ifBlank {
                            el.attr("content").ifBlank { el.attr("href") }
                        }
                    }.trim()
                    if (raw.startsWith("http", ignoreCase = true) && isValidPreviewImage(raw)) {
                        return@withContext raw
                    }
                }

                val jsonLdImage = extractJsonLdImage(doc)
                if (!jsonLdImage.isNullOrBlank() && isValidPreviewImage(jsonLdImage)) {
                    return@withContext jsonLdImage
                }

                val heroImg = doc.select("article img, main img, figure img").firstOrNull { img ->
                    val src = resolveBestImageSrc(img)
                    src != null && isValidArticleImage(img, src)
                }
                if (heroImg != null) {
                    return@withContext resolveBestImageSrc(heroImg)
                }

                null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchFullArticleHtml(url: String): String = withContext(Dispatchers.IO) {
        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            throw IOException(str(R.string.extractor_err_invalid_url))
        }

        val isFilmweb = url.contains("filmweb.pl", ignoreCase = true)

        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                if (isFilmweb) {
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                } else {
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                }
            )
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "pl-PL,pl;q=0.9,en-US;q=0.8,en;q=0.7")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException(str(R.string.extractor_err_http, response.code))
            }
            val rawHtml = response.body?.string().orEmpty()
            if (rawHtml.isBlank()) {
                throw IOException(str(R.string.extractor_err_empty))
            }
            val doc = Jsoup.parse(rawHtml, url)

            // 1. Check JSON-LD NewsArticle / Article "articleBody" before stripping <script> tags
            val jsonLdBody = extractJsonLdArticleBody(doc)

            // 2. Dedicated Filmweb extractor (handles Filmweb's newsLead + newsText + inline state)
            if (isFilmweb) {
                val filmwebHtml = extractFilmwebArticleHtml(doc, jsonLdBody)
                if (!filmwebHtml.isNullOrBlank()) {
                    return@use filmwebHtml
                }
            }

            val mainElement = extractMainContainer(doc)
            val extractedHtml = mainElement?.html().orEmpty()
            val plainLen = normalizeSpaces(Jsoup.parse(extractedHtml).text()).length

            if (!jsonLdBody.isNullOrBlank() && (plainLen < 220 || jsonLdBody.length > plainLen * 1.4)) {
                return@use textToParagraphsHtml(jsonLdBody)
            }

            if (plainLen < 120) {
                if (!jsonLdBody.isNullOrBlank()) {
                    return@use textToParagraphsHtml(jsonLdBody)
                }
                throw IOException(str(R.string.extractor_err_blocked))
            }
            extractedHtml
        }
    }

    private fun extractFilmwebArticleHtml(doc: Document, jsonLdBody: String?): String? {
        val parts = mutableListOf<String>()
        val seen = mutableSetOf<String>()

        fun addParagraph(raw: String) {
            val clean = normalizeSpaces(raw)
            if (clean.length >= 25 && !isNoiseLine(clean) && seen.add(clean.lowercase())) {
                parts.add("<p>${Entities.escape(clean)}</p>")
            }
        }

        // A. Lead paragraph(s)
        val leadEls = doc.select(
            ".newsLead, .news__lead, .newsMainSection__lead, .newsContent__lead, [class*=newsLead], [class*=news__lead]"
        )
        for (el in leadEls) {
            addParagraph(el.text())
        }

        // B. Main Filmweb news body container(s)
        val bodyContainers = doc.select(
            ".newsMainSection__text, .newsMainSection__description, .newsContent__text, .newsContent, .newsText, .news__text, .news__description, [itemprop=articleBody]"
        )
        for (container in bodyContainers) {
            val clone = container.clone()
            clone.select(noiseSelector).remove()
            // Split on <br> so Filmweb text blocks separated by <br><br> become clean paragraphs
            clone.select("br").append("\n")
            val blockChildren = clone.select("p, div, blockquote, h2, h3")
            if (blockChildren.isNotEmpty()) {
                for (child in blockChildren) {
                    val childClone = child.clone()
                    childClone.select("div, section, aside, ul, ol").remove()
                    childClone.text().split("\n").forEach { addParagraph(it) }
                }
            }
            // Also capture direct text + inline links directly inside the container
            val directClone = clone.clone()
            directClone.select("p, div, section, aside, ul, ol, blockquote, h1, h2, h3, h4, figure").remove()
            directClone.text().split("\n").forEach { addParagraph(it) }
        }

        // C. JSON-LD articleBody fallback/supplement if DOM extraction was sparse
        if (!jsonLdBody.isNullOrBlank()) {
            val currentTotalLen = parts.sumOf { it.length }
            if (currentTotalLen < 250 || jsonLdBody.length > currentTotalLen * 1.3) {
                jsonLdBody.split(Regex("\\n+|(?<=[.!?])\\s{2,}")).forEach { addParagraph(it) }
            }
        }

        // D. Walk DOM between <h1> headline and end-of-article markers if specific selectors matched nothing
        if (parts.isEmpty()) {
            val h1 = doc.selectFirst("h1")
            val scope = h1?.parents()?.firstOrNull { p ->
                val cls = p.className().lowercase()
                p.tagName() == "article" || p.tagName() == "main" ||
                    cls.contains("news") || cls.contains("page__container")
            } ?: doc.body()

            val cleanScope = scope.clone()
            cleanScope.select(noiseSelector).remove()
            val h1Text = normalizeSpaces(h1?.text().orEmpty()).lowercase()

            for (el in cleanScope.select("p, div, span, blockquote")) {
                val t = normalizeSpaces(el.text())
                val lower = t.lowercase()
                if (lower.startsWith("zwiastun gry") ||
                    lower.startsWith("dodaj filmweb jako preferowane") ||
                    lower.startsWith("najnowsze newsy")
                ) {
                    break
                }
                if (t.length < 45 || lower == h1Text || isNoiseLine(t)) continue
                if (el.select("p, div, section, article, ul, ol").isNotEmpty()) continue
                val linkDensity = normalizeSpaces(el.select("a").text()).length.toDouble() / t.length
                val hasSentencePunct = t.contains('.') || t.contains(',') || t.contains('!') || t.contains('?')
                if (hasSentencePunct && linkDensity < 0.65) {
                    addParagraph(t)
                }
            }
        }

        return if (parts.isNotEmpty()) parts.joinToString("\n") else null
    }

    private fun extractJsonLdArticleBody(doc: Document): String? {
        val scripts = doc.select("script[type=application/ld+json]")
        for (script in scripts) {
            val raw = script.data().trim()
            if (raw.isBlank()) continue
            val found = findJsonFieldRecursive(raw, "articleBody")
            if (!found.isNullOrBlank() && found.trim().length >= 160) {
                return normalizeSpaces(Jsoup.parse(found).text())
            }
        }
        return null
    }

    private fun extractJsonLdImage(doc: Document): String? {
        val scripts = doc.select("script[type=application/ld+json]")
        for (script in scripts) {
            val raw = script.data().trim()
            if (raw.isBlank()) continue
            val found = findJsonFieldRecursive(raw, "image")
            if (!found.isNullOrBlank() && found.startsWith("http", ignoreCase = true)) {
                return found.trim()
            }
        }
        return null
    }

    private fun findJsonFieldRecursive(rawJson: String, targetKey: String): String? {
        return try {
            val trimmed = rawJson.trim()
            if (trimmed.startsWith("{")) {
                searchJsonObject(JSONObject(trimmed), targetKey)
            } else if (trimmed.startsWith("[")) {
                searchJsonArray(JSONArray(trimmed), targetKey)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun searchJsonObject(obj: JSONObject, targetKey: String): String? {
        if (obj.has(targetKey)) {
            val value = obj.opt(targetKey)
            when (value) {
                is String -> if (value.isNotBlank()) return value
                is JSONObject -> {
                    val u = value.optString("url")
                    if (u.isNotBlank()) return u
                }
                is JSONArray -> {
                    for (i in 0 until value.length()) {
                        val item = value.opt(i)
                        if (item is String && item.isNotBlank()) return item
                        if (item is JSONObject) {
                            val u = item.optString("url")
                            if (u.isNotBlank()) return u
                        }
                    }
                }
            }
        }
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val child = obj.opt(k)
            val res = when (child) {
                is JSONObject -> searchJsonObject(child, targetKey)
                is JSONArray -> searchJsonArray(child, targetKey)
                else -> null
            }
            if (!res.isNullOrBlank()) return res
        }
        return null
    }

    private fun searchJsonArray(arr: JSONArray, targetKey: String): String? {
        for (i in 0 until arr.length()) {
            val item = arr.opt(i)
            val res = when (item) {
                is JSONObject -> searchJsonObject(item, targetKey)
                is JSONArray -> searchJsonArray(item, targetKey)
                else -> null
            }
            if (!res.isNullOrBlank()) return res
        }
        return null
    }

    private fun textToParagraphsHtml(text: String): String {
        val parts = text.split(Regex("\\n+|(?<=[.!?])\\s{2,}"))
            .map { normalizeSpaces(it) }
            .filter { it.isNotBlank() }
        return if (parts.size > 1) {
            parts.joinToString("\n") { "<p>${Entities.escape(it)}</p>" }
        } else {
            "<p>${Entities.escape(text)}</p>"
        }
    }

    private fun extractMainContainer(doc: Document): Element? {
        doc.select(noiseSelector).remove()

        for (selector in contentSelectors) {
            val candidates = doc.select(selector)
            var bestCandidate: Element? = null
            var bestScore = 0.0
            for (el in candidates) {
                val score = scoreContainer(el)
                if (score > bestScore) {
                    bestScore = score
                    bestCandidate = el
                }
            }
            if (bestCandidate != null && bestScore >= 140.0) {
                return bestCandidate
            }
        }

        var bestFallback: Element? = null
        var bestFallbackScore = 0.0
        for (el in doc.body().select("div, section, article")) {
            val score = scoreContainer(el)
            if (score > bestFallbackScore) {
                bestFallbackScore = score
                bestFallback = el
            }
        }
        return bestFallback ?: doc.body()
    }

    private fun scoreContainer(el: Element): Double {
        val text = normalizeSpaces(el.text())
        val totalLen = text.length
        if (totalLen < 140) return 0.0

        val linkLen = normalizeSpaces(el.select("a").text()).length
        val linkDensity = linkLen.toDouble() / totalLen.coerceAtLeast(1)
        if (linkDensity > 0.65) return 0.0

        val paragraphs = el.select("p")
        var pTextLen = 0
        var commas = 0
        for (p in paragraphs) {
            val pt = normalizeSpaces(p.text())
            if (pt.length >= 25) {
                pTextLen += pt.length
                commas += pt.count { it == ',' || it == '.' }
            }
        }

        val directOwnLen = normalizeSpaces(el.ownText()).length
        val effectiveText = when {
            pTextLen > 120 -> pTextLen.toDouble()
            directOwnLen > 120 -> (directOwnLen + linkLen * 0.6)
            else -> totalLen * 0.55
        }
        val sentencePunct = text.count { it == ',' || it == '.' }
        var score = effectiveText + ((commas.coerceAtLeast(sentencePunct / 2)) * 12.0)

        val idClass = "${el.id()} ${el.className()}".lowercase()
        if (idClass.contains("newscontent") || idClass.contains("newstext") ||
            idClass.contains("news__text") || idClass.contains("page__text") ||
            idClass.contains("articlebody")
        ) {
            score *= 1.6
        } else if (idClass.contains("article") || idClass.contains("content") ||
            idClass.contains("entry") || idClass.contains("post") || idClass.contains("story")
        ) {
            score *= 1.25
        }
        if (idClass.contains("comment") || idClass.contains("footer") ||
            idClass.contains("sidebar") || idClass.contains("menu") ||
            idClass.contains("widget") || idClass.contains("related")
        ) {
            score *= 0.25
        }

        return score * (1.0 - linkDensity * 0.7)
    }

    fun parseHtmlToBlocks(
        html: String,
        baseUrl: String,
        heroImageUrl: String?,
        articleTitle: String = "",
        fallbackLead: String = ""
    ): List<ReaderBlock> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html, baseUrl)
        doc.select(noiseSelector).remove()

        val blocks = mutableListOf<ReaderBlock>()
        val seenImages = mutableSetOf<String>()
        val seenTexts = mutableSetOf<String>()
        if (!heroImageUrl.isNullOrBlank()) seenImages.add(heroImageUrl.trim())
        val normalizedTitle = normalizeSpaces(articleTitle).lowercase()

        val elements = doc.body().select("h1, h2, h3, h4, p, blockquote, li, img, div, section")
        for (el in elements) {
            val tag = el.tagName().lowercase()
            when (tag) {
                "h1", "h2", "h3", "h4" -> {
                    val t = normalizeSpaces(el.text())
                    if (t.isNotBlank() &&
                        t.lowercase() != normalizedTitle &&
                        !isNoiseLine(t) &&
                        seenTexts.add(t.lowercase())
                    ) {
                        blocks.add(ReaderBlock.Heading(t))
                    }
                }
                "blockquote" -> {
                    val t = normalizeSpaces(el.text())
                    if (t.isNotBlank() && !isNoiseLine(t) && seenTexts.add(t.lowercase())) {
                        blocks.add(ReaderBlock.Quote(t))
                    }
                }
                "li" -> {
                    if (el.parents().any { it.tagName().equals("nav", ignoreCase = true) }) continue
                    val t = normalizeSpaces(el.text())
                    val linksCount = el.select("a").size
                    val linkDensity = normalizeSpaces(el.select("a").text()).length.toDouble() / t.length.coerceAtLeast(1)
                    if (linksCount >= 1 && linkDensity > 0.75 && !t.contains(".")) continue
                    if (t.length >= 4 && !isNoiseLine(t) && seenTexts.add(t.lowercase())) {
                        blocks.add(ReaderBlock.Paragraph("• $t"))
                    }
                }
                "p" -> {
                    if (el.parents().any { it.tagName().equals("blockquote", ignoreCase = true) }) continue
                    val t = normalizeSpaces(el.text())
                    if (t.isNotBlank() &&
                        t.lowercase() != normalizedTitle &&
                        !isNoiseLine(t) &&
                        seenTexts.add(t.lowercase())
                    ) {
                        blocks.add(ReaderBlock.Paragraph(t))
                    }
                }
                "div", "section" -> {
                    val directBlocks = el.select("> p, > div, > section, > article, > ul, > ol, > blockquote, > h1, > h2, > h3, > h4")
                    if (directBlocks.isEmpty()) {
                        val fullText = normalizeSpaces(el.text())
                        val linkLen = normalizeSpaces(el.select("a").text()).length
                        val linkDensity = linkLen.toDouble() / fullText.length.coerceAtLeast(1)
                        val hasSentencePunct = fullText.contains('.') || fullText.contains(',') ||
                            fullText.contains('!') || fullText.contains('?')
                        val allowedLinkDensity = if (hasSentencePunct) 0.72 else 0.35

                        if (fullText.length >= 40 &&
                            linkDensity <= allowedLinkDensity &&
                            fullText.lowercase() != normalizedTitle &&
                            !isNoiseLine(fullText) &&
                            seenTexts.add(fullText.lowercase())
                        ) {
                            blocks.add(ReaderBlock.Paragraph(fullText))
                        }
                    } else {
                        val inlineClone = el.clone()
                        inlineClone.select("> p, > div, > section, > article, > ul, > ol, > blockquote, > h1, > h2, > h3, > h4, > figure").remove()
                        inlineClone.select("br").append("\n")
                        for (segment in inlineClone.text().split("\n")) {
                            val mixedParagraph = normalizeSpaces(segment)
                            if (mixedParagraph.length >= 35 &&
                                mixedParagraph.lowercase() != normalizedTitle &&
                                !isNoiseLine(mixedParagraph) &&
                                seenTexts.add(mixedParagraph.lowercase())
                            ) {
                                blocks.add(ReaderBlock.Paragraph(mixedParagraph))
                            }
                        }
                    }
                }
                "img" -> {
                    val src = resolveBestImageSrc(el)
                    if (src != null && isValidArticleImage(el, src) && seenImages.add(src)) {
                        blocks.add(ReaderBlock.Image(src, el.attr("alt").takeIf { it.isNotBlank() }))
                    }
                }
            }
        }

        // Prepend RSS lead/snippet if the extracted body doesn't already include it
        val cleanLead = normalizeSpaces(fallbackLead).removeSuffix("...").removeSuffix("…").trim()
        if (cleanLead.length >= 40) {
            val leadPrefix = cleanLead.take(50).lowercase()
            val alreadyPresent = blocks.any { b ->
                when (b) {
                    is ReaderBlock.Paragraph -> b.text.lowercase().contains(leadPrefix)
                    else -> false
                }
            }
            if (!alreadyPresent) {
                blocks.add(0, ReaderBlock.Paragraph(normalizeSpaces(fallbackLead)))
            }
        }

        if (blocks.isEmpty()) {
            val fallback = normalizeSpaces(doc.text())
            if (fallback.isNotBlank()) {
                blocks.add(ReaderBlock.Paragraph(fallback))
            }
        }

        return blocks
    }

    private fun isNoiseLine(text: String): Boolean {
        val clean = normalizeSpaces(text)
        val lower = clean.lowercase()
        if (noiseTextPrefixes.any { lower.startsWith(it) }) return true
        // Filter metadata lines like "VGC / autor: Marcin Pietrzyk / 27-11-2026 13:57"
        if ((lower.contains("/ autor:") || lower.contains("/autor:")) && clean.length < 120) return true
        // Filter movie/game catalog cards like "Grand Theft Auto V (2013)"
        if (Regex("^.+\\(\\d{4}\\)$").matches(clean) && clean.length < 80) return true
        return false
    }

    private fun resolveBestImageSrc(img: Element): String? {
        val candidates = listOf(
            img.absUrl("data-src"),
            img.absUrl("data-lazy-src"),
            img.absUrl("data-original"),
            img.absUrl("data-orig-file"),
            img.absUrl("src"),
            img.attr("data-src"),
            img.attr("data-lazy-src"),
            img.attr("data-original"),
            img.attr("data-orig-file"),
            img.attr("src")
        )
        for (c in candidates) {
            val trimmed = c.trim()
            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                return trimmed
            }
        }
        val srcset = img.attr("srcset").ifBlank { img.attr("data-srcset") }
        if (srcset.isNotBlank()) {
            val firstUrl = srcset.split(",").lastOrNull()?.trim()?.substringBefore(" ")?.trim().orEmpty()
            if (firstUrl.startsWith("http://", ignoreCase = true) ||
                firstUrl.startsWith("https://", ignoreCase = true)
            ) {
                return firstUrl
            }
        }
        return null
    }

    private fun isValidPreviewImage(src: String): Boolean {
        val lower = src.substringBefore("?").lowercase()
        return !lower.contains("gravatar.com") &&
            !lower.contains("pixel") &&
            !lower.contains("1x1") &&
            !lower.endsWith(".svg") &&
            !lower.endsWith(".ico")
    }

    private fun isValidArticleImage(img: Element, src: String): Boolean {
        val lower = src.lowercase()
        val pathOnly = lower.substringBefore("?")
        if (lower.contains("gravatar.com") ||
            lower.contains("feedburner.com") ||
            lower.contains("pixel") ||
            lower.contains("doubleclick") ||
            lower.contains("1x1") ||
            lower.contains("spacer") ||
            lower.contains("emoji") ||
            lower.contains("/avatar") ||
            lower.contains("/icon") ||
            lower.contains("logo") ||
            lower.contains("fwcdn.pl/gf/") ||
            pathOnly.endsWith(".svg")
        ) {
            return false
        }
        val w = img.attr("width").toIntOrNull()
        val h = img.attr("height").toIntOrNull()
        if ((w != null && w < 80) || (h != null && h < 80)) {
            return false
        }
        return true
    }
}
