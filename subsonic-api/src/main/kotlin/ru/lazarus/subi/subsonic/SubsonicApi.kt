package ru.lazarus.subi.subsonic

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * Retrofit-интерфейс Subsonic REST API v1.16.1.
 *
 * Все методы возвращают «голый» payload (обёртка `subsonic-response`
 * разбирается конвертером [SubsonicConverterFactory]).
 *
 * Binary-методы (stream, download, getCoverArt) возвращают `ResponseBody`.
 *
 * Документация: docs/subsonic-api.md
 */
interface SubsonicApi {
    // ─── System ─────────────────────────────────────────────────────────

    /** Проверка учётных данных и версии сервера. */
    @GET("ping")
    suspend fun ping(): PingPayload

    /** Информация о лицензии сервера. */
    @GET("getLicense")
    suspend fun getLicense(): License

    // ─── Browsing ───────────────────────────────────────────────────────

    /** Список музыкальных папок. */
    @GET("getMusicFolders")
    suspend fun getMusicFolders(): MusicFoldersPayload

    /** Индексированная структура артистов (folder-based). */
    @GET("getIndexes")
    suspend fun getIndexes(
        @Query("musicFolderId") musicFolderId: String? = null,
        @Query("ifModifiedSince") ifModifiedSince: Long? = null,
    ): IndexesPayload

    /** Файлы в директории (альбомы артиста или песни альбома). */
    @GET("getMusicDirectory")
    suspend fun getMusicDirectory(
        @Query("id") id: String,
    ): Directory

    /** Список жанров. */
    @GET("getGenres")
    suspend fun getGenres(): GenresPayload

    /** Артисты (ID3). */
    @GET("getArtists")
    suspend fun getArtists(
        @Query("musicFolderId") musicFolderId: String? = null,
    ): ArtistsPayload

    /** Детали артиста с альбомами (ID3). */
    @GET("getArtist")
    suspend fun getArtist(
        @Query("id") id: String,
    ): ArtistWithAlbums

    /** Детали альбома с песнями (ID3). */
    @GET("getAlbum")
    suspend fun getAlbum(
        @Query("id") id: String,
    ): AlbumWithSongs

    /** Детали конкретной песни. */
    @GET("getSong")
    suspend fun getSong(
        @Query("id") id: String,
    ): Song

    /** Все видео-файлы. */
    @GET("getVideos")
    suspend fun getVideos(): VideosPayload

    /** Детали видео (аудиодорожки, субтитры, конвертации). */
    @GET("getVideoInfo")
    suspend fun getVideoInfo(
        @Query("id") id: String,
    ): VideoInfoPayload

    /** Био артиста, URL изображений, похожие артисты (last.fm). */
    @GET("getArtistInfo")
    suspend fun getArtistInfo(
        @Query("id") id: String,
        @Query("count") count: Int? = null,
        @Query("includeNotPresent") includeNotPresent: Boolean? = null,
    ): ArtistInfoPayload

    /** getArtistInfo, ID3-based (id = artist ID). */
    @GET("getArtistInfo2")
    suspend fun getArtistInfo2(
        @Query("id") id: String,
        @Query("count") count: Int? = null,
        @Query("includeNotPresent") includeNotPresent: Boolean? = null,
    ): ArtistInfo2Payload

    /** Заметки об альбоме, URL изображений (last.fm). */
    @GET("getAlbumInfo")
    suspend fun getAlbumInfo(
        @Query("id") id: String,
    ): AlbumInfoPayload

    /** getAlbumInfo, ID3-based. */
    @GET("getAlbumInfo2")
    suspend fun getAlbumInfo2(
        @Query("id") id: String,
    ): AlbumInfoPayload

    /** Случайные песни артиста и похожих артистов (artist radio). */
    @GET("getSimilarSongs")
    suspend fun getSimilarSongs(
        @Query("id") id: String,
        @Query("count") count: Int? = null,
    ): SimilarSongsPayload

    /** getSimilarSongs, ID3-based. */
    @GET("getSimilarSongs2")
    suspend fun getSimilarSongs2(
        @Query("id") id: String,
        @Query("count") count: Int? = null,
    ): SimilarSongsPayload

    /** Топ-песни артиста (last.fm). */
    @GET("getTopSongs")
    suspend fun getTopSongs(
        @Query("artist") artist: String,
        @Query("count") count: Int? = null,
    ): TopSongsPayload

