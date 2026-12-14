# Caching: albums, playlists and tracks

This document describes how Subi stores music locally and how the app behaves
with and without a network connection. It is the source of truth for the
caching architecture; `ARCHITECTURE.md` gives the high-level overview.

## 1. Layers at a glance

| Layer | Storage | Purpose |
|---|---|---|
| Downloaded audio | `filesDir/offline_audio/<scope>_<trackId>.audio` or a user-picked SAF folder | Full tracks for offline playback |
| Track registry | Room `cached_tracks` | Metadata, file path, size, like flag and favourite order |
| Album metadata | Room `cached_albums` | Serialized `AlbumWithSongs` (header + tracks) |
| Playlist metadata | Room `cached_playlists` | Serialized `PlaylistWithSongs` (header + ordered entries) |
| Downloaded collection registry | Room `downloaded_collections` | The "Downloaded" section in Favorites |
| API response cache | Room `api_cache` | Successful read-only JSON responses of the catalogue |
| Cover cache | `filesDir/covers/<scope>_<coverArtId>.img` + Coil memory/disk cache | Artwork without a network |
| Streaming cache | `cacheDir/audio_stream_cache` (Media3 `SimpleCache`, LRU 512 MiB) | Partially played streams between app launches |

All Room tables live in `subi.db` (schema version 7). See
`app/src/main/java/ru/lazarus/subi/data/db/SubiDatabase.kt` for the entities and
migrations and `docs/ARCHITECTURE.md` for the module layout.

## 2. Cache scope: binding data to a server and account

Every row and every file belongs to a **scope** — a hash of the pair
`(serverUrl, username)` (`data/session/CacheScope.kt`). The hash is stored in
the `serverKey` column and used as a filename prefix, so switching servers or
accounts cannot mix caches. `u` (the user) is also kept in API cache keys;
`serverUrl` is part of the request URL, and the cache adds the scope explicitly.

Older databases (version 6 and below) have `serverKey = ''`. On first use,
`MusicCacheRepositoryImpl.scope()` adopts those rows into the current scope.
Their file paths stay unchanged, so existing downloads keep working. Legacy
covers are renamed to the scoped filename on demand. `clearAll()` removes data
only for the current scope (API responses are cleared globally).

## 3. Tracks

### 3.1 Download

`MusicCacheRepositoryImpl.download()` runs on `Dispatchers.IO`:

1. Ensure the artwork is cached (`CoverCache.ensure`); a failure here is
   non-fatal.
2. Pick storage from `SettingsStore` — app folder or a document tree via SAF.
   If the SAF permission was revoked, the app silently falls back to its own
   folder.
3. Call `SubsonicClient.download(id)` (the raw `download` endpoint, not
   `stream`) and write into a temporary `.part` file/document. On failure the
   partial file is deleted, so the registry never points at a broken file.
4. On success, rename `.part` to the final file (app folder) or create the
   final SAF document and delete the temporary one.
5. `INSERT OR REPLACE` a `CachedTrackEntity` with metadata, path, size and
   scope. The like flag and `starredIndex` are preserved from the old row, or
   taken from the last server `getStarred2` order. If the path changed, the
   previous file is deleted.

`ensureCached()` only downloads when `isCached(id)` is false — this is how
auto-caching avoids touching the network twice.

### 3.2 Reading and deleting

- `localUri(id)` returns a `content://` URI as-is, or a `file://` URI only when
  the file exists and is non-empty.
- `cachedTracks()` is a Room `Flow`; the UI observes it in Favorites, search,
  My Wave, snippets and the player.
- `remove(id)` deletes the file/document and the registry row.

### 3.3 Likes and order

`updateStarredIds(ids)` is called after every successful `getStarred2`. The
index in that server list becomes `starredIndex` (0 = most recently liked), so
the offline favourites list has the same order as the online one.
`setTrackStarred()` applies an optimistic like immediately with index `-1`;
the next reconciliation fixes the exact position. The Room query sorts liked
tracks by `starredIndex`, then the rest by download date.

## 4. Albums and playlists

### 4.1 Saving and opening

`saveAlbum()` / `savePlaylist()` serialize the whole `AlbumWithSongs` /
`PlaylistWithSongs` into the corresponding table (replace by id). Both are
called whenever a screen successfully fetches the entity from the server, and
by the download service.

`AlbumViewModel` and `PlaylistViewModel` use the same offline-first pattern:

1. Try `offlineAlbum(id)` / `offlinePlaylist(id)` and render it immediately —
   no 15-second timeout in front of a downloaded collection.
2. In the background, fetch from the server. On success, save fresh JSON and
   re-render. On failure, keep the already displayed offline data.
3. If there is no local data, the server is the only source; failure shows an
   error.

### 4.2 Fallback reconstruction and TTL

`offlineAlbum` / `offlinePlaylist` look for fresh JSON first (up to
`METADATA_TTL_MS = 7 days` old). If it is missing or expired, they rebuild the
entity from the downloaded-collection registry plus `cached_tracks`:

