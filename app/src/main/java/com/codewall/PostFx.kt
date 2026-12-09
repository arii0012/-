package com.codewall
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import kotlin.math.min
import kotlin.math.sin

/**
 * Пост-эффекты поверх сцены (scanlines, CRT-рамка, зерно, виньетка).
 * Работают на любом API через Canvas. На 13+ можно позже подключить AGSL.
 */
class PostFx(private val prefs: Prefs) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint()
    private var grainPhase = 0

    /** mode: 0=выкл, 1=scanlines, 2=CRT, 3=зерно, 4=виньетка, 5=все мягко */
    fun draw(c: Canvas, w: Float, h: Float, t: Float) {
        val mode = prefs.postFx.coerceIn(0, 5)
        if (mode == 0) return
        val strength = prefs.postFxStrength.coerceIn(0.1f, 1f)

        when (mode) {
            1 -> scanlines(c, w, h, strength)
            2 -> { scanlines(c, w, h, strength * 0.7f); vignette(c, w, h, strength); crtFrame(c, w, h, strength) }
            3 -> grain(c, w, h, t, strength)
            4 -> vignette(c, w, h, strength)
            5 -> {
                scanlines(c, w, h, strength * 0.45f)
                vignette(c, w, h, strength * 0.7f)
                grain(c, w, h, t, strength * 0.35f)
            }
        }
    }

    private fun scanlines(c: Canvas, w: Float, h: Float, k: Float) {
        line.strokeWidth = 1f
        val step = if (Build.VERSION.SDK_INT >= 26) 3f else 4f
        val a = (28 * k).toInt().coerceIn(0, 60)
        line.color = Color.argb(a, 0, 0, 0)
        var y = 0f
        while (y < h) {
            c.drawLine(0f, y, w, y, line)
            y += step
        }
        // лёгкий «кадр» яркости
        val pulse = (sin(System.currentTimeMillis() * 0.002).toFloat() * 0.5f + 0.5f)
        line.color = Color.argb((8 * k * pulse).toInt(), 255, 255, 255)
        y = 1f
        while (y < h) {
            c.drawLine(0f, y, w, y, line)
            y += step * 2
        }
    }

    private fun vignette(c: Canvas, w: Float, h: Float, k: Float) {
        val cx = w / 2f; val cy = h / 2f
        val r = min(w, h) * 0.72f
        val shader = android.graphics.RadialGradient(
            cx, cy, r,
            intArrayOf(Color.TRANSPARENT, Color.argb((140 * k).toInt().coerceIn(0, 180), 0, 0, 0)),
            floatArrayOf(0.55f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        p.shader = shader
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
    }

    private fun crtFrame(c: Canvas, w: Float, h: Float, k: Float) {
        val m = min(w, h) * 0.03f * k
        p.color = Color.argb((200 * k).toInt().coerceIn(0, 220), 0, 0, 0)
        c.drawRect(0f, 0f, w, m, p)
        c.drawRect(0f, h - m, w, h, p)
        c.drawRect(0f, 0f, m, h, p)
        c.drawRect(w - m, 0f, w, h, p)
    }

    private fun grain(c: Canvas, w: Float, h: Float, t: Float, k: Float) {
        grainPhase = (grainPhase + 1) % 97
        val rnd = java.util.Random((t * 1000).toLong() + grainPhase)
        val a = (22 * k).toInt().coerceIn(0, 40)
        p.color = Color.argb(a, 255, 255, 255)
        val n = (80 * k).toInt().coerceIn(20, 120)
        val stepX = w / 12f
        val stepY = h / 20f
        for (i in 0 until n) {
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h
            c.drawRect(x, y, x + stepX * 0.15f, y + stepY * 0.12f, p)
        }
    }
}
