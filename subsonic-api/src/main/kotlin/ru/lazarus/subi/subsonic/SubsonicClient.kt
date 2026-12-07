package ru.lazarus.subi.subsonic

import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.create
import java.net.URLEncoder
import java.security.SecureRandom

/**
 * Клиент Subsonic REST API.
 *
 * Создает Retrofit-клиент с авторизацией, парсит ответы, обрабатывает ошибки.
 * Все методы — чистый JVM, без Android-зависимостей.
 *
 * Пример:
 * ```kotlin
 * val client = SubsonicClient(
 *     baseUrl = "http://localhost:4040",
 *     user = "joe",
 *     password = "sesame",
 *     clientName = "subi",
 * )
 * val ping = client.ping()
 * ```
 */
class SubsonicClient(
    private val baseUrl: String,
    private val user: String,
    private val password: String,
    private val clientName: String = AuthSigner.CLIENT_NAME,
    private val apiVersion: String = AuthSigner.API_VERSION,
    private val json: Json = defaultJson,
    private val httpClient: OkHttpClient = defaultHttpClient,
    /** Кэш JSON-ответов каталога; в приложении поставляется Hilt'ом. */
    private val responseCache: SubsonicResponseCache? = null,
) {
    val api: SubsonicApi by lazy {
        Retrofit
            .Builder()
            .baseUrl(baseUrl.trimEnd('/') + "/rest/")
            .client(
                httpClient
                    .newBuilder()
                    .addInterceptor(AuthInterceptor(user, password))
                    .apply { responseCache?.let { addInterceptor(ApiCacheInterceptor(it)) } }
                    .build(),
            ).addConverterFactory(SubsonicConverterFactory.create(json))
            .build()
            .create(SubsonicApi::class.java)
    }

    // ─── System ─────────────────────────────────────────────────────────

    /** Проверка учётных данных и версии сервера. */
    suspend fun ping(): PingPayload = api.ping()

    /** Информация о лицензии. */
    suspend fun getLicense(): License = api.getLicense()

    // ─── Browsing ───────────────────────────────────────────────────────

    /** Список музыкальных папок. */
    suspend fun getMusicFolders(): MusicFoldersPayload = api.getMusicFolders()

    /** Индексированная структура артистов (folder-based). */
    suspend fun getIndexes(
        musicFolderId: String? = null,
        ifModifiedSince: Long? = null,
    ): IndexesPayload = api.getIndexes(musicFolderId, ifModifiedSince)

    /** Файлы в директории. */
    suspend fun getMusicDirectory(id: String): Directory = api.getMusicDirectory(id)

    /** Список жанров. */
    suspend fun getGenres(): GenresPayload = api.getGenres()

    /** Артисты (ID3). */
    suspend fun getArtists(musicFolderId: String? = null): ArtistsPayload = api.getArtists(musicFolderId)

    /** Детали артиста с альбомами (ID3). */
    suspend fun getArtist(id: String): ArtistWithAlbums = api.getArtist(id)

    /** Детали альбома с песнями (ID3). */
    suspend fun getAlbum(id: String): AlbumWithSongs = api.getAlbum(id)

    /** Детали конкретной песни. */
    suspend fun getSong(id: String): Song = api.getSong(id)

    /** Все видео-файлы. */
    suspend fun getVideos(): VideosPayload = api.getVideos()

    /** Детали видео. */
    suspend fun getVideoInfo(id: String): VideoInfoPayload = api.getVideoInfo(id)

    /** Био артиста, похожие артисты. */
    suspend fun getArtistInfo(
        id: String,
        count: Int? = null,
        includeNotPresent: Boolean? = null,
    ): ArtistInfoPayload = api.getArtistInfo(id, count, includeNotPresent)

    /** getArtistInfo, ID3-based. */
    suspend fun getArtistInfo2(
        id: String,
        count: Int? = null,
        includeNotPresent: Boolean? = null,
    ): ArtistInfo2Payload = api.getArtistInfo2(id, count, includeNotPresent)

    /** Заметки об альбоме. */
    suspend fun getAlbumInfo(id: String): AlbumInfoPayload = api.getAlbumInfo(id)

    /** getAlbumInfo, ID3-based. */
    suspend fun getAlbumInfo2(id: String): AlbumInfoPayload = api.getAlbumInfo2(id)

    /** Случайные песни артиста и похожих. */
    suspend fun getSimilarSongs(
        id: String,
        count: Int? = null,
    ): SimilarSongsPayload = api.getSimilarSongs(id, count)

    /** getSimilarSongs, ID3-based. */
    suspend fun getSimilarSongs2(
        id: String,
        count: Int? = null,
    ): SimilarSongsPayload = api.getSimilarSongs2(id, count)

    /** Топ-песни артиста. */
    suspend fun getTopSongs(
        artist: String,
        count: Int? = null,
    ): TopSongsPayload = api.getTopSongs(artist, count)

    // ─── Album/Song Lists ───────────────────────────────────────────────

    /** Список альбомов (folder-based). */
    suspend fun getAlbumList(
        type: String,
        size: Int? = null,
        offset: Int? = null,
        fromYear: Int? = null,
        toYear: Int? = null,
        genre: String? = null,
        musicFolderId: String? = null,
    ): AlbumListPayload = api.getAlbumList(type, size, offset, fromYear, toYear, genre, musicFolderId)

    /** Список альбомов (ID3). */
    suspend fun getAlbumList2(
        type: String,
        size: Int? = null,
        offset: Int? = null,
        fromYear: Int? = null,
        toYear: Int? = null,
        genre: String? = null,
        musicFolderId: String? = null,
    ): AlbumList2Payload = api.getAlbumList2(type, size, offset, fromYear, toYear, genre, musicFolderId)

    /** Случайные песни. */
    suspend fun getRandomSongs(
        size: Int? = null,
        genre: String? = null,
        fromYear: Int? = null,
        toYear: Int? = null,
        musicFolderId: String? = null,
    ): RandomSongsPayload = api.getRandomSongs(size, genre, fromYear, toYear, musicFolderId)

    /** Песни по жанру. */
    suspend fun getSongsByGenre(
        genre: String,
        count: Int? = null,
        offset: Int? = null,
        musicFolderId: String? = null,
    ): SongsByGenrePayload = api.getSongsByGenre(genre, count, offset, musicFolderId)

    /** Что играют сейчас. */
    suspend fun getNowPlaying(): NowPlayingPayload = api.getNowPlaying()

    /** Звёздочки (folder-based). */
    suspend fun getStarred(musicFolderId: String? = null): StarredPayload = api.getStarred(musicFolderId)

    /** Звёздочки (ID3). */
    suspend fun getStarred2(musicFolderId: String? = null): Starred2Payload = api.getStarred2(musicFolderId)

    // ─── Searching ──────────────────────────────────────────────────────

    /** Поиск (folder-based). */
    suspend fun search2(
        query: String,
        artistCount: Int? = null,
        artistOffset: Int? = null,
        albumCount: Int? = null,
        albumOffset: Int? = null,
        songCount: Int? = null,
        songOffset: Int? = null,
        musicFolderId: String? = null,
    ): SearchResult2Payload = api.search2(
        query,
        artistCount,
        artistOffset,
        albumCount,
        albumOffset,
        songCount,
        songOffset,
        musicFolderId,
    )

    /** Поиск (ID3). */
    suspend fun search3(
        query: String,
        artistCount: Int? = null,
        artistOffset: Int? = null,
        albumCount: Int? = null,
        albumOffset: Int? = null,
        songCount: Int? = null,
        songOffset: Int? = null,
        musicFolderId: String? = null,
    ): SearchResult3Payload = api.search3(
        query,
        artistCount,
        artistOffset,
        albumCount,
        albumOffset,
        songCount,
        songOffset,
        musicFolderId,
    )

    // ─── Playlists ──────────────────────────────────────────────────────

    /** Плейлисты. */
    suspend fun getPlaylists(username: String? = null): PlaylistsPayload = api.getPlaylists(username)

    /** Плейлист с песнями. */
    suspend fun getPlaylist(id: String): PlaylistWithSongs = api.getPlaylist(id)

    /** Создать или обновить плейлист. */
    suspend fun createPlaylist(
        playlistId: String? = null,
        name: String? = null,
        songIds: List<String>? = null,
    ): PlaylistWithSongs = writeAndInvalidate { api.createPlaylist(playlistId, name, songIds) }

    /** Обновить плейлист. */
    suspend fun updatePlaylist(
        playlistId: String,
        name: String? = null,
        comment: String? = null,
        public: Boolean? = null,
        songIdsToAdd: List<String>? = null,
        songIndicesToRemove: List<Int>? = null,
    ): EmptyPayload = writeAndInvalidate {
        api.updatePlaylist(
            playlistId,
            name,
            comment,
            public,
            songIdsToAdd,
            songIndicesToRemove,
        )
    }

    /** Удалить плейлист. */
    suspend fun deletePlaylist(id: String): EmptyPayload = writeAndInvalidate { api.deletePlaylist(id) }

    // ─── Media Retrieval ────────────────────────────────────────────────

    /** Потоковая передача (binary). */
    suspend fun stream(
        id: String,
        maxBitRate: Int? = null,
        format: String? = null,
        timeOffset: Int? = null,
        size: String? = null,
        estimateContentLength: Boolean? = null,
        converted: Boolean? = null,
    ): ResponseBody = api.stream(
        id,
        maxBitRate,
        format,
        timeOffset,
        size,
        estimateContentLength,
        converted,
    )

    /** Оригинальный файл (binary). */
    suspend fun download(id: String): ResponseBody = api.download(id)

    /** HLS-плейлист (binary). */
    suspend fun hls(
        id: String,
        bitRates: List<String>? = null,
        audioTrack: String? = null,
    ): ResponseBody = api.hls(id, bitRates, audioTrack)

    /** Субтитры (binary). */
    suspend fun getCaptions(
        id: String,
        format: String? = null,
    ): ResponseBody = api.getCaptions(id, format)

    /** Обложка (binary). */
    suspend fun getCoverArt(
        id: String,
        size: Int? = null,
    ): ResponseBody = api.getCoverArt(id, size)

    /**
     * URL обложки (`getCoverArt`) с авторизацией.
     *
     * `coverArtId` — значение атрибута `coverArt` сущности (не её `id`);
     * для binary-метода `f=json` не передаём (см. docs/subsonic-api.md §2, §8).
     *
     * `signed = false` отдаёт URL без `u`/`t`/`s`: он стабилен между сессиями
     * и годится как ключ кэша Coil; авторизацию в этом случае добавляет
     * `SubsonicCoverArtFetcher` при загрузке.
     *
     * @return Полный URL `.../rest/getCoverArt?id=...&size=...` или `null`,
     *  если `coverArtId` пуст.
     */
    fun coverArtUrl(
        coverArtId: String?,
        size: Int? = null,
        signed: Boolean = true,
    ): String? {
        if (coverArtId.isNullOrBlank()) return null
        val params = mutableListOf<Pair<String, String>>("id" to coverArtId)
        if (size != null) params.add("size" to size.toString())
        return url("getCoverArt", params, json = false, signed = signed)
    }

    /** Текст песни. */
    suspend fun getLyrics(
        artist: String? = null,
        title: String? = null,
    ): LyricsPayload = api.getLyrics(artist, title)

    /** Текст песни по id трека (OpenSubsonic) — предпочтительный вариант. */
    suspend fun getLyricsBySongId(id: String): LyricsListPayload = api.getLyricsBySongId(id)

    /** Аватар (binary). */
    suspend fun getAvatar(username: String): ResponseBody = api.getAvatar(username)

    // ─── Annotation ─────────────────────────────────────────────────────

    /** Поставить звёздочку. */
    suspend fun star(
        ids: List<String>? = null,
        albumIds: List<String>? = null,
        artistIds: List<String>? = null,
    ): EmptyPayload = writeAndInvalidate { api.star(ids, albumIds, artistIds) }

    /** Убрать звёздочку. */
    suspend fun unstar(
        ids: List<String>? = null,
        albumIds: List<String>? = null,
        artistIds: List<String>? = null,
    ): EmptyPayload = writeAndInvalidate { api.unstar(ids, albumIds, artistIds) }

    /** Оценить. */
    suspend fun setRating(
        id: String,
        rating: Int,
    ): EmptyPayload = writeAndInvalidate { api.setRating(id, rating) }

    /** Scrobble. */
    suspend fun scrobble(
        ids: List<String>,
        times: List<Long>? = null,
        submission: Boolean? = null,
    ): EmptyPayload = api.scrobble(ids, times, submission)

    // ─── Sharing ────────────────────────────────────────────────────────

    /** Публичные ссылки. */
    suspend fun getShares(): SharesPayload = api.getShares()

    /** Создать ссылку. */
    suspend fun createShare(
        ids: List<String>,
        description: String? = null,
        expires: Long? = null,
    ): SharesPayload = api.createShare(ids, description, expires)

    /** Обновить ссылку. */
    suspend fun updateShare(
        id: String,
        description: String? = null,
        expires: Long? = null,
    ): EmptyPayload = api.updateShare(id, description, expires)

    /** Удалить ссылку. */
    suspend fun deleteShare(id: String): EmptyPayload = api.deleteShare(id)

    // ─── Podcasts ───────────────────────────────────────────────────────

    /** Подкаст-каналы. */
    suspend fun getPodcasts(
        includeEpisodes: Boolean? = null,
        id: String? = null,
    ): PodcastsPayload = api.getPodcasts(includeEpisodes, id)

    /** Последние эпизоды. */
    suspend fun getNewestPodcasts(count: Int? = null): NewestPodcastsPayload = api.getNewestPodcasts(count)

    /** Обновить каналы. */
    suspend fun refreshPodcasts(): EmptyPayload = api.refreshPodcasts()

    /** Создать канал. */
    suspend fun createPodcastChannel(url: String): EmptyPayload = api.createPodcastChannel(url)

    /** Удалить канал. */
    suspend fun deletePodcastChannel(id: String): EmptyPayload = api.deletePodcastChannel(id)

    /** Удалить эпизод. */
    suspend fun deletePodcastEpisode(id: String): EmptyPayload = api.deletePodcastEpisode(id)

    /** Скачать эпизод (binary). */
    suspend fun downloadPodcastEpisode(id: String): ResponseBody = api.downloadPodcastEpisode(id)

    // ─── Jukebox ────────────────────────────────────────────────────────

    /** Управление джукбоксом. */
    suspend fun jukeboxControl(
        action: String,
        index: Int? = null,
        offset: Int? = null,
        songIds: List<String>? = null,
        gain: Float? = null,
    ): Any = api.jukeboxControl(action, index, offset, songIds, gain)

    // ─── Internet Radio ─────────────────────────────────────────────────

    /** Радиостанции. */
    suspend fun getInternetRadioStations(): InternetRadioStationsPayload = api.getInternetRadioStations()

    /** Создать станцию. */
    suspend fun createInternetRadioStation(
        streamUrl: String,
        name: String,
        homepageUrl: String? = null,
    ): EmptyPayload = api.createInternetRadioStation(streamUrl, name, homepageUrl)

    /** Обновить станцию. */
    suspend fun updateInternetRadioStation(
        id: String,
        streamUrl: String,
        name: String,
        homepageUrl: String? = null,
    ): EmptyPayload = api.updateInternetRadioStation(id, streamUrl, name, homepageUrl)

    /** Удалить станцию. */
    suspend fun deleteInternetRadioStation(id: String): EmptyPayload = api.deleteInternetRadioStation(id)

    // ─── Chat ───────────────────────────────────────────────────────────

    /** Сообщения чата. */
    suspend fun getChatMessages(since: Long? = null): ChatMessagesPayload = api.getChatMessages(since)

    /** Отправить сообщение. */
    suspend fun addChatMessage(message: String): EmptyPayload = api.addChatMessage(message)

    // ─── Users ──────────────────────────────────────────────────────────

    /** Данные пользователя. */
    suspend fun getUser(username: String): User = api.getUser(username)

    /** Все пользователи (admin). */
    suspend fun getUsers(): UsersPayload = api.getUsers()

    /** Создать пользователя (admin). */
    suspend fun createUser(
        username: String,
        password: String,
        email: String,
        ldapAuthenticated: Boolean? = null,
        adminRole: Boolean? = null,
        settingsRole: Boolean? = null,
        streamRole: Boolean? = null,
        jukeboxRole: Boolean? = null,
        downloadRole: Boolean? = null,
        uploadRole: Boolean? = null,
        coverArtRole: Boolean? = null,
        commentRole: Boolean? = null,
        podcastRole: Boolean? = null,
        shareRole: Boolean? = null,
        videoConversionRole: Boolean? = null,
        musicFolderIds: List<String>? = null,
    ): EmptyPayload = api.createUser(
        username,
        password,
        email,
        ldapAuthenticated,
        adminRole,
        settingsRole,
        streamRole,
        jukeboxRole,
        downloadRole,
        uploadRole,
        coverArtRole,
        commentRole,
        podcastRole,
        shareRole,
        videoConversionRole,
        musicFolderIds,
    )

    /** Обновить пользователя (admin). */
    suspend fun updateUser(
        username: String,
        password: String? = null,
        email: String? = null,
        ldapAuthenticated: Boolean? = null,
        adminRole: Boolean? = null,
        settingsRole: Boolean? = null,
        streamRole: Boolean? = null,
        jukeboxRole: Boolean? = null,
        downloadRole: Boolean? = null,
        uploadRole: Boolean? = null,
        coverArtRole: Boolean? = null,
        commentRole: Boolean? = null,
        podcastRole: Boolean? = null,
        shareRole: Boolean? = null,
        videoConversionRole: Boolean? = null,
        musicFolderIds: List<String>? = null,
        maxBitRate: Int? = null,
    ): EmptyPayload = api.updateUser(
        username,
        password,
        email,
        ldapAuthenticated,
        adminRole,
        settingsRole,
        streamRole,
        jukeboxRole,
        downloadRole,
        uploadRole,
        coverArtRole,
        commentRole,
        podcastRole,
        shareRole,
        videoConversionRole,
        musicFolderIds,
        maxBitRate,
    )

    /** Удалить пользователя (admin). */
    suspend fun deleteUser(username: String): EmptyPayload = api.deleteUser(username)

    /** Сменить пароль. */
    suspend fun changePassword(
        username: String,
        password: String,
    ): EmptyPayload = api.changePassword(username, password)

    // ─── Bookmarks ──────────────────────────────────────────────────────

    /** Закладки. */
    suspend fun getBookmarks(): BookmarksPayload = api.getBookmarks()

    /** Создать закладку. */
    suspend fun createBookmark(
        id: String,
        position: Long,
        comment: String? = null,
    ): EmptyPayload = api.createBookmark(id, position, comment)

    /** Удалить закладку. */
    suspend fun deleteBookmark(id: String): EmptyPayload = api.deleteBookmark(id)

    // ─── Play Queue ─────────────────────────────────────────────────────

    /** Очередь воспроизведения. */
    suspend fun getPlayQueue(): PlayQueue = api.getPlayQueue()

    /** Сохранить очередь. */
    suspend fun savePlayQueue(
        ids: List<String>,
        current: String? = null,
        position: Long? = null,
    ): EmptyPayload = api.savePlayQueue(ids, current, position)

    // ─── Scanning ───────────────────────────────────────────────────────

    /** Статус сканирования. */
    suspend fun getScanStatus(): ScanStatus = api.getScanStatus()

    /** Запустить сканирование. */
    suspend fun startScan(): ScanStatus = api.startScan()

    // ─── URL Generation ─────────────────────────────────────────────────

    /**
     * Сгенерировать URL для запроса (для встраивания в плеер).
     * Без `f=json` — бинарные методы возвращают rawData.
     *
     * `signed = false` опускает `u`/`t`/`s` — так получается стабильный ключ
     * кэша (одноразовая подпись меняется каждый раз и сбивала бы кэш).
     * Подпись на такой URL накладывает загрузчик (`SubsonicCoverArtFetcher`).
     */
    fun url(
        method: String,
        params: List<Pair<String, String>> = emptyList(),
        json: Boolean = true,
        signed: Boolean = true,
    ): String {
        val salt = if (signed) AuthSigner.newSalt() else ""
        val all =
            buildList {
                if (signed) {
                    add("u" to user)
                    add("t" to AuthSigner.token(password, salt))
                    add("s" to salt)
                }
                add("v" to apiVersion)
                add("c" to clientName)
                if (json) add("f" to "json")
                addAll(params)
            }
        return baseUrl.trimEnd('/') + "/rest/$method?" +
            all.joinToString("&") { "${enc(it.first)}=${enc(it.second)}" }
    }

    private fun enc(s: String) = URLEncoder.encode(s, Charsets.UTF_8)

    /**
     * После успешной мутации кэш каталога обязательно сбрасываем: иначе
     * `getStarred2`/`getAlbum` продолжат отдавать состояние до изменения.
     */
    private suspend fun <T> writeAndInvalidate(block: suspend () -> T): T {
        val result = block()
        responseCache?.invalidate()
        return result
    }

    companion object {
        private val defaultJson =
            Json {
                ignoreUnknownKeys = true
                coerceInputValues = true
                explicitNulls = false
            }

        private val defaultHttpClient = OkHttpClient()
    }
}
