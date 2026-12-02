---
name: gulay-tochka
description: >-
  Project skill for «Гуляй, точка!» Fake GPS (Kotlin Compose). Use for any
  change in this repo - mock GPS, schedule, OSM, build, bugfix, git push.
---

# Гуляй, точка! (project)

Follow personal skill `gulay-tochka-android` and `android-kotlin-compose`.

## Writing

Follow Cursor rule `no-ai-writing-tells`: never use em dash or en dash characters; only ASCII hyphen `-` or rephrase. Applies to chat, README, commits, UI copy.

## Must not break

- GPS+NETWORK mock only (no fused thrash)
- Coverage: Москва + МО + Тверь/Ярославль/Владимир/Рязань/Тула/Калуга/Смоленск
- Inclusive schedule end times
- Cancel alarms when schedule off
- Mock/location readiness before start
- `geo:` deep link → place editor

## Ship loop

`assembleDebug` → `dist/gulay-tochka-debug.apk` → commit/push when asked.

## Unslop

Project skill: `.cursor/skills/unslop-anything`. Chart: `.unslop-anything/chart.md`.

```powershell
npx --yes unslop-anything detect --platform mobile app/src/main
```