    // ─── Album/Song Lists ───────────────────────────────────────────────

    /** Список альбомов (folder-based). */
    @GET("getAlbumList")
    suspend fun getAlbumList(
        @Query("type") type: String,
        @Query("size") size: Int? = null,
        @Query("offset") offset: Int? = null,
        @Query("fromYear") fromYear: Int? = null,
        @Query("toYear") toYear: Int? = null,
        @Query("genre") genre: String? = null,
        @Query("musicFolderId") musicFolderId: String? = null,
    ): AlbumListPayload

    /** Список альбомов (ID3). */
    @GET("getAlbumList2")
    suspend fun getAlbumList2(
        @Query("type") type: String,
        @Query("size") size: Int? = null,
        @Query("offset") offset: Int? = null,
        @Query("fromYear") fromYear: Int? = null,
        @Query("toYear") toYear: Int? = null,
        @Query("genre") genre: String? = null,
        @Query("musicFolderId") musicFolderId: String? = null,
    ): AlbumList2Payload

    /** Случайные песни. */
    @GET("getRandomSongs")
    suspend fun getRandomSongs(
        @Query("size") size: Int? = null,
        @Query("genre") genre: String? = null,
        @Query("fromYear") fromYear: Int? = null,
        @Query("toYear") toYear: Int? = null,
        @Query("musicFolderId") musicFolderId: String? = null,
    ): RandomSongsPayload

    /** Песни по жанру. */
    @GET("getSongsByGenre")
    suspend fun getSongsByGenre(
        @Query("genre") genre: String,
        @Query("count") count: Int? = null,
        @Query("offset") offset: Int? = null,
        @Query("musicFolderId") musicFolderId: String? = null,
    ): SongsByGenrePayload

    /** Что все пользователи играют сейчас. */
    @GET("getNowPlaying")
    suspend fun getNowPlaying(): NowPlayingPayload

    /** Звёздочки (folder-based). */
    @GET("getStarred")
    suspend fun getStarred(
        @Query("musicFolderId") musicFolderId: String? = null,
    ): StarredPayload

    /** Звёздочки (ID3). */
    @GET("getStarred2")
    suspend fun getStarred2(
        @Query("musicFolderId") musicFolderId: String? = null,
    ): Starred2Payload

    // ─── Searching ──────────────────────────────────────────────────────

    /** Поиск (folder-based). */
    @GET("search2")
    suspend fun search2(
        @Query("query") query: String,
        @Query("artistCount") artistCount: Int? = null,
        @Query("artistOffset") artistOffset: Int? = null,
        @Query("albumCount") albumCount: Int? = null,
        @Query("albumOffset") albumOffset: Int? = null,
        @Query("songCount") songCount: Int? = null,
        @Query("songOffset") songOffset: Int? = null,
        @Query("musicFolderId") musicFolderId: String? = null,
    ): SearchResult2Payload

    /** Поиск (ID3). */
    @GET("search3")
    suspend fun search3(
        @Query("query") query: String,
        @Query("artistCount") artistCount: Int? = null,
        @Query("artistOffset") artistOffset: Int? = null,
        @Query("albumCount") albumCount: Int? = null,
        @Query("albumOffset") albumOffset: Int? = null,
        @Query("songCount") songCount: Int? = null,
        @Query("songOffset") songOffset: Int? = null,
        @Query("musicFolderId") musicFolderId: String? = null,
    ): SearchResult3Payload

    // ─── Playlists ──────────────────────────────────────────────────────

    /** Плейлисты пользователя. */
    @GET("getPlaylists")
    suspend fun getPlaylists(
        @Query("username") username: String? = null,
    ): PlaylistsPayload

    /** Плейлист с песнями. */
    @GET("getPlaylist")
    suspend fun getPlaylist(
        @Query("id") id: String,
    ): PlaylistWithSongs

    /** Создать или обновить плейлист. */
    @POST("createPlaylist")
    suspend fun createPlaylist(
        @Query("playlistId") playlistId: String? = null,
        @Query("name") name: String? = null,
        @Query("songId") songId: List<String>? = null,
    ): PlaylistWithSongs

