package ru.lazarus.subi.feature.favorites

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.data.image.CoverArtResolver
import ru.lazarus.subi.data.image.CoverCache
import ru.lazarus.subi.data.prefs.SettingsStore
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.model.DownloadedCollection
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.service.FavoriteCacheScheduler
import ru.lazarus.subi.service.FavoriteCacheService
import ru.lazarus.subi.service.PlayerController
import ru.lazarus.subi.subsonic.Album
import ru.lazarus.subi.subsonic.Artist
import ru.lazarus.subi.subsonic.Playlist
import ru.lazarus.subi.subsonic.Song
import ru.lazarus.subi.subsonic.SubsonicException
import javax.inject.Inject

/** Тег логов экрана избранного. */
private const val TAG = "SubiFavorites"

/** Сколько понравившихся треков показываем за раз ( docs/UX.md §5 ). */
private const val FAVORITES_PAGE_SIZE = 30

/**
 * Состояние экрана «Избранное» (docs/UX.md §5).
 *
 * @param songs понравившиеся треки (`getStarred2`)
 * @param albums понравившиеся альбомы
 * @param artists понравившиеся артисты
 */
data class FavoritesUiState(
    val loading: Boolean = true,
    val songs: List<Song> = emptyList(),
    /** Треки из локального кэша — доступны и без сети. */
    val cachedSongs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    /** Плейлисты сервера (для верхней подкатегории «Плейлисты»). */
    val playlists: List<Playlist> = emptyList(),
    /** id скачанных треков. */
    val downloadedIds: Set<String> = emptySet(),
    /** Скачанные альбомы и плейлисты. */
    val downloadedAlbums: List<DownloadedCollection> = emptyList(),
    val downloadedPlaylists: List<DownloadedCollection> = emptyList(),
    /** Показывать только скачанное. */
    val onlyDownloaded: Boolean = false,
    /** Есть ещё треки, которые подгрузятся при прокрутке к концу списка. */
    val hasMoreSongs: Boolean = false,
    val error: String? = null,
) {
    /** В офлайне и в режиме «только скачанное» берём треки из кэша, а не с сервера. */
    val visibleSongs: List<Song>
        get() = if (onlyDownloaded || error != null) cachedSongs else songs

    val hasCachedContent: Boolean
        get() =
            cachedSongs.isNotEmpty() || downloadedAlbums.isNotEmpty() ||
                downloadedPlaylists.isNotEmpty()

    val isEmpty: Boolean
        get() =
            !loading && songs.isEmpty() && albums.isEmpty() &&
                artists.isEmpty() && playlists.isEmpty() && !hasCachedContent
}

/** Запись кэша → строка списка избранного (без обращения к серверу). */
private fun ru.lazarus.subi.domain.model.PlaybackTrack.toSong() = Song(
    id = id,
    title = title,
    album = album,
    artist = artist,
    coverArt = coverArt,
    duration = durationSec,
)

/**
 * ViewModel экрана «Избранное» — таб «Библиотека» (docs/PLAN.md Фаза 4).
 *
 * Читает `getStarred2`, умеет ставить/снимать «звезду» и запускать
 * воспроизведение понравившихся треков через [PlayerController].
 */
