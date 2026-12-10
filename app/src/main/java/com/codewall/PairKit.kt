package com.codewall

/** Готовые пары: lockScene → scene (home). */
object PairKit {
    class Tpl(
        val name: String,
        val lock: Int,
        val home: Int,
        val style: Int,
        val lockCol: Int,
        val homeCol: Int,
        val lockBright: Float = 1f,
        val model: String? = null,
        val planet: Int = -1
    )

    val ALL = listOf(
        Tpl("Матрица → Сердце", 6, 3, 0, 0xFF4DFF88.toInt(), 0xFFFF5DA8.toInt()),
        Tpl("Чёрная дыра → Галактика", 1, 5, 1, 0xFFFF8A3D.toInt(), 0xFFB07CFF.toInt()),
        Tpl("Код → 3D-кристалл", 0, 7, 3, 0xFF4DFF88.toInt(), 0xFF7FD6FF.toInt(), 1f, "m:0"),
        Tpl("Галактика → Планета", 5, 4, 2, 0xFF6C8CFF.toInt(), 0xFF3DD6FF.toInt(), 0.7f, null, 0),
        Tpl("Матрица → Фигура", 6, 0, 2, 0xFF4DFF88.toInt(), 0xFF4DFF88.toInt()),
        Tpl("Планета → Галактика", 4, 5, 1, 0xFFFFB04D.toInt(), 0xFF7FD6FF.toInt(), 0.8f),
        Tpl("Дыра → Планета", 1, 4, 1, 0xFF3DD6FF.toInt(), 0xFFFFB04D.toInt()),
        Tpl("Сердце → Подарок", 3, 2, 0, 0xFFFF5DA8.toInt(), 0xFFFF8FC7.toInt()),
        Tpl("3D → Космос (галактика)", 7, 5, 2, 0xFF7FD6FF.toInt(), 0xFFB07CFF.toInt(), 1f, "m:0"),
        Tpl("Фигура → ASCII", 0, 8, 0, 0xFF4DFF88.toInt(), 0xFFFFFFFF.toInt())
    )

    fun apply(p: Prefs, t: Tpl) {
        p.pair = true
        p.scene = t.home.coerceIn(0, 8)
        p.lockScene = t.lock.coerceIn(0, 8)
        p.pairStyle = t.style.coerceIn(0, 3)
        p.lockScale = 0.55f
        p.lockX = 0.5f
        p.lockY = 0.4f
        p.lockBright = t.lockBright.coerceIn(0.2f, 1f)
        if (t.lockCol != 0) {
            p.lockColorOn = true
            p.lockColor = t.lockCol
        } else p.lockColorOn = false
        if (t.homeCol != 0) p.colorInt = t.homeCol
        if (t.model != null) {
            p.modelId = t.model
            p.modelStyle = 0
            p.modelSpin = 0f
        }
        if (t.planet >= 0) p.planetStyle = t.planet
        p.stamp = System.currentTimeMillis()
    }

    fun swap(p: Prefs) {
        val hs = p.scene
        val ls = if (p.lockScene >= 0) p.lockScene else p.scene
        val hScale = p.scale; val hX = p.posX; val hY = p.posY; val hB = p.bright
        p.scene = ls; p.lockScene = hs
        p.scale = p.lockScale; p.posX = p.lockX; p.posY = p.lockY; p.bright = p.lockBright
        p.lockScale = hScale; p.lockX = hX; p.lockY = hY; p.lockBright = hB
        if (p.lockColorOn) {
            val hc = p.colorInt; p.colorInt = p.lockColor; p.lockColor = hc
        }
        p.stamp = System.currentTimeMillis()
    }

    fun copyHomeToLock(p: Prefs) {
        p.lockScene = -1
        p.lockScale = p.scale; p.lockX = p.posX; p.lockY = p.posY; p.lockBright = p.bright
        p.lockColorOn = false
        p.stamp = System.currentTimeMillis()
    }
}
