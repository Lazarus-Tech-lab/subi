package ru.lazarus.subi.subsonic

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/*
 * Модели ответов Subsonic REST API (v1.16.1).
 *
 * Все DTO сериализуются из JSON (`f=json`) и игнорируют неизвестные поля.
 * Поля с `null` по умолчанию — сервер может их опускать.
 *
 * Примечание: серверы могут возвращать одиночный объект вместо массива
 * для повторяющихся элементов (`artist`, `album`, `song` и т.д.) —
 * используйте [items] для безопасного извлечения.
 */

// ─── Обёртка ответа ───────────────────────────────────────────────────────

/** Разобранная обёртка `subsonic-response`. */
@Serializable
data class SubsonicResponse(
    val status: String? = null,
    val version: String? = null,
) {
    fun isSuccess(): Boolean = status == "ok"

    fun isFailed(): Boolean = status == "failed"
}

/** Полезная нагрузка ping. */
@Serializable
data class PingPayload(
    val version: JsonElement? = null,
    val serverVersion: String? = null,
    val openSubsonic: Boolean? = null,
    val futureField: JsonElement? = null,
) {
    /** API-версия сервера независимо от формата `version`. */
    val apiVersion: String?
        get() =
            when (val v = version) {
                is JsonPrimitive -> v.contentOrNull
                is JsonObject -> (v["apiVersion"] as? JsonPrimitive)?.contentOrNull
                else -> null
            }
}

// ─── Browsing: Music Folders ──────────────────────────────────────────────

@Serializable
data class MusicFolderDto(
    val id: String,
    val name: String? = null,
)

@Serializable
data class MusicFoldersPayload(
    val musicFolders: List<MusicFolderDto> = emptyList(),
)

// ─── Browsing: Artists (ID3) ──────────────────────────────────────────────

/** Индекс (буква) в списке артистов. */
@Serializable
data class ArtistIndex(
    val name: String,
    val artist: List<Artist> = emptyList(),
)

/** Артист (ID3-формат). */
@Serializable
data class Artist(
    val id: String,
    val name: String,
    val coverArt: String? = null,
    val albumCount: Int = 0,
    val starred: String? = null,
    val artistImageUrl: String? = null,
    val userRating: Int? = null,
    val averageRating: Double? = null,
)

/** Артист с альбомами (getArtist). */
@Serializable
data class ArtistWithAlbums(
    val id: String,
    val name: String,
    val coverArt: String? = null,
    val albumCount: Int = 0,
    val starred: String? = null,
    val artistImageUrl: String? = null,
    val userRating: Int? = null,
    val averageRating: Double? = null,
    val album: List<Album> = emptyList(),
)

// ─── Browsing: Albums ─────────────────────────────────────────────────────

@Serializable
data class Album(
    val id: String,
    val name: String,
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val songCount: Int = 0,
    val duration: Int = 0,
    val playCount: Long? = null,
    val created: String? = null,
    val starred: String? = null,
    val year: Int? = null,
    val genre: String? = null,
)

/** Альбом с песнями (getAlbum). */
@Serializable
data class AlbumWithSongs(
    val id: String,
    val name: String,
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val songCount: Int = 0,
    val duration: Int = 0,
    val playCount: Long? = null,
    val created: String? = null,
    val starred: String? = null,
    val year: Int? = null,
    val genre: String? = null,
    val song: List<Song> = emptyList(),
)

// ─── Browsing: Songs / Directories ────────────────────────────────────────

/** Общий тип для песен/альбомов-директорий/видео. */
@Serializable
data class Song(
    val id: String,
    val parent: String? = null,
    val title: String,
    val isDir: Boolean = false,
    val album: String? = null,
    val artist: String? = null,
    val track: Int? = null,
    val year: Int? = null,
    val genre: String? = null,
    val coverArt: String? = null,
    val size: Long? = null,
    val contentType: String? = null,
    val suffix: String? = null,
    val duration: Int? = null,
    val bitRate: Int? = null,
    val path: String? = null,
    val isVideo: Boolean? = null,
    val userRating: Int? = null,
    val averageRating: Double? = null,
    val playCount: Long? = null,
    val discNumber: Int? = null,
    val created: String? = null,
    val starred: String? = null,
    val albumId: String? = null,
    val artistId: String? = null,
    val type: String? = null,
    val bookmarkPosition: Long? = null,
    val originalWidth: Int? = null,
    val originalHeight: Int? = null,
)

