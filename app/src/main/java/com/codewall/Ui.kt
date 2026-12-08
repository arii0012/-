package com.codewall
import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Единый конструктор интерфейса. Все размеры — из токенов ниже, поэтому кнопки, чипы и поля
 * в любом разделе выглядят одинаково. Никаких системных диалогов: только ThemedDialog.
 */
class Ui(private val a: Activity) {
    companion object {
        /** Основная кнопка действия в карточке. */
        const val H_CTRL = 48
        /** Чип, пункт выпадающего списка, поле ввода. */
        const val H_CHIP = 46
        /** Мелкая таблетка в строке быстрых настроек. */
        const val H_SMALL = 36
        /** Крупная плитка-кнопка. */
        const val H_TILE = 84
        /** Компактная плитка 4 в ряд. */
        const val H_TILE4 = 66
        /** Квадратная кнопка-значок. */
        const val ICON = 38
        const val R_CTRL = 18
        const val R_CARD = 22
        const val R_CHIP = 14
        const val GAP = 6
    }

    val G: Int get() = Skin.accent
    val DIM: Int get() = Skin.cur.dim
    val LINE: Int get() = Skin.cur.line
    val DARK: Int get() = Skin.cur.panel2
    val PANEL: Int get() = Skin.cur.panel
    val TXT: Int get() = Skin.cur.text
    val BG: Int get() = Skin.cur.bg
    val ON: Int get() = Skin.onAccent()

    fun dp(v: Int) = (v * a.resources.displayMetrics.density).toInt()
    fun toast(m: String) { Toast.makeText(a, m, Toast.LENGTH_SHORT).show() }
    fun hap(v: View) { v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }

    fun bg(fill: Int, stroke: Int, rad: Int = 16): PanelDrawable {
        val sk = Skin.cur
        var f = fill
        if ((fill == sk.panel || fill == sk.panel2) && sk.panelAlpha < 1f)
            f = (fill and 0x00FFFFFF) or ((sk.panelAlpha * 255f).toInt() shl 24)
        return PanelDrawable(f, stroke, dp(rad).toFloat() * Skin.radius, dp(1).toFloat() * sk.strokeDp, sk.kind, sk.accent2)
    }

    // ---------- измерение текста: нужно, чтобы ни одна подпись не обрезалась ----------
    private val mPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun textW(s: String, sp: Float): Int {
        mPaint.typeface = Skin.tf
        mPaint.textSize = sp * a.resources.displayMetrics.scaledDensity
        return mPaint.measureText(s).toInt()
    }

    /** Ширина, реально доступная контенту: экран минус отступы страницы и карточки. */
    private fun contentWidth(): Int =
        a.resources.displayMetrics.widthPixels - dp(12 + 12 + 16 + 16)

    // ---------- карточки и разделы ----------
    fun card(root: LinearLayout, tag: String, title: String): LinearLayout {
        val c = LinearLayout(a)
        c.orientation = LinearLayout.VERTICAL
        c.background = bg(PANEL, LINE, R_CARD)
        c.setPadding(dp(18), dp(14), dp(18), dp(16))
        if (tag.isNotEmpty()) {
            val t1 = TextView(a)
            t1.text = tag; t1.setTextColor(G); t1.textSize = 12f; t1.typeface = Typeface.MONOSPACE
            c.addView(t1)
        }
        val t2 = TextView(a)
        t2.text = title; t2.setTextColor(TXT); t2.textSize = 19f; t2.typeface = Skin.tf
        t2.setPadding(0, dp(3), 0, dp(10))
        c.addView(t2)
        root.addView(c, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        return c
    }

    fun note(c: LinearLayout, t: String): TextView {
        val tv = TextView(a)
        tv.text = t; tv.setTextColor(DIM); tv.textSize = 13f
        tv.setLineSpacing(0f, 1.12f)
        tv.setPadding(0, dp(8), 0, dp(4))
        c.addView(tv)
        return tv
    }

    fun divider(c: LinearLayout) {
        val v = View(a)
        v.setBackgroundColor(LINE)
        c.addView(v, LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(8); bottomMargin = dp(8) })
    }

