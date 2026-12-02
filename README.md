# Гуляй, точка!

Fake GPS по расписанию для Android.

Приложения читают системный GPS (Instagram, Telegram, карты, рабочие клиенты). Это приложение задаёт, **какую точку** они увидят: по слотам на неделю или одной кнопкой «сейчас здесь».

<p align="center">
  <img src="docs/screenshots/01-today.png" width="160" alt="Экран Сегодня: статус подмены и кнопка включения расписания" />
  <img src="docs/screenshots/02-places.png" width="160" alt="Список адресов с Красной площадью" />
  <img src="docs/screenshots/03-schedule.png" width="160" alt="Расписание: форма слота и активный интервал 00:00-23:59" />
  <img src="docs/screenshots/04-settings.png" width="160" alt="Настройки: быстрый старт и мягкая подмена" />
  <img src="docs/screenshots/05-place-editor.png" width="160" alt="Редактор адреса: карта OpenStreetMap и регионы" />
</p>

## Как пользоваться

1. Соберите или установите APK (см. [Сборка](#сборка)).
2. Выдайте геолокацию и уведомления.
3. Параметры разработчика → **приложение для фиктивных местоположений** → Гуляй, точка!
4. Добавьте адрес → слот → включите расписание на вкладке **Сегодня**.

Если OEM убивает сервис, исключите приложение из оптимизации батареи и разрешите точные будильники. Root для мягкого режима не нужен.

## Что умеет

- Несколько слотов в день, разные адреса; при пересечении побеждает тот, что **начинается позже**; конец интервала включительный (`00:00-23:59` = весь день).
- Ручная точка поверх расписания, без сброса слотов.
- Адреса: поиск Nominatim, карта OpenStreetMap, координаты. Зона: Москва, МО и соседние области.
- Inject только в `gps` + `network`, foreground-сервис, будильники, boot и смена времени.
- Deep link `geo:` открывает редактор.
- В настройках мягкая подмена и чеклист пакетов для Hide Mock / LSPosed (модуль в APK **не** встроен).

Пакет `ru.gulaytochka.app` · Android 8+ · Kotlin / Compose / Material 3 · MIT.

## Честно про ограничения

Без root Android помечает локацию как mock. Часть приложений это видит. Жёсткая подмена (Magisk / Hide Mock) описана в приложении, но остаётся отдельным слоем.

Нет облака и аналитики: адреса и слоты лежат на устройстве. Поиск адресов ходит в Nominatim. Карта берёт тайлы OSM.

Не для обхода законов, мошенничества или нарушения чужих ToS.

## Сборка

Нужны JDK 17 и Android SDK (`ANDROID_HOME` или `sdk.dir` в локальном `local.properties`. Файл в git не коммитится).

```bash
./gradlew assembleDebug
```

Windows: `.\gradlew.bat assembleDebug`  
APK: `app/build/outputs/apk/debug/app-debug.apk`

В Android Studio откройте корень репозитория и Run. Если путь к проекту с не-ASCII символами, в `gradle.properties` уже есть `android.overridePathCheck=true`.

Не коммитьте абсолютные пути к JDK/SDK на вашей машине.

## Репозиторий

```
app/src/main/java/ru/gulaytochka/app/
  ui/       экраны Compose, ViewModel, тема
  data/     JSON store, prefs
  geo/      Nominatim, регионы, geo:
  mock/     FakeGpsEngine, FGS, alarms, receivers
  domain/   активный и ближайший слот
  util/     MockStatus, SetupIntents, Hide Mock catalog
docs/screenshots/
```

Issues и PR: https://github.com/petr00101101/gulay-tochka  
Перед PR достаточно `./gradlew assembleDebug`.

Оформление README и UI прогонялись через [unslop-anything](https://github.com/erkamyaman/unslop-anything).

## Авторы

- [Petr](https://github.com/petr00101101) (`petr00101101`) - автор проекта
- Cursor Agent - помощь по коду в репозитории

## Лицензия

[MIT](LICENSE)
