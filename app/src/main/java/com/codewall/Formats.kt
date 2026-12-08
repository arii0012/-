package com.codewall
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.abs

/**
 * .poi — фигура, .poa — пак (фигура + настройки + сцена + виджеты).
 * Чтение намеренно терпимое: файл, созданный другой версией приложения, должен открываться,
 * а не отклоняться. Неизвестные поля игнорируются, числа подтягиваются в допустимый диапазон,
 * ссылки из текста вырезаются.
 */
object Formats {
    const val MAX = 262144
    val CATEGORIES = listOf("Минимализм", "Киберпанк", "Игры", "Аниме", "Животные", "Природа", "Космос", "Разное")
    val SCENES = listOf("Код-фигура", "Чёрная дыра", "Подарок", "Сердце из слов", "Планета", "Галактика", "Матрица", "3D-модель", "ASCII-фото")

    class Invalid(m: String) : Exception(m)

    class Poa(val name: String, val author: String, val category: String, val desc: String, val shapeName: String?,
              val shape: Mask?, val settings: JSONObject?, val widgets: JSONObject?, val scene: JSONObject?, val signed: Boolean)

    private val URL_RE = Regex("(?i)(?:https?://|www\\.)\\S*")

    /** Убирает управляющие символы и ссылки. Ссылки не запрещают файл, а просто вырезаются. */
    private fun clean(s: String, max: Int): String =
        s.replace(URL_RE, " ")
            .filter { it >= ' ' && it != '\u007f' }
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(max)

    /** Неизвестные поля больше не отклоняют файл: новая версия может добавить свои, старая их пропустит. */
    private fun onlyKeys(o: JSONObject, allowed: Set<String>) { }

    private fun putNum(o: JSONObject, k: String, c: Double) {
        if (c == Math.floor(c) && abs(c) < 9.0e15) o.put(k, c.toLong()) else o.put(k, c)
    }

    /** Число подтягивается в диапазон вместо отказа: «bg=255» станет «bg=4», а не «файл отклонён». */
    private fun num(o: JSONObject, k: String, lo: Double, hi: Double) {
        if (!o.has(k)) return
        val d = when (val raw = o.opt(k)) {
            is Number -> raw.toDouble()
            is Boolean -> if (raw) 1.0 else 0.0
            is String -> raw.trim().replace(',', '.').toDoubleOrNull()
            else -> null
        } ?: return
        if (d.isNaN() || d.isInfinite()) return
        val c = d.coerceIn(lo, hi)
        if (c != d) putNum(o, k, c)
    }

    private fun bool(o: JSONObject, k: String) {
        if (!o.has(k)) return
        val v = o.opt(k)
        if (v is Boolean) return
        val b = when (v) {
            is Number -> v.toDouble() != 0.0
            is String -> v.trim().let { it.equals("true", true) || it == "1" || it.equals("да", true) || it.equals("on", true) }
            else -> false
        }
        o.put(k, b)
    }

    private fun str(o: JSONObject, k: String, max: Int) {
        if (!o.has(k)) return
        val v = o.opt(k)
        if (v is String) return
        o.put(k, if (v == null || v == JSONObject.NULL) "" else v.toString().take(max))
    }

    private fun canon(v: Any?): String = when (v) {
        is JSONObject -> {
            val ks = ArrayList<String>()
            val it = v.keys()
            while (it.hasNext()) ks.add(it.next())
            ks.sort()
            ks.joinToString(",", "{", "}") { JSONObject.quote(it) + ":" + canon(v.get(it)) }
        }
        is JSONArray -> (0 until v.length()).joinToString(",", "[", "]") { canon(v.get(it)) }
        is String -> JSONObject.quote(v)
        else -> v.toString()
    }

