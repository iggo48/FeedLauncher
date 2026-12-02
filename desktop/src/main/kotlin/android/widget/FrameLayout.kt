package android.widget

import android.content.Context
import android.view.ViewGroup

open class FrameLayout(context: Context) : ViewGroup() {
    class LayoutParams(width: Int, height: Int) : ViewGroup.LayoutParams(width, height)
}
