# Subsonic REST API (reference for local agents)

Source: https://www.subsonic.org/pages/api.jsp
Latest REST API version: **1.16.1** (Subsonic 6.1.4). Schema: https://www.subsonic.org/pages/inc/api/schema/subsonic-rest-api-1.16.1.xsd
Examples: `https://www.subsonic.org/pages/inc/api/examples/<name>_example_1.xml`

## 1. Basics

- Base URL: `http://your-server/rest/<method>` (legacy `.view` suffix also works, e.g. `ping.view`).
- Responses: XML by default (`<subsonic-response xmlns="http://subsonic.org/restapi" status="ok|failed" version="...">`), UTF-8. Binary methods (`stream`, `download`, `getCoverArt`, `getAvatar`, `getCaptions`, `hls`) return raw data on success and XML on error (content type starts with `text/xml`).
- URL-encode all parameters.
- Repeated parameters: pass the same name multiple times (`id=1&id=2`).
- Requires a valid license after 30-day trial (Subsonic Premium).

### Common parameters (all methods)

| Param | Req | Default | Description |
|---|---|---|---|
| `u` | Yes | | Username |
| `p` | Yes* | | Password, clear text or hex with `enc:` prefix (testing only since 1.13.0) |
| `t` | Yes* | | (1.13.0+) Token = `md5(password + salt)` |
| `s` | Yes* | | (1.13.0+) Random salt, >= 6 chars |
| `v` | Yes | | Client protocol version (e.g. `1.16.1`) |
| `c` | Yes | | Client app identifier |
| `f` | No | xml | `xml`, `json` (1.4.0+), `jsonp` (1.6.0+; set `callback`) |

\* Either `p`, or both `t` and `s`.

### Authentication

- <= 1.12.0: `...ping.view?u=joe&p=sesame&v=1.12.0&c=myapp` or `p=enc:736573616d65`.
- >= 1.13.0 (recommended): token = lowercase 32-char hex MD5 of UTF-8 `password + salt`.
  - password `sesame`, salt `c19b2d` -> token `26719a1196d2a940705a59634eb18eab`
  - `http://your-server/rest/ping.view?u=joe&t=26719a1196d2a940705a59634eb18eab&s=c19b2d&v=1.12.0&c=myapp`
  - Generate new salt for each request.

```kotlin
import java.security.MessageDigest
import java.security.SecureRandom

fun md5Hex(s: String): String =
    MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }          // lowercase hex

fun newSalt(): String =
    ByteArray(6).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

val salt = newSalt()
val token = md5Hex(password + salt)                       // send as t=<token>&s=<salt>
// md5Hex("sesame" + "c19b2d") == "26719a1196d2a940705a59634eb18eab"
```

### Errors

Failure: `status="failed"` and an `<error code=".." message=".."/>` child.

```xml
<subsonic-response xmlns="http://subsonic.org/restapi" status="failed" version="1.1.0">
  <error code="40" message="Wrong username or password"/>
</subsonic-response>
```

| Code | Meaning |
|---|---|
| 0 | Generic error |
| 10 | Required parameter missing |
| 20 | Incompatible protocol version, client must upgrade |
| 30 | Incompatible protocol version, server must upgrade |
| 40 | Wrong username or password |
| 41 | Token authentication not supported for LDAP users |
| 50 | User not authorized for the operation |
| 60 | Trial period over, upgrade to Premium |
| 70 | Requested data not found |

### Versions

| Subsonic | REST API |
|---|---|
| 6.1.4 | 1.16.1 |
| 6.1.2 | 1.16.0 |
| 6.1 | 1.15.0 |
| 6.0 | 1.14.0 |
| 5.3 | 1.13.0 |
| 5.2 | 1.12.0 |
| 5.1 | 1.11.0 |
| 4.9 | 1.10.2 |
| 4.8 | 1.9.0 |
| 4.7 | 1.8.0 |
| 4.6 | 1.7.0 |
| 4.5 | 1.6.0 |
| 4.4 | 1.5.0 |
| 4.2 | 1.4.0 |
| 4.1 | 1.3.0 |
| 4.0 | 1.2.0 |
| 3.9 | 1.1.1 |
| 3.8 | 1.1.0 |

Compatibility: server supports a client iff major versions are equal and client minor <= server minor. Patch is ignored.

### File structure vs ID3 tags

Since 1.8.0 there are two parallel method families:
- **Folder-based:** `getIndexes`, `getMusicDirectory`, `getAlbumList`, `getStarred`, `search2`, `getArtistInfo`, `getSimilarSongs`, `getAlbumInfo`.
- **ID3-based:** `getArtists`, `getArtist`, `getAlbum`, `getAlbumList2`, `getStarred2`, `search3`, `getArtistInfo2`, `getSimilarSongs2`, `getAlbumInfo2`.

Do not mix IDs between the two families.

## 2. Method index

| Group | Methods |
|---|---|
| System | ping, getLicense |
| Browsing | getMusicFolders, getIndexes, getMusicDirectory, getGenres, getArtists, getArtist, getAlbum, getSong, getVideos, getVideoInfo, getArtistInfo, getArtistInfo2, getAlbumInfo, getAlbumInfo2, getSimilarSongs, getSimilarSongs2, getTopSongs |
| Lists | getAlbumList, getAlbumList2, getRandomSongs, getSongsByGenre, getNowPlaying, getStarred, getStarred2 |
| Searching | search (deprecated), search2, search3 |
| Playlists | getPlaylists, getPlaylist, createPlaylist, updatePlaylist, deletePlaylist |
| Media retrieval | stream, download, hls, getCaptions, getCoverArt, getLyrics, getAvatar |
| Annotation | star, unstar, setRating, scrobble |
| Sharing | getShares, createShare, updateShare, deleteShare |
| Podcast | getPodcasts, getNewestPodcasts, refreshPodcasts, createPodcastChannel, deletePodcastChannel, deletePodcastEpisode, downloadPodcastEpisode |
| Jukebox | jukeboxControl |
| Internet radio | getInternetRadioStations, createInternetRadioStation, updateInternetRadioStation, deleteInternetRadioStation |
| Chat | getChatMessages, addChatMessage |
| Users | getUser, getUsers, createUser, updateUser, deleteUser, changePassword |
| Bookmarks | getBookmarks, createBookmark, deleteBookmark, getPlayQueue, savePlayQueue |
| Scanning | getScanStatus, startScan |

Conventions below: "Returns" names the child element of `<subsonic-response>`; "empty" = just the root element. Notation `Req`: Y = required, N = optional.