    /** Обновить плейлист (owner only). */
    @POST("updatePlaylist")
    suspend fun updatePlaylist(
        @Query("playlistId") playlistId: String,
        @Query("name") name: String? = null,
        @Query("comment") comment: String? = null,
        @Query("public") public: Boolean? = null,
        @Query("songIdToAdd") songIdToAdd: List<String>? = null,
        @Query("songIndexToRemove") songIndexToRemove: List<Int>? = null,
    ): EmptyPayload

    /** Удалить плейлист. */
    @POST("deletePlaylist")
    suspend fun deletePlaylist(
        @Query("id") id: String,
    ): EmptyPayload

    // ─── Media Retrieval ────────────────────────────────────────────────

    /** Потоковая передача медиа-файла (binary). */
    @GET("stream")
    suspend fun stream(
        @Query("id") id: String,
        @Query("maxBitRate") maxBitRate: Int? = null,
        @Query("format") format: String? = null,
        @Query("timeOffset") timeOffset: Int? = null,
        @Query("size") size: String? = null,
        @Query("estimateContentLength") estimateContentLength: Boolean? = null,
        @Query("converted") converted: Boolean? = null,
    ): ResponseBody

    /** Оригинальный файл, без транскодирования (binary). */
    @GET("download")
    suspend fun download(
        @Query("id") id: String,
    ): ResponseBody

    /** HLS-плейлист для видео/аудио (binary). */
    @GET("hls.m3u8")
    suspend fun hls(
        @Query("id") id: String,
        @Query("bitRate") bitRate: List<String>? = null,
        @Query("audioTrack") audioTrack: String? = null,
    ): ResponseBody

    /** Субтитры для видео (binary). */
    @GET("getCaptions")
    suspend fun getCaptions(
        @Query("id") id: String,
        @Query("format") format: String? = null,
    ): ResponseBody

    /** Обложка (binary). */
    @GET("getCoverArt")
    suspend fun getCoverArt(
        @Query("id") id: String,
        @Query("size") size: Int? = null,
    ): ResponseBody

    /** Текст песни. */
    @GET("getLyrics")
    suspend fun getLyrics(
        @Query("artist") artist: String? = null,
        @Query("title") title: String? = null,
    ): LyricsPayload

    /** Текст песни по id трека (OpenSubsonic, размеченные строки). */
    @GET("getLyricsBySongId")
    suspend fun getLyricsBySongId(
        @Query("id") id: String,
    ): LyricsListPayload

    /** Аватар пользователя (binary). */
    @GET("getAvatar")
    suspend fun getAvatar(
        @Query("username") username: String,
    ): ResponseBody

    // ─── Annotation ─────────────────────────────────────────────────────

    /** Поставить звёздочку (folder-based). */
    @POST("star")
    suspend fun star(
        @Query("id") id: List<String>? = null,
        @Query("albumId") albumId: List<String>? = null,
        @Query("artistId") artistId: List<String>? = null,
    ): EmptyPayload

    /** Убрать звёздочку (folder-based). */
    @POST("unstar")
    suspend fun unstar(
        @Query("id") id: List<String>? = null,
        @Query("albumId") albumId: List<String>? = null,
        @Query("artistId") artistId: List<String>? = null,
    ): EmptyPayload

    /** Оценить песню/альбом/артиста (1-5, 0 = удалить). */
    @POST("setRating")
    suspend fun setRating(
        @Query("id") id: String,
        @Query("rating") rating: Int,
    ): EmptyPayload

    /** Зарегистрировать локальное воспроизведение (scrobble). */
    @POST("scrobble")
    suspend fun scrobble(
        @Query("id") id: List<String>,
        @Query("time") time: List<Long>? = null,
        @Query("submission") submission: Boolean? = null,
    ): EmptyPayload

    // ─── Sharing ────────────────────────────────────────────────────────

    /** Публичные ссылки. */
    @GET("getShares")
    suspend fun getShares(): SharesPayload

    /** Создать публичную ссылку. */
    @POST("createShare")
    suspend fun createShare(
        @Query("id") id: List<String>,
        @Query("description") description: String? = null,
        @Query("expires") expires: Long? = null,
    ): SharesPayload

    /** Обновить публичную ссылку. */
    @POST("updateShare")
    suspend fun updateShare(
        @Query("id") id: String,
        @Query("description") description: String? = null,
        @Query("expires") expires: Long? = null,
    ): EmptyPayload

