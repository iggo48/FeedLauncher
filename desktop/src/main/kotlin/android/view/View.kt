package android.view

/** Type stubs so shared Compose code that mentions WebView fullscreen plumbing compiles on desktop. */
open class View {
    var parent: ViewParent? = null
}

interface ViewParent

open class ViewGroup : View(), ViewParent {
    open class LayoutParams(val width: Int, val height: Int) {
        companion object {
            const val MATCH_PARENT = -1
            const val WRAP_CONTENT = -2
        }
    }

    fun removeView(v: View) {}
    fun addView(v: View, params: LayoutParams) {}
}