## 3. System

### ping
`/rest/ping` (1.0.0). Connectivity test. No extra params. Returns empty.

### getLicense
`/rest/getLicense` (1.0.0). License details. No extra params. Returns `<license>`.

## 4. Browsing

### getMusicFolders
`/rest/getMusicFolders` (1.0.0). All top-level music folders. No params. Returns `<musicFolders>`.

### getIndexes
`/rest/getIndexes` (1.0.0). Indexed structure of all artists (folder-based).

| Param | Req | Description |
|---|---|---|
| `musicFolderId` | N | Only artists in this folder |
| `ifModifiedSince` | N | Return only if changed since (ms since epoch) |

Returns `<indexes>`.

### getMusicDirectory
`/rest/getMusicDirectory` (1.0.0). Files in a directory (albums of an artist, songs of an album).

| Param | Req | Description |
|---|---|---|
| `id` | Y | Folder ID from getIndexes / getMusicDirectory |

Returns `<directory>`.

### getGenres
`/rest/getGenres` (1.9.0). All genres. No params. Returns `<genres>`.

### getArtists
`/rest/getArtists` (1.8.0). Like getIndexes, ID3-based.

| Param | Req | Description |
|---|---|---|
| `musicFolderId` | N | Only artists in this folder |

Returns `<artists>`.

### getArtist
`/rest/getArtist` (1.8.0). Artist details with album list (ID3). Param: `id` (Y) artist ID. Returns `<artist>`.

### getAlbum
`/rest/getAlbum` (1.8.0). Album details with songs (ID3). Param: `id` (Y) album ID. Returns `<album>`.

### getSong
`/rest/getSong` (1.8.0). Song details. Param: `id` (Y). Returns `<song>`.

### getVideos
`/rest/getVideos` (1.8.0). All video files. No params. Returns `<videos>`.

### getVideoInfo
`/rest/getVideoInfo` (1.14.0). Video details incl. audio tracks, captions, conversions. Param: `id` (Y) video ID. Returns `<videoInfo>`.

### getArtistInfo
`/rest/getArtistInfo` (1.11.0). Bio, image URLs, similar artists (last.fm).

| Param | Req | Default | Description |
|---|---|---|---|
| `id` | Y | | Artist, album or song ID |
| `count` | N | 20 | Max similar artists |
| `includeNotPresent` | N | false | Include artists not in library |

Returns `<artistInfo>`.

### getArtistInfo2
`/rest/getArtistInfo2` (1.11.0). Same as getArtistInfo, ID3-based; `id` = artist ID. Same params (`id` Y, `count` 20, `includeNotPresent` false). Returns `<artistInfo2>`.

### getAlbumInfo
`/rest/getAlbumInfo` (1.14.0). Album notes, image URLs (last.fm). Param: `id` (Y) album or song ID. Returns `<albumInfo>`.

### getAlbumInfo2
`/rest/getAlbumInfo2` (1.14.0). ID3-based; `id` (Y) album ID. Returns `<albumInfo>`.

### getSimilarSongs
`/rest/getSimilarSongs` (1.11.0). Random songs from artist and similar artists (last.fm); for artist radio.

| Param | Req | Default | Description |
|---|---|---|---|
| `id` | Y | | Artist, album or song ID |
| `count` | N | 50 | Max songs |

Returns `<similarSongs>`.

### getSimilarSongs2
`/rest/getSimilarSongs2` (1.11.0). ID3-based; `id` = artist ID; `count` default 50. Returns `<similarSongs2>`.

### getTopSongs
`/rest/getTopSongs` (1.13.0). Top songs for an artist (last.fm).

| Param | Req | Default | Description |
|---|---|---|---|
| `artist` | Y | | Artist **name** |
| `count` | N | 50 | Max songs |

Returns `<topSongs>`.

## 5. Album/song lists

### getAlbumList
`/rest/getAlbumList` (1.2.0). Folder-based album lists.

| Param | Req | Default | Description |
|---|---|---|---|
| `type` | Y | | `random`, `newest`, `highest`, `frequent`, `recent`; 1.8.0+: `alphabeticalByName`, `alphabeticalByArtist`, `starred`; 1.10.1+: `byYear`, `byGenre` |
| `size` | N | 10 | Max 500 |
| `offset` | N | 0 | Paging offset |
| `fromYear` | Y if `byYear` | | Start year (if > toYear, reverse chronological) |
| `toYear` | Y if `byYear` | | End year |
| `genre` | Y if `byGenre` | | Genre name, e.g. "Rock" |
| `musicFolderId` | N | | (1.11.0+) Folder filter |

Returns `<albumList>`.

### getAlbumList2
`/rest/getAlbumList2` (1.8.0). ID3-based. Same params; `type` values: `random`, `newest`, `frequent`, `recent`, `starred`, `alphabeticalByName`, `alphabeticalByArtist`, `byYear`, `byGenre` (no `highest`). `musicFolderId` since 1.12.0. Returns `<albumList2>`.

### getRandomSongs
`/rest/getRandomSongs` (1.2.0).

| Param | Req | Default | Description |
|---|---|---|---|
| `size` | N | 10 | Max 500 |
| `genre` | N | | Genre filter |
| `fromYear` | N | | Published after or in this year |
| `toYear` | N | | Published before or in this year |
| `musicFolderId` | N | | Folder filter |

Returns `<randomSongs>`.

### getSongsByGenre
`/rest/getSongsByGenre` (1.9.0).

| Param | Req | Default | Description |
|---|---|---|---|
| `genre` | Y | | As returned by getGenres |
| `count` | N | 10 | Max 500 |
| `offset` | N | 0 | Paging |
| `musicFolderId` | N | | (1.12.0+) Folder filter |

Returns `<songsByGenre>`.

### getNowPlaying
`/rest/getNowPlaying` (1.0.0). What all users are playing now. No params. Returns `<nowPlaying>`.

### getStarred
`/rest/getStarred` (1.8.0). Starred songs, albums, artists. Param: `musicFolderId` (N, 1.12.0+). Returns `<starred>`.

### getStarred2
`/rest/getStarred2` (1.8.0). ID3-based. Param: `musicFolderId` (N, 1.12.0+). Returns `<starred2>`.

## 6. Searching

### search (deprecated since 1.4.0, use search2)
`/rest/search` (1.0.0).

