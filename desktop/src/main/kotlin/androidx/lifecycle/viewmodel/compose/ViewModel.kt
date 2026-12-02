package androidx.lifecycle.viewmodel.compose

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import com.feedlauncher.app.FeedLauncherApplication

@Composable
inline fun <reified VM : ViewModel> viewModel(): VM {
    val vm = remember {
        val ctor = VM::class.java.constructors.first()
        if (ctor.parameterCount == 1) ctor.newInstance(FeedLauncherApplication.appContext as Application) as VM
        else ctor.newInstance() as VM
    }
    return vm
}
