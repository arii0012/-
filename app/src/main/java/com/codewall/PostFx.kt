package com.codewall
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Пост-эффекты поверх сцены.
 * 0=выкл, 1=scanlines, 2=CRT, 3=зерно, 4=виньетка, 5=микс, 6=glitch, 7=holo
 * На API 33+ scanlines/микс используют AGSL, иначе Canvas.
 */
class PostFx(private val prefs: Prefs) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint()
    private var grainPhase = 0
    private var agsl: RuntimeShader? = null
    private var agslFailed = false
    private val agslPaint = Paint()

    companion object {
        val NAMES = listOf("Выкл", "Scanlines", "CRT", "Зерно", "Виньетка", "Микс", "Glitch", "Holo", "Призма", "Дыхание")

        private const val AGSL_SCAN = """
            uniform float2 iRes;
            uniform float iTime;
            uniform float iStrength;
            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / iRes;
                float scan = sin(fragCoord.y * 3.14159 * 0.7) * 0.5 + 0.5;
                float line = smoothstep(0.4, 0.6, scan);
                float a = iStrength * 0.12 * line;
                // лёгкий RGB-сдвиг по краям
                float edge = length(uv - float2(0.5, 0.5));
                float ca = smoothstep(0.35, 0.75, edge) * iStrength * 0.08;
                return half4(ca, ca * 0.4, ca * 0.9, a + ca * 0.5);
            }
        """
    }

    fun draw(c: Canvas, w: Float, h: Float, t: Float) {
        val mode = prefs.postFx.coerceIn(0, 9)
        if (mode == 0) return
        val strength = prefs.postFxStrength.coerceIn(0.1f, 1f)

        when (mode) {
            1 -> {
                if (!drawAgsl(c, w, h, t, strength)) scanlines(c, w, h, strength)
            }
            2 -> {
                if (!drawAgsl(c, w, h, t, strength * 0.85f)) scanlines(c, w, h, strength * 0.7f)
                vignette(c, w, h, strength)
                crtFrame(c, w, h, strength)
            }
            3 -> grain(c, w, h, t, strength)
            4 -> vignette(c, w, h, strength)
            5 -> {
                if (!drawAgsl(c, w, h, t, strength * 0.6f)) scanlines(c, w, h, strength * 0.4f)
                vignette(c, w, h, strength * 0.65f)
                grain(c, w, h, t, strength * 0.3f)
            }
            6 -> glitch(c, w, h, t, strength)
            7 -> holo(c, w, h, t, strength)
            8 -> prism(c, w, h, t, strength)
            9 -> breath(c, w, h, t, strength)
        }
    }

    private fun drawAgsl(c: Canvas, w: Float, h: Float, t: Float, strength: Float): Boolean {
        if (Build.VERSION.SDK_INT < 33 || agslFailed) return false
        return try {
            var sh = agsl
            if (sh == null) {
                sh = RuntimeShader(AGSL_SCAN)
                agsl = sh
            }
            sh.setFloatUniform("iRes", w, h)
            sh.setFloatUniform("iTime", t)
            sh.setFloatUniform("iStrength", strength)
            agslPaint.shader = sh
            c.drawRect(0f, 0f, w, h, agslPaint)
            agslPaint.shader = null
            true
        } catch (_: Throwable) {
            agslFailed = true
            false
        }
    }

    private fun scanlines(c: Canvas, w: Float, h: Float, k: Float) {
        line.strokeWidth = 1f
        val step = if (Build.VERSION.SDK_INT >= 26) 3f else 4f
        val a = (30 * k).toInt().coerceIn(0, 70)
        line.color = Color.argb(a, 0, 0, 0)
        var y = 0f
        while (y < h) {
            c.drawLine(0f, y, w, y, line)
            y += step
        }
        val pulse = (sin(System.currentTimeMillis() * 0.002).toFloat() * 0.5f + 0.5f)
        line.color = Color.argb((10 * k * pulse).toInt(), 255, 255, 255)
        y = 1f
        while (y < h) {
            c.drawLine(0f, y, w, y, line)
            y += step * 2
        }
    }

    private fun vignette(c: Canvas, w: Float, h: Float, k: Float) {
        val cx = w / 2f; val cy = h / 2f
        val r = min(w, h) * 0.72f
        p.shader = RadialGradient(
            cx, cy, r,
            intArrayOf(Color.TRANSPARENT, Color.argb((150 * k).toInt().coerceIn(0, 190), 0, 0, 0)),
            floatArrayOf(0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
    }

    private fun crtFrame(c: Canvas, w: Float, h: Float, k: Float) {
        val m = min(w, h) * 0.028f * k
        p.color = Color.argb((210 * k).toInt().coerceIn(0, 230), 0, 0, 0)
        c.drawRect(0f, 0f, w, m, p)
        c.drawRect(0f, h - m, w, h, p)
        c.drawRect(0f, 0f, m, h, p)
        c.drawRect(w - m, 0f, w, h, p)
    }

    private fun grain(c: Canvas, w: Float, h: Float, t: Float, k: Float) {
        grainPhase = (grainPhase + 1) % 97
        val rnd = java.util.Random((t * 1000).toLong() + grainPhase)
        val a = (24 * k).toInt().coerceIn(0, 45)
        p.color = Color.argb(a, 255, 255, 255)
        val n = (90 * k).toInt().coerceIn(24, 140)
        val sx = w / 14f; val sy = h / 22f
        for (i in 0 until n) {
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h
            c.drawRect(x, y, x + sx * 0.14f, y + sy * 0.11f, p)
        }
    }

    /** Сдвиг полос + RGB-оверлей — «глитч». */
    private fun glitch(c: Canvas, w: Float, h: Float, t: Float, k: Float) {
        val rnd = java.util.Random((t * 40).toLong())
        val bands = (3 + 5 * k).toInt()
        for (i in 0 until bands) {
            val y = rnd.nextFloat() * h
            val hh = 4f + rnd.nextFloat() * 18f * k
            val shift = (rnd.nextFloat() - 0.5f) * 24f * k
            p.color = Color.argb((40 * k).toInt(), 255, 40, 80)
            c.drawRect(shift, y, w + shift, y + hh, p)
            p.color = Color.argb((35 * k).toInt(), 40, 200, 255)
            c.drawRect(-shift, y + hh, w - shift, y + hh * 2, p)
        }
        vignette(c, w, h, k * 0.4f)
    }

    /** Радужный блик по диагонали — «голограмма». */
    private fun holo(c: Canvas, w: Float, h: Float, t: Float, k: Float) {
        val phase = t * 0.7f
        for (i in 0 until 6) {
            val y = ((i / 6f + phase * 0.15f) % 1.2f) * h - h * 0.1f
            val hue = (i * 55f + t * 40f) % 360f
            val col = Color.HSVToColor(floatArrayOf(hue, 0.7f, 1f))
            p.color = Color.argb((28 * k).toInt().coerceIn(0, 50), Color.red(col), Color.green(col), Color.blue(col))
            c.drawRect(0f, y, w, y + h * 0.04f, p)
        }
        // мягкое дыхание по центру
        val breath = (sin(t * 2.2).toFloat() * 0.5f + 0.5f)
        val cx = w / 2f + cos(t * 0.8).toFloat() * w * 0.05f
        val cy = h / 2f + sin(t * 0.6).toFloat() * h * 0.04f
        p.shader = RadialGradient(
            cx, cy, min(w, h) * 0.45f,
            intArrayOf(Color.argb((50 * k * breath).toInt(), 120, 220, 255), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        vignette(c, w, h, k * 0.35f)
    }

    private fun prism(c: Canvas, w: Float, h: Float, t: Float, k: Float) {
        val cx = w * 0.5f; val cy = h * 0.5f
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2f
        for (i in 0 until 6) {
            val ang = t * 0.7f + i * 1.047f
            val x2 = cx + cos(ang) * w * 0.55f
            val y2 = cy + sin(ang) * h * 0.55f
            val a = (40 * k).toInt()
            p.color = Color.argb(a, 255, (80 + i * 25).coerceAtMost(255), 200)
            c.drawLine(cx, cy, x2, y2, p)
        }
        vignette(c, w, h, k * 0.5f)
    }

    private fun breath(c: Canvas, w: Float, h: Float, t: Float, k: Float) {
        val pulse = (sin(t * 1.6f) * 0.5f + 0.5f)
        val a = (pulse * 55f * k).toInt()
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(w * 0.5f, h * 0.45f, min(w, h) * (0.35f + pulse * 0.2f),
            Color.argb(a, 180, 220, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        vignette(c, w, h, k * 0.35f * pulse)
    }
}