| Param | Req | Default | Description |
|---|---|---|---|
| `artist` | N | | Artist |
| `album` | N | | Album |
| `title` | N | | Song title |
| `any` | N | | All fields |
| `count` | N | 20 | Max results |
| `offset` | N | 0 | Paging |
| `newerThan` | N | | Only newer than (ms since epoch) |

Returns `<searchResult>`.

### search2
`/rest/search2` (1.4.0). Folder-based.

| Param | Req | Default | Description |
|---|---|---|---|
| `query` | Y | | Search query |
| `artistCount` | N | 20 | Max artists |
| `artistOffset` | N | 0 | Artist paging |
| `albumCount` | N | 20 | Max albums |
| `albumOffset` | N | 0 | Album paging |
| `songCount` | N | 20 | Max songs |
| `songOffset` | N | 0 | Song paging |
| `musicFolderId` | N | | (1.12.0+) Folder filter |

Returns `<searchResult2>`.

### search3
`/rest/search3` (1.8.0). ID3-based; same params as search2. Returns `<searchResult3>`.

## 7. Playlists

### getPlaylists
`/rest/getPlaylists` (1.0.0). Playlists the user may play.

| Param | Req | Description |
|---|---|---|
| `username` | N | (1.8.0+) Playlists of this user; caller must be admin |

Returns `<playlists>`.

### getPlaylist
`/rest/getPlaylist` (1.0.0). Param: `id` (Y) playlist ID. Returns `<playlist>`.

### createPlaylist
`/rest/createPlaylist` (1.2.0). Create or update (replace songs).

| Param | Req | Description |
|---|---|---|
| `playlistId` | Y if updating | Playlist ID |
| `name` | Y if creating | Name |
| `songId` | N | Song ID; repeat per song |

Since 1.14.0 returns the `<playlist>`; earlier, empty.

### updatePlaylist
`/rest/updatePlaylist` (1.8.0). Owner only.

| Param | Req | Description |
|---|---|---|
| `playlistId` | Y | Playlist ID |
| `name` | N | Name |
| `comment` | N | Comment |
| `public` | N | `true`/`false` visibility |
| `songIdToAdd` | N | Add song; repeatable |
| `songIndexToRemove` | N | Remove song at position; repeatable |

Returns empty.

### deletePlaylist
`/rest/deletePlaylist` (1.2.0). Param: `id` (Y). Returns empty.

## 8. Media retrieval

### stream
`/rest/stream` (1.0.0). Streams a media file. Binary on success.

| Param | Req | Default | Description |
|---|---|---|---|
| `id` | Y | | File ID |
| `maxBitRate` | N | | (1.2.0+) kbps limit; 0 = none |
| `format` | N | | (1.6.0+) Preferred target format (`mp3`, `flv`...); 1.9.0+: `raw` disables transcoding |
| `timeOffset` | N | | Video only: start offset in seconds |
| `size` | N | | (1.6.0+) Video only: `WxH`, e.g. `640x480` |
| `estimateContentLength` | N | false | (1.8.0+) Set estimated Content-Length for transcoded media |
| `converted` | N | false | (1.14.0+) Video only: return MP4 conversion if it exists |

### download
`/rest/download` (1.0.0). Original file, no transcoding. Param: `id` (Y). Binary.

### hls
`/rest/hls.m3u8` (1.8.0). HLS playlist for video/audio, supports adaptive bitrate.

| Param | Req | Description |
|---|---|---|
| `id` | Y | Media file ID |
| `bitRate` | N | kbps limit; repeat for variant playlist (adaptive); 1.9.0+: `bitRate=1000@480x360` |
| `audioTrack` | N | Audio track ID (see getVideoInfo) |

Returns M3U8 (`application/vnd.apple.mpegurl`) or XML on error.

### getCaptions
`/rest/getCaptions` (1.14.0). Video subtitles.

| Param | Req | Description |
|---|---|---|
| `id` | Y | Video ID |
| `format` | N | `srt` or `vtt` |

Returns raw captions.

### getCoverArt
`/rest/getCoverArt` (1.0.0).

| Param | Req | Description |
|---|---|---|
| `id` | Y | Song, album or artist ID |
| `size` | N | Scale image to this size |

Returns binary image.

### getLyrics
`/rest/getLyrics` (1.2.0). Params: `artist` (N), `title` (N). Returns `<lyrics>` (empty if none).

### getAvatar
`/rest/getAvatar` (1.8.0). Param: `username` (Y). Returns binary image.

## 9. Media annotation

### star / unstar
`/rest/star`, `/rest/unstar` (1.8.0). All params optional, each repeatable:

| Param | Description |
|---|---|
| `id` | File (song) or folder (album/artist) ID (folder-based) |
| `albumId` | Album ID (ID3-based) |
| `artistId` | Artist ID (ID3-based) |

Returns empty.

### setRating
`/rest/setRating` (1.6.0). Params: `id` (Y) song/album/artist; `rating` (Y) 1-5, or 0 to remove. Returns empty.

### scrobble
`/rest/scrobble` (1.5.0). Registers local playback: scrobbles to last.fm (if configured), updates play count/last played and Now Playing (1.11.0+). Multiple `id` (and `time`) allowed since 1.8.0.

| Param | Req | Default | Description |
|---|---|---|---|
| `id` | Y | | File ID |
| `time` | N | | (1.8.0+) Time of listening, ms since epoch |
| `submission` | N | true | `true` = submission, `false` = "now playing" notification |

Returns empty.

## 10. Sharing

User needs share permission (Settings > Users > "allowed to share files with anyone").

- **getShares** `/rest/getShares` (1.6.0): no params. Returns `<shares>`.
- **createShare** `/rest/createShare` (1.6.0): `id` (Y, repeatable: song/album/video), `description` (N), `expires` (N, ms since epoch). Returns `<shares>` with one `<share>`.
- **updateShare** `/rest/updateShare` (1.6.0): `id` (Y), `description` (N), `expires` (N; 0 removes expiration). Returns empty.
- **deleteShare** `/rest/deleteShare` (1.6.0): `id` (Y). Returns empty.

## 11. Podcasts

Admin-type methods need Podcast administration permission.

