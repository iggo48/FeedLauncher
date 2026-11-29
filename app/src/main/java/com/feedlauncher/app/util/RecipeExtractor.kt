package com.feedlauncher.app.util

import com.feedlauncher.app.R
import com.feedlauncher.app.FeedLauncherApplication.Companion.str
import com.feedlauncher.app.data.Recipe
import com.feedlauncher.app.data.RecipeIngredient
import com.feedlauncher.app.data.RecipeStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.io.IOException
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit

object RecipeExtractor {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private fun cleanText(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return Jsoup.parse(raw).text()
            .replace(' ', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractDomain(url: String): String {
        return try {
            URI(url).host?.removePrefix("www.").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    suspend fun scrapeRecipe(rawUrl: String): Recipe = withContext(Dispatchers.IO) {
        val normalizedUrl = rawUrl.trim().let {
            if (!it.startsWith("http://", ignoreCase = true) && !it.startsWith("https://", ignoreCase = true)) {
                "https://$it"
            } else {
                it
            }
        }

        val uri = try {
            URI(normalizedUrl)
        } catch (_: Exception) {
            throw IOException(str(R.string.recipe_err_invalid_url))
        }
        if (uri.host.isNullOrBlank()) {
            throw IOException(str(R.string.recipe_err_full_url))
        }

        val isAniaGotuje = normalizedUrl.contains("aniagotuje.pl", ignoreCase = true)

        val reqBuilder = Request.Builder()
            .url(normalizedUrl)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            )
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
            .header("Accept-Language", "pl-PL,pl;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("Cache-Control", "no-cache")
            .header("Upgrade-Insecure-Requests", "1")

        if (isAniaGotuje) {
            reqBuilder.header("Referer", "https://aniagotuje.pl/")
        }

        val html = client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException(str(R.string.extractor_err_http, resp.code))
            }
            resp.body?.string().orEmpty()
        }

        if (html.isBlank()) {
            throw IOException(str(R.string.extractor_err_empty))
        }

        val doc = Jsoup.parse(html, normalizedUrl)
        val domain = extractDomain(normalizedUrl)

        // 1. Dedicated AniaGotuje.pl parser (handles custom DOM structure, ingredient groups, step blocks, and meta info)
        if (isAniaGotuje) {
            parseAniaGotuje(doc, normalizedUrl, domain)?.let { return@withContext it }
        }

        // 2. Standard Schema.org JSON-LD Recipe parser (Kwestia Smaku, Kuchnia Lidla, Moje Wypieki, Allrecipes, etc.)
        parseJsonLdRecipe(doc, normalizedUrl, domain)?.let { return@withContext it }

        // 3. Microdata [itemtype*=Recipe] parser (WP Recipe Maker, Tasty Recipes, older Polish food blogs)
        parseMicrodataRecipe(doc, normalizedUrl, domain)?.let { return@withContext it }

        // 4. Generic Polish/English HTML heuristic fallback
        parseHeuristicRecipe(doc, normalizedUrl, domain)?.let { return@withContext it }

        throw IOException(str(R.string.recipe_err_not_found))
    }

    private fun parseAniaGotuje(doc: Document, url: String, domain: String): Recipe? {
        val title = cleanText(
            doc.selectFirst("h1[itemprop=name], article h1, .article-header h1, h1")?.text()
        ).ifBlank {
            cleanText(doc.selectFirst("meta[property=og:title]")?.attr("content"))
        }
        if (title.isBlank()) return null

        val description = cleanText(
            doc.selectFirst("[itemprop=description], .recipe-description, .article-intro, .intro")?.text()
        ).ifBlank {
            cleanText(doc.selectFirst("meta[property=og:description]")?.attr("content"))
        }

        val imageUrl = resolveHeroImage(doc)

        // Extract times & servings from AniaGotuje recipe-info / meta boxes + JSON-LD if available
        val jsonLdMeta = extractJsonLdRecipeObject(doc)
        var prepTime = jsonLdMeta?.optString("prepTime")?.let { formatIsoDuration(it) }.orEmpty()
        var cookTime = jsonLdMeta?.optString("cookTime")?.let { formatIsoDuration(it) }.orEmpty()
        var totalTime = jsonLdMeta?.optString("totalTime")?.let { formatIsoDuration(it) }.orEmpty()
        var servings = jsonLdMeta?.let { extractYieldFromJsonLd(it) }.orEmpty()

        doc.select(".recipe-info li, .recipe-info div, .recipe-meta li, .recipe-params li, [class*=recipe-info] li, [class*=recipe-meta] span").forEach { el ->
            val t = cleanText(el.text())
            val lower = t.lowercase()
            when {
                prepTime.isBlank() && (lower.contains("przygotowani") || lower.contains("czas przygotowania")) -> {
                    prepTime = t.substringAfter(":", t).trim()
                }
                cookTime.isBlank() && (lower.contains("pieczeni") || lower.contains("gotowani") || lower.contains("smażeni")) -> {
                    cookTime = t.substringAfter(":", t).trim()
                }
                totalTime.isBlank() && lower.contains("czas") -> {
                    totalTime = t.substringAfter(":", t).trim()
                }
                servings.isBlank() && (lower.contains("porcj") || lower.contains("sztuk") || lower.contains("wydajność") || lower.contains("forma")) -> {
                    servings = t.substringAfter(":", t).trim()
                }
            }
        }

        // Ingredients on AniaGotuje.pl:
        // AniaGotuje uses ul.recipe-ing-list with li items (often <span class="ingredient"> + <span class="amount"> or plain text),
        // sometimes preceded by p.ing-header / h3 / strong group headers.
        val ingredients = mutableListOf<RecipeIngredient>()
        val ingContainer = doc.selectFirst("#recipeIngredients, .recipe-ingredients, .ingredients, [class*=recipe-ing]")

        if (ingContainer != null) {
            for (child in ingContainer.children()) {
                val tag = child.tagName().lowercase()
                if (tag in listOf("h2", "h3", "h4", "p") || child.hasClass("ing-header") || child.hasClass("ingredients-group-title")) {
                    val headerText = cleanText(child.text()).trimEnd(':')
                    if (headerText.isNotBlank() && !headerText.equals("Składniki", ignoreCase = true) && headerText.length <= 90) {
                        ingredients.add(RecipeIngredient(text = headerText, isSectionHeader = true))
                    }
                } else if (tag == "ul" || tag == "ol" || child.hasClass("recipe-ing-list")) {
                    val items = if (tag == "ul" || tag == "ol") child.select("> li") else child.select("li")
                    for (li in items) {
                        val parsed = formatAniaIngredientLi(li)
                        if (parsed.isNotBlank()) {
                            ingredients.add(RecipeIngredient(text = parsed, isSectionHeader = false))
                        }
                    }
                }
            }
            if (ingredients.none { !it.isSectionHeader }) {
                ingContainer.select("li").forEach { li ->
                    val parsed = formatAniaIngredientLi(li)
                    if (parsed.isNotBlank()) {
                        ingredients.add(RecipeIngredient(text = parsed, isSectionHeader = false))
                    }
                }
            }
        }

        if (ingredients.none { !it.isSectionHeader }) {
            doc.select("ul.recipe-ing-list li, [itemprop=recipeIngredient], .ingredient-list li").forEach { li ->
                val parsed = formatAniaIngredientLi(li)
                if (parsed.isNotBlank()) {
                    ingredients.add(RecipeIngredient(text = parsed, isSectionHeader = false))
                }
            }
        }

        // Fallback to JSON-LD ingredients if DOM selector matched nothing
        if (ingredients.none { !it.isSectionHeader } && jsonLdMeta != null) {
            val arr = jsonLdMeta.optJSONArray("recipeIngredient")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val line = cleanText(arr.optString(i))
                    if (line.isNotBlank()) {
                        ingredients.add(RecipeIngredient(text = line))
                    }
                }
            }
        }

        // Steps on AniaGotuje.pl:
        // On AniaGotuje.pl, [itemprop=recipeInstructions] or .recipe-steps often wraps ONLY Krok 1 (or the first step block),
        // while Krok 2, Krok 3... follow as sibling .step / .recipe-step / p blocks inside the article body.
        // We collect all step blocks across the full article body and fall back/merge with JSON-LD if needed.
        val steps = mutableListOf<RecipeStep>()
        val seenStepTexts = HashSet<String>()
        var stepCounter = 1

        fun stripLeadingStepPrefix(raw: String): String {
            return raw.replace(Regex("^Krok\\s*\\d+\\s*[:.-]?\\s*", RegexOption.IGNORE_CASE), "").trim()
        }

        fun addUniqueStep(rawText: String, isHeader: Boolean = false) {
            val cleaned = cleanText(rawText)
            if (cleaned.isBlank() || isNoiseStep(cleaned)) return
            if (isHeader) {
                val h = cleaned.trimEnd(':')
                if (h.isNotBlank() &&
                    !h.equals("Przygotowanie", ignoreCase = true) &&
                    !h.equals("Sposób przygotowania", ignoreCase = true) &&
                    !h.equals("Składniki", ignoreCase = true) &&
                    h.length <= 90 &&
                    seenStepTexts.add("H:${h.lowercase()}")
                ) {
                    steps.add(RecipeStep(number = 0, text = h, isSectionHeader = true))
                }
            } else {
                val body = stripLeadingStepPrefix(cleaned)
                val dedupKey = body.lowercase().take(120)
                if (body.length >= 12 && seenStepTexts.add(dedupKey)) {
                    steps.add(RecipeStep(number = stepCounter++, text = body, isSectionHeader = false))
                }
            }
        }

        // Strategy A: Scan all step containers/blocks in document order (handles multiple .recipe-steps / .step / [itemprop=recipeInstructions])
        val allStepBlocks = doc.select(
            "#recipeSteps .step, #recipeSteps .recipe-step, #recipeSteps li, #recipeSteps p, " +
                ".recipe-steps .step, .recipe-steps .recipe-step, .recipe-steps li, .recipe-steps p, " +
                "[itemprop=recipeInstructions] .step, [itemprop=recipeInstructions] .recipe-step, [itemprop=recipeInstructions] li, [itemprop=recipeInstructions] p, [itemprop=recipeInstructions], " +
                ".step, .recipe-step, .instruction-step"
        )
        for (el in allStepBlocks) {
            // Skip outer wrapper if it contains nested step blocks or multiple paragraphs
            if (el.select(".step, .recipe-step, .instruction-step, li").isNotEmpty() || el.select("p").size > 1) {
                continue
            }
            val clone = el.clone()
            clone.select(".step-number, .step-num, .ads, .ad, script, style, figure, figcaption").remove()
            addUniqueStep(clone.text())
        }

        // Strategy B: Walk the full article body after ingredients so no trailing steps or paragraphs are ever truncated
        val articleBody = doc.selectFirst("article .article-content, article .entry-content, .recipe-body, article, main")
        if (articleBody != null) {
            var passedIngredients = ingContainer == null
            for (el in articleBody.select("h2, h3, h4, p, div.step, div.recipe-step, div.recipe-ingredients, ul")) {
                if (el == ingContainer || el.hasClass("recipe-ingredients") || el.id() == "recipeIngredients") {
                    passedIngredients = true
                    continue
                }
                val tag = el.tagName().lowercase()
                if (tag == "ul") continue
                // Skip container divs that wrap multiple paragraphs
                if (tag == "div" && el.select("p").size > 1) continue

                val clone = el.clone()
                clone.select(".step-number, .step-num, .ads, .ad, script, style").remove()
                val txt = cleanText(clone.text())
                if (txt.isBlank()) continue

                if (txt.equals("Składniki", ignoreCase = true)) {
                    passedIngredients = true
                    continue
                }
                if (txt.equals("Przygotowanie", ignoreCase = true) || txt.equals("Sposób przygotowania", ignoreCase = true)) {
                    passedIngredients = true
                    continue
                }
                if (!passedIngredients) continue

                // Stop before comments / related recipes footer sections
                val lowerTxt = txt.lowercase()
                if (lowerTxt.startsWith("komentarze") || lowerTxt.startsWith("dodaj komentarz") || lowerTxt.startsWith("podobne przepisy") || lowerTxt.startsWith("inne przepisy")) {
                    break
                }

                if (tag in listOf("h2", "h3", "h4")) {
                    addUniqueStep(txt, isHeader = true)
                } else if (txt.length >= 18) {
                    addUniqueStep(txt, isHeader = false)
                }
            }
        }

        // Strategy C: Merge any remaining steps from JSON-LD if JSON-LD has more steps
        if (jsonLdMeta != null) {
            val jsonSteps = mutableListOf<RecipeStep>()
            extractStepsFromJsonLd(jsonLdMeta, jsonSteps)
            if (jsonSteps.count { !it.isSectionHeader } > steps.count { !it.isSectionHeader }) {
                steps.clear()
                seenStepTexts.clear()
                stepCounter = 1
                for (js in jsonSteps) {
                    if (js.isSectionHeader) {
                        addUniqueStep(js.text, isHeader = true)
                    } else {
                        addUniqueStep(js.text, isHeader = false)
                    }
                }
            }
        }

        if (ingredients.none { !it.isSectionHeader } && steps.none { !it.isSectionHeader }) {
            return null
        }

        return Recipe(
            id = UUID.randomUUID().toString(),
            title = title,
            sourceUrl = url,
            domain = domain,
            imageUrl = imageUrl,
            description = description,
            prepTime = prepTime,
            cookTime = cookTime,
            totalTime = totalTime,
            servings = servings,
            ingredients = ingredients,
            steps = steps
        )
    }

