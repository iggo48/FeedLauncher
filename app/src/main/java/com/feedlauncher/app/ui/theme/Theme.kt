package com.feedlauncher.app.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.feedlauncher.app.data.AppThemeMode

val BrandAccentLight = Color(0xFF1877F2)
val BrandAccentDark = Color(0xFF3897F0)
val BrandAccentAmoled = Color(0xFF3B9EFF)

// Light mode palette
val FbLightBg = Color(0xFFF2F4F7)
val FbLightSurface = Color(0xFFFFFFFF)
val FbLightSurfaceVariant = Color(0xFFE6E9EF)
val FbLightTextPrimary = Color(0xFF0A0D12)
val FbLightTextSecondary = Color(0xFF5F6672)
val FbLightDivider = Color(0xFFD5D9E0)

// Standard Dark mode palette
val FbDarkBg = Color(0xFF141619)
val FbDarkSurface = Color(0xFF1E2024)
val FbDarkSurfaceVariant = Color(0xFF2C2F35)
val FbDarkTextPrimary = Color(0xFFE6E8EC)
val FbDarkTextSecondary = Color(0xFFA0A6B1)
val FbDarkDivider = Color(0xFF32363E)

// True AMOLED Pure Black (#000000) palette
val AmoledPureBlack = Color(0xFF000000)
val AmoledElevatedSurface = Color(0xFF111214)
val AmoledTextPrimary = Color(0xFFF1F3F5)
val AmoledTextSecondary = Color(0xFF8B9098)
val AmoledHairlineBorder = Color(0xFF222428)

// "Clean white" palette: pure white pages, soft grey cards, monochrome accent, hairline dividers
internal val CleanColors = lightColorScheme(
    // Monochrome: near-black accent instead of blue
    primary = Color(0xFF16181D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9EBEF),
    onPrimaryContainer = Color(0xFF16181D),
    secondary = Color(0xFF4A4F5A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9EBEF),
    onSecondaryContainer = Color(0xFF16181D),
    tertiary = Color(0xFF4A4F5A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE9EBEF),
    onTertiaryContainer = Color(0xFF16181D),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF0E1116),
    surface = Color(0xFFF5F6F8),
    onSurface = Color(0xFF0E1116),
    surfaceContainer = Color(0xFFF5F6F8),
    surfaceContainerLow = Color(0xFFF9FAFB),
    surfaceContainerHigh = Color(0xFFECEEF2),
    surfaceContainerHighest = Color(0xFFE6E9EE),
    surfaceVariant = Color(0xFFECEEF2),
    onSurfaceVariant = Color(0xFF5B6270),
    outline = Color(0xFFD9DDE4),
    outlineVariant = Color(0xFFE8EBF0)
)

/** Generous corners for the Clean theme (applies to Material components). */
private val CleanShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(36.dp)
)

/** Multiplier applied to every corner radius drawn by the app's own screens (1 = default look). */
@Volatile
var ThemeCornerScale: Float = 1f

/**
 * Drop-in replacement for Compose's RoundedCornerShape(dp) used by all screens: the radius follows the active theme,
 * so the Clean theme is rounder everywhere without touching each call site.
 */
fun RoundedCornerShape(size: Dp): CornerBasedShape =
    androidx.compose.foundation.shape.RoundedCornerShape(size * ThemeCornerScale)

internal val DarkColors = darkColorScheme(
    primary = BrandAccentDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1F344D),
    onPrimaryContainer = BrandAccentDark,
    background = FbDarkBg,
    onBackground = FbDarkTextPrimary,
    surface = FbDarkSurface,
    onSurface = FbDarkTextPrimary,
    surfaceVariant = FbDarkSurfaceVariant,
    onSurfaceVariant = FbDarkTextSecondary,
    outline = FbDarkDivider,
    outlineVariant = FbDarkDivider
)

internal val AmoledColors = darkColorScheme(
    primary = BrandAccentAmoled,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF0B2239),
    onPrimaryContainer = BrandAccentAmoled,
    background = AmoledPureBlack,
    onBackground = AmoledTextPrimary,
    surface = AmoledPureBlack,
    onSurface = AmoledTextPrimary,
    surfaceContainer = AmoledPureBlack,
    surfaceContainerLow = AmoledPureBlack,
    surfaceContainerHigh = AmoledElevatedSurface,
    surfaceContainerHighest = AmoledElevatedSurface,
    surfaceVariant = AmoledElevatedSurface,
    onSurfaceVariant = AmoledTextSecondary,
    outline = AmoledHairlineBorder,
    outlineVariant = AmoledHairlineBorder
)

/** Accent colours offered in Settings (the first one is the default monochrome look). */
data class ThemeAccent(val id: String, val color: Color)

/** The accent that follows the wallpaper (its colour comes from [WallpaperAccent]). */
const val WALLPAPER_ACCENT = "wallpaper"

val ThemeAccents = listOf(
    ThemeAccent("graphite", Color(0xFF16181D)),
    ThemeAccent("blue", Color(0xFF1877F2)),
    ThemeAccent("sky", Color(0xFF0284C7)),
    ThemeAccent("cyan", Color(0xFF0891B2)),
    ThemeAccent("teal", Color(0xFF0D9488)),
    ThemeAccent("green", Color(0xFF16A34A)),
    ThemeAccent("lime", Color(0xFF65A30D)),
    ThemeAccent("amber", Color(0xFFD97706)),
    ThemeAccent("orange", Color(0xFFEA580C)),
    ThemeAccent("red", Color(0xFFDC2626)),
    ThemeAccent("pink", Color(0xFFDB2777)),
    ThemeAccent("violet", Color(0xFF7C3AED)),
    ThemeAccent(WALLPAPER_ACCENT, Color(0xFF16181D))
)