- **getPodcasts** `/rest/getPodcasts` (1.6.0): `includeEpisodes` (N, default true, 1.9.0+), `id` (N, 1.9.0+, single channel). Returns `<podcasts>`.
- **getNewestPodcasts** `/rest/getNewestPodcasts` (1.13.0): `count` (N, default 20). Returns `<newestPodcasts>`.
- **refreshPodcasts** `/rest/refreshPodcasts` (1.9.0): no params. Returns empty. (Needs podcast admin role.)
- **createPodcastChannel** `/rest/createPodcastChannel` (1.9.0): `url` (Y). Returns empty. (Needs podcast admin role.)
- **deletePodcastChannel** `/rest/deletePodcastChannel` (1.9.0): `id` (Y). Returns empty. (Needs podcast admin role.)
- **deletePodcastEpisode** `/rest/deletePodcastEpisode` (1.9.0): `id` (Y). Returns empty. (Needs podcast admin role.)
- **downloadPodcastEpisode** `/rest/downloadPodcastEpisode` (1.9.0): `id` (Y). Returns empty. (Needs podcast admin role.)

## 12. Jukebox

### jukeboxControl
`/rest/jukeboxControl` (1.2.0). Playback on server audio hardware. Needs jukebox role.

| Param | Req | Description |
|---|---|---|
| `action` | Y | `get`, `status` (1.7.0+), `set` (1.7.0+), `start`, `stop`, `skip`, `add`, `clear`, `remove`, `shuffle`, `setGain` |
| `index` | N | For `skip`, `remove`: zero-based index |
| `offset` | N | (1.7.0+) For `skip`: seconds into the track |
| `id` | N | For `add`, `set`: song ID, repeatable (`set` = clear + add without changing current track) |
| `gain` | N | For `setGain`: float 0.0-1.0 |

Returns `<jukeboxStatus>`; for `get`, `<jukeboxPlaylist>`.

## 13. Internet radio

- **getInternetRadioStations** `/rest/getInternetRadioStations` (1.9.0): no params. Returns `<internetRadioStations>`.
- **createInternetRadioStation** `/rest/createInternetRadioStation` (1.16.0, admin): `streamUrl` (Y), `name` (Y), `homepageUrl` (N). Returns empty.
- **updateInternetRadioStation** `/rest/updateInternetRadioStation` (1.16.0, admin): `id` (Y), `streamUrl` (Y), `name` (Y), `homepageUrl` (N). Returns empty.
- **deleteInternetRadioStation** `/rest/deleteInternetRadioStation` (1.16.0, admin): `id` (Y). Returns empty.

## 14. Chat

- **getChatMessages** `/rest/getChatMessages` (1.2.0): `since` (N, ms since epoch). Returns `<chatMessages>`.
- **addChatMessage** `/rest/addChatMessage` (1.2.0): `message` (Y). Returns empty.

## 15. User management

### getUser
`/rest/getUser` (1.3.0). Param: `username` (Y); non-admins can only fetch themselves. Returns `<user>` (roles and folder access).

### getUsers
`/rest/getUsers` (1.8.0). Admin only. No params. Returns `<users>`.

### createUser
`/rest/createUser` (1.1.0). Admin. Returns empty.

| Param | Req | Default | Description |
|---|---|---|---|
| `username` | Y | | Name |
| `password` | Y | | Clear or hex (`enc:`) |
| `email` | Y | | Email |
| `ldapAuthenticated` | N | false | Authenticated via LDAP |
| `adminRole` | N | false | Administrator |
| `settingsRole` | N | true | Change personal settings/password |
| `streamRole` | N | true | Play files |
| `jukeboxRole` | N | false | Jukebox mode |
| `downloadRole` | N | false | Download files |
| `uploadRole` | N | false | Upload files |
| `playlistRole` | N | false | Create/delete playlists (no effect since 1.8.0) |
| `coverArtRole` | N | false | Change cover art and tags |
| `commentRole` | N | false | Create/edit comments and ratings |
| `podcastRole` | N | false | Administrate podcasts |
| `shareRole` | N | false | (1.8.0+) Share files |
| `videoConversionRole` | N | false | (1.15.0+) Start video conversions |
| `musicFolderId` | N | all | (1.12.0+) Allowed folder IDs; repeat per folder |

### updateUser
`/rest/updateUser` (1.10.1). Admin. Returns empty. Params: `username` (Y); all others optional: `password`, `email`, `ldapAuthenticated`, `adminRole`, `settingsRole`, `streamRole`, `jukeboxRole`, `downloadRole`, `uploadRole`, `coverArtRole`, `commentRole`, `podcastRole`, `shareRole`, `videoConversionRole` (1.15.0+), `musicFolderId` (1.12.0+, repeatable), `maxBitRate` (1.13.0+; legal: 0 = no limit, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320 kbps).

### deleteUser
`/rest/deleteUser` (1.3.0). Param: `username` (Y). Returns empty.

### changePassword
`/rest/changePassword` (1.1.0). Params: `username` (Y), `password` (Y; clear or `enc:` hex). Own password unless admin. Returns empty.

## 16. Bookmarks and play queue

- **getBookmarks** `/rest/getBookmarks` (1.9.0): no params. Returns `<bookmarks>`.
- **createBookmark** `/rest/createBookmark` (1.9.0): `id` (Y; overwrites existing for this file), `position` (Y, ms), `comment` (N). Personal. Returns empty.
- **deleteBookmark** `/rest/deleteBookmark` (1.9.0): `id` (Y). Returns empty.
- **getPlayQueue** `/rest/getPlayQueue` (1.12.0): no params. Returns `<playQueue>` (queue, current track, position), or empty if none saved.
- **savePlayQueue** `/rest/savePlayQueue` (1.12.0): `id` (Y, repeat per song), `current` (N, current song ID), `position` (N, ms in current song). Returns empty.

## 17. Library scanning

- **getScanStatus** `/rest/getScanStatus` (1.15.0): no params. Returns `<scanStatus>`.
- **startScan** `/rest/startScan` (1.15.0): no params. Returns `<scanStatus>`.

## 18. Quick recipes

```
# Connectivity
GET /rest/ping?u=USER&t=TOKEN&s=SALT&v=1.16.1&c=agent&f=json

# Browse (ID3): artists -> artist -> album -> song
getArtists -> getArtist?id=ARTIST_ID -> getAlbum?id=ALBUM_ID -> stream?id=SONG_ID

# Search
search3?query=beatles&artistCount=5&albumCount=5&songCount=20

# Newest albums, paged
getAlbumList2?type=newest&size=50&offset=0

# Playlist: create then append
createPlaylist?name=Mix&songId=1&songId=2
updatePlaylist?playlistId=PL_ID&songIdToAdd=3

# Stream with bitrate cap
stream?id=SONG_ID&maxBitRate=128&format=mp3
```

Tip for agents: use `f=json` (response is wrapped as `{"subsonic-response": {...}}`) to avoid XML parsing.

## 18a. Kotlin client example

