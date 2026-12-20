package com.feedlauncher.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// The disc player tab is a desktop feature (it needs an optical drive); on Android the tab does not exist.
// (The desktop build provides its own implementation of these declarations.)

internal const val DiscTabSupported = false

@Composable
internal fun DiscTabScreen(containerColor: Color) {}
