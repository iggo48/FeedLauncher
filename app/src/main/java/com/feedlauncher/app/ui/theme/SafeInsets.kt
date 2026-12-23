package com.feedlauncher.app.ui.theme

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Top padding that keeps content out of the status bar *and* the camera cut-out / notch. The status bar is hidden in
 * this app, which makes plain statusBarsPadding() zero, so the tab bar used to run into the front camera.
 */
@Composable
fun Modifier.safeTopPadding(): Modifier {
    val hasCutout = WindowInsets.displayCutout.getTop(LocalDensity.current) > 0
    return windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top))
        // a little breathing room below the camera so the bar never touches it
        .padding(top = if (hasCutout) 6.dp else 0.dp)
}
