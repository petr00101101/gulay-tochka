# Security Policy

## Supported versions

Актуальная ветка `master` / последние debug-релизы в Issues.

## Reporting a vulnerability

Сообщайте о уязвимостях приватно через GitHub Security Advisories репозитория  
https://github.com/petr00101101/gulay-tochka  
или через Issues, если advisory недоступен.

Не публикуйте эксплойты в открытых Issues до согласования фикса.

## Scope notes

Приложение использует Android mock location API. Это не обход системной безопасности;  
часть приложений детектирует mock. Root / Xposed-модули сторонних авторов в APK не входят.
