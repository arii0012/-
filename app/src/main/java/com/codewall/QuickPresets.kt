package com.codewall

/** Пресеты одного тапа на главной. */
object QuickPresets {
    data class Item(val title: String, val emoji: String, val apply: (Prefs) -> Unit)

    val ALL = listOf(
        Item("Киберпанк", "👾") { p ->
            p.scene = 0; p.shapeA = "g:star:8:50"; p.colorInt = 0xFFFF2A6D.toInt()
            p.multiColor = true; p.color2 = 0xFF00E5FF.toInt(); p.glow = true
            p.bg = 2; p.speed = 1.35f; p.postFx = 6; p.postFxStrength = 0.55f
            p.rainbow = false; p.shapeSpin = 0f; p.ambientFx = 6; p.ambientStrength = 0.7f
        },
        Item("Сакура", "🌸") { p ->
            p.scene = 3; p.colorInt = 0xFFFF8FC7.toInt(); p.glow = true
            p.speed = 0.85f; p.bg = 0; p.postFx = 3; p.postFxStrength = 0.3f
            p.rainbow = false; p.shapeSpin = 0f; p.multiColor = false; p.ambientFx = 3; p.ambientStrength = 0.75f
        },
        Item("Космос", "🌌") { p ->
            p.scene = 5; p.colorInt = 0xFFB07CFF.toInt(); p.glow = true
            p.speed = 0.7f; p.bg = 3; p.depth = 1.3f; p.shapeSpin = 0f
            p.postFx = 0; p.rainbow = true; p.ambientFx = 1; p.ambientStrength = 0.65f
        },
        Item("Минимализм", "⬜") { p ->
            p.scene = 0; p.shapeA = "b:1"; p.colorInt = 0xFFFFFFFF.toInt()
            p.glow = false; p.bg = 0; p.speed = 0.5f; p.lineW = 0.9f
            p.postFx = 0; p.rainbow = false; p.shapeSpin = 0f; p.multiColor = false
        },
        Item("Матрица", "🟢") { p ->
            p.scene = 6; p.colorInt = 0xFF4DFF88.toInt(); p.glow = true
            p.speed = 1.1f; p.bg = 4; p.postFx = 2; p.postFxStrength = 0.5f; p.shapeSpin = 0f; p.ambientFx = 4; p.ambientStrength = 0.55f
        },
        Item("Дыра", "🕳️") { p ->
            p.scene = 1; p.colorInt = 0xFF3DD6FF.toInt(); p.glow = true
            p.speed = 0.9f; p.shapeSpin = 0f; p.depth = 1.2f; p.postFx = 0; p.ambientFx = 2; p.ambientStrength = 0.8f
        }
    )

    fun apply(p: Prefs, i: Int) {
        val item = ALL.getOrNull(i) ?: return
        item.apply(p)
        p.stamp = System.currentTimeMillis()
    }
}