/** Директория (getMusicDirectory). */
@Serializable
data class Directory(
    val id: String,
    val name: String,
    val parent: String? = null,
    val starred: String? = null,
    val userRating: Int? = null,
    val averageRating: Double? = null,
    val playCount: Long? = null,
    val child: List<Child> = emptyList(),
)

@Serializable
data class Child(
    val id: String,
    val isDir: Boolean,
    val title: String,
    val parent: String? = null,
    val album: String? = null,
    val artist: String? = null,
    val track: Int? = null,
    val year: Int? = null,
    val genre: String? = null,
    val coverArt: String? = null,
    val size: Long? = null,
    val contentType: String? = null,
    val suffix: String? = null,
    val duration: Int? = null,
    val bitRate: Int? = null,
    val path: String? = null,
    val isVideo: Boolean? = null,
    val userRating: Int? = null,
    val averageRating: Double? = null,
    val playCount: Long? = null,
    val discNumber: Int? = null,
    val created: String? = null,
    val starred: String? = null,
    val albumId: String? = null,
    val artistId: String? = null,
    val type: String? = null,
    val bookmarkPosition: Long? = null,
    val originalWidth: Int? = null,
    val originalHeight: Int? = null,
)

// ─── Browsing: Indexes ────────────────────────────────────────────────────

@Serializable
data class IndexesPayload(
    val lastModified: Long,
    val ignoredArticles: String,
    val shortcut: List<Shortcut> = emptyList(),
    val index: List<ArtistIndex> = emptyList(),
)

@Serializable
data class Shortcut(
    val id: String,
    val name: String,
)

// ─── Browsing: Genres ─────────────────────────────────────────────────────

@Serializable
data class Genre(
    val songCount: Int,
    val albumCount: Int,
    val value: String? = null,
)

@Serializable
data class GenresPayload(
    val genre: List<Genre> = emptyList(),
)

// ─── Album Lists ──────────────────────────────────────────────────────────

@Serializable
data class AlbumListPayload(
    val album: List<Child> = emptyList(),
)

@Serializable
data class AlbumList2Payload(
    val album: List<Album> = emptyList(),
)

/** Случайные песни (getRandomSongs). §5.
 *  song — Child (может содержать isDir=true для плейлистов). */
@Serializable
data class RandomSongsPayload(
    val song: List<Child> = emptyList(),
)

/** Песни по жанру (getSongsByGenre). §5.
 *  song — Child. */
@Serializable
data class SongsByGenrePayload(
    val song: List<Child> = emptyList(),
)

// ─── Now Playing ──────────────────────────────────────────────────────────

@Serializable
data class NowPlayingPayload(
    val entry: List<NowPlayingEntry> = emptyList(),
)

@Serializable
data class NowPlayingEntry(
    val id: String,
    val title: String,
    val isDir: Boolean,
    val artist: String? = null,
    val album: String? = null,
    val username: String,
    val minutesAgo: Int,
    val playerId: Int,
    val playerName: String? = null,
    val duration: Int? = null,
    val suffix: String? = null,
    /** OpenSubsonic/Navidrome: playing / paused / stopped. */
    val state: String? = null,
    val positionMs: Long? = null,
    val playbackRate: Double? = null,
)

// ─── Starred ──────────────────────────────────────────────────────────────

@Serializable
data class StarredPayload(
    val artist: List<Artist> = emptyList(),
    val album: List<Child> = emptyList(),
    val song: List<Song> = emptyList(),
)

@Serializable
data class Starred2Payload(
    val artist: List<Artist> = emptyList(),
    val album: List<Album> = emptyList(),
    val song: List<Song> = emptyList(),
)

// ─── Search ───────────────────────────────────────────────────────────────

@Serializable
data class SearchResult3Payload(
    val artist: List<Artist> = emptyList(),
    val album: List<Album> = emptyList(),
    val song: List<Song> = emptyList(),
)

// ─── Playlists ────────────────────────────────────────────────────────────

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val comment: String? = null,
    val owner: String? = null,
    val `public`: Boolean? = null,
    val songCount: Int,
    val duration: Int,
    val created: String,
    val changed: String,
    val coverArt: String? = null,
    val allowedUser: List<String> = emptyList(),
)

/** Плейлист с песнями (getPlaylist). §7.
 *  entry — Child (треки плейлиста). */
@Serializable
data class PlaylistWithSongs(
    val id: String,
    val name: String,
    val comment: String? = null,
    val owner: String? = null,
    val `public`: Boolean? = null,
    val songCount: Int,
    val duration: Int,
    val created: String,
    val changed: String,
    val coverArt: String? = null,
    val allowedUser: List<String> = emptyList(),
    val entry: List<Child> = emptyList(),
)

