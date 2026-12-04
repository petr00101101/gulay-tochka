# Chart

Stack: Kotlin, Jetpack Compose Material3, osmdroid, AlarmManager FGS
Platforms: Android (phone/emulator; no tablet-specific layout)
Visits: on

## Top tasks
1. Включить точку сразу (без расписания) - «Сегодня» → «Включить точку»
2. Сдвинуть активную точку - «Двигать по карте» (тап / стрелки)
3. Добавить адрес (поиск / карта / координаты) - карта из «Включить» или «Адреса»
4. Привязать слот по дням и времени - «Расписание» (опционально)
5. Один раз: разрешения + mock-приложение - чеклист на «Сегодня» / «Настройки»

## Docs
- README is a site surface: product job first, screenshots, task path; no local machine paths
- Tooling: unslop-anything (https://github.com/erkamyaman/unslop-anything)

## Users and context
Один палец, на ходу или дома; нужен быстрый статус «где меня видят» и надёжный soft-mock без лишнего chrome.

## Brand
- Color: Fog `#E7EDF2`, Ink `#141A22`, River `#1F6F8B`, Signal `#E8A317`, Park `#2F5D50` (`ui/theme/Color.kt`)
- Type: GulayTypography (Material 3 scale, soft product voice)
- Keep: название «Гуляй, точка!», спокойный fog/river look, русский копирайт, soft-mock first
- Style: none (product Soft UI, not a named unslop style)

## Accepted
- status-dot on «Сегодня»: intentional live indicator for mock on/off (not decorative row dots)
- Hide Mock package lists: functional checklist for LSPosed scope, not marketing cards

## Off limits
- GPS+NETWORK mock providers only
- Worldwide places (no regional lock)
- Inclusive schedule end times
- Alarm/FGS soft-mock lifecycle