    fun readText(cr: ContentResolver, uri: Uri): String {
        val inp = cr.openInputStream(uri) ?: throw Invalid("не удалось открыть файл")
        inp.use {
            val buf = ByteArrayOutputStream()
            val tmp = ByteArray(8192)
            var total = 0
            while (true) {
                val n = it.read(tmp)
                if (n < 0) break
                total += n
                if (total > MAX) throw Invalid("файл слишком большой (максимум 256 КБ)")
                buf.write(tmp, 0, n)
            }
            return String(buf.toByteArray(), Charsets.UTF_8)
        }
    }

    fun kind(text: String): String {
        val t = text.trim()
        if (!t.startsWith("{")) throw Invalid("это не файл PoiPaper")
        val o = try { JSONObject(t) } catch (e: Exception) { throw Invalid("файл повреждён") }
        return o.optString("format")
    }

    fun shapeJson(name: String, m: Mask): JSONObject {
        val o = JSONObject()
        o.put("name", clean(name, 24).ifEmpty { "Фигура" })
        o.put("rows", m.rows)
        val arr = JSONArray()
        for (r in 0 until m.rows) {
            val sb = StringBuilder()
            for (x in 0 until m.cols) sb.append(if (m.on[r * m.cols + x]) '1' else '0')
            arr.put(sb.toString())
        }
        o.put("data", arr)
        return o
    }

    fun poiToText(name: String, m: Mask): String {
        val o = shapeJson(name, m)
        o.put("format", "poi")
        o.put("v", 1)
        return o.toString()
    }

    private fun parseShape(o: JSONObject): Pair<String, Mask> {
        val name = clean(o.optString("name", "Фигура"), 24).ifEmpty { "Фигура" }
        val arr = o.optJSONArray("data") ?: throw Invalid("в файле нет данных фигуры")
        if (arr.length() < 4) throw Invalid("в файле нет данных фигуры")
        val rows = o.optInt("rows", arr.length()).coerceIn(4, 200)
        val on = BooleanArray(rows * Shapes.COLS)
        var any = false
        for (r in 0 until rows) {
            val src = arr.optString(minOf(r, arr.length() - 1), "")
            if (src.isEmpty()) continue
            val w = src.length
            for (x in 0 until Shapes.COLS) {
                // ширина строки может не совпасть, если фигуру сохранила другая версия —
                // тогда тянем по ближайшему столбцу, а не отклоняем файл
                val sx = if (w == Shapes.COLS) x else (x * w / Shapes.COLS).coerceIn(0, w - 1)
                val ch = src[sx]
                if (ch == '1' || ch == 'x' || ch == 'X' || ch == '■') { on[r * Shapes.COLS + x] = true; any = true }
            }
        }
        if (!any) throw Invalid("фигура пустая")
        return Pair(name, Mask(rows, on))
    }

    fun parsePoi(text: String): Pair<String, Mask> {
        if (text.length > MAX) throw Invalid("файл слишком большой")
        val t = text.trim()
        if (!t.startsWith("{")) throw Invalid("это не файл .poi")
        val o = try { JSONObject(t) } catch (e: Exception) { throw Invalid("файл повреждён") }
        if (o.optString("format") != "poi") throw Invalid("неверный формат .poi")
        return parseShape(o)
    }

