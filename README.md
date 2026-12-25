# The Architect’s Future — Android (Kotlin)

Мобильная версия idle-игры **The Architect’s Future** (ранее — «Архитектор Судьбы») для Android.  
Нативная часть приложения написана на **Kotlin** (Android SDK, без сторонних библиотек),
а игровой контент упакован в APK и работает полностью офлайн.

> **Как это устроено.** Игровой билд — один самодостаточный HTML/CSS/JS-файл
> (логика, стили, SVG-иконки, звук и музыка). Чтобы сохранить поведение и графику
> 1:1, он встроен в `assets/index.html` (шрифты Manrope/Unbounded вшиты в файл),
> а всё мобильное приложение вокруг него — на Kotlin: жизненный цикл, полноэкранный
> режим, загрузка, кнопка «Назад», буфер обмена, экспорт/импорт сохранений,
> вибрация, звук. Это Kotlin-приложение с локальным WebView-движком.

## Что нового в 1.1.1

- **Premium Motion Pack** (идеи компонентов React Bits, vanilla CSS/JS):
  - **BlurText / AnimatedContent** — заголовки страниц и шапки «проявляются»
    из размытия с пружиной, карточки всплывают через `translate`;
  - **Magnet** — кнопки, пилюли, иконки HUD и сегменты мягко тянутся к курсору
    (только устройства с точным указателем);
  - **MagicBento / TiltedCard** — компактные карточки получили лёгкий 3D-наклон
    (до ~3°) и блик под курсором, на телефонах отключено;
  - **Dock** — нижняя навигация магнифицирует кнопки возле курсора, активная
    вкладка «подпрыгивает» и получает светящуюся полоску-индикатор;
  - **CountUp-тик баланса** — сумма в HUD мягко пульсирует при росте (не чаще
    раза в ~0.56 с), индикаторы готовности получили ping-кольцо, кнопка
    способностей — пульс свечения;
  - **Toast progress** — тосты появляются с пружиной и blur-out, иконка
    подпрыгивает, снизу идёт полоска таймера;
  - **Spring sheet** — модальные окна снизу выезжают с лёгким overshoot;
  - **Ripple ring** — к нажатиям добавлено расходящееся кольцо (в дополнение
    к ClickSpark), у активного механизма — плавное «дыхание» иконки;
  - всё отключается при `prefers-reduced-motion`, на мобильных остаются только
    лёгкие эффекты (без blur/3D/magnet).
- Сборка `1.1.1` (`versionCode 3`), `applicationId` и ключ сохранений не менялись.

## Что нового в 1.1.0

- **Лента механизмов** (`.mech-strip`): плавная горизонтальная прокрутка пальцем
  (drag с инерцией), мышью (drag, колесо мыши/тачпад, стрелки `‹`/`›`), позиция
  ленты сохраняется при перерисовке и возврате на вкладку «Игра».
- **Тема богатства** теперь плавно начинается с **5 млн**: пороги
  `5 млн → 50 млн → 500 млн → 5 млрд → 50 млрд` (тиры 1–5). До 5 млн интерфейс
  остаётся спокойным, затем акценты и отделка меняются по мере роста капитала.
- **Все иконки заменены на Lucide** (162 линейные SVG-иконки, ISC) — в HUD,
  навигации, карточках, механизмах, дереве навыков и модалках.
- **Анимации в стиле React Bits** (адаптированы под vanilla JS/CSS и телефон):
  ShinyText для заголовков, SpotlightCard для карточек (только мышь, rAF-троттлинг),
  StarBorder у выбранного механизма, GlareHover у кнопки броска, ClickSpark
  (4–6 лёгких DOM-искр), мягкий Aurora-фон, AnimatedContent для страниц/карточек.
  Уважается `prefers-reduced-motion`, на мобильных отключены тяжёлые эффекты.
- **Новое имя**: приложение, экран загрузки, `strings.xml`, заголовок игры,
  имена APK и артефактов — **The Architect’s Future**.
