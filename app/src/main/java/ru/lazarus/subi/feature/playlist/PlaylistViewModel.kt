package ru.lazarus.subi.feature.playlist

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.data.image.CoverArtResolver
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.domain.repository.CatalogRepository
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.domain.repository.PlaylistRepository
import ru.lazarus.subi.service.FavoriteCacheService
import ru.lazarus.subi.service.PlayerController
import ru.lazarus.subi.subsonic.Child
import ru.lazarus.subi.subsonic.PlaylistWithSongs
import ru.lazarus.subi.subsonic.Song
import javax.inject.Inject

data class PlaylistUiState(
    val loading: Boolean = true,
    val name: String = "",
    val owner: String? = null,
    val coverArt: String? = null,
    val tracks: List<Child> = emptyList(),
    val error: String? = null,
    /** Операция редактирования/скачивания в процессе. */
    val busy: Boolean = false,
    val actionError: String? = null,
    /** Плейлист удалён — экран нужно закрыть. */
    val deleted: Boolean = false,
    /** Кандидаты для добавления (избранные треки). */
    val candidates: List<Song> = emptyList(),
    val candidatesLoading: Boolean = false,
)

/** Экран плейлиста (docs/UX.md §3.3): воспроизведение, редактирование, офлайн. */
@HiltViewModel
class PlaylistViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val playlists: PlaylistRepository,
    private val catalog: CatalogRepository,
    private val playerController: PlayerController,
    private val coverArtResolver: CoverArtResolver,
    private val musicCache: MusicCacheRepository,
) : ViewModel() {
    private val playlistId: String = savedStateHandle["playlistId"] ?: ""

    private val _state = MutableStateFlow(PlaylistUiState())
    val state: StateFlow<PlaylistUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                // Как у альбомов: сервер, при отсутствии сети — полные данные из кэша
                val playlist =
                    runCatching { playlists.getPlaylist(playlistId) }
                        .getOrNull()
                        ?: musicCache.cachedPlaylist(playlistId)
                        ?: error("Плейлист недоступен: нет соединения и кэша")
                musicCache.savePlaylist(playlist)
                _state.update {
                    it.copy(
                        loading = false,
                        name = playlist.name,
                        owner = playlist.owner,
                        coverArt = playlist.coverArt,
                        tracks = playlist.entry,
                    )
                }
                viewModelScope.launch(Dispatchers.IO) {
                    coverArtResolver.ensure(playlist.coverArt)
                    playlist.entry.forEach { coverArtResolver.ensure(it.coverArt) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun play(fromIndex: Int = 0) {
        val tracks = _state.value.tracks.map { it.toPlaybackTrack() }
        if (tracks.isNotEmpty()) playerController.play(tracks, fromIndex)
    }

    fun shuffle() {
        val tracks =
            _state.value.tracks
                .map { it.toPlaybackTrack() }
                .shuffled()
        if (tracks.isNotEmpty()) playerController.play(tracks)
    }

    /** Скачать все треки плейлиста и сохранить его данные для офлайн-открытия. */
    fun download() = FavoriteCacheService.startPlaylist(context, playlistId)

    fun clearActionError() = _state.update { it.copy(actionError = null) }

    /** Переименовать плейлист на сервере. */
    fun rename(newName: String) = edit {
        val name = newName.trim()
        if (name.isEmpty()) error("Введите название")
        playlists.updatePlaylist(playlistId, name = name)
        _state.update { it.copy(name = name) }
        refreshCache()
    }

    /** Удалить трек по позиции в плейлисте. */
    fun removeTrack(index: Int) = edit {
        playlists.updatePlaylist(playlistId, songIndicesToRemove = listOf(index))
        _state.update { state -> state.copy(tracks = state.tracks.filterIndexed { i, _ -> i != index }) }
        refreshCache()
    }

    /** Добавить выбранные треки (из избранного) в конец плейлиста. */
    fun addTracks(ids: List<String>) = edit {
        if (ids.isEmpty()) return@edit
        playlists.updatePlaylist(playlistId, songIdsToAdd = ids)
        val updated = refreshCache()
        if (updated != null) _state.update { it.copy(tracks = updated.entry) }
    }

    /** Загрузить список треков, которые можно добавить (избранные). */
    fun loadCandidates() {
        if (_state.value.candidatesLoading || _state.value.candidates.isNotEmpty()) return
        _state.update { it.copy(candidatesLoading = true) }
        viewModelScope.launch {
            runCatching {
                catalog
                    .getStarred2()
                    .song
                    .filterNot { candidate -> _state.value.tracks.any { it.id == candidate.id } }
            }.onSuccess { songs ->
                _state.update { it.copy(candidates = songs, candidatesLoading = false) }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        candidatesLoading = false,
                        actionError = error.message ?: "Не удалось загрузить треки",
                    )
                }
            }
        }
    }

    /** Удалить плейлист: сначала на сервере, потом локальный кэш. */
    fun delete() = edit {
        playlists.deletePlaylist(playlistId)
        musicCache.deletePlaylistCache(playlistId)
        musicCache.removeCollection(playlistId)
        _state.update { it.copy(deleted = true) }
    }

    /** Общая обёртка для операций редактирования. */
    private inline fun edit(crossinline block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, actionError = null) }
            runCatching { block() }
                .onFailure { error ->
                    _state.update {
                        it.copy(actionError = error.message ?: "Операция не выполнена")
                    }
                }
            _state.update { it.copy(busy = false) }
        }
    }

    /** Обновить сохранённые данные плейлиста после изменений на сервере. */
    private suspend fun refreshCache(): PlaylistWithSongs? = runCatching {
        playlists.getPlaylist(playlistId).also { musicCache.savePlaylist(it) }
    }.getOrNull()

    fun coverArtUrl(
        id: String?,
        size: Int = 400,
    ): String? = coverArtResolver.model(id, size)
}