    private fun formatAniaIngredientLi(li: Element): String {
        val ingName = cleanText(li.selectFirst(".ingredient, .ing-name, .name")?.text())
        val ingAmount = cleanText(li.selectFirst(".amount, .ing-amount, .quantity, .qty")?.text())
        if (ingName.isNotBlank() && ingAmount.isNotBlank()) {
            return "$ingName – $ingAmount"
        }
        return cleanText(li.text())
    }

    private fun parseJsonLdRecipe(doc: Document, url: String, domain: String): Recipe? {
        val obj = extractJsonLdRecipeObject(doc) ?: return null

        val title = cleanText(obj.optString("name")).ifBlank {
            cleanText(doc.selectFirst("h1")?.text())
        }
        if (title.isBlank()) return null

        val description = cleanText(obj.optString("description"))
        val imageUrl = extractImageFromJsonLd(obj, doc) ?: resolveHeroImage(doc)
        val prepTime = formatIsoDuration(obj.optString("prepTime"))
        val cookTime = formatIsoDuration(obj.optString("cookTime"))
        val totalTime = formatIsoDuration(obj.optString("totalTime"))
        val servings = extractYieldFromJsonLd(obj)

        val ingredients = mutableListOf<RecipeIngredient>()
        val ingArr = obj.optJSONArray("recipeIngredient") ?: obj.optJSONArray("ingredients")
        if (ingArr != null) {
            for (i in 0 until ingArr.length()) {
                val item = cleanText(ingArr.optString(i))
                if (item.isNotBlank()) {
                    ingredients.add(RecipeIngredient(text = item))
                }
            }
        }

        val steps = mutableListOf<RecipeStep>()
        extractStepsFromJsonLd(obj, steps)

        if (ingredients.isEmpty() && steps.isEmpty()) return null

        return Recipe(
            id = UUID.randomUUID().toString(),
            title = title,
            sourceUrl = url,
            domain = domain,
            imageUrl = imageUrl,
            description = description,
            prepTime = prepTime,
            cookTime = cookTime,
            totalTime = totalTime,
            servings = servings,
            ingredients = ingredients,
            steps = steps
        )
    }