    /** Удалить публичную ссылку. */
    @POST("deleteShare")
    suspend fun deleteShare(
        @Query("id") id: String,
    ): EmptyPayload

    // ─── Podcasts ───────────────────────────────────────────────────────

    /** Подкаст-каналы. */
    @GET("getPodcasts")
    suspend fun getPodcasts(
        @Query("includeEpisodes") includeEpisodes: Boolean? = null,
        @Query("id") id: String? = null,
    ): PodcastsPayload

    /** Последние эпизоды. */
    @GET("getNewestPodcasts")
    suspend fun getNewestPodcasts(
        @Query("count") count: Int? = null,
    ): NewestPodcastsPayload

    /** Обновить подкаст-каналы. */
    @POST("refreshPodcasts")
    suspend fun refreshPodcasts(): EmptyPayload

    /** Создать канал подкаста. */
    @POST("createPodcastChannel")
    suspend fun createPodcastChannel(
        @Query("url") url: String,
    ): EmptyPayload

    /** Удалить канал подкаста. */
    @POST("deletePodcastChannel")
    suspend fun deletePodcastChannel(
        @Query("id") id: String,
    ): EmptyPayload

    /** Удалить эпизод подкаста. */
    @POST("deletePodcastEpisode")
    suspend fun deletePodcastEpisode(
        @Query("id") id: String,
    ): EmptyPayload

    /** Скачать эпизод подкаста (binary). */
    @GET("downloadPodcastEpisode")
    suspend fun downloadPodcastEpisode(
        @Query("id") id: String,
    ): ResponseBody

    // ─── Jukebox ────────────────────────────────────────────────────────

    /** Управление джукбоксом. */
    @GET("jukeboxControl")
    suspend fun jukeboxControl(
        @Query("action") action: String,
        @Query("index") index: Int? = null,
        @Query("offset") offset: Int? = null,
        @Query("id") id: List<String>? = null,
        @Query("gain") gain: Float? = null,
    ): Any // JukeboxStatus или JukeboxPlaylist

    // ─── Internet Radio ─────────────────────────────────────────────────

    /** Интернет-радиостанции. */
    @GET("getInternetRadioStations")
    suspend fun getInternetRadioStations(): InternetRadioStationsPayload

    /** Создать радиостанцию. */
    @POST("createInternetRadioStation")
    suspend fun createInternetRadioStation(
        @Query("streamUrl") streamUrl: String,
        @Query("name") name: String,
        @Query("homepageUrl") homepageUrl: String? = null,
    ): EmptyPayload

    /** Обновить радиостанцию. */
    @POST("updateInternetRadioStation")
    suspend fun updateInternetRadioStation(
        @Query("id") id: String,
        @Query("streamUrl") streamUrl: String,
        @Query("name") name: String,
        @Query("homepageUrl") homepageUrl: String? = null,
    ): EmptyPayload

    /** Удалить радиостанцию. */
    @POST("deleteInternetRadioStation")
    suspend fun deleteInternetRadioStation(
        @Query("id") id: String,
    ): EmptyPayload

    // ─── Chat ───────────────────────────────────────────────────────────

    /** Сообщения чата. */
    @GET("getChatMessages")
    suspend fun getChatMessages(
        @Query("since") since: Long? = null,
    ): ChatMessagesPayload

    /** Отправить сообщение в чат. */
    @POST("addChatMessage")
    suspend fun addChatMessage(
        @Query("message") message: String,
    ): EmptyPayload

    // ─── Users ──────────────────────────────────────────────────────────

    /** Данные пользователя. */
    @GET("getUser")
    suspend fun getUser(
        @Query("username") username: String,
    ): User

    /** Все пользователи (admin). */
    @GET("getUsers")
    suspend fun getUsers(): UsersPayload

