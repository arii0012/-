# Архитектор Судьбы — Android (Kotlin)

Мобильная версия idle-игры «Архитектор Судьбы» для Android.  
Нативная часть приложения написана на **Kotlin** (Android SDK, без сторонних библиотек),
а игровой контент перенесён **1:1** и упакован в APK — игра работает полностью офлайн.

> **Как это устроено.** Игровой билд — это один самодостаточный HTML/CSS/JS-файл
> (4,7 МБ логики, стилей, SVG, звука и музыки). Чтобы сохранить поведение и графику
> буквально 1:1, он встроен в `assets/index.html` без изменений кода (только шрифты
> Manrope/Unbounded вшиты в файл), а всё мобильное приложение вокруг него — на Kotlin:
> жизненный цикл, полноэкранный режим, загрузка, кнопка «Назад», буфер обмена,
> экспорт/импорт сохранений, вибрация, звук. Это не нативная перерисовка UI на Compose,
> а Kotlin-приложение с локальным WebView-движком.

## Что внутри

- `app/src/main/java/com/arii/fatearchitect/MainActivity.kt` — приложение на Kotlin:
  - полноэкранный immersive-режим (скрыты статус-бар и навигация, поддержка выреза экрана);
  - WebView с локальным защищённым origin `https://appassets.androidplatform.net/`
    (стабильный `localStorage`, Web Audio, вибрация); все сетевые запросы блокируются,
    страница отдаётся из памяти;
  - экран загрузки с прогрессом;
  - аппаратная кнопка «Назад»: закрывает модалки/вкладки игры, двойное нажатие — выход;
  - нативный мост `AndroidGame`: копирование строки сохранения в буфер обмена,
    экспорт сохранения в `Download/FateArchitect/…json`, выбор файла для импорта;
  - сохранение прогресса при сворачивании приложения, экран не гаснет.
- `app/src/main/assets/index.html` — тот же самый игровой билд 1:1 (все механики,
  графика, звук и музыка), шрифты Manrope и Unbounded встроены в файл — интернет не нужен.
- `app/src/main/res/…` — иконки, тёмная тема, экран загрузки.
- `tools/sync_game.py` — обновление `assets/index.html` из исходного HTML-билда игры
  (встраивает шрифты и убирает внешние ссылки).
- `.github/workflows/android.yml` — «компилятор» для GitHub Actions: на каждый push
  собирает **debug** и **release** APK и выкладывает их в артефакты; при пуше тега `v*`
  дополнительно публикует APK в GitHub Release.

## Готовые APK

Последний релиз: **https://github.com/arii0012/-/releases/latest**  
APK также лежат в артефактах каждого запуска workflow **Android Build** во вкладке **Actions**.

## Сборка

### Автоматически (GitHub Actions)

1. Запушьте изменения в `main` (или запустите workflow вручную во вкладке **Actions**).
2. Дождитесь завершения job **Android Build**.
3. Скачайте APK:
   - во вкладке **Actions** → артефакт `FateArchitect-APKs`;
   - либо в **Releases**, если пушнуть тег `v1.0.0`:

```bash
git tag v1.0.0
git push origin v1.0.0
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

1. Скачайте `app-debug.apk` или `app-release.apk` из Release/артефактов.
2. Разрешите установку из неизвестных источников и откройте файл.
3. Игра работает офлайн; прогресс хранится локально в приложении.
