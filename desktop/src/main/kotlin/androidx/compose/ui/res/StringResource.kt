package androidx.compose.ui.res

import androidx.compose.runtime.Composable
import com.feedlauncher.desktop.platform.StringTable

@Composable
fun stringResource(id: Int): String = StringTable.get(id)

@Composable
fun stringResource(id: Int, vararg formatArgs: Any): String = StringTable.get(id, *formatArgs)
