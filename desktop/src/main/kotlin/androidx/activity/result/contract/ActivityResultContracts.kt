package androidx.activity.result.contract

/** Contract marker types (the desktop launcher in rememberLauncherForActivityResult interprets them). */
abstract class ActivityResultContract<I, O>

object ActivityResultContracts {
    class GetContent : ActivityResultContract<String, android.net.Uri?>()
}
