package com.feedlauncher.app.data

import android.content.Context

/**
 * Per-game cover / logo chosen by the user (any game: Steam, ROM, recomp, installed app). [key] identifies the game:
 * the file name for ROMs, "steam_<id>", "recomp_<id>", "app_<package>".
 */
object GameArt {
    private fun prefs(context: Context) = context.getSharedPreferences("game_art", Context.MODE_PRIVATE)

    fun cover(context: Context, key: String): String? = prefs(context).getString("cover_$key", null)?.takeIf { it.isNotBlank() }

    /** Falls back to the logo chosen before this existed (ROM file names). */
    fun logo(context: Context, key: String): String? =
        prefs(context).getString("logo_$key", null)?.takeIf { it.isNotBlank() } ?: RomSettings.logoOverride(context, key)

    fun setCover(context: Context, key: String, value: String?) {
        prefs(context).edit().apply { if (value.isNullOrBlank()) remove("cover_$key") else putString("cover_$key", value.trim()) }.apply()
    }

    fun setLogo(context: Context, key: String, value: String?) {
        prefs(context).edit().apply { if (value.isNullOrBlank()) remove("logo_$key") else putString("logo_$key", value.trim()) }.apply()
        RomSettings.setLogoOverride(context, key, null)
    }
}
