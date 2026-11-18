package ru.lazarus.subi.feature.favorites

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.data.prefs.SettingsStore
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import kotlinx.coroutines.flow.collectLatest
import ru.lazarus.subi.domain.model.DownloadedCollection
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.service.FavoriteCacheService
import ru.lazarus.subi.service.PlayerController
import ru.lazarus.subi.subsonic.Album
import ru.lazarus.subi.subsonic.Artist
import ru.lazarus.subi.subsonic.Playlist
import ru.lazarus.subi.subsonic.Song
import ru.lazarus.subi.subsonic.SubsonicException

/** Тег логов экрана избранного. */
private const val TAG = "SubiFavorites"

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
    val error: String? = null,
) {
    val isEmpty: Boolean
        get() = !loading && songs.isEmpty() && albums.isEmpty() &&
            artists.isEmpty() && playlists.isEmpty()
}

/**
 * ViewModel экрана «Избранное» — таб «Библиотека» (docs/PLAN.md Фаза 4).
 *
 * Читает `getStarred2`, умеет ставить/снимать «звезду» и запускать
 * воспроизведение понравившихся треков через [PlayerController].
 */
@HiltViewModel
class FavoritesViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clientFactory: SubsonicClientFactory,
    private val playerController: PlayerController,
    private val settingsStore: SettingsStore,
    private val musicCache: MusicCacheRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(FavoritesUiState())
    val state: StateFlow<FavoritesUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            musicCache.cachedTracks()
                .map { tracks -> tracks.map { it.id }.toSet() }
                .collectLatest { ids -> _state.update { it.copy(downloadedIds = ids) } }
        }
        viewModelScope.launch {
            musicCache.downloadedAlbums()
                .collectLatest { list -> _state.update { it.copy(downloadedAlbums = list) } }
        }
        viewModelScope.launch {
            musicCache.downloadedPlaylists()
                .collectLatest { list -> _state.update { it.copy(downloadedPlaylists = list) } }
        }
        refresh()
    }

    /** Переключить режим «только скачанное». */
    fun toggleOnlyDownloaded() = _state.update { it.copy(onlyDownloaded = !it.onlyDownloaded) }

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
                val playlists = runCatching { client.getPlaylists().playlist }
                    .getOrDefault(emptyList())
                _state.update {
                    it.copy(
                        loading = false,
                        songs = starred.song,
                        albums = starred.album,
                        artists = starred.artist,
                        playlists = playlists,
                        error = null,
                    )
                }

                // Авто-кэш избранного (настройка) — отдельный сервис с уведомлением
                if (settingsStore.settings.first().autoCacheFavorites) {
                    FavoriteCacheService.start(context)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SubsonicException) {
                Log.e(TAG, "Ошибка сервера: code=${e.code}, message=${e.message}")
                _state.update { it.copy(loading = false, error = e.message) }
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка сети: ${e.message}")
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    /** Воспроизвести понравившиеся треки, начиная с [startIndex]. */
    fun playSongs(startIndex: Int = 0) {
        val songs = _state.value.songs
        if (songs.isEmpty()) return
        playerController.play(songs.map { it.toPlaybackTrack() }, startIndex)
    }

    /** Воспроизвести понравившиеся треки с нажатого (works с фильтром «скачанное»). */
    fun playSong(song: Song) {
        val songs = _state.value.songs
        val index = songs.indexOfFirst { it.id == song.id }
        if (index >= 0) playSongs(index)
    }

    /** Перемешать и воспроизвести понравившиеся треки. */
    fun shuffleSongs() {
        val songs = _state.value.songs.shuffled()
        if (songs.isEmpty()) return
        playerController.play(songs.map { it.toPlaybackTrack() }, 0)
    }

    /**
     * Снять «звезду» у трека и обновить список локально — UI реагирует
     * мгновенно, сервер перечитаем при следующем refresh.
     */
    fun unstarSong(song: Song) = unstar(id = song.id) {
        _state.update { state -> state.copy(songs = state.songs.filterNot { it.id == song.id }) }
    }

    fun unstarAlbum(album: Album) = unstar(id = album.id) {
        _state.update { state -> state.copy(albums = state.albums.filterNot { it.id == album.id }) }
    }

    fun unstarArtist(artist: Artist) = unstar(id = artist.id) {
        _state.update { state -> state.copy(artists = state.artists.filterNot { it.id == artist.id }) }
    }

    /** Снять звезду у сущности; при успехе применить [onRemoved]. */
    private fun unstar(id: String, onRemoved: () -> Unit) {
        viewModelScope.launch {
            try {
                clientFactory.get()?.unstar(ids = listOf(id))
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
    fun coverArtUrl(coverArtId: String?, size: Int? = null): String? =
        clientFactory.coverArtUrl(coverArtId, size, signed = false)
}
