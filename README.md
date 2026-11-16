# subi

Клиент для **Subsonic API**, оптимизированный под **Navidrome**.
UX — по образцу [Wavio](https://github.com/Joel-Mercier/wavio), UI —
**Material 3** (Jetpack Compose).

## Документация

| Документ | Содержание |
|---|---|
| [docs/PLAN.md](docs/PLAN.md) | План и дорожная карта по фазам |
| [docs/UX.md](docs/UX.md) | UX-спецификация: навигация, экраны, жесты |
| [docs/UI.md](docs/UI.md) | Material 3: тема, компоненты, размеры |
| [docs/API.md](docs/API.md) | Интеграция с Subsonic/OpenSubsonic API |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Техническая архитектура |

## Стек

Jetpack Compose · Material 3 (dynamic color) · Media3 ExoPlayer ·
Hilt · Retrofit + Kotlinx Serialization · Room · Coil

## Сборка

```sh
./gradlew :app:assembleDebug
```

Min SDK 24 · Target SDK 37 · Kotlin (встроенный в AGP 9)
