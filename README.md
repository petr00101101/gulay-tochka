# Гуляй, точка!

Системный **Fake GPS по расписанию** для Android.  
Подменяет геопозицию телефона так, чтобы её видели приложения, которые читают GPS системы: **Instagram, Telegram, WhatsApp, MAX, VK**, рабочие приложения, карты и другие.

> Банки и платёжный антифрод — не цель приложения. Соблюдение правил работодателя и ToS сервисов — на стороне пользователя.

## Что умеет

- **Расписание** — несколько слотов «с–до» в день, разные адреса (например 09:00–18:00 объект, вечером другой адрес)
- **Ручная точка** — «сейчас быть здесь» вне расписания
- **Адреса** — поиск / карта OpenStreetMap / координаты  
  зона: **Москва + Московская область + Владимирская область**
- **Fake GPS** — inject в `gps` + `network` + `fused`, лёгкий drift (humanize), foreground-сервис
- **Ещё** — кнопки в параметры разработчика, гайд Magisk/root, LSPosed, Hide Mock + пресеты соцсетей

## Стек

Kotlin · Jetpack Compose · Material 3 · DataStore · JSON-хранилище · osmdroid · Nominatim  
Без Яндекс API-ключей, без root в обязательном порядке.

## Требования к телефону / эмулятору

1. Android 8.0+ (minSdk 26)
2. Включить **Параметры разработчика**
3. **Выбрать приложение для фиктивных местоположений** → `Гуляй, точка!`
4. Выдать геолокацию и уведомления

Если какое-то приложение режет mock (`isMock`) — в разделе «Ещё» есть гайд по **Hide Mock / LSPosed** (нужен root).

## Сборка в Android Studio

1. Откройте папку `D:\Гуляй, точка!` (или клон репозитория)
2. Дождитесь синхронизации Gradle  
   - В `gradle.properties` уже есть `android.overridePathCheck=true` (кириллица в пути)
3. Запустите на **эмуляторе** (Run ▶)
4. Debug APK после CLI-сборки:  
   `app/build/outputs/apk/debug/app-debug.apk`

### CLI

```powershell
cd "D:\Гуляй, точка!"
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.20.101-hotspot"
$env:GRADLE_USER_HOME = "D:\Android\.gradle-gulay"
$env:ANDROID_HOME = "D:\Android"
.\gradlew.bat assembleDebug
```

## Структура

```
app/src/main/java/ru/gulaytochka/app/
  ui/          # экраны Compose
  data/        # JSON store + prefs
  geo/         # Nominatim, регионы, парсер координат
  mock/        # FakeGpsEngine, сервис, alarms, boot
  domain/      # оценка активного слота
  util/        # пресеты соцсетей, intents настроек
design/        # иконка и заставка
```

## Ограничения платформы

- Без root Android помечает локацию как mock — часть приложений это видит
- Слой A (это приложение) пушит координаты всей системе
- Слой B (Hide Mock / Xposed) — опционально, через гайды в «Ещё»

## Лицензия

MIT (см. `LICENSE`)