    private val openSec = HashMap<String, Boolean>()

    /** Сворачиваемый раздел. Состояние запоминается по названию, «?» открывает подсказку в теме приложения. */
    fun section(root: LinearLayout, title: String, defOpen: Boolean = true, help: String? = null): LinearLayout {
        val outer = LinearLayout(a)
        outer.orientation = LinearLayout.VERTICAL
        outer.background = bg(PANEL, LINE, R_CARD)
        val head = LinearLayout(a)
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(dp(16), dp(11), dp(12), dp(11))
        val t = TextView(a)
        t.text = title; t.setTextColor(TXT); t.textSize = 16f; t.typeface = Skin.tf
        head.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        if (help != null) {
            val q = TextView(a)
            q.text = "?"; q.textSize = 14f; q.gravity = Gravity.CENTER; q.setTextColor(G); q.typeface = Skin.tf
            q.background = bg(DARK, LINE, R_CHIP)
            q.setOnClickListener { v ->
                hap(v)
                dialog().title(title).message(help).button("ПОНЯТНО", true).show()
            }
            head.addView(q, LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(10) })
        }
        val chev = TextView(a)
        chev.text = "▾"; chev.setTextColor(DIM); chev.textSize = 16f
        head.addView(chev)
        val body = LinearLayout(a)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(dp(16), 0, dp(16), dp(12))
        var open = openSec[title] ?: defOpen
        fun refresh(anim: Boolean) {
            body.visibility = if (open) View.VISIBLE else View.GONE
            chev.rotation = if (open) 0f else -90f
            if (anim && open) { body.alpha = 0f; body.animate().alpha(1f).setDuration(180).start() }
        }
        head.setOnClickListener { v ->
            hap(v); open = !open; openSec[title] = open; refresh(true)
        }
        refresh(false)
        outer.addView(head)
        outer.addView(body)
        root.addView(outer, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        return body
    }

    // ---------- кнопки ----------
    /** Основная кнопка раздела: одна высота и один радиус на всё приложение. */
    fun btn(c: LinearLayout, t: String, accent: Boolean, click: () -> Unit) {
        val b = RiseButton(a)
        b.riseColor = if (accent) ((ON and 0x00FFFFFF) or 0x38000000) else 0x22FFFFFF
        b.text = t
        b.typeface = Skin.tf
        b.textSize = 15f
        b.isAllCaps = false
        b.maxLines = 2
        b.gravity = Gravity.CENTER
        b.setTextColor(if (accent) ON else TXT)
        b.background = bg(if (accent) G else DARK, if (accent) G else LINE, R_CTRL)
        b.setOnClickListener { v -> hap(v); click() }
        c.addView(b, LinearLayout.LayoutParams(-1, dp(H_CTRL)).apply { bottomMargin = dp(8) })
    }

    /** Текстовая мини-кнопка внутри строки (не имеет фона — так и задумано). */
    fun small(row: LinearLayout, t: String, click: () -> Unit) {
        val tv = TextView(a)
        tv.text = t; tv.setTextColor(G); tv.textSize = 12f; tv.gravity = Gravity.CENTER
        tv.typeface = Skin.tf
        tv.setPadding(dp(10), dp(6), dp(10), dp(6))
        tv.setOnClickListener { v -> hap(v); click() }
        row.addView(tv)
    }