JDK 11+ (`java.net.http`) plus `kotlinx-serialization-json` (`org.jetbrains.kotlinx:kotlinx-serialization-json`). No other dependencies.

```kotlin
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.serialization.json.*

class SubsonicException(val code: Int, message: String) :
    Exception("Subsonic error $code: $message")

class SubsonicClient(
    private val baseUrl: String,                 // e.g. "http://localhost:4040"
    private val user: String,
    private val password: String,
    private val clientName: String = "agent",
    private val apiVersion: String = "1.16.1",
    private val http: HttpClient = HttpClient.newHttpClient(),
) {
    private val random = SecureRandom()

    private fun md5Hex(s: String) =
        MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun newSalt() =
        ByteArray(6).also { random.nextBytes(it) }.joinToString("") { "%02x".format(it) }

    private fun enc(s: String) = URLEncoder.encode(s, Charsets.UTF_8)

    /** Full authenticated URL. Repeated parameters: pass the same key several times. */
    fun url(method: String, params: List<Pair<String, String>> = emptyList(), json: Boolean = true): String {
        val salt = newSalt()
        val all = buildList {
            add("u" to user)
            add("t" to md5Hex(password + salt))
            add("s" to salt)
            add("v" to apiVersion)
            add("c" to clientName)
            if (json) add("f" to "json")
            addAll(params)
        }
        return baseUrl.trimEnd('/') + "/rest/$method?" +
            all.joinToString("&") { "${enc(it.first)}=${enc(it.second)}" }
    }

    /** Calls a JSON method and returns the inner "subsonic-response" object; throws on status=failed. */
    fun call(method: String, vararg params: Pair<String, String>): JsonObject {
        val req = HttpRequest.newBuilder(URI.create(url(method, params.toList()))).GET().build()
        val body = http.send(req, HttpResponse.BodyHandlers.ofString()).body()
        val root = Json.parseToJsonElement(body).jsonObject["subsonic-response"]!!.jsonObject
        if (root["status"]?.jsonPrimitive?.content != "ok") {
            val e = root["error"]?.jsonObject
            throw SubsonicException(
                e?.get("code")?.jsonPrimitive?.int ?: 0,
                e?.get("message")?.jsonPrimitive?.content ?: "unknown error",
            )
        }
        return root
    }

    /** Binary methods: stream, download, getCoverArt, getAvatar, getCaptions. */
    fun bytes(method: String, vararg params: Pair<String, String>): ByteArray {
        val req = HttpRequest.newBuilder(URI.create(url(method, params.toList(), json = false))).GET().build()
        val resp = http.send(req, HttpResponse.BodyHandlers.ofByteArray())
        val type = resp.headers().firstValue("Content-Type").orElse("")
        if (type.startsWith("text/xml") || type.startsWith("application/json")) {
            throw SubsonicException(0, String(resp.body(), Charsets.UTF_8))   // error document
        }
        return resp.body()
    }
}

/** Servers may return a single object instead of a one-element array. */
fun JsonElement?.items(): List<JsonObject> = when (this) {
    null -> emptyList()
    is JsonArray -> map { it.jsonObject }
    is JsonObject -> listOf(this)
    else -> emptyList()
}
```

Usage:

```kotlin
import java.io.File

fun main() {
    val api = SubsonicClient("http://localhost:4040", user = "joe", password = "sesame")

    // Connectivity
    api.call("ping")

    // Browse (ID3): artists -> artist -> album -> song
    val artists = api.call("getArtists")["artists"]!!.jsonObject["index"].items()
        .flatMap { it["artist"].items() }
    val artistId = artists.first()["id"]!!.jsonPrimitive.content
    val albums = api.call("getArtist", "id" to artistId)["artist"]!!.jsonObject["album"].items()
    val albumId = albums.first()["id"]!!.jsonPrimitive.content
    val songs = api.call("getAlbum", "id" to albumId)["album"]!!.jsonObject["song"].items()
    val songId = songs.first()["id"]!!.jsonPrimitive.content

    // Search
    val found = api.call(
        "search3", "query" to "beatles",
        "artistCount" to "5", "albumCount" to "5", "songCount" to "20",
    )["searchResult3"]!!.jsonObject
    println(found["song"].items().map { it["title"]?.jsonPrimitive?.content })

    // Newest albums, paged
    val newest = api.call("getAlbumList2", "type" to "newest", "size" to "50", "offset" to "0")
    println(newest["albumList2"]!!.jsonObject["album"].items().size)

    // Playlist: create with songs, then append one
    val pl = api.call("createPlaylist", "name" to "Mix", "songId" to songId, "songId" to songId)
    val playlistId = pl["playlist"]!!.jsonObject["id"]!!.jsonPrimitive.content   // 1.14.0+ servers
    api.call("updatePlaylist", "playlistId" to playlistId, "songIdToAdd" to songId)

    // Star / rate / scrobble
    api.call("star", "id" to songId)
    api.call("setRating", "id" to songId, "rating" to "5")
    api.call("scrobble", "id" to songId, "submission" to "true")

    // Download audio with a bitrate cap, and cover art
    File("song.mp3").writeBytes(api.bytes("stream", "id" to songId, "maxBitRate" to "128", "format" to "mp3"))
    File("cover.jpg").writeBytes(api.bytes("getCoverArt", "id" to albumId, "size" to "600"))

    // URL for a player (auth included, no f=json)
    println(api.url("stream", listOf("id" to songId), json = false))

    // Error handling
    try {
        api.call("getAlbum", "id" to "does-not-exist")
    } catch (e: SubsonicException) {
        println("code=${e.code}")                      // e.g. 70 = not found
    }
}
```

Notes: use `coverArt` attribute of an item (not `id`) for `getCoverArt` when present; ID3 and folder-based IDs are not interchangeable.

## 19. Response data model (reconstructed from the 1.16.x schema)

> **Provenance warning.** The official `subsonic-rest-api-1.16.1.xsd` and the `examples/*.xml` files could not be downloaded when this file was built. This section and section 20 are **reconstructed from knowledge of the schema, not copied verbatim**. Field names and nesting are reliable for normal use; if a server returns something different, trust the server. Types: `string`, `int`, `long`, `float`, `double`, `bool`, `dateTime` (ISO 8601, e.g. `2024-01-31T12:00:00.000Z`). "req" = required attribute; everything else is optional.

### JSON vs XML

