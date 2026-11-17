# Subi — Agents Log

## Итерация 1: Обзор текущего состояния модуля subsonic-api

**Дата:** 2025-01-XX  
**Статус:** ✅ Анализ завершён

### Что уже реализовано (100% по спецификации Subsonic REST API v1.16.1):

#### System (2/2)
- ✅ `ping()` — проверка учётных данных
- ✅ `getLicense()` — информация о лицензии

#### Browsing (17/17)
- ✅ `getMusicFolders()` — музыкальные папки
- ✅ `getIndexes()` — индекс артистов (folder-based)
- ✅ `getMusicDirectory(id)` — файлы в директории
- ✅ `getGenres()` — жанры
- ✅ `getArtists(musicFolderId?)` — артисты (ID3)
- ✅ `getArtist(id)` — артист с альбомами
- ✅ `getAlbum(id)` — альбом с песнями
- ✅ `getSong(id)` — детали песни
- ✅ `getVideos()` — видео-файлы
- ✅ `getVideoInfo(id)` — детали видео
- ✅ `getArtistInfo(id, count?, includeNotPresent?)` — био артиста
- ✅ `getArtistInfo2(id, count?, includeNotPresent?)` — ID3 версия
- ✅ `getAlbumInfo(id)` — заметки об альбоме
- ✅ `getAlbumInfo2(id)` — ID3 версия
- ✅ `getSimilarSongs(id, count?)` — похожие песни
- ✅ `getSimilarSongs2(id, count?)` — ID3 версия
- ✅ `getTopSongs(artist, count?)` — топ песни

#### Album/Song Lists (6/6)
- ✅ `getAlbumList(type, size?, offset?, fromYear?, toYear?, genre?, musicFolderId?)`
- ✅ `getAlbumList2(type, size?, offset?, fromYear?, toYear?, genre?, musicFolderId?)`
- ✅ `getRandomSongs(size?, genre?, fromYear?, toYear?, musicFolderId?)`
- ✅ `getSongsByGenre(genre, count?, offset?, musicFolderId?)`
- ✅ `getNowPlaying()` — что играют
- ✅ `getStarred(musicFolderId?)` / `getStarred2(musicFolderId?)`

#### Searching (2/2)
- ✅ `search2(query, ...)` — folder-based
- ✅ `search3(query, ...)` — ID3-based

#### Playlists (5/5)
- ✅ `getPlaylists(username?)`
- ✅ `getPlaylist(id)`
- ✅ `createPlaylist(playlistId?, name?, songIds?)`
- ✅ `updatePlaylist(playlistId, name?, comment?, public?, songIdsToAdd?, songIndicesToRemove?)`
- ✅ `deletePlaylist(id)`

#### Media Retrieval (7/7)
- ✅ `stream(id, ...)` — binary
- ✅ `download(id)` — binary
- ✅ `hls(id, bitRates?, audioTrack?)` — binary
- ✅ `getCaptions(id, format?)` — binary
- ✅ `getCoverArt(id, size?)` — binary
- ✅ `getLyrics(artist?, title?)`
- ✅ `getAvatar(username)` — binary

#### Annotation (4/4)
- ✅ `star(ids?, albumIds?, artistIds?)`
- ✅ `unstar(ids?, albumIds?, artistIds?)`
- ✅ `setRating(id, rating)`
- ✅ `scrobble(ids, times?, submission?)`

#### Sharing (4/4)
- ✅ `getShares()`
- ✅ `createShare(ids, description?, expires?)`
- ✅ `updateShare(id, description?, expires?)`
- ✅ `deleteShare(id)`

#### Podcasts (7/7)
- ✅ `getPodcasts(includeEpisodes?, id?)`
- ✅ `getNewestPodcasts(count?)`
- ✅ `refreshPodcasts()`
- ✅ `createPodcastChannel(url)`
- ✅ `deletePodcastChannel(id)`
- ✅ `deletePodcastEpisode(id)`
- ✅ `downloadPodcastEpisode(id)` — binary

#### Jukebox (1/1)
- ✅ `jukeboxControl(action, index?, offset?, songIds?, gain?)`

#### Internet Radio (4/4)
- ✅ `getInternetRadioStations()`
- ✅ `createInternetRadioStation(streamUrl, name, homepageUrl?)`
- ✅ `updateInternetRadioStation(id, streamUrl, name, homepageUrl?)`
- ✅ `deleteInternetRadioStation(id)`

