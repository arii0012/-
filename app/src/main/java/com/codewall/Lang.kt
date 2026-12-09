package com.codewall

/**
 * Простая система языков без Android resources.
 * 0 = русский (по умолчанию)
 * 1 = english
 * 2 = 67 (все числа и ключевые слова → 67)
 * 3 = мелстройность (приписка «ость» + мемы)
 */
object Lang {
    const val RU = 0
    const val EN = 1
    const val SIXTYSEVEN = 2
    const val MELSTROY = 3

    val names = arrayOf("Русский", "English", "67", "Мелстройность")

    private var cur = RU

    fun set(lang: Int) {
        cur = lang.coerceIn(0, 3)
    }

    fun get() = cur

    /** Основной переводчик. Если ключа нет — возвращает сам ключ. */
    fun t(key: String): String {
        val map = when (cur) {
            EN -> EN_MAP
            SIXTYSEVEN -> SIX_MAP
            MELSTROY -> MEL_MAP
            else -> RU_MAP
        }
        return map[key] ?: RU_MAP[key] ?: key
    }

    // Короткие алиасы для частых мест
    fun home() = t("home")
    fun canvas() = t("canvas")
    fun style() = t("style")
    fun pair() = t("pair")
    fun widgets() = t("widgets")
    fun screen() = t("screen")
    fun themes() = t("themes")
    fun profile() = t("profile")

    private val RU_MAP = mapOf(
        "home" to "Главная",
        "canvas" to "Холст",
        "style" to "Стиль и шейдеры",
        "pair" to "Парные обои",
        "widgets" to "Виджеты",
        "screen" to "Экран и жесты",
        "themes" to "Темы",
        "profile" to "Профиль",
        "language" to "Язык интерфейса",
        "apply" to "Применить",
        "cancel" to "Отмена",
        "save" to "Сохранить",
        "delete" to "Удалить",
        "download" to "Скачать",
        "export" to "Экспорт",
        "settings" to "Настройки",
        "preview" to "Предпросмотр",
        "install_wp" to "Установить обои",
        "remove_wp" to "Убрать обои",
        "success_wp" to "Обои установлены",
        "model_3d" to "3D-модель",
        "load_url" to "Загрузить по ссылке",
        "pick_file" to "Выбрать файл",
        "photo_3d" to "Фото → 3D-рельеф",
        "pick_photo" to "Выбрать фото",
        "spin" to "Вращение",
        "tumble" to "Кувыркание",
        "drag_rotate" to "Вращать модель пальцем",
        "gyro_rotate" to "Наклон телефона вращает модель",
        "interface_panel" to "Интерфейс: панель и стекло",
        "os_skins" to "Стили ОС",
        "done" to "Готово",
        "search" to "Поиск",
        "intensity" to "Интенсивность",
        "speed" to "Скорость",
        "size" to "Размер",
        "color" to "Цвет",
        "pro" to "Глубокая настройка (Pro)",
        "easy" to "Базовые настройки"
    )

    private val EN_MAP = mapOf(
        "home" to "Home",
        "canvas" to "Canvas",
        "style" to "Style & Shaders",
        "pair" to "Paired wallpapers",
        "widgets" to "Widgets",
        "screen" to "Screen & gestures",
        "themes" to "Themes",
        "profile" to "Profile",
        "language" to "Interface language",
        "apply" to "Apply",
        "cancel" to "Cancel",
        "save" to "Save",
        "delete" to "Delete",
        "download" to "Download",
        "export" to "Export",
        "settings" to "Settings",
        "preview" to "Preview",
        "install_wp" to "Set wallpaper",
        "remove_wp" to "Remove wallpaper",
        "success_wp" to "Wallpaper set",
        "model_3d" to "3D model",
        "load_url" to "Load from URL",
        "pick_file" to "Pick file",
        "photo_3d" to "Photo → 3D relief",
        "pick_photo" to "Pick photo",
        "spin" to "Spin",
        "tumble" to "Tumble",
        "drag_rotate" to "Rotate model by finger",
        "gyro_rotate" to "Phone tilt rotates model",
        "interface_panel" to "Interface: panel & glass",
        "os_skins" to "OS styles",
        "done" to "Done",
        "search" to "Search",
        "intensity" to "Intensity",
        "speed" to "Speed",
        "size" to "Size",
        "color" to "Color",
        "pro" to "Pro settings",
        "easy" to "Basic settings"
    )

    private val SIX_MAP = mapOf(
        "home" to "67",
        "canvas" to "67",
        "style" to "67 67",
        "pair" to "67 67",
        "widgets" to "67",
        "screen" to "67 67",
        "themes" to "67",
        "profile" to "67",
        "language" to "67",
        "apply" to "67",
        "cancel" to "67",
        "save" to "67",
        "delete" to "67",
        "download" to "67",
        "export" to "67",
        "settings" to "67",
        "preview" to "67",
        "install_wp" to "67 67",
        "remove_wp" to "67 67",
        "success_wp" to "67",
        "model_3d" to "67",
        "load_url" to "67",
        "pick_file" to "67",
        "photo_3d" to "67 → 67",
        "pick_photo" to "67",
        "spin" to "67",
        "tumble" to "67",
        "drag_rotate" to "67 67",
        "gyro_rotate" to "67 67",
        "interface_panel" to "67: 67",
        "os_skins" to "67",
        "done" to "67",
        "search" to "67",
        "intensity" to "67",
        "speed" to "67",
        "size" to "67",
        "color" to "67",
        "pro" to "67 (Pro)",
        "easy" to "67"
    )

    private val MEL_MAP = mapOf(
        "home" to "Главность",
        "canvas" to "Холстность",
        "style" to "Стильность и шейдерность",
        "pair" to "Парность обоев",
        "widgets" to "Виджетность",
        "screen" to "Экранность и жестность",
        "themes" to "Темность",
        "profile" to "Профильность",
        "language" to "Язычность интерфейса",
        "apply" to "Применитьость",
        "cancel" to "Отменость",
        "save" to "Сохранитьость",
        "delete" to "Удалитьость",
        "download" to "Скачатьость",
        "export" to "Экспортность",
        "settings" to "Настроечность",
        "preview" to "Предпросмотрность",
        "install_wp" to "Поставить обойность",
        "remove_wp" to "Убрать обойность",
        "success_wp" to "Обои поставлены, братан",
        "model_3d" to "3D-модельноость",
        "load_url" to "Загрузить по ссылочности",
        "pick_file" to "Выбрать файльность",
        "photo_3d" to "Фото → 3D-рельефность",
        "pick_photo" to "Выбрать фоточность",
        "spin" to "Вращаемость",
        "tumble" to "Кувыркаемость",
        "drag_rotate" to "Крутить пальцемность",
        "gyro_rotate" to "Наклонность телефона",
        "interface_panel" to "Интерфейсность: панель и стекло",
        "os_skins" to "Стильность ОС",
        "done" to "Готовость",
        "search" to "Поисковость",
        "intensity" to "Интенсивность",
        "speed" to "Скоростность",
        "size" to "Размерность",
        "color" to "Цветность",
        "pro" to "Глубокая настройкаость (Pro)",
        "easy" to "Базовые настроечки"
    )
}
