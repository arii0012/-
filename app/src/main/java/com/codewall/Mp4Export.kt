package com.codewall
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File

/**
 * Нативный экспорт MP4 (H.264) через MediaCodec + MediaMuxer.
 * Кадры: Renderer → Bitmap ARGB → NV12 → энкодер.
 */
object Mp4Export {

    data class Result(val file: File, val frames: Int, val fps: Int, val width: Int, val height: Int)

    fun export(
        ctx: Context,
        p: Prefs,
        count: Int = 24,
        fps: Int = 12,
        scale: Float = 0.45f,
        onProgress: (Int) -> Unit = {}
    ): Result {
        val n = count.coerceIn(8, 48)
        val f = fps.coerceIn(8, 24)
        val sc = scale.coerceIn(0.3f, 0.7f)
        val dm = ctx.resources.displayMetrics
        var w = ((dm.widthPixels * sc).toInt() / 16) * 16
        var h = ((dm.heightPixels * sc).toInt() / 16) * 16
        w = w.coerceIn(176, 720)
        h = h.coerceIn(320, 1280)

        val dir = File(ctx.cacheDir, "export")
        dir.mkdirs()
        val out = File(dir, "poipaper_${System.currentTimeMillis()}.mp4")
        if (out.exists()) out.delete()

        val mime = MediaFormat.MIMETYPE_VIDEO_AVC
        val bitrate = (w * h * f * 0.25f).toInt().coerceIn(400_000, 3_500_000)
        val colorFormats = intArrayOf(
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar,
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar,
            0x7F000789 // COLOR_FormatYUV420Flexible
        )
        var codec: MediaCodec? = null
        var lastErr: Exception? = null
        for (cf in colorFormats) {
            try {
                val format = MediaFormat.createVideoFormat(mime, w, h).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, cf)
                    setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                    setInteger(MediaFormat.KEY_FRAME_RATE, f)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                }
                val c = MediaCodec.createEncoderByType(mime)
                c.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                c.start()
                codec = c
                break
            } catch (e: Exception) {
                lastErr = e
                try { codec?.release() } catch (_: Exception) {}
                codec = null
            }
        }
        val enc = codec ?: throw ModelException("Нет H.264 кодека: " + (lastErr?.message ?: "?"))

        val muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var track = -1
        var muxerStarted = false

        val rr = Renderer(ctx, p)
        rr.reload()
        rr.setLocked(false, false)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val nv12 = ByteArray(w * h * 3 / 2)
        val info = MediaCodec.BufferInfo()
        val frameUs = 1_000_000L / f

        try {
            for (i in 0 until n) {
                val t = i / f.toFloat()
                canvas.drawColor(android.graphics.Color.BLACK)
                rr.render(canvas, w.toFloat(), h.toFloat(), t)
                argbToNv12(bmp, nv12, w, h)

                var inIndex = enc.dequeueInputBuffer(20_000)
                var spins = 0
                while (inIndex < 0 && spins < 25) {
                    val dr = drain(enc, muxer, info, track, muxerStarted)
                    track = dr.first; muxerStarted = dr.second
                    inIndex = enc.dequeueInputBuffer(20_000)
                    spins++
                }
                if (inIndex >= 0) {
                    val inBuf = enc.getInputBuffer(inIndex)!!
                    inBuf.clear()
                    inBuf.put(nv12)
                    enc.queueInputBuffer(inIndex, 0, nv12.size, i * frameUs, 0)
                }
                val dr = drain(enc, muxer, info, track, muxerStarted)
                track = dr.first; muxerStarted = dr.second
                onProgress(((i + 1) * 100) / n)
            }

            val eos = enc.dequeueInputBuffer(50_000)
            if (eos >= 0) {
                enc.queueInputBuffer(eos, 0, 0, n * frameUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            var done = false
            var guard = 0
            while (!done && guard < 100) {
                val dr = drain(enc, muxer, info, track, muxerStarted)
                track = dr.first; muxerStarted = dr.second
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) done = true
                guard++
            }
        } finally {
            try { enc.stop() } catch (_: Exception) {}
            try { enc.release() } catch (_: Exception) {}
            try {
                if (muxerStarted) muxer.stop()
                muxer.release()
            } catch (_: Exception) {}
            try { bmp.recycle() } catch (_: Exception) {}
        }

        if (!out.exists() || out.length() < 1000L) {
            throw ModelException("MP4 не собрался на этом устройстве. Используй ZIP-кадры.")
        }
        return Result(out, n, f, w, h)
    }

    private fun drain(
        codec: MediaCodec,
        muxer: MediaMuxer,
        info: MediaCodec.BufferInfo,
        trackIn: Int,
        startedIn: Boolean
    ): Pair<Int, Boolean> {
        var track = trackIn
        var started = startedIn
        while (true) {
            val outIndex = codec.dequeueOutputBuffer(info, 3_000)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (started) break
                    track = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    started = true
                }
                outIndex >= 0 -> {
                    val buf = codec.getOutputBuffer(outIndex)
                    if (buf != null && info.size > 0 && started) {
                        buf.position(info.offset)
                        buf.limit(info.offset + info.size)
                        muxer.writeSampleData(track, buf, info)
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
        }
        return track to started
    }

    /** ARGB_8888 → NV12 (Y plane + interleaved UV). */
    private fun argbToNv12(bmp: Bitmap, out: ByteArray, w: Int, h: Int) {
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val frameSize = w * h
        var yi = 0
        for (i in 0 until frameSize) {
            val c = px[i]
            val r = (c shr 16) and 255
            val g = (c shr 8) and 255
            val b = c and 255
            val Y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
            out[yi++] = Y.coerceIn(0, 255).toByte()
        }
        var uvi = frameSize
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val c = px[y * w + x]
                val r = (c shr 16) and 255
                val g = (c shr 8) and 255
                val b = c and 255
                val U = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                val V = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                out[uvi++] = U.coerceIn(0, 255).toByte()
                out[uvi++] = V.coerceIn(0, 255).toByte()
                x += 2
            }
            y += 2
        }
    }
}