    /** Создать пользователя (admin). */
    @POST("createUser")
    suspend fun createUser(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("email") email: String,
        @Query("ldapAuthenticated") ldapAuthenticated: Boolean? = null,
        @Query("adminRole") adminRole: Boolean? = null,
        @Query("settingsRole") settingsRole: Boolean? = null,
        @Query("streamRole") streamRole: Boolean? = null,
        @Query("jukeboxRole") jukeboxRole: Boolean? = null,
        @Query("downloadRole") downloadRole: Boolean? = null,
        @Query("uploadRole") uploadRole: Boolean? = null,
        @Query("coverArtRole") coverArtRole: Boolean? = null,
        @Query("commentRole") commentRole: Boolean? = null,
        @Query("podcastRole") podcastRole: Boolean? = null,
        @Query("shareRole") shareRole: Boolean? = null,
        @Query("videoConversionRole") videoConversionRole: Boolean? = null,
        @Query("musicFolderId") musicFolderId: List<String>? = null,
    ): EmptyPayload

    /** Обновить пользователя (admin). */
    @POST("updateUser")
    suspend fun updateUser(
        @Query("username") username: String,
        @Query("password") password: String? = null,
        @Query("email") email: String? = null,
        @Query("ldapAuthenticated") ldapAuthenticated: Boolean? = null,
        @Query("adminRole") adminRole: Boolean? = null,
        @Query("settingsRole") settingsRole: Boolean? = null,
        @Query("streamRole") streamRole: Boolean? = null,
        @Query("jukeboxRole") jukeboxRole: Boolean? = null,
        @Query("downloadRole") downloadRole: Boolean? = null,
        @Query("uploadRole") uploadRole: Boolean? = null,
        @Query("coverArtRole") coverArtRole: Boolean? = null,
        @Query("commentRole") commentRole: Boolean? = null,
        @Query("podcastRole") podcastRole: Boolean? = null,
        @Query("shareRole") shareRole: Boolean? = null,
        @Query("videoConversionRole") videoConversionRole: Boolean? = null,
        @Query("musicFolderId") musicFolderId: List<String>? = null,
        @Query("maxBitRate") maxBitRate: Int? = null,
    ): EmptyPayload

    /** Удалить пользователя (admin). */
    @POST("deleteUser")
    suspend fun deleteUser(
        @Query("username") username: String,
    ): EmptyPayload

    /** Сменить пароль. */
    @POST("changePassword")
    suspend fun changePassword(
        @Query("username") username: String,
        @Query("password") password: String,
    ): EmptyPayload

    // ─── Bookmarks ──────────────────────────────────────────────────────

    /** Закладки. */
    @GET("getBookmarks")
    suspend fun getBookmarks(): BookmarksPayload

    /** Создать/обновить закладку. */
    @POST("createBookmark")
    suspend fun createBookmark(
        @Query("id") id: String,
        @Query("position") position: Long,
        @Query("comment") comment: String? = null,
    ): EmptyPayload

    /** Удалить закладку. */
    @POST("deleteBookmark")
    suspend fun deleteBookmark(
        @Query("id") id: String,
    ): EmptyPayload

    // ─── Play Queue ─────────────────────────────────────────────────────

    /** Сохранённая очередь воспроизведения. */
    @GET("getPlayQueue")
    suspend fun getPlayQueue(): PlayQueue

    /** Сохранить очередь воспроизведения. */
    @POST("savePlayQueue")
    suspend fun savePlayQueue(
        @Query("id") id: List<String>,
        @Query("current") current: String? = null,
        @Query("position") position: Long? = null,
    ): EmptyPayload

    // ─── Scanning ───────────────────────────────────────────────────────

    /** Статус сканирования библиотеки. */
    @GET("getScanStatus")
    suspend fun getScanStatus(): ScanStatus

    /** Запустить сканирование библиотеки. */
    @GET("startScan")
    suspend fun startScan(): ScanStatus
}

/** Пустой ответ (пустой корневой элемент). */
@kotlinx.serialization.Serializable
data class EmptyPayload(
    val dummy: Int = 0,
)

/** Ответ search2 (folder-based). §6.
 *  offset/totalHits — пагинация; match — generic-совпадения (Child). */
@kotlinx.serialization.Serializable
data class SearchResult2Payload(
    val offset: Int = 0,
    val totalHits: Int = 0,
    val artist: List<Artist> = emptyList(),
    val album: List<Child> = emptyList(),
    val song: List<Song> = emptyList(),
    val match: List<Child> = emptyList(),
)

/** Ответ getArtists (ID3). */
@kotlinx.serialization.Serializable
data class ArtistsPayload(
    val ignoredArticles: String = "",
    val index: List<ArtistIndex> = emptyList(),
)
