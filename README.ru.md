[English](README.md) · **Русский**

# subi

Клиент для **Subsonic API** под **Android**, оптимизированный под
**Navidrome**. UX — по образцу [Wavio](https://github.com/Joel-Mercier/wavio),
UI — **Material 3** (Jetpack Compose).

<p align="center">
  <img src="docs/screenshots/home.jpg" width="185" alt="Главная">
  <img src="docs/screenshots/library.jpg" width="185" alt="Библиотека">
  <img src="docs/screenshots/album.jpg" width="185" alt="Альбом">
  <img src="docs/screenshots/artist.jpg" width="185" alt="Исполнитель">
  <img src="docs/screenshots/player.jpg" width="185" alt="Плеер">
  <img src="docs/screenshots/settings.jpg" width="185" alt="Настройки">
</p>

## Возможности

- **Subsonic / OpenSubsonic**: исполнители, альбомы, плейлисты, жанры,
  популярные треки и поиск — всё через ваш собственный сервер (Navidrome и
  совместимые бэкенды).
- **Моя волна**: карточка-стрим с анимированным фоном, как в Яндекс.Музыке, —
  пресеты («Избранное», «Случайное у избранных исполнителей», «Микс:
  избранные исполнители и треки», «3 избранных и 1 новый»), запуск и пауза
  не трогают чужую очередь.
- **Сниппеты**: полноэкранная вертикальная лента из 30-секундных отрывков со
  случайного места случайных песен — свайп пропускает, двойной тап лайкает,
  лента бесконечная.
- **Главная**: приветствие, перетаскиваемые и включаемые/выключаемые секции,
  pull-to-refresh перемешивает динамические карусели (случайные треки, жанры,
  «ещё от артиста»), скелетоны вместо спиннеров.
- **Итоги года**: сводка прослушиваний, оценённая по счётчикам сервера.
- **Библиотека**: лайкнутые треки, альбомы и плейлисты в одном месте с
  кнопками «Играть» и «Перемешать», экраны «Все» для каждой секции.
- **Офлайн**: прослушанное кэшируется на диск (Media3 `SimpleCache`, LRU
  512 МиБ), отдельный трек скачивается из меню «⋯» плеера; альбомы,
  плейлисты, избранное и каталог открываются без сервера. JSON-ответы API
  кэшируются на 15 минут и при потере сети отдаются устаревшими
  ([docs/CACHE.md](docs/CACHE.md)).
- **Плеер**: плавные переходы между треками (0–10 сек, глобально или
  отдельно для альбома/плейлиста), очередь с перетаскиванием и свайпом для
  удаления, жесты на мини-плеере, тексты песен, похожие треки и скроббл на
  сервер (now-playing + отправка на 50 % трека).
- **Маркер «сейчас играет»**: анимированный трёхколоночный эквалайзер поверх
  обложки играющего трека — во всех списках, на паузе замирает.
- **Темы**: Material 3 с dynamic color (Android 12+) и восемь палитр —
  Gruvbox, Nord, Solarized, Dracula, Tokyo Night, Catppuccin, Everforest —
  каждая в тёмном и светлом варианте.
- **Языки**: русский и английский, при первом запуске берутся из системы,
  меняются в настройках.
- **Baseline Profile** запечён в release-сборку — быстрый холодный старт.

## Документация

| Документ | Содержание |
|---|---|
| [docs/PLAN.md](docs/PLAN.md) | План и дорожная карта по фазам |
| [docs/UX.md](docs/UX.md) | UX-спецификация: навигация, экраны, жесты |
| [docs/UI.md](docs/UI.md) | Material 3: тема, компоненты, размеры |
| [docs/subsonic-api.md](docs/subsonic-api.md) | Интеграция с Subsonic/OpenSubsonic API |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Техническая архитектура |
| [docs/CACHE.md](docs/CACHE.md) | Кэширование: альбомы, плейлисты, треки, ответы API |
| [docs/CHANGELOG.md](docs/CHANGELOG.md) | История изменений |

## Стек

Jetpack Compose · Material 3 (dynamic color) · Media3 ExoPlayer ·
Hilt · Retrofit + Kotlinx Serialization · Room · Coil

## Сборка

```sh
./gradlew :app:assembleDebug      # отладочная
./gradlew :app:assembleRelease    # релизная (подписана debug-ключом)
```

Min SDK 24 · Target SDK 37 · Kotlin (встроенный в AGP 9)

## Лицензия

Распростаняется по [GNU GPL v2](LICENSE).

## Благодарности

- UX вдохновлён [Wavio](https://github.com/Joel-Mercier/wavio).
- Спецификация [Subsonic API](https://www.subsonic.org/pages/api.jsp),
  проверено на [Navidrome](https://www.navidrome.org/).