    /** Крупная плитка с глифом сверху. */
    fun tile(row: LinearLayout, glyph: String, label: String, primary: Boolean, click: () -> Unit) {
        val t = LinearLayout(a)
        t.orientation = LinearLayout.VERTICAL; t.gravity = Gravity.CENTER
        t.background = bg(if (primary) G else PANEL, if (primary) G else LINE, R_CTRL)
        val g = TextView(a)
        g.text = glyph; g.textSize = 24f; g.setTextColor(if (primary) ON else G); g.gravity = Gravity.CENTER
        val l = TextView(a)
        l.text = label; l.textSize = 12f; l.typeface = Skin.tf; l.gravity = Gravity.CENTER
        l.maxLines = 1; l.ellipsize = TextUtils.TruncateAt.END
        l.setTextColor(if (primary) ON else TXT)
        t.addView(g); t.addView(l)
        t.setOnClickListener { v -> hap(v); click() }
        row.addView(t, LinearLayout.LayoutParams(0, dp(H_TILE), 1f).apply { marginEnd = dp(8) })
    }

    /** Компактная плитка 4 в ряд. */
    fun tile4(row: LinearLayout, glyph: String, label: String, click: () -> Unit) {
        val t = LinearLayout(a)
        t.orientation = LinearLayout.VERTICAL; t.gravity = Gravity.CENTER
        t.background = bg(PANEL, LINE, R_CTRL)
        val g = TextView(a)
        g.text = glyph; g.textSize = 21f; g.setTextColor(G); g.gravity = Gravity.CENTER
        val l = TextView(a)
        l.text = label; l.textSize = 10.5f; l.setTextColor(TXT); l.gravity = Gravity.CENTER
        l.maxLines = 1; l.ellipsize = TextUtils.TruncateAt.END; l.typeface = Skin.tf
        t.addView(g); t.addView(l)
        t.setOnClickListener { v -> hap(v); click() }
        row.addView(t, LinearLayout.LayoutParams(0, dp(H_TILE4), 1f).apply { marginEnd = dp(GAP) })
    }

    /** Квадратная кнопка-значок для верхней панели. */
    fun iconBtn(row: LinearLayout, glyph: String, click: () -> Unit) {
        val tv = TextView(a)
        tv.text = glyph; tv.textSize = 16f; tv.gravity = Gravity.CENTER; tv.setTextColor(TXT); tv.typeface = Skin.tf
        tv.background = bg(PANEL, LINE, R_CTRL)
        tv.setOnClickListener { v -> hap(v); click() }
        row.addView(tv, LinearLayout.LayoutParams(dp(ICON), dp(ICON)).apply { marginEnd = dp(GAP) })
    }

