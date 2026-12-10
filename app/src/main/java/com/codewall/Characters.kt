package com.codewall

/**
 * Каталог «Персонажи»: вселенные → герои с процедурными настройками сцены.
 * Не хранит картинки — только цвет, свечение, стиль, подпись и подсказки эффектов.
 * Расширяется новыми Universe / Hero без ломки Prefs.
 */
object Characters {

    data class Hero(
        val name: String,
        val tag: String,
        val color: Int,
        val glow: Boolean = true,
        val speed: Float = 1f,
        val depth: Float = 1f,
        val rainbow: Boolean = false,
        val scene: Int = 0,
        val styleHint: String = "Аниме"
    )

    data class Universe(
        val title: String,
        val subtitle: String,
        val heroes: List<Hero>
    )

    /** 7 мгновенных стилей рендера (подписи для UI). */
    val STYLES = listOf(
        "Аниме", "Манга", "Кино", "Реал", "Неон", "Киберпанк",
        "Чиби", "Акварель", "Тушь", "Голограмма", "ASCII", "3D"
    )

    val ALL: List<Universe> = listOf(
        Universe(
            "Ван-Пис", "One Piece · 10 героев",
            listOf(
                Hero("Луффи 5 Гир", "белые молнии", 0xFFFFF4C2.toInt(), true, 1.4f, 1.1f, false, 0, "Аниме"),
                Hero("Зоро Асура", "зелёные разрезы", 0xFF4DFF88.toInt(), true, 1.1f, 1f, false, 0, "Манга"),
                Hero("Санджи", "Ифрит Джемб", 0xFFFF6A00.toInt(), true, 1.3f, 0.9f, false, 0, "Аниме"),
                Hero("Шанкс", "королевская воля", 0xFFE10600.toInt(), true, 0.8f, 1.2f, false, 1, "Аниме"),
                Hero("Ло Room", "голубая сфера", 0xFF3DD6FF.toInt(), true, 1f, 1.3f, false, 4, "Голограмма"),
                Hero("Эйс", "пламя", 0xFFFF4D00.toInt(), true, 1.5f, 1f, true, 0, "Аниме"),
                Hero("Сабо", "драконье дыхание", 0xFFB07CFF.toInt(), true, 1.2f, 1f, false, 0, "Аниме"),
                Hero("Робин", "цветы", 0xFFFF8FC7.toInt(), false, 0.7f, 0.8f, false, 3, "Манга"),
                Hero("Ямато", "лёд и молнии", 0xFF7FD6FF.toInt(), true, 1.1f, 1.1f, false, 0, "Аниме"),
                Hero("Кайдо", "дракон", 0xFF2ECC71.toInt(), true, 0.6f, 1.4f, false, 5, "3D-Объём")
            )
        ),
        Universe(
            "Сага о Винланде", "Vinland Saga · север",
            listOf(
                Hero("Торфинн", "клинки и ветер", 0xFFC0D0E0.toInt(), false, 1.2f, 1f, false, 0, "Манга"),
                Hero("Аскеладд", "хитрость", 0xFFD4AF37.toInt(), true, 0.9f, 1f, false, 0, "Манга"),
                Hero("Торкелль", "сила", 0xFFFF6A00.toInt(), true, 0.7f, 1.2f, false, 0, "3D-Объём"),
                Hero("Кнуд", "корона", 0xFFFFD84D.toInt(), true, 0.6f, 0.9f, false, 0, "Аниме"),
                Hero("Торс", "воин", 0xFF8B5E3C.toInt(), false, 0.8f, 1.1f, false, 0, "Манга"),
                Hero("Эйнар", "пшеница", 0xFFE8D5A3.toInt(), false, 0.5f, 0.8f, false, 0, "Манга"),
                Hero("Хильда", "лук", 0xFF7FA38B.toInt(), false, 1f, 0.9f, false, 0, "Аниме"),
                Hero("Флоки", "снег", 0xFFE6E9F7.toInt(), true, 0.8f, 1f, false, 5, "Голограмма")
            )
        ),
        Universe(
            "Адский рай", "Jigokuraku · Тао",
            listOf(
                Hero("Габимару", "пламя ниндзюцу", 0xFFFF2A2A.toInt(), true, 1.5f, 1.1f, false, 0, "Аниме"),
                Hero("Сагири", "катана и цветы", 0xFFFFB6C1.toInt(), true, 1.1f, 0.9f, false, 0, "Манга"),
                Hero("Юзуриха", "яд", 0xFF9B59B6.toInt(), true, 1f, 1f, false, 0, "Аниме"),
                Hero("Аза Чобей", "ярость", 0xFFE74C3C.toInt(), true, 1.3f, 1.2f, false, 0, "Глитч"),
                Hero("Тома", "сила", 0xFF3498DB.toInt(), false, 0.9f, 1.1f, false, 0, "3D-Объём"),
                Hero("Шион", "тик", 0xFFF1C40F.toInt(), true, 1.2f, 0.8f, false, 0, "Пиксель"),
                Hero("Мэй", "цветы Котаку", 0xFFFF69B4.toInt(), true, 0.7f, 0.9f, true, 3, "Аниме"),
                Hero("Тенсен", "золотое Тао", 0xFFFFD700.toInt(), true, 0.8f, 1.3f, true, 1, "Голограмма")
            )
        ),
        Universe(
            "Магическая битва", "Jujutsu Kaisen",
            listOf(
                Hero("Годжо", "бесконечность", 0xFF7FD6FF.toInt(), true, 1.2f, 1.4f, true, 1, "Голограмма"),
                Hero("Сукуна", "проклятье", 0xFFE10600.toInt(), true, 1.4f, 1.2f, false, 0, "Глитч"),
                Hero("Мегуми", "тени", 0xFF4A5568.toInt(), true, 0.9f, 1.1f, false, 0, "Манга"),
                Hero("Юджи", "энергия", 0xFFFF6B35.toInt(), true, 1.3f, 1f, false, 0, "Аниме"),
                Hero("Тоджи", "инвентарь", 0xFF2D3436.toInt(), false, 1.5f, 1f, false, 0, "Манга"),
                Hero("Нобара", "гвозди", 0xFFE84393.toInt(), true, 1.1f, 0.9f, false, 0, "Аниме"),
                Hero("Махито", "душа", 0xFF81ECEC.toInt(), true, 1f, 1.2f, true, 5, "Глитч"),
                Hero("Гэто", "проклятья", 0xFF6C5CE7.toInt(), true, 0.8f, 1.3f, false, 1, "Голограмма"),
                Hero("Нанами", "соотношение", 0xFFFDCB6E.toInt(), false, 0.9f, 1f, false, 0, "Манга"),
                Hero("Юта", "Рика", 0xFFDFE6E9.toInt(), true, 1f, 1.1f, false, 0, "Аниме")
            )
        ),
        Universe(
            "Клинок, рассекающий демонов", "Demon Slayer",
            listOf(
                Hero("Танджиро", "вода / солнце", 0xFF0984E3.toInt(), true, 1.2f, 1f, false, 0, "Аниме"),
                Hero("Зеницу", "молния", 0xFFF9CA24.toInt(), true, 1.6f, 0.9f, true, 0, "Аниме"),
                Hero("Иноске", "зверь", 0xFF6AB04A.toInt(), true, 1.4f, 1.1f, false, 0, "Манга"),
                Hero("Незуко", "кровь", 0xFFFF6B81.toInt(), true, 0.7f, 1f, false, 3, "Аниме"),
                Hero("Ренгоку", "пламя", 0xFFFF7F50.toInt(), true, 1.3f, 1.2f, true, 0, "Аниме"),
                Hero("Гию", "вода", 0xFF74B9FF.toInt(), true, 1f, 1f, false, 0, "Манга"),
                Hero("Шинобу", "яд", 0xFFA29BFE.toInt(), true, 1.2f, 0.8f, false, 0, "Аниме"),
                Hero("Муичиро", "туман", 0xFFDFE6E9.toInt(), true, 0.9f, 1.1f, false, 5, "Голограмма"),
                Hero("Тенген", "звук", 0xFFFFD700.toInt(), true, 1.5f, 1f, true, 0, "Пиксель"),
                Hero("Музан", "тьма", 0xFF2D3436.toInt(), true, 0.6f, 1.4f, false, 1, "Глитч")
            )
        ),
        Universe(
            "Наруто", "Naruto Shippuden",
            listOf(
                Hero("Наруто", "расенган", 0xFFFFA502.toInt(), true, 1.3f, 1f, false, 0, "Аниме"),
                Hero("Саске", "катон / амэтерасу", 0xFF5F27CD.toInt(), true, 1.2f, 1.1f, false, 0, "Манга"),
                Hero("Итачи", "цукуёми", 0xFFEE5A24.toInt(), true, 0.8f, 1.2f, false, 1, "Голограмма"),
                Hero("Какаши", "чидори", 0xFF7F8C8D.toInt(), true, 1.1f, 1f, false, 0, "Аниме"),
                Hero("Мадара", "лимнобо", 0xFF2C3E50.toInt(), true, 0.7f, 1.4f, true, 5, "3D-Объём"),
                Hero("Обито", "камуи", 0xFFE74C3C.toInt(), true, 1f, 1.2f, false, 1, "Глитч"),
                Hero("Минато", "хираишин", 0xFFF1C40F.toInt(), true, 1.7f, 0.9f, false, 0, "Аниме"),
                Hero("Пейн", "шина", 0xFF8E44AD.toInt(), true, 0.9f, 1.3f, false, 1, "Голограмма"),
                Hero("Гаара", "песок", 0xFFE67E22.toInt(), true, 0.8f, 1.1f, false, 0, "3D-Объём"),
                Hero("Джирайя", "сэннин", 0xFF27AE60.toInt(), true, 1f, 1f, false, 0, "Манга")
            )
        ),
        Universe(
            "Поднятие уровня в одиночку", "Solo Leveling",
            listOf(
                Hero("Сон Джин-Ву", "Теневой Монарх", 0xFF6C5CE7.toInt(), true, 1.2f, 1.4f, false, 1, "Голограмма"),
                Hero("Игрис", "рыцарь", 0xFFE17055.toInt(), true, 1f, 1.2f, false, 0, "3D-Объём"),
                Hero("Беру", "муравей", 0xFF00B894.toInt(), true, 1.4f, 1f, false, 0, "Пиксель"),
                Hero("Чха Хэ Ин", "свет", 0xFFFFF5BA.toInt(), true, 1.1f, 0.9f, true, 0, "Аниме"),
                Hero("Томас Андре", "сила", 0xFFFD79A8.toInt(), true, 0.8f, 1.3f, false, 0, "3D-Объём"),
                Hero("Го Гун Хи", "лук", 0xFF74B9FF.toInt(), false, 1.2f, 0.9f, false, 0, "Манга"),
                Hero("Барука", "зверь", 0xFF2D3436.toInt(), true, 1.3f, 1.1f, false, 0, "Глитч"),
                Hero("Антарес", "дракон", 0xFFD63031.toInt(), true, 0.7f, 1.5f, true, 5, "Голограмма")
            )
        ),
        Universe(
            "Блич", "Bleach",
            listOf(
                Hero("Ичиго", "банкai", 0xFFFF6B6B.toInt(), true, 1.4f, 1.1f, false, 0, "Аниме"),
                Hero("Айзен", "кёка суйгецу", 0xFFA29BFE.toInt(), true, 0.8f, 1.3f, true, 1, "Голограмма"),
                Hero("Улькиорра", "вуаль", 0xFF636E72.toInt(), true, 1f, 1.2f, false, 5, "Глитч"),
                Hero("Гриммджоу", "пантера", 0xFF00CEC9.toInt(), true, 1.5f, 1f, false, 0, "Аниме"),
                Hero("Бьякуя", "сэмбонзакура", 0xFFFFB8B8.toInt(), true, 1.1f, 1f, true, 3, "Аниме"),
                Hero("Кенпачи", "бой", 0xFF2D3436.toInt(), true, 1.2f, 1.2f, false, 0, "Манга"),
                Hero("Тоширо", "лёд", 0xFF81ECEC.toInt(), true, 1.3f, 0.9f, false, 0, "Аниме"),
                Hero("Ямамото", "пламя", 0xFFFF7675.toInt(), true, 0.6f, 1.4f, true, 0, "3D-Объём"),
                Hero("Йоруичи", "молния", 0xFFFDCB6E.toInt(), true, 1.6f, 0.9f, false, 0, "Аниме"),
                Hero("Киске", "хаос", 0xFFE17055.toInt(), true, 1.1f, 1.1f, true, 0, "Глитч")
            )
        ),
        Universe(
            "Кино и киберпанк", "Легенды экрана",
            listOf(
                Hero("Дэвид Мартинес", "Sandevistan", 0xFFFCEE09.toInt(), true, 1.5f, 1.1f, true, 0, "Голограмма"),
                Hero("Люси", "сеть", 0xFFFF2A6D.toInt(), true, 1f, 1f, true, 5, "Кибер-Голограмма"),
                Hero("Офицер K", "дождь", 0xFF7F8C8D.toInt(), false, 0.7f, 1.1f, false, 0, "Манга"),
                Hero("Нео", "матрица", 0xFF4DFF88.toInt(), true, 1.2f, 1.2f, false, 6, "ASCII"),
                Hero("Джокер", "хаос", 0xFFE10600.toInt(), true, 1.1f, 1f, false, 0, "Глитч"),
                Hero("Бэтмен", "тьма", 0xFF2C3E50.toInt(), true, 0.8f, 1.3f, false, 1, "3D-Объём"),
                Hero("Джон Уик", "карандаш", 0xFFB0B8C0.toInt(), false, 1.3f, 1f, false, 0, "Манга"),
                Hero("Рей", "Ева", 0xFF74B9FF.toInt(), true, 0.9f, 1.1f, false, 5, "Голограмма")
            )
        ),
        Universe("Моб Психо 100", "взрыв 100%", listOf(
            Hero("Шигео ???%", "психо-взрыв", 0xFFFF6B6B.toInt(), true, 1.5f, 1.3f, true, 0, "Глитч"),
            Hero("Рейген", "дух", 0xFFF8EFBA.toInt(), false, 0.7f, 0.9f, false, 0, "Манга"),
            Hero("Рицу", "контроль", 0xFF74B9FF.toInt(), true, 1.1f, 1f, false, 0, "Аниме"),
            Hero("Теруки", "эго", 0xFFFDCB6E.toInt(), true, 1.2f, 1f, false, 0, "Аниме"),
            Hero("Ямочки", "зло", 0xFF2D3436.toInt(), true, 0.9f, 1.2f, false, 1, "Глитч"),
            Hero("Шо", "спираль", 0xFFA29BFE.toInt(), true, 1.3f, 1.1f, true, 5, "Голограмма"),
            Hero("Серизава", "ярость", 0xFFE17055.toInt(), true, 1.4f, 1.1f, false, 0, "Аниме"),
            Hero("Могами", "тьма", 0xFF636E72.toInt(), true, 0.8f, 1.3f, false, 1, "Глитч")
        )),
        Universe("Охотник × Охотник", "Hunter × Hunter", listOf(
            Hero("Гон", "джаджанкен", 0xFF55E6C1.toInt(), true, 1.3f, 1f, false, 0, "Аниме"),
            Hero("Киллуа", "божья скорость", 0xFF74B9FF.toInt(), true, 1.7f, 0.9f, true, 0, "Аниме"),
            Hero("Курапика", "цепи", 0xFFF9CA24.toInt(), true, 1.1f, 1.1f, false, 0, "Манга"),
            Hero("Хисока", "банджи", 0xFFFF6B81.toInt(), true, 1.2f, 1f, true, 0, "Глитч"),
            Hero("Меруэм", "король", 0xFFA3CB38.toInt(), true, 0.7f, 1.4f, false, 1, "3D-Объём"),
            Hero("Нетеро", "бодхисаттва", 0xFFDFE6E9.toInt(), true, 1.5f, 1.2f, true, 0, "Голограмма"),
            Hero("Куроро", "паутина", 0xFF2D3436.toInt(), true, 0.9f, 1.2f, false, 0, "Манга"),
            Hero("Феитан", "боль", 0xFFB33939.toInt(), true, 1.4f, 1f, false, 0, "Глитч")
        )),
        Universe("Стальной алхимик", "Fullmetal Alchemist", listOf(
            Hero("Эдвард", "алхимия", 0xFFE17055.toInt(), true, 1.2f, 1f, true, 0, "Аниме"),
            Hero("Альфонс", "броня", 0xFFB2BEC3.toInt(), true, 0.8f, 1.2f, false, 7, "3D-Объём"),
            Hero("Рой Мустанг", "огонь", 0xFFFF6B35.toInt(), true, 1.4f, 1.1f, true, 0, "Аниме"),
            Hero("Риза", "снайпер", 0xFFF8EFBA.toInt(), false, 1f, 0.9f, false, 0, "Манга"),
            Hero("Шрам", "разрушение", 0xFF2D3436.toInt(), true, 1.1f, 1.2f, false, 0, "Глитч"),
            Hero("Брэдли", "гнев", 0xFF6D214F.toInt(), true, 1.3f, 1.1f, false, 0, "Манга"),
            Hero("Грид", "алчность", 0xFF218C74.toInt(), true, 1f, 1.1f, false, 0, "Аниме"),
            Hero("Отец", "гомункул", 0xFF2C3A47.toInt(), true, 0.6f, 1.4f, false, 1, "Голограмма")
        )),
        Universe("Re:Zero", "с нуля", listOf(
            Hero("Субару", "возврат смертью", 0xFF2D3436.toInt(), true, 1.1f, 1.2f, false, 1, "Глитч"),
            Hero("Эмилия", "лёд", 0xFFA29BFE.toInt(), true, 0.9f, 1f, true, 0, "Аниме"),
            Hero("Рем", "цепной шар", 0xFF74B9FF.toInt(), true, 1.2f, 1f, false, 0, "Аниме"),
            Hero("Рам", "ветер", 0xFFFF7675.toInt(), true, 1.2f, 0.9f, false, 0, "Аниме"),
            Hero("Беатрис", "библиотека", 0xFFFFEAA7.toInt(), true, 0.7f, 1.1f, true, 5, "Голограмма"),
            Hero("Ехидна", "жадность", 0xFFDFE6E9.toInt(), true, 0.8f, 1.2f, false, 1, "Манга"),
            Hero("Райнхард", "меч", 0xFFFF6B6B.toInt(), true, 1.5f, 1.1f, true, 0, "Аниме"),
            Hero("Сателла", "зависть", 0xFF6C5CE7.toInt(), true, 0.6f, 1.4f, true, 1, "Глитч")
        )),
        Universe("Атака Титанов", "Attack on Titan", listOf(
            Hero("Эрен", "атакующий", 0xFF2D3436.toInt(), true, 1.2f, 1.3f, false, 0, "Манга"),
            Hero("Леви", "клинок", 0xFF636E72.toInt(), true, 1.6f, 1f, false, 0, "Манга"),
            Hero("Микаса", "шарф", 0xFFE17055.toInt(), true, 1.3f, 1f, false, 0, "Аниме"),
            Hero("Армин", "стратег", 0xFFF9CA24.toInt(), false, 0.8f, 0.9f, false, 0, "Аниме"),
            Hero("Райнер", "броня", 0xFFB2BEC3.toInt(), true, 0.7f, 1.3f, false, 7, "3D-Объём"),
            Hero("Энни", "кристалл", 0xFF81ECEC.toInt(), true, 1.1f, 1.1f, false, 0, "Голограмма"),
            Hero("Зик", "зверь", 0xFF6AB04A.toInt(), true, 0.9f, 1.2f, false, 0, "Манга"),
            Hero("Эрвин", "жертва", 0xFF0984E3.toInt(), false, 0.8f, 1.1f, false, 0, "Манга")
        )),
        Universe("Человек-бензопила", "Chainsaw Man", listOf(
            Hero("Дэнджи", "бензопила", 0xFFE17055.toInt(), true, 1.5f, 1.1f, false, 0, "Аниме"),
            Hero("Макима", "контроль", 0xFFE84393.toInt(), true, 0.8f, 1.3f, true, 1, "Голограмма"),
            Hero("Пауэр", "кровь", 0xFFFF6B6B.toInt(), true, 1.4f, 1f, false, 0, "Аниме"),
            Hero("Аки", "лисы", 0xFF74B9FF.toInt(), false, 1f, 1f, false, 0, "Манга"),
            Hero("Резе", "бомба", 0xFFFF7675.toInt(), true, 1.3f, 1.1f, true, 0, "Глитч"),
            Hero("Почита", "пёс", 0xFFF8EFBA.toInt(), false, 1.2f, 0.8f, false, 0, "Пиксель"),
            Hero("Кобени", "страх", 0xFFDFE6E9.toInt(), false, 0.9f, 0.9f, false, 0, "Манга"),
            Hero("Ангел", "жизнь", 0xFFFFEAA7.toInt(), true, 0.7f, 1.1f, true, 5, "Голограмма")
        )),
        Universe("Токийский гуль", "Dead Inside", listOf(
            Hero("Канеки", "какуджа", 0xFFDFE6E9.toInt(), true, 1.2f, 1.2f, false, 1, "Глитч"),
            Hero("Тоука", "кролик", 0xFF6C5CE7.toInt(), true, 1.3f, 1f, false, 0, "Аниме"),
            Hero("Джузо", "куинке", 0xFFFF6B81.toInt(), true, 1.4f, 1f, false, 0, "Глитч"),
            Hero("Арима", "бог", 0xFFB2BEC3.toInt(), true, 0.8f, 1.3f, false, 0, "Манга"),
            Hero("Это", "совушка", 0xFFE17055.toInt(), true, 1.1f, 1.2f, true, 5, "Голограмма"),
            Hero("Ута", "маска", 0xFF2D3436.toInt(), true, 0.9f, 1.1f, false, 0, "Глитч"),
            Hero("Хинами", "дочь", 0xFFA29BFE.toInt(), false, 0.8f, 0.9f, false, 0, "Аниме"),
            Hero("Такизава", "зуб", 0xFF636E72.toInt(), true, 1.2f, 1.1f, false, 0, "Глитч")
        )),
        Universe("ДжоДжо", "JoJo", listOf(
            Hero("Джотаро", "Ora Ora", 0xFF2D3436.toInt(), true, 1.3f, 1.1f, false, 0, "Аниме"),
            Hero("Дио", "Za Warudo", 0xFFF9CA24.toInt(), true, 1.1f, 1.3f, true, 1, "Голограмма"),
            Hero("Джорно", "GER", 0xFF55E6C1.toInt(), true, 1.2f, 1.1f, true, 0, "Аниме"),
            Hero("Джоске", "чистый", 0xFF74B9FF.toInt(), true, 1.2f, 1f, false, 0, "Аниме"),
            Hero("Кира", "король", 0xFFFFEAA7.toInt(), true, 0.9f, 1.1f, false, 0, "Глитч"),
            Hero("Бруно", "зип", 0xFF0984E3.toInt(), true, 1.3f, 1f, false, 0, "Аниме"),
            Hero("Джолин", "камень", 0xFFE84393.toInt(), true, 1.4f, 1f, false, 0, "Аниме"),
            Hero("Джонни", "трот", 0xFF6AB04A.toInt(), true, 1f, 1.1f, false, 0, "Манга")
        )),
        Universe("Связанные небом", "Yosuga no Sora", listOf(
            Hero("Сора", "ленты", 0xFFFFEAA7.toInt(), true, 0.7f, 0.9f, true, 3, "Аниме"),
            Hero("Харука", "лето", 0xFF74B9FF.toInt(), false, 0.8f, 0.9f, false, 0, "Аниме"),
            Hero("Нао", "храм", 0xFFDFE6E9.toInt(), false, 0.6f, 0.9f, false, 0, "Манга"),
            Hero("Акира", "друг", 0xFF55E6C1.toInt(), false, 0.9f, 0.9f, false, 0, "Аниме"),
            Hero("Казуха", "небо", 0xFF81ECEC.toInt(), true, 0.7f, 1f, true, 5, "Голограмма"),
            Hero("Мотока", "семья", 0xFFFFB8B8.toInt(), false, 0.8f, 0.9f, false, 0, "Аниме"),
            Hero("Яхиро", "тень", 0xFFA29BFE.toInt(), true, 0.9f, 1f, false, 0, "Манга"),
            Hero("Козуэ", "тишина", 0xFFF8EFBA.toInt(), false, 0.6f, 0.8f, false, 0, "Аниме")
        )),
        Universe("Берсерк / Ева", "тьма и пилоты", listOf(
            Hero("Гатс", "драконье убийство", 0xFF2D3436.toInt(), true, 1.1f, 1.3f, false, 0, "Манга"),
            Hero("Гриффит", "ястреб", 0xFFDFE6E9.toInt(), true, 0.8f, 1.2f, true, 5, "Голограмма"),
            Hero("Каска", "меч", 0xFFE17055.toInt(), true, 1.2f, 1f, false, 0, "Манга"),
            Hero("Синдзи", "Ева-01", 0xFF6C5CE7.toInt(), true, 0.9f, 1.2f, false, 7, "3D-Объём"),
            Hero("Аска", "Ева-02", 0xFFFF6B6B.toInt(), true, 1.4f, 1f, false, 0, "Аниме"),
            Hero("Рей Аянами", "Ева-00", 0xFF74B9FF.toInt(), true, 0.7f, 1.1f, false, 5, "Голограмма"),
            Hero("Каору", "друг", 0xFFDFE6E9.toInt(), true, 0.8f, 1.1f, true, 1, "Голограмма"),
            Hero("Гэндо", "инструментальность", 0xFF2C3A47.toInt(), true, 0.5f, 1.4f, false, 1, "Глитч")
        )),
        Universe("Семья шпиона", "Spy × Family", listOf(
            Hero("Лойд", "сумерки", 0xFF2D3436.toInt(), true, 1.1f, 1.1f, false, 0, "Манга"),
            Hero("Йор", "шипы", 0xFFE84393.toInt(), true, 1.3f, 1f, false, 0, "Аниме"),
            Hero("Аня", "телепатия", 0xFFFFB8B8.toInt(), true, 1.2f, 0.9f, true, 0, "Аниме"),
            Hero("Бонд", "пёс-пророк", 0xFFF8EFBA.toInt(), false, 0.9f, 0.9f, false, 0, "Пиксель"),
            Hero("Фиона", "ночь", 0xFF6C5CE7.toInt(), true, 1.2f, 1f, false, 0, "Манга"),
            Hero("Юри", "ССС", 0xFF74B9FF.toInt(), true, 1.1f, 1f, false, 0, "Аниме"),
            Hero("Хендерсон", "элегантность", 0xFFDFE6E9.toInt(), false, 0.7f, 0.9f, false, 0, "Манга"),
            Hero("Бекки", "подруга", 0xFFFFEAA7.toInt(), false, 1f, 0.9f, false, 0, "Аниме")
        )),
        Universe("Тетрадь смерти", "Death Note", listOf(
            Hero("Лайт", "Kira", 0xFFE17055.toInt(), true, 0.9f, 1.2f, false, 0, "Манга"),
            Hero("L", "сладости", 0xFF2D3436.toInt(), true, 1f, 1.1f, false, 0, "Манга"),
            Hero("Рюк", "яблоки", 0xFF6AB04A.toInt(), true, 0.8f, 1.2f, true, 5, "Глитч"),
            Hero("Миса", "второй Kira", 0xFFFF6B81.toInt(), true, 1.2f, 0.9f, false, 0, "Аниме"),
            Hero("Ниа", "куклы", 0xFFDFE6E9.toInt(), true, 0.9f, 1.1f, false, 0, "Манга"),
            Hero("Мелло", "шоколад", 0xFFF9CA24.toInt(), true, 1.2f, 1f, false, 0, "Аниме"),
            Hero("Ниар", "загадка", 0xFF636E72.toInt(), true, 0.8f, 1.2f, false, 1, "Голограмма"),
            Hero("Рэм", "жертва", 0xFFA29BFE.toInt(), true, 0.7f, 1.1f, false, 5, "Голограмма")
        )),
        Universe("Волейбол!!", "Haikyuu!!", listOf(
            Hero("Хината", "ворон", 0xFFE17055.toInt(), true, 1.5f, 1f, false, 0, "Аниме"),
            Hero("Кагеяма", "король", 0xFF74B9FF.toInt(), true, 1.3f, 1f, false, 0, "Аниме"),
            Hero("Цукишима", "блок", 0xFFF9CA24.toInt(), false, 0.9f, 1.1f, false, 0, "Манга"),
            Hero("Нишиноя", "либеро", 0xFFFF6B6B.toInt(), true, 1.6f, 0.9f, true, 0, "Аниме"),
            Hero("Ойкава", "сеттер", 0xFFDFE6E9.toInt(), true, 1.2f, 1f, false, 0, "Аниме"),
            Hero("Ушивака", "айс", 0xFF2D3436.toInt(), true, 1.1f, 1.2f, false, 0, "Манга"),
            Hero("Куроо", "кот", 0xFF6C5CE7.toInt(), true, 1.2f, 1f, false, 0, "Аниме"),
            Hero("Кенма", "мозг", 0xFFF8EFBA.toInt(), false, 0.8f, 0.9f, false, 0, "Манга")
        ))
    )

