package com.codewall
import android.annotation.TargetApi
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import kotlin.math.ceil
import kotlin.math.min

/**
 * ASCII-режим: сцена рисуется в маленькую картинку, затем каждая ячейка превращается в цветной символ.
 * На Android 13+ это один проход шейдера, ниже — упрощённая версия на Canvas.
 *
 * Наборов символов может быть выбрано несколько сразу: их пулы склеиваются в один атлас.
 * Атлас строится ровно под размер ячейки на экране, поэтому глифы не мылятся.
 */
class AsciiFx(private val ctx: Context, private val prefs: Prefs) {

    companion object {
        val RAMPS = listOf(
            " .:-=+*#%@",
            " .'`^\",:;Il!i><~+_-?][}{1)(|/tfjrxnuvczXYUJCLQ0OZmwqpdbkhao*#MW&8%B@$",
            " 01",
            " ░▒▓█",
            " .,;:{}[]()<>/\\=+*#@",
            " ⠁⠃⠇⠧⠷⠿⡿⣿",
            " ｰｲｼﾄﾅﾍﾑﾒﾕﾖｾｻﾓﾜﾘﾝ",
            " .,:;ьъиэюжшщыфЖШЩЭЮФ@",
            " ·∘○◎◉●",
            " 1747259360B8",
            " ·+±×÷=≠≈∑∫∞#",
            " ╴╶┈┉┅╪╬▒▓█",
            " ·:+*✦★",
            " ▁▂▃▄▅▆▇█",
            " .'`,:;~="
        )
        val RAMP_NAMES = listOf("Классика", "Подробно", "Двоичный", "Блоки", "Код", "Брайль", "Катакана",
            "Кириллица", "Круги", "Цифры", "Математика", "Линии", "Звёзды", "Столбики", "Лёгкие")
        val MODES = listOf("С картинки", "Терминал", "Акцент", "Радуга")

        /** Минимальный размер символа: мельче — уже не текст, а пиксели. */
        private const val MIN_CELL_DP = 4.5f

        private const val AGSL = """
uniform shader src;
uniform shader atlas;
uniform float2 iRes;
uniform float2 cell;
uniform float2 srcSize;
uniform float2 atlasSize;
uniform float nGlyph;
uniform float iTime;
uniform float iMode;
uniform float3 iTint;
uniform float iScan;
uniform float iBg;

half4 main(float2 fc) {
    float2 g = floor(fc / cell);
    float2 center = (g + 0.5) * cell;
    float2 uv = center / iRes;
    float3 s = src.eval(uv * srcSize).rgb;
    float lum = dot(s, float3(0.299, 0.587, 0.114));
    float wave = iScan * pow(max(0.0, sin(uv.y * 5.0 - iTime * 1.3)), 10.0) * 0.45;
    float l2 = clamp(lum * 1.1 + wave, 0.0, 0.999);
    float gi = floor(l2 * nGlyph);
    float2 lp = (fc - g * cell) / cell;
    float a = atlas.eval(float2((gi + lp.x) / nGlyph * atlasSize.x, lp.y * atlasSize.y)).a;
    float3 col;
    if (iMode < 0.5) {
        col = s * 1.25 + wave;
    } else if (iMode < 1.5) {
        col = float3(0.25, 1.0, 0.45) * (0.35 + lum * 0.9);
    } else if (iMode < 2.5) {
        col = iTint * (0.35 + lum * 0.9);
    } else {
        float hh = fract(uv.x * 0.6 + uv.y * 0.4 + iTime * 0.08);
        col = clamp(abs(fract(float3(hh, hh + 0.6667, hh + 0.3333)) * 6.0 - 3.0) - 1.0, 0.0, 1.0) * (0.4 + lum);
    }
    float3 outc = mix(s * iBg, col, a);
    return half4(float4(outc, 1.0));
}
"""
    }

    // ---------- выбранные наборы ----------
    /** Список индексов наборов. Хранится строкой «3,5,7»; если пусто — берётся старый asciiRamp. */
    fun sets(): List<Int> {
        val raw = prefs.asciiRamps
        if (raw.isBlank()) return listOf(prefs.asciiRamp.coerceIn(0, RAMPS.size - 1))
        val l = raw.split(',').mapNotNull { it.trim().toIntOrNull() }
            .filter { it in RAMPS.indices }.distinct().sorted()
        return l.ifEmpty { listOf(prefs.asciiRamp.coerceIn(0, RAMPS.size - 1)) }
    }

    fun isOn(i: Int): Boolean = i in sets()

