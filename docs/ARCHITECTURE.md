# Архитектура «subi»

Технический документ: слои, пакеты, потоки данных, ключевые библиотеки.
Согласован с `PLAN.md` (фазы) и `UX.md`/`UI.md` (экраны и внешний вид).

## 1. Обзор

```
┌────────────────────────────────────────────────────────────┐
│  feature/*  (Compose-экраны + ViewModel)                   │
│    home · search · library · album · artist · playlist     │
│    player · queue · login · settings                       │
├────────────────────────────────────────────────────────────┤
│  domain  (модели, репозитории-контракты, use-cases)        │
├────────────────────────────────────────────────────────────┤
│  data                                                       │
│   ├─ subsonic   (Retrofit-интерфейс, DTO, авторизация)     │
│   ├─ db         (Room: треки, альбомы, плейлисты, API-кэш) │
│   └─ repo       (реализации репозиториев, кэш, офлайн-first)│
├────────────────────────────────────────────────────────────┤
│  core     (theme, ui-компоненты, утилиты, ext)              │
│  service  (MediaSessionService — плеер, живёт отдельно)     │
└────────────────────────────────────────────────────────────┘
```

- Архитектура — **MVVM + Repository**; однонаправленный поток данных:
  UI ← StateFlow ← ViewModel ← Repository ← (network | Room).
- Плеер — **отдельный Service** (переживает убийство Activity), его
  состояние — глобальный `PlayerState` (Flow), на который подписываются
  мини-плеер, экран плеера, нотификация.

## 2. Структура пакетов (`ru.lazarus.subi`)

```
ru.lazarus.subi
├── SubiApp.kt                 # @HiltAndroidApp, инициализация
├── MainActivity.kt             # Compose-хост, NavigationRoot
├── core/
│   ├── theme/                  # Color.kt, Type.kt, Theme.kt (M3 + dynamic)
│   ├── ui/                     # переиспользуемые компоненты:
│   │   ├── AlbumCard.kt, TrackListItem.kt, SectionHeader.kt
│   │   ├── Skeleton.kt, EmptyState.kt, ErrorState.kt
│   │   ├── EqualizerBars.kt, NowPlaying.kt (индикатор «играет»)
│   ├── navigation/             # Routes.kt, NavGraph (табы + стеки)
│   ├── permission/             # запрос POST_NOTIFICATIONS (Android 13+)
│   └── util/                   # форматирование времени, md5, ext
├── data/
│   ├── subsonic/
│   │   ├── SubsonicApi.kt      # Retrofit-интерфейс (все методы)
│   │   ├── SubsonicDto.kt      # JSON-модели (kotlinx.serialization)
│   │   ├── SubsonicConverterFactory.kt # обёртка ответа + ошибки API
│   │   ├── SubsonicClient.kt   # Retrofit-клиенты, кэш per (url|user)
│   │   ├── AuthInterceptor.kt  # u/t/s/v/c/f на каждый запрос
│   │   ├── AuthSigner.kt       # md5(token), соль, константы API
│   │   ├── SessionStore.kt     # профиль сервера (EncryptedSharedPreferences + память)
│   │   └── SubsonicError.kt    # маппинг кодов ошибок
│   ├── db/
│   │   ├── SubiDatabase.kt     # Room
│   │   ├── entity/             # AlbumEntity, ArtistEntity, TrackEntity...
│   │   └── dao/                # AlbumDao, ArtistDao, SearchDao...
│   ├── prefs/
│   │   └── SettingsStore.kt    # тема, качество, порядок секций Home (Фаза 5)
│   └── repo/                   # реализации domain-контрактов
│       ├── AuthRepositoryImpl.kt
│       ├── CatalogRepository.kt   # альбомы/артисты/жанры (+кэш)
│       ├── PlaylistRepository.kt
│       ├── SearchRepository.kt
│       └── MediaAnnotationRepository.kt  # star/unstar, scrobble
│   ├── prefs/
│   │   └── SettingsStore.kt    # тема, dynamic color, папка кэша, авто-кэш
│   ├── repo/
│   │   └── MusicCacheRepositoryImpl.kt # офлайн-кэш (папка приложения / SAF)
├── domain/
│   ├── model/                  # Album, Artist, Track, Playlist, Genre, Session...
│   └── repository/             # интерфейсы (для тестирования)
├── feature/
│   ├── login/                  # LoginScreen + LoginViewModel
│   ├── home/                   # HomeScreen, HomeViewModel, секции
│   ├── search/
│   ├── library/
│   ├── album/  artist/  playlist/
│   ├── player/                 # PlayerScreen (модалка), QueueScreen
│   └── settings/
└── service/
    ├── PlaybackService.kt      # MediaSessionService (Media3)
    └── PlayerController.kt     # facade: play queue, shuffle, repeat…
```

