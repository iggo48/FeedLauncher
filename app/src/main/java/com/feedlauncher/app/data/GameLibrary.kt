package com.feedlauncher.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.feedlauncher.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

// Android: the Games tab lists installed apps that Android classifies as games.
// (The desktop build provides its own implementation of these declarations that reads the Steam library.)

internal val GamesEmptyHintRes = R.string.games_empty_android

/** Android lists installed games; desktop lists Steam games (shown with the Steam logo). */
internal const val GamesAreSteam = false

suspend fun loadInstalledGames(context: Context): List<GameEntry> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val main = Intent(Intent.ACTION_MAIN, null).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
    val resolved = try {
        pm.queryIntentActivities(main, 0)
    } catch (_: Exception) {
        emptyList()
    }
    val myPkg = context.packageName
    val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
    val games = linkedMapOf<String, GameEntry>()
    for (ri in resolved) {
        val info = ri.activityInfo ?: continue
        val pkg = info.packageName ?: continue
        if (pkg == myPkg || games.containsKey(pkg)) continue
        val appInfo = info.applicationInfo ?: continue
        @Suppress("DEPRECATION")
        val isGame = appInfo.category == ApplicationInfo.CATEGORY_GAME ||
            (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        if (!isGame) continue
        val label = try {
            ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
        } catch (_: Exception) {
            pkg
        }
        val icon = try {
            ri.loadIcon(pm)?.toBitmap(width = 192, height = 192)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
        games[pkg] = GameEntry(id = pkg, name = label, icon = icon, launchTarget = pkg)
    }
    games.values.sortedWith { a, b -> collator.compare(a.name, b.name) }
}

fun launchGame(context: Context, game: GameEntry) {
    try {
        val intent = context.packageManager.getLaunchIntentForPackage(game.launchTarget) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}
