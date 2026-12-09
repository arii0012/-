# PoiPaper 6.0 Full

**versionCode 60 · versionName 6.0-full · APK: poipaper.apk**

Полная сборка со всеми изменениями сессии (4.2 → 6.0).

## Что внутри

### UI / система
- OS-скины: iPhone, Android, Windows, Linux + старые темы
- 4 языка: RU / EN / 67 / мелстройность
- Кнопка «Обнова» (persistence пресетов после обновления)
- Кастомный .ttf/.otf шрифт интерфейса
- Electric Logo 2.0 (молнии + дыхание)
- GlassDock, ColorSphere, 3D-превью телефона
- Native stagger-анимация вкладок (scale + Overshoot)
- Оптимизация памяти (recycle thumbs, ASCII release, cache clean)

### Контент
- 23 вселенные · ~187 героев (Дизайн → Герои)
- 7 стилей рендера персонажей
- 66+ пресетов ShapeGen
- PostFx: Scanlines / CRT / Зерно / Виньетка / Микс
- ASCII-фильтр с улучшенным oversample для сложных сцен
- Night mode (уже был, сохранён)

### Экспорт
- Кадр PNG
- Анимация → ZIP (PNG-последовательность)
- Анимация → MP4 (MediaCodec H.264)
- Анимация → GIF (GIF89a + LZW)

### Виджеты
- Dropdown-списки в редакторе
- Системные AppWidget

## Новые файлы (добавлены в сессии)

| Файл | Назначение |
|------|------------|
| Characters.kt | 23 вселенные / герои |
| CustomFont.kt | Импорт .ttf/.otf |
| FrameExport.kt | ZIP-кадры |
| Mp4Export.kt | MediaCodec MP4 |
| GifExport.kt | GIF89a |
| PostFx.kt | Пост-эффекты |
| Lang.kt | 4 языка |
| PerformanceGuard.kt | FPS + память |

## Изменённые ключевые файлы

MainActivity.kt · Prefs.kt · Skin.kt · Renderer.kt · AsciiFx.kt · Ui.kt · UiKit.kt · ShapeGen.kt · Thumbs.kt · ModelImport.kt · build.gradle.kts

## Ещё не в этой сборке (тяжёлое)

| Задача | Почему |
|--------|--------|
| Видео как живые обои | MediaPlayer + Surface wallpaper pipeline |
| ML Kit сегментация | SDK + модель + runtime |
| Полный AGSL (Curl Noise…) | Отдельный шейдерный набор |
| Проверка на устройстве | Нужен реальный APK-build на телефоне |

## Сборка

```bash
./gradlew :app:assembleDebug
# → poipaper.apk
```

GitHub: создай новый репозиторий, залей содержимое архива, Actions соберёт APK.