@HiltViewModel
class FavoritesViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val clientFactory: SubsonicClientFactory,
    private val playerController: PlayerController,
    private val settingsStore: SettingsStore,
    private val musicCache: MusicCacheRepository,
    private val coverCache: CoverCache,
    private val coverArtResolver: CoverArtResolver,
    private val cacheScheduler: FavoriteCacheScheduler,
) : ViewModel() {
    private val _state = MutableStateFlow(FavoritesUiState())
    val state: StateFlow<FavoritesUiState> = _state.asStateFlow()

    /** Полный список с сервера и число уже показанных треков (пагинация). */
    private var allSongs: List<Song> = emptyList()
    private var visibleSongs: Int = FAVORITES_PAGE_SIZE

    init {
        viewModelScope.launch {
            musicCache
                .cachedTracks()
                .map { tracks -> tracks.map { it.id }.toSet() }
                .collectLatest { ids -> _state.update { it.copy(downloadedIds = ids) } }
        }
        viewModelScope.launch {
            musicCache
                .cachedTracks()
                // В офлайне показываем только треки, лайкнутые отдельно —
                // треки из кэша альбома в избранном быть не должны
                .map { tracks -> tracks.filter { it.starred }.map { it.toSong() } }
                .collectLatest { tracks -> _state.update { it.copy(cachedSongs = tracks) } }
        }
        viewModelScope.launch {
            musicCache
                .downloadedAlbums()
                .collectLatest { list -> _state.update { it.copy(downloadedAlbums = list) } }
        }
        viewModelScope.launch {
            musicCache
                .downloadedPlaylists()
                .collectLatest { list -> _state.update { it.copy(downloadedPlaylists = list) } }
        }
        refresh()
    }

    /** Переключить режим «только скачанное». */
    fun toggleOnlyDownloaded() = _state.update { it.copy(onlyDownloaded = !it.onlyDownloaded) }

    /** Создать пустой плейлист и вернуть его id для перехода. */
    suspend fun createPlaylist(name: String): String? {
        val trimmed = name.trim().ifEmpty { return null }
        val client = clientFactory.get() ?: return null
        val playlist = runCatching { client.createPlaylist(name = trimmed) }.getOrNull() ?: return null
        refresh()
        return playlist.id
    }

    /** Перечитать избранное с сервера (pull-to-refresh / повтор). */
    fun refresh() {
        _state.update { it.copy(loading = true, error = null) }

        viewModelScope.launch {
            val client = clientFactory.get()
            if (client == null) {
                _state.update { it.copy(loading = false, error = "Сессия не найдена") }
                return@launch
            }
            try {
                val starred = client.getStarred2()
                // Плейлисты — отдельный запрос (getStarred2 их не возвращает)
                val playlists =
                    runCatching { client.getPlaylists().playlist }
                        .getOrDefault(emptyList())
                // Синхронизируем признак лайка у кэша: треки альбомов,
                // которые не лайкнуты отдельно, из офлайн-избранного уйдут
                musicCache.updateStarredIds(starred.song.map { it.id }.toSet())
                allSongs = starred.song
                visibleSongs = FAVORITES_PAGE_SIZE
                _state.update {
                    it.copy(
                        loading = false,
                        songs = allSongs.take(visibleSongs),
                        albums = starred.album,
                        artists = starred.artist,
                        playlists = playlists,
                        hasMoreSongs = allSongs.size > visibleSongs,
                        error = null,
                    )
                }

                // Авто-кэш (настройки): тихая фоновая сверка — сервис
                // запустится только если есть нескачанные треки, уведомления
                // «кэш уже есть» при каждом входе не будет
                val settings = settingsStore.settings.first()
                cacheScheduler.startIfNeeded(starred.song)
                if (settings.autoCacheFavoriteAlbums) {
                    // Альбомы кэшируются целиком: и треки, и сама коллекция.
                    // Тихо — итоговое уведомление «Уже скачано» не показываем
                    starred.album.forEach {
                        FavoriteCacheService.startAlbum(context, it.id, silent = true)
                    }
                }

                // Дозагружаем обложки для треков, скачанных до появления
                // локального кэша обложек (ensure сама пропустит существующие)
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching {
                        musicCache.cachedTracks().first().forEach { track ->
                            coverCache.ensure(track.coverArt, 300)
                        }
                        (
                            starred.album.map { it.coverArt } +
                                starred.artist.map { it.coverArt } +
                                starred.song.map { it.coverArt }
                            ).distinct()
                            .forEach { coverArtResolver.ensure(it) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SubsonicException) {
                Log.e(TAG, "Ошибка сервера: code=${e.code}, message=${e.message}")
                _state.update { it.copy(loading = false, error = e.message, hasMoreSongs = false) }
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка сети: ${e.message}")
                _state.update { it.copy(loading = false, error = e.message, hasMoreSongs = false) }
            }
        }
    }

    /** Подгрузить следующую страницу треков при прокрутке к концу списка. */
    fun loadMore() {
        if (visibleSongs >= allSongs.size) return
        visibleSongs = (visibleSongs + FAVORITES_PAGE_SIZE).coerceAtMost(allSongs.size)
        _state.update {
            it.copy(
                songs = allSongs.take(visibleSongs),
                hasMoreSongs = allSongs.size > visibleSongs,
            )
        }
    }

    /** Воспроизвести понравившиеся треки, начиная с [startIndex]. */
    fun playSongs(startIndex: Int = 0) {
        val songs = _state.value.visibleSongs
        if (songs.isEmpty()) return
        playerController.play(songs.map { it.toPlaybackTrack() }, startIndex)
    }

    /** Воспроизвести понравившиеся треки с нажатого (works с фильтром «скачанное»). */
    fun playSong(song: Song) {
        val songs = _state.value.visibleSongs
        val index = songs.indexOfFirst { it.id == song.id }
        if (index >= 0) playSongs(index)
    }

    /** Перемешать и воспроизвести понравившиеся треки. */
    fun shuffleSongs() {
        val songs = _state.value.visibleSongs.shuffled()
        if (songs.isEmpty()) return
        playerController.play(songs.map { it.toPlaybackTrack() }, 0)
    }

    /**
     * Снять «звезду» у трека и обновить список локально — UI реагирует
     * мгновенно, сервер перечитаем при следующем refresh.
     */
    fun unstarSong(song: Song) = unstar(id = song.id, isTrack = true) {
        allSongs = allSongs.filterNot { it.id == song.id }
        visibleSongs = visibleSongs.coerceAtMost(allSongs.size)
        _state.update { state ->
            state.copy(
                songs = allSongs.take(visibleSongs),
                hasMoreSongs = allSongs.size > visibleSongs,
            )
        }
    }

    fun unstarAlbum(album: Album) = unstar(id = album.id) {
        _state.update { state -> state.copy(albums = state.albums.filterNot { it.id == album.id }) }
    }

    fun unstarArtist(artist: Artist) = unstar(id = artist.id) {
        _state.update { state -> state.copy(artists = state.artists.filterNot { it.id == artist.id }) }
    }

    /** Снять звезду у сущности; при успехе применить [onRemoved]. */
    private fun unstar(
        id: String,
        isTrack: Boolean = false,
        onRemoved: () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                clientFactory.get()?.unstar(ids = listOf(id))
                if (isTrack) musicCache.setTrackStarred(id, false)
                onRemoved()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Не удалось снять звезду: ${e.message}")
            }
        }
    }

    /**
     * URL обложки для Coil — без авторизации: стабильный кэш-ключ,
     * подпись добавляет `SubsonicCoverArtFetcher` при загрузке.
     *
     * @return `null`, если обложки нет или сессии нет — UI покажет фолбэк.
     */
    fun coverArtUrl(
        coverArtId: String?,
        size: Int? = null,
    ): String? = clientFactory.coverArtUrl(coverArtId, size, signed = false)

    /**
     * Обложка для уже скачанного трека/альбома берём с диска — иначе в офлайне
     * картинка не загрузится. Если локальной копии нет, фолбэк на сервер.
     */
    fun cachedArtworkUrl(
        coverArtId: String?,
        size: Int = 300,
    ): String? = coverArtResolver.model(coverArtId, size)
}
