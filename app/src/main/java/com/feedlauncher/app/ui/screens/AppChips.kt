package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.feedlauncher.app.ui.theme.RoundedCornerShape

/**
 * [base] with a hover / pressed tint on top, drawn by hand as a plain fill of the whole shape. The Material state layer
 * and ripple repaint only part of a chip on Windows (a half-lit pill), so the app's pills and chips use this instead.
 */
@Composable
internal fun interactiveFill(base: Color, source: InteractionSource, tint: Color = MaterialTheme.colorScheme.onSurface): Color {
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val a = if (pressed) 0.16f else if (hovered) 0.09f else 0f
    return if (a == 0f) base else tint.copy(alpha = a).compositeOver(base)
}

/** Colours of an [AppFilterChip] (only what the app overrides; the rest follows the theme). */
class AppChipColors internal constructor(
    internal val selectedContainer: Color,
    internal val selectedLabel: Color,
    internal val selectedLeadingIcon: Color
)

/** Same entry point as Material's FilterChipDefaults, so call sites read the same. */
object FilterChipDefaults {
    @Composable
    fun filterChipColors(
        selectedContainerColor: Color = Color.Unspecified,
        selectedLabelColor: Color = Color.Unspecified,
        selectedLeadingIconColor: Color = Color.Unspecified
    ): AppChipColors {
        val container = selectedContainerColor.takeIf { it != Color.Unspecified } ?: MaterialTheme.colorScheme.secondaryContainer
        val label = selectedLabelColor.takeIf { it != Color.Unspecified } ?: MaterialTheme.colorScheme.onSecondaryContainer
        val icon = selectedLeadingIconColor.takeIf { it != Color.Unspecified } ?: label
        return AppChipColors(container, label, icon)
    }
}

/**
 * A selectable chip drawn by hand (a filled rounded rectangle plus a thin outline): a hover tint, no ripple. A drop-in for
 * Material's FilterChip - it takes the same arguments the app uses.
 */
@Composable
fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    colors: AppChipColors = FilterChipDefaults.filterChipColors()
) {
    val source = remember { MutableInteractionSource() }
    val shape: Shape = RoundedCornerShape(8.dp)
    val base = if (selected) colors.selectedContainer else Color.Transparent
    val fill = interactiveFill(base, source)
    val labelColor = if (selected) colors.selectedLabel else MaterialTheme.colorScheme.onSurfaceVariant
    val iconColor = if (selected) colors.selectedLeadingIcon else MaterialTheme.colorScheme.primary
    val outline = if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = modifier
            .height(32.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(fill)
            .border(BorderStroke(1.dp, outline), shape)
            .hoverable(source, enabled)
            .pointerHoverIcon(PointerIcon.Hand)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        if (leadingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides iconColor) {
                androidx.compose.foundation.layout.Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) { leadingIcon() }
            }
        }
        CompositionLocalProvider(
            LocalContentColor provides labelColor,
            LocalTextStyle provides MaterialTheme.typography.labelLarge
        ) { label() }
    }
}

/**
 * A round-ended floating button with a light outline (like the tab bar) and a hover tint, for the corner buttons
 * (Settings, power) that sit on top of wallpapers and would otherwise melt into the background.
 */
@Composable
fun FloatingPillButton(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val shape = androidx.compose.foundation.shape.CircleShape
    val fill = interactiveFill(MaterialTheme.colorScheme.surface, source)
    androidx.compose.material3.Surface(
        shape = shape,
        color = fill,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        androidx.compose.foundation.layout.Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .hoverable(source)
                .pointerHoverIcon(PointerIcon.Hand)
                .selectable(selected = false, role = Role.Button, interactionSource = source, indication = null, onClick = onClick)
        ) { content() }
    }
}
