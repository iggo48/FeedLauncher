package android.graphics

import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap

class Bitmap(internal val image: BufferedImage) {
    val width: Int get() = image.width
    val height: Int get() = image.height
    fun getPixel(x: Int, y: Int): Int = image.getRGB(x, y)
    fun recycle() {}
}

object BitmapFactory {
    class Options {
        @JvmField var inJustDecodeBounds: Boolean = false
        @JvmField var inSampleSize: Int = 1
        @JvmField var outWidth: Int = 0
        @JvmField var outHeight: Int = 0
    }

    fun decodeFile(path: String, opts: Options? = null): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        if (opts != null && opts.inJustDecodeBounds) {
            ImageIO.createImageInputStream(file).use { iis ->
                val readers = ImageIO.getImageReaders(iis)
                if (readers.hasNext()) {
                    val r = readers.next()
                    r.input = iis
                    opts.outWidth = r.getWidth(0)
                    opts.outHeight = r.getHeight(0)
                    r.dispose()
                }
            }
            return null
        }
        // ImageIO does not know every JPEG / PNG / WebP flavour (CMYK, progressive variants, WebP): Skia is the fallback
        val img = (try { ImageIO.read(file) } catch (_: Exception) { null })
            ?: (try { org.jetbrains.skia.Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap().toAwtImage() } catch (_: Throwable) { null })
            ?: return null
        val s = (opts?.inSampleSize ?: 1).coerceAtLeast(1)
        if (s == 1) return Bitmap(img)
        val w = (img.width / s).coerceAtLeast(1)
        val h = (img.height / s).coerceAtLeast(1)
        val scaled = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = scaled.createGraphics()
        g.drawImage(img.getScaledInstance(w, h, java.awt.Image.SCALE_FAST), 0, 0, null)
        g.dispose()
        return Bitmap(scaled)
    }
}
