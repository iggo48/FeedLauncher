package com.feedlauncher.app.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.feedlauncher.app.data.PreferencesStore
import com.feedlauncher.app.ui.screens.resolveWallpaperAccent

/** The accent colour of the current wallpaper, used by the "wallpaper" accent of the theme. */
object WallpaperAccent {
    var color by mutableStateOf<Color?>(null)
        private set

    /** Bumped whenever the wallpaper changes, so the colour is worked out again. */
    var version by mutableIntStateOf(0)

    suspend fun refresh(context: Context) {
        val prefs = PreferencesStore(context)
        color = resolveWallpaperAccent(prefs.getClockWallpaperId(), prefs.getClockCustomWallpaperPath())
    }
}