    private fun extractJsonLdRecipeObject(doc: Document): JSONObject? {
        val scripts = doc.select("script[type=application/ld+json]")
        for (script in scripts) {
            val raw = script.data().trim().ifBlank { script.html().trim() }
            if (raw.isBlank()) continue
            try {
                if (raw.startsWith("[")) {
                    val arr = JSONArray(raw)
                    findRecipeInJsonArray(arr)?.let { return it }
                } else if (raw.startsWith("{")) {
                    val obj = JSONObject(raw)
                    findRecipeInJsonObject(obj)?.let { return it }
                }
            } catch (_: Exception) {
                // Skip malformed JSON-LD block
            }
        }
        return null
    }

    private fun findRecipeInJsonObject(obj: JSONObject): JSONObject? {
        if (isRecipeType(obj.opt("@type"))) return obj
        val graph = obj.optJSONArray("@graph")
        if (graph != null) {
            findRecipeInJsonArray(graph)?.let { return it }
        }
        return null
    }

    private fun findRecipeInJsonArray(arr: JSONArray): JSONObject? {
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            findRecipeInJsonObject(item)?.let { return it }
        }
        return null
    }

    private fun isRecipeType(typeVal: Any?): Boolean {
        return when (typeVal) {
            is String -> typeVal.equals("Recipe", ignoreCase = true) || typeVal.endsWith("/Recipe", ignoreCase = true)
            is JSONArray -> (0 until typeVal.length()).any { isRecipeType(typeVal.opt(it)) }
            else -> false
        }
    }

    private fun extractImageFromJsonLd(obj: JSONObject, doc: Document): String? {
        val img = obj.opt("image")
        val rawUrl = when (img) {
            is String -> img
            is JSONArray -> {
                var found = ""
                for (i in 0 until img.length()) {
                    val el = img.opt(i)
                    found = when (el) {
                        is String -> el
                        is JSONObject -> el.optString("url").ifBlank { el.optString("contentUrl") }
                        else -> ""
                    }
                    if (found.isNotBlank()) break
                }
                found
            }
            is JSONObject -> img.optString("url").ifBlank { img.optString("contentUrl") }
            else -> ""
        }.trim()

        if (rawUrl.isBlank()) return null
        return try {
            doc.baseUri().let { base ->
                if (rawUrl.startsWith("http", ignoreCase = true)) rawUrl else URI(base).resolve(rawUrl).toString()
            }
        } catch (_: Exception) {
            rawUrl.takeIf { it.startsWith("http", ignoreCase = true) }
        }
    }

    private fun extractYieldFromJsonLd(obj: JSONObject): String {
        val y = obj.opt("recipeYield") ?: return ""
        return when (y) {
            is String -> cleanText(y)
            is Number -> y.toString()
            is JSONArray -> {
                val items = (0 until y.length()).mapNotNull { cleanText(y.optString(it)).takeIf { s -> s.isNotBlank() } }
                items.firstOrNull { it.any { ch -> ch.isLetter() } } ?: items.firstOrNull().orEmpty()
            }
            else -> ""
        }
    }

    private fun extractStepsFromJsonLd(obj: JSONObject, outSteps: MutableList<RecipeStep>) {
        val inst = obj.opt("recipeInstructions") ?: return
        var counter = outSteps.count { !it.isSectionHeader } + 1

        fun addStepText(raw: String) {
            val cleaned = cleanText(raw)
            if (cleaned.length >= 6 && !isNoiseStep(cleaned)) {
                outSteps.add(RecipeStep(number = counter++, text = cleaned))
            }
        }

        when (inst) {
            is String -> {
                inst.split(Regex("\\r?\\n+")).forEach { addStepText(it) }
            }
            is JSONArray -> {
                for (i in 0 until inst.length()) {
                    val item = inst.opt(i)
                    when (item) {
                        is String -> addStepText(item)
                        is JSONObject -> {
                            val type = item.optString("@type")
                            if (type.equals("HowToSection", ignoreCase = true)) {
                                val secName = cleanText(item.optString("name")).trimEnd(':')
                                if (secName.isNotBlank()) {
                                    outSteps.add(RecipeStep(number = 0, text = secName, isSectionHeader = true))
                                }
                                val subList = item.optJSONArray("itemListElement")
                                if (subList != null) {
                                    for (j in 0 until subList.length()) {
                                        val sub = subList.opt(j)
                                        when (sub) {
                                            is String -> addStepText(sub)
                                            is JSONObject -> addStepText(sub.optString("text").ifBlank { sub.optString("name") })
                                        }
                                    }
                                }
                            } else {
                                val txt = item.optString("text").ifBlank { item.optString("name") }
                                addStepText(txt)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun parseMicrodataRecipe(doc: Document, url: String, domain: String): Recipe? {
        val root = doc.selectFirst("[itemtype*=schema.org/Recipe], [itemtype*=Recipe]") ?: return null
        val title = cleanText(root.selectFirst("[itemprop=name]")?.text()).ifBlank {
            cleanText(doc.selectFirst("h1")?.text())
        }
        if (title.isBlank()) return null

        val description = cleanText(root.selectFirst("[itemprop=description]")?.text())
        val imageUrl = resolveHeroImage(doc)
        val prepTime = formatIsoDuration(
            root.selectFirst("[itemprop=prepTime]")?.attr("content")?.ifBlank {
                root.selectFirst("[itemprop=prepTime]")?.attr("datetime")?.ifBlank {
                    root.selectFirst("[itemprop=prepTime]")?.text()
                }
            }.orEmpty()
        )
        val cookTime = formatIsoDuration(
            root.selectFirst("[itemprop=cookTime]")?.attr("content")?.ifBlank {
                root.selectFirst("[itemprop=cookTime]")?.attr("datetime")?.ifBlank {
                    root.selectFirst("[itemprop=cookTime]")?.text()
                }
            }.orEmpty()
        )
        val totalTime = formatIsoDuration(
            root.selectFirst("[itemprop=totalTime]")?.attr("content")?.ifBlank {
                root.selectFirst("[itemprop=totalTime]")?.attr("datetime")?.ifBlank {
                    root.selectFirst("[itemprop=totalTime]")?.text()
                }
            }.orEmpty()
        )
        val servings = cleanText(
            root.selectFirst("[itemprop=recipeYield]")?.attr("content")?.ifBlank {
                root.selectFirst("[itemprop=recipeYield]")?.text()
            }
        )

        val ingredients = root.select("[itemprop=recipeIngredient], [itemprop=ingredients]")
            .map { cleanText(it.text()) }
            .filter { it.isNotBlank() }
            .map { RecipeIngredient(text = it) }

        val steps = mutableListOf<RecipeStep>()
        var idx = 1
        val instEls = root.select("[itemprop=recipeInstructions] li, [itemprop=recipeInstructions] p, [itemprop=recipeInstructions]")
        val seen = HashSet<String>()
        for (el in instEls) {
            if (el.attr("itemprop") == "recipeInstructions" && el.select("li, p").isNotEmpty()) continue
            val t = cleanText(el.text())
            if (t.length >= 8 && seen.add(t) && !isNoiseStep(t)) {
                steps.add(RecipeStep(number = idx++, text = t))
            }
        }

        if (ingredients.isEmpty() && steps.isEmpty()) return null

        return Recipe(
            id = UUID.randomUUID().toString(),
            title = title,
            sourceUrl = url,
            domain = domain,
            imageUrl = imageUrl,
            description = description,
            prepTime = prepTime,
            cookTime = cookTime,
            totalTime = totalTime,
            servings = servings,
            ingredients = ingredients,
            steps = steps
        )
    }

    private fun parseHeuristicRecipe(doc: Document, url: String, domain: String): Recipe? {
        val title = cleanText(doc.selectFirst("h1")?.text()).ifBlank {
            cleanText(doc.selectFirst("meta[property=og:title]")?.attr("content"))
        }
        if (title.isBlank()) return null

        val description = cleanText(doc.selectFirst("meta[property=og:description]")?.attr("content"))
        val imageUrl = resolveHeroImage(doc)

        val ingredients = doc.select(
            ".wprm-recipe-ingredient, .tasty-recipes-ingredients li, .recipe-ingredients li, .ingredients li, [class*=ingredient] li"
        ).map { cleanText(it.text()) }
            .filter { it.isNotBlank() && it.length <= 160 }
            .distinct()
            .map { RecipeIngredient(text = it) }

        val steps = mutableListOf<RecipeStep>()
        var idx = 1
        doc.select(
            ".wprm-recipe-instruction-text, .tasty-recipes-instructions li, .recipe-instructions li, .recipe-steps li, .instructions li, .preparation li"
        ).map { cleanText(it.text()) }
            .filter { it.length >= 10 && !isNoiseStep(it) }
            .distinct()
            .forEach { steps.add(RecipeStep(number = idx++, text = it)) }

        if (ingredients.isEmpty() && steps.isEmpty()) return null

        return Recipe(
            id = UUID.randomUUID().toString(),
            title = title,
            sourceUrl = url,
            domain = domain,
            imageUrl = imageUrl,
            description = description,
            ingredients = ingredients,
            steps = steps
        )
    }

    private fun resolveHeroImage(doc: Document): String? {
        val metaSelectors = listOf(
            "meta[property=og:image]",
            "meta[property=og:image:secure_url]",
            "meta[name=twitter:image]",
            "link[rel=image_src]"
        )
        for (sel in metaSelectors) {
            val el = doc.selectFirst(sel) ?: continue
            val raw = el.absUrl("content").ifBlank {
                el.absUrl("href").ifBlank {
                    el.attr("content").ifBlank { el.attr("href") }
                }
            }.trim()
            if (raw.startsWith("http", ignoreCase = true)) {
                return raw
            }
        }
        val img = doc.selectFirst("article img, .recipe-image img, main img")
        if (img != null) {
            val src = img.absUrl("data-src").ifBlank {
                img.absUrl("data-lazy-src").ifBlank {
                    img.absUrl("src")
                }
            }.trim()
            if (src.startsWith("http", ignoreCase = true)) return src
        }
        return null
    }

    private fun formatIsoDuration(raw: String): String {
        val trimmed = cleanText(raw)
        if (trimmed.isBlank()) return ""
        if (!trimmed.startsWith("PT", ignoreCase = true) && !trimmed.startsWith("P", ignoreCase = true)) {
            return trimmed
        }
        val regex = Regex("P(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?)?", RegexOption.IGNORE_CASE)
        val m = regex.matchEntire(trimmed) ?: return trimmed
        val days = m.groupValues[1].toIntOrNull() ?: 0
        val hours = m.groupValues[2].toIntOrNull() ?: 0
        val mins = m.groupValues[3].toIntOrNull() ?: 0
        val parts = mutableListOf<String>()
        if (days > 0) parts.add("${days} d")
        if (hours > 0) parts.add(str(R.string.time_hours_ago, hours))
        if (mins > 0) parts.add("${mins} min")
        return parts.joinToString(" ").ifBlank { trimmed }
    }

    private fun isNoiseStep(text: String): Boolean {
        val lower = text.lowercase()
        return lower.startsWith("reklama") ||
            lower.startsWith("udostępnij") ||
            lower.startsWith("drukuj") ||
            lower.startsWith("zobacz również") ||
            lower.startsWith("zobacz także") ||
            lower.startsWith("polecamy") ||
            lower.contains("polityka prywatności") ||
            lower.contains("pliki cookies")
    }
}