    /** Переключить набор. Последний выбранный снять нельзя — иначе рисовать нечем. */
    fun toggleSet(i: Int) {
        if (i !in RAMPS.indices) return
        val cur = sets().toMutableSet()
        if (cur.contains(i)) { if (cur.size > 1) cur.remove(i) } else cur.add(i)
        val l = cur.sorted()
        prefs.asciiRamps = l.joinToString(",")
        prefs.asciiRamp = l.first()
        atlasKey = ""
        atlasSh = null
    }

    private fun chars(): List<String> {
        val out = LinkedHashSet<String>()
        for (idx in sets()) {
            val r = RAMPS[idx.coerceIn(0, RAMPS.size - 1)]
            for (j in r.indices) out.add(r.substring(j, j + 1))
        }
        if (out.isEmpty()) out.add(" ")
        return out.toList()
    }

    // ---------- состояние ----------
    private var off: Bitmap? = null
    private var offCanvas: Canvas? = null
    private var px = IntArray(0)
    private var cols = 60
    private var rows = 60
    private var cw = 0f
    private var chh = 0f
    private var atlasBmp: Bitmap? = null
    private var atlasKey = ""
    private var atlasChars: List<String> = listOf(" ")
    private var atlasSh: BitmapShader? = null
    private var shader: RuntimeShader? = null
    private var shaderFailed = false
    private val paint = Paint()
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val hsv = FloatArray(3)

    private val dens get() = ctx.resources.displayMetrics.density

    fun active(sceneIsAscii: Boolean): Boolean = prefs.asciiOn || sceneIsAscii

    /**
     * Жёсткий предел колонок: символ мельче ~4.5dp прочитать невозможно,
     * поэтому вместо «пиксельной каши» честно упираемся в предел.
     */
    fun maxCols(w: Float): Int = (w / (MIN_CELL_DP * dens)).toInt().coerceIn(24, 160)

    /** Ширина ячейки символа в пикселях экрана (для привязки картинки к сетке). */
    fun cellSize(w: Float): Float = if (cols > 0) w / cols else w / 60f

