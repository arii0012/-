package com.codewall
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Красивые фоновые анимации поверх/под сценой.
 * 0=выкл, 1=орбиты, 2=пульсар, 3=северное сияние, 4=снег/искры, 5=волны, 6=спираль энергии
 */
class AmbientFx(private val prefs: Prefs) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pts = FloatArray(256)
    private val cols = IntArray(128)

    companion object {
        val NAMES = listOf("Выкл", "Орбиты", "Пульсар", "Сияние", "Искры", "Волны", "Спираль")
    }

    fun draw(c: Canvas, w: Float, h: Float, t: Float, base: Int) {
        val mode = prefs.ambientFx.coerceIn(0, 6)
        if (mode == 0) return
        // при тормозах — реже/слабее
        val scale = PerformanceGuard.scale
        if (scale < 0.45f) return
        var s = prefs.ambientStrength.coerceIn(0.15f, 1f)
        if (scale < 0.7f) s *= 0.55f
        when (mode) {
            1 -> orbits(c, w, h, t, base, s)
            2 -> pulse(c, w, h, t, base, s)
            3 -> aurora(c, w, h, t, base, s)
            4 -> sparks(c, w, h, t, base, s)
            5 -> waves(c, w, h, t, base, s)
            6 -> spiral(c, w, h, t, base, s)
        }
    }

    private fun withA(c: Int, a: Int) = (c and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)

    private fun orbits(c: Canvas, w: Float, h: Float, t: Float, base: Int, s: Float) {
        val cx = w * 0.5f; val cy = h * 0.46f
        val r0 = min(w, h) * 0.18f
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.6f + 2f * s
        for (i in 0 until 5) {
            val rr = r0 * (1f + i * 0.42f)
            val a = (28 + 22 * s * (1f - i / 6f)).toInt()
            p.color = withA(base, a)
            c.drawCircle(cx, cy, rr, p)
            val ang = t * (0.4f + i * 0.15f) + i
            val x = cx + cos(ang) * rr
            val y = cy + sin(ang) * rr * 0.92f
            p.style = Paint.Style.FILL
            p.color = withA(base, (140 * s).toInt())
            c.drawCircle(x, y, 3.5f + s * 2f, p)
            p.style = Paint.Style.STROKE
        }
    }

    private fun pulse(c: Canvas, w: Float, h: Float, t: Float, base: Int, s: Float) {
        val cx = w * 0.5f; val cy = h * 0.46f
        val r0 = min(w, h) * 0.12f
        p.style = Paint.Style.STROKE
        for (i in 0 until 4) {
            val ph = (t * 0.55f + i * 0.25f) % 1f
            val rr = r0 + ph * min(w, h) * 0.38f
            val a = ((1f - ph) * 90f * s).toInt()
            p.strokeWidth = 2f + (1f - ph) * 6f * s
            p.color = withA(base, a)
            c.drawCircle(cx, cy, rr, p)
        }
        // soft core
        p.style = Paint.Style.FILL
        val g = RadialGradient(cx, cy, r0 * 1.6f, withA(base, (50 * s).toInt()), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        p.shader = g
        c.drawCircle(cx, cy, r0 * 1.6f, p)
        p.shader = null
    }

    private fun aurora(c: Canvas, w: Float, h: Float, t: Float, base: Int, s: Float) {
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2.2f + 3f * s
        p.strokeCap = Paint.Cap.ROUND
        val bands = 5
        for (b in 0 until bands) {
            val y0 = h * (0.18f + b * 0.12f)
            val phase = t * (0.35f + b * 0.05f) + b
            var x = 0f
            var prevY = y0
            var first = true
            val a = (35 + 20 * s).toInt()
            val hueShift = if (b % 2 == 0) base else mix(base, 0xFF66FFCC.toInt(), 0.35f)
            p.color = withA(hueShift, a)
            while (x <= w) {
                val y = y0 + sin(x * 0.012f + phase) * (18f + 22f * s) + cos(x * 0.007f - phase * 0.7f) * 10f
                if (!first) c.drawLine(x - 14f, prevY, x, y, p)
                prevY = y; first = false; x += 14f
            }
        }
    }

    private fun sparks(c: Canvas, w: Float, h: Float, t: Float, base: Int, s: Float) {
        p.style = Paint.Style.FILL
        val n = (40 + 50 * s).toInt().coerceAtMost(90)
        var k = 0
        for (i in 0 until n) {
            val seed = i * 17.13f
            val life = ((t * 0.25f + seed) % 1f)
            val x = ((sin(seed * 3.1f) * 0.5f + 0.5f) * w)
            val y = ((1f - life) * h * 1.1f - h * 0.05f)
            val r = 1.2f + (1f - life) * 2.8f * s
            val a = ((1f - life) * 180f * s).toInt()
            pts[k++] = x; pts[k++] = y
            cols[i] = withA(base, a)
            p.color = cols[i]
            c.drawCircle(x, y, r, p)
        }
    }

    private fun waves(c: Canvas, w: Float, h: Float, t: Float, base: Int, s: Float) {
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f + s
        val rows = 7
        for (r in 0 until rows) {
            val y0 = h * (0.25f + r * 0.08f)
            p.color = withA(base, (22 + 18 * s).toInt())
            var x = 0f
            var prev = y0
            var first = true
            val amp = 8f + 14f * s
            val spd = t * (1.1f + r * 0.08f)
            while (x <= w) {
                val y = y0 + sin(x * 0.02f + spd + r) * amp
                if (!first) c.drawLine(x - 10f, prev, x, y, p)
                prev = y; first = false; x += 10f
            }
        }
    }

    private fun spiral(c: Canvas, w: Float, h: Float, t: Float, base: Int, s: Float) {
        val cx = w * 0.5f; val cy = h * 0.46f
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.8f + s * 1.5f
        p.strokeCap = Paint.Cap.ROUND
        val turns = 3.2f
        val maxR = min(w, h) * 0.42f
        var prevX = cx; var prevY = cy
        val steps = 90
        for (i in 1..steps) {
            val u = i / steps.toFloat()
            val ang = u * turns * 6.2832f + t * 0.9f
            val rr = u * maxR
            val x = cx + cos(ang) * rr
            val y = cy + sin(ang) * rr * 0.9f
            p.color = withA(base, (20 + (1f - u) * 90f * s).toInt())
            c.drawLine(prevX, prevY, x, y, p)
            prevX = x; prevY = y
        }
        // trailing beads
        p.style = Paint.Style.FILL
        for (i in 0 until 8) {
            val u = ((t * 0.15f + i / 8f) % 1f)
            val ang = u * turns * 6.2832f + t * 0.9f
            val rr = u * maxR
            p.color = withA(base, (160 * s * (1f - u * 0.5f)).toInt())
            c.drawCircle(cx + cos(ang) * rr, cy + sin(ang) * rr * 0.9f, 3f + 2f * s, p)
        }
    }

    private fun mix(a: Int, b: Int, k: Float): Int {
        val kr = k.coerceIn(0f, 1f)
        val r = (Color.red(a) + (Color.red(b) - Color.red(a)) * kr).toInt()
        val g = (Color.green(a) + (Color.green(b) - Color.green(a)) * kr).toInt()
        val bl = (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * kr).toInt()
        return Color.rgb(r, g, bl)
    }
}
