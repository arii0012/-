package com.codewall
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * Нативный GIF89a: Renderer → кадры → палитра 256 → LZW.
 * Размер ограничен (≤360 px по ширине), чтобы файл не раздувался.
 */
object GifExport {

    data class Result(val file: File, val frames: Int, val delayCs: Int)

    fun export(
        ctx: Context,
        p: Prefs,
        count: Int = 16,
        fps: Int = 10,
        scale: Float = 0.28f,
        onProgress: (Int) -> Unit = {}
    ): Result {
        val n = count.coerceIn(8, 32)
        val f = fps.coerceIn(6, 16)
        val sc = scale.coerceIn(0.2f, 0.4f)
        val dm = ctx.resources.displayMetrics
        var w = (dm.widthPixels * sc).toInt().coerceIn(120, 360)
        var h = (dm.heightPixels * sc).toInt().coerceIn(200, 640)
        // чётные
        if (w % 2 != 0) w--
        if (h % 2 != 0) h--

        val delayCs = (100 / f).coerceIn(4, 20) // centiseconds

        val rr = Renderer(ctx, p)
        rr.reload()
        rr.setLocked(false, false)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // собираем кадры как индексы палитры
        val frames = ArrayList<ByteArray>(n)
        var palette = IntArray(0)

        for (i in 0 until n) {
            val t = i / f.toFloat()
            canvas.drawColor(Color.BLACK)
            rr.render(canvas, w.toFloat(), h.toFloat(), t)
            if (i == 0) {
                palette = buildPalette(bmp, 256)
            }
            frames.add(indexFrame(bmp, palette))
            onProgress(((i + 1) * 80) / n)
        }
        bmp.recycle()

        val dir = File(ctx.cacheDir, "export")
        dir.mkdirs()
        val out = File(dir, "poipaper_${System.currentTimeMillis()}.gif")
        FileOutputStream(out).use { os ->
            writeGif(os, w, h, palette, frames, delayCs)
        }
        onProgress(100)
        if (out.length() < 100) throw ModelException("GIF пустой")
        return Result(out, n, delayCs)
    }

    /** Простая палитра: равномерная выборка + яркие цвета из кадра. */
    private fun buildPalette(bmp: Bitmap, max: Int): IntArray {
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val map = LinkedHashMap<Int, Int>()
        val step = maxOf(1, px.size / 4000)
        var i = 0
        while (i < px.size) {
            val c = px[i] and 0x00FFFFFF
            map[c] = (map[c] ?: 0) + 1
            i += step
        }
        val sorted = map.entries.sortedByDescending { it.value }.map { it.key or 0xFF000000.toInt() }
        val pal = IntArray(max)
        for (k in 0 until minOf(max, sorted.size)) pal[k] = sorted[k]
        // добиваем градиентом, если мало цветов
        for (k in sorted.size until max) {
            val g = (k * 255 / max).coerceIn(0, 255)
            pal[k] = Color.rgb(g, g, g)
        }
        return pal
    }

    private fun indexFrame(bmp: Bitmap, pal: IntArray): ByteArray {
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val out = ByteArray(w * h)
        for (i in px.indices) {
            out[i] = nearest(px[i], pal).toByte()
        }
        return out
    }

    private fun nearest(argb: Int, pal: IntArray): Int {
        val r = (argb shr 16) and 255
        val g = (argb shr 8) and 255
        val b = argb and 255
        var best = 0
        var bestD = Int.MAX_VALUE
        for (i in pal.indices) {
            val c = pal[i]
            val dr = r - ((c shr 16) and 255)
            val dg = g - ((c shr 8) and 255)
            val db = b - (c and 255)
            val d = dr * dr + dg * dg + db * db
            if (d < bestD) { bestD = d; best = i; if (d == 0) break }
        }
        return best
    }

    private fun writeGif(os: OutputStream, w: Int, h: Int, pal: IntArray, frames: List<ByteArray>, delayCs: Int) {
        // Header
        os.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(os, w); writeShort(os, h)
        os.write(0xF7) // GCT 256, 8 bit
        os.write(0) // bg
        os.write(0) // aspect
        // Global color table
        for (i in 0 until 256) {
            val c = if (i < pal.size) pal[i] else 0
            os.write((c shr 16) and 255)
            os.write((c shr 8) and 255)
            os.write(c and 255)
        }
        // Netscape loop
        os.write(0x21); os.write(0xFF); os.write(11)
        os.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        os.write(3); os.write(1); writeShort(os, 0); os.write(0)

        for (frame in frames) {
            // Graphic Control Extension
            os.write(0x21); os.write(0xF9); os.write(4)
            os.write(0x04) // disposal
            writeShort(os, delayCs)
            os.write(0) // no transparent
            os.write(0)
            // Image descriptor
            os.write(0x2C)
            writeShort(os, 0); writeShort(os, 0)
            writeShort(os, w); writeShort(os, h)
            os.write(0) // no local CT
            // LZW
            val lzw = lzwEncode(frame, 8)
            os.write(8) // min code size
            var off = 0
            while (off < lzw.size) {
                val chunk = minOf(255, lzw.size - off)
                os.write(chunk)
                os.write(lzw, off, chunk)
                off += chunk
            }
            os.write(0)
        }
        os.write(0x3B) // trailer
    }

    private fun writeShort(os: OutputStream, v: Int) {
        os.write(v and 255)
        os.write((v shr 8) and 255)
    }

    /** Минимальный LZW для GIF (code size 8). */
    private fun lzwEncode(indexed: ByteArray, minCodeSize: Int): ByteArray {
        val clear = 1 shl minCodeSize
        val end = clear + 1
        var codeSize = minCodeSize + 1
        var nextCode = end + 1
        val maxCode = 4095

        val dict = HashMap<String, Int>(512)
        fun resetDict() {
            dict.clear()
            for (i in 0 until clear) dict[i.toString()] = i
            codeSize = minCodeSize + 1
            nextCode = end + 1
        }
        resetDict()

        val bits = ByteArrayOutputStream(indexed.size)
        var buf = 0
        var bufBits = 0
        fun writeCode(code: Int) {
            buf = buf or (code shl bufBits)
            bufBits += codeSize
            while (bufBits >= 8) {
                bits.write(buf and 255)
                buf = buf shr 8
                bufBits -= 8
            }
        }

        writeCode(clear)
        if (indexed.isEmpty()) {
            writeCode(end)
            if (bufBits > 0) bits.write(buf and 255)
            return bits.toByteArray()
        }

        var w = (indexed[0].toInt() and 255).toString()
        for (i in 1 until indexed.size) {
            val k = indexed[i].toInt() and 255
            val wk = w + "," + k
            if (dict.containsKey(wk)) {
                w = wk
            } else {
                writeCode(dict[w]!!)
                if (nextCode <= maxCode) {
                    dict[wk] = nextCode++
                    if (nextCode > (1 shl codeSize) && codeSize < 12) codeSize++
                } else {
                    writeCode(clear)
                    resetDict()
                }
                w = k.toString()
            }
        }
        writeCode(dict[w]!!)
        writeCode(end)
        if (bufBits > 0) bits.write(buf and 255)
        return bits.toByteArray()
    }
}
