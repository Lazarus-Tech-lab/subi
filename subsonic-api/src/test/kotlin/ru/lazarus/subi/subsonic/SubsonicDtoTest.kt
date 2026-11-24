package ru.lazarus.subi.subsonic

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты DTO: парсинг JSON-ответов сервера в data classes.
 * Векторы — docs/subsonic-api.md §20 (примеры ответов).
 */
class SubsonicDtoTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    /** Объект `subsonic-response` из тела ответа. */
    private fun response(body: String): JsonObject = (json.parseToJsonElement(body) as JsonObject)["subsonic-response"] as JsonObject

    /** Вложенный payload-объект (`randomSongs`, `playlists` и т.д.) из `subsonic-response`. */
    private fun inner(body: String, key: String): JsonObject = response(body)[key] as JsonObject

    private inline fun <reified T> decode(obj: JsonObject): T = json.decodeFromJsonElement<T>(obj)

    // ─── PingPayload ─────────────────────────────────────────────────────

    @Test
    fun `PingPayload parses ok response`() {
        val body = """{"subsonic-response":{"status":"ok","version":"1.16.1","serverVersion":"0.53.3","openSubsonic":true}}"""
        val payload = decode<PingPayload>(response(body))
        assertEquals("0.53.3", payload.serverVersion)
        assertEquals(true, payload.openSubsonic)
        assertEquals("1.16.1", payload.apiVersion)
    }

    @Test
    fun `PingPayload handles missing optional fields`() {
        val body = """{"subsonic-response":{"status":"ok"}}"""
        val payload = decode<PingPayload>(response(body))
        assertNull(payload.serverVersion)
        assertNull(payload.openSubsonic)
        assertNull(payload.apiVersion)
    }

    // ─── MusicFoldersPayload ─────────────────────────────────────────────

    @Test
    fun `MusicFoldersPayload parses list`() {
        val body = """{"subsonic-response":{"status":"ok","musicFolders":[{"id":"1","name":"Music"},{"id":"2","name":"Podcasts"},{"id":"3"}]}}"""
        val payload = decode<MusicFoldersPayload>(response(body))
        assertEquals(3, payload.musicFolders.size)
        assertEquals("1", payload.musicFolders[0].id)
        assertEquals("Music", payload.musicFolders[0].name)
        assertEquals("3", payload.musicFolders[2].id)
        assertNull(payload.musicFolders[2].name)
    }

    @Test
    fun `MusicFoldersPayload handles empty list`() {
        val body = """{"subsonic-response":{"status":"ok","musicFolders":[]}}"""
        val payload = decode<MusicFoldersPayload>(response(body))
        assertTrue(payload.musicFolders.isEmpty())
    }

    // ─── Artist (ID3) ────────────────────────────────────────────────────

    @Test
    fun `Artist parses from JSON`() {
        val jsonStr = """{"id":"5432","name":"AC/DC","coverArt":"ar-5432","albumCount":15,"starred":"2013-10-02T07:29:44","userRating":5,"averageRating":4.5}"""
        val artist = decode<Artist>(json.parseToJsonElement(jsonStr) as JsonObject)
        assertEquals("5432", artist.id)
        assertEquals("AC/DC", artist.name)
        assertEquals("ar-5432", artist.coverArt)
        assertEquals(15, artist.albumCount)
        assertEquals(5, artist.userRating)
        assertEquals(4.5, artist.averageRating!!, 0.001)
    }

    @Test
    fun `Artist handles minimal JSON`() {
        val jsonStr = """{"id":"1","name":"Test"}"""
        val artist = decode<Artist>(json.parseToJsonElement(jsonStr) as JsonObject)
        assertEquals("1", artist.id)
        assertEquals("Test", artist.name)
        assertEquals(0, artist.albumCount)
        assertNull(artist.coverArt)
        assertNull(artist.starred)
    }

    // ─── ArtistWithAlbums ─────────────────────────────────────────────────

    @Test
    fun `ArtistWithAlbums parses with nested albums`() {
        val body = """{"id":"5432","name":"AC/DC","coverArt":"ar-5432","albumCount":2,"album":[{"id":"11053","name":"Back In Black","coverArt":"al-11053","songCount":10,"created":"2004-11-08T23:33:11","duration":2534,"artist":"AC/DC","artistId":"5432","year":1980,"genre":"Hard Rock"},{"id":"11054","name":"Highway to Hell","coverArt":"al-11054","songCount":11,"created":"2004-11-08T23:34:00","duration":2700,"artist":"AC/DC","artistId":"5432","year":1979,"genre":"Hard Rock"}]}"""
        val artist = decode<ArtistWithAlbums>(json.parseToJsonElement(body) as JsonObject)
        assertEquals("5432", artist.id)
        assertEquals("AC/DC", artist.name)
        assertEquals(2, artist.album.size)
        assertEquals("11053", artist.album[0].id)
        assertEquals("Back In Black", artist.album[0].name)
        assertEquals(1980, artist.album[0].year)
    }

    // ─── Album ───────────────────────────────────────────────────────────

    @Test
    fun `Album parses from JSON`() {
        val jsonStr = """{"id":"11053","name":"Back In Black","coverArt":"al-11053","songCount":10,"duration":2534,"playCount":5,"created":"2004-11-08T23:33:11","artist":"AC/DC","artistId":"5432","year":1980,"genre":"Hard Rock"}"""
        val album = decode<Album>(json.parseToJsonElement(jsonStr) as JsonObject)
        assertEquals("11053", album.id)
        assertEquals("Back In Black", album.name)
        assertEquals("al-11053", album.coverArt)
        assertEquals(10, album.songCount)
        assertEquals(2534, album.duration)
        assertEquals(5L, album.playCount)
        assertEquals(1980, album.year)
        assertEquals("Hard Rock", album.genre)
    }

    // ─── AlbumWithSongs ──────────────────────────────────────────────────

    @Test
    fun `AlbumWithSongs parses with songs`() {
        val body = """{"id":"11053","name":"Back In Black","coverArt":"al-11053","songCount":2,"created":"2004-11-08T23:33:11","duration":522,"artist":"AC/DC","artistId":"5432","year":1980,"genre":"Hard Rock","song":[{"id":"71463","parent":"71381","title":"Hells Bells","isDir":false,"album":"Back In Black","artist":"AC/DC","track":1,"year":1980,"genre":"Hard Rock","coverArt":"al-11053","size":10206688,"contentType":"audio/mpeg","suffix":"mp3","duration":312,"bitRate":256,"path":"AC_DC/Back in Black/01 Hells Bells.mp3","albumId":"11053","artistId":"5432","type":"music"}]}"""
        val album = decode<AlbumWithSongs>(json.parseToJsonElement(body) as JsonObject)
        assertEquals("11053", album.id)
        assertEquals(1, album.song.size)
        assertEquals("71463", album.song[0].id)
        assertEquals("Hells Bells", album.song[0].title)
        assertEquals("AC/DC", album.song[0].artist)
        assertEquals(256, album.song[0].bitRate)
    }

    // ─── Song ────────────────────────────────────────────────────────────

    @Test
    fun `Song parses minimal fields`() {
        val jsonStr = """{"id":"71463","title":"Hells Bells","isDir":false}"""
        val song = decode<Song>(json.parseToJsonElement(jsonStr) as JsonObject)
        assertEquals("71463", song.id)
        assertEquals("Hells Bells", song.title)
        assertFalse(song.isDir)
    }

    // ─── Directory ───────────────────────────────────────────────────────

    @Test
    fun `Directory parses with children`() {
        val body = """{"id":"11","parent":"10","name":"Arrival","starred":"2013-10-02T07:29:44","playCount":30,"child":[{"id":"111","parent":"11","title":"Dancing Queen","isDir":false,"album":"Arrival","artist":"ABBA","track":7,"year":1978,"genre":"Pop","coverArt":"24","size":8421341,"contentType":"audio/mpeg","suffix":"mp3","duration":146,"bitRate":128,"path":"ABBA/Arrival/Dancing Queen.mp3","userRating":5,"averageRating":4.5,"playCount":12,"discNumber":1,"created":"2004-11-08T23:36:11","albumId":"1","artistId":"1","type":"music"}]}"""
        val dir = decode<Directory>(json.parseToJsonElement(body) as JsonObject)
        assertEquals("11", dir.id)
        assertEquals("Arrival", dir.name)
        assertEquals(30L, dir.playCount)
        assertEquals(1, dir.child.size)
        assertEquals("111", dir.child[0].id)
        assertEquals("Dancing Queen", dir.child[0].title)
        assertEquals(5, dir.child[0].userRating)
        assertEquals(4.5, dir.child[0].averageRating!!, 0.001)
    }

    // ─── Genres ───────────────────────────────────────────────────────────

    @Test
    fun `GenresPayload parses genre values`() {
        val body = """{"subsonic-response":{"status":"ok","genre":[{"songCount":28,"albumCount":6,"value":"Electronic"},{"songCount":6,"albumCount":2,"value":"Hard Rock"}]}}"""
        val payload = decode<GenresPayload>(response(body))
        assertEquals(2, payload.genre.size)
        assertEquals("Electronic", payload.genre[0].value)
        assertEquals(28, payload.genre[0].songCount)
        assertEquals("Hard Rock", payload.genre[1].value)
    }

    // ─── AlbumList2Payload ───────────────────────────────────────────────

    @Test
    fun `AlbumList2Payload parses album list`() {
        val body = """{"subsonic-response":{"status":"ok","albumList2":{"album":[{"id":"11053","name":"Back In Black","coverArt":"al-11053","songCount":10,"created":"2004-11-08T23:33:11","duration":2534,"artist":"AC/DC","artistId":"5432"}]}}}"""
        val payload = decode<AlbumList2Payload>(inner(body, "albumList2"))
        assertEquals(1, payload.album.size)
        assertEquals("11053", payload.album[0].id)
    }

    // ─── RandomSongsPayload ──────────────────────────────────────────────

    @Test
    fun `RandomSongsPayload parses songs`() {
        val body = """{"subsonic-response":{"status":"ok","randomSongs":{"song":[{"id":"71463","title":"Hells Bells","album":"Back In Black","artist":"AC/DC","duration":312,"suffix":"mp3","isDir":false}]}}}"""
        val payload = decode<RandomSongsPayload>(inner(body, "randomSongs"))
        assertEquals(1, payload.song.size)
        assertEquals("71463", payload.song[0].id)
    }

    // ─── NowPlayingPayload ───────────────────────────────────────────────

    @Test
    fun `NowPlayingPayload parses entries`() {
        val body = """{"subsonic-response":{"status":"ok","nowPlaying":{"entry":[{"id":"111","title":"Dancing Queen","isDir":false,"artist":"ABBA","username":"sindre","minutesAgo":1,"playerId":2,"playerName":"Sindre's phone","duration":146}]}}}"""
        val payload = decode<NowPlayingPayload>(inner(body, "nowPlaying"))
        assertEquals(1, payload.entry.size)
        assertEquals("111", payload.entry[0].id)
        assertEquals("sindre", payload.entry[0].username)
        assertEquals(1, payload.entry[0].minutesAgo)
    }

    // ─── PlaylistsPayload ───────────────────────────────────────────────

    @Test
    fun `PlaylistsPayload parses playlists`() {
        val body = """{"subsonic-response":{"status":"ok","playlists":{"playlist":[{"id":"15","name":"Some random songs","comment":"Just something","owner":"admin","public":false,"songCount":6,"duration":1391,"created":"2012-04-17T19:53:44","changed":"2012-04-17T19:55:49","coverArt":"pl-15","allowedUser":["sindre"]}]}}}"""
        val payload = decode<PlaylistsPayload>(inner(body, "playlists"))
        assertEquals(1, payload.playlist.size)
        assertEquals("15", payload.playlist[0].id)
        assertEquals("Some random songs", payload.playlist[0].name)
        assertEquals("admin", payload.playlist[0].owner)
        assertEquals(false, payload.playlist[0].`public`)
        assertEquals(6, payload.playlist[0].songCount)
        assertEquals(1, payload.playlist[0].allowedUser.size)
        assertEquals("sindre", payload.playlist[0].allowedUser[0])
    }

    // ─── PlaylistWithSongs ───────────────────────────────────────────────

    @Test
    fun `PlaylistWithSongs parses with entries`() {
        val body = """{"id":"15","name":"Some random songs","owner":"admin","public":false,"songCount":2,"duration":520,"created":"2012-04-17T19:53:44","changed":"2012-04-17T19:55:49","entry":[{"id":"111","title":"Dancing Queen","isDir":false,"artist":"ABBA","duration":146,"suffix":"mp3"},{"id":"112","title":"Money Money Money","isDir":false,"artist":"ABBA","duration":204,"suffix":"mp3"}]}"""
        val playlist = decode<PlaylistWithSongs>(json.parseToJsonElement(body) as JsonObject)
        assertEquals("15", playlist.id)
        assertEquals(2, playlist.entry.size)
        assertEquals("Dancing Queen", playlist.entry[0].title)
        assertEquals("Money Money Money", playlist.entry[1].title)
    }

    // ─── SearchResult3Payload ────────────────────────────────────────────

    @Test
    fun `SearchResult3Payload parses all result types`() {
        val body = """{"subsonic-response":{"status":"ok","searchResult3":{"artist":[{"id":"5432","name":"AC/DC","albumCount":15}],"album":[{"id":"11053","name":"Back In Black","songCount":10,"created":"2004-11-08T23:33:11","duration":2534,"artist":"AC/DC","artistId":"5432"}],"song":[{"id":"71463","title":"Hells Bells","album":"Back In Black","artist":"AC/DC","isDir":false,"duration":312,"suffix":"mp3"}]}}}"""
        val payload = decode<SearchResult3Payload>(inner(body, "searchResult3"))
        assertEquals(1, payload.artist.size)
        assertEquals(1, payload.album.size)
        assertEquals(1, payload.song.size)
        assertEquals("AC/DC", payload.artist[0].name)
        assertEquals("Back In Black", payload.album[0].name)
        assertEquals("Hells Bells", payload.song[0].title)
    }

    // ─── Starred2Payload ─────────────────────────────────────────────────

    @Test
    fun `Starred2Payload parses starred items`() {
        val body = """{"subsonic-response":{"status":"ok","starred2":{"artist":[{"id":"5432","name":"AC/DC","albumCount":15,"starred":"2013-10-02T07:29:44"}],"album":[{"id":"11053","name":"Back In Black","songCount":10,"created":"2004-11-08T23:33:11","duration":2534,"starred":"2013-10-02T07:29:44"}],"song":[{"id":"71463","title":"Hells Bells","isDir":false,"starred":"2013-10-02T07:29:44"}]}}}"""
        val payload = decode<Starred2Payload>(inner(body, "starred2"))
        assertEquals(1, payload.artist.size)
        assertEquals(1, payload.album.size)
        assertEquals(1, payload.song.size)
        assertEquals("AC/DC", payload.artist[0].name)
    }

    // ─── LyricsPayload ───────────────────────────────────────────────────

    @Test
    fun `LyricsPayload parses with value`() {
        val body = """{"subsonic-response":{"status":"ok","lyrics":{"artist":"Bob Dylan","title":"Blowin' in the Wind","value":"placeholder text"}}}"""
        val payload = decode<LyricsPayload>(inner(body, "lyrics"))
        assertEquals("Bob Dylan", payload.artist)
        assertEquals("Blowin' in the Wind", payload.title)
        assertEquals("placeholder text", payload.value)
    }

    @Test
    fun `LyricsPayload handles empty lyrics`() {
        val body = """{"subsonic-response":{"status":"ok","lyrics":{}}}"""
        val payload = decode<LyricsPayload>(inner(body, "lyrics"))
        assertNull(payload.artist)
        assertNull(payload.title)
        assertNull(payload.value)
    }

    // ─── VideoInfoPayload ────────────────────────────────────────────────

    @Test
    fun `VideoInfoPayload parses captions and audio tracks`() {
        val body = """{"subsonic-response":{"status":"ok","videoInfo":{"id":"7364","captions":[{"id":"0","name":"English"}],"audioTrack":[{"id":"1","name":"English stereo","languageCode":"eng"}],"conversion":[{"id":"55","bitRate":1000}]}}}"""
        val payload = decode<VideoInfoPayload>(inner(body, "videoInfo"))
        assertEquals("7364", payload.id)
        assertEquals(1, payload.captions.size)
        assertEquals(1, payload.audioTrack.size)
        assertEquals(1, payload.conversion.size)
        assertEquals("English", payload.captions[0].name)
        assertEquals("eng", payload.audioTrack[0].languageCode)
        assertEquals(1000, payload.conversion[0].bitRate)
    }

    // ─── ArtistInfo2Payload ──────────────────────────────────────────────

    @Test
    fun `ArtistInfo2Payload parses biography and similar artists`() {
        val body = """{"subsonic-response":{"status":"ok","artistInfo2":{"biography":"Artist biography text...","musicBrainzId":"5b11f4ce-a62d-471e-81fc-a69a8278c7da","lastFmUrl":"https://www.last.fm/music/Artist","smallImageUrl":"https://example.com/small.jpg","mediumImageUrl":"https://example.com/medium.jpg","largeImageUrl":"https://example.com/large.jpg","similarArtist":[{"id":"5433","name":"Abba","albumCount":6}]}}}"""
        val payload = decode<ArtistInfo2Payload>(inner(body, "artistInfo2"))
        assertEquals("Artist biography text...", payload.biography)
        assertEquals("5b11f4ce-a62d-471e-81fc-a69a8278c7da", payload.musicBrainzId)
        assertEquals(1, payload.similarArtist.size)
        assertEquals("Abba", payload.similarArtist[0].name)
    }

    // ─── AlbumInfoPayload ────────────────────────────────────────────────

    @Test
    fun `AlbumInfoPayload parses notes and URLs`() {
        val body = """{"subsonic-response":{"status":"ok","albumInfo":{"notes":"Album notes...","musicBrainzId":"mb-id-123","lastFmUrl":"https://www.last.fm/music/Artist/Album","smallImageUrl":"https://example.com/small.jpg","mediumImageUrl":"https://example.com/medium.jpg","largeImageUrl":"https://example.com/large.jpg"}}}"""
        val payload = decode<AlbumInfoPayload>(inner(body, "albumInfo"))
        assertEquals("Album notes...", payload.notes)
        assertEquals("mb-id-123", payload.musicBrainzId)
    }

    // ─── SimilarSongsPayload ─────────────────────────────────────────────

    @Test
    fun `SimilarSongsPayload parses songs`() {
        val body = """{"subsonic-response":{"status":"ok","similarSongs":{"song":[{"id":"s1","title":"Song 1","isDir":false,"duration":200,"suffix":"mp3"},{"id":"s2","title":"Song 2","isDir":false,"duration":180,"suffix":"mp3"}]}}}"""
        val payload = decode<SimilarSongsPayload>(inner(body, "similarSongs"))
        assertEquals(2, payload.song.size)
        assertEquals("Song 1", payload.song[0].title)
    }

    // ─── SharesPayload ───────────────────────────────────────────────────

    @Test
    fun `SharesPayload parses shares with entries`() {
        val body = """{"subsonic-response":{"status":"ok","shares":{"share":[{"id":"0","url":"http://your-server/share/AbCdEfGh","description":"Check this out!","username":"admin","created":"2011-08-17T19:27:13.000Z","expires":"2012-08-17T19:27:13.000Z","visitCount":0,"entry":[{"id":"1","title":"Some song","isDir":false,"artist":"Some artist","suffix":"mp3"}]}]}}}"""
        val payload = decode<SharesPayload>(inner(body, "shares"))
        assertEquals(1, payload.share.size)
        assertEquals("0", payload.share[0].id)
        assertEquals("http://your-server/share/AbCdEfGh", payload.share[0].url)
        assertEquals(1, payload.share[0].entry.size)
        assertEquals("Some song", payload.share[0].entry[0].title)
    }

    // ─── PodcastsPayload ─────────────────────────────────────────────────

    @Test
    fun `PodcastsPayload parses channels with episodes`() {
        val body = """{"subsonic-response":{"status":"ok","podcasts":{"channel":[{"id":"1","url":"http://example.com/feed.xml","title":"Show","description":"Podcast desc","status":"completed","episode":[{"id":"34","streamId":"523","channelId":"1","title":"Episode 1","description":"Ep desc","publishDate":"2011-02-03T14:46:43","status":"completed","parent":"11","isDir":false,"year":2011,"genre":"Podcast","coverArt":"24","size":78421341,"contentType":"audio/mpeg","suffix":"mp3","duration":3146,"bitRate":128,"path":"Podcasts/Show/ep1.mp3"}]}]}}}"""
        val payload = decode<PodcastsPayload>(inner(body, "podcasts"))
        assertEquals(1, payload.channel.size)
        assertEquals("1", payload.channel[0].id)
        assertEquals("Show", payload.channel[0].title)
        assertEquals(1, payload.channel[0].episode.size)
        assertEquals("Episode 1", payload.channel[0].episode[0].title)
    }

    // ─── NewestPodcastsPayload ───────────────────────────────────────────

    @Test
    fun `NewestPodcastsPayload parses episodes`() {
        val body = """{"subsonic-response":{"status":"ok","newestPodcasts":{"episode":[{"id":"34","channelId":"1","title":"Episode 1","publishDate":"2011-02-03T14:46:43","status":"completed"}]}}}"""
        val payload = decode<NewestPodcastsPayload>(inner(body, "newestPodcasts"))
        assertEquals(1, payload.episode.size)
        assertEquals("Episode 1", payload.episode[0].title)
    }

    // ─── InternetRadioStationsPayload ───────────────────────────────────

    @Test
    fun `InternetRadioStationsPayload parses stations`() {
        val body = """{"subsonic-response":{"status":"ok","internetRadioStations":{"internetRadioStation":[{"id":"0","name":"Station name","streamUrl":"http://stream.example.com/live","homePageUrl":"http://example.com"}]}}}"""
        val payload = decode<InternetRadioStationsPayload>(inner(body, "internetRadioStations"))
        assertEquals(1, payload.internetRadioStation.size)
        assertEquals("Station name", payload.internetRadioStation[0].name)
    }

    // ─── ChatMessagesPayload ─────────────────────────────────────────────

    @Test
    fun `ChatMessagesPayload parses messages`() {
        val body = """{"subsonic-response":{"status":"ok","chatMessages":{"chatMessage":[{"username":"sindre","time":1269771845310,"message":"Sup?"}]}}}"""
        val payload = decode<ChatMessagesPayload>(inner(body, "chatMessages"))
        assertEquals(1, payload.chatMessage.size)
        assertEquals("sindre", payload.chatMessage[0].username)
        assertEquals(1269771845310L, payload.chatMessage[0].time)
        assertEquals("Sup?", payload.chatMessage[0].message)
    }

    // ─── UsersPayload / User ─────────────────────────────────────────────

    @Test
    fun `UsersPayload parses users with roles`() {
        val body = """{"subsonic-response":{"status":"ok","users":{"user":[{"username":"admin","email":"foo@bar.com","scrobblingEnabled":true,"adminRole":true,"settingsRole":true,"downloadRole":true,"uploadRole":true,"streamRole":true,"jukeboxRole":true,"shareRole":true,"videoConversionRole":false,"folder":["1","2"]}]}}}"""
        val payload = decode<UsersPayload>(inner(body, "users"))
        assertEquals(1, payload.user.size)
        val user = payload.user[0]
        assertEquals("admin", user.username)
        assertEquals("foo@bar.com", user.email)
        assertEquals(true, user.scrobblingEnabled)
        assertEquals(true, user.adminRole)
        assertEquals(2, user.folder.size)
        assertEquals("1", user.folder[0])
    }

    // ─── BookmarksPayload ────────────────────────────────────────────────

    @Test
    fun `BookmarksPayload parses bookmarks`() {
        val body = """{"subsonic-response":{"status":"ok","bookmarks":{"bookmark":[{"position":23423,"username":"admin","comment":"Look at this","created":"2013-11-04T21:34:57.000Z","changed":"2013-11-04T21:34:57.000Z","entry":{"id":"72","title":"Some book","isDir":false,"duration":36000,"suffix":"mp3","type":"audiobook"}}]}}}"""
        val payload = decode<BookmarksPayload>(inner(body, "bookmarks"))
        assertEquals(1, payload.bookmark.size)
        val bm = payload.bookmark[0]
        assertEquals(23423L, bm.position)
        assertEquals("admin", bm.username)
        assertEquals("Look at this", bm.comment)
        assertEquals("72", bm.entry.id)
        assertEquals("audiobook", bm.entry.type)
    }

    // ─── PlayQueue ───────────────────────────────────────────────────────

    @Test
    fun `PlayQueue parses queue with current track`() {
        val body = """{"subsonic-response":{"status":"ok","playQueue":{"current":71463,"position":4500,"username":"admin","changed":"2013-11-04T21:34:57.000Z","changedBy":"DSub","entry":[{"id":"71463","title":"Hells Bells","isDir":false,"duration":312}]}}}"""
        val payload = decode<PlayQueue>(inner(body, "playQueue"))
        assertEquals(71463, payload.current)
        assertEquals(4500L, payload.position)
        assertEquals("admin", payload.username)
        assertEquals(1, payload.entry.size)
    }

    // ─── JukeboxStatus / JukeboxPlaylist ─────────────────────────────────

    @Test
    fun `JukeboxStatus parses status`() {
        val body = """{"subsonic-response":{"status":"ok","jukeboxStatus":{"currentIndex":0,"playing":true,"gain":0.75,"position":0}}}"""
        val payload = decode<JukeboxStatus>(inner(body, "jukeboxStatus"))
        assertEquals(0, payload.currentIndex)
        assertEquals(true, payload.playing)
        assertEquals(0.75f, payload.gain, 0.001f)
    }

    @Test
    fun `JukeboxPlaylist parses with entries`() {
        val body = """{"subsonic-response":{"status":"ok","jukeboxPlaylist":{"currentIndex":0,"playing":true,"gain":0.75,"position":0,"entry":[{"id":"111","title":"Dancing Queen","isDir":false,"artist":"ABBA","duration":146}]}}}"""
        val payload = decode<JukeboxPlaylist>(inner(body, "jukeboxPlaylist"))
        assertEquals(1, payload.entry.size)
        assertEquals("Dancing Queen", payload.entry[0].title)
    }

    // ─── ScanStatus ──────────────────────────────────────────────────────

    @Test
    fun `ScanStatus parses scanning state`() {
        val body = """{"subsonic-response":{"status":"ok","scanStatus":{"scanning":true,"count":42}}}"""
        val payload = decode<ScanStatus>(inner(body, "scanStatus"))
        assertEquals(true, payload.scanning)
        assertEquals(42L, payload.count)
    }

    // ─── License ─────────────────────────────────────────────────────────

    @Test
    fun `License parses valid license`() {
        val body = """{"subsonic-response":{"status":"ok","license":{"valid":true,"email":"foo@bar.com","licenseExpires":"2019-09-03T14:46:43"}}}"""
        val payload = decode<License>(inner(body, "license"))
        assertEquals(true, payload.valid)
        assertEquals("foo@bar.com", payload.email)
        assertEquals("2019-09-03T14:46:43", payload.licenseExpires)
    }

    // ─── VideosPayload ───────────────────────────────────────────────────

    @Test
    fun `VideosPayload parses videos`() {
        val body = """{"subsonic-response":{"status":"ok","videos":{"video":[{"id":"v1","title":"Video 1","isDir":false,"duration":600,"contentType":"video/mp4","suffix":"mp4"}]}}}"""
        val payload = decode<VideosPayload>(inner(body, "videos"))
        assertEquals(1, payload.video.size)
        assertEquals("Video 1", payload.video[0].title)
    }

    // ─── IndexesPayload ──────────────────────────────────────────────────

    @Test
    fun `IndexesPayload parses indexes with shortcuts`() {
        val body = """{"subsonic-response":{"status":"ok","indexes":{"lastModified":237462836472342,"ignoredArticles":"The El La Los Las Le Les","shortcut":[{"id":"11","name":"Audio books"}],"index":[{"name":"A","artist":[{"id":"1","name":"ABBA"},{"id":"2","name":"Alanis Morisette"}]},{"name":"B","artist":[{"id":"3","name":"Bob Dylan","starred":"2013-10-02T07:29:44"}]}]}}}"""
        val payload = decode<IndexesPayload>(inner(body, "indexes"))
        assertEquals(237462836472342L, payload.lastModified)
        assertEquals("The El La Los Las Le Les", payload.ignoredArticles)
        assertEquals(1, payload.shortcut.size)
        assertEquals("Audio books", payload.shortcut[0].name)
        assertEquals(2, payload.index.size)
        assertEquals("A", payload.index[0].name)
        assertEquals(2, payload.index[0].artist.size)
        assertEquals("ABBA", payload.index[0].artist[0].name)
        assertEquals("B", payload.index[1].name)
    }

    // ─── items() utility ─────────────────────────────────────────────────

    @Test
    fun `items - array returns all elements`() {
        val testObj = JsonObject(
            mapOf(
                "arr" to JsonArray(
                    listOf(
                        JsonObject(mapOf("a" to JsonPrimitive(1))),
                        JsonObject(mapOf("a" to JsonPrimitive(2))),
                    ),
                ),
            ),
        )
        val items = testObj.items("arr")
        assertEquals(2, items.size)
    }

    @Test
    fun `items - single object returns list with one element`() {
        val testObj = JsonObject(
            mapOf(
                "single" to JsonObject(mapOf("a" to JsonPrimitive(42))),
            ),
        )
        val items = testObj.items("single")
        assertEquals(1, items.size)
    }

    @Test
    fun `items - missing key returns empty list`() {
        val testObj = JsonObject(mapOf("other" to JsonPrimitive("x")))
        val items = testObj.items("missing")
        assertTrue(items.isEmpty())
    }

    // ─── str/int/long/double/bool utilities ──────────────────────────────

    @Test
    fun `str - extracts string value`() {
        val obj = JsonObject(mapOf("name" to JsonPrimitive("test")))
        assertEquals("test", obj.str("name"))
        assertNull(obj.str("missing"))
    }

    @Test
    fun `int - extracts integer value`() {
        val obj = JsonObject(mapOf("count" to JsonPrimitive(42)))
        assertEquals(42, obj.int("count"))
        assertNull(obj.int("missing"))
    }

    @Test
    fun `long - extracts long value`() {
        val obj = JsonObject(mapOf("ts" to JsonPrimitive(1234567890L)))
        assertEquals(1234567890L, obj.long("ts"))
        assertNull(obj.long("missing"))
    }

    @Test
    fun `double - extracts double value`() {
        val obj = JsonObject(mapOf("rating" to JsonPrimitive(4.5)))
        assertEquals(4.5, obj.double("rating")!!, 0.001)
        assertNull(obj.double("missing"))
    }

    @Test
    fun `bool - extracts boolean value`() {
        val obj = JsonObject(mapOf("valid" to JsonPrimitive(true)))
        assertEquals(true, obj.bool("valid"))
        assertNull(obj.bool("missing"))
    }

    // ─── Edge cases ──────────────────────────────────────────────────────

    @Test
    fun `empty response body`() {
        val body = """{"subsonic-response":{"status":"ok"}}"""
        val payload = decode<PingPayload>(response(body))
        assertNull(payload.serverVersion)
    }

    @Test
    fun `response with extra unknown fields is ignored`() {
        val body = """{"subsonic-response":{"status":"ok","unknownField":"ignored","nested":{"a":1}},"extraRoot":"field"}"""
        val payload = decode<PingPayload>(response(body))
        assertNull(payload.serverVersion)
    }

    @Test
    fun `null values in response are replaced with defaults`() {
        val body = """{"subsonic-response":{"status":"ok","musicFolders":null}}"""
        val payload = decode<MusicFoldersPayload>(response(body))
        assertTrue(payload.musicFolders.isEmpty())
    }
}