    fun buildPoa(p: Prefs, shapeName: String, shape: Mask?, name: String, author: String, category: String, desc: String): String {
        val o = JSONObject()
        o.put("format", "poa")
        o.put("v", 1)
        o.put("name", clean(name, 32).ifEmpty { "Без названия" })
        o.put("author", clean(author, 24).ifEmpty { "аноним" })
        o.put("category", if (category in CATEGORIES) category else "Разное")
        o.put("description", clean(desc, 120))
        if (shape != null && (p.scene == 0 || (p.scene == 2 && p.target == 1)))
            o.put("shape", shapeJson(clean(shapeName, 24), shape))
        val s = JSONObject()
        s.put("color", p.colorInt)
        s.put("rainbow", p.rainbow)
        s.put("mode", p.mode)
        s.put("speed", p.speed.toDouble())
        s.put("depth", p.depth.toDouble())
        s.put("scale", p.scale.toDouble())
        s.put("lineW", p.lineW.toDouble())
        s.put("glow", p.glow)
        s.put("bg", p.bg)
        s.put("x", p.posX.toDouble())
        s.put("y", p.posY.toDouble())
        o.put("settings", s)
        val wl = JSONObject()
        wl.put("list", JSONArray(p.wJson))
        o.put("widgets", wl)
        val sc = JSONObject()
        sc.put("type", p.scene)
        sc.put("target", p.target)
        sc.put("density", p.density.toDouble())
        val wa = JSONArray()
        for (w in p.words.split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(14)) wa.put(clean(w, 18))
        sc.put("words", wa)
        sc.put("message", clean(p.message, 120))
        sc.put("label", clean(p.label, 14))
        if (p.modelId.startsWith("m:")) sc.put("model", (p.modelId.substring(2).toIntOrNull() ?: 0).coerceIn(0, 29))
        sc.put("modelStyle", p.modelStyle)
        o.put("scene", sc)
        val plain = JSONObject(o.toString())
        o.put("sum", Crypto.sha256(canon(plain)))
        return o.toString()
    }

