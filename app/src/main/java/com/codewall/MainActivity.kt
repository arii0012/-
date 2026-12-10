package com.codewall
import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.SharedPreferences
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.*
import java.io.ByteArrayOutputStream
import java.time.LocalDate

class MainActivity : Activity() {
    private lateinit var p: Prefs
    private lateinit var r: Renderer
    private lateinit var ui: Ui
    private lateinit var frame: FrameLayout
    private lateinit var content: LinearLayout
    private val navViews = ArrayList<TextView>()
    private var pv: PreviewView? = null
    private var tab = 0
    private var sub = 0
    private var tsub = 0
    private var wsub = 0
    private var editing = -1
    private var dest = 0
    private var fsub = 0
    private var pendingImg = -1
    private var genType = 2
    private var genN = 5
    private var genK = 45
    private var extDepth = 40
    private var started = false
    private var awaitingInstall = false
    private lateinit var dock: GlassDock
    private lateinit var overlay: InstallOverlay
    private lateinit var rootCol: LinearLayout
    private var navBar: LinearLayout? = null
    private var launchBtn: LaunchButton? = null
    private var presetSel = 0
    private var proOpen = false
    private fun dockItems() = listOf(
        Icons.HOME to Lang.home(), Icons.EDIT to Lang.canvas(), Icons.COLOR to Lang.style(), Icons.PAIR to Lang.pair(),
        Icons.WIDGET to Lang.widgets(), Icons.SCREEN to Lang.screen(), Icons.THEME to Lang.themes(), Icons.PROFILE to Lang.profile()
    )
    private lateinit var rootFrame: FrameLayout
    private lateinit var backdrop: ThemeBackdrop
    private var pendingBytes: ByteArray? = null
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, k -> if (k in Prefs.RELOAD_KEYS) r.reload() }

    @Suppress("DEPRECATION")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        p = Prefs(this); Lang.set(p.lang); Skin.load(p, this); r = Renderer(this, p); ui = Ui(this)
        if (b != null) { tab = b.getInt("tab"); sub = b.getInt("sub"); tsub = b.getInt("tsub") }
        window.statusBarColor = ui.BG; window.navigationBarColor = ui.BG
        if (Skin.isLight()) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        rootFrame = FrameLayout(this)
        rootFrame.setBackgroundColor(ui.BG)
        backdrop = ThemeBackdrop(this)
        backdrop.running = p.uiAnim
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        rootCol = root

        // верхняя панель: название, подсказка, быстрые настройки, применить
        val bar = LinearLayout(this)
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setPadding(ui.dp(14), ui.dp(8), ui.dp(8), ui.dp(2))
        val ttl = TextView(this)
        ttl.text = "PoiPaper"; ttl.setTextColor(ui.TXT); ttl.textSize = 18f; ttl.typeface = Typeface.create(Skin.tf, Typeface.BOLD); ttl.letterSpacing = 0.08f
        bar.addView(ttl, LinearLayout.LayoutParams(0, -2, 1f))
        ui.iconBtn(bar, Icons.HELP) { Tutorial.show(rootFrame, ui, p) { } }
        ui.iconBtn(bar, Icons.SETTINGS) { quickSheet() }
        ui.action(bar, Icons.APPLY + " Применить") { applyWallpaper() }
        root.addView(bar, LinearLayout.LayoutParams(-1, -2))

        frame = FrameLayout(this)
        root.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = LinearLayout(this)
        nav.setBackgroundColor(ui.PANEL)
        root.addView(nav, LinearLayout.LayoutParams(-1, ui.dp(60)))
        navBar = nav
        val items = listOf(Icons.HOME to Lang.home(), Icons.EDIT to Lang.canvas(), Icons.WIDGET to Lang.widgets(), Icons.THEME to Lang.themes(), Icons.PROFILE to Lang.profile())
        for (i in items.indices) {
            val tv = TextView(this)
            tv.text = items[i].first + "\n" + items[i].second
            tv.gravity = Gravity.CENTER; tv.textSize = 12f
            tv.setOnClickListener { ui.hap(tv); editing = -1; showTab(i) }
            navViews.add(tv)
            nav.addView(tv, LinearLayout.LayoutParams(0, -1, 1f))
        }
        rootFrame.addView(backdrop, FrameLayout.LayoutParams(-1, -1))
        rootFrame.addView(root, FrameLayout.LayoutParams(-1, -1))
        dock = GlassDock(this, ui, dockItems()) { i -> dockPick(i) }
        rootFrame.addView(dock, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL or Gravity.END))
        overlay = InstallOverlay(this, ui)
        rootFrame.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        applyDockPrefs()
        setContentView(rootFrame)
        // плавное появление после смены темы
        rootFrame.alpha = 0f
        rootFrame.animate().alpha(1f).setDuration(260).start()
        showTab(tab)
        if (!p.tutSeen) rootFrame.post { Tutorial.show(rootFrame, ui, p) { } }
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt("tab", tab); out.putInt("sub", sub); out.putInt("tsub", tsub)
    }

    private var lostAsked = false

    override fun onResume() {
        super.onResume()
        val waiting = awaitingInstall
        p.sp.registerOnSharedPreferenceChangeListener(listener)
        // открытие файла — один раз, иначе зациклится при каждом onResume
        if (intent?.getBooleanExtra("poi_file_done", false) != true) {
            handleIncomingFile(intent)
            intent?.putExtra("poi_file_done", true)
        }

        r.reload()
        pv?.invalidate()
        backdrop.running = p.uiAnim
        backdrop.invalidate()
        if (awaitingInstall) {
            awaitingInstall = false
            waitInstall(0)
        } else if (started && (tab == 0)) showTab(0)
        started = true
        if (!waiting && p.wpEnabled && !isActive() && !lostAsked) {
            lostAsked = true
            ui.dialog().title("Обои сбросились")
                .message("Система вернула стандартный фон. Вернуть живые обои PoiPaper?")
                .button("ПОЗЖЕ").button("ВЕРНУТЬ", true) { startInstall(p.applyTarget) }.show()
        }
    }

    override fun onPause() {
        backdrop.running = false
        p.sp.unregisterOnSharedPreferenceChangeListener(listener)
        super.onPause()
    }

    private fun showTab(i: Int) {
        tab = i
        r.setLocked(false, false)
        for (k in navViews.indices) {
            val on = k == i
            navViews[k].setTextColor(if (on) ui.G else ui.DIM)
            navViews[k].animate().scaleX(if (on) 1.06f else 1f).scaleY(if (on) 1.06f else 1f).setDuration(180).start()
        }
        frame.animate().cancel()
        frame.alpha = 0.92f
        frame.removeAllViews()
        val sv = ScrollView(this)
        sv.isVerticalScrollBarEnabled = false
        content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(16))
        sv.addView(content)
        pv = null
        if (i == 1) {
            val col = vbox()
            col.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), 0)
            frame.addView(col)
            previewCard(0.22f, col)
            col.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
        } else frame.addView(sv)
        when (i) { 0 -> pageHome(); 1 -> pageDesign(); 2 -> pageWidgets(); 3 -> pageThemes(); else -> pageProfile() }
        if (p.uiAnim) ui.stagger(content) else {
            for (j in 0 until content.childCount) {
                content.getChildAt(j).alpha = 1f
                content.getChildAt(j).translationY = 0f
            }
        }
        frame.animate().alpha(1f).setDuration(220)
            .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        dock.selected = dockIndex()
    }

    private fun previewCard(frac: Float, into: LinearLayout = content) {
        val dm = resources.displayMetrics
        val ph = (dm.heightPixels * frac).toInt()
        val pw = (ph * dm.widthPixels.toFloat() / dm.heightPixels).toInt()
        val v = PreviewView(this, r, p)
        v.swipeModel = (p.scene == 7 && tab == 1 && p.modelTouch)
        v.background = ui.bg(Color.BLACK, ui.LINE, 22)
        v.clipToOutline = true
        v.outlineProvider = ViewOutlineProvider.BACKGROUND
        pv = v
        val holder = LinearLayout(this)
        holder.gravity = Gravity.CENTER
        val pf = PhoneFrame(this, ui, false)
        pf.addView(v, FrameLayout.LayoutParams(pw, ph))
        holder.addView(pf, LinearLayout.LayoutParams(pw + ui.dp(12), ph + ui.dp(12)))
        into.addView(holder, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
        if (into === content && tab == 0) {
            val lab = TextView(this)
            val mf = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
            lab.text = "📱  " + (if (Build.MODEL.startsWith(mf, true)) Build.MODEL else mf + " " + Build.MODEL)
            lab.setTextColor(ui.DIM); lab.textSize = 12f; lab.gravity = Gravity.CENTER
            into.addView(lab, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) })
        }
    }

    private fun vbox(): LinearLayout { val a = LinearLayout(this); a.orientation = LinearLayout.VERTICAL; return a }
    private fun pct(v: Float) = "" + (v * 100).toInt() + "%"
    private fun spacer(c: LinearLayout, h: Int) { c.addView(View(this), LinearLayout.LayoutParams(-1, ui.dp(h))) }

    private fun flagOurs(flag: Int): Boolean = try {
        val wm = WallpaperManager.getInstance(this)
        if (Build.VERSION.SDK_INT >= 29) wm.getWallpaperInfo(flag)?.packageName == packageName else wm.wallpaperInfo?.packageName == packageName
    } catch (e: Throwable) { false }

    private fun homeOurs(): Boolean = flagOurs(WallpaperManager.FLAG_SYSTEM)

    /** Экран блокировки наш, если на нём стоят наши обои или он следует за рабочим столом, а там наши. */
    private fun lockOurs(): Boolean = try {
        flagOurs(WallpaperManager.FLAG_LOCK) || (homeOurs() && WallpaperManager.getInstance(this).getWallpaperId(WallpaperManager.FLAG_LOCK) < 0)
    } catch (e: Throwable) { false }

    private fun isActive(): Boolean = homeOurs() || lockOurs()

    private fun installWallpaper() {
        val cn = ComponentName(this, CodeWallpaperService::class.java)
        // 1) прямой выбор нашего сервиса
        try {
            val i = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
            i.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, cn)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i)
            return
        } catch (_: Exception) { }
        // 2) список живых обоев
        try {
            startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ui.toast("Выбери PoiPaper в списке")
            return
        } catch (_: Exception) { }
        // 3) общий выбор обоев
        try {
            startActivity(Intent(Intent.ACTION_SET_WALLPAPER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ui.toast("Обои → Живые → PoiPaper")
            return
        } catch (_: Exception) { }
        ui.dialog().title("Не удалось открыть установку")
            .message("Открой вручную: Настройки → Обои → Живые обои → PoiPaper")
            .button("Понятно", true).show()
    }

    /** Если обои уже установлены — обновляются мгновенно (без системных окон), иначе открывается системная установка. */
    private fun applyWallpaper() {
        p.wpEnabled = true
        p.stamp = System.currentTimeMillis()
        r.reload()
        if (isActive()) {
            Banner.show(rootFrame, ui, "Успешно обновлено и запущено!")
            ui.toast("Обои обновлены")
        } else {
            // всегда открываем системную установку на главный/оба
            chooseTargetAndInstall()
        }
    }

    /** Красивое окно выбора: на какой экран ставить обои. Показывается каждый раз при установке. */
    private fun chooseTargetAndInstall() {
        ui.dialog().title("Куда поставить обои?")
            .message("1) Выбери экран ниже\n2) В системном окне найди PoiPaper\n3) Нажми «Установить»\n\nXiaomi: могут спросить автозапуск\nSamsung: Обои и стиль → Живые")
            .items(listOf("📱", "🔒", "✨"), listOf("Главный экран", "Экран блокировки", "Оба экрана"), p.applyTarget) { i -> startInstall(i) }
            .button("Отмена").show()
    }

    private fun startInstall(target: Int) {
        p.applyTarget = target; p.wpEnabled = true
        WallpaperBackup.save(this, p)
        awaitingInstall = true
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 91)
        ui.toast("В системном окне выбери: " + arrayOf("Главный экран", "Экран блокировки", "Оба экрана")[target])
        if (target == 0) { installWallpaper(); return }
        // на второй экран ставим статичный кадр, чтобы он не остался пустым
        Thread {
            try {
                val wm = WallpaperManager.getInstance(this)
                if (target == 1) wm.setBitmap(renderBitmap(true), null, true, WallpaperManager.FLAG_LOCK)
                else wm.setBitmap(renderBitmap(false), null, true, WallpaperManager.FLAG_SYSTEM)
            } catch (e: Throwable) { CrashLog.add(this, "Кадр для второго экрана", e) }
            runOnUiThread { installWallpaper() }
        }.start()
    }

    private fun restorePrevious() {
        val live = WallpaperBackup.liveIntent(p)
        if (live != null) {
            try { startActivity(live); ui.toast("Возвращаю прежние живые обои") } catch (e: Exception) { ui.toast("Не удалось открыть выбор обоев") }
            return
        }
        if (WallpaperBackup.canRestore(this, p)) {
            Thread {
                val ok = WallpaperBackup.restoreStatic(this)
                runOnUiThread { ui.toast(if (ok) "Прежние обои возвращены" else "Не удалось вернуть обои") }
            }.start()
        } else {
            ui.toast("Прежние обои сохранить не удалось — выбери их в системном меню")
            try { startActivity(Intent(Intent.ACTION_SET_WALLPAPER)) } catch (e: Exception) { }
        }
    }

    private fun optimizeNow() {
        r.releaseMemory()
        val msg = PerformanceGuard.optimize(this)
        r.reload()
        ui.toast(msg)
    }

    private fun colorChanged(a: LinearLayout) { if (p.skin == Skin.CHAMELEON) recreate() else fillDesign(a) }

    private fun applySkin(i: Int) { p.skin = i; p.accentCustom = 0; recreate() }

    private fun showLog() {
        val head = "PoiPaper · Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ") · " + Build.MODEL
        val log = CrashLog.read(this).ifEmpty { "Ошибок нет." }
        val tv = TextView(this)
        tv.text = head + "\n\n" + log
        tv.setTextIsSelectable(true); tv.textSize = 11f; tv.typeface = Typeface.MONOSPACE
        tv.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12))
        val sv = ScrollView(this)
        sv.addView(tv)
        AlertDialog.Builder(this).setTitle("Журнал ошибок").setView(sv)
            .setPositiveButton("КОПИРОВАТЬ") { _, _ ->
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("PoiPaper log", tv.text))
                ui.toast("Скопировано")
            }
            .setNegativeButton("ОЧИСТИТЬ") { _, _ -> CrashLog.clear(this); ui.toast("Журнал очищен") }
            .setNeutralButton("Закрыть", null).show()
    }

    private fun resetAll() {
        AlertDialog.Builder(this).setTitle("Сбросить все настройки обоев?")
            .setMessage("Фигуры, сборки и оформление приложения останутся. Вернуть можно кнопкой «Откатить последний пак».")
            .setPositiveButton("СБРОСИТЬ") { _, _ ->
                val snap = p.snapshot(Prefs.SKIP)
                val author = p.author; val sk = p.skin; val ac = p.accentCustom; val co = p.corners; val sw = p.skinWithTheme
                val ph = p.prevLive; val ps = p.prevStatic
                p.sp.edit().clear().putString("backup", snap).putBoolean("skinV2", true).commit()
                p.author = author; p.skin = sk; p.accentCustom = ac; p.corners = co; p.skinWithTheme = sw
                p.prevLive = ph; p.prevStatic = ps
                r.reload()
                ui.toast("Настройки сброшены")
                recreate()
            }
            .setNegativeButton("Отмена", null).show()
    }

    // ================= ГЛАВНАЯ =================
    private fun dockPick(i: Int) {
        editing = -1
        when (i) {
            0 -> showTab(0)                 // главная
            1 -> { sub = 0; showTab(1) }    // вид
            2 -> { sub = 1; showTab(1) }    // цвет
            3 -> { sub = 2; showTab(1) }    // парные обои (вкладка Экран)
            4 -> showTab(2)                 // виджеты
            5 -> { sub = 2; showTab(1) }    // экран
            6 -> showTab(3)                 // темы
            else -> showTab(4)              // профиль
        }
    }

    private fun dockIndex(): Int = when (tab) {
        0 -> 0
        1 -> when (sub) { 0 -> 1; 1 -> 2; 2 -> 3; 3 -> 1; else -> 5 }
        2 -> 4
        3 -> 6
        else -> 7
    }

    private fun applyDockPrefs() {
        val bottom = p.dockSide == 2
        navBar?.visibility = if (bottom) View.VISIBLE else View.GONE
        dock.visibility = if (bottom) View.GONE else View.VISIBLE
        dock.side = if (p.dockSide == 1) 1 else 0
        dock.glass = p.dockGlass; dock.radius = p.dockRadius; dock.iconScale = p.dockIcon; dock.autoHide = p.dockAuto; dock.style = p.dockStyle
        (dock.layoutParams as FrameLayout.LayoutParams).gravity = Gravity.CENTER_VERTICAL or (if (p.dockSide == 1) Gravity.START else Gravity.END)
        dock.relayout()
        val pad = if (bottom) 0 else ui.dp((46 * p.dockIcon + 10).toInt())
        rootCol.setPadding(if (p.dockSide == 1) pad else 0, 0, if (p.dockSide == 0) pad else 0, 0)
        dock.selected = dockIndex()
    }

    private fun dockSettings(a: LinearLayout) {
        ui.section(a, "Меню навигации", true,
            "Стиль как в iPhone / Android / Windows или своё стекло. Снизу — нижняя панель.").let { c ->
            ui.note(c, "Стиль панели")
            twoRows(c, listOf(
                "Стекло", "iPhone", "Android", "Windows",
                "Мини", "Неон", "Капсула", "Плоский"
            ), p.dockStyle.coerceIn(0, 7)) { i ->
                p.dockStyle = i
                applyDockStyle(i)
                applyDockPrefs()
            }
            ui.note(c, "Положение")
            ui.chips(c, listOf("Справа", "Слева", "Снизу"), p.dockSide.coerceIn(0, 2)) { i ->
                p.dockSide = i; applyDockPrefs()
            }
            ui.slider(c, "матовость", 0f, 1f, p.dockGlass, { v -> pct(v) }) { v ->
                p.dockGlass = v; dock.glass = v; dock.invalidate()
            }
            ui.slider(c, "скругление", 0f, 1f, p.dockRadius, { v -> pct(v) }) { v ->
                p.dockRadius = v; dock.radius = v; dock.invalidate()
            }
            ui.slider(c, "размер значков", 0.8f, 1.4f, p.dockIcon, { v -> pct(v) }) { v ->
                p.dockIcon = v; applyDockPrefs()
            }
            ui.toggle(c, "Автоскрытие", p.dockAuto) { v ->
                p.dockAuto = v; dock.autoHide = v
            }
        }
    }

    private fun applyWeakMode(on: Boolean) {
        if (on) {
            p.quality = 0
            p.fps = 15
            p.density = 0.5f
            p.uiAnim = false
            p.hud = false
            p.postFx = 0
            p.ambientFx = 0
            p.glow = false
            p.shapeSpin = 0f
            p.modelSpin = 0f
            p.modelTumble = 0f
            p.touch = false
            p.musicReact = false
            try { PerformanceGuard.scale = 0.4f } catch (_: Exception) {}
            try { Thumbs.clear() } catch (_: Exception) {}
            backdrop.running = false
        } else {
            p.fps = maxOf(p.fps, 24)
            try { PerformanceGuard.scale = 0.75f } catch (_: Exception) {}
        }
        p.stamp = System.currentTimeMillis()
    }

    /** Пресеты вида боковой/нижней панели. */
    private fun applyDockStyle(i: Int) {
        when (i) {
            1 -> { // iPhone
                p.dockGlass = 0.75f; p.dockRadius = 1f; p.dockIcon = 1.05f
                p.dockSide = 2; p.dockAuto = false
            }
            2 -> { // Android
                p.dockGlass = 0.35f; p.dockRadius = 0.55f; p.dockIcon = 1f
                p.dockSide = 2; p.dockAuto = false
            }
            3 -> { // Windows
                p.dockGlass = 0.2f; p.dockRadius = 0.25f; p.dockIcon = 0.95f
                p.dockSide = 0; p.dockAuto = false
            }
            4 -> { // Mini
                p.dockGlass = 0.4f; p.dockRadius = 1f; p.dockIcon = 0.85f
                p.dockSide = 0; p.dockAuto = true
            }
            5 -> { // Neon
                p.dockGlass = 0.55f; p.dockRadius = 1f; p.dockIcon = 1.1f
                p.dockSide = 0; p.dockAuto = false
            }
            6 -> { // Capsule
                p.dockGlass = 0.65f; p.dockRadius = 1f; p.dockIcon = 1f
                p.dockSide = 1; p.dockAuto = false
            }
            7 -> { // Flat
                p.dockGlass = 0.05f; p.dockRadius = 0.3f; p.dockIcon = 1f
                p.dockSide = 0; p.dockAuto = false
            }
            else -> { /* стекло — ручные слайдеры */ }
        }
    }

    private fun waitInstall(n: Int) {
        if (n == 0) overlay.showWaiting("Проверяю установку…", "Это займёт секунду")
        if (isActive()) { overlay.showSuccess("Успешно! Обои запущены"); if (tab == 0) showTab(0); return }
        if (n >= 8) {
            overlay.showFail("Обои не установлены", "Нажми «Запустить» и в системном окне выбери «Установить».")
            if (tab == 0) showTab(0)
            return
        }
        rootFrame.postDelayed({ waitInstall(n + 1) }, 350)
    }

    private fun stopWallpaper() {
        ui.dialog().title("Убрать живые обои?")
            .message("Вернётся стандартный фон системы. Свои обои можно запустить снова кнопкой «Запустить».")
            .button("ОТМЕНА")
            .button("УБРАТЬ", true) {
                p.wpEnabled = false
                try { WallpaperManager.getInstance(this).clear() } catch (e: Throwable) { CrashLog.add(this, "Снятие обоев", e) }
                launchBtn?.setRunning(false, true)
                ui.toast("Живые обои убраны")
                if (tab == 0) showTab(0)
            }.show()
    }

    private fun stepsDialog(st: List<Pair<String, Boolean>>) {
        ui.dialog().title("Первые шаги")
            .message(st.joinToString("\n") { (if (it.second) "✓  " else "○  ") + it.first })
            .button("СКРЫТЬ") { p.tutHide = true; showTab(0) }
            .button("ОБУЧЕНИЕ", true) { Tutorial.show(rootFrame, ui, p) { } }.show()
    }

    private fun moreSheet() {
        val names = listOf("Куда поставить обои", "Обычные (статичные) обои", "Мои сборки", "Поделиться (.poa)", "Прошлые обои", "Оптимизировать сейчас", "Обучение")
        ui.dialog().title("Ещё").items(listOf("📍", "🖼", "★", "⇪", "↩", "⚡", "?"), names) { i ->
            when (i) {
                0 -> chooseTargetAndInstall()
                1 -> staticDialog()
                2 -> { tsub = 1; showTab(3) }
                3 -> exportPoa()
                4 -> restorePrevious()
                5 -> optimizeNow()
                else -> Tutorial.show(rootFrame, ui, p) { }
            }
        }.button("Закрыть").show()
    }

    private fun quickSheet() {
        val box = vbox()
        ui.toggle(box, "Рябь при касании", p.touch) { v -> p.touch = v }
        ui.toggle(box, "Параллакс при листании", p.parallax) { v -> p.parallax = v }
        ui.toggle(box, "Свечение", p.glow) { v -> p.glow = v }
        ui.toggle(box, "Радужный цвет", p.rainbow) { v -> p.rainbow = v }
        ui.toggle(box, "Ночью приглушать", p.night) { v -> p.night = v }
        ui.toggle(box, "Эко при низком заряде", p.saver) { v -> p.saver = v }
        ui.toggle(box, "Статика (один кадр)", p.static) { v -> p.static = v }
        ui.toggle(box, "Парные обои", p.pair) { v -> p.pair = v; r.setLocked(false, false) }
        ui.dialog().title("Быстрые настройки").view(box).button("ГОТОВО", true).show()
    }

    private fun pageHome() {
        val head = LinearLayout(this)
        head.gravity = Gravity.CENTER_VERTICAL
        val av = ElectricLogoView(this, ui.G)
        av.setOnClickListener { showTab(4) }
        head.addView(av, LinearLayout.LayoutParams(ui.dp(56), ui.dp(56)))
        val col = vbox()
        col.setPadding(ui.dp(8), 0, 0, 0)
        val act = isActive()
        val t1 = TextView(this)
        t1.text = if (act) "Обои запущены" else "Обои ещё не установлены"
        t1.setTextColor(ui.TXT); t1.textSize = 17f; t1.typeface = Typeface.DEFAULT_BOLD
        val t2 = TextView(this)
        t2.text = Formats.SCENES[p.scene] + (if (p.pair) "  ·  парные обои" else "")
        t2.setTextColor(if (act) ui.G else ui.DIM); t2.textSize = 12f
        col.addView(t1); col.addView(t2)
        head.addView(col)
        content.addView(head, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(4) })
        previewCard(0.44f)
        val lb = LaunchButton(this, ui) { running -> if (running) stopWallpaper() else applyWallpaper() }
        lb.setRunning(act, false)
        launchBtn = lb
        content.addView(lb, LinearLayout.LayoutParams(-1, ui.dp(58)).apply { topMargin = ui.dp(4); bottomMargin = ui.dp(12) })
        val st = Tutorial.steps(p, act, Widgets.load(p).size)
        val done = st.count { it.second }
        if (!p.tutHide && done < st.size) {
            val chip = TextView(this)
            chip.text = "Первые шаги  $done / ${st.size}   ›"
            chip.textSize = 13f; chip.setTextColor(ui.G); chip.gravity = Gravity.CENTER
            chip.background = ui.bg(ui.PANEL, ui.LINE, 18)
            chip.setPadding(0, ui.dp(10), 0, ui.dp(10))
            chip.setOnClickListener { ui.hap(chip); stepsDialog(st) }
            content.addView(chip, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(12) })
        }
        // Пресеты одного тапа
        ui.section(content, "Пресеты", true, "Один тап — готовый вид обоев.").let { c ->
            val names = QuickPresets.ALL.map { it.emoji + " " + it.title }
            twoRows(c, names, -1) { i ->
                QuickPresets.apply(p, i)
                r.reload(); pv?.invalidate()
                ui.toast(QuickPresets.ALL[i].title)
            }
        }
        val r1 = LinearLayout(this)
        ui.iconAction(r1, Icons.SURPRISE, "Удиви") { surprise() }
        ui.iconAction(r1, Icons.ASSIST, "Помощник") { assistDialog() }
        ui.iconAction(r1, Icons.FRAME, "Кадр") { saveFrame() }
        ui.iconAction(r1, Icons.MORE, "Ещё") { moreSheet() }
        content.addView(r1, LinearLayout.LayoutParams(-1, -2))
        ui.note(content, "Пресет → Цвет → Поставить обои.")
        ui.section(content, "Производительность", true,
            "Если тормозит — включи «Слабый телефон». Можно выключить когда понадобится красота.").let { c ->
            ui.toggle(c, "Слабый телефон / без лагов", p.weakMode) { v ->
                p.weakMode = v
                applyWeakMode(v)
                r.reload(); ui.toast(if (v) "Режим экономии" else "Обычный режим")
                showTab(0)
            }
            ui.chips(c, listOf("Ещё легче", "Баланс", "Красиво"), when {
                p.weakMode -> 0; p.quality >= 2 -> 2; else -> 1
            }) { i ->
                when (i) {
                    0 -> { p.weakMode = true; applyWeakMode(true) }
                    1 -> { p.weakMode = false; p.quality = 1; p.fps = 30; p.density = 0.85f; p.postFx = 0; p.ambientFx = 0 }
                    else -> { p.weakMode = false; p.quality = 2; p.fps = 45; p.density = 1f }
                }
                r.reload(); showTab(0)
            }
        }
        ui.section(content, "Быстрый доступ", true).let { c ->
            ui.chips(c, listOf("Пары", "Герои", "Эффекты", "Шрифт", "Меню"), -1) { i ->
                when (i) {
                    0 -> { sub = 2; showTab(1) }
                    1 -> { sub = 3; showTab(1) }
                    2 -> { sub = 1; showTab(1) }
                    3 -> { tsub = 2; showTab(3) }
                    else -> { sub = 2; showTab(1); /* dock settings via screen */ ui.toast("Экран → прокрути до жестов / панель в Темы") }
                }
            }
        }
        if (!p.onboardingDone) content.post { showOnboarding() }
    }

    private fun showOnboarding() {
        val steps = listOf(
            "1/3 Сцена" to "На главной выбери пресет или открой Дизайн → Вид.",
            "2/3 Цвет" to "Вкладка Цвет: сфера, радуга, вращение.",
            "3/3 Поставить" to "Нажми «Применить» / Запустить и в системном окне — Установить."
        )
        var i = 0
        fun show() {
            val (title, msg) = steps[i]
            ui.dialog().title(title).message(msg)
                .button(if (i < steps.lastIndex) "Далее" else "Готово", true) {
                    if (i < steps.lastIndex) { i++; show() }
                    else { p.onboardingDone = true }
                }
                .button("Пропустить") { p.onboardingDone = true }
                .show()
        }
        show()
    }

    private fun assistDialog() {
        AiClient.ensureDefaultKey(p)
        val input = android.widget.EditText(this)
        input.hint = "например: красно-зелёная дыра которая крутится"
        input.setSingleLine(false)
        input.minLines = 2
        input.setTextColor(ui.TXT)
        input.setHintTextColor(ui.DIM)
        input.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12))
        val wrap = LinearLayout(this)
        wrap.orientation = LinearLayout.VERTICAL
        wrap.setPadding(ui.dp(8), 0, ui.dp(8), 0)
        wrap.addView(input)
        val note = TextView(this)
        note.text = "Напиши, что хочешь на обоях. Примеры: " + Assist.EXAMPLES.take(3).joinToString(" · ")
        note.setTextColor(ui.DIM)
        note.textSize = 12f
        note.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), 0)
        wrap.addView(note)
        AlertDialog.Builder(this)
            .setTitle("Помощник обоев")
            .setView(wrap)
            .setPositiveButton("Сделать") { _, _ ->
                val q = input.text?.toString()?.trim().orEmpty()
                if (q.isEmpty()) { ui.toast("Напиши, что хочешь"); return@setPositiveButton }
                // сначала локальные правила (мгновенно и без сети)
                val local = Assist.apply(p, q)
                if (local.ok) {
                    ui.toast(local.msg)
                    r.reload(); pv?.invalidate(); showTab(0)
                    return@setPositiveButton
                }
                if (!p.aiEnabled) {
                    ui.toast(local.msg)
                    return@setPositiveButton
                }
                ui.toast("Спрашиваю нейросеть…")
                Thread {
                    val reply = AiClient.ask(p, q)
                    val cmd = if (reply.ok && reply.command.isNotBlank()) reply.command else q
                    val res = Assist.apply(p, cmd)
                    runOnUiThread {
                        if (reply.ok) ui.toast(reply.text.take(80))
                        else ui.toast("AI недоступен — " + reply.text.take(40))
                        ui.toast(res.msg)
                        if (res.ok) { r.reload(); pv?.invalidate(); showTab(0) }
                    }
                }.start()
            }
            .setNeutralButton("Только локально") { _, _ ->
                val res = Assist.apply(p, input.text?.toString() ?: "")
                ui.toast(res.msg)
                if (res.ok) { r.reload(); pv?.invalidate(); showTab(0) }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun surprise() {
        val t = Themes.ALL.random()
        val changed = Themes.apply(p, t)
        if (Math.random() < 0.5) p.colorInt = (Prefs.PALETTE + Prefs.PALETTE2).random()
        p.speed = 0.7f + Math.random().toFloat()
        ui.toast("✦ " + t.name)
        if (changed) recreate() else showTab(tab)
    }

    private fun renderBitmap(locked: Boolean): Bitmap {
        val dm = resources.displayMetrics
        val bmp = Bitmap.createBitmap(dm.widthPixels, dm.heightPixels, Bitmap.Config.ARGB_8888)
        val rr = Renderer(this, p)
        rr.reload()
        rr.setLocked(locked, false)
        rr.render(Canvas(bmp), bmp.width.toFloat(), bmp.height.toFloat(), p.staticT)
        return bmp
    }

    private fun saveFrame() {
        ui.toast("Рисую кадр…")
        Thread {
            try {
                val bo = ByteArrayOutputStream()
                renderBitmap(false).compress(Bitmap.CompressFormat.PNG, 100, bo)
                pendingBytes = bo.toByteArray()
                runOnUiThread { createDoc("poipaper.png", "image/png") }
            } catch (e: Throwable) {
                CrashLog.add(this, "Сохранение кадра", e)
                runOnUiThread { ui.toast("Не хватило памяти. Нажми «Оптимизировать» и повтори.") }
            }
        }.start()
    }

    /** Серия кадров в ZIP (заготовка под GIF/MP4 через ffmpeg). */
    private fun exportAnimZip() {
        val opts = arrayOf(
            "Быстро · 16 кадров · 10 fps · 40%",
            "Обычное · 24 кадра · 12 fps · 50%",
            "Качественно · 36 кадров · 15 fps · 60%",
            "Макс · 48 кадров · 20 fps · 70%"
        )
        val counts = intArrayOf(16, 24, 36, 48)
        val fpss = intArrayOf(10, 12, 15, 20)
        val scales = floatArrayOf(0.4f, 0.5f, 0.6f, 0.7f)
        AlertDialog.Builder(this)
            .setTitle("Экспорт анимации (ZIP)")
            .setItems(opts) { _, which ->
                val n = counts[which]; val f = fpss[which]; val sc = scales[which]
                ui.toast("Рисую $n кадров…")
                Thread {
                    try {
                        val res = FrameExport.exportZip(this, p, count = n, fps = f, scale = sc) { }
                        pendingBytes = res.file.readBytes()
                        runOnUiThread {
                            createDoc("poipaper_anim_${n}f.zip", "application/zip")
                            ui.toast("Готово: ${res.frames} кадров · ${res.msPerFrame} мс/кадр")
                        }
                    } catch (e: Throwable) {
                        CrashLog.add(this, "Экспорт анимации", e)
                        runOnUiThread { ui.toast("Не удалось: " + (e.message ?: "память")) }
                    }
                }.start()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun exportAnimMp4() {
        val opts = arrayOf(
            "Быстро · 16 кадров · 10 fps",
            "Обычное · 24 кадра · 12 fps",
            "Качественно · 36 кадров · 15 fps"
        )
        val counts = intArrayOf(16, 24, 36)
        val fpss = intArrayOf(10, 12, 15)
        val scales = floatArrayOf(0.4f, 0.45f, 0.55f)
        AlertDialog.Builder(this)
            .setTitle("Экспорт MP4")
            .setItems(opts) { _, which ->
                val n = counts[which]; val f = fpss[which]; val sc = scales[which]
                ui.toast("Кодирую MP4 ($n кадров)…")
                Thread {
                    try {
                        val res = Mp4Export.export(this, p, count = n, fps = f, scale = sc) { }
                        pendingBytes = res.file.readBytes()
                        runOnUiThread {
                            createDoc("poipaper_${n}f.mp4", "video/mp4")
                            ui.toast("MP4 готов · ${res.width}×${res.height} · ${res.fps} fps")
                        }
                    } catch (e: Throwable) {
                        CrashLog.add(this, "Экспорт MP4", e)
                        runOnUiThread { ui.toast("MP4: " + (e.message ?: "ошибка кодека — попробуй ZIP")) }
                    }
                }.start()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun exportAnimGif() {
        val opts = arrayOf(
            "Быстро · 12 кадров · 8 fps",
            "Обычное · 16 кадров · 10 fps",
            "Больше · 24 кадра · 12 fps"
        )
        val counts = intArrayOf(12, 16, 24)
        val fpss = intArrayOf(8, 10, 12)
        AlertDialog.Builder(this)
            .setTitle("Экспорт GIF")
            .setItems(opts) { _, which ->
                val n = counts[which]; val f = fpss[which]
                ui.toast("Собираю GIF ($n кадров)…")
                Thread {
                    try {
                        val res = GifExport.export(this, p, count = n, fps = f) { }
                        pendingBytes = res.file.readBytes()
                        runOnUiThread {
                            createDoc("poipaper_${n}f.gif", "image/gif")
                            ui.toast("GIF готов · ${res.frames} кадров")
                        }
                    } catch (e: Throwable) {
                        CrashLog.add(this, "Экспорт GIF", e)
                        runOnUiThread { ui.toast("GIF: " + (e.message ?: "ошибка")) }
                    }
                }.start()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    /** Обычные (не живые) обои из текущего вида. Для экрана блокировки берётся состояние «блокировка» парных обоев. */
    private fun staticDialog() {
        AlertDialog.Builder(this).setTitle("Поставить как обычные обои")
            .setItems(arrayOf("Рабочий стол", "Экран блокировки", "Оба экрана")) { _, which -> setStatic(which) }.show()
    }

    private fun setStatic(which: Int) {
        ui.toast("Рисую обои…")
        Thread {
            val ok = try {
                val wm = WallpaperManager.getInstance(this)
                if (which == 0 || which == 2) wm.setBitmap(renderBitmap(false), null, true, WallpaperManager.FLAG_SYSTEM)
                if (which == 1 || which == 2) wm.setBitmap(renderBitmap(true), null, true, WallpaperManager.FLAG_LOCK)
                true
            } catch (e: Throwable) { CrashLog.add(this, "Обычные обои", e); false }
            runOnUiThread { ui.toast(if (ok) "Обои поставлены" else "Не удалось поставить обои") }
        }.start()
    }

    // ================= ДИЗАЙН =================
    private var heroUniverse = 0
    private var heroStyle = 0

    private fun pageDesign() {
        if (sub > 3) sub = 0
        val a = vbox()
        // Простые вкладки: что рисуем / как выглядит / экран / герои
        ui.seg(content, listOf("Вид", "Цвет", "Экран", "Герои"), sub) { i -> sub = i; dock.selected = dockIndex(); fillDesign(a) }
        content.addView(a)
        fillDesign(a)
    }

    private fun fillDesign(a: LinearLayout) {
        a.removeAllViews()
        r.setLocked(false, false)
        when (sub) {
            0 -> {
                dsSceneSimple(a)
                if (p.scene == 0 || (p.scene == 2 && p.target == 1)) {
                    dsFigures(a)
                    dsFine(a)
                }
                if (p.scene == 7) {
                    onScenePicked(7)
                    modelUi(a)
                }
                if (p.scene in 1..6) {
                    ui.section(a, "Параметры сцены").let {
                        ui.slider(it, "скорость", 0.3f, 2.5f, p.speed) { v -> p.speed = v }
                        if (p.scene != 7) ui.slider(it, "плотность", 0.4f, 1.5f, p.density) { v -> p.density = v }
                    }
                }
            }
            1 -> {
                dsColor(a)
                dsSpinAndColors(a)
                dsMotion(a)
                dsFx(a)
                if (p.scene != 8) asciiUi(a)
                dsBrush(a)
            }
            2 -> {
                dsPair(a)   // парные обои — первым блоком
                dsPlace(a)
                dsLayers(a)
                dsNight(a)
                dsBattery(a)
                dsGestureSettings(a)
            }
            else -> dsCharacters(a)
        }
    }

    /** Настройки фигуры — отдельное окно, а не простыня вниз. */
    private fun showFigureSettings() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(8))
        dsFine(box)
        AlertDialog.Builder(this)
            .setTitle("Настройки фигуры")
            .setView(box)
            .setPositiveButton("Готово") { _, _ -> r.reload(); pv?.invalidate() }
            .show()
    }

    private fun dsBrushSheet() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(8))
        dsBrush(box)
        AlertDialog.Builder(this)
            .setTitle("Кисть / неон")
            .setView(box)
            .setPositiveButton("Готово", null)
            .show()
    }

    private fun dsLayers(a: LinearLayout) {
        ui.section(a, "Слои обоев", false, "Включай и выключай части картинки.").let { c ->
            ui.toggle(c, "Фон / сцена", p.layerBg) { v -> p.layerBg = v }
            ui.slider(c, "прозрачность фона", 0.2f, 1f, p.layerBgAlpha, { v -> pct(v) }) { v -> p.layerBgAlpha = v }
            ui.toggle(c, "Фигура / 3D", p.layerShape) { v -> p.layerShape = v }
            ui.slider(c, "прозрачность фигуры", 0.2f, 1f, p.layerShapeAlpha, { v -> pct(v) }) { v -> p.layerShapeAlpha = v }
            ui.toggle(c, "Виджеты", p.layerWidgets) { v -> p.layerWidgets = v }
            ui.toggle(c, "Кисть", p.layerBrush) { v -> p.layerBrush = v }
        }
    }

    private fun dsGestureSettings(a: LinearLayout) {
        ui.section(a, "Жесты на обоях", false,
            "Двойной тап — следующий пресет. Свайп — цвет. Долгое нажатие — пауза анимации.").let { c ->
            ui.toggle(c, "Двойной тап → пресет", p.gestDoublePreset) { v -> p.gestDoublePreset = v }
            ui.toggle(c, "Свайп → цвет", p.gestSwipeColor) { v -> p.gestSwipeColor = v }
            ui.toggle(c, "Долгое → пауза", p.gestLongPause) { v -> p.gestLongPause = v }
            ui.toggle(c, "Реакция на звук (микрофон)", p.musicReact) { v ->
                p.musicReact = v
                if (v) {
                    if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                        requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 92)
                    else ui.toast("Звук будет влиять на анимацию")
                } else try { MusicReact.stop() } catch (_: Exception) {}
            }
            if (p.musicReact) ui.slider(c, "сила реакции", 0.1f, 1f, p.musicStrength, { v -> pct(v) }) { v -> p.musicStrength = v }
        }
    }

    /** Один понятный список сцен вместо кучи секций. */
    private fun dsSceneSimple(a: LinearLayout) {
        ui.section(a, "Что на обоях", true,
            "Выбери тип. Космос, фигура, ASCII или своё фото.").let { c ->
            val names = listOf(
                "Фигура", "Дыра", "Планета", "Галактика",
                "Сердце", "Подарок", "Матрица", "3D", "ASCII",
                "Фото", "Видео"
            )
            // -1 = фото, -2 = видео
            val map = intArrayOf(0, 1, 4, 5, 3, 2, 6, 7, 8, -1, -2)
            val cur = when {
                p.mediaMode == 2 -> 10
                p.mediaMode == 1 -> 9
                p.scene == 0 -> 0
                p.scene == 1 -> 1
                p.scene == 4 -> 2
                p.scene == 5 -> 3
                p.scene == 3 -> 4
                p.scene == 2 -> 5
                p.scene == 6 -> 6
                p.scene == 7 -> 7
                p.scene == 8 && p.mediaMode == 0 -> 8
                else -> 0
            }
            twoRows(c, names, cur) { i ->
                when (val sc = map[i]) {
                    -1 -> {
                        p.mediaMode = 1
                        p.scene = 8
                        p.asciiOn = false
                        try {
                            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                            intent.addCategory(Intent.CATEGORY_OPENABLE)
                            intent.type = "image/*"
                            startActivityForResult(intent, 10)
                        } catch (_: Exception) { ui.toast("Не открыть галерею") }
                    }
                    -2 -> {
                        p.mediaMode = 2
                        p.scene = 8
                        p.asciiOn = false
                        try {
                            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                            intent.addCategory(Intent.CATEGORY_OPENABLE)
                            intent.type = "video/*"
                            startActivityForResult(intent, 12)
                        } catch (_: Exception) { ui.toast("Не открыть видео") }
                    }
                    else -> {
                        p.mediaMode = 0
                        p.scene = sc
                        if (sc != 8) p.asciiOn = false
                    }
                }
                p.tutSteps = p.tutSteps or 2
                fillDesign(a)
            }
        }
        ui.note(a, "Герои — вкладка «Герои». Парные обои — во вкладке «Экран».")
        if (p.mediaMode == 2) {
            ui.section(a, "Настройки видео", true).let { c ->
                ui.toggle(c, "Звук (если система позволит)", p.videoSound) { v -> p.videoSound = v }
                ui.toggle(c, "Зациклить", p.videoLoop) { v -> p.videoLoop = v }
                ui.slider(c, "макс. длина, сек", 5f, 25f, p.videoMaxSec.toFloat(), { v -> "" + v.toInt() }) { v -> p.videoMaxSec = v.toInt() }
                ui.note(c, "GIF: выбери файл .gif как видео — кадры тоже подхватятся.")
                ui.btn(c, "ВЫБРАТЬ ДРУГОЕ ВИДЕО / GIF", true) {
                    try {
                        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                        intent.addCategory(Intent.CATEGORY_OPENABLE)
                        intent.type = "*/*"
                        intent.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("video/*", "image/gif"))
                        startActivityForResult(intent, 12)
                    } catch (_: Exception) { ui.toast("Не открыть файлы") }
                }
            }
        }
        if (p.mediaMode == 1 || (p.scene == 8 && p.asciiImg.isNotEmpty())) {
            ui.section(a, "Своё фото", false).let { c ->
                ui.btn(c, "ВЫРЕЗАТЬ ФОН (ML Kit)", true) { runSelfieCut() }
                ui.note(c, "Нужны Google Play Services. Без них кнопка покажет ошибку.")
            }
        }
    }

    private fun dsCharacters(a: LinearLayout) {
        ui.section(a, "Вселенные", true,
            "Выбери тайтл → героя. Применяется цвет, свечение, скорость и стиль сцены. Это процедурные пресеты под атмосферу персонажа.").let { c ->
            twoRows(c, Characters.universeTitles(), heroUniverse.coerceIn(0, Characters.ALL.size - 1)) { i ->
                heroUniverse = i
                fillDesign(a)
            }
        }
        ui.section(a, "Стиль рендера").let { c ->
            ui.chips(c, Characters.STYLES, heroStyle.coerceIn(0, Characters.STYLES.lastIndex)) { i -> heroStyle = i }
            ui.toggle(c, "Показать в 3D", p.hero3d) { v -> p.hero3d = v }
        }
        ui.section(a, "Внешность героя", false, "Силуэт, аура и частицы — персонажи отличаются сильнее.").let { c ->
            ui.note(c, "Силуэт")
            ui.chips(c, listOf("Острый", "Мягкий", "Техно", "Поток"), p.heroSilhouette.coerceIn(0, 3)) { i -> p.heroSilhouette = i }
            ui.note(c, "Аура")
            ui.chips(c, listOf("Нет", "Свет", "Holo", "Неон"), p.heroAura.coerceIn(0, 3)) { i -> p.heroAura = i }
            ui.note(c, "Частицы")
            ui.chips(c, listOf("Мало", "Норм", "Много"), p.heroParticles.coerceIn(0, 2)) { i -> p.heroParticles = i }
        }
        val uni = Characters.ALL.getOrNull(heroUniverse) ?: return
        ui.section(a, uni.title + " · " + uni.subtitle).let { c ->
            for (h in uni.heroes) {
                val row = LinearLayout(this)
                row.orientation = LinearLayout.HORIZONTAL
                row.gravity = Gravity.CENTER_VERTICAL
                row.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10))
                row.background = ui.bg(ui.DARK, ui.LINE, 14)
                val dot = View(this)
                val g = GradientDrawable()
                g.shape = GradientDrawable.OVAL
                g.setColor(h.color)
                dot.background = g
                row.addView(dot, LinearLayout.LayoutParams(ui.dp(22), ui.dp(22)))
                val col = vbox()
                col.setPadding(ui.dp(10), 0, 0, 0)
                val t1 = TextView(this)
                t1.text = h.name
                t1.setTextColor(ui.TXT)
                t1.textSize = 15f
                t1.typeface = Typeface.DEFAULT_BOLD
                val t2 = TextView(this)
                t2.text = h.tag + "  ·  " + h.styleHint
                t2.setTextColor(ui.DIM)
                t2.textSize = 12f
                col.addView(t1)
                col.addView(t2)
                row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
                row.setOnClickListener {
                    ui.hap(row)
                    Characters.apply(p, h, heroStyle)
                    r.reload()
                    ui.toast(h.name)
                    pv?.invalidate()
                }
                c.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
            }
        }
    }

    private fun dsScene(a: LinearLayout) {
        // Группы сцен: Космос / Фигуры / ASCII+Герои / Стандарт / Остальное
        ui.section(a, "Космос", p.scene in listOf(1, 4, 5),
            "Чёрная дыра, планета и галактика — в одной ветке.").let { c ->
            ui.chips(c, listOf("Чёрная дыра", "Планета", "Галактика"),
                when (p.scene) { 1 -> 0; 4 -> 1; 5 -> 2; else -> -1 }) { i ->
                p.scene = listOf(1, 4, 5)[i]; p.tutSteps = p.tutSteps or 2; fillDesign(a)
            }
        }
        ui.section(a, "Код-фигура и эффекты", p.scene in listOf(0, 2, 3, 6, 7)).let { c ->
            ui.chips(c, listOf("Код-фигура", "Подарок", "Сердце", "Матрица", "3D"),
                when (p.scene) { 0 -> 0; 2 -> 1; 3 -> 2; 6 -> 3; 7 -> 4; else -> -1 }) { i ->
                p.scene = listOf(0, 2, 3, 6, 7)[i]; p.tutSteps = p.tutSteps or 2; fillDesign(a)
            }
        }
        ui.section(a, "ASCII / Герои", p.scene == 8,
            "ASCII-фото и пресеты персонажей (вкладка «Герои»).").let { c ->
            ui.chips(c, listOf("ASCII-фото", "Открыть героев"), if (p.scene == 8) 0 else -1) { i ->
                if (i == 0) { p.scene = 8; p.tutSteps = p.tutSteps or 2; fillDesign(a) }
                else { sub = 4; fillDesign(a) }
            }
        }
        ui.section(a, "Стандарт (фото/видео)", p.mediaMode > 0,
            "Обычные обои из своего фото. Видео как живые — в следующих обновлениях.").let { c ->
            ui.chips(c, listOf("Выкл", "Своё фото как обои"), p.mediaMode.coerceIn(0, 1)) { i ->
                p.mediaMode = i
                if (i == 1) {
                    p.scene = 8 // reuse ascii photo pipeline without forced ascii
                    p.asciiOn = false
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                    intent.addCategory(Intent.CATEGORY_OPENABLE)
                    intent.type = "image/*"
                    startActivityForResult(intent, 10)
                }
                fillDesign(a)
            }
            ui.note(c, "Фото: тот же импорт, что ASCII-фото. Для «просто картинки» выключи ASCII-фильтр в стиле.")
        }
        // старая сетка миниатюр тоже доступна
        ui.section(a, "Все сцены (миниатюры)", false).let { c ->
            Gallery.scenes(this, ui, c, p) { p.tutSteps = p.tutSteps or 2; fillDesign(a) }
        }
        if (p.scene == 0) return
        ui.section(a, "Скорость и параметры").let {
            ui.slider(it, "скорость", 0.3f, 2.5f, p.speed) { v -> p.speed = v }
            if (p.scene != 7 && p.scene != 8) ui.slider(it, "плотность частиц", 0.4f, 1.5f, p.density) { v -> p.density = v }
            if (p.scene == 2) ui.field(it, "Надпись на сердце мишки", p.label) { s -> p.label = s.take(14) }
            if (p.scene == 3) {
                ui.field(it, "Слова через запятую", p.words) { s -> p.words = s.take(200) }
                ui.field(it, "Письмо (печатается внизу)", p.message) { s -> p.message = s.take(120) }
            }
        }
    }

    // ----- 3D-модели -----
    private fun pickModelFile() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE); i.type = "*/*"
        startActivityForResult(i, 8)
    }

    private fun pickReliefPhoto() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE); i.type = "image/*"
        startActivityForResult(i, 11)
    }

    private fun handleReliefPick(uri: Uri) {
        Thread {
            try {
                val name = ImageStore.save(this, uri)
                runOnUiThread {
                    p.reliefImg = name; p.modelId = "p:photo"; p.scene = 7; p.stamp = System.currentTimeMillis()
                    ui.toast("Фото превращено в 3D")
                    showTab(tab)
                }
            } catch (e: ModelException) {
                runOnUiThread { ui.toast(e.message ?: "Не удалось открыть фото") }
            } catch (e: Throwable) {
                CrashLog.add(this, "Импорт фото для 3D", e)
                runOnUiThread { ui.toast("Не удалось открыть фото") }
            }
        }.start()
    }

    private fun pickExtrude(a: LinearLayout) {
        val names = ArrayList<String>(); val ids = ArrayList<String>()
        for (i in Shapes.NAMES.indices) { names.add(Shapes.NAMES[i]); ids.add("b:$i") }
        for (pr in ShapeGen.PRESETS) { names.add(pr.first); ids.add("g:" + pr.second) }
        for (f in Shapes.list(this)) { names.add("★ " + f.second); ids.add(f.first) }
        ui.dialog().title("Какую фигуру выдавить в 3D?").items(null, names) { k ->
            p.modelId = "x:" + ids[k] + "|" + extDepth
            p.scene = 7
            fillDesign(a)
        }.button("Отмена").show()
    }

    private fun modelUi(a: LinearLayout) {
        val cur = if (p.modelId.startsWith("m:")) (p.modelId.substring(2).toIntOrNull() ?: -1) else -1
        ui.section(a, Lang.t("model_3d"), true,
            "Выбери встроенную модель, загрузи свою (.obj, .stl, .glb, .svg) по ссылке или из файла, либо выдави в 3D любую фигуру. Крути модель пальцем в предпросмотре и на обоях. Наклон телефона тоже вращает её.").let { c ->
            twoRows(c, Mesh.BUILTIN_NAMES, cur) { i -> p.modelId = "m:$i"; p.stamp = System.currentTimeMillis(); r.reload(); fillDesign(a) }
            ui.btn(c, Lang.t("load_url").uppercase() + " (URL)", true) { ModelImport(this, ui, p) { fillDesign(a) }.askUrl() }
            ui.btn(c, Lang.t("pick_file").uppercase() + " (.obj .stl .glb .svg)", false) { pickModelFile() }
        }
        ui.section(a, Lang.t("photo_3d"), false,
            "Фото превращается в объёмную поверхность: светлые места выше, тёмные ниже, а цвета фото переходят в цвета граней. Можно натянуть рельеф на плоскость, шар или цилиндр. Попробуй стили «Каркас», «Голограмма» и радугу.").let { c ->
            ui.btn(c, if (p.reliefImg.isEmpty()) Lang.t("pick_photo").uppercase() else Lang.t("pick_other_photo").uppercase(), true) { pickReliefPhoto() }
            if (p.reliefImg.isNotEmpty()) {
                ui.btn(c, "ПОКАЗАТЬ ЭТО ФОТО КАК 3D", false) { p.modelId = "p:photo"; p.scene = 7; p.stamp = System.currentTimeMillis(); fillDesign(a) }
                ui.note(c, "Форма")
                ui.chips(c, listOf("Плоскость", "Шар", "Цилиндр"), p.reliefMode) { i -> p.reliefMode = i }
                ui.slider(c, "высота рельефа", 0f, 1.2f, p.reliefDepth, { v -> pct(v) }) { v -> p.reliefDepth = v }
                ui.slider(c, "детальность", 16f, 64f, p.reliefGrid.toFloat(), { v -> "" + v.toInt() }) { v -> p.reliefGrid = v.toInt() }
                ui.slider(c, "сглаживание", 0f, 5f, p.reliefSmooth.toFloat(), { v -> "" + v.toInt() }) { v -> p.reliefSmooth = v.toInt() }
                ui.toggle(c, "Инвертировать высоту", p.reliefInvert) { v -> p.reliefInvert = v }
                ui.toggle(c, "Цвета из фото", p.reliefColor) { v -> p.reliefColor = v }
            }
        }
        ui.section(a, "Из фигуры (выдавливание)", false,
            "Любая фигура (классическая, новая, из конструктора, «Мои фигуры») превращается в объёмную модель. Глубина задаёт толщину. Попробуй стиль «Пиксели».").let { c ->
            ui.slider(c, "глубина", 10f, 100f, extDepth.toFloat(), { v -> "" + v.toInt() + "%" }) { v -> extDepth = v.toInt() }
            ui.btn(c, "ВЫБРАТЬ ФИГУРУ И ВЫДАВИТЬ", true) { pickExtrude(a) }
        }
        val mine = ModelStore.list(this)
        if (mine.isNotEmpty()) ui.section(a, "Мои модели", false).let { c ->
            for (f in mine) {
                val row = LinearLayout(this)
                row.gravity = Gravity.CENTER_VERTICAL
                val tv = TextView(this)
                tv.text = (if (p.modelId == f.first) "● " else "○ ") + f.second
                tv.setTextColor(if (p.modelId == f.first) ui.TXT else ui.DIM); tv.textSize = 15f
                tv.setOnClickListener { p.modelId = f.first; fillDesign(a) }
                row.addView(tv, LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(DeleteButton(this, ui) {
                    ModelStore.delete(this, f.first)
                    if (p.modelId == f.first) p.modelId = "m:0"
                    fillDesign(a)
                }, LinearLayout.LayoutParams(ui.dp(46), ui.dp(46)))
                c.addView(row, LinearLayout.LayoutParams(-1, ui.dp(44)))
            }
        }
        ui.section(a, "Качество 3D", true,
            "Низкое — мало треугольников, выше FPS. Ультра — детальнее, но тяжелее. Не Vulkan: рендер Canvas с LOD.").let { c ->
            ui.chips(c, listOf("Низкое", "Среднее", "Высокое", "Ультра"), p.quality.coerceIn(0, 3)) { i -> p.quality = i; r.reload(); fillDesign(a) }
        }
        ui.section(a, "Вид модели").let { c ->
            val styles = listOf(
                "Объём", "Каркас", "Голограмма", "X-Ray",
                "Стекло", "Глина", "Пиксели", "Точки",
                "Неон", "Комикс", "Матовая", "Металл"
            )
            for (s0 in 0 until styles.size step 4) {
                val part = styles.subList(s0, minOf(s0 + 4, styles.size))
                ui.chips(c, part, if (p.modelStyle in s0 until s0 + part.size) p.modelStyle - s0 else -1) { k ->
                    p.modelStyle = s0 + k; fillDesign(a)
                }
            }
            ui.note(c, "Цвет модели")
            twoRows(c, listOf("Цвет сцены", "Радуга: высота", "Радуга: нормаль", "Радуга: глубина", "Радуга: вокруг"), p.modelColor) { i -> p.modelColor = i; fillDesign(a) }
            if (p.modelColor != 0) {
                ui.slider(c, "насыщенность радуги", 0f, 1f, p.modelRbSat, { v -> pct(v) }) { v -> p.modelRbSat = v }
                ui.slider(c, "яркость радуги", 0.3f, 1f, p.modelRbBright, { v -> pct(v) }) { v -> p.modelRbBright = v }
                ui.slider(c, "скорость переливов", 0f, 4f, p.modelRbSpeed) { v -> p.modelRbSpeed = v }
                ui.slider(c, "размах (сколько цветов)", 0.2f, 3f, p.modelRbScale) { v -> p.modelRbScale = v }
            }
            ui.slider(c, "размер", 0.4f, 1.6f, p.modelScale, { v -> pct(v) }) { v -> p.modelScale = v }
            ui.slider(c, Lang.t("spin"), 0f, 3f, p.modelSpin) { v -> p.modelSpin = v }
            ui.slider(c, Lang.t("tumble"), 0f, 2f, p.modelTumble) { v -> p.modelTumble = v }
            ui.slider(c, "блеск", 0f, 1f, p.modelShine, { v -> pct(v) }) { v -> p.modelShine = v }
            ui.slider(c, "угол света", 0f, 6.28f, p.modelLight, { v -> "" + (v * 57.3f).toInt() + "°" }) { v -> p.modelLight = v }
            ui.toggle(c, Lang.t("drag_rotate"), p.modelTouch) { v -> p.modelTouch = v; pv?.swipeModel = (v && p.scene == 7 && tab == 1) }
            ui.toggle(c, Lang.t("gyro_rotate"), p.modelGyro) { v -> p.modelGyro = v }
            ui.chips(c, listOf("Оси: как есть", "Z вверх", "Вверх ногами"), p.modelAxis) { i -> p.modelAxis = i }
        }
    }

    private fun curId() = when (dest) { 1 -> p.shapeB; 2 -> p.giftShape; else -> p.shapeA }

    private fun setId(id: String) {
        when (dest) { 1 -> p.shapeB = id; 2 -> { p.giftShape = id; p.target = 1 }; else -> p.shapeA = id }
        p.stamp = System.currentTimeMillis()
    }

    private fun variantCard(a: LinearLayout, title: String, labels: List<String>, cur: Int, onPick: (Int) -> Unit, extra: ((LinearLayout) -> Unit)? = null) {
        ui.section(a, title).let { c ->
            var s = 0
            while (s < labels.size) {
                val part = labels.subList(s, minOf(s + 4, labels.size))
                val base = s
                ui.chips(c, part, if (cur in base until base + part.size) cur - base else -1) { k -> onPick(base + k); fillDesign(a) }
                s += 4
            }
            if (extra != null) extra(c)
        }
    }

    private fun dsFigures(a: LinearLayout) {
        when (p.scene) {
            0, 2 -> shapeUi(a)
            1 -> {
                val presets = listOf(Triple(0.42f, -0.75f, 18), Triple(0.25f, -0.3f, 26), Triple(0.12f, -0.1f, 22), Triple(1.1f, 0f, 14), Triple(0.6f, 1.2f, 10))
                var cur = -1
                for (i in presets.indices) if (presets[i].first == p.holeTilt && presets[i].second == p.holeRoll && presets[i].third == p.holeRings) cur = i
                variantCard(a, "Вид чёрной дыры", listOf("Классика", "Квазар", "Ребром", "Сверху", "Вихрь"), cur, { i ->
                    p.holeTilt = presets[i].first; p.holeRoll = presets[i].second; p.holeRings = presets[i].third
                })
            }
            3 -> variantCard(a, "Форма из слов", listOf("Сердце", "Шар", "Тор", "Спираль", "Звезда"), p.heartShape, { i -> p.heartShape = i })
            4 -> variantCard(a, "Планета", listOf("Океан", "Газовый", "Лава", "Лёд", "Сатурн", "Марс", "Луна", "Мой цвет"), p.planetStyle, { i ->
                p.planetStyle = i; if (i == 4) p.ring = true
            }) { c ->
                ui.toggle(c, "Кольцо", p.ring) { v -> p.ring = v }
                ui.toggle(c, "Луна", p.moon) { v -> p.moon = v }
            }
            5 -> variantCard(a, "Галактика", listOf("Спираль", "4 рукава", "Эллипс", "Кольцо", "Вихрь"), p.galVar, { i -> p.galVar = i })
            7 -> modelUi(a)
            8 -> { asciiPhotoUi(a); asciiUi(a) }
            else -> variantCard(a, "Символы дождя", listOf("Катакана", "Двоичный", "Латиница", "Сердечки", "Код"), p.mxVar, { i -> p.mxVar = i })
        }
    }

    private fun shapeUi(a: LinearLayout) {
        dest = if (p.scene == 2) 2 else if (dest == 2) 0 else dest
        ui.section(a, if (p.scene == 2) "Что появится из коробки" else "Фигура").let {
            if (p.scene == 2) ui.chips(it, listOf("Мишка", "Фигура из списка"), p.target) { i -> p.target = i; fillDesign(a) }
            else {
                ui.chips(it, listOf("Фигура 1", "Фигура 2"), dest) { i -> dest = i; fillDesign(a) }
                if (dest == 1 && p.shapeB.isNotEmpty()) ui.btn(it, "УБРАТЬ ФИГУРУ 2", false) { p.shapeB = ""; fillDesign(a) }
            }
            if (p.scene == 0 || p.target == 1) {
                // «Новые» влиты в «Классику»; отдельная вкладка — только конструктор
                if (fsub > 1) fsub = 0
                ui.seg(it, listOf("Классика", "Конструктор"), if (fsub > 0) 1 else 0) { i -> fsub = if (i == 0) 0 else 2; fillDesign(a) }
                when (fsub) {
                    0 -> {
                        flipGrid(it, a, Shapes.NAMES.mapIndexed { i, n -> n to "b:$i" }, "?")
                        ui.note(it, "Ещё фигуры")
                        flipGrid(it, a, ShapeGen.PRESETS.map { pr -> pr.first to ("g:" + pr.second) }, "✦")
                    }
                    else -> constructorUi(it, a)
                }
            }
        }
        if (p.scene == 2 && p.target == 0) return
        ui.section(a, "Мои фигуры").let {
            for (f in Shapes.list(this)) {
                val row = LinearLayout(this)
                row.gravity = Gravity.CENTER_VERTICAL
                val tv = TextView(this)
                tv.text = (if (curId() == f.first) "● " else "○ ") + f.second
                tv.setTextColor(if (curId() == f.first) ui.TXT else ui.DIM); tv.textSize = 15f
                tv.setOnClickListener { setId(f.first); fillDesign(a) }
                row.addView(tv, LinearLayout.LayoutParams(0, -2, 1f))
                ui.small(row, "ЭКСПОРТ") { exportPoi(f.first, f.second) }
                ui.small(row, "УДАЛИТЬ") {
                    Shapes.delete(this, f.first)
                    if (p.shapeA == f.first) p.shapeA = "b:0"
                    if (p.shapeB == f.first) p.shapeB = ""
                    if (p.giftShape == f.first) p.giftShape = "b:2"
                    fillDesign(a)
                }
                it.addView(row, LinearLayout.LayoutParams(-1, ui.dp(44)))
            }
            ui.btn(it, "ИЗ ФОТО (РЕДАКТОР)", true) {
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
                i.addCategory(Intent.CATEGORY_OPENABLE); i.type = "image/*"
                startActivityForResult(i, 1)
            }
            ui.btn(it, "ИЗ ТЕКСТА", false) {
                ui.prompt("Текст фигуры", "до 14 символов", "POI") { t -> if (t.isNotEmpty()) { setId("t:" + t.take(14)); fillDesign(a) } }
            }
        }
    }

    /** Карточки-«перевороты»: спереди только название, по нажатию карточка переворачивается и фигура применяется. */
    private fun flipGrid(c: LinearLayout, a: LinearLayout, all: List<Pair<String, String>>, glyph: String) {
        var query = ""
        val grid = vbox()
        fun fill() {
            grid.removeAllViews()
            val items = all.filter { query.isEmpty() || it.first.contains(query, true) }
            var i = 0
            while (i < items.size) {
                val row = LinearLayout(this)
                for (k in 0..2) {
                    if (i + k >= items.size) { row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f)); continue }
                    val item = items[i + k]
                    val card = FlipCard(this, ui, item.first, glyph, { Shapes.shapeBitmap(this, item.second) }, curId() == item.second)
                    card.setOnClickListener { ui.hap(card); setId(item.second); card.flip { fillDesign(a) } }
                    row.addView(card, LinearLayout.LayoutParams(0, ui.dp(92), 1f).apply { marginEnd = ui.dp(8); bottomMargin = ui.dp(8) })
                }
                grid.addView(row)
                i += 3
            }
        }
        ui.search(c, "Поиск по фигурам…") { q -> query = q.trim(); fill() }
        c.addView(grid)
        fill()
    }

    private fun applyGen() {
        val t = ShapeGen.TYPES[genType]
        setId("g:" + t.key + ":" + genN + ":" + genK)
    }

    private fun constructorUi(c: LinearLayout, a: LinearLayout) {
        val t = ShapeGen.TYPES[genType]
        ui.seg(c, ShapeGen.TYPES.map { it.name }, genType) { i ->
            genType = i
            val tt = ShapeGen.TYPES[i]
            genN = tt.pDef; genK = tt.kDef
            applyGen(); fillDesign(a)
        }
        if (t.hasN) ui.slider(c, t.pName, t.pMin.toFloat(), t.pMax.toFloat(), genN.toFloat(), { v -> "" + v.toInt() }) { v -> genN = v.toInt(); applyGen() }
        if (t.hasK) ui.slider(c, t.kName, t.kMin.toFloat(), t.kMax.toFloat(), genK.toFloat(), { v -> "" + v.toInt() }) { v -> genK = v.toInt(); applyGen() }
        ui.btn(c, "ПРИМЕНИТЬ ФИГУРУ", true) { applyGen(); fillDesign(a) }
        ui.btn(c, "СОХРАНИТЬ В «МОИ ФИГУРЫ»", false) {
            val spec = t.key + ":" + genN + ":" + genK
            ui.prompt("Название фигуры", "например: Моя звезда", ShapeGen.nameOf(spec)) { nm ->
                if (nm.isNotEmpty()) { Shapes.save(this, nm.take(24), ShapeGen.mask(spec)); fillDesign(a) }
            }
        }
    }

    private fun asciiUi(a: LinearLayout) {
        ui.section(a, "ASCII-режим", p.scene == 8,
            "Превращает картинку в символы. Работает с любой сценой (чёрная дыра, 3D, галактика). Для сложных сцен ставь 90–140 символов и качество «Высокое» — иначе появятся пиксели. Считает GPU.").let { c ->
            if (p.scene != 8) ui.toggle(c, "ASCII-фильтр для всей сцены", p.asciiOn) { v -> p.asciiOn = v }
            ui.slider(c, "символов в ширину", 40f, 160f, p.asciiCols.toFloat(), { v -> "" + v.toInt() }) { v -> p.asciiCols = v.toInt() }
            ui.note(c, "Набор символов")
            twoRows(c, AsciiFx.RAMP_NAMES, p.asciiRamp) { i -> p.asciiRamp = i }
            ui.note(c, "Качество картинки")
            ui.chips(c, listOf("Быстро", "Обычное", "Высокое"), p.asciiQuality) { i -> p.asciiQuality = i }
            ui.note(c, "Цвет символов")
            ui.chips(c, AsciiFx.MODES, p.asciiMode) { i -> p.asciiMode = i }
            ui.slider(c, "бегущая волна яркости", 0f, 1f, p.asciiScan, { v -> pct(v) }) { v -> p.asciiScan = v }
            ui.slider(c, "подложка под символами", 0f, 0.3f, p.asciiBg, { v -> pct(v) }) { v -> p.asciiBg = v }
            if (android.os.Build.VERSION.SDK_INT < 33) ui.note(c, "На Android ниже 13 работает упрощённая версия: символов меньше.")
        }
    }

    private fun asciiPhotoUi(a: LinearLayout) {
        ui.section(a, "ASCII-фото", true,
            "Выбери фото из галереи, и обои будут собраны из его символов. Анимация «Отъезд» повторяет эффект из роликов: камера медленно отъезжает, и текст складывается в картинку.").let { c ->
            ui.btn(c, "ВЫБРАТЬ ФОТО ИЗ ГАЛЕРЕИ", true) { pickAsciiImage() }
            ui.btn(c, "ДЕМО-КАРТИНКА (ГЛАЗ)", false) { p.asciiImg = ""; p.stamp = System.currentTimeMillis(); fillDesign(a) }
            ui.chips(c, listOf("Без анимации", "Дыхание", "Дрейф", "Отъезд"), p.asciiAnim) { i -> p.asciiAnim = i }
        }
    }

    private fun pickAsciiImage() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE); i.type = "image/*"
        startActivityForResult(i, 10)
    }

    private fun handleAsciiPick(uri: Uri) {
        Thread {
            try {
                val name = ImageStore.save(this, uri)
                runOnUiThread {
                    p.asciiImg = name
                    p.scene = 8
                    if (p.mediaMode != 1) p.mediaMode = 0
                    p.stamp = System.currentTimeMillis()
                    ui.toast("Фото добавлено")
                    showTab(tab)
                }
            } catch (e: ModelException) {
                runOnUiThread { ui.toast(e.message ?: "Не удалось открыть фото") }
            } catch (e: Throwable) {
                CrashLog.add(this, "Импорт ASCII-фото", e)
                runOnUiThread { ui.toast("Не удалось открыть фото") }
            }
        }.start()
    }

    private fun handleVideoPick(uri: Uri) {
        ui.toast("Копирую видео…")
        Thread {
            try {
                val name = VideoStore.save(this, uri)
                runOnUiThread {
                    p.mediaPath = name
                    p.mediaMode = 2
                    p.scene = 8
                    p.asciiOn = false
                    p.stamp = System.currentTimeMillis()
                    r.reload()
                    ui.toast("Видео готово · до 40 МБ")
                    showTab(tab)
                }
            } catch (e: ModelException) {
                runOnUiThread { ui.toast(e.message ?: "Видео не открылось") }
            } catch (e: Throwable) {
                CrashLog.add(this, "Импорт видео", e)
                runOnUiThread { ui.toast("Видео: ошибка") }
            }
        }.start()
    }

    private fun dsBrush(a: LinearLayout) {
        val n = try { val o = NeonBrush(); o.load(p.brushJson); o.strokes.size } catch (e: Exception) { 0 }
        ui.section(a, "Неоновая кисть").let { c ->
            ui.btn(c, "РИСОВАТЬ НА ОБОЯХ" + (if (n > 0) " ($n)" else ""), true) { startActivity(Intent(this, BrushActivity::class.java)) }
            ui.toggle(c, "Показывать рисунок", p.brushOn) { v -> p.brushOn = v }
            ui.slider(c, "скорость импульсов", 0.2f, 3f, p.brushSpeed) { v -> p.brushSpeed = v }
            ui.slider(c, "свечение", 0.3f, 2f, p.brushGlow) { v -> p.brushGlow = v }
            ui.toggle(c, "Частицы за импульсами", p.brushParticles) { v -> p.brushParticles = v }
            if (n > 0) ui.btn(c, "СТЕРЕТЬ РИСУНОК", false) { p.brushJson = "[]"; fillDesign(a) }
        }
    }

    private fun pickImage(idx: Int) {
        pendingImg = idx
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE); i.type = "image/*"
        startActivityForResult(i, 9)
    }

    private fun handleImagePick(uri: Uri) {
        val idx = pendingImg
        Thread {
            try {
                val name = ImageStore.save(this, uri)
                runOnUiThread {
                    val wl = Widgets.load(p)
                    if (idx in wl.indices) {
                        val sh = wl[idx].text.split(';').getOrElse(1) { "" }
                        wl[idx].text = "$name;$sh"
                        Widgets.save(p, wl)
                    }
                    ui.toast("Картинка добавлена")
                    showTab(tab)
                }
            } catch (e: ModelException) {
                runOnUiThread { ui.toast(e.message ?: "Не удалось открыть картинку") }
            } catch (e: Throwable) {
                CrashLog.add(this, "Импорт картинки", e)
                runOnUiThread { ui.toast("Не удалось открыть картинку") }
            }
        }.start()
    }

    private fun pickShape(wl: MutableList<Wdg>, idx: Int, a: LinearLayout) {
        val names = ArrayList<String>(); val ids = ArrayList<String>()
        names.add("Без маски (прямоугольник)"); ids.add("")
        for (i in Shapes.NAMES.indices) { names.add(Shapes.NAMES[i]); ids.add("b:$i") }
        for (pr in ShapeGen.PRESETS) { names.add(pr.first); ids.add("g:" + pr.second) }
        for (f in Shapes.list(this)) { names.add("★ " + f.second); ids.add(f.first) }
        ui.dialog().title("Форма для фото").items(null, names) { k ->
            val w = wl[idx]
            w.text = w.text.split(';')[0] + ";" + ids[k]
            Widgets.save(p, wl)
            fillWidget(a, wl, idx)
        }.button("Отмена").show()
    }

    private fun dsColor(a: LinearLayout) {
        ui.section(a, "Цвет").let {
            val sph = ColorSphereView(this, ui) { mode, col ->
                when (mode) { 0 -> p.colShadow = col; 2 -> p.colGlow = col; else -> { p.colorInt = col; p.rainbow = false } }
            }
            sph.setColors(if (p.colShadow != 0) p.colShadow else 0xFF1A1030.toInt(), p.colorInt,
                if (p.colGlow != 0) p.colGlow else lerpColor(p.colorInt, Color.WHITE, 0.5f))
            it.addView(sph, LinearLayout.LayoutParams(-1, -2))
            ui.note(it, "Неоновые пары цветов")
            ColorPills.add(it, ui, -1) { _, c1, c2 -> p.colorInt = c1; p.colGlow = c2; p.rainbow = false; colorChanged(a) }
            ui.note(it, "Быстрые цвета")
            ui.swatches(it, Prefs.PALETTE, Prefs.PALETTE.indexOf(p.colorInt)) { i -> p.colorInt = Prefs.PALETTE[i]; p.rainbow = false; colorChanged(a) }
            ui.swatches(it, Prefs.PALETTE2, Prefs.PALETTE2.indexOf(p.colorInt)) { i -> p.colorInt = Prefs.PALETTE2[i]; p.rainbow = false; colorChanged(a) }
            ui.field(it, "Свой цвет, например #FF8800", String.format("#%06X", p.colorInt and 0xFFFFFF)) { s ->
                val m = Regex("^#?([0-9A-Fa-f]{6})$").find(s.trim())
                if (m != null) { p.colorInt = 0xFF000000.toInt() or m.groupValues[1].toInt(16); p.rainbow = false }
            }
            ui.chips(it, listOf("Один цвет", "Радуга / перелив"), if (p.rainbow) 1 else 0) { i -> p.rainbow = (i == 1); r.reload() }
            ui.note(it, "Перелив работает на фигурах, дыре, галактике, матрице и 3D")
        }
    }

    private fun dsMotion(a: LinearLayout) {
        ui.section(a, "Движение", false).let {
            if (p.scene == 0) ui.chips(it, listOf("Вращение", "Покачивание"), p.mode) { i -> p.mode = i }
            ui.slider(it, "скорость", 0.2f, 3f, p.speed) { v -> p.speed = v }
            if (p.scene == 0) {
                ui.slider(it, "глубина 3D", 0f, 2f, p.depth) { v -> p.depth = v }
                ui.slider(it, "толщина линий", 0.5f, 3f, p.lineW) { v -> p.lineW = v }
            }
            ui.toggle(it, "Рябь при касании и разблокировке", p.touch) { v -> p.touch = v }
            ui.toggle(it, "Параллакс при листании", p.parallax) { v -> p.parallax = v }
        }
    }

    private fun dsPlace(a: LinearLayout) {
        ui.section(a, "Размер и место").let {
            ui.slider(it, "размер", 0.4f, 2f, p.scale) { v -> p.scale = v }
            ui.slider(it, "по горизонтали", 0f, 1f, p.posX, { v -> pct(v) }) { v -> p.posX = v }
            ui.slider(it, "по вертикали", 0f, 1f, p.posY, { v -> pct(v) }) { v -> p.posY = v }
            ui.slider(it, "яркость", 0.2f, 1f, p.bright, { v -> pct(v) }) { v -> p.bright = v }
            ui.toggle(it, "Ночью приглушать (22:00–07:00)", p.night) { v -> p.night = v }
            spacer(it, 8)
            ui.btn(it, "ДВИГАТЬ ПАЛЬЦЕМ НА ЭКРАНЕ", true) { startActivity(Intent(this, LayoutActivity::class.java)) }
            ui.btn(it, "СБРОСИТЬ ПОЛОЖЕНИЕ", false) { p.posX = 0.5f; p.posY = 0.46f; p.scale = 1f; fillDesign(a) }
        }
    }

    private fun dsSpinAndColors(a: LinearLayout) {
        ui.section(a, "Вращение и цвета", false,
            "Вращение действует на код-фигуру и 3D. Мульти-цвет — до 3 цветов с переливом.").let { c ->
            ui.slider(c, "вращение (0 = не крутится)", 0f, 120f, p.shapeSpin, { v -> if (v < 1f) "выкл" else "" + v.toInt() + "°/с" }) { v -> p.shapeSpin = v }
            ui.btn(c, "ОСТАНОВИТЬ ВРАЩЕНИЕ", false) { p.shapeSpin = 0f; fillDesign(a); r.reload() }
            ui.toggle(c, "Несколько цветов", p.multiColor) { v -> p.multiColor = v; fillDesign(a) }
            if (p.multiColor) {
                ui.note(c, "Цвет 1 — основной (сфера выше). Цвет 2 и 3:")
                ui.swatches(c, Prefs.PALETTE, Prefs.PALETTE.indexOf(p.color2).let { if (it < 0) 0 else it }) { i -> p.color2 = Prefs.PALETTE[i] }
                ui.swatches(c, Prefs.PALETTE2, Prefs.PALETTE2.indexOf(p.color3).let { if (it < 0) 0 else it }) { i -> p.color3 = Prefs.PALETTE2[i] }
            }
        }
    }

    private fun dsFx(a: LinearLayout) {
        ui.section(a, "Шейдеры (Scanlines / CRT / Glitch…)", true,
            "Выбери эффект — он сразу на превью. «Выкл» убирает шейдер.").let {
            ui.note(it, "Рябь при касании")
            ui.toggle(it, "Рябь включена", p.touch) { v -> p.touch = v }
            twoRows(it, listOf("Кольцо", "Двойное", "Искры", "Сердечки", "Звёзды", "Молния", "Пиксели", "Волны", "Вспышка", "Пузыри"), p.rippleStyle) { i -> p.rippleStyle = i }
            ui.note(it, "Фон")
            ui.chips(it, listOf("Чёрный", "Градиент", "Сетка", "Звёзды", "Дождь"), p.bg) { i -> p.bg = i }
            if (p.scene == 0) ui.chips(it, listOf("Свечение вкл", "Свечение выкл"), if (p.glow) 0 else 1) { i -> p.glow = (i == 0) }
            ui.note(it, "Пост-эффекты (поверх сцены)")
            twoRows(it, PostFx.NAMES, p.postFx.coerceIn(0, PostFx.NAMES.size - 1)) { i -> p.postFx = i }
            if (p.postFx > 0) ui.slider(it, "сила эффекта", 0.15f, 1f, p.postFxStrength, { v -> pct(v) }) { v -> p.postFxStrength = v }
        }
        ui.section(a, "Живые анимации", true,
            "Орбиты, пульсар, сияние, искры, волны, спираль — поверх любой сцены.").let {
            twoRows(it, AmbientFx.NAMES, p.ambientFx.coerceIn(0, AmbientFx.NAMES.size - 1)) { i -> p.ambientFx = i }
            if (p.ambientFx > 0) ui.slider(it, "сила анимации", 0.15f, 1f, p.ambientStrength, { v -> pct(v) }) { v -> p.ambientStrength = v }

        }
    }

    private fun sceneLabel(i: Int) = Formats.SCENES[i]

    private fun onScenePicked(scene: Int) {
        p.scene = scene
        if (scene == 7) {
            // 3D без ANR: низкий LOD, без вращения, простая модель если пусто
            if (p.modelId.isBlank()) p.modelId = "m:0"
            p.quality = minOf(p.quality, 0)
            p.modelSpin = 0f
            p.modelTumble = 0f
            p.postFx = 0
            p.ambientFx = 0
            try { PerformanceGuard.scale = minOf(PerformanceGuard.scale, 0.5f) } catch (_: Exception) {}
        }
        p.stamp = System.currentTimeMillis()
    }

    private fun dsPair(a: LinearLayout) {
        ui.section(a, "Парные обои", true,
            "Одни обои на экране блокировки, другие на рабочем столе. При разблокировке происходит плавный переход. Включи переключатель и выбери готовую пару или настрой каждую сторону сам. Виджетам можно задать, на каком экране они видны (в редакторе виджета, вкладка «Место»).").let { c ->
            ui.toggle(c, "Включить парные обои", p.pair) { v -> p.pair = v; r.setLocked(false, false); fillDesign(a) }
        }
        ui.section(a, "Проверка установки", !(homeOurs() && lockOurs()),
            "Парные обои показывают разные картинки на блокировке и на рабочем столе только если живые обои PoiPaper стоят на ОБОИХ экранах. Если у экрана стоит ✗, нажми кнопку ниже и в системном окне выбери «Оба экрана» или «Экран блокировки».").let { c ->
            ui.note(c, (if (homeOurs()) "✓  Рабочий стол: PoiPaper" else "✗  Рабочий стол: не PoiPaper"))
            ui.note(c, (if (lockOurs()) "✓  Экран блокировки: PoiPaper" else "✗  Экран блокировки: не PoiPaper"))
            if (!(homeOurs() && lockOurs())) ui.btn(c, "УСТАНОВИТЬ НА ОБА ЭКРАНА", true) { startInstall(0) }
            ui.btn(c, "ВЫБРАТЬ ЭКРАН ЗАНОВО", false) { chooseTargetAndInstall() }
        }
        ui.section(a, "Готовые пары", true,
            "Разные сцены на блокировке и на рабочем столе. Нажми пару — включится режим.").let { c ->
            if (PairKit.ALL.isEmpty()) ui.note(c, "Список пар пуст")
            else for (tpl in PairKit.ALL) {
                ui.btn(c, tpl.name, false) {
                    PairKit.apply(p, tpl)
                    r.setLocked(false, false)
                    fillDesign(a)
                    ui.toast(tpl.name)
                }
            }
        }
        if (!p.pair) return
        ui.section(a, "Предпросмотр перехода").let { c ->
            ui.chips(c, listOf("Блокировка", "Рабочий стол", "▶ Переход"), -1) { i ->
                when (i) { 0 -> r.setLocked(true, false); 1 -> r.setLocked(false, false); else -> { r.setLocked(true, false); r.setLocked(false, true) } }
            }
            ui.slider(c, "прокрутить вручную", 0f, 1f, 0f, { v -> pct(v) }) { v -> r.scrubPair(v) }
        }
        ui.section(a, "Экран блокировки").let { c ->
            val names = listOf("Та же") + (0 until Formats.SCENES.size).map { sceneLabel(it) }
            var s = 0
            while (s < names.size) {
                val part = names.subList(s, minOf(s + 4, names.size))
                val base = s
                ui.chips(c, part, if ((p.lockScene + 1) in base until base + part.size) p.lockScene + 1 - base else -1) { k -> p.lockScene = base + k - 1; fillDesign(a) }
                s += 4
            }
            ui.toggle(c, "Свой цвет на блокировке", p.lockColorOn) { v -> p.lockColorOn = v; fillDesign(a) }
            if (p.lockColorOn) ui.swatches(c, Prefs.PALETTE, Prefs.PALETTE.indexOf(p.lockColor)) { i -> p.lockColor = Prefs.PALETTE[i] }
            ui.slider(c, "размер", 0.2f, 2f, p.lockScale) { v -> p.lockScale = v }
            ui.slider(c, "по горизонтали", 0f, 1f, p.lockX, { v -> pct(v) }) { v -> p.lockX = v }
            ui.slider(c, "по вертикали", 0f, 1f, p.lockY, { v -> pct(v) }) { v -> p.lockY = v }
            ui.slider(c, "яркость", 0.2f, 1f, p.lockBright, { v -> pct(v) }) { v -> p.lockBright = v }
            ui.slider(c, "скорость движения", 0f, 3f, p.lockSpeed) { v -> p.lockSpeed = v }
            ui.toggle(c, "Виджеты показывать и на блокировке", p.lockWidgets) { v -> p.lockWidgets = v }
        }
        ui.section(a, "Переход").let { c ->
            ui.chips(c, listOf("Плавно", "Приближение", "Сдвиг", "Вспышка"), p.pairStyle) { i -> p.pairStyle = i }
            ui.slider(c, "длительность", 0.3f, 3f, p.pairDur, { v -> "%.1f с".format(v) }) { v -> p.pairDur = v }
            ui.chips(c, listOf("Плавно", "Быстро", "Пружина", "Сразу"), p.pairEase) { i -> p.pairEase = i }
        }
        ui.section(a, "Быстрые действия", false).let { c ->
            ui.btn(c, "ПОМЕНЯТЬ МЕСТАМИ БЛОКИРОВКУ И РАБОЧИЙ СТОЛ", false) { PairKit.swap(p); r.setLocked(false, false); fillDesign(a) }
            ui.btn(c, "СДЕЛАТЬ БЛОКИРОВКУ КАК РАБОЧИЙ СТОЛ", false) { PairKit.copyHomeToLock(p); fillDesign(a) }
        }
    }

    private fun dsFine(a: LinearLayout) {
        ui.section(a, "Тонкая настройка: " + Formats.SCENES[p.scene], false).let { c ->
            when (p.scene) {
                0 -> ui.field(c, "Свой текст вместо кода", p.codeText) { s -> p.codeText = s.take(120) }
                1 -> {
                    ui.slider(c, "наклон диска", 0.05f, 1.4f, p.holeTilt, { v -> "" + (v * 57.3f).toInt() + "°" }) { v -> p.holeTilt = v }
                    ui.slider(c, "поворот", -1.6f, 1.6f, p.holeRoll, { v -> "" + (v * 57.3f).toInt() + "°" }) { v -> p.holeRoll = v }
                    ui.slider(c, "число колец", 6f, 30f, p.holeRings.toFloat(), { v -> "" + v.toInt() }) { v -> p.holeRings = v.toInt() }
                }
                2 -> ui.slider(c, "длина цикла", 8f, 30f, p.giftLoop, { v -> "" + v.toInt() + " с" }) { v -> p.giftLoop = v }
                3 -> {
                    ui.slider(c, "частота пульса", 0.5f, 2f, p.beat) { v -> p.beat = v }
                    ui.slider(c, "скорость вращения", 0f, 3f, p.heartSpin) { v -> p.heartSpin = v }
                }
                4, 5 -> {
                    ui.slider(c, "наклон", 0.05f, 1.4f, p.holeTilt, { v -> "" + (v * 57.3f).toInt() + "°" }) { v -> p.holeTilt = v }
                    ui.slider(c, "поворот", -1.6f, 1.6f, p.holeRoll, { v -> "" + (v * 57.3f).toInt() + "°" }) { v -> p.holeRoll = v }
                }
                7 -> ui.slider(c, "скорость вращения", 0f, 3f, p.modelSpin) { v -> p.modelSpin = v }
                8 -> ui.note(c, "Настройки ASCII — в разделе «ASCII-режим» выше.")
                else -> ui.slider(c, "скорость падения", 0.2f, 3f, p.speed) { v -> p.speed = v }
            }
        }
    }

    private fun hm(v: Int) = "%02d:%02d".format((v / 60) % 24, v % 60)

    private fun dsNight(a: LinearLayout) {
        ui.section(a, "Ночной режим", false,
            "В выбранные часы обои плавно затемняются и получают тёплый оттенок, чтобы не слепить в темноте. Время начала и конца, глубина затемнения и плавность настраиваются. Включи «Предпросмотр», чтобы увидеть результат сразу.").let { c ->
            ui.toggle(c, "Ночью приглушать обои", p.night) { v -> p.night = v; fillDesign(a) }
            if (p.night) {
                ui.slider(c, "начало", 0f, 1425f, p.nightFrom.toFloat(), { v -> hm((v / 15).toInt() * 15) }) { v -> p.nightFrom = (v / 15).toInt() * 15 }
                ui.slider(c, "конец", 0f, 1425f, p.nightTo.toFloat(), { v -> hm((v / 15).toInt() * 15) }) { v -> p.nightTo = (v / 15).toInt() * 15 }
                ui.slider(c, "глубина затемнения", 0f, 1f, p.nightLevel, { v -> pct(v) }) { v -> p.nightLevel = v }
                ui.slider(c, "тёплый оттенок", 0f, 1f, p.nightWarm, { v -> pct(v) }) { v -> p.nightWarm = v }
                ui.slider(c, "плавность перехода", 1f, 120f, p.nightFade.toFloat(), { v -> "" + v.toInt() + " мин" }) { v -> p.nightFade = v.toInt() }
                ui.toggle(c, "Предпросмотр ночи сейчас", p.nightPreview) { v -> p.nightPreview = v }
            }
        }
    }

    private fun dsGestures(a: LinearLayout) {
        ui.section(a, "Жесты на обоях", false,
            "Двойное касание по обоям (на пустом месте рабочего стола) запускает выбранное действие. Работает, если лаунчер передаёт касания обоям.").let { c ->
            ui.note(c, "Двойной тап:")
            twoRows(c, listOf("Ничего", "Случайная тема", "Пауза / старт", "Следующая сборка", "Случайный цвет (фигура и текст)"), p.dblTap) { i -> p.dblTap = i }
        }
    }

    private fun dsBattery(a: LinearLayout) {
        ui.section(a, "Статичные обои", false).let {
            ui.toggle(it, "Не двигаются (один кадр)", p.static) { v -> p.static = v }
            ui.slider(it, "какой кадр показать", 0f, 20f, p.staticT, { v -> "" + v.toInt() + " с" }) { v -> p.staticT = v }
        }
        ui.section(a, "Плавность и экономия").let {
            val f = listOf(30, 45, 60, 90, 120)
            ui.chips(it, f.map { x -> "$x" }, f.indexOf(p.fps).coerceAtLeast(0)) { i -> p.fps = f[i] }
            val ecos = listOf(0, 30, 60, 120)
            ui.chips(it, listOf("Не замирать", "30 с", "1 мин", "2 мин"), ecos.indexOf(p.eco).coerceAtLeast(0)) { i -> p.eco = ecos[i] }
            ui.chips(it, listOf("Низкое", "Среднее", "Высокое", "Ультра"), p.quality.coerceIn(0, 3)) { i -> p.quality = i; r.reload() }
            ui.toggle(it, "Экономить при низком заряде", p.saver) { v -> p.saver = v }
            ui.btn(it, "ОПТИМИЗИРОВАТЬ СЕЙЧАС", false) { optimizeNow() }
        }
    }

    // ================= ВИДЖЕТЫ =================
    private fun realWidgetsCard() {
        ui.section(content, "Виджеты на рабочем столе", true,
            "Это настоящие виджеты Android: их можно поставить на рабочий стол, двигать, растягивать и настраивать так же, как виджеты на обоях. Нажми на добавленный виджет, чтобы изменить его.").let { c ->
            ui.note(c, "Выбери размер и подтверди в окне лаунчера:")
            val row = LinearLayout(this)
            ui.tile4(row, "▫", "2×2") { pinWidget(PoiWidgetSmall::class.java) }
            ui.tile4(row, "▭", "4×2") { pinWidget(PoiWidgetMedium::class.java) }
            ui.tile4(row, "▬", "4×1") { pinWidget(PoiWidgetWide::class.java) }
            c.addView(row, LinearLayout.LayoutParams(-1, -2))
            ui.note(c, "Или: долгое нажатие на рабочем столе → Виджеты → PoiPaper.")
        }
    }

    private fun pinWidget(cls: Class<*>) {
        try {
            val mgr = AppWidgetManager.getInstance(this)
            if (mgr.isRequestPinAppWidgetSupported) mgr.requestPinAppWidget(ComponentName(this, cls), null, null)
            else ui.dialog().title("Добавь вручную").message("Лаунчер не поддерживает быстрое добавление. Долгое нажатие на рабочем столе → Виджеты → PoiPaper.").button("ПОНЯТНО", true).show()
        } catch (e: Throwable) { CrashLog.add(this, "Добавление виджета", e); ui.toast("Не удалось. Добавь виджет вручную.") }
    }

    private fun pageWidgets() {
        previewCard(0.26f)
        val wl = Widgets.load(p)
        if (editing in wl.indices) { widgetEditor(wl, editing); return }
        realWidgetsCard()
        ui.card(content, "", "Виджеты на обоях: " + wl.size).let { c ->
            for (i in wl.indices) {
                val w = wl[i]
                val row = LinearLayout(this)
                row.gravity = Gravity.CENTER_VERTICAL
                val dot = View(this)
                val g = GradientDrawable()
                g.setShape(GradientDrawable.OVAL); g.setColor(w.color)
                dot.background = g
                row.addView(dot, LinearLayout.LayoutParams(ui.dp(14), ui.dp(14)).apply { marginEnd = ui.dp(10) })
                val tv = TextView(this)
                tv.text = Widgets.TYPES[w.type] + " · " + Widgets.STYLES[w.type][w.style]
                tv.setTextColor(ui.TXT); tv.textSize = 15f
                tv.setOnClickListener { editing = i; wsub = 0; showTab(2) }
                row.addView(tv, LinearLayout.LayoutParams(0, -2, 1f))
                ui.small(row, "ИЗМЕНИТЬ") { editing = i; wsub = 0; showTab(2) }
                c.addView(row, LinearLayout.LayoutParams(-1, ui.dp(44)))
            }
            if (wl.size < Widgets.MAX) ui.btn(c, "+ ДОБАВИТЬ ВИДЖЕТ", true) {
                ui.dialog().title("Тип виджета").items(Widgets.GLYPHS, Widgets.TYPES) { k ->
                    wl.add(Widgets.make(k, p.colorInt, wl.size)); Widgets.save(p, wl); editing = wl.size - 1; wsub = 0; showTab(2)
                    if (k == 13) pickImage(wl.size - 1)
                }.button("Отмена").show()
            }
            if (wl.isNotEmpty()) ui.btn(c, "ПЕРЕМЕСТИТЬ ПАЛЬЦЕМ", false) { startActivity(Intent(this, LayoutActivity::class.java)) }
        }
    }

    private fun widgetEditor(wl: MutableList<Wdg>, idx: Int) {
        val w = wl[idx]
        val a = vbox()
        ui.card(content, "", Widgets.TYPES[w.type]).let { c ->
            ui.seg(c, listOf("Вид", "Цвет", "Место"), wsub) { i -> wsub = i; fillWidget(a, wl, idx) }
            c.addView(a)
            fillWidget(a, wl, idx)
            spacer(c, 6)
            ui.btn(c, "УДАЛИТЬ ВИДЖЕТ", false) { wl.removeAt(idx); Widgets.save(p, wl); editing = -1; showTab(2) }
            ui.btn(c, "ГОТОВО", true) { editing = -1; showTab(2) }
        }
    }

    private fun twoRows(a: LinearLayout, labels: List<String>, cur: Int, onPick: (Int) -> Unit) {
        var s = 0
        while (s < labels.size) {
            val part = labels.subList(s, minOf(s + 5, labels.size))
            val base = s
            ui.chips(a, part, if (cur in base until base + part.size) cur - base else -1) { k -> onPick(base + k) }
            s += 5
        }
    }

    /** Выпадающий столбик: заголовок с текущим значением → по нажатию список вариантов столбиком. */
    private val dropOpen = HashMap<String, Boolean>()
    private fun dropList(a: LinearLayout, key: String, title: String, labels: List<String>, cur: Int, redraw: () -> Unit, onPick: (Int) -> Unit) {
        val open = dropOpen[key] == true
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12))
        head.background = ui.bg(ui.DARK, ui.LINE, 14)
        val t = TextView(this)
        val safeCur = cur.coerceIn(0, (labels.size - 1).coerceAtLeast(0))
        t.text = title + "  ·  " + (labels.getOrNull(safeCur) ?: "—")
        t.setTextColor(ui.TXT)
        t.textSize = 15f
        val arrow = TextView(this)
        arrow.text = if (open) "▲" else "▼"
        arrow.setTextColor(ui.DIM)
        arrow.textSize = 14f
        head.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(arrow)
        head.setOnClickListener {
            ui.hap(head)
            dropOpen[key] = !open
            redraw()
        }
        a.addView(head, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
        if (open) {
            val list = LinearLayout(this)
            list.orientation = LinearLayout.VERTICAL
            list.setPadding(ui.dp(4), 0, ui.dp(4), ui.dp(4))
            for (i in labels.indices) {
                val row = TextView(this)
                row.text = (if (i == safeCur) "●  " else "○  ") + labels[i]
                row.setTextColor(if (i == safeCur) ui.G else ui.TXT)
                row.textSize = 15f
                row.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
                row.background = ui.bg(if (i == safeCur) ui.PANEL else Color.TRANSPARENT, if (i == safeCur) ui.G else Color.TRANSPARENT, 12)
                val ii = i
                row.setOnClickListener {
                    ui.hap(row)
                    dropOpen[key] = false
                    onPick(ii)
                }
                list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(2) })
            }
            a.addView(list, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(10) })
        }
    }

    private fun fillWidget(a: LinearLayout, wl: MutableList<Wdg>, idx: Int) {
        a.removeAllViews()
        val w = wl[idx]
        fun save() { Widgets.save(p, wl) }
        fun redraw() { fillWidget(a, wl, idx) }
        when (wsub) {
            0 -> {
                if (Widgets.STYLES[w.type].size > 1)
                    dropList(a, "wstyle", "Стиль", Widgets.STYLES[w.type], w.style, { redraw() }) { i -> w.style = i; save(); redraw() }
                dropList(a, "wanim", "Анимация", Widgets.ANIMS, w.anim, { redraw() }) { i -> w.anim = i; save(); redraw() }
                dropList(a, "wfont", "Шрифт", Widgets.FONTS, w.font, { redraw() }) { i -> w.font = i; save(); redraw() }
                dropList(a, "wfx", "Эффект", Widgets.FX, w.fx, { redraw() }) { i -> w.fx = i; save(); redraw() }
                if (w.type == 13)
                    dropList(a, "wex", "Эффект фото", ImageFx.EFFECTS, w.ex, { redraw() }) { i -> w.ex = i; save(); redraw() }
            }
            1 -> {
                ui.swatches(a, Prefs.PALETTE, Prefs.PALETTE.indexOf(w.color)) { i -> w.color = Prefs.PALETTE[i]; save(); fillWidget(a, wl, idx) }
                ui.swatches(a, Prefs.PALETTE2, Prefs.PALETTE2.indexOf(w.color)) { i -> w.color = Prefs.PALETTE2[i]; save(); fillWidget(a, wl, idx) }
                if (w.fx == 3 || w.type == 13 || w.type == 14) ui.swatches(a, Prefs.PALETTE, Prefs.PALETTE.indexOf(w.color2)) { i -> w.color2 = Prefs.PALETTE[i]; save(); fillWidget(a, wl, idx) }
                ui.slider(a, "прозрачность", 0.2f, 1f, w.op, { v -> pct(v) }) { v -> w.op = v; save() }
                ui.toggle(a, "Свечение", w.glow) { v -> w.glow = v; save() }
                ui.chips(a, Widgets.PLATES, w.plate) { i -> w.plate = i; save() }
            }
            else -> {
                ui.slider(a, "размер", 0.4f, 3f, w.size) { v -> w.size = v; save() }
                ui.slider(a, "поворот", -45f, 45f, w.rot, { v -> "" + v.toInt() + "°" }) { v -> w.rot = v; save() }
                ui.slider(a, "по горизонтали", 0f, 1f, w.x, { v -> pct(v) }) { v -> w.x = v; save() }
                ui.slider(a, "по вертикали", 0f, 1f, w.y, { v -> pct(v) }) { v -> w.y = v; save() }
                if (w.type == 3) ui.field(a, "Текст", w.text) { s -> w.text = s.take(80); save() }
                ui.note(a, "Показывать на:")
                ui.chips(a, listOf("Везде", "Блокировка", "Раб. стол"), w.scr) { i -> w.scr = i; save() }
                if (w.type == 12) ui.field(a, "Бегущий текст", w.text) { s -> w.text = s.take(80); save() }
                if (w.type == 13) {
                    ui.btn(a, "ВЫБРАТЬ ДРУГОЕ ФОТО", false) { pickImage(idx) }
                    val shapeId = w.text.split(';').getOrElse(1) { "" }
                    ui.btn(a, "ФОРМА: " + (if (shapeId.isEmpty()) "без маски" else Shapes.nameOf(shapeId)), true) { pickShape(wl, idx, a) }
                }
                if (w.type == 14) {
                    ui.field(a, "Текст", w.text) { s -> w.text = s.take(40); save() }
                    ui.slider(a, "изгиб по дуге", -180f, 180f, w.pa, { v -> "" + v.toInt() + "°" }) { v -> w.pa = v; save() }
                    ui.slider(a, "3D-тень (глубина)", 0f, 1f, w.pb, { v -> pct(v) }) { v -> w.pb = v; save() }
                }
                if (!proOpen) ui.btn(a, "⚙  ГЛУБОКАЯ НАСТРОЙКА (PRO)", false) { proOpen = true; fillWidget(a, wl, idx) }
                else ui.section(a, "Pro-студия", true,
                    "Полный набор параметров элемента: 3D-наклон, глубина, скорость и фаза анимации, режим смешивания, тень, реакция на гироскоп и на нажатия по обоям.").let { c ->
                    ui.slider(c, "3D-наклон по X", -60f, 60f, w.tiltX, { v -> "" + v.toInt() + "°" }) { v -> w.tiltX = v; save() }
                    ui.slider(c, "3D-наклон по Y", -60f, 60f, w.tiltY, { v -> "" + v.toInt() + "°" }) { v -> w.tiltY = v; save() }
                    ui.slider(c, "глубина (ближе / дальше)", -1f, 1f, w.depth, { v -> "%.2f".format(v) }) { v -> w.depth = v; save() }
                    ui.slider(c, "скорость анимации", 0.2f, 3f, w.spd) { v -> w.spd = v; save() }
                    ui.slider(c, "фаза анимации", 0f, 1f, w.phase, { v -> pct(v) }) { v -> w.phase = v; save() }
                    ui.slider(c, "тень", 0f, 1f, w.shd, { v -> pct(v) }) { v -> w.shd = v; save() }
                    ui.slider(c, "реакция на гироскоп", 0f, 1f, w.gyro, { v -> pct(v) }) { v -> w.gyro = v; save() }
                    ui.note(c, "Режим смешивания")
                    twoRows(c, listOf("Обычное", "Сложение", "Экран", "Умножение", "Наложение", "Светлее", "Темнее"), w.blend) { i -> w.blend = i; save() }
                    ui.toggle(c, "Пульс при нажатии на обои", w.tapPulse) { v -> w.tapPulse = v; save() }
                    ui.btn(c, "СВЕРНУТЬ PRO", false) { proOpen = false; fillWidget(a, wl, idx) }
                }
                if (w.type == 7) {
                    val parts = w.text.split(';')
                    val date = parts[0]
                    ui.field(a, "Название события", parts.getOrElse(1) { "" }) { s -> w.text = w.text.split(';')[0] + ";" + s.take(20); save() }
                    ui.btn(a, "ДАТА: $date", false) {
                        val d = try { LocalDate.parse(date) } catch (e: Exception) { LocalDate.now() }
                        DatePickerDialog(this, { _, y, m, dd ->
                            w.text = String.format("%04d-%02d-%02d", y, m + 1, dd) + ";" + w.text.split(';').getOrElse(1) { "" }
                            save(); fillWidget(a, wl, idx)
                        }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                    }
                }
                if (w.type == 9) {
                    val parts = w.text.split(';')
                    ui.field(a, "Название города", parts[0]) { s -> w.text = s.take(16) + ";" + w.text.split(';').getOrElse(1) { "0" }; save() }
                    val off = parts.getOrElse(1) { "0" }.trim().toIntOrNull() ?: 0
                    ui.slider(a, "часовой пояс", -12f, 14f, off.toFloat(), { v -> "UTC" + (if (v >= 0) "+" else "") + v.toInt() }) { v ->
                        w.text = w.text.split(';')[0] + ";" + v.toInt(); save()
                    }
                }
                spacer(a, 6)
                ui.btn(a, "ПЕРЕМЕСТИТЬ ПАЛЬЦЕМ", true) { startActivity(Intent(this, LayoutActivity::class.java).putExtra("sel", idx)) }
            }
        }
    }

    // ================= ТЕМЫ =================
    private fun pageThemes() {
        try {
            // Освобождаем миниатюры, чтобы не копилась память
            try { Thumbs.trim(8) } catch (_: Exception) {}
            previewCard(0.22f)
            val a = vbox()
            ui.seg(content, listOf("Обои", "Сборки", "Приложение"), tsub.coerceIn(0, 2)) { i -> tsub = i; fillThemes(a) }
            content.addView(a)
            fillThemes(a)
        } catch (e: Throwable) {
            CrashLog.add(this, "Темы", e)
            content.removeAllViews()
            ui.note(content, "Не удалось открыть темы. Перезапусти приложение.")
            ui.btn(content, "ОТКРЫТЬ СПИСОК БЕЗ ПРЕВЬЮ", true) {
                try {
                    content.removeAllViews()
                    val a = vbox(); content.addView(a)
                    if (Themes.ALL.isEmpty()) ui.note(a, "Список тем пуст")
                    else for (th in Themes.ALL) {
                        ui.btn(a, th.name, false) {
                            try {
                                Themes.apply(p, th); r.reload(); pv?.invalidate(); ui.toast(th.name)
                            } catch (ex: Throwable) {
                                CrashLog.add(this, "Тема", ex); ui.toast("ошибка")
                            }
                        }
                    }
                } catch (ex: Throwable) {
                    CrashLog.add(this, "Темы fallback", ex)
                }
            }
        }
    }

    private fun fillThemes(a: LinearLayout) {
        a.removeAllViews()
        when (tsub.coerceIn(0, 2)) {
            0 -> try {
                Gallery.themes(this, ui, a, p) { changed -> try { if (changed) { Skin.load(p, this); showTab(tab) } else { r.reload(); pv?.invalidate() } } catch (e: Throwable) { CrashLog.add(this, "Тема UI", e); ui.toast(e.message ?: "ошибка темы") } }
            } catch (e: Throwable) {
                CrashLog.add(this, "Галерея тем", e)
                ui.note(a, "Не удалось показать превью тем. Можно выбрать тему без картинки.")
                for (th in Themes.ALL) {
                    ui.btn(a, th.name, false) {
                        try {
                            val changed = Themes.apply(p, th)
                            ui.toast(th.name)
                            if (changed) recreate() else { r.reload(); pv?.invalidate() }
                        } catch (ex: Throwable) {
                            CrashLog.add(this, "Применить тему", ex)
                            ui.toast("Тема не применилась")
                        }
                    }
                }
            }
            1 -> {
                val list = Presets.list(this)
                ui.section(a, "Мои сборки").let { c ->
                    if (list.isEmpty()) ui.note(c, "Пока нет сохранённых сборок. Нажми «Сохранить текущие обои».")
                    else {
                        presetSel = presetSel.coerceIn(0, list.size - 1)
                        // Квадратная сетка 2 в ряд вместо тонкой линии-карусели
                        val thumbs = HashMap<Int, ImageView>()
                        var i = 0
                        while (i < list.size) {
                            val row = LinearLayout(this)
                            for (k in 0..1) {
                                val idx = i + k
                                if (idx >= list.size) {
                                    row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
                                    continue
                                }
                                val item = list[idx]
                                val box = LinearLayout(this)
                                box.orientation = LinearLayout.VERTICAL
                                box.gravity = Gravity.CENTER_HORIZONTAL
                                box.setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(6))
                                box.background = ui.bg(ui.PANEL, if (idx == presetSel) ui.G else ui.LINE, 16)
                                val iv = ImageView(this)
                                iv.scaleType = ImageView.ScaleType.CENTER_CROP
                                iv.setBackgroundColor(Color.BLACK)
                                iv.clipToOutline = true
                                iv.outlineProvider = ViewOutlineProvider.BACKGROUND
                                iv.background = ui.bg(Color.BLACK, ui.LINE, 12)
                                val side = ui.dp(140)
                                box.addView(iv, LinearLayout.LayoutParams(side, side))
                                val t = TextView(this)
                                t.text = item.name
                                t.setTextColor(if (idx == presetSel) ui.G else ui.TXT)
                                t.textSize = 12f
                                t.gravity = Gravity.CENTER
                                t.setPadding(0, ui.dp(4), 0, 0)
                                t.maxLines = 1
                                box.addView(t)
                                box.setOnClickListener {
                                    ui.hap(box)
                                    presetSel = idx
                                    fillThemes(a)
                                }
                                box.setOnLongClickListener {
                                    ui.hap(box)
                                    Presets.apply(this, p, item.file); r.reload(); ui.toast(item.name)
                                    true
                                }
                                thumbs[idx] = iv
                                row.addView(box, LinearLayout.LayoutParams(0, -2, 1f).apply {
                                    marginEnd = if (k == 0) ui.dp(6) else 0
                                    bottomMargin = ui.dp(8)
                                })
                            }
                            c.addView(row)
                            i += 2
                        }
                        // Миниатюры в фоне
                        val act = this
                        Thread {
                            for ((idx, item) in list.withIndex()) {
                                if (act.isFinishing) return@Thread
                                try {
                                    val snap = Presets.snap(act, item.file) ?: continue
                                    val bmp = Thumbs.render(act, "p:" + item.file, 200, 200, 0.4f) { tp ->
                                        tp.restore(snap)
                                    }
                                    act.runOnUiThread { thumbs[idx]?.setImageBitmap(bmp) }
                                } catch (_: Exception) { }
                            }
                        }.start()
                        ui.btn(c, "ПРИМЕНИТЬ ВЫБРАННУЮ", true) {
                            val f = list[presetSel.coerceIn(0, list.size - 1)]
                            Presets.apply(this, p, f.file); r.reload(); ui.toast(f.name)
                        }
                        val dr = LinearLayout(this)
                        dr.gravity = Gravity.CENTER_VERTICAL
                        val dt = TextView(this)
                        dt.text = "Удалить выбранную: удерживай корзину"; dt.setTextColor(ui.DIM); dt.textSize = 13f
                        dr.addView(dt, LinearLayout.LayoutParams(0, -2, 1f))
                        dr.addView(DeleteButton(this, ui) {
                            Presets.delete(this, list[presetSel.coerceIn(0, list.size - 1)].file)
                            presetSel = 0; fillThemes(a)
                        }, LinearLayout.LayoutParams(ui.dp(46), ui.dp(46)))
                        c.addView(dr)
                    }
                    ui.btn(c, "+ СОХРАНИТЬ ТЕКУЩИЕ ОБОИ", true) {
                        ui.prompt("Название сборки", "например: Вечерняя", "") { n -> if (n.isNotEmpty()) { Presets.save(this, p, n); presetSel = 0; fillThemes(a) } }
                    }
                }
                ui.section(a, "Автосмена").let { c ->
                    ui.chips(c, listOf("Выкл", "Каждый раз", "Каждый час", "Каждый день"), p.shuffle) { i ->
                        p.shuffle = i
                        if (i > 0 && list.size < 2) ui.toast("Сохрани минимум 2 сборки")
                    }
                }
            }
            else -> {
                ui.section(a, "Темы приложения").let { c ->
                    for (i in 0 until Skin.COUNT) {
                        val sd = Skin.def(i, p)
                        val row = LinearLayout(this)
                        row.gravity = Gravity.CENTER_VERTICAL
                        row.setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
                        row.background = ui.bg(sd.panel2, if (p.skin == i) ui.G else sd.line, 16)
                        val dot = View(this)
                        val g = GradientDrawable()
                        g.setShape(GradientDrawable.OVAL); g.setColor(sd.accent)
                        dot.background = g
                        row.addView(dot, LinearLayout.LayoutParams(ui.dp(22), ui.dp(22)))
                        val tv = TextView(this)
                        tv.text = sd.name + (if (sd.mood) "  · настроение" else "") + (if (i == Skin.CHAMELEON) "  · под цвет обоев" else "")
                        tv.setTextColor(sd.text); tv.textSize = 16f; tv.setPadding(ui.dp(12), 0, 0, 0)
                        row.addView(tv)
                        row.setOnClickListener { ui.hap(row); applySkin(i) }
                        c.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) })
                    }
                }
                ui.section(a, "Своя тема").let { c ->
                    ui.slider(c, "оттенок", 0f, 360f, p.customH, { v -> "" + v.toInt() + "°" }) { v -> p.customH = v }
                    ui.slider(c, "насыщенность", 0f, 1f, p.customS, { v -> pct(v) }) { v -> p.customS = v }
                    ui.slider(c, "яркость акцента", 0.3f, 1f, p.customV, { v -> pct(v) }) { v -> p.customV = v }
                    ui.slider(c, "прозрачность панелей", 0.3f, 1f, p.customA, { v -> pct(v) }) { v -> p.customA = v }
                    ui.btn(c, "ПРИМЕНИТЬ СВОЮ ТЕМУ", true) { applySkin(Skin.CUSTOM) }
                }
                dockSettings(a); ui.section(a, "Акцент и углы").let { c ->
                    ui.swatches(c, Prefs.PALETTE, Prefs.PALETTE.indexOf(p.accentCustom)) { i -> p.accentCustom = Prefs.PALETTE[i]; recreate() }
                    ui.swatches(c, Prefs.PALETTE2, Prefs.PALETTE2.indexOf(p.accentCustom)) { i -> p.accentCustom = Prefs.PALETTE2[i]; recreate() }
                    ui.btn(c, "АКЦЕНТ ИЗ ТЕМЫ", false) { p.accentCustom = 0; recreate() }
                    ui.chips(c, listOf("Острые", "Мягкие", "Круглые"), p.corners) { i -> p.corners = i; recreate() }
                    ui.toggle(c, "Менять оформление вместе с темой обоев", p.skinWithTheme) { v -> p.skinWithTheme = v }
                    ui.toggle(c, "Анимации интерфейса", p.uiAnim) { v -> p.uiAnim = v; backdrop.running = v; backdrop.invalidate() }
                    ui.note(c, "Плавные переходы вкладок, появление блоков, фон. Material-стиль: мягкое замедление, без резких скачков.")
                }
                ui.section(a, "Шрифт интерфейса", true,
                    "По умолчанию Futuristic. Или Sans / Mono / свой .ttf с fonts.google.com.").let { c ->
                    ui.note(c, CustomFont.displayName(this, p.fontPreset, p.useCustomFont))
                    twoRows(c, CustomFont.PRESET_NAMES, p.fontPreset.coerceIn(0, CustomFont.PRESET_NAMES.lastIndex)) { i ->
                        p.fontPreset = i
                        p.useCustomFont = (i == 7)
                        if (i == 7 && !CustomFont.has(this)) ui.toast("Загрузи .ttf / .otf")
                        Skin.load(p, this); recreate()
                    }
                    ui.slider(c, "масштаб текста UI", 0.85f, 1.25f, p.fontScale, { v -> pct(v) }) { v -> p.fontScale = v }
                    ui.btn(c, "ЗАГРУЗИТЬ СВОЙ .TTF / .OTF", true) {
                        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
                        i.addCategory(Intent.CATEGORY_OPENABLE)
                        i.type = "*/*"
                        i.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream"))
                        startActivityForResult(i, 20)
                    }
                    if (CustomFont.has(this)) {
                        ui.btn(c, "УДАЛИТЬ СВОЙ ФАЙЛ", false) {
                            CustomFont.clear(this); p.useCustomFont = false; p.fontPreset = 0; Skin.load(p, this); recreate()
                        }
                    }
                    ui.note(c, "Сделать шрифт с нуля нельзя — нужен готовый файл. Можно скачать бесплатные на fonts.google.com")
                }
            }
        }
    }

    // ================= ПРОФИЛЬ =================
    private fun pageProfile() {
        ui.card(content, "", Lang.profile()).let { c ->
            val row = LinearLayout(this)
            row.gravity = Gravity.CENTER_VERTICAL
            val av = ImageView(this)
            av.setImageResource(R.drawable.ic_avatar)
            row.addView(av, LinearLayout.LayoutParams(ui.dp(64), ui.dp(64)))
            val col = vbox()
            col.setPadding(ui.dp(12), 0, 0, 0)
            ui.field(col, Lang.t("nick"), p.author) { s -> p.author = s.take(24).ifEmpty { "аноним" } }
            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            c.addView(row)
        }
        ui.card(content, "", Lang.t("files_share")).let {
            ui.btn(it, Lang.t("import_poa").uppercase(), true) { pickFile() }
            it.addView(ProgressButton(this, ui, "⬇  " + Lang.t("export_poa").uppercase()) { exportPoa() }, LinearLayout.LayoutParams(-1, ui.dp(50)).apply { bottomMargin = ui.dp(8) })
            it.addView(ProgressButton(this, ui, "⬇  " + Lang.t("save_frame").uppercase()) { saveFrame() }, LinearLayout.LayoutParams(-1, ui.dp(50)).apply { bottomMargin = ui.dp(8) })
            it.addView(ProgressButton(this, ui, "⬇  АНИМАЦИЯ → ZIP (кадры)") { exportAnimZip() }, LinearLayout.LayoutParams(-1, ui.dp(50)).apply { bottomMargin = ui.dp(8) })
            it.addView(ProgressButton(this, ui, "⬇  АНИМАЦИЯ → MP4") { exportAnimMp4() }, LinearLayout.LayoutParams(-1, ui.dp(50)).apply { bottomMargin = ui.dp(8) })
            it.addView(ProgressButton(this, ui, "⬇  АНИМАЦИЯ → GIF") { exportAnimGif() }, LinearLayout.LayoutParams(-1, ui.dp(50)).apply { bottomMargin = ui.dp(8) })
            ui.note(it, "ZIP / MP4 / GIF — экспорт текущей анимации.")
            ui.btn(it, Lang.t("rollback_pack").uppercase(), false) {
                if (p.restoreBackup()) { r.reload(); ui.toast("OK"); showTab(4) } else ui.toast("—")
            }
        }
        ui.card(content, "", Lang.t("language")).let { c ->
            ui.chips(c, Lang.names.toList(), p.lang.coerceIn(0, 3)) { k ->
                p.lang = k
                Lang.set(k)
                recreate()
            }
        }
        ui.card(content, "", Lang.t("update")).let { c ->
            val hint = TextView(this)
            hint.text = Lang.t("update_hint")
            hint.setTextColor(ui.DIM)
            hint.textSize = 13f
            hint.setPadding(0, 0, 0, ui.dp(8))
            c.addView(hint)
            ui.btn(c, "⬆  " + Lang.t("update_btn").uppercase(), true) {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/codewall/poipaper/releases")))
                } catch (e: Exception) {
                    ui.toast("GitHub")
                }
            }
            ui.btn(c, "РАЗРЕШИТЬ УСТАНОВКУ APK", false) {
                try {
                    if (Build.VERSION.SDK_INT >= 26) {
                        val i = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                        i.data = Uri.parse("package:" + packageName)
                        startActivity(i)
                    } else {
                        startActivity(Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS))
                    }
                } catch (_: Exception) {
                    ui.toast("Настройки → спец. доступ → установка неизвестных приложений")
                }
            }
        }
        // «Найти альтушку» → Google / сайт знакомств
        ui.card(content, "", "✨  Найти альтушку").let { c ->
            val note = TextView(this)
            note.text = "Откроет Google с поиском сайтов знакомств. Можно нажимать снова."
            note.setTextColor(ui.DIM)
            note.textSize = 13f
            note.setPadding(0, 0, 0, ui.dp(8))
            c.addView(note)
            ui.btn(c, "НАЙТИ АЛЬТУШКУ", true) {
                try {
                    val q = Uri.encode("сайт знакомств")
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + q)))
                } catch (_: Exception) {
                    ui.toast("Не удалось открыть браузер")
                }
            }
        }
        ui.card(content, "", Lang.t("diagnostics")).let {
            ui.toggle(it, Lang.t("show_fps"), p.hud) { v -> p.hud = v }
            ui.btn(it, Lang.t("optimize").uppercase(), true) { optimizeNow() }
            ui.btn(it, Lang.t("error_log").uppercase(), false) { showLog() }
            ui.btn(it, Lang.t("reset_all").uppercase(), false) { resetAll() }
        }
    }

    // ================= Файлы =================
    private fun pickFile() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE); i.type = "*/*"
        startActivityForResult(i, 2)
    }

    private fun createDoc(fileName: String, mime: String = "application/octet-stream") {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE); i.type = mime
        i.putExtra(Intent.EXTRA_TITLE, fileName)
        startActivityForResult(i, 3)
    }

    private fun exportPoi(id: String, name: String) {
        val m = Shapes.resolve(this, id)
        if (m == null) { ui.toast("Не удалось прочитать фигуру"); return }
        pendingBytes = Formats.poiToText(name, m).toByteArray(Charsets.UTF_8)
        createDoc("$name.poi")
    }

    private fun exportPoa() {
        val labels = arrayOf("Фигура", "Цвета и стиль", "Сцена", "Виджеты")
        val checked = booleanArrayOf(true, true, true, true)
        AlertDialog.Builder(this)
            .setTitle("Что экспортировать?")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked -> checked[which] = isChecked }
            .setPositiveButton("ДАЛЕЕ") { _, _ ->
                if (!checked.any { it }) { ui.toast("Выбери хотя бы один пункт"); return@setPositiveButton }
                AlertDialog.Builder(this)
                    .setTitle("Формат файла")
                    .setItems(arrayOf(".cfg — простой (рекомендуется)", ".poa — совместимость со старыми паками")) { _, fmt ->
                        val fileFmt = if (fmt == 1) "poa" else "cfg"
                        val ext = fileFmt
                        ui.prompt("Название пака", "например: Неоновая планета", "") { name ->
                            if (name.isNotEmpty()) {
                                AlertDialog.Builder(this).setTitle("Категория").setItems(Formats.CATEGORIES.toTypedArray()) { _, w ->
                                    pendingBytes = Formats.buildPoa(
                                        p, Shapes.nameOf(p.shapeA), Shapes.resolve(this, p.shapeA), name, p.author, Formats.CATEGORIES[w], "",
                                        withShape = checked[0], withSettings = checked[1], withScene = checked[2], withWidgets = checked[3],
                                        fileFormat = fileFmt
                                    ).toByteArray(Charsets.UTF_8)
                                    createDoc("$name.$ext", "application/json")
                                }.show()
                            }
                        }
                    }
                    .setNegativeButton("Отмена", null)
                    .show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun importFile(uri: Uri) {
        try {
            val text = Formats.readText(contentResolver, uri)
            when (Formats.kind(text)) {
                "poa", "cfg" -> ui.showPoa(Formats.parsePoa(text), p) { r.reload(); showTab(tab) }
                "poi" -> {
                    val sh = Formats.parsePoi(text)
                    dest = 0
                    setId(Shapes.save(this, sh.first, sh.second))
                    ui.toast("Фигура «" + sh.first + "» добавлена")
                    showTab(tab)
                }
                else -> throw Formats.Invalid("неизвестный формат файла")
            }
        } catch (e: Formats.Invalid) {
            ui.dialog().title("Файл отклонён").message(e.message ?: "").button("Понятно", true).show()
        }
    }



    private fun runSelfieCut() {
        if (p.asciiImg.isEmpty()) {
            ui.toast("Сначала выбери фото")
            return
        }
        ui.toast("Вырезаю фон…")
        Thread {
            try {
                val src = ImageStore.load(this, p.asciiImg)
                if (src == null) {
                    runOnUiThread { ui.toast("Фото не найдено") }
                    return@Thread
                }
                SegmentHelper.cutSelfie(this, src,
                    onOk = { out ->
                        try {
                            val fn = "cut" + System.currentTimeMillis() + ".png"
                            val f = java.io.File(filesDir, "images")
                            f.mkdirs()
                            java.io.File(f, fn).outputStream().use { out.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                            p.asciiImg = fn
                            p.stamp = System.currentTimeMillis()
                            runOnUiThread {
                                r.reload()
                                ui.toast("Фон убран")
                                showTab(tab)
                            }
                        } catch (e: Exception) {
                            runOnUiThread { ui.toast("Сохранение: " + (e.message ?: "")) }
                        }
                    },
                    onErr = { msg -> runOnUiThread { ui.dialog().title("ML Kit").message(msg).button("Понятно", true).show() } }
                )
            } catch (e: Throwable) {
                CrashLog.add(this, "Selfie cut", e)
                runOnUiThread { ui.toast("Ошибка вырезки") }
            }
        }.start()
    }

    private fun handleIncomingFile(intent: Intent?) {
        if (intent == null) return
        val action = intent.action ?: return
        val uri = when (action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            else -> null
        } ?: return
        try {
            val text = Formats.readText(contentResolver, uri)
            when (Formats.kind(text)) {
                "poa", "cfg" -> ui.showPoa(Formats.parsePoa(text), p) { r.reload(); showTab(tab) }
                "poi" -> {
                    val sh = Formats.parsePoi(text)
                    setId(Shapes.save(this, sh.first, sh.second))
                    ui.toast("Фигура «" + sh.first + "»")
                    showTab(1)
                }
                else -> ui.toast("Это не файл PoiPaper (.cfg / .poa / .poi)")
            }
        } catch (e: Formats.Invalid) {
            ui.dialog().title("Файл не открыт").message(e.message ?: "ошибка").button("Понятно", true).show()
        } catch (e: Throwable) {
            CrashLog.add(this, "Открытие файла", e)
            ui.toast("Не удалось прочитать файл")
        }
    }

    override fun onActivityResult(rc: Int, res: Int, d: Intent?) {
        super.onActivityResult(rc, res, d)
        if (rc == 5) { showTab(tab); return }
        if (res != RESULT_OK) return
        val uri = d?.data ?: return
        when (rc) {
            1 -> {
                val i = Intent(this, EditorActivity::class.java)
                i.data = uri
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                i.putExtra("dest", dest)
                startActivityForResult(i, 5)
            }
            2 -> importFile(uri)
            9 -> handleImagePick(uri)
            10 -> handleAsciiPick(uri)
            11 -> handleReliefPick(uri)
            12 -> handleVideoPick(uri)
            8 -> ModelImport(this, ui, p) { showTab(tab) }.fromUri(uri)
            20 -> {
                if (CustomFont.importFromUri(this, uri)) {
                    p.useCustomFont = true; p.fontPreset = 7
                    Skin.load(p, this)
                    ui.toast("Шрифт загружен")
                    recreate()
                } else ui.toast("Не удалось прочитать шрифт (.ttf / .otf)")
            }
            3 -> {
                val data = pendingBytes
                if (data == null) ui.toast("Нечего сохранять")
                else try {
                    contentResolver.openOutputStream(uri)?.use { it.write(data) }
                    pendingBytes = null
                    ui.toast("Файл сохранён")
                } catch (e: Exception) { CrashLog.add(this, "Сохранение файла", e); ui.toast("Не удалось сохранить файл") }
            }
        }
    }
}