- XML attributes and child elements both become keys of one JSON object.
- Repeated child elements become arrays (`"album": [...]`), even with a single item on most servers (some servers return a single object, so handle both).
- Mixed-content elements (`genre`, `lyrics`) put their text in `"value"`.
- Booleans and numbers are typed in JSON.
- Envelope: `{"subsonic-response": {"status": "ok", "version": "1.16.1", ...payload...}}`.

### Root: `subsonic-response`

Attributes: `status` (req: `ok` | `failed`), `version` (req). Contains at most one payload element (or `error` when failed). Possible payloads: `musicFolders`, `indexes`, `directory`, `genres`, `artists`, `artist`, `album`, `song`, `videos`, `videoInfo`, `nowPlaying`, `searchResult`, `searchResult2`, `searchResult3`, `playlists`, `playlist`, `jukeboxStatus`, `jukeboxPlaylist`, `license`, `users`, `user`, `chatMessages`, `albumList`, `albumList2`, `randomSongs`, `songsByGenre`, `lyrics`, `podcasts`, `newestPodcasts`, `internetRadioStations`, `bookmarks`, `playQueue`, `shares`, `starred`, `starred2`, `albumInfo`, `artistInfo`, `artistInfo2`, `similarSongs`, `similarSongs2`, `topSongs`, `scanStatus`, `error`.

### Types

| Element (type) | Attributes | Children |
|---|---|---|
| `error` | `code` int req, `message` string | |
| `license` | `valid` bool req, `email`, `licenseExpires` dateTime, `trialExpires` dateTime | |
| `musicFolders` | | `musicFolder`* (`id` int req, `name`) |
| `indexes` | `lastModified` long req, `ignoredArticles` string req | `shortcut`* (Artist), `index`* (`name` req; contains `artist`* Artist), `child`* (Child) |
| Artist (folder-based) | `id` req, `name` req, `artistImageUrl`, `starred` dateTime, `userRating` int 1-5, `averageRating` double | |
| `genres` | | `genre`* (text value = name; `songCount` int req, `albumCount` int req) |
| `artists` | `ignoredArticles` req | `index`* (`name` req; contains `artist`* ArtistID3) |
| ArtistID3 | `id` req, `name` req, `coverArt`, `artistImageUrl`, `albumCount` int req, `starred` | |
| `artist` (ArtistWithAlbumsID3) | ArtistID3 attrs | `album`* (AlbumID3) |
| AlbumID3 | `id` req, `name` req, `artist`, `artistId`, `coverArt`, `songCount` int req, `duration` int req (sec), `playCount` long, `created` dateTime req, `starred`, `year` int, `genre` | |
| `album` (AlbumWithSongsID3) | AlbumID3 attrs | `song`* (Child) |
| `directory` | `id` req, `parent`, `name` req, `starred`, `userRating`, `averageRating`, `playCount` long | `child`* (Child) |
| Child (song/album-dir/video) | `id` req, `parent`, `isDir` bool req, `title` req, `album`, `artist`, `track` int, `year` int, `genre`, `coverArt`, `size` long, `contentType`, `suffix`, `transcodedContentType`, `transcodedSuffix`, `duration` int (sec), `bitRate` int (kbps), `path`, `isVideo` bool, `userRating` int, `averageRating` double, `playCount` long, `discNumber` int, `created` dateTime, `starred` dateTime, `albumId`, `artistId`, `type` (`music`/`podcast`/`audiobook`/`video`), `bookmarkPosition` long, `originalWidth` int, `originalHeight` int | |
| `song` | Child | |
| `videos` | | `video`* (Child) |
| `videoInfo` | `id` req | `captions`* (`id` req, `name`), `audioTrack`* (`id` req, `name`, `languageCode`), `conversion`* (`id` req, `bitRate` int) |
| `nowPlaying` | | `entry`* (Child + `username` req, `minutesAgo` int req, `playerId` int req, `playerName`) |
| `searchResult` | `offset` int req, `totalHits` int req | `match`* (Child) |
| `searchResult2` | | `artist`* (Artist), `album`* (Child), `song`* (Child) |
| `searchResult3` | | `artist`* (ArtistID3), `album`* (AlbumID3), `song`* (Child) |
| `albumList` | | `album`* (Child) |
| `albumList2` | | `album`* (AlbumID3) |
| `randomSongs`, `songsByGenre`, `similarSongs`, `similarSongs2`, `topSongs` | | `song`* (Child) |
| `starred` | | `artist`* (Artist), `album`* (Child), `song`* (Child) |
| `starred2` | | `artist`* (ArtistID3), `album`* (AlbumID3), `song`* (Child) |
| `playlists` | | `playlist`* |
| Playlist | `id` req, `name` req, `comment`, `owner`, `public` bool, `songCount` int req, `duration` int req, `created` dateTime req, `changed` dateTime req, `coverArt` | `allowedUser`* (string) |
| `playlist` (PlaylistWithSongs) | Playlist attrs | `allowedUser`*, `entry`* (Child) |
| `jukeboxStatus` | `currentIndex` int req, `playing` bool req, `gain` float req, `position` int | |
| `jukeboxPlaylist` | jukeboxStatus attrs | `entry`* (Child) |
| `chatMessages` | | `chatMessage`* (`username` req, `time` long req, `message` req) |
| `lyrics` | `artist`, `title`; text value = lyrics (empty if none) | |
| `podcasts` | | `channel`* (PodcastChannel) |
| PodcastChannel | `id` req, `url` req, `title`, `description`, `coverArt`, `originalImageUrl`, `status` req, `errorMessage` | `episode`* (PodcastEpisode) |
| PodcastEpisode | Child attrs + `streamId`, `channelId` req, `description`, `status` req, `publishDate` dateTime | |
| `newestPodcasts` | | `episode`* (PodcastEpisode) |
| Podcast `status` values | `new`, `downloading`, `completed`, `error`, `deleted`, `skipped` | |
| `internetRadioStations` | | `internetRadioStation`* (`id` req, `name` req, `streamUrl` req, `homePageUrl`) |
| `bookmarks` | | `bookmark`* (`position` long req, `username` req, `comment`, `created` dateTime req, `changed` dateTime req; child `entry` Child req) |
| `playQueue` | `current` int, `position` long, `username` req, `changed` dateTime req, `changedBy` req | `entry`* (Child) |
| `shares` | | `share`* (`id` req, `url` req, `description`, `username` req, `created` dateTime req, `expires` dateTime, `lastVisited` dateTime, `visitCount` int req; children `entry`* Child) |
| `albumInfo` | | text elements: `notes`, `musicBrainzId`, `lastFmUrl`, `smallImageUrl`, `mediumImageUrl`, `largeImageUrl` |
| `artistInfo` | | same text elements as albumInfo but `biography` instead of `notes`; plus `similarArtist`* (Artist) |
| `artistInfo2` | | as artistInfo, `similarArtist`* are ArtistID3 |
| `user` | `username` req, `email`, `scrobblingEnabled` bool req, `maxBitRate` int, `adminRole`, `settingsRole`, `downloadRole`, `uploadRole`, `playlistRole`, `coverArtRole`, `commentRole`, `podcastRole`, `streamRole`, `jukeboxRole`, `shareRole`, `videoConversionRole` (all bool req), `avatarLastChanged` dateTime | `folder`* (int, music folder ID) |
| `users` | | `user`* |
| `scanStatus` | `scanning` bool req, `count` long | |