    /** Круглая иконка с подписью снизу. */
    fun iconAction(row: LinearLayout, glyph: String, label: String, click: () -> Unit) {
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL; col.gravity = Gravity.CENTER
        val g = TextView(a)
        g.text = glyph; g.textSize = 22f; g.gravity = Gravity.CENTER; g.setTextColor(G)
        g.background = bg(PANEL, LINE, 28)
        val l = TextView(a)
        l.text = label; l.textSize = 11f; l.setTextColor(DIM); l.gravity = Gravity.CENTER
        l.maxLines = 1; l.ellipsize = TextUtils.TruncateAt.END
        col.addView(g, LinearLayout.LayoutParams(dp(56), dp(56)))
        col.addView(l, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(4) })
        col.setOnClickListener { v -> hap(v); click() }
        row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
    }

    /** Мелкая таблетка-переключатель в строке. */
    fun pill(row: LinearLayout, label: String, v0: Boolean, onChange: (Boolean) -> Unit) {
        val tv = TextView(a)
        var on = v0
        fun paintIt() {
            tv.background = bg(if (on) Skin.chipOn() else PANEL, if (on) G else LINE, R_CTRL)
            tv.setTextColor(if (on) TXT else DIM)
        }
        tv.text = label; tv.textSize = 13f; tv.gravity = Gravity.CENTER; tv.typeface = Skin.tf
        tv.maxLines = 1; tv.ellipsize = TextUtils.TruncateAt.END
        tv.setPadding(dp(14), 0, dp(14), 0)
        paintIt()
        tv.setOnClickListener { v -> hap(v); on = !on; paintIt(); onChange(on) }
        row.addView(tv, LinearLayout.LayoutParams(-2, dp(H_SMALL)).apply { marginEnd = dp(GAP) })
    }

    /** Акцентная таблетка — действие, а не переключатель. */
    fun action(row: LinearLayout, label: String, click: () -> Unit) {
        val tv = TextView(a)
        tv.text = label; tv.textSize = 13f; tv.gravity = Gravity.CENTER; tv.typeface = Skin.tf
        tv.maxLines = 1; tv.ellipsize = TextUtils.TruncateAt.END
        tv.setTextColor(ON); tv.setPadding(dp(14), 0, dp(14), 0)
        tv.background = bg(G, G, R_CTRL)
        tv.setOnClickListener { v -> hap(v); click() }
        row.addView(tv, LinearLayout.LayoutParams(-2, dp(H_SMALL)).apply { marginEnd = dp(GAP) })
    }

    // ---------- чипы ----------
    /**
     * Раскладка чипов с переносом строк и шириной по тексту.
     * Раньше чипы делились поровну и подписи вида «Случайный» рвались по слогам — теперь вес чипа
     * пропорционален длине подписи, поэтому текст всегда влезает.
     */
    private fun chipRows(c: LinearLayout, labels: List<String>, sp: Float,
                         onTap: (Int, TextView) -> Unit): List<TextView> {
        val views = ArrayList<TextView>(labels.size)
        val avail = contentWidth().coerceAtLeast(dp(150))
        val minW = dp(52)
        val natural = labels.map { (textW(it, sp) + dp(22)).coerceAtLeast(minW) }
        var i = 0
        while (i < labels.size) {
            val idxs = ArrayList<Int>()
            var sum = 0
            while (i + idxs.size < labels.size) {
                val w = natural[i + idxs.size]
                if (idxs.isNotEmpty() && sum + w > avail) break
                sum += w
                idxs.add(i + idxs.size)
            }
            if (idxs.isEmpty()) idxs.add(i)
            val row = LinearLayout(a)
            for (k in idxs.indices) {
                val idx = idxs[k]
                val tv = TextView(a)
                tv.text = labels[idx]
                tv.gravity = Gravity.CENTER
                tv.typeface = Skin.tf
                tv.maxLines = 2
                tv.includeFontPadding = false
                val size = if (natural[idx] > avail) sp * avail / natural[idx].toFloat() else sp
                tv.setTextSize(size.coerceAtLeast(9f))
                tv.setPadding(dp(6), 0, dp(6), 0)
                tv.setOnClickListener { v -> hap(v); onTap(idx, tv) }
                views.add(tv)
                val lp = LinearLayout.LayoutParams(0, dp(H_CHIP), natural[idx].toFloat())
                if (k < idxs.size - 1) lp.marginEnd = dp(GAP)
                row.addView(tv, lp)
            }
            c.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(GAP) })
            i += idxs.size
        }
        return views
    }

    /** Одиночный выбор (радио). */
    fun chips(c: LinearLayout, labels: List<String>, sel: Int, onSel: (Int) -> Unit) {
        if (labels.isEmpty()) return
        val sp = when { labels.size >= 6 -> 11.5f; labels.size == 5 -> 12f; labels.size == 4 -> 13f; else -> 14.5f }
        var paintAll: (Int) -> Unit = {}
        val views = chipRows(c, labels, sp) { i, _ -> paintAll(i); onSel(i) }
        paintAll = { s ->
            for (j in views.indices) {
                val on = j == s
                views[j].background = bg(if (on) Skin.chipOn() else DARK, if (on) G else LINE, R_CHIP)
                views[j].setTextColor(if (on) TXT else DIM)
            }
        }
        paintAll(sel)
    }

    /**
     * Множественный выбор (галочки). isOn читает живое состояние набора,
     * поэтому достаточно менять набор в onToggle — перерисовка произойдёт сама.
     */
    fun chipsMulti(c: LinearLayout, labels: List<String>, isOn: (Int) -> Boolean, onToggle: (Int) -> Unit) {
        if (labels.isEmpty()) return
        val sp = when { labels.size >= 6 -> 11.5f; labels.size == 5 -> 12f; labels.size == 4 -> 13f; else -> 14.5f }
        var paintAll: () -> Unit = {}
        val views = chipRows(c, labels, sp) { i, _ -> onToggle(i); paintAll() }
        paintAll = {
            for (j in views.indices) {
                val on = isOn(j)
                views[j].background = bg(if (on) Skin.chipOn() else DARK, if (on) G else LINE, R_CHIP)
                views[j].setTextColor(if (on) TXT else DIM)
            }
        }
        paintAll()
    }

    // ---------- выпадающий список ----------
    /**
     * «Шрифты ▾» — строка, по нажатию открывается список столбиком в теме приложения.
     * Используется там, где вариантов много и чипы заняли бы пол-экрана.
     */
    fun select(c: LinearLayout, label: String, options: List<String>, sel: Int, onSel: (Int) -> Unit, enabled: Boolean = true) {
        val row = LinearLayout(a)
        row.gravity = Gravity.CENTER_VERTICAL
        row.background = bg(DARK, LINE, R_CTRL)
        row.setPadding(dp(14), 0, dp(12), 0)
        val t = TextView(a)
        t.text = label; t.setTextColor(if (enabled) TXT else DIM); t.textSize = 15f; t.typeface = Skin.tf
        row.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        val v = TextView(a)
        v.text = (options.getOrNull(sel) ?: "—") + "  ▾"
        v.setTextColor(if (enabled) G else DIM); v.textSize = 14f; v.typeface = Skin.tf
        v.maxLines = 1; v.ellipsize = TextUtils.TruncateAt.END; v.maxWidth = dp(190); v.gravity = Gravity.END
        row.addView(v, LinearLayout.LayoutParams(-2, -2))
        row.setOnClickListener { r ->
            if (!enabled) return@setOnClickListener
            hap(r)
            dialog().title(label)
                .items(null, options, sel) { i -> onSel(i) }
                .button("ОТМЕНА")
                .show()
        }
        c.addView(row, LinearLayout.LayoutParams(-1, dp(H_CHIP)).apply { bottomMargin = dp(GAP) })
    }

    // ---------- меню разделов ----------
    /** Меню с «жидким» индикатором, который плавно переезжает на выбранный пункт. */
    fun seg(c: LinearLayout, labels: List<String>, sel: Int, onSel: (Int) -> Unit) {
        val hs = HorizontalScrollView(a)
        hs.isHorizontalScrollBarEnabled = false
        val fl = FrameLayout(a)
        fl.background = bg(PANEL, LINE, R_CARD)
        fl.setPadding(dp(4), dp(4), dp(4), dp(4))
        val ind = View(a)
        ind.background = bg(G, G, R_CTRL)
        fl.addView(ind, FrameLayout.LayoutParams(dp(10), dp(H_SMALL)))
        val row = LinearLayout(a)
        fl.addView(row)
        hs.addView(fl)
        val tvs = ArrayList<TextView>()
        var anim: ValueAnimator? = null
        fun paintAll(s: Int) { for (i in tvs.indices) tvs[i].setTextColor(if (i == s) ON else TXT) }
        fun place(s: Int, animate: Boolean) {
            if (s !in tvs.indices) return
            val tv = tvs[s]
            val tx = tv.left.toFloat(); val tw = tv.width
            anim?.cancel()
            if (!animate || tw == 0) {
                ind.translationX = tx
                ind.layoutParams.width = tw
                ind.requestLayout()
                return
            }
            val x0 = ind.translationX; val w0 = ind.layoutParams.width
            anim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 320
                interpolator = OvershootInterpolator(0.9f)
                addUpdateListener {
                    val k = it.animatedValue as Float
                    ind.translationX = x0 + (tx - x0) * k
                    ind.layoutParams.width = (w0 + (tw - w0) * k).toInt().coerceAtLeast(dp(8))
                    ind.requestLayout()
                }
                start()
            }
        }
        for (i in labels.indices) {
            val tv = TextView(a)
            tv.text = labels[i]; tv.textSize = 14f; tv.gravity = Gravity.CENTER; tv.typeface = Skin.tf
            tv.maxLines = 1
            tv.setPadding(dp(16), 0, dp(16), 0)
            tv.setOnClickListener { v -> hap(v); paintAll(i); place(i, true); onSel(i) }
            tvs.add(tv)
            row.addView(tv, LinearLayout.LayoutParams(-2, dp(H_SMALL)))
        }
        paintAll(sel)
        fl.post { place(sel, false); hs.scrollTo(maxOf(0, tvs.getOrNull(sel)?.left?.minus(dp(60)) ?: 0), 0) }
        c.addView(hs, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
    }

    // ---------- цвета ----------
    fun swatches(c: LinearLayout, colors: IntArray, sel: Int, onSel: (Int) -> Unit) {
        val row = LinearLayout(a)
        val views = ArrayList<View>()
        fun paintAll(s: Int) {
            for (i in views.indices) {
                val g = GradientDrawable()
                g.setShape(GradientDrawable.OVAL)
                g.setColor(colors[i])
                g.setStroke(dp(if (i == s) 3 else 1), if (i == s) TXT else LINE)
                views[i].background = g
            }
        }
        for (i in colors.indices) {
            val v = View(a)
            v.setOnClickListener { x -> hap(x); paintAll(i); onSel(i) }
            views.add(v)
            row.addView(v, LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(8) })
        }
        paintAll(sel)
        c.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
    }

    // ---------- слайдер ----------
    fun slider(c: LinearLayout, label: String, lo: Float, hi: Float, v0: Float,
               fmt: (Float) -> String = { "%.1f×".format(it) }, onV: (Float) -> Unit) {
        c.addView(CapsuleSlider(a, this, label, lo, hi, v0, fmt, onV),
            LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(4) })
    }

    // ---------- переключатель ----------
    fun toggle(c: LinearLayout, label: String, v0: Boolean, onChange: (Boolean) -> Unit) {
        val row = LinearLayout(a)
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(4), 0, dp(4))
        val tv = TextView(a)
        tv.text = label; tv.setTextColor(TXT); tv.textSize = 15f
        tv.maxLines = 2; tv.includeFontPadding = false
        val pillTv = TextView(a)
        pillTv.gravity = Gravity.CENTER; pillTv.textSize = 12f; pillTv.typeface = Skin.tf
        var on = v0
        fun paintPill() {
            pillTv.text = if (on) "ВКЛ" else "ВЫКЛ"
            pillTv.setTextColor(if (on) ON else DIM)
            pillTv.background = bg(if (on) G else DARK, if (on) G else LINE, R_CHIP)
        }
        paintPill()
        row.setOnClickListener { v -> hap(v); on = !on; paintPill(); onChange(on) }
        row.addView(tv, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(pillTv, LinearLayout.LayoutParams(dp(62), dp(32)).apply { marginStart = dp(8) })
        c.addView(row)
    }

    // ---------- поля и диалоги ----------
    private fun editText(hint: String, initial: String): EditText {
        val et = EditText(a)
        et.hint = hint
        et.setText(initial)
        et.setTextColor(TXT)
        et.setHintTextColor(DIM)
        et.textSize = 16f
        et.setSingleLine(true)
        et.includeFontPadding = false
        et.gravity = Gravity.CENTER_VERTICAL
        et.inputType = InputType.TYPE_CLASS_TEXT
        et.imeOptions = EditorInfo.IME_ACTION_DONE
        et.background = bg(DARK, LINE, R_CHIP)
        et.setPadding(dp(14), dp(12), dp(14), dp(12))
        return et
    }

    fun field(c: LinearLayout, hint: String, initial: String, onChange: (String) -> Unit) {
        val et = editText(hint, initial)
        et.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { onChange(s.toString()) }
            override fun beforeTextChanged(s: CharSequence?, st: Int, c1: Int, a1: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c1: Int) {}
        })
        c.addView(et, LinearLayout.LayoutParams(-1, dp(H_CTRL)).apply { bottomMargin = dp(8) })
    }

    /** Ввод строки. Раньше здесь был системный AlertDialog с подчёркнутым полем — теперь окно в теме. */
    fun prompt(title: String, hint: String, initial: String, ok: (String) -> Unit) {
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        val et = editText(hint, initial)
        box.addView(et, LinearLayout.LayoutParams(-1, dp(H_CTRL)))
        box.setPadding(dp(2), dp(6), dp(2), dp(2))
        val d = dialog().title(title).view(box)
            .button("ОТМЕНА")
            .button("ОК", true) { ok(et.text.toString().trim()) }
            .show()
        d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        et.requestFocus()
        et.post {
            try {
                val im = a.getSystemService(Activity.INPUT_METHOD_SERVICE) as InputMethodManager
                im.showSoftInput(et, 0)
            } catch (e: Exception) { }
        }
    }

    /** Окно выбора того, что применить из .poa: список галочек в теме приложения. */
    fun showPoa(poa: Formats.Poa, p: Prefs, done: () -> Unit) {
        val items = Formats.items(poa)
        val checked = BooleanArray(items.size) { true }
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        val rows = ArrayList<TextView>()
        fun paintRow(i: Int) {
            val tv = rows[i]
            val on = checked[i]
            tv.text = (if (on) "✓  " else "○  ") + items[i].second
            tv.setTextColor(if (on) TXT else DIM)
            tv.background = bg(if (on) Skin.chipOn() else DARK, if (on) G else LINE, R_CHIP)
        }
        for (i in items.indices) {
            val tv = TextView(a)
            tv.textSize = 14f; tv.typeface = Skin.tf
            tv.setPadding(dp(12), dp(12), dp(12), dp(12))
            tv.maxLines = 2
            rows.add(tv)
            tv.setOnClickListener { v ->
                hap(v); checked[i] = !checked[i]; paintRow(i)
            }
            paintRow(i)
            box.addView(tv, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(GAP) })
        }
        val head = TextView(a)
        head.text = poa.author + " · " + poa.category + (if (poa.signed) " · ✓ подпись" else " · без подписи")
        head.setTextColor(DIM); head.textSize = 13f
        head.setPadding(dp(2), 0, dp(2), dp(10))
        val wrap = LinearLayout(a)
        wrap.orientation = LinearLayout.VERTICAL
        wrap.addView(head)
        wrap.addView(box)
        dialog().title(poa.name).view(wrap)
            .button("ОТМЕНА")
            .button("ПРИМЕНИТЬ", true) {
                val keys = HashSet<String>()
                for (k in items.indices) if (checked[k]) keys.add(items[k].first)
                p.saveBackup()
                Formats.applyPoa(p, a, poa, keys)
                toast("Применено")
                done()
            }
            .show()
    }

    /** Поиск с неоновой обводкой. */
    fun search(c: LinearLayout, hint: String, onChange: (String) -> Unit) {
        c.addView(NeonSearch(a, this, hint, onChange),
            LinearLayout.LayoutParams(-1, dp(H_CHIP)).apply { bottomMargin = dp(8) })
    }

    fun dialog(): ThemedDialog = ThemedDialog(a, this)

    /** Последовательное появление блоков страницы. */
    fun stagger(parent: LinearLayout) {
        val n = minOf(parent.childCount, 14)
        for (i in 0 until n) {
            val v = parent.getChildAt(i)
            v.alpha = 0f
            v.translationY = dp(18).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(i * 40L).setDuration(280).start()
        }
    }
}