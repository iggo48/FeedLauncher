package com.feedlauncher.app.ui.screens

import androidx.annotation.StringRes

/**
 * One gamepad button action offered by a selectable item (see Modifier.gamepadItem): [label] is shown in the
 * on-screen controls legend, [run] is called when the button is pressed while the item is selected.
 */
class GamepadAction(@StringRes val label: Int, val run: () -> Unit)