    fun parsePoa(text: String): Poa {
        if (text.length > MAX) throw Invalid("файл слишком большой")
        val t = text.trim()
        if (!t.startsWith("{")) throw Invalid("это не файл .poa")
        val o = try { JSONObject(t) } catch (e: Exception) { throw Invalid("файл повреждён") }
        if (o.optString("format") != "poa") throw Invalid("неверный формат .poa")
        val ver = o.optInt("v", 1)
        if (ver > 9) throw Invalid("файл создан слишком новой версией приложения")

        // контрольная сумма проверяется до любой правки полей
        val sum = o.optString("sum", "")
        if (sum.isNotEmpty()) {
            val copy = JSONObject(t)
            copy.remove("sum")
            if (Crypto.sha256(canon(copy)) != sum) throw Invalid("файл изменён после создания (не совпала контрольная сумма)")
        }

        val name = clean(o.optString("name", ""), 32).ifEmpty { "Без названия" }
        val author = clean(o.optString("author", "аноним"), 24).ifEmpty { "аноним" }
        val cat = clean(o.optString("category", "Разное"), 24).let { if (it in CATEGORIES) it else "Разное" }
        val desc = clean(o.optString("description", ""), 120)

        var shapeName: String? = null
        var shape: Mask? = null
        if (o.has("shape")) {
            val so = o.optJSONObject("shape") ?: throw Invalid("поле «shape» повреждено")
            val r = parseShape(so)
            shapeName = r.first
            shape = r.second
        }

        var settings: JSONObject? = null
        if (o.has("settings")) {
            val s = o.optJSONObject("settings") ?: throw Invalid("поле «settings» повреждено")
            num(s, "color", Int.MIN_VALUE.toDouble(), Int.MAX_VALUE.toDouble())
            num(s, "mode", 0.0, 1.0)
            num(s, "speed", 0.2, 3.0)
            num(s, "depth", 0.0, 2.0)
            num(s, "scale", 0.4, 2.0)
            num(s, "lineW", 0.5, 3.0)
            // фон: 0 чёрный, 1 градиент, 2 сетка, 3 звёзды, 4 дождь — было 0..2, отсюда «bg вне диапазона»
            num(s, "bg", 0.0, 4.0)
            num(s, "x", 0.0, 1.0)
            num(s, "y", 0.0, 1.0)
            bool(s, "rainbow"); bool(s, "glow")
            settings = s
        }

        var widgets: JSONObject? = null
        if (o.has("widgets")) {
            val w = o.optJSONObject("widgets") ?: throw Invalid("поле «widgets» повреждено")
            val la = w.optJSONArray("list") ?: throw Invalid("список виджетов повреждён")
            if (la.length() > Widgets.MAX) throw Invalid("слишком много виджетов")
            for (k in 0 until la.length()) {
                val it = la.optJSONObject(k) ?: continue
                num(it, "t", 0.0, (Widgets.TYPES.size - 1).toDouble())
                num(it, "s", 0.0, 8.0)
                num(it, "c", Int.MIN_VALUE.toDouble(), Int.MAX_VALUE.toDouble())
                num(it, "c2", Int.MIN_VALUE.toDouble(), Int.MAX_VALUE.toDouble())
                num(it, "z", 0.4, 3.0)
                num(it, "x", 0.0, 1.0)
                num(it, "y", 0.0, 1.0)
                num(it, "a", 0.0, (Widgets.ANIMS.size - 1).toDouble())
                num(it, "f", 0.0, (Widgets.FONTS.size - 1).toDouble())
                num(it, "o", 0.2, 1.0)
                num(it, "pl", 0.0, 2.0)
                num(it, "r", -90.0, 90.0)
                bool(it, "g")
                num(it, "fx", 0.0, (Widgets.FX.size - 1).toDouble())
                num(it, "ex", 0.0, (ImageFx.EFFECTS.size - 1).toDouble())
                num(it, "pa", -180.0, 180.0)
                num(it, "pb", 0.0, 1.0)
                num(it, "sc", 0.0, 2.0)
                num(it, "tX", -60.0, 60.0)
                num(it, "tY", -60.0, 60.0)
                num(it, "zd", -1.0, 1.0)
                num(it, "sp", 0.2, 3.0)
                num(it, "ph", 0.0, 1.0)
                num(it, "bl", 0.0, 6.0)
                num(it, "sh", 0.0, 1.0)
                num(it, "gy", 0.0, 1.0)
                bool(it, "tpl")
                str(it, "tx", 80)
            }
            widgets = w
        }

        var scene: JSONObject? = null
        if (o.has("scene")) {
            val sc = o.optJSONObject("scene") ?: throw Invalid("поле «scene» повреждено")
            num(sc, "type", 0.0, (SCENES.size - 1).toDouble())
            num(sc, "target", 0.0, 1.0)
            num(sc, "density", 0.4, 1.5)
            num(sc, "model", 0.0, (Mesh.BUILTIN_NAMES.size - 1).toDouble())
            num(sc, "modelStyle", 0.0, 7.0)
            if (sc.has("words")) {
                val wa = sc.optJSONArray("words")
                if (wa != null && wa.length() > 14) throw Invalid("слишком много слов")
                if (wa != null) for (k in 0 until wa.length()) {
                    if (wa.opt(k) !is String) wa.put(k, "")
                    else wa.put(k, clean(wa.getString(k), 18))
                }
            }
            str(sc, "message", 120)
            str(sc, "label", 14)
            scene = sc
        }

        if (shape == null && settings == null && widgets == null && scene == null) throw Invalid("пак пустой")
        return Poa(name, author, cat, desc, shapeName, shape, settings, widgets, scene, sum.isNotEmpty())
    }

    fun items(p: Poa): List<Pair<String, String>> {
        val l = ArrayList<Pair<String, String>>()
        val sc = p.scene
        if (sc != null) l.add(Pair("scene", "Сцена: " + SCENES[sc.optInt("type", 0).coerceIn(0, SCENES.size - 1)]))
        if (p.shape != null) l.add(Pair("shape", "Фигура «" + p.shapeName + "»"))
        val s = p.settings
        if (s != null) {
            if (s.has("color") || s.has("rainbow")) l.add(Pair("color", "Цвет" + (if (s.optBoolean("rainbow")) " (радуга)" else "")))
            if (s.has("mode") || s.has("speed")) l.add(Pair("motion", "Движение и скорость"))
            if (s.has("depth") || s.has("lineW") || s.has("glow") || s.has("bg")) l.add(Pair("look", "Объём, линии, свечение, фон"))
            if (s.has("scale") || s.has("x") || s.has("y")) l.add(Pair("layout", "Размер и положение"))
        }
        val w = p.widgets
        if (w != null) l.add(Pair("widgets", "Виджеты: " + (w.optJSONArray("list")?.length() ?: 0) + " шт."))
        return l
    }

