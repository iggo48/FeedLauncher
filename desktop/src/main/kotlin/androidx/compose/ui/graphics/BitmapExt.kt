package androidx.compose.ui.graphics

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

fun Bitmap.asImageBitmap(): ImageBitmap {
    val out = ByteArrayOutputStream()
    ImageIO.write(this.image, "png", out)
    return org.jetbrains.skia.Image.makeFromEncoded(out.toByteArray()).toComposeImageBitmap()
}
