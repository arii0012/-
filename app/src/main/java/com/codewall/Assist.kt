package com.codewall

/**
 * Локальный помощник: понимает короткие фразы без сети.
 * Gemini (если ключ жив) дополняет ответ; команды всё равно прогоняются через apply().
 */
object Assist {
    data class Result(val ok: Boolean, val msg: String)

    val EXAMPLES = listOf(
        "галактика",
        "синяя чёрная дыра",
        "матрица зелёная CRT",
        "3D кристалл медленно",
        "радуга на фигуре"
    )

    fun apply(p: Prefs, text: String): Result {
        val t = text.lowercase().trim()
        if (t.isEmpty()) return Result(false, "Напиши, что хочешь на обоях")

        var changed = false
        val notes = ArrayList<String>()

        // --- сцены (короткие слова тоже) ---
        fun scene(id: Int, name: String) { p.scene = id; notes += name; changed = true }
        when {
            t == "галактика" || "галактик" in t || "galaxy" in t || t == "космос" || "nebula" in t ->
                scene(5, "галактика")
            t == "планета" || "планет" in t || "planet" in t -> scene(4, "планета")
            "дыр" in t || "black hole" in t || "квазар" in t -> scene(1, "чёрная дыра")
            "сердц" in t || "heart" in t || "любов" in t -> scene(3, "сердце")
            "матриц" in t || "matrix" in t -> scene(6, "матрица")
            "подарок" in t || "gift" in t || "мишк" in t -> scene(2, "подарок")
            "ascii" in t || "асци" in t -> { p.scene = 8; p.asciiOn = true; notes += "ASCII"; changed = true }
            "3d" in t || "кристал" in t || "модель" in t || "mesh" in t -> {
                p.scene = 7; p.quality = minOf(p.quality, 1); notes += "3D"; changed = true
            }
            "фигур" in t || "код-фигур" in t || t == "код" || "shape" in t -> scene(0, "код-фигура")
            "фото" in t || "видео" in t -> notes += "медиа: вкладка Вид → Фото/Видео"
        }

        // --- темы по имени ---
        val themeHit = Themes.ALL.firstOrNull { th ->
            th.name.lowercase() in t || t in th.name.lowercase()
        }
        if (themeHit != null) {
            try {
                Themes.apply(p, themeHit)
                notes += "тема «${themeHit.name}»"
                changed = true
            } catch (_: Exception) {}
        }

        // --- фигуры (простые) ---
        when {
            "звезд" in t || "star" in t -> { p.shapeA = "g:star:8:50"; p.scene = 0; notes += "звезда"; changed = true }
            "круг" in t || "шар" in t || "sphere" in t -> { p.shapeA = "b:1"; p.scene = 0; notes += "шар"; changed = true }
            "квадрат" in t || "cube" in t -> { p.shapeA = "b:0"; p.scene = 0; notes += "куб-сетка"; changed = true }
            "череп" in t || "skull" in t -> { p.shapeA = "b:4"; p.scene = 0; notes += "череп"; changed = true }
            "сердце из" in t || "heart shape" in t -> { p.shapeA = "b:2"; p.scene = 0; notes += "сердце-фигура"; changed = true }
        }

        // --- цвета / перелив ---
        fun setColor(c: Int, name: String) {
            p.colorInt = c; notes += name; changed = true
        }
        when {
            "радуг" in t || "перелив" in t || "rainbow" in t || "iridescent" in t -> {
                p.rainbow = true; notes += "перелив радуги"; changed = true
            }
            "без радуг" in t || "без перелив" in t -> {
                p.rainbow = false; notes += "без радуги"; changed = true
            }
            "мульти" in t || "два цвет" in t || "три цвет" in t -> {
                p.multiColor = true; notes += "несколько цветов"; changed = true
            }
            "красно-зелен" in t || "красно зелен" in t -> {
                p.multiColor = true; p.colorInt = 0xFFFF2D2D.toInt(); p.color2 = 0xFF22C55E.toInt()
                notes += "красно-зелёный"; changed = true
            }
            "неон" in t -> {
                p.multiColor = true; p.colorInt = 0xFF3DD6FF.toInt(); p.color2 = 0xFFB07CFF.toInt()
                p.glow = true; notes += "неон"; changed = true
            }
            "красн" in t || "scarlet" in t || "red" in t -> setColor(0xFFFF2D2D.toInt(), "красный")
            "зелён" in t || "зелен" in t || "green" in t -> setColor(0xFF22C55E.toInt(), "зелёный")
            "син" in t || "blue" in t || "голуб" in t -> setColor(0xFF3B82F6.toInt(), "синий")
            "фиолет" in t || "purple" in t -> setColor(0xFFB07CFF.toInt(), "фиолетовый")
            "розов" in t || "pink" in t -> setColor(0xFFFF5DA8.toInt(), "розовый")
            "золот" in t || "gold" in t -> setColor(0xFFFFD84D.toInt(), "золотой")
            "бел" in t || "white" in t -> setColor(0xFFFFFFFF.toInt(), "белый")
            "оранж" in t || "orange" in t -> setColor(0xFFFF8A3D.toInt(), "оранжевый")
            "бирюз" in t || "cyan" in t -> setColor(0xFF2DE2E6.toInt(), "бирюзовый")
        }

        // --- движение ---
        when {
            "быстр" in t || "fast" in t -> { p.speed = 1.7f; notes += "быстро"; changed = true }
            "медлен" in t || "slow" in t || "спокойн" in t -> { p.speed = 0.55f; notes += "медленно"; changed = true }
            ("враща" in t || "крут" in t || "spin" in t) && "без" !in t && "не " !in t -> {
                p.shapeSpin = 40f; if (p.scene == 7) p.modelSpin = 0.8f
                notes += "вращение"; changed = true
            }
            "без вращ" in t || "не крут" in t || "стоп" in t -> {
                p.shapeSpin = 0f; p.modelSpin = 0f; notes += "без вращения"; changed = true
            }
        }

        // --- эффекты / ambient ---
        when {
            "crt" in t || "scanline" in t || "ретро" in t -> {
                p.postFx = 2; p.postFxStrength = 0.55f; notes += "CRT"; changed = true
            }
            "глитч" in t || "glitch" in t -> {
                p.postFx = 6; p.postFxStrength = 0.5f; notes += "glitch"; changed = true
            }
            "holo" in t || "голограм" in t -> {
                p.postFx = 7; notes += "holo"; changed = true
            }
            "без эффект" in t || "выкл эффект" in t || "без шейдер" in t -> {
                p.postFx = 0; p.ambientFx = 0; notes += "эффекты выкл"; changed = true
            }
            "орбит" in t -> { p.ambientFx = 1; notes += "орбиты"; changed = true }
            "пульсар" in t || "пульс" in t -> { p.ambientFx = 2; notes += "пульсар"; changed = true }
            "сияни" in t || "aurora" in t -> { p.ambientFx = 3; notes += "сияние"; changed = true }
            "искр" in t -> { p.ambientFx = 4; notes += "искры"; changed = true }
            "спирал" in t -> { p.ambientFx = 6; notes += "спираль"; changed = true }
            "свечен" in t || "glow" in t -> { p.glow = true; notes += "свечение"; changed = true }
        }

        // --- качество / лаги ---
        when {
            "легк" in t || "без лаг" in t || "оптимиз" in t || "fps" in t -> {
                p.quality = 0; p.postFx = minOf(p.postFx, 4); p.ambientFx = 0
                notes += "режим производительности"; changed = true
            }
        }

        p.stamp = System.currentTimeMillis()
        return if (changed) Result(true, "Сделано: " + notes.distinct().joinToString(", "))
        else Result(false, "Не понял. Примеры: " + EXAMPLES.take(3).joinToString(" · "))
    }
}
