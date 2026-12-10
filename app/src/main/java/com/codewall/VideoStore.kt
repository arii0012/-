package com.codewall
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * Видео для обоев: копируем файл в filesDir, кадры достаём через MediaMetadataRetriever.
 * Это «лёгкие» живые обои без Surface/OpenGL — достаточно для коротких клипов.
 */
object VideoStore {
    private fun dir(ctx: Context): File {
        val d = File(ctx.filesDir, "videos"); d.mkdirs(); return d
    }

    fun save(ctx: Context, uri: Uri): String {
        val fn = "v" + System.currentTimeMillis() + ".mp4"
        val out = File(dir(ctx), fn)
        ctx.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(out).use { output -> input.copyTo(output) }
        } ?: throw ModelException("Не удалось открыть видео")
        if (out.length() < 1000L) {
            out.delete()
            throw ModelException("Файл слишком маленький или пустой")
        }
        // ограничим ~40 МБ
        if (out.length() > 40L * 1024 * 1024) {
            out.delete()
            throw ModelException("Видео больше 40 МБ — сожми или обрежь")
        }
        // ограничение ~25 секунд
        try {
            val r = android.media.MediaMetadataRetriever()
            r.setDataSource(out.path)
            val dur = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            r.release()
            if (dur > 25_000L) {
                out.delete()
                throw ModelException("Максимум 25 секунд (сейчас " + (dur / 1000) + " с)")
            }
        } catch (e: ModelException) { throw e } catch (_: Exception) {}
        return fn
    }

    fun file(ctx: Context, name: String): File = File(dir(ctx), File(name).name)

    fun durationMs(ctx: Context, name: String): Long {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file(ctx, name).path)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
        } catch (_: Exception) {
            5000L
        } finally {
            try { r.release() } catch (_: Exception) {}
        }
    }

    /**
     * Кадр в момент timeSec (зациклено по длительности).
     * scale — уменьшение для экономии памяти.
     */
    fun frame(ctx: Context, name: String, timeSec: Float, maxSide: Int = 720): Bitmap? {
        val path = file(ctx, name).path
        if (!File(path).exists()) return null
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(path)
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
            val ms = ((timeSec * 1000.0) % dur.toDouble()).toLong().coerceAtLeast(0L)
            val raw = r.getFrameAtTime(ms * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: r.getFrameAtTime(ms * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            val w = raw.width; val h = raw.height
            val m = maxOf(w, h)
            if (m <= maxSide) raw
            else {
                val k = maxSide.toFloat() / m
                val nw = (w * k).toInt().coerceAtLeast(1)
                val nh = (h * k).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(raw, nw, nh, true)
                if (scaled != raw) raw.recycle()
                scaled
            }
        } catch (_: Exception) {
            null
        } finally {
            try { r.release() } catch (_: Exception) {}
        }
    }
}
