package androidx.activity.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.feedlauncher.desktop.platform.BackDispatcher

/** Desktop BackHandler: the innermost enabled handler runs when the user presses Escape / Alt+Left / mouse "back". */
@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    val current by rememberUpdatedState(onBack)
    val entry = remember { BackDispatcher.Entry() }
    entry.enabled = enabled
    entry.action = { current() }
    DisposableEffect(Unit) {
        BackDispatcher.register(entry)
        onDispose { BackDispatcher.unregister(entry) }
    }
}
