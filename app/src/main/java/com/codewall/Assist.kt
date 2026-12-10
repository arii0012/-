package com.codewall

/**
 * Простой «локальный мозг» без облака:
 * понимает короткие фразы и крутит Prefs.
 *
 * КАК ПОДКЛЮЧИТЬ НАСТОЯЩИЙ AI (когда будет ключ):
 * 1) В local.properties: AI_API_KEY=sk-...
 * 2) AI_BASE_URL=https://api.openai.com/v1
 * 3) Добавить AiClient.kt: POST /chat/completions → текст → Assist.apply()
 * Sell.app ключи (SELL-15-…) для AI не подходят — это ключи магазина.
 *
 * Простой помощник без нейросети: понимает короткие фразы
 * и настраивает Prefs (цвета, сцену, скорость, эффекты).
 */
object Assist {
    data class Result(val ok: Boolean, val msg: String)

    fun apply(p: Prefs, text: String): Result {
        val t = text.lowercase().trim()
        if (t.isEmpty()) return Result(false, "Напиши, что хочешь на обоях")

        var changed = false
        val notes = ArrayList<String>()

        // сцены
        when {
            listOf("черн", "дыр", "black hole", "quasar", "квазар").any { it in t } -> {
                p.scene = 1; notes += "чёрная дыра"; changed = true
            }
            listOf("планет", "planet", "луна", "moon").any { it in t } -> {
                p.scene = 4; notes += "планета"; changed = true
            }
            listOf("галактик", "galaxy", "космос", "space").any { it in t } -> {
                p.scene = 5; notes += "галактика"; changed = true
            }
            listOf("сердц", "heart", "любов").any { it in t } -> {
                p.scene = 3; notes += "сердце"; changed = true
            }
            listOf("матриц", "matrix", "код").any { it in t } -> {
                p.scene = 6; notes += "матрица"; changed = true
            }
            listOf("видео", "video", "клип").any { it in t } -> {
                notes += "видео: выбери «Своё видео» во вкладке Вид"; changed = true
            }
            listOf("ascii", "асции", "текст из фото").any { it in t } -> {
                p.scene = 8; p.asciiOn = true; notes += "ASCII"; changed = true
            }
            listOf("3d", "кристал", "модель").any { it in t } -> {
                p.scene = 7; notes += "3D"; changed = true
            }
            listOf("фигур", "код-фигур", "shape").any { it in t } -> {
                p.scene = 0; notes += "код-фигура"; changed = true
            }
        }

        // цвета
        fun setColor(c: Int, name: String) {
            p.colorInt = c; p.rainbow = false; notes += name; changed = true
        }
        when {
            listOf("радуг", "rainbow", "перелив").any { it in t } -> {
                p.rainbow = true; notes += "радуга"; changed = true
            }
            listOf("красно-зелен", "красно зелен", "red-green", "red green").any { it in t } -> {
                p.multiColor = true
                p.colorInt = 0xFFFF2D2D.toInt()
                p.color2 = 0xFF22C55E.toInt()
                notes += "красно-зелёный"; changed = true
            }
            listOf("сине-фиолет", "neon", "неон").any { it in t } -> {
                p.multiColor = true
                p.colorInt = 0xFF3DD6FF.toInt()
                p.color2 = 0xFFB07CFF.toInt()
                notes += "неон"; changed = true
            }
            "красн" in t || "red" in t -> setColor(0xFFFF2D2D.toInt(), "красный")
            "зелён" in t || "зелен" in t || "green" in t -> setColor(0xFF22C55E.toInt(), "зелёный")
            "син" in t || "blue" in t -> setColor(0xFF3B82F6.toInt(), "синий")
            "фиолет" in t || "purple" in t -> setColor(0xFFB07CFF.toInt(), "фиолетовый")
            "розов" in t || "pink" in t -> setColor(0xFFFF5DA8.toInt(), "розовый")
            "золот" in t || "gold" in t -> setColor(0xFFFFD84D.toInt(), "золотой")
            "бел" in t || "white" in t -> setColor(0xFFFFFFFF.toInt(), "белый")
            "оранж" in t || "orange" in t -> setColor(0xFFFF8A3D.toInt(), "оранжевый")
        }

        // движение
        when {
            listOf("быстр", "fast", "ускор").any { it in t } -> {
                p.speed = 1.8f; notes += "быстро"; changed = true
            }
            listOf("медлен", "slow", "спокойн").any { it in t } -> {
                p.speed = 0.55f; notes += "медленно"; changed = true
            }
            listOf("враща", "крут", "spin", "rotate").any { it in t } -> {
                p.shapeSpin = 45f; notes += "вращение"; changed = true
            }
            listOf("без вращ", "не крут", "стоп вращ").any { it in t } -> {
                p.shapeSpin = 0f; notes += "без вращения"; changed = true
            }
        }

        // эффекты
        when {
            listOf("scanline", "crt", "ретро").any { it in t } -> {
                p.postFx = 2; p.postFxStrength = 0.6f; notes += "CRT"; changed = true
            }
            listOf("глитч", "glitch").any { it in t } -> {
                p.postFx = 6; notes += "glitch"; changed = true
            }
            listOf("holo", "голограм").any { it in t } -> {
                p.postFx = 7; notes += "holo"; changed = true
            }
            listOf("без эффект", "выкл эффект").any { it in t } -> {
                p.postFx = 0; notes += "эффекты выкл"; changed = true
            }
            listOf("свечен", "glow").any { it in t } -> {
                p.glow = true; notes += "свечение"; changed = true
            }
        }

        p.stamp = System.currentTimeMillis()
        return if (!changed) Result(false, "Не понял. Пример: «красная чёрная дыра с вращением»")
        else Result(true, "Готово: " + notes.joinToString(" · "))
    }

    val EXAMPLES = listOf(
        "видео обои",
        "красная чёрная дыра с вращением",
        "красно-зелёная галактика",
        "неоновая планета медленно",
        "радужное сердце",
        "CRT матрица",
        "синий 3D кристалл"
    )
}
