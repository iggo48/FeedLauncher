package android.os

import java.io.File

object Environment {
    const val DIRECTORY_DOWNLOADS = "Downloads"

    fun getExternalStoragePublicDirectory(type: String): File? = File(System.getProperty("user.home"), type)
}
