package com.codewall
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Миниатюры: один кадр сцены, нарисованный в картинку. Кэшируются. */
object Thumbs {
    private val cache = HashMap<String, Bitmap>()

    @Synchronized
    fun render(ctx: Context, key: String, w: Int, h: Int, t: Float, setup: (Prefs) -> Unit): Bitmap {
        cache[key]?.let { return it }
        val tp = Prefs(ctx, "thumb")
        tp.sp.edit().clear().commit()
        setup(tp)
        val r = Renderer(ctx, tp)
        r.reload()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        r.render(Canvas(bmp), w.toFloat(), h.toFloat(), t)
        cache[key] = bmp
        if (cache.size > 28) trim(24)
        return bmp
    }

    fun timeFor(scene: Int) = when (scene) { 2 -> 9.5f; 3 -> 8f; else -> 3f }

    @Synchronized
    fun clear() {
        for (b in cache.values) {
            try { if (!b.isRecycled) b.recycle() } catch (_: Exception) {}
        }
        cache.clear()
    }

    /** Ограничение размера кэша: удаляем старые, если > maxEntries. */
    @Synchronized
    fun trim(maxEntries: Int = 24) {
        if (cache.size <= maxEntries) return
        val keys = cache.keys.toList()
        val drop = keys.take(cache.size - maxEntries)
        for (k in drop) {
            val b = cache.remove(k)
            try { if (b != null && !b.isRecycled) b.recycle() } catch (_: Exception) {}
        }
    }
}

object Gallery {
    private fun cell(a: Activity, ui: Ui, name: String, sub: String, selected: Boolean): Triple<LinearLayout, ImageView, TextView> {
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        box.background = ui.bg(ui.PANEL, if (selected) ui.G else ui.LINE, 20)
        box.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8))
        val iv = ImageView(a)
        iv.scaleType = ImageView.ScaleType.CENTER_CROP
        iv.setBackgroundColor(Color.BLACK)
        iv.clipToOutline = true
        iv.outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
        iv.background = ui.bg(Color.BLACK, ui.LINE, 14)
        box.addView(iv, LinearLayout.LayoutParams(-1, ui.dp(190)))
        val t1 = TextView(a)
        t1.text = name; t1.setTextColor(ui.TXT); t1.textSize = 15f; t1.gravity = Gravity.CENTER; t1.setPadding(0, ui.dp(6), 0, 0)
        val t2 = TextView(a)
        t2.text = sub; t2.setTextColor(ui.DIM); t2.textSize = 11f; t2.gravity = Gravity.CENTER
        box.addView(t1); box.addView(t2)
        return Triple(box, iv, t1)
    }

    /** Сетка тем обоев 2 в ряд. onApplied(true) — сменилось оформление приложения. */
    fun themes(a: Activity, ui: Ui, parent: LinearLayout, p: Prefs, onApplied: (Boolean) -> Unit) {
        // Без фоновых превью: стабильно, без OOM и вылетов при входе в «Темы»
        val list = Themes.ALL
        if (list.isEmpty()) {
            ui.note(parent, "Список тем пуст. Переустанови приложение или обнови версию.")
            return
        }
        ui.note(parent, "Нажми тему — применится сразу. Превью сверху обновится.")
        for (th in list) {
            val row = LinearLayout(a)
            row.orientation = LinearLayout.VERTICAL
            row.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
            row.background = ui.bg(ui.PANEL, ui.LINE, 16)
            val t1 = android.widget.TextView(a)
            t1.text = th.name
            t1.setTextColor(ui.TXT)
            t1.textSize = 16f
            t1.typeface = android.graphics.Typeface.DEFAULT_BOLD
            val t2 = android.widget.TextView(a)
            t2.text = th.desc
            t2.setTextColor(ui.DIM)
            t2.textSize = 12f
            row.addView(t1)
            row.addView(t2)
            val dot = android.view.View(a)
            val g = android.graphics.drawable.GradientDrawable()
            g.shape = android.graphics.drawable.GradientDrawable.OVAL
            g.setColor(th.color)
            dot.background = g
            val head = LinearLayout(a)
            head.gravity = android.view.Gravity.CENTER_VERTICAL
            head.addView(dot, LinearLayout.LayoutParams(ui.dp(18), ui.dp(18)).apply { marginEnd = ui.dp(10) })
            head.addView(t1, LinearLayout.LayoutParams(0, -2, 1f))
            row.removeAllViews()
            row.addView(head)
            row.addView(t2)
            row.setOnClickListener {
                ui.hap(row)
                try {
                    val changed = Themes.apply(p, th)
                    ui.toast(th.name)
                    onApplied(changed)
                } catch (e: Throwable) {
                    CrashLog.add(a, "Тема: " + th.name, e)
                    ui.toast("Тема не применилась")
                }
            }
            parent.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) })
        }
    }

    /** Сцены с миниатюрами, по две в ряд. */
    fun scenes(a: Activity, ui: Ui, parent: LinearLayout, p: Prefs, onPick: () -> Unit) {
        val views = HashMap<Int, ImageView>()
        val n = Formats.SCENES.size
        var i = 0
        while (i < n) {
            val row = LinearLayout(a)
            for (k in 0..1) {
                val s = i + k
                if (s >= n) { row.addView(android.view.View(a), LinearLayout.LayoutParams(0, 1, 1f)); continue }
                val (box, iv, _) = cell(a, ui, Formats.SCENES[s], "", p.scene == s)
                views[s] = iv
                box.setOnClickListener { ui.hap(box); p.scene = s; onPick() }
                row.addView(box, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = ui.dp(8); bottomMargin = ui.dp(8) })
            }
            parent.addView(row)
            i += 2
        }
        Thread {
            for (s in 0 until n) {
                if (a.isFinishing) return@Thread
                try {
                    val bmp = Thumbs.render(a, "s:$s", 120, 200, Thumbs.timeFor(s)) { tp ->
                        tp.scene = s
                        tp.colorInt = when (s) { 1 -> 0xFF3DD6FF.toInt(); 2 -> 0xFFFF5DA8.toInt(); 3 -> 0xFFFF2D6F.toInt(); 4 -> 0xFF3DD6FF.toInt(); 5 -> 0xFFB07CFF.toInt(); 7 -> 0xFF7FD6FF.toInt(); 8 -> 0xFFFF3D9A.toInt(); else -> 0xFF4DFF88.toInt() }
                    }
                    a.runOnUiThread { views[s]?.setImageBitmap(bmp) }
                } catch (e: Exception) { }
            }
        }.start()
    }
}