/** The colour an accent is shown with on the given mode (on dark backgrounds the colours are lifted; graphite turns near-white). */
fun accentColorFor(id: String, mode: AppThemeMode): Color {
    val custom = parseCustomAccent(id) ?: if (id == WALLPAPER_ACCENT) (WallpaperAccent.color ?: Color(0xFF16181D)) else null
    val base = custom?.let { ThemeAccent(id, it) } ?: (ThemeAccents.firstOrNull { it.id == id } ?: ThemeAccents.first())
    if (mode == AppThemeMode.CLEAN) return base.color
    return if (base.id == "graphite") Color(0xFFE6E8EC) else androidx.compose.ui.graphics.lerp(base.color, Color.White, 0.22f)
}

/** A custom accent is stored as "#RRGGBB"; null for anything else. */
fun parseCustomAccent(id: String): Color? {
    if (id.length != 7 || id[0] != '#') return null
    val rgb = id.substring(1).toLongOrNull(16) ?: return null
    return Color(0xFF000000L or rgb)
}

fun customAccentId(color: Color): String {
    fun ch(v: Float) = (v * 255f + 0.5f).toInt().coerceIn(0, 255)
    return "#%02X%02X%02X".format(ch(color.red), ch(color.green), ch(color.blue))
}

/** The clean white / dark / black colour scheme of [mode] with [accentId] as its accent. */
fun themeColorScheme(mode: AppThemeMode, accentId: String): ColorScheme {
    val accent = accentColorFor(accentId, mode)
    val dark = mode != AppThemeMode.CLEAN
    val onAccent = if (accent.luminance() > 0.55f) Color(0xFF101114) else Color.White
    val container = if (dark) androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.72f)
        else androidx.compose.ui.graphics.lerp(accent, Color.White, 0.88f)
    val onContainer = if (dark) androidx.compose.ui.graphics.lerp(accent, Color.White, 0.35f) else accent
    val base = when (mode) {
        AppThemeMode.CLEAN -> CleanColors
        AppThemeMode.DARK -> DarkColors
        AppThemeMode.AMOLED -> AmoledColors
    }
    return base.copy(
        primary = accent, onPrimary = onAccent, primaryContainer = container, onPrimaryContainer = onContainer,
        secondary = accent, onSecondary = onAccent, secondaryContainer = container, onSecondaryContainer = onContainer,
        tertiary = accent, onTertiary = onAccent, tertiaryContainer = container, onTertiaryContainer = onContainer
    )
}

/**
 * Hover / press feedback for every clickable: a plain translucent overlay (no ripple). The Material ripple drew a
 * glitchy lighter band over buttons on desktop.
 */
object SoftIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = SoftIndicationNode(interactionSource)
    override fun equals(other: Any?): Boolean = other === SoftIndication
    override fun hashCode(): Int = -1
}

private class SoftIndicationNode(private val interactionSource: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private var hovered = false
    private var pressed = false
    private var focused = false

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is HoverInteraction.Enter -> hovered = true
                    is HoverInteraction.Exit -> hovered = false
                    is PressInteraction.Press -> pressed = true
                    is PressInteraction.Release, is PressInteraction.Cancel -> pressed = false
                    is FocusInteraction.Focus -> focused = true
                    is FocusInteraction.Unfocus -> focused = false
                }
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        when {
            pressed -> drawRect(Color(0x33808080))
            hovered -> drawRect(Color(0x1F808080))
            focused -> drawRect(Color(0x1A808080))
        }
        if (focused) {
            // visible focus ring for keyboard / gamepad navigation
            drawRect(Color(0xCC808080), style = Stroke(width = 3.dp.toPx()))
        }
    }
}

val LocalThemeMode = staticCompositionLocalOf { AppThemeMode.CLEAN }

/** Width / height of the app window in dp (updates on rotation and window resize). */
val LocalWindowWidth = staticCompositionLocalOf { 400.dp }
val LocalWindowHeight = staticCompositionLocalOf { 800.dp }

/** Wide layouts (desktop windows, tablets and phones in landscape) use multi-column content. */
val Dp.isWideWindow: Boolean get() = this >= 720.dp

/** Number of equal columns of at least [minColumn] that fit in the window width (at least 1). */
@Composable
fun windowColumns(minColumn: Dp, max: Int = 6): Int =
    (LocalWindowWidth.current / minColumn).toInt().coerceIn(1, max)

@Composable
fun FeedLauncherTheme(
    themeMode: AppThemeMode,
    accentId: String = "graphite",
    content: @Composable () -> Unit
) {
    // "from the wallpaper": the colour is worked out from the current wallpaper and again whenever it changes
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(WallpaperAccent.version) {
        WallpaperAccent.refresh(context)      // always, so the palette can show the colour of the current wallpaper
    }
    val wallpaperColor = WallpaperAccent.color
    val scheme = remember(themeMode, accentId, wallpaperColor) { themeColorScheme(themeMode, accentId) }

    // Set before the content composes so every RoundedCornerShape(...) below sees the right scale.
    ThemeCornerScale = 1.7f

    CompositionLocalProvider(LocalThemeMode provides themeMode) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = CleanShapes
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                CompositionLocalProvider(
                    LocalWindowWidth provides maxWidth,
                    LocalWindowHeight provides maxHeight,
                    LocalIndication provides SoftIndication,
                    content = content
                )
            }
        }
    }
}
