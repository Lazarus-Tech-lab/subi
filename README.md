**English** · [Русский](README.ru.md)

# subi

An Android client for the **Subsonic API**, tuned for **Navidrome**.
UX inspired by [Wavio](https://github.com/Joel-Mercier/wavio), UI —
**Material 3** (Jetpack Compose).

<p align="center">
  <img src="docs/screenshots/home.jpg" width="185" alt="Home">
  <img src="docs/screenshots/library.jpg" width="185" alt="Library">
  <img src="docs/screenshots/album.jpg" width="185" alt="Album">
  <img src="docs/screenshots/artist.jpg" width="185" alt="Artist">
  <img src="docs/screenshots/player.jpg" width="185" alt="Player">
  <img src="docs/screenshots/settings.jpg" width="185" alt="Settings">
</p>

## Features

- **Subsonic / OpenSubsonic**: artists, albums, playlists, genres, top songs
  and search — everything goes through your own server (Navidrome and
  compatible backends).
- **My Wave**: a streaming card with an animated background, like in Yandex
  Music — presets (Favorites, random from your favorite artists, a mix of
  favorites and artists, "3 favorites + 1 new"), play/pause without touching
  whatever else is playing.
- **Snippets**: a full-screen vertical feed of 30-second excerpts from random
  places of random songs — swipe to skip, double-tap to like, the feed never
  ends.
- **Home**: greeting, draggable and switchable sections, pull-to-refresh that
  reshuffles the dynamic carousels (random tracks, genres, "more from this
  artist"), skeletons instead of spinners.
- **Year in Review**: estimated listening summary built from server play
  counts.
- **Library**: liked songs, albums and playlists in one place, with shuffle
  and play buttons; "All" screens for every section.
- **Offline first**: streamed audio is cached on disk (Media3 `SimpleCache`,
  512 MiB LRU) and single tracks can be downloaded from the player menu;
  albums, playlists, favorites and the catalogue open without a server. API
  JSON responses are cached for 15 minutes and served stale when the network
  is gone ([docs/CACHE.md](docs/CACHE.md)).
- **Player**: crossfade between tracks (0–10 s, globally or per album and
  playlist), queue with drag & drop reorder and swipe-to-remove, gestures on
  the mini-player, lyrics, similar tracks and scrobbling to your server
  (now-playing + submission at 50 %).
- **Now-playing marker**: an animated three-bar equalizer over the cover of
  the track that is currently playing — in every list, freezing on pause.
- **Themes**: Material 3 with dynamic color (Android 12+) plus eight palettes
  — Gruvbox, Nord, Solarized, Dracula, Tokyo Night, Catppuccin, Everforest —
  each in a light and a dark variant.
- **Languages**: Russian and English, picked from the system language on the
  first run and changeable in settings.
- **Baseline Profile** baked into the release build for a fast cold start.

## Documentation

| Document | Contents |
|---|---|
| [docs/PLAN.md](docs/PLAN.md) | Plan and phase-by-phase roadmap |
| [docs/UX.md](docs/UX.md) | UX specification: navigation, screens, gestures |
| [docs/UI.md](docs/UI.md) | Material 3: theme, components, dimensions |
| [docs/subsonic-api.md](docs/subsonic-api.md) | Subsonic / OpenSubsonic integration |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Technical architecture |
| [docs/CACHE.md](docs/CACHE.md) | Caching: albums, playlists, tracks, API responses |
| [docs/CHANGELOG.md](docs/CHANGELOG.md) | Changelog |

## Tech stack

Jetpack Compose · Material 3 (dynamic color) · Media3 ExoPlayer ·
Hilt · Retrofit + Kotlinx Serialization · Room · Coil

## Build

```sh
./gradlew :app:assembleDebug      # debug
./gradlew :app:assembleRelease    # release (signed with the debug key)
```

Min SDK 24 · Target SDK 37 · Kotlin (bundled with AGP 9)

## License

Released under the [GNU GPL v2](LICENSE).

## Credits

- UX inspired by [Wavio](https://github.com/Joel-Mercier/wavio).
- Built on the [Subsonic API](https://www.subsonic.org/pages/api.jsp)
  specification, tested against [Navidrome](https://www.navidrome.org/).