    /** Готовит маленькую картинку и возвращает холст, в который нужно нарисовать сцену в координатах экрана w×h. */
    fun begin(w: Float, h: Float): Canvas {
        val modern = Build.VERSION.SDK_INT >= 33 && !shaderFailed
        val want = if (modern) prefs.asciiCols else min(prefs.asciiCols, 44)
        cols = want.coerceIn(16, maxCols(w))
        cw = w / cols
        chh = cw * 1.75f
        rows = maxOf(8, (h / chh).toInt() + 1)
        val over = when (prefs.asciiQuality) { 0 -> 1; 2 -> 3; else -> 2 }
        val ow = cols * over
        val oh = rows * over
        var b = off
        if (b == null || b.width != ow || b.height != oh) {
            b?.recycle()
            b = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888)
            off = b
            offCanvas = Canvas(b)
            px = IntArray(ow * oh)
        }
        b.eraseColor(Color.BLACK)
        val oc = offCanvas!!
        oc.setMatrix(null)
        oc.scale(ow / w, oh / h)
        return oc
    }

    /**
     * Атлас строится ровно под размер ячейки на экране: раньше он был жёстко 24×42 пикселя,
     * и при 100 колонках на 1080-экран глиф сжимался вдвое билинейной фильтрацией — отсюда «квадратики».
     */
    private fun atlas(cellWpx: Int, cellHpx: Int): Bitmap {
        val ch = chars()
        val key = "$cellWpx|$cellHpx|${ch.size}|${ch.joinToString("")}"
        atlasBmp?.let { if (atlasKey == key) return it }
        atlasBmp?.recycle()
        val gw = cellWpx.coerceAtLeast(6)
        val gh = cellHpx.coerceAtLeast(10)
        val bmp = Bitmap.createBitmap(gw * ch.size, gh, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
        p.color = Color.WHITE
        p.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        // моноширинный символ ≈0.6 кегля: подбираем так, чтобы влез и по высоте, и по ширине
        p.textSize = min(gh * 0.98f, gw / 0.62f)
        p.textAlign = Paint.Align.CENTER
        val fm = p.fontMetrics
        val base = gh / 2f - (fm.ascent + fm.descent) / 2f
        ch.forEachIndexed { i, s -> cv.drawText(s, gw * i + gw / 2f, base, p) }
        atlasBmp = bmp
        atlasKey = key
        atlasChars = ch
        atlasSh = null
        return bmp
    }

    fun finish(c: Canvas, w: Float, h: Float, t: Float) {
        val b = off ?: return
        if (Build.VERSION.SDK_INT >= 33 && !shaderFailed) {
            try { drawShader(c, w, h, t, b); return }
            catch (e: Throwable) {
                shaderFailed = true
                CrashLog.add(ctx, "ASCII-шейдер (включён запасной режим)", e)
            }
        }
        drawFallback(c, w, h, t, b)
    }

    @TargetApi(33)
    private fun drawShader(c: Canvas, w: Float, h: Float, t: Float, b: Bitmap) {
        var sh = shader
        if (sh == null) { sh = RuntimeShader(AGSL); shader = sh }
        val at = atlas(ceil(cw).toInt(), ceil(chh).toInt())
        var ash = atlasSh
        if (ash == null || ash.bitmap !== at) {
            ash = BitmapShader(at, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            // атлас совпадает с ячейкой один к одному — сглаживание только размывало бы глиф
            ash.setFilterMode(BitmapShader.FILTER_MODE_NEAREST)
            atlasSh = ash
        }
        val ssh = BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        ssh.setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
        sh.setInputShader("src", ssh)
        sh.setInputShader("atlas", ash)
        sh.setFloatUniform("iRes", w, h)
        sh.setFloatUniform("cell", cw, chh)
        sh.setFloatUniform("srcSize", b.width.toFloat(), b.height.toFloat())
        sh.setFloatUniform("atlasSize", at.width.toFloat(), at.height.toFloat())
        sh.setFloatUniform("nGlyph", atlasChars.size.toFloat())
        sh.setFloatUniform("iTime", t)
        sh.setFloatUniform("iMode", prefs.asciiMode.toFloat())
        val ac = prefs.colorInt
        sh.setFloatUniform("iTint", Color.red(ac) / 255f, Color.green(ac) / 255f, Color.blue(ac) / 255f)
        sh.setFloatUniform("iScan", prefs.asciiScan)
        sh.setFloatUniform("iBg", prefs.asciiBg)
        paint.shader = sh
        c.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
    }

    /** Запасной вариант для Android ниже 13: символы рисуются по одному в разрешении экрана. */
    private fun drawFallback(c: Canvas, w: Float, h: Float, t: Float, b: Bitmap) {
        val ch = chars()
        val ow = b.width
        val oh = b.height
        if (px.size != ow * oh) px = IntArray(ow * oh)
        b.getPixels(px, 0, ow, 0, 0, ow, oh)
        c.drawColor(Color.BLACK)
        tp.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        tp.textSize = chh * 0.95f
        tp.textAlign = Paint.Align.CENTER
        val mode = prefs.asciiMode
        val ac = prefs.colorInt
        for (gy in 0 until rows) {
            val sy = min(oh - 1, ((gy + 0.5f) * chh / h * oh).toInt()).coerceAtLeast(0)
            for (gx in 0 until cols) {
                val sx = min(ow - 1, ((gx + 0.5f) * cw / w * ow).toInt()).coerceAtLeast(0)
                val p0 = px[sy * ow + sx]
                val r = (p0 shr 16) and 255
                val g = (p0 shr 8) and 255
                val bl = p0 and 255
                val lum = (r * 299 + g * 587 + bl * 114) / 255000f
                val gi = (lum * 1.1f * ch.size).toInt().coerceIn(0, ch.size - 1)
                if (gi == 0) continue
                tp.color = when (mode) {
                    0 -> Color.rgb(min(255, r * 5 / 4), min(255, g * 5 / 4), min(255, bl * 5 / 4))
                    1 -> Color.rgb(
                        (60 * (0.35f + lum)).toInt().coerceIn(0, 255),
                        (255 * (0.35f + lum * 0.65f)).toInt().coerceIn(0, 255),
                        (115 * (0.35f + lum)).toInt().coerceIn(0, 255))
                    2 -> Color.rgb(
                        (Color.red(ac) * (0.35f + lum * 0.65f)).toInt().coerceIn(0, 255),
                        (Color.green(ac) * (0.35f + lum * 0.65f)).toInt().coerceIn(0, 255),
                        (Color.blue(ac) * (0.35f + lum * 0.65f)).toInt().coerceIn(0, 255))
                    else -> {
                        hsv[0] = ((gx * 3f + gy * 2f + t * 30f) % 360f)
                        hsv[1] = 0.8f
                        hsv[2] = 0.4f + lum * 0.6f
                        Color.HSVToColor(hsv)
                    }
                }
                c.drawText(ch[gi], (gx + 0.5f) * cw, (gy + 0.82f) * chh, tp)
            }
        }
    }
}