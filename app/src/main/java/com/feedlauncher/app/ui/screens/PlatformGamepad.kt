package com.feedlauncher.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// Gamepad item selection is a desktop feature (the D-pad moves a selection cursor over the main items: articles,
// episodes, boards, recipes, games). On Android these are no-ops; the desktop build provides the real versions.

internal const val GamepadSupported = false

/** Makes this element selectable with the gamepad D-pad: A runs [a], X runs [x], Y runs [y]. */
internal fun Modifier.gamepadItem(
    key: Any? = null,
    a: GamepadAction? = null,
    x: GamepadAction? = null,
    y: GamepadAction? = null
): Modifier = this

/** Card listing the gamepad controls (Settings). */
@Composable
internal fun GamepadLegendCard() {}