Notes:
- `cover art`: pass `coverArt` value (not `id`) to `getCoverArt` when present.
- `getIndexes`/`getMusicDirectory` IDs and ID3 IDs (`getArtists`, `getArtist`, `getAlbum`) are different families; do not mix them.
- Server-specific forks (Navidrome, Airsonic, Gonic, etc.) may add extra fields (e.g. OpenSubsonic extensions); ignore unknown fields.

## 20. Example responses (illustrative, not verbatim from subsonic.org)

XML namespace on every root: `xmlns="http://subsonic.org/restapi"` (omitted below for brevity). JSON shown in the same shape the server returns with `f=json`.

### ping / error

```xml
<subsonic-response status="ok" version="1.16.1"/>
```
```xml
<subsonic-response status="failed" version="1.16.1">
  <error code="40" message="Wrong username or password"/>
</subsonic-response>
```
```json
{"subsonic-response":{"status":"failed","version":"1.16.1","error":{"code":40,"message":"Wrong username or password"}}}
```

### getLicense
```xml
<subsonic-response status="ok" version="1.16.1">
  <license valid="true" email="foo@bar.com" licenseExpires="2019-09-03T14:46:43"/>
</subsonic-response>
```

### getMusicFolders
```xml
<musicFolders>
  <musicFolder id="1" name="Music"/>
  <musicFolder id="2" name="Movies"/>
</musicFolders>
```

### getIndexes
```xml
<indexes lastModified="237462836472342" ignoredArticles="The El La Los Las Le Les">
  <shortcut id="11" name="Audio books"/>
  <index name="A">
    <artist id="1" name="ABBA"/>
    <artist id="2" name="Alanis Morisette"/>
  </index>
  <index name="B">
    <artist id="3" name="Bob Dylan" starred="2013-10-02T07:29:44"/>
  </index>
  <child id="111" parent="11" title="Dancing Queen" isDir="false" album="Arrival" artist="ABBA"
         track="7" year="1978" genre="Pop" coverArt="24" size="8421341" contentType="audio/mpeg"
         suffix="mp3" duration="146" bitRate="128" path="ABBA/Arrival/Dancing Queen.mp3"/>
</indexes>
```

### getMusicDirectory
```xml
<directory id="11" parent="10" name="Arrival" starred="2013-10-02T07:29:44" playCount="30">
  <child id="111" parent="11" title="Dancing Queen" isDir="false" album="Arrival" artist="ABBA"
         track="7" year="1978" genre="Pop" coverArt="24" size="8421341" contentType="audio/mpeg"
         suffix="mp3" duration="146" bitRate="128" path="ABBA/Arrival/Dancing Queen.mp3"
         userRating="5" averageRating="4.5" playCount="12" discNumber="1"
         created="2004-11-08T23:36:11" albumId="1" artistId="1" type="music"/>
</directory>
```

### getGenres
```xml
<genres>
  <genre songCount="28" albumCount="6">Electronic</genre>
  <genre songCount="6" albumCount="2">Hard Rock</genre>
</genres>
```

### getArtists
```xml
<artists ignoredArticles="The El La Los Las Le Les">
  <index name="A">
    <artist id="5432" name="AC/DC" coverArt="ar-5432" albumCount="15"/>
    <artist id="5433" name="Abba" coverArt="ar-5433" albumCount="6" starred="2013-10-02T07:29:44"/>
  </index>
</artists>
```

### getArtist
```xml
<artist id="5432" name="AC/DC" coverArt="ar-5432" albumCount="2">
  <album id="11053" name="Back In Black" coverArt="al-11053" songCount="10" created="2004-11-08T23:33:11"
         duration="2534" playCount="5" artistId="5432" artist="AC/DC" year="1980" genre="Hard Rock"/>
</artist>
```

### getAlbum
```xml
<album id="11053" name="Back In Black" coverArt="al-11053" songCount="2" created="2004-11-08T23:33:11"
       duration="522" artist="AC/DC" artistId="5432" year="1980" genre="Hard Rock">
  <song id="71463" parent="71381" title="Hells Bells" isDir="false" album="Back In Black" artist="AC/DC"
        track="1" year="1980" genre="Hard Rock" coverArt="al-11053" size="10206688" contentType="audio/mpeg"
        suffix="mp3" duration="312" bitRate="256" path="AC_DC/Back in Black/01 Hells Bells.mp3"
        albumId="11053" artistId="5432" type="music"/>
</album>
```

### getSong
```xml
<song id="71463" parent="71381" title="Hells Bells" isDir="false" album="Back In Black" artist="AC/DC"
      track="1" year="1980" genre="Hard Rock" size="10206688" contentType="audio/mpeg" suffix="mp3"
      duration="312" bitRate="256" path="AC_DC/Back in Black/01 Hells Bells.mp3" albumId="11053" artistId="5432" type="music"/>
```

### getAlbumList2 / getRandomSongs / getSongsByGenre
```xml
<albumList2>
  <album id="11053" name="Back In Black" coverArt="al-11053" songCount="10" created="2004-11-08T23:33:11"
         duration="2534" artist="AC/DC" artistId="5432"/>
</albumList2>
```
```xml
<randomSongs>
  <song id="71463" title="Hells Bells" album="Back In Black" artist="AC/DC" duration="312" suffix="mp3" isDir="false"/>
</randomSongs>
```

### search3
```xml
<searchResult3>
  <artist id="5432" name="AC/DC" albumCount="15"/>
  <album id="11053" name="Back In Black" songCount="10" created="2004-11-08T23:33:11" duration="2534" artist="AC/DC" artistId="5432"/>
  <song id="71463" title="Hells Bells" album="Back In Black" artist="AC/DC" isDir="false" duration="312" suffix="mp3"/>
</searchResult3>
```

