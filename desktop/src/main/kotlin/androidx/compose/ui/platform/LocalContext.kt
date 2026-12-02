package androidx.compose.ui.platform

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import com.feedlauncher.app.FeedLauncherApplication

val LocalContext = staticCompositionLocalOf<Context> { FeedLauncherApplication.appContext ?: Context() }