- `buildOfflineAlbum` matches tracks by album name (case-insensitive) and
  uses the collection id for the header.
- `buildOfflinePlaylist` uses all cached tracks in **download order**; the
  exact server order exists only in the saved JSON.
- A `starred` flag is emitted as `"1"` / `null` because the DTO expects a
  timestamp string and only presence matters for the UI.

If reconstruction is impossible, expired JSON is still returned as a
last resort: stale data is better than an empty screen offline. Online, the
background refresh replaces it immediately.

### 4.3 Downloading a whole collection

`FavoriteCacheService.cacheCollection()` (from the context menu or auto-cache):

1. Fetch album/playlist from the server and **save its metadata first**.
2. Skip tracks already cached; download the rest one by one with a foreground
   notification (progress in tracks and bytes, Cancel action).
3. Register the collection in `downloaded_collections` only if metadata was
   saved and not every pending track failed. If all tracks were already
   downloaded earlier, the collection is still (re)registered — otherwise it
   would disappear from "Downloaded".
4. Failed tracks are kept in a `retryQueue`; the notification's Retry action
   downloads them later.

Deleting a playlist removes the server playlist, its local cover, its cached
JSON and the collection registry row. Deleting an album's cache is only done
by `clearAll()`.

## 5. API response cache (catalogue JSON)

`ApiCacheInterceptor` (`subsonic-api` module) is installed in
`SubsonicClient` after `AuthInterceptor`:

- Only `GET ...?f=json` requests to a whitelist of read-only catalogue
  endpoints are cacheable (`getAlbumList2`, `getStarred2`, `getAlbum`,
  `getPlaylist(s)`, `getArtist(s)`, `getGenres`, `search2/3`, etc.).
  Mutations and `ping` are never cached, so login checks and writes always
  reach the server.
- **Non-deterministic endpoints are never cached.** `getRandomSongs` is
  excluded on purpose: the key only depends on the query parameters, so every
  `getRandomSongs?size=30` would hit the same entry and return the same
  "random" batch for the whole TTL. That is what made the snippets feed loop
  after the first page (`SnippetsViewModel.loadMore()` re-appended the cached
  batch). The same applies to any endpoint whose answer is not a pure function
  of its parameters.
- The key strips one-time auth parameters `t/s/v/c` but keeps `u` and all
  real query parameters, so different users and requests do not collide.
- A **fresh** response (TTL 15 minutes) is served without a network request.
  An expired entry triggers a normal request; if that request throws
  `IOException`, the stale body is served as a last resort and marked with
  `X-Subi-From-Cache: 1`.
- Only responses with `"status":"ok"` are cached — Subsonic errors arrive
  with HTTP 200 and must not be stored.
- **Every successful mutation clears the cache.** `SubsonicClient` wraps
  `star`, `unstar`, `setRating` and playlist writes; `NavidromeClient` does the
  same for playlist reordering/cover edits. Without this, unstarring an album
  would keep it liked in `getStarred2`/`getAlbum` responses for the whole TTL.
  `setAlbumStarred()` also updates the saved album JSON immediately.
  The cache exposes `invalidationVersion`; Favorites uses it to force a
  refresh after a mutation while skipping redundant refreshes within 60 s.
- `RoomSubsonicResponseCache` stores bodies in `api_cache`, keeps at most 400
  entries (trimmed every 16 writes), and exposes an `offline` StateFlow that
  is `true` when the last response came from the cache.

Binary responses (`stream`, `download`, `getCoverArt`) bypass this layer.

## 6. Playback and auto-cache

- `PlayerController` builds each `MediaItem` with
  `musicCache.localUri(id) ?: clientFactory.streamUrl(id)` — downloaded tracks
  always play from disk. `PlaybackService` uses `CacheDataSource.Factory`
  with a cache key that removes `u/t/s/v/c/f`, so streamed audio is reused
  between launches.
- `CoverArtResolver` prefers a local file and falls back to an unsigned
  (stable-key) `getCoverArt` URL loaded by Coil's memory + disk cache.
- `FavoriteCacheScheduler.startIfNeeded()` runs at startup and on Favorites
  refresh. It starts `FavoriteCacheService` only when the setting is enabled
  *and* some favourite tracks are not downloaded yet. Silent requests skip
  the "already cached" notification.
- Settings can also auto-cache all favourite albums and playlists; each is
  processed by the same collection download flow, silently.
- "Clear cache" in Settings removes audio files, all four domain tables for
  the current scope, all API responses, permanent covers, the stream cache
  and Coil's disk cache.

## 7. Known limitations

- Fallback playlist order is download order, not the server order.
- A cached album/playlist is only refreshed when its screen is opened (or
  the download service is run); the TTL only decides which local copy is
  preferred offline.
- Old rows without a scope are adopted once; files orphaned by a previous
  scope remain on disk until manually removed.
- SAF storage depends on a persisted write permission; losing it silently
  redirects new downloads to the app folder.
- The scope is derived from the active session. If a session is not yet
  available, flows read no rows until `scope()` adopts legacy data on the
  next suspending call.
