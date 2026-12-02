package androidx.compose.material3

import android.content.Context

// Material You dynamic colors do not exist on desktop; Theme.kt only calls these when SDK_INT >= 31 (never here).
fun dynamicDarkColorScheme(context: Context): ColorScheme = darkColorScheme()
fun dynamicLightColorScheme(context: Context): ColorScheme = lightColorScheme()
