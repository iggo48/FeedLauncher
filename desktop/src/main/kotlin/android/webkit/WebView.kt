package android.webkit

import android.view.View

open class WebView : View() {
    fun evaluateJavascript(script: String, callback: Any?) {}
}

open class WebChromeClient {
    interface CustomViewCallback {
        fun onCustomViewHidden()
    }
}
