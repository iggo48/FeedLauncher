package com.feedlauncher.app.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import coil.ImageLoader
import coil.decode.DecodeResult
import coil.decode.Decoder
import coil.decode.ImageSource
import coil.fetch.SourceResult
import coil.request.Options
import java.io.IOException

/**
 * Coil Decoder for Windows .ico favicons (commonly served by FreshRSS f.php).
 * Supports PNG-embedded ICO frames as well as uncompressed 32-bit and 24-bit DIB frames.
 */
class IcoDecoder(
    private val source: ImageSource,
    private val options: Options
) : Decoder {

    private data class IcoEntry(
        val width: Int,
        val height: Int,
        val bitCount: Int,
        val size: Int,
        val offset: Int
    )

    override suspend fun decode(): DecodeResult {
        val bytes = source.source().readByteArray()
        val bitmap = decodeIcoBytes(bytes)
            ?: BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IOException("Failed to decode ICO image")

        return DecodeResult(
            drawable = BitmapDrawable(options.context.resources, bitmap),
            isSampled = false
        )
    }

    private fun decodeIcoBytes(bytes: ByteArray): Bitmap? {
        if (bytes.size < 6) return null
        if (bytes[0].toInt() != 0 || bytes[1].toInt() != 0 ||
            bytes[2].toInt() != 1 || bytes[3].toInt() != 0
        ) {
            return null
        }

        val count = u16(bytes, 4)
        if (count <= 0) return null

        val entries = mutableListOf<IcoEntry>()
        for (i in 0 until count) {
            val dirOff = 6 + i * 16
            if (dirOff + 16 > bytes.size) break
            val w = (bytes[dirOff].toInt() and 0xFF).let { if (it == 0) 256 else it }
            val h = (bytes[dirOff + 1].toInt() and 0xFF).let { if (it == 0) 256 else it }
            val bitCount = u16(bytes, dirOff + 6)
            val size = u32(bytes, dirOff + 8)
            val offset = u32(bytes, dirOff + 12)
            if (offset >= 0 && size > 0 && offset + size <= bytes.size) {
                entries.add(IcoEntry(w, h, bitCount, size, offset))
            }
        }

        // Prefer highest resolution and highest bit depth
        val sorted = entries.sortedWith(
            compareByDescending<IcoEntry> { it.width * it.height }
                .thenByDescending { it.bitCount }
        )

        for (entry in sorted) {
            val bmp = decodeEntry(bytes, entry)
            if (bmp != null) return bmp
        }
        return null
    }

    private fun decodeEntry(bytes: ByteArray, entry: IcoEntry): Bitmap? {
        val off = entry.offset
        val size = entry.size

        // PNG-encoded entry inside ICO
        if (size >= 8 &&
            (bytes[off].toInt() and 0xFF) == 0x89 &&
            bytes[off + 1].toInt() == 0x50 &&
            bytes[off + 2].toInt() == 0x4E &&
            bytes[off + 3].toInt() == 0x47
        ) {
            return BitmapFactory.decodeByteArray(bytes, off, size)
        }

        // DIB (BITMAPINFOHEADER) entry inside ICO
        if (size < 40) return null
        val headerSize = u32(bytes, off)
        if (headerSize < 40 || off + headerSize > bytes.size) return null

        val dibWidth = u32(bytes, off + 4)
        val dibTotalHeight = u32(bytes, off + 8)
        val bpp = u16(bytes, off + 14)
        val compression = u32(bytes, off + 16)

        val width = if (dibWidth > 0) dibWidth else entry.width
        val height = if (dibTotalHeight >= 2) dibTotalHeight / 2 else entry.height

        if (compression != 0 || width !in 1..512 || height !in 1..512) return null

        val pixelDataOffset = off + headerSize

        return when (bpp) {
            32 -> decode32BitDib(bytes, pixelDataOffset, width, height)
            24 -> decode24BitDib(bytes, pixelDataOffset, width, height)
            else -> null
        }
    }

    private fun decode32BitDib(bytes: ByteArray, dataOff: Int, width: Int, height: Int): Bitmap? {
        val xorSize = width * height * 4
        if (dataOff + xorSize > bytes.size) return null

        val pixels = IntArray(width * height)
        var anyNonZeroAlpha = false
        for (y in 0 until height) {
            val srcRow = height - 1 - y
            val rowOff = dataOff + srcRow * width * 4
            for (x in 0 until width) {
                val p = rowOff + x * 4
                val b = bytes[p].toInt() and 0xFF
                val g = bytes[p + 1].toInt() and 0xFF
                val r = bytes[p + 2].toInt() and 0xFF
                val a = bytes[p + 3].toInt() and 0xFF
                if (a != 0) anyNonZeroAlpha = true
                pixels[y * width + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        // Legacy 32-bit ICOs sometimes leave alpha=0 and rely on the 1-bit AND mask
        if (!anyNonZeroAlpha) {
            val maskOff = dataOff + xorSize
            applyAndMaskOrOpaque(bytes, maskOff, pixels, width, height)
        }

        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun decode24BitDib(bytes: ByteArray, dataOff: Int, width: Int, height: Int): Bitmap? {
        val rowStride = ((width * 3 + 3) / 4) * 4
        val xorSize = rowStride * height
        if (dataOff + xorSize > bytes.size) return null

        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val srcRow = height - 1 - y
            val rowOff = dataOff + srcRow * rowStride
            for (x in 0 until width) {
                val p = rowOff + x * 3
                val b = bytes[p].toInt() and 0xFF
                val g = bytes[p + 1].toInt() and 0xFF
                val r = bytes[p + 2].toInt() and 0xFF
                pixels[y * width + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        val maskOff = dataOff + xorSize
        applyAndMaskOrOpaque(bytes, maskOff, pixels, width, height)

        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun applyAndMaskOrOpaque(
        bytes: ByteArray,
        maskOff: Int,
        pixels: IntArray,
        width: Int,
        height: Int
    ) {
        val maskStride = ((width + 31) / 32) * 4
        val hasMask = maskOff + maskStride * height <= bytes.size
        for (y in 0 until height) {
            val srcRow = height - 1 - y
            for (x in 0 until width) {
                val idx = y * width + x
                val rgb = pixels[idx] and 0x00FFFFFF
                val isTransparent = if (hasMask) {
                    val maskByte = bytes[maskOff + srcRow * maskStride + (x / 8)].toInt() and 0xFF
                    ((maskByte ushr (7 - (x % 8))) and 1) == 1
                } else {
                    false
                }
                val alpha = if (isTransparent) 0 else 0xFF
                pixels[idx] = (alpha shl 24) or rgb
            }
        }
    }

    private fun u16(b: ByteArray, off: Int): Int {
        return (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)
    }

    private fun u32(b: ByteArray, off: Int): Int {
        return (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)
    }

    class Factory : Decoder.Factory {
        override fun create(
            result: SourceResult,
            options: Options,
            imageLoader: ImageLoader
        ): Decoder? {
            val peek = result.source.source().peek()
            if (!peek.request(4L)) return null
            val b0 = peek.readByte().toInt()
            val b1 = peek.readByte().toInt()
            val b2 = peek.readByte().toInt()
            val b3 = peek.readByte().toInt()
            val isIco = (b0 == 0 && b1 == 0 && b2 == 1 && b3 == 0)
            return if (isIco) IcoDecoder(result.source, options) else null
        }
    }
}