Правило: `feature/*` не обращается к `data/*` напрямую — только через
`domain`-интерфейсы (реализации внедряются Hilt'ом).

В `data/db` (БД `subi.db`, схема 7) хранятся реестр скачанных треков,
полные данные альбомов и плейлистов, реестр загруженных коллекций и кэш
JSON-ответов API. Все данные привязаны к области (сервер, пользователь).
`data/di/PlaybackCacheModule` поставляет `SimpleCache` и
`CacheDataSource.Factory` для ExoPlayer. Подробности — в `CACHE.md`.

## 3. Ключевые библиотеки

| Задача | Библиотека | Версия (актуальная на старт) |
|---|---|---|
| Compose BOM | `androidx.compose:compose-bom` | latest |
| Material 3 | `androidx.compose.material3:material3` | (в BOM) |
| Navigation | `androidx.navigation:navigation-compose` | (в BOM) |
| Lifecycle/ViewModel | `androidx.lifecycle:lifecycle-viewmodel-compose` | (в BOM) |
| Media3 (ExoPlayer + session) | `androidx.media3:media3-exoplayer`, `media3-session` | 1.x |
| Hilt | `com.google.dagger:hilt-android` + `hilt-navigation-compose` | 2.5x |
| Retrofit | `com.squareup.retrofit2:retrofit` + converter-kotlinx-serialization | 3.x |
| OkHttp (logging в debug) | `com.squareup.okhttp3:okhttp` + logging-interceptor | 5.x |
| Kotlinx Serialization | `org.jetbrains.kotlinx:kotlinx-serialization-json` | 1.x |
| Coil (Compose) | `io.coil-kt.coil3:coil-compose` | 3.x |
| Room | `androidx.room:room-runtime/ktx` (+ KSP) | 2.7x |
| DataStore | `androidx.datastore:datastore-preferences` | 1.x |
| Security (пароли) | `androidx.security:security-crypto` | 1.1x |

Сборка: AGP 9.x, **встроенный Kotlin** (плагин `kotlin-android` не нужен —
AGP 9 включает Kotlin), KSP для Room, `kotlinx-serialization` plugin.
Min SDK 24. Релиз: R8 full mode + `rules.keep` (существующий файл).

## 4. Потоки данных

### 4.1. Каталог (offline-first)
```
Экран → ViewModel → CatalogRepository → SubsonicClient
   ├─ ApiCacheInterceptor → свежий JSON из Room (< 15 мин) без сети
   └─ Subsonic API → refresh → Room → emit свежего
```
- Альбомы и плейлисты имеют отдельный явный офлайн-кэш (полный JSON +
  восстановление из скачанных треков): `CACHE.md` §4.
- Ключи кэша: `(cacheScope, endpoint, params)`; `cacheScope` — хеш пары
  `(serverUrl, username)`, одноразовые `t/s/v/c` из ключа исключаются.
- Pull-to-refresh → принудительный network-first.

### 4.2. Плеер
```
UI (мини-плеер/экран) ─┐
нотификация/шторка ─────┼→ PlayerController ─→ MediaController (Media3)
Android Auto (потом) ───┘         │
                                  └→ MediaSessionService → ExoPlayer
                                        │
                                        └→ скробблер (scrobble в фоне)
```
- Очередь: `List<MediaItem>` в `MediaController`; shuffle/repeat —
  состояние `PlayerState` (Flow), единое для всего UI.
- Источник URL: `stream?id=…&u=…&t=…&s=…&v=…&c=…&maxBitRate=…&format=…`
  (передаётся как `MediaItem` с query; авторизация — через
  `DataSource`-перехватчик или полный URL — реализуем в фазе 3).
- **Кэш аудио:** `PlaybackService` использует `DefaultMediaSourceFactory(
  CacheDataSource.Factory)` — поток сначала читается из `SimpleCache`,
  при отсутствии — из сети. Ключ кэша очищается от `u/t/s/v/c/f` (соль
  Subsonic случайна), поэтому попадание в кэш работает между запусками.
- Если трек скачан (`MusicCacheRepository.localUri`), `PlayerController`
  подставляет `file://` URI вместо stream-URL — воспроизведение без сети.
- UI никогда не управляет ExoPlayer напрямую — только `PlayerController`.
- Списки треков знают о текущем треке через `LocalNowPlaying`
  (`core/ui/NowPlaying.kt`) — он провайдится в `SubiRoot` из
  `PlayerState.current/isPlaying`. Обложка, получившая `trackId`, рисует
  поверх себя анимированный эквалайзер (`core/ui/EqualizerBars.kt`):
  анимация идёт в фазе draw и затрагивает только один бейдж — играющий трек.

### 4.3. Сессия/аутентификация
- `SessionStore` (`data/subsonic/`): единый профиль сервера — URL, логин,
  пароль; персист в EncryptedSharedPreferences (Keystore) + кэш в памяти.
  «Запомнить пароль» выключен → сессия живёт только до убийства процесса.
- `AuthRepository.session: StateFlow<Session?>` — `null` → экран входа.
  При старте значение читается синхронно, чтобы не мерцал стартовый маршрут.
- `SubsonicClient` создаёт Retrofit-клиент с фиксированными учётными
  данными (кэш per `(serverUrl, username)`), `AuthInterceptor` подписывает
  запросы (соль — новая на каждый запрос).

## 5. Навигация (Compose)

```
NavigationRoot
├── LoginGraph            (если нет сессии)
└── MainGraph             (Scaffold + NavigationBar + мини-плеер)
    ├── HomeTab     → HomeScreen → (Album|Artist|Playlist|Search…)
    ├── SearchTab   → SearchScreen → …
    ├── LibraryTab  → LibraryScreen → …
    └── Создать     → ModalBottomSheet (не таб)
Плеер — отдельный overlay-граф (ModalBottomSheet-like), поверх MainGraph
```
- Каждый таб — `rememberNavController()` со своим back-stack.
- Routes — строковые константы в `core/navigation/Routes.kt`
  (без Safe Args — всё в Kotlin).
- Мини-плеер рисуется в `MainGraph` Scaffold (bottomBar slot), скрывается
  на экране плеера и входа.

## 6. Состояния экранов (шаблон)

```kotlin
data class UiState(
    val loading: Boolean = true,
    val error: ErrorKind? = null,
    val data: List<Album> = emptyList(),
)

sealed interface Event { … }   // one-shot: snackbar, навигация
```
- ViewModel: `StateFlow<UiState>`, `SharedFlow<Event>`.
- Ошибки сети — `ErrorKind.Network | Server(code) | Unauthorized`,
  UI показывает `ErrorState` + retry.

## 7. Тесты

- `domain`/`data`: unit (kotlin.test/junit): AuthInterceptor (подпись),
  маппинг кодов ошибок, репозитории с fake-DAO/fake-API.
- Compose UI smoke: login → home (по мере роста).
- Нет покрытия в MVP: instrumented E2E (Maestro-подобные) — фаза 6.

## 8. Нефункциональные решения

- **Производительность**: списки — `LazyColumn/GridView` с `key`,
  обложки — Coil (память/диск), без аллокаций в `composition`.
- **Baseline Profile**: модуль `:baseline-profile` (`com.android.test` +
  `androidx.baselineprofile` 1.5.0) собирает hot-пути сценариев «холодный
  старт» и «Избранное → прокрутка» в
  `app/src/release/generated/baselineProfiles/baseline-prof.txt` (~19 тыс.
  строк); при сборке release файл запекается в APK
  (`assets/dexopt/baseline.prof`), и система компилирует эти методы в нативный
  код уже при установке — без ожидания сбора статистики на устройстве.
  Регенерация: `./gradlew :app:generateBaselineProfile` (устройство API 33+,
  приложение залогинено; connected-тест удаляет пакет с устройства, поэтому
  данные входа сотрутся). В нижней панели нет текстовых подписей
  (`NavigationBarItem` только с `icon`) — вкладка ищется по `contentDescription`.
  Release подписан debug-ключом, иначе его нельзя установить для генерации/замеров.
- **Память**: Service держит только очередь и плеер; каталог — Room.
- **Офлайн**: каталог из кэша, баннер «нет сети»; потоки кэшируются на диск,
  скачанные треки играют без сети (фаза 6, частично).
- **Безопасность**: пароли — Keystore; URL/логин — DataStore; логи без
  паролей (OkHttp logging — только debug, санитизация).
- **Релиз**: minify on, `keepRules/rules.keep` (существующий), без
  crash-репортинга в MVP (добавить Sentry/бэкенд — потом).

## 9. Замеры плавности (jank)

Замеряется `dumpsys gfxinfo` на физическом устройстве. Важно: **debug-сборку
компилировать нельзя** (dex2oat для debuggable-приложений выдаёт `verify`),
поэтому замеры — только на release; иначе получаются «фиолетовые» цифры,
не связанные с кодом приложения.

Рецепт холодной первой прокрутки Избранного:

```bash
adb shell am force-stop ru.lazarus.subi
adb shell monkey -p ru.lazarus.subi -c android.intent.category.LAUNCHER 1
sleep 5
adb shell dumpsys gfxinfo ru.lazarus.subi reset
adb shell input tap 675 2240        # таб «Библиотека» (Избранное)
sleep 3
for i in $(seq 1 18); do adb shell input swipe 540 1950 540 350 70; done
adb shell dumpsys gfxinfo ru.lazarus.subi | grep -E 'Janky frames:|90th percentile:'
```

Результаты (12.12.2026, A059 / Android 17, release + Baseline Profile):

| Сценарий | Janky | 90-й перцентиль |
|---|---|---|
| debug, холодная первая прокрутка | 65–72% | 100–125 мс |
| debug, повторная прокрутка в той же сессии | 8–15% | — |
| release + Baseline Profile, холодная 1-я | 7.5% | 23 мс |
| release + Baseline Profile, холодная 2-я | 0.79% | 14 мс |
| release + Baseline Profile, тёплая | 0.52% | 9 мс |
| release + `cmd package compile -m speed` (эталон) | 0.4% | 14 мс |

Вывод: фризы первой прокрутки — это отсутствие AOT в debug, а не логика
приложения; с Baseline Profile release-сборка на уровне эталона.
