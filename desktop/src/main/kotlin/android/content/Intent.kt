package android.content

/** Stubs for the receiver/intents mentioned by shared code that only matters on Android. */
abstract class BroadcastReceiver {
    abstract fun onReceive(context: Context?, intent: Intent?)
}

class Intent(val action: String? = null) {
    companion object {
        const val ACTION_PACKAGE_ADDED = "android.intent.action.PACKAGE_ADDED"
        const val ACTION_PACKAGE_REMOVED = "android.intent.action.PACKAGE_REMOVED"
        const val ACTION_PACKAGE_REPLACED = "android.intent.action.PACKAGE_REPLACED"
    }
}

class IntentFilter {
    fun addAction(action: String) {}
    fun addDataScheme(scheme: String) {}
}