@Serializable
data class PlaylistsPayload(
    val playlist: List<Playlist> = emptyList(),
)

// ─── Lyrics ───────────────────────────────────────────────────────────────

@Serializable
data class LyricsPayload(
    val artist: String? = null,
    val title: String? = null,
    val value: String? = null,
)

/** OpenSubsonic `getLyricsBySongId` — структурированные (синхронизированные) лирики. */
@Serializable
data class LyricsListPayload(
    val structuredLyrics: List<StructuredLyrics> = emptyList(),
)

@Serializable
data class StructuredLyrics(
    val display: String? = null,
    val externalUrl: String? = null,
    val lang: String? = null,
    val line: List<LyricsLine> = emptyList(),
    val synced: Boolean = false,
)

@Serializable
data class LyricsLine(
    /** Смещение от начала трека в миллисекундах. */
    val start: Long? = null,
    val value: String = "",
)

// ─── Video ────────────────────────────────────────────────────────────────

@Serializable
data class VideosPayload(
    val video: List<Song> = emptyList(),
)

@Serializable
data class VideoInfoPayload(
    val id: String,
    val captions: List<Caption> = emptyList(),
    val audioTrack: List<AudioTrack> = emptyList(),
    val conversion: List<VideoConversion> = emptyList(),
)

@Serializable
data class Caption(
    val id: String,
    val name: String? = null,
)

@Serializable
data class AudioTrack(
    val id: String,
    val name: String? = null,
    val languageCode: String? = null,
)

@Serializable
data class VideoConversion(
    val id: String,
    val bitRate: Int,
)

// ─── Artist/Album Info ────────────────────────────────────────────────────

@Serializable
data class ArtistInfoPayload(
    val biography: String? = null,
    val musicBrainzId: String? = null,
    val lastFmUrl: String? = null,
    val smallImageUrl: String? = null,
    val mediumImageUrl: String? = null,
    val largeImageUrl: String? = null,
    val similarArtist: List<Artist> = emptyList(),
)

@Serializable
data class ArtistInfo2Payload(
    val biography: String? = null,
    val musicBrainzId: String? = null,
    val lastFmUrl: String? = null,
    val smallImageUrl: String? = null,
    val mediumImageUrl: String? = null,
    val largeImageUrl: String? = null,
    val similarArtist: List<Artist> = emptyList(),
)

@Serializable
data class AlbumInfoPayload(
    val notes: String? = null,
    val musicBrainzId: String? = null,
    val lastFmUrl: String? = null,
    val smallImageUrl: String? = null,
    val mediumImageUrl: String? = null,
    val largeImageUrl: String? = null,
)

// ─── Similar Songs / Top Songs ────────────────────────────────────────────

/** Похожие песни (getSimilarSongs/getSimilarSongs2). §4.
 *  song — Child. */
@Serializable
data class SimilarSongsPayload(
    val song: List<Child> = emptyList(),
)

/** Топ-песни артиста (getTopSongs). §4.
 *  song — Child. */
@Serializable
data class TopSongsPayload(
    val song: List<Child> = emptyList(),
)

// ─── Shares ───────────────────────────────────────────────────────────────

/** Публичная ссылка (createShare). §10.
 *  entry — Child (файлы в шаринге). */
@Serializable
data class Share(
    val id: String,
    val url: String,
    val description: String? = null,
    val username: String,
    val created: String,
    val expires: String? = null,
    val lastVisited: String? = null,
    val visitCount: Int,
    val entry: List<Child> = emptyList(),
)

@Serializable
data class SharesPayload(
    val share: List<Share> = emptyList(),
)

// ─── Podcasts ─────────────────────────────────────────────────────────────

@Serializable
data class PodcastChannel(
    val id: String,
    val url: String,
    val title: String? = null,
    val description: String? = null,
    val coverArt: String? = null,
    val originalImageUrl: String? = null,
    val status: String,
    val errorMessage: String? = null,
    val episode: List<PodcastEpisode> = emptyList(),
)

@Serializable
data class PodcastEpisode(
    val id: String,
    val streamId: String? = null,
    val channelId: String,
    val title: String? = null,
    val description: String? = null,
    val publishDate: String? = null,
    val status: String,
    val parent: String? = null,
    val isDir: Boolean = false,
    val year: Int? = null,
    val genre: String? = null,
    val coverArt: String? = null,
    val size: Long? = null,
    val contentType: String? = null,
    val suffix: String? = null,
    val duration: Int? = null,
    val bitRate: Int? = null,
    val path: String? = null,
)

