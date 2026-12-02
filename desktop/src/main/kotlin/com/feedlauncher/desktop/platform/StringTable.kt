package com.feedlauncher.desktop.platform

import com.feedlauncher.app.R_STRING_NAMES
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/** Loads the Android strings.xml files (bundled as resources) and serves them by generated R.string ids. */
object StringTable {
    private fun load(path: String): Map<String, String> {
        val stream = StringTable::class.java.classLoader.getResourceAsStream(path) ?: return emptyMap()
        val doc = stream.use { DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it) }
        val out = HashMap<String, String>()
        val nodes = doc.getElementsByTagName("string")
        for (i in 0 until nodes.length) {
            val n = nodes.item(i)
            val name = n.attributes.getNamedItem("name")?.nodeValue ?: continue
            out[name] = unescape(n.textContent ?: "")
        }
        return out
    }

    private fun unescape(raw: String): String {
        var s = raw.trim()
        if (s.length >= 2 && s.startsWith("\"") && s.endsWith("\"")) s = s.substring(1, s.length - 1)
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (val n = s[i + 1]) {
                    'n' -> sb.append('\n')
                    't' -> sb.append('\t')
                    'u' -> if (i + 5 < s.length + 0 && s.length >= i + 6) {
                        sb.append(s.substring(i + 2, i + 6).toInt(16).toChar()); i += 4
                    }
                    else -> sb.append(n)
                }
                i += 2
            } else {
                sb.append(c); i++
            }
        }
        return sb.toString()
    }

    private val defaults: Map<String, String> by lazy { load("strings/values.xml") }
    private val localized: Map<String, String> by lazy {
        val lang = Locale.getDefault().language
        if (lang == "en") emptyMap() else load("strings/values-$lang.xml")
    }

    fun get(id: Int): String {
        val name = R_STRING_NAMES.getOrNull(id - 1) ?: return ""
        return localized[name] ?: defaults[name] ?: name
    }

    fun get(id: Int, vararg args: Any): String {
        val fmt = get(id)
        return try {
            String.format(Locale.getDefault(), fmt, *args)
        } catch (_: Exception) {
            fmt
        }
    }
}
