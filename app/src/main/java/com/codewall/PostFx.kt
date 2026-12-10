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
 * Пост-эффекты. На API 33+ — AGSL-шейдеры, иначе Canvas-fallback.
 * При низкой производительности (PerformanceGuard.scale < 0.7) тяжёлые режимы упрощаются.
 */
class PostFx(private val prefs: Prefs) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint()
    private var grainPhase = 0
    private var shaderMode = -1
    private var agsl: RuntimeShader? = null
    private var agslFailed = false
    private val agslPaint = Paint()

    companion object {
        val NAMES = listOf(
            "Выкл", "Scanlines", "CRT", "Зерно", "Виньетка",
            "Микс", "Glitch", "Holo", "Призма", "Дыхание"
        )

        // Scanlines + chromatic aberration
        private const val AGSL_SCAN = """
            uniform float2 iRes;
            uniform float iTime;
            uniform float iStrength;
            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / iRes;
                float scan = sin(fragCoord.y * 2.2 + iTime * 6.0) * 0.5 + 0.5;
                float a = iStrength * 0.14 * smoothstep(0.35, 0.65, scan);
                float edge = length(uv - float2(0.5, 0.5));
                float ca = smoothstep(0.3, 0.8, edge) * iStrength * 0.1;
                return half4(ca, ca * 0.35, ca * 0.95, a + ca * 0.45);
            }
        """

        // Soft aurora wash
        private const val AGSL_AURORA = """
            uniform float2 iRes;
            uniform float iTime;
            uniform float iStrength;
            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / iRes;
                float b1 = sin(uv.x * 4.0 + iTime * 0.7) * cos(uv.y * 3.0 - iTime * 0.4);
                float b2 = sin(uv.x * 6.0 - iTime * 0.5 + uv.y * 2.0);
                float v = 0.5 + 0.5 * b1 * b2;
                float a = iStrength * 0.18 * smoothstep(0.2, 0.9, v);
                return half4(0.2 * a, 0.9 * a, 0.7 * a, a);
            }
        """

        // Breathing radial glow
        private const val AGSL_BREATH = """
            uniform float2 iRes;
            uniform float iTime;
            uniform float iStrength;
            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / iRes;
                float2 c = uv - float2(0.5, 0.45);
                float d = length(c);
                float pulse = 0.5 + 0.5 * sin(iTime * 1.7);
                float r = 0.25 + pulse * 0.2;
                float a = iStrength * 0.22 * (1.0 - smoothstep(r * 0.3, r, d));
                return half4(0.55 * a, 0.75 * a, 1.0 * a, a);
            }
        """

        // Prism tint edges
        private const val AGSL_PRISM = """
            uniform float2 iRes;
            uniform float iTime;
            uniform float iStrength;
            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / iRes;
                float ang = atan(uv.y - 0.5, uv.x - 0.5) + iTime * 0.4;
                float edge = smoothstep(0.25, 0.75, length(uv - float2(0.5, 0.5)));
                float r = 0.5 + 0.5 * sin(ang * 3.0);
                float g = 0.5 + 0.5 * sin(ang * 3.0 + 2.1);
                float b = 0.5 + 0.5 * sin(ang * 3.0 + 4.2);
                float a = iStrength * 0.16 * edge;
                return half4(r * a, g * a, b * a, a);
            }
        """
    }

    fun draw(c: Canvas, w: Float, h: Float, t: Float) {
        val mode = prefs.postFx.coerceIn(0, 9)
        if (mode == 0) return
        var strength = prefs.postFxStrength.coerceIn(0.1f, 1f)
        // авто-упрощение при нагрузке
        val scale = PerformanceGuard.scale
        if (scale < 0.7f) strength *= 0.65f
        if (scale < 0.5f && mode in listOf(5, 6, 7)) {
            // только лёгкая виньетка вместо тяжёлого микса/глитча
            vignette(c, w, h, strength * 0.5f)
            return
        }

        when (mode) {
            1 -> if (!drawAgsl(c, w, h, t, strength, AGSL_SCAN, 1)) scanlines(c, w, h, strength)
            2 -> {
                if (!drawAgsl(c, w, h, t, strength * 0.85f, AGSL_SCAN, 1)) scanlines(c, w, h, strength * 0.7f)
                vignette(c, w, h, strength)
                if (scale >= 0.55f) crtFrame(c, w, h, strength)
            }
            3 -> grain(c, w, h, t, strength)
            4 -> vignette(c, w, h, strength)
            5 -> {
                if (!drawAgsl(c, w, h, t, strength * 0.55f, AGSL_AURORA, 5)) {
                    scanlines(c, w, h, strength * 0.35f)
                }
                vignette(c, w, h, strength * 0.55f)
                if (scale >= 0.65f) grain(c, w, h, t, strength * 0.25f)
            }
            6 -> glitch(c, w, h, t, strength)
            7 -> {
                if (!drawAgsl(c, w, h, t, strength, AGSL_AURORA, 7)) holo(c, w, h, t, strength)
            }
            8 -> if (!drawAgsl(c, w, h, t, strength, AGSL_PRISM, 8)) prism(c, w, h, t, strength)
            9 -> if (!drawAgsl(c, w, h, t, strength, AGSL_BREATH, 9)) breath(c, w, h, t, strength)
        }
    }

    private fun drawAgsl(c: Canvas, w: Float, h: Float, t: Float, strength: Float, src: String, modeKey: Int): Boolean {
        if (Build.VERSION.SDK_INT < 33 || agslFailed) return false
        return try {
            if (agsl == null || shaderMode != modeKey) {
                agsl = RuntimeShader(src)
                shaderMode = modeKey
            }
            val sh = agsl ?: return false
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
    }

    private fun vignette(c: Canvas, w: Float, h: Float, k: Float) {
        val cx = w * 0.5f; val cy = h * 0.5f
        val r = min(w, h) * 0.72f
        p.shader = RadialGradient(cx, cy, r,
            intArrayOf(Color.TRANSPARENT, Color.argb((90 * k).toInt().coerceIn(0, 120), 0, 0, 0)),
            floatArrayOf(0.45f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
    }

    private fun crtFrame(c: Canvas, w: Float, h: Float, k: Float) {
        p.style = Paint.Style.STROKE
        p.strokeWidth = 8f + 10f * k
        p.color = Color.argb((40 * k).toInt(), 0, 0, 0)
        c.drawRoundRect(4f, 4f, w - 4f, h - 4f, 28f, 28f, p)
        p.style = Paint.Style.FILL
    }

    private fun grain(c: Canvas, w: Float, h: Float, t: Float, k: Float) {
        grainPhase = (grainPhase + 1) % 7
        val a = (18 * k).toInt().coerceIn(0, 40)
        p.color = Color.argb(a, 255, 255, 255)
        val step = 7f + grainPhase
        var y = (t * 40f) % step
        while (y < h) {
            var x = (y * 1.7f + grainPhase * 3f) % step
            while (x < w) {
                c.drawPoint(x, y, p)
                x += step
            }
            y += step
        }
    }

    private fun glitch(c: Canvas, w: Float, h: Float, t: Float, k: Float) {
        if (sin(t * 17f) * sin(t * 9f) < 0.92f) return
        val a = (50 * k).toInt()
        p.color = Color.argb(a, 0, 255, 200)
        val y = ((t * 200f) % h)
        c.drawRect(0f, y, w, y + 6f + 10f * k, p)
        p.color = Color.argb(a, 255, 40, 120)
        c.drawRect(0f, (y + 40f) % h, w, (y + 40f) % h + 4f, p)
    }

    private fun holo(c: Canvas, w: Float, h: Float, t: Float, k: Float) {
        line.strokeWidth = 1.5f
        val a = (25 * k).toInt()
        var y = 0f
        while (y < h) {
            val shift = sin(y * 0.05f + t * 3f) * 6f * k
            line.color = Color.argb(a, 80, 255, 220)
            c.drawLine(0f, y, w, y + shift * 0.02f, line)
            y += 5f
        }
        vignette(c, w, h, k * 0.4f)
    }

    private fun prism(c: Canvas, w: Float, h: Float, t: Float, k: Float) {
        val cx = w * 0.5f; val cy = h * 0.5f
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2f
        for (i in 0 until 6) {
            val ang = t * 0.7f + i * 1.047f
            val x2 = cx + cos(ang) * w * 0.55f
            val y2 = cy + sin(ang) * h * 0.55f
            p.color = Color.argb((40 * k).toInt(), 255, (80 + i * 25).coerceAtMost(255), 200)
            c.drawLine(cx, cy, x2, y2, p)
        }
        p.style = Paint.Style.FILL
        vignette(c, w, h, k * 0.5f)
    }

    private fun breath(c: Canvas, w: Float, h: Float, t: Float, k: Float) {
        val pulse = (sin(t * 1.6f) * 0.5f + 0.5f)
        val a = (pulse * 55f * k).toInt()
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            w * 0.5f, h * 0.45f, min(w, h) * (0.35f + pulse * 0.2f),
            Color.argb(a, 180, 220, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        vignette(c, w, h, k * 0.35f * pulse)
    }
}