@Serializable
data class PodcastsPayload(
    val channel: List<PodcastChannel> = emptyList(),
)

@Serializable
data class NewestPodcastsPayload(
    val episode: List<PodcastEpisode> = emptyList(),
)

// ─── Internet Radio ───────────────────────────────────────────────────────

@Serializable
data class InternetRadioStation(
    val id: String,
    val name: String,
    val streamUrl: String,
    val homePageUrl: String? = null,
)

@Serializable
data class InternetRadioStationsPayload(
    val internetRadioStation: List<InternetRadioStation> = emptyList(),
)

// ─── Chat ─────────────────────────────────────────────────────────────────

@Serializable
data class ChatMessage(
    val username: String,
    val time: Long,
    val message: String,
)

@Serializable
data class ChatMessagesPayload(
    val chatMessage: List<ChatMessage> = emptyList(),
)

// ─── Users ────────────────────────────────────────────────────────────────

@Serializable
data class User(
    val username: String,
    val email: String? = null,
    val scrobblingEnabled: Boolean = false,
    val maxBitRate: Int? = null,
    val adminRole: Boolean? = null,
    val settingsRole: Boolean? = null,
    val downloadRole: Boolean? = null,
    val uploadRole: Boolean? = null,
    val playlistRole: Boolean? = null,
    val coverArtRole: Boolean? = null,
    val commentRole: Boolean? = null,
    val podcastRole: Boolean? = null,
    val streamRole: Boolean? = null,
    val jukeboxRole: Boolean? = null,
    val shareRole: Boolean? = null,
    val videoConversionRole: Boolean? = null,
    val avatarLastChanged: String? = null,
    val folder: List<String> = emptyList(),
)

@Serializable
data class UsersPayload(
    val user: List<User> = emptyList(),
)

// ─── Bookmarks ────────────────────────────────────────────────────────────

/** Закладка (getBookmarks, createBookmark, deleteBookmark). §16.
 *  entry — Child (может быть песня/аудиокнига/подкаст). */
@Serializable
data class Bookmark(
    val position: Long,
    val username: String,
    val comment: String? = null,
    val created: String,
    val changed: String,
    val entry: Child,
)

@Serializable
data class BookmarksPayload(
    val bookmark: List<Bookmark> = emptyList(),
)

// ─── Play Queue ───────────────────────────────────────────────────────────

/** Очередь воспроизведения (getPlayQueue, savePlayQueue). §16.
 *  entry — Child (треки в очереди). */
@Serializable
data class PlayQueue(
    val current: Int? = null,
    val position: Long? = null,
    val username: String? = null,
    val changed: String? = null,
    val changedBy: String? = null,
    val entry: List<Child> = emptyList(),
)

// ─── Jukebox ──────────────────────────────────────────────────────────────

@Serializable
data class JukeboxStatus(
    val currentIndex: Int,
    val playing: Boolean,
    val gain: Float,
    val position: Int = 0,
)

/** Плейлист джукбокса (jukeboxControl action=get). §12.
 *  entry — Child (треки в плейлисте). */
@Serializable
data class JukeboxPlaylist(
    val currentIndex: Int,
    val playing: Boolean,
    val gain: Float,
    val position: Int = 0,
    val entry: List<Child> = emptyList(),
)

// ─── Scan Status ──────────────────────────────────────────────────────────

@Serializable
data class ScanStatus(
    val scanning: Boolean,
    val count: Long,
)

// ─── License ──────────────────────────────────────────────────────────────

@Serializable
data class License(
    val valid: Boolean,
    val email: String? = null,
    val licenseExpires: String? = null,
    val trialExpires: String? = null,
)

// ─── Утилиты для работы с JSON ────────────────────────────────────────────

/**
 * Безопасно извлекает список JsonObject из поля, которое может быть
 * одиночным объектом или массивом.
 */
fun JsonObject.items(key: String): List<JsonObject> {
    val element = this[key] ?: return emptyList()
    return when (element) {
        is kotlinx.serialization.json.JsonArray -> element.map { it as JsonObject }
        is JsonObject -> listOf(element)
        else -> emptyList()
    }
}

/** Безопасное извлечение строкового поля. */
fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

/** Безопасное извлечение целого поля. */
fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.content?.toIntOrNull()

/** Безопасное извлечение long-поля. */
fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.content?.toLongOrNull()

/** Безопасное извлечение double-поля. */
fun JsonObject.double(key: String): Double? = (this[key] as? JsonPrimitive)?.content?.toDoubleOrNull()

/** Безопасное извлечение boolean-поля. */
fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.content?.toBooleanStrictOrNull()