- Технические идентификаторы (`applicationId com.arii.fatearchitect`, ключ
  сохранения `fate-architect-v2`) сохранены, чтобы обновление ставилось поверх
  старой версии и не теряло прогресс.

## Что внутри

- `app/src/main/java/com/arii/fatearchitect/MainActivity.kt` — приложение на Kotlin:
  - полноэкранный immersive-режим (скрыты статус-бар и навигация, поддержка выреза экрана);
  - WebView с локальным защищённым origin `https://appassets.androidplatform.net/`
    (стабильный `localStorage`, Web Audio, вибрация); все сетевые запросы блокируются,
    страница отдаётся из памяти;
  - экран загрузки с прогрессом;
  - аппаратная кнопка «Назад»: закрывает модалки/вкладки игры, двойное нажатие — выход;
  - нативный мост `AndroidGame`: копирование строки сохранения в буфер обмена,
    экспорт сохранения в `Download/TheArchitectsFuture/…json`, выбор файла для импорта;
  - сохранение прогресса при сворачивании приложения, экран не гаснет.
- `app/src/main/assets/index.html` — игровой билд 1:1 (механики, графика, Lucide-иконки,
  звук и музыка), шрифты Manrope и Unbounded встроены — интернет не нужен.
- `app/src/main/res/…` — иконки, тёмная тема, экран загрузки.
- `tools/sync_game.py` — обновление `assets/index.html` из исходного HTML-билда игры
  (встраивает шрифты и убирает внешние ссылки).
- `.github/workflows/android.yml` — «компилятор» для GitHub Actions: на каждый push
  собирает **debug** и **release** APK, переименовывает их в
  `The-Architects-Future-debug.apk` / `The-Architects-Future-release.apk` и выкладывает
  в артефакт `The-Architects-Future-APKs`; при пуше тега `v*` дополнительно публикует
  APK в GitHub Release.
- `THIRD_PARTY_NOTICES.md` — лицензии Lucide (ISC) и React Bits (MIT + Commons Clause).

## Готовые APK

Последний релиз: **https://github.com/arii0012/-/releases/latest**  
APK также лежат в артефактах каждого запуска workflow **Android Build** во вкладке **Actions**
(артефакт `The-Architects-Future-APKs`).

## Сборка

### Автоматически (GitHub Actions)

1. Запушьте изменения в `main` (или запустите workflow вручную во вкладке **Actions**).
2. Дождитесь завершения job **Android Build**.
3. Скачайте APK:
   - во вкладке **Actions** → артефакт `The-Architects-Future-APKs`;
   - либо в **Releases**, если пушнуть тег (например, `v1.1.0`):

```bash
git tag v1.1.0
git push origin v1.1.0
```

### Локально

Нужны JDK 17 и Android SDK (platform 35, build-tools 35.0.0):

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk

./gradlew assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Release-сборка подписана debug-ключом, чтобы APK сразу устанавливался на телефон.
Для публикации в Google Play замените `signingConfig` в `app/build.gradle.kts`
на собственный release-keystore.

## Обновление игрового контента

Если изменился исходный HTML-билд игры:

```bash
python tools/sync_game.py C:\Games\opencode\arhitektor-sudby.html
git add app/src/main/assets/index.html
git commit -m "game: update build"
git push
```

GitHub Actions сам пересоберёт APK.

## Установка на телефон

1. Скачайте `The-Architects-Future-release.apk` (или `-debug.apk`) из Release/артефактов.
2. Разрешите установку из неизвестных источников и откройте файл.
3. Игра работает офлайн; прогресс хранится локально в приложении.

## Лицензии

- Иконки — [Lucide](https://lucide.dev), ISC License (часть иконок — производные Feather, MIT).
- Приёмы анимаций вдохновлены [React Bits](https://reactbits.dev), MIT + Commons Clause;
  код переписан на vanilla JS/CSS и встроен в игру.