### getStarred2
```xml
<starred2>
  <artist id="5432" name="AC/DC" albumCount="15" starred="2013-10-02T07:29:44"/>
  <album id="11053" name="Back In Black" songCount="10" created="2004-11-08T23:33:11" duration="2534" starred="2013-10-02T07:29:44"/>
  <song id="71463" title="Hells Bells" isDir="false" starred="2013-10-02T07:29:44"/>
</starred2>
```

### getNowPlaying
```xml
<nowPlaying>
  <entry id="111" title="Dancing Queen" isDir="false" artist="ABBA" username="sindre" minutesAgo="1" playerId="2" playerName="Sindre's phone"/>
</nowPlaying>
```

### getPlaylists / getPlaylist
```xml
<playlists>
  <playlist id="15" name="Some random songs" comment="Just something I tossed together" owner="admin"
            public="false" songCount="6" duration="1391" created="2012-04-17T19:53:44" changed="2012-04-17T19:55:49" coverArt="pl-15">
    <allowedUser>sindre</allowedUser>
  </playlist>
</playlists>
```
```xml
<playlist id="15" name="Some random songs" owner="admin" public="false" songCount="2" duration="520"
          created="2012-04-17T19:53:44" changed="2012-04-17T19:55:49">
  <entry id="111" title="Dancing Queen" isDir="false" artist="ABBA" duration="146" suffix="mp3"/>
  <entry id="112" title="Money, Money, Money" isDir="false" artist="ABBA" duration="204" suffix="mp3"/>
</playlist>
```

### getLyrics
```xml
<lyrics artist="Bob Dylan" title="Blowin' in the Wind">How many roads must a man walk down...</lyrics>
```
(Empty `<lyrics/>` if nothing found. The text above is placeholder, not real lyrics.)

### getArtistInfo2 / getAlbumInfo
```xml
<artistInfo2>
  <biography>Artist biography text...</biography>
  <musicBrainzId>5b11f4ce-a62d-471e-81fc-a69a8278c7da</musicBrainzId>
  <lastFmUrl>https://www.last.fm/music/Artist</lastFmUrl>
  <smallImageUrl>https://.../small.jpg</smallImageUrl>
  <mediumImageUrl>https://.../medium.jpg</mediumImageUrl>
  <largeImageUrl>https://.../large.jpg</largeImageUrl>
  <similarArtist id="5433" name="Abba" albumCount="6"/>
</artistInfo2>
```
```xml
<albumInfo>
  <notes>Album notes...</notes>
  <musicBrainzId>...</musicBrainzId>
  <lastFmUrl>https://www.last.fm/music/Artist/Album</lastFmUrl>
  <smallImageUrl>...</smallImageUrl>
  <mediumImageUrl>...</mediumImageUrl>
  <largeImageUrl>...</largeImageUrl>
</albumInfo>
```

### getVideoInfo
```xml
<videoInfo id="7364">
  <captions id="0" name="English"/>
  <audioTrack id="1" name="English stereo" languageCode="eng"/>
  <conversion id="55" bitRate="1000"/>
</videoInfo>
```

### getShares / createShare
```xml
<shares>
  <share id="0" url="http://your-server/share/AbCdEfGh" description="Check this out!" username="admin"
         created="2011-08-17T19:27:13.000Z" expires="2012-08-17T19:27:13.000Z" visitCount="0">
    <entry id="1" title="Some song" isDir="false" artist="Some artist" suffix="mp3"/>
  </share>
</shares>
```

### getPodcasts / getNewestPodcasts
```xml
<podcasts>
  <channel id="1" url="http://example.com/feed.xml" title="Show" description="..." status="completed">
    <episode id="34" streamId="523" channelId="1" title="Episode 1" description="..." publishDate="2011-02-03T14:46:43"
             status="completed" parent="11" isDir="false" year="2011" genre="Podcast" coverArt="24"
             size="78421341" contentType="audio/mpeg" suffix="mp3" duration="3146" bitRate="128" path="Podcasts/Show/ep1.mp3"/>
  </channel>
</podcasts>
```

### jukeboxControl
```xml
<jukeboxStatus currentIndex="0" playing="true" gain="0.75" position="0"/>
```
```xml
<jukeboxPlaylist currentIndex="0" playing="true" gain="0.75" position="0">
  <entry id="111" title="Dancing Queen" isDir="false" artist="ABBA" duration="146"/>
</jukeboxPlaylist>
```

### getInternetRadioStations
```xml
<internetRadioStations>
  <internetRadioStation id="0" name="Station name" streamUrl="http://stream.example.com/live" homePageUrl="http://example.com"/>
</internetRadioStations>
```

### getChatMessages
```xml
<chatMessages>
  <chatMessage username="sindre" time="1269771845310" message="Sup?"/>
</chatMessages>
```

### getUser / getUsers
```xml
<user username="admin" email="foo@bar.com" scrobblingEnabled="true" adminRole="true" settingsRole="true"
      downloadRole="true" uploadRole="true" playlistRole="true" coverArtRole="true" commentRole="true"
      podcastRole="true" streamRole="true" jukeboxRole="true" shareRole="true" videoConversionRole="false">
  <folder>1</folder>
  <folder>2</folder>
</user>
```

### getBookmarks
```xml
<bookmarks>
  <bookmark position="23423" username="admin" comment="Look at this" created="2013-11-04T21:34:57.000Z" changed="2013-11-04T21:34:57.000Z">
    <entry id="72" title="Some book" isDir="false" duration="36000" suffix="mp3" type="audiobook"/>
  </bookmark>
</bookmarks>
```

### getPlayQueue
```xml
<playQueue current="71463" position="4500" username="admin" changed="2013-11-04T21:34:57.000Z" changedBy="DSub">
  <entry id="71463" title="Hells Bells" isDir="false" duration="312"/>
</playQueue>
```

### getScanStatus / startScan
```xml
<scanStatus scanning="true" count="42"/>
```

## 21. Original links (not fetched, for reference)

- Schema 1.16.1: `https://www.subsonic.org/pages/inc/api/schema/subsonic-rest-api-1.16.1.xsd`
- Examples: `https://www.subsonic.org/pages/inc/api/examples/<element>_example_1.xml` (e.g. `ping_example_1.xml`, `directory_example_2.xml`)
- OpenSubsonic (JSON-first superset of this API, with a machine-readable OpenAPI spec): `https://opensubsonic.netlify.app/docs/`
