package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.feedlauncher.app.R
import com.feedlauncher.app.data.RomConsole

// Steam logo (Simple Icons, CC0), 24x24 viewBox
private const val STEAM_PATH =
    "M11.979 0C5.678 0 .511 4.86.022 11.037l6.432 2.658c.545-.371 1.203-.59 1.912-.59.063 0 .125.004.188.006l2.861-4.142V8.91c0-2.495 2.028-4.524 4.524-4.524 2.494 0 4.524 2.031 4.524 4.527s-2.03 4.525-4.524 4.525h-.105l-4.076 2.911c0 .052.004.105.004.159 0 1.875-1.515 3.396-3.39 3.396-1.635 0-3.016-1.173-3.331-2.727L.436 15.27C1.862 20.307 6.486 24 11.979 24c6.627 0 11.999-5.373 11.999-12S18.605 0 11.979 0zM7.54 18.21l-1.473-.61c.262.543.714.999 1.314 1.25 1.297.539 2.793-.076 3.332-1.375.263-.63.264-1.319.005-1.949s-.75-1.121-1.377-1.383c-.624-.26-1.29-.249-1.878-.03l1.523.63c.956.4 1.409 1.5 1.009 2.455-.397.957-1.497 1.41-2.454 1.012H7.54zm11.415-9.303c0-1.662-1.353-3.015-3.015-3.015-1.665 0-3.015 1.353-3.015 3.015 0 1.665 1.35 3.015 3.015 3.015 1.663 0 3.015-1.35 3.015-3.015zm-5.273-.005c0-1.252 1.013-2.266 2.265-2.266 1.249 0 2.266 1.014 2.266 2.266 0 1.251-1.017 2.265-2.266 2.265-1.253 0-2.265-1.014-2.265-2.265z"

private val SteamIcon: ImageVector by lazy {
    ImageVector.Builder("Steam", 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = PathParser().parsePathString(STEAM_PATH).toNodes(),
        fill = SolidColor(Color.Black)
    ).build()
}

/** The Steam logo, tinted with the current content colour. */
@Composable
internal fun SteamLogo(modifier: Modifier = Modifier.size(18.dp)) {
    Icon(imageVector = SteamIcon, contentDescription = null, modifier = modifier)
}

/**
 * A console's system icon (libretro RetroArch assets, CC BY 4.0). The icons are white, so they sit on a dark round badge;
 * nothing is shown while loading or when the icon is unavailable.
 */
@Composable
internal fun ConsoleLogo(console: RomConsole, modifier: Modifier = Modifier.size(22.dp)) {
    val url = remember(console.id) {
        "https://raw.githubusercontent.com/libretro/retroarch-assets/master/xmb/monochrome/png/" +
            java.net.URLEncoder.encode(console.thumbSystem, "UTF-8").replace("+", "%20") + ".png"
    }
    Box(
        modifier = modifier.clip(CircleShape).background(Color(0xFF2B2B30)),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.padding(5.dp).fillMaxSize()
        )
    }
}

/**
 * A platform tab: just the platform's original logo when one is bundled; otherwise an icon and the name as text.
 */
@Composable
internal fun PlatformChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    logo: Any?,
    fallbackIcon: (@Composable () -> Unit)?,
    padKey: String = label
) {
    val pad = Modifier.gamepadItem(key = "chip_" + padKey, a = GamepadAction(R.string.pad_open, onClick))
    // Moving the gamepad selection onto a chip switches to its console right away (no A needed).
    val padOn = com.feedlauncher.app.ui.gamepad.GamepadSelection.itemsMode &&
        com.feedlauncher.app.ui.gamepad.GamepadSelection.enabled &&
        com.feedlauncher.app.ui.gamepad.GamepadSelection.selected?.id == "chip_" + padKey
    androidx.compose.runtime.LaunchedEffect(padOn) { if (padOn && !selected) onClick() }
    // Drawn by hand instead of a Material chip: no animated state layer, so nothing is repainted partially on hover (Windows).
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    val bg = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
    Row(
        modifier = pad
            .height(56.dp)
            .widthIn(min = if (logo != null) 0.dp else 140.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                role = androidx.compose.ui.semantics.Role.Button,
                onClick = onClick
            )
            .padding(horizontal = if (logo != null) 14.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        if (logo != null) {
            AsyncImage(
                model = logo,
                contentDescription = label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.height(36.dp).widthIn(min = 40.dp, max = 150.dp)
            )
        } else {
            fallbackIcon?.invoke()
            androidx.compose.material3.Text(
                label,
                fontSize = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp),
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * A bundled logo that suits the current theme: logos drawn in black have a `<name>_dark.png` twin with white lettering,
 * used when the theme is dark. Falls back to the normal file.
 */
@Composable
internal fun rememberThemedLogo(name: String): Any? {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val darkLogo = rememberBundledLogo(name.removeSuffix(".png") + "_dark.png")
    val normal = rememberBundledLogo(name)
    return if (dark && darkLogo != null) darkLogo else normal
}