    /** Применяет героя к Prefs (цвет, скорость, глубина, сцена, радуга). */
    fun apply(p: Prefs, h: Hero, styleIndex: Int = 0) {
        p.colorInt = h.color
        p.glow = h.glow
        p.speed = h.speed
        p.depth = h.depth
        p.rainbow = h.rainbow || styleIndex == 5
        // Герои — не «капюшон»: сцена + процедурный пресет фигуры по имени
        if (h.scene in 0..8) p.scene = h.scene
        val hash = (h.name.hashCode() and 0x7fffffff)
        val silhouettes = listOf(
            listOf("g:star:5:45", "g:star:8:50", "g:poly:6:0"),          // острый
            listOf("g:blob:5:55", "g:rose:7:0", "g:petals:5:0"),           // мягкий
            listOf("g:gear:8:25", "g:ring:2:12", "g:cross:4:30"),          // техника
            listOf("g:spiral:5:9", "g:liss:3:2", "g:wave:3:25")            // поток
        )
        val family = silhouettes[p.heroSilhouette.coerceIn(0, silhouettes.lastIndex)]
        if (p.scene == 0) p.shapeA = family[hash % family.size]
        // аура → glow/postFx, частицы → density/spin
        when (p.heroAura.coerceIn(0, 3)) {
            0 -> { p.glow = false; p.postFx = 0 }
            1 -> { p.glow = true }
            2 -> { p.glow = true; p.postFx = 7; p.postFxStrength = 0.45f }
            3 -> { p.glow = true; p.rainbow = true; p.postFx = 1 }
        }
        when (p.heroParticles.coerceIn(0, 2)) {
            0 -> p.density = 0.6f
            1 -> p.density = 1f
            2 -> { p.density = 1.3f; p.shapeSpin = maxOf(p.shapeSpin, 20f) }
        }
        // 12 стилей рендера персонажа
        p.asciiOn = false
        when (styleIndex.coerceIn(0, 11)) {
            0 -> { // Аниме — сочный цвет, свечение, чуть быстрее
                p.glow = true; p.speed = (h.speed * 1.15f).coerceIn(0.4f, 2.5f)
                p.lineW = 1.35f; p.depth = (h.depth * 1.1f).coerceAtMost(2f)
            }
            1 -> { // Манга — контраст, без радуги, чёрный фон-сетка
                p.glow = false; p.rainbow = false; p.bg = 2
                p.lineW = 1.6f; p.speed = h.speed * 0.9f
            }
            2 -> { // Кино — тёплый, глубже, медленнее, виньетка
                p.glow = true; p.speed = (h.speed * 0.75f).coerceAtLeast(0.35f)
                p.depth = (h.depth * 1.25f).coerceAtMost(2f); p.postFx = 4; p.postFxStrength = 0.55f
            }
            3 -> { // Реал — спокойно, без радуги и глитча
                p.rainbow = false; p.glow = h.glow; p.speed = 0.85f
                p.lineW = 1.0f; p.postFx = 0
            }
            4 -> { // Неон
                p.glow = true; p.rainbow = true; p.lineW = 1.5f
                p.bg = 1; p.postFx = 1; p.postFxStrength = 0.45f
            }
            5 -> { // Киберпанк
                p.glow = true; p.rainbow = false; p.bg = 2
                p.postFx = 6; p.postFxStrength = 0.55f; p.speed = 1.3f
                p.colorInt = 0xFFFF2A6D.toInt(); p.multiColor = true
                p.color2 = 0xFF00E5FF.toInt()
            }
            6 -> { // Чиби — крупнее, ярче, быстрее
                p.scale = (p.scale * 1.15f).coerceAtMost(2f)
                p.speed = 1.4f; p.glow = true; p.lineW = 1.4f
            }
            7 -> { // Акварель — мягко, без жёсткого glow
                p.glow = false; p.lineW = 0.85f; p.speed = 0.7f
                p.postFx = 3; p.postFxStrength = 0.35f
            }
            8 -> { // Тушь
                p.rainbow = false; p.glow = false; p.bg = 0
                p.colorInt = 0xFFE8E8E8.toInt(); p.lineW = 1.7f
            }
            9 -> { // Голограмма
                p.rainbow = true; p.glow = true; p.postFx = 7; p.postFxStrength = 0.6f
                p.modelStyle = 2
            }
            10 -> { // ASCII
                p.asciiOn = true; p.asciiCols = p.asciiCols.coerceAtLeast(100)
                p.scene = 8; p.asciiMode = 0
            }
            11 -> { // 3D
                p.scene = 7; p.modelStyle = 0; p.glow = true
                p.asciiOn = false
            }
        }
        if (p.hero3d && styleIndex != 10) p.scene = 7
        p.stamp = System.currentTimeMillis()
    }

    fun universeTitles(): List<String> = ALL.map { it.title }
}
