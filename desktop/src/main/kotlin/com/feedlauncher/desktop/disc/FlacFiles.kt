package com.feedlauncher.desktop.disc

import net.sourceforge.javaflacencoder.FLACEncoder
import net.sourceforge.javaflacencoder.FLACFileOutputStream
import net.sourceforge.javaflacencoder.StreamConfiguration
import org.jflac.FLACDecoder
import org.jflac.PCMProcessor
import org.jflac.metadata.StreamInfo
import org.jflac.util.ByteData
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Writes CD audio (16 bit, 44.1 kHz, stereo, interleaved little endian bytes) to a FLAC file, bit for bit. Tags (Vorbis comments)
 * and a front cover are added when the file is finished. The file only appears under its real name once it is complete.
 */
class FlacWriter(
    private val target: File,
    private val tags: List<Pair<String, String>>,
    private val picture: ByteArray?,
    private val pictureMime: String?
) {
    private val temp = File(target.parentFile, target.name + ".part")
    private val out = FLACFileOutputStream(temp)
    private val encoder = FLACEncoder()
    var samples = 0L; private set

    init {
        encoder.setStreamConfiguration(StreamConfiguration(2, 4096, 4096, 44100, 16))
        encoder.setOutputStream(out)
        encoder.openFLACStream()
    }

    fun write(pcm: ByteArray, length: Int = pcm.size) {
        val frames = length / 4
        val ints = IntArray(frames * 2)
        var p = 0
        for (i in 0 until frames * 2) {
            ints[i] = (pcm[p + 1].toInt() shl 8) or (pcm[p].toInt() and 0xFF)   // the high byte keeps the sign
            p += 2
        }
        encoder.addSamples(ints, frames)
        encoder.encodeSamples(encoder.fullBlockSamplesAvailableToEncode(), false)
        samples += frames
    }

    fun finish() {
        encoder.encodeSamples(encoder.samplesAvailableToEncode(), true)
        out.close()
        val tagged = File(target.parentFile, target.name + ".tmp")
        embedTags(temp, tagged)
        Files.move(tagged.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        temp.delete()
    }

    fun abort() {
        try { out.close() } catch (_: Exception) {}
        temp.delete()
        File(target.parentFile, target.name + ".tmp").delete()
    }

    /** Copies [src] to [dst], with a Vorbis comment block (and the picture) after the STREAMINFO block. */
    private fun embedTags(src: File, dst: File) {
        DataInputStream(BufferedInputStream(FileInputStream(src))).use { ins ->
            BufferedOutputStream(FileOutputStream(dst)).use { os ->
                val magic = ByteArray(4)
                ins.readFully(magic)
                require(String(magic, Charsets.US_ASCII) == "fLaC") { "not a FLAC stream" }
                os.write(magic)
                var last = false
                while (!last) {
                    val h = ins.readUnsignedByte()
                    last = (h and 0x80) != 0
                    val len = (ins.readUnsignedByte() shl 16) or (ins.readUnsignedByte() shl 8) or ins.readUnsignedByte()
                    val body = ByteArray(len)
                    ins.readFully(body)
                    if ((h and 0x7F) == 0) writeBlock(os, 0, body, last = false)   // STREAMINFO: the only block kept
                }
                val blocks = ArrayList<Pair<Int, ByteArray>>()
                blocks += 4 to vorbisComment()
                if (picture != null && pictureMime != null && picture.size < 12_000_000) blocks += 6 to pictureBlock(picture, pictureMime)
                blocks.forEachIndexed { i, (type, body) -> writeBlock(os, type, body, last = i == blocks.lastIndex) }
                ins.copyTo(os)
            }
        }
    }

    private fun writeBlock(os: java.io.OutputStream, type: Int, body: ByteArray, last: Boolean) {
        os.write((if (last) 0x80 else 0) or type)
        os.write(body.size ushr 16); os.write(body.size ushr 8); os.write(body.size)
        os.write(body)
    }

    private fun vorbisComment(): ByteArray {
        val bo = ByteArrayOutputStream()
        fun le(v: Int) { for (s in 0..24 step 8) bo.write(v ushr s) }
        val vendor = "FeedLauncher".toByteArray(Charsets.UTF_8)
        le(vendor.size); bo.write(vendor)
        le(tags.size)
        for ((k, v) in tags) {
            val b = "$k=$v".toByteArray(Charsets.UTF_8)
            le(b.size); bo.write(b)
        }
        return bo.toByteArray()
    }

    private fun pictureBlock(data: ByteArray, mime: String): ByteArray {
        val bo = ByteArrayOutputStream()
        DataOutputStream(bo).apply {
            writeInt(3)                                   // front cover
            val m = mime.toByteArray(Charsets.US_ASCII)
            writeInt(m.size); write(m)
            writeInt(0)                                   // no description
            writeInt(0); writeInt(0); writeInt(0); writeInt(0)   // width, height, depth, colours: unknown
            writeInt(data.size); write(data)
            flush()
        }
        return bo.toByteArray()
    }
}

/** Decodes a whole FLAC file into PCM (16 bit little endian, interleaved). Tracks are small enough to keep in memory. */
object FlacDecode {
    class Pcm(val data: ByteArray, val sampleRate: Int, val channels: Int, val bits: Int)

    fun decode(file: File): Pcm? = try {
        var rate = 44100; var channels = 2; var bits = 16; var total = 0L
        val sink = ByteArrayOutputStream()
        BufferedInputStream(FileInputStream(file)).use { ins ->
            val decoder = FLACDecoder(ins)
            decoder.addPCMProcessor(object : PCMProcessor {
                override fun processStreamInfo(info: StreamInfo) {
                    rate = info.sampleRate; channels = info.channels; bits = info.bitsPerSample; total = info.totalSamples
                }
                override fun processPCM(data: ByteData) { sink.write(data.data, 0, data.len) }
            })
            decoder.decode()
        }
        Pcm(sink.toByteArray(), rate, channels, bits)
    } catch (e: Throwable) {
        DiscLog.log("could not decode ${file.name}: $e")
        null
    }
}
