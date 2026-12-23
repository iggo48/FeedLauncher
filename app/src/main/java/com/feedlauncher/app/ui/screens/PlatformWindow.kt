package com.feedlauncher.app.ui.screens

import androidx.compose.runtime.Composable

// Fullscreen is a desktop-window feature; on Android the app is already fullscreen, so these are no-ops.

internal const val FullscreenSupported = false

@Composable
internal fun isFullscreenWindow(): Boolean = false

internal fun setFullscreenWindow(fullscreen: Boolean) {}

internal fun startInFullscreen(): Boolean = false

internal fun setStartInFullscreen(on: Boolean) {}
