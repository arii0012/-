package com.codewall
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Экспорт анимации как последовательности PNG в ZIP.
 * Полноценный GIF/MP4 (MediaCodec) — следующий этап; этот модуль даёт готовые кадры
 * для сборки в видео/гиф на ПК или онлайн-конвертере.
 */
object FrameExport {

    data class Result(val file: File, val frames: Int, val msPerFrame: Int)

    /**
     * @param count число кадров (8–60)
     * @param fps целевой FPS (для имени и подсказки)
     * @param scale доля разрешения 0.35–1.0 (меньше = быстрее и легче)
     * @param onProgress 0..100
     */
    fun exportZip(
        ctx: Context,
        p: Prefs,
        count: Int = 24,
        fps: Int = 12,
        scale: Float = 0.5f,
        onProgress: (Int) -> Unit = {}
    ): Result {
        val n = count.coerceIn(8, 60)
        val sc = scale.coerceIn(0.35f, 1f)
        val dm = ctx.resources.displayMetrics
        val w = (dm.widthPixels * sc).toInt().coerceAtLeast(240)
        val h = (dm.heightPixels * sc).toInt().coerceAtLeast(426)
        val ms = (1000f / fps.coerceIn(6, 30)).toInt()

        val dir = File(ctx.cacheDir, "export")
        dir.mkdirs()
        val out = File(dir, "poipaper_frames_${System.currentTimeMillis()}.zip")

        val rr = Renderer(ctx, p)
        rr.reload()
        rr.setLocked(false, false)

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bo = ByteArrayOutputStream(w * h / 2)

        ZipOutputStream(FileOutputStream(out)).use { zip ->
            for (i in 0 until n) {
                val t = i * (ms / 1000f)
                canvas.drawColor(android.graphics.Color.BLACK)
                rr.render(canvas, w.toFloat(), h.toFloat(), t)
                bo.reset()
                bmp.compress(Bitmap.CompressFormat.PNG, 90, bo)
                val name = "frame_%03d.png".format(i)
                zip.putNextEntry(ZipEntry(name))
                zip.write(bo.toByteArray())
                zip.closeEntry()
                onProgress(((i + 1) * 100) / n)
            }
            // манифест для конвертеров
            val meta = """
                {"app":"PoiPaper","frames":$n,"fps":$fps,"msPerFrame":$ms,"width":$w,"height":$h,
                "hint":"ffmpeg -framerate $fps -i frame_%03d.png -c:v libx264 -pix_fmt yuv420p out.mp4"}
            """.trimIndent()
            zip.putNextEntry(ZipEntry("meta.json"))
            zip.write(meta.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        bmp.recycle()
        return Result(out, n, ms)
    }
}
