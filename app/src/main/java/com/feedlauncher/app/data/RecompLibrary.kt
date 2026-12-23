package com.feedlauncher.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** A recompiled / ported game the user added by hand to the Games tab ("Recomps"). */
data class RecompEntry(
    val id: String,
    val name: String,
    /** Desktop: path of the program to start. Android: package name of the app. */
    val target: String,
    /** Optional cover: image URL or file path. */
    val cover: String = ""
)

/** The user's list of recomps, kept in preferences as JSON. */
object RecompStore {
    private fun prefs(context: Context) = context.getSharedPreferences("recomps", Context.MODE_PRIVATE)

    fun all(context: Context): List<RecompEntry> = try {
        val arr = JSONArray(prefs(context).getString("list", null) ?: "[]")
        (0 until arr.length()).map { arr.getJSONObject(it) }.map {
            RecompEntry(it.getString("id"), it.optString("name"), it.optString("target"), it.optString("cover"))
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun save(context: Context, list: List<RecompEntry>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name).put("target", it.target).put("cover", it.cover))
        }
        prefs(context).edit().putString("list", arr.toString()).apply()
    }

    /** Adds a new entry, or replaces the one with the same id. */
    fun put(context: Context, entry: RecompEntry) {
        val list = all(context).toMutableList()
        val i = list.indexOfFirst { it.id == entry.id }
        if (i >= 0) list[i] = entry else list.add(entry)
        save(context, list)
    }

    fun remove(context: Context, id: String) = save(context, all(context).filterNot { it.id == id })
}
