package com.feedlauncher.app

import android.app.Application
import android.content.Context
import androidx.annotation.StringRes
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import com.feedlauncher.app.util.IcoDecoder
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class FeedLauncherApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
    }

    override fun newImageLoader(): ImageLoader {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                    )
                    .build()
                chain.proceed(req)
            }
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            .components {
                add(SvgDecoder.Factory())
                add(IcoDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }

    companion object {
        @Volatile
        private var appContext: Context? = null

        fun str(@StringRes resId: Int, vararg args: Any): String {
            val ctx = appContext ?: return ""
            return if (args.isEmpty()) ctx.getString(resId) else ctx.getString(resId, *args)
        }
    }
}
