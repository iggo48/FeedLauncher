package androidx.core.graphics.drawable

import android.graphics.Bitmap

// Only referenced from Android's installed-app loading, which is excluded on desktop; kept so imports resolve.
fun Any.toBitmap(width: Int, height: Int): Bitmap? = null
