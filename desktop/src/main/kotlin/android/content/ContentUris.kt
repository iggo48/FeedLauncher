package android.content

import android.net.Uri

object ContentUris {
    fun withAppendedId(base: Uri, id: Long): Uri = Uri.parse("$base/$id")
}
