package android.provider

import android.net.Uri

/** Compile-time stubs only; the backup code paths that use these are gated on SDK_INT >= Q (never true on desktop). */
object MediaStore {
    object Downloads {
        val EXTERNAL_CONTENT_URI: Uri = Uri.parse("content://downloads")
        const val _ID = "_id"
        const val DISPLAY_NAME = "_display_name"
        const val MIME_TYPE = "mime_type"
        const val RELATIVE_PATH = "relative_path"
        const val DATE_MODIFIED = "date_modified"
    }
}