    fun applyPoa(p: Prefs, ctx: Context, poa: Poa, keys: Set<String>, persist: Boolean = true) {
        val s = poa.settings
        val w = poa.widgets
        val sc = poa.scene
        val sh = poa.shape
        if (sc != null && "scene" in keys) {
            p.scene = sc.optInt("type", 0).coerceIn(0, SCENES.size - 1)
            p.target = sc.optInt("target", 0).coerceIn(0, 1)
            p.density = sc.optDouble("density", 1.0).toFloat().coerceIn(0.4f, 1.5f)
            val wa = sc.optJSONArray("words")
            if (wa != null) {
                val l = ArrayList<String>()
                for (k in 0 until wa.length()) l.add(clean(wa.optString(k, ""), 18))
                p.words = l.filter { it.isNotEmpty() }.joinToString(",")
            }
            if (sc.has("message")) p.message = clean(sc.optString("message", ""), 120)
            if (sc.has("label")) p.label = clean(sc.optString("label", ""), 14)
            if (sc.has("model")) p.modelId = "m:" + sc.optInt("model", 0).coerceIn(0, Mesh.BUILTIN_NAMES.size - 1)
            if (sc.has("modelStyle")) p.modelStyle = sc.optInt("modelStyle", 0).coerceIn(0, 7)
        }
        if ("shape" in keys && sh != null) {
            if (persist) p.shapeA = Shapes.save(ctx, poa.shapeName ?: poa.name, sh)
            else {
                Shapes.tmp["m:preview"] = sh
                p.shapeA = "m:preview"
            }
        }
        if (s != null) {
            if ("color" in keys) {
                if (s.has("color")) p.colorInt = s.optInt("color", p.colorInt) or 0xFF000000.toInt()
                if (s.has("rainbow")) p.rainbow = s.optBoolean("rainbow", p.rainbow)
            }
            if ("motion" in keys) {
                if (s.has("mode")) p.mode = s.optInt("mode", p.mode).coerceIn(0, 1)
                if (s.has("speed")) p.speed = s.optDouble("speed", p.speed.toDouble()).toFloat().coerceIn(0.2f, 3f)
            }
            if ("look" in keys) {
                if (s.has("depth")) p.depth = s.optDouble("depth", p.depth.toDouble()).toFloat().coerceIn(0f, 2f)
                if (s.has("lineW")) p.lineW = s.optDouble("lineW", p.lineW.toDouble()).toFloat().coerceIn(0.5f, 3f)
                if (s.has("glow")) p.glow = s.optBoolean("glow", p.glow)
                if (s.has("bg")) p.bg = s.optInt("bg", p.bg).coerceIn(0, 4)
            }
            if ("layout" in keys) {
                if (s.has("scale")) p.scale = s.optDouble("scale", p.scale.toDouble()).toFloat().coerceIn(0.4f, 2f)
                if (s.has("x")) p.posX = s.optDouble("x", p.posX.toDouble()).toFloat().coerceIn(0f, 1f)
                if (s.has("y")) p.posY = s.optDouble("y", p.posY.toDouble()).toFloat().coerceIn(0f, 1f)
            }
        }
        if (w != null && "widgets" in keys) {
            val la = w.optJSONArray("list") ?: JSONArray()
            val out = JSONArray()
            for (k in 0 until la.length()) {
                val o = la.optJSONObject(k) ?: continue
                val wd = Widgets.fromJson(o)
                wd.text = clean(wd.text, 80)
                out.put(Widgets.toJson(wd))
            }
            p.wJson = out.toString()
        }
        p.stamp = System.currentTimeMillis()
    }
}