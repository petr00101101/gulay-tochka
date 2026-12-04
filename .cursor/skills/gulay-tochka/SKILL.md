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
- Worldwide places (no regional lock / countrycodes)
- Inclusive schedule end times
- Cancel alarms when schedule off
- Mock/location readiness before start
- `geo:` deep link → place editor

## Git author

Owner: Petr (`petr00101101`), email `fish9991@yandex.ru`.
Do not commit as `prybin@webim.ru` (old work mail). For commits in this repo use:

```powershell
git -c user.name="Petr" -c user.email="fish9991@yandex.ru" commit ...
```

## Ship loop

`assembleDebug` → `dist/gulay-tochka-debug.apk` → commit/push when asked.

## Unslop

Project skill: `.cursor/skills/unslop-anything`. Chart: `.unslop-anything/chart.md`.

```powershell
npx --yes unslop-anything detect --platform mobile app/src/main
```

## Play Store review

Skill: `.cursor/skills/appstore-review-skill` (`/playstore-review`).  
Do not ship Magisk / LSPosed / Hide Mock evasion guides in the Play build.  
Keep in-app Privacy Policy link (`PRIVACY.md`), `targetSdk` 36+, no `USE_EXACT_ALARM`, no cleartext.
