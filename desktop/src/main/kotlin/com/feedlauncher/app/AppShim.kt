package com.feedlauncher.app

import android.app.Application
import android.content.Context

/** Desktop stand-in for the Android Application: holds the shared Context used by `str()`. */
class FeedLauncherApplication : Application() {
    companion object {
        @Volatile
        var appContext: Context? = null

        fun str(resId: Int, vararg args: Any): String {
            val ctx = appContext ?: return ""
            return if (args.isEmpty()) ctx.getString(resId) else ctx.getString(resId, *args)
        }
    }
}
