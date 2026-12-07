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
| [docs/subsonic-api.md](docs/subsonic-api.md) | Интеграция с Subsonic/OpenSubsonic API |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Техническая архитектура |
| [docs/CACHE.md](docs/CACHE.md) | Caching: albums, playlists, tracks (EN) |
| [docs/CHANGELOG.md](docs/CHANGELOG.md) | История изменений |

## Стек

Jetpack Compose · Material 3 (dynamic color) · Media3 ExoPlayer ·
Hilt · Retrofit + Kotlinx Serialization · Room · Coil

## Офлайн-кэш

Прослушанные треки кэшируются на диск (Media3 `SimpleCache`, LRU 512 МиБ).
Кнопка «Ещё» в плеере позволяет скачать текущий трек целиком — такой трек
играет без сети. Альбомы и плейлисты открываются без сервера, избранное и
каталог работают офлайн. Подробности — [docs/CACHE.md](docs/CACHE.md).

## Сборка

```sh
./gradlew :app:assembleDebug
```

Min SDK 24 · Target SDK 37 · Kotlin (встроенный в AGP 9)
