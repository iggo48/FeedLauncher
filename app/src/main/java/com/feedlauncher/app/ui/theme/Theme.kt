package com.feedlauncher.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

private val LightColors = lightColorScheme(
    primary = BrandAccentLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7F2FF),
    onPrimaryContainer = BrandAccentLight,
    background = FbLightBg,
    onBackground = FbLightTextPrimary,
    surface = FbLightSurface,
    onSurface = FbLightTextPrimary,
    surfaceVariant = FbLightSurfaceVariant,
    onSurfaceVariant = FbLightTextSecondary,
    outline = FbLightDivider,
    outlineVariant = FbLightDivider
)

private val DarkColors = darkColorScheme(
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

private val AmoledColors = darkColorScheme(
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

// Expressive Material You tonal fallback for Android 8-11 (API 26-30)
private val MaterialYouFallbackLightColors = lightColorScheme(
    primary = Color(0xFF386A20),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB7F397),
    onPrimaryContainer = Color(0xFF072100),
    secondary = Color(0xFF55624C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9E7CB),
    onSecondaryContainer = Color(0xFF131F0D),
    tertiary = Color(0xFF386666),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBBEBEB),
    onTertiaryContainer = Color(0xFF002020),
    background = Color(0xFFF3F6EC),
    onBackground = Color(0xFF1A1C18),
    surface = Color(0xFFFDFDF6),
    onSurface = Color(0xFF1A1C18),
    surfaceVariant = Color(0xFFE0E4D6),
    onSurfaceVariant = Color(0xFF43483E),
    outline = Color(0xFF74796D),
    outlineVariant = Color(0xFFC3C8BB)
)

private val MaterialYouFallbackDarkColors = darkColorScheme(
    primary = Color(0xFF9CD67D),
    onPrimary = Color(0xFF113800),
    primaryContainer = Color(0xFF205107),
    onPrimaryContainer = Color(0xFFB7F397),
    secondary = Color(0xFFBDCBB0),
    onSecondary = Color(0xFF283420),
    secondaryContainer = Color(0xFF3E4A35),
    onSecondaryContainer = Color(0xFFD9E7CB),
    tertiary = Color(0xFFA0CFCF),
    onTertiary = Color(0xFF003737),
    tertiaryContainer = Color(0xFF1E4E4E),
    onTertiaryContainer = Color(0xFFBBEBEB),
    background = Color(0xFF11140F),
    onBackground = Color(0xFFE2E3DC),
    surface = Color(0xFF1B1F18),
    onSurface = Color(0xFFE2E3DC),
    surfaceVariant = Color(0xFF282D24),
    onSurfaceVariant = Color(0xFFC3C8BB),
    outline = Color(0xFF8D9286),
    outlineVariant = Color(0xFF43483E)
)

val LocalThemeMode = staticCompositionLocalOf { AppThemeMode.AMOLED }

@Composable
fun FeedLauncherTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    val scheme = when (themeMode) {
        AppThemeMode.AMOLED -> AmoledColors
        AppThemeMode.DARK -> DarkColors
        AppThemeMode.LIGHT -> LightColors
        AppThemeMode.MATERIAL_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (systemDark) {
                    val dyn = dynamicDarkColorScheme(context)
                    dyn.copy(
                        background = dyn.surfaceContainerLowest,
                        surface = dyn.surfaceContainer,
                        surfaceVariant = dyn.surfaceContainerHigh
                    )
                } else {
                    val dyn = dynamicLightColorScheme(context)
                    dyn.copy(
                        background = dyn.surfaceContainerLow,
                        surface = dyn.surfaceContainerLowest,
                        surfaceVariant = dyn.surfaceContainerHigh
                    )
                }
            } else {
                if (systemDark) MaterialYouFallbackDarkColors else MaterialYouFallbackLightColors
            }
        }
    }

    CompositionLocalProvider(LocalThemeMode provides themeMode) {
        MaterialTheme(
            colorScheme = scheme,
            content = content
        )
    }
}