#### Chat (2/2)
- ✅ `getChatMessages(since?)`
- ✅ `addChatMessage(message)`

#### Users (6/6)
- ✅ `getUser(username)`
- ✅ `getUsers()`
- ✅ `createUser(...)`
- ✅ `updateUser(...)`
- ✅ `deleteUser(username)`
- ✅ `changePassword(username, password)`

#### Bookmarks (3/3)
- ✅ `getBookmarks()`
- ✅ `createBookmark(id, position, comment?)`
- ✅ `deleteBookmark(id)`

#### Play Queue (2/2)
- ✅ `getPlayQueue()`
- ✅ `savePlayQueue(ids, current?, position?)`

#### Scanning (2/2)
- ✅ `getScanStatus()`
- ✅ `startScan()`

### Архитектура модуля:
```
subsonic-api/
├── src/main/kotlin/ru/lazarus/subi/subsonic/
│   ├── SubsonicApi.kt          — Retrofit интерфейс (100% методов)
│   ├── SubsonicClient.kt       — Обёртка с публичными методами + URL generation
│   ├── SubsonicDto.kt          — Все DTO data classes (40+ типов)
│   ├── SubsonicConverterFactory.kt — Парсинг envelope + error handling
│   ├── AuthInterceptor.kt      — Автоматическое добавление auth params
│   ├── AuthSigner.kt           — MD5 токен + salt
│   └── SubsonicException.kt    — Ошибки + ApiErrorKind enum
└── src/test/kotlin/ru/lazarus/subi/subsonic/
    ├── SubsonicClientTest.kt   — Интеграционные тесты (MockWebServer)
    ├── SubsonicDtoTest.kt      — Unit-тесты DTO (парсинг JSON)
    ├── AuthSignerTest.kt       — Unit-тесты MD5/token
    └── SubsonicExceptionTest.kt
```

### Стек:
- Kotlin + kotlinx-serialization (JSON)
- Retrofit2 + OkHttp
- Чистый JVM, без Android-зависимостей
- Тесты на MockWebServer

### Итерация 2: Исправление типов DTO по спецификации §19

**Дата:** 2025-01-XX  
**Статус:** ✅ Завершена

### Изменения:

#### SearchResult2Payload (SubsonicApi.kt)
Добавлены поля `offset` и `totalHits` (обязательные по спецификации §6), поле `match` для generic-совпадений.

```kotlin
data class SearchResult2Payload(
    val offset: Int = 0,
    val totalHits: Int = 0,
    val artist: List<Artist> = emptyList(),
    val album: List<Child> = emptyList(),
    val song: List<Song> = emptyList(),
    val match: List<Child> = emptyList(),  // NEW
)
```

#### Типизация entry по спецификации §19:

| DTO | Было | Стало | Причина |
|-----|------|-------|---------|
| `Bookmark.entry` | `Song` | `Child` | §16: entry может быть audiobook/podcast |
| `PlayQueue.entry` | `List<Song>` | `List<Child>` | §16: очередь может содержать разные типы |
| `Share.entry` | `List<Song>` | `List<Child>` | §10: entry — Child |
| `JukeboxPlaylist.entry` | `List<Song>` | `List<Child>` | §12: entry — Child |
| `PlaylistWithSongs.entry` | `List<Song>` | `List<Child>` | §7: entry — Child |
| `RandomSongsPayload.song` | `List<Song>` | `List<Child>` | §5: song — Child |
| `SongsByGenrePayload.song` | `List<Song>` | `List<Child>` | §5: song — Child |
| `SimilarSongsPayload.song` | `List<Song>` | `List<Child>` | §4: song — Child |
| `TopSongsPayload.song` | `List<Song>` | `List<Child>` | §4: song — Child |

### Почему Child, а не Song?
По спецификации §19, `Child` — базовый тип для song/album-dir/video. `Song` наследуется от него.
Использование `Child` корректнее отражает типизацию API. Так как `Song` имеет все поля `Child`,
это не ломает существующий код, но делает DTO точнее.

### TODO (следующие итерации):
- [x] Итерация 2: Добавить missing поля в DTO по спецификации §19
- [ ] Итерация 3: Обновить тесты под новые типы
- [ ] Итерация 4: OpenSubsonic extensions (если нужно)
- [ ] Итерация 5: Улучшение error handling
- [ ] Итерация 6: Дополнительные тесты
