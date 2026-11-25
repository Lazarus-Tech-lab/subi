package ru.lazarus.subi.feature.album

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.data.image.CoverArtResolver
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.domain.repository.CatalogRepository
import ru.lazarus.subi.domain.repository.MediaAnnotationRepository
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.service.PlayerController
import ru.lazarus.subi.subsonic.Song
import javax.inject.Inject

data class AlbumUiState(
    val loading: Boolean = true,
    val name: String = "",
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val starred: Boolean = false,
    val songs: List<Song> = emptyList(),
    val error: String? = null,
)

/** Экран альбома: треки, «Играть» и «Перемешать» (docs/UX.md §3.1). */
@HiltViewModel
class AlbumViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val catalog: CatalogRepository,
    private val annotation: MediaAnnotationRepository,
    private val playerController: PlayerController,
    private val coverArtResolver: CoverArtResolver,
    private val musicCache: MusicCacheRepository,
) : ViewModel() {
    private val albumId: String = savedStateHandle["albumId"] ?: ""

    private val _state = MutableStateFlow(AlbumUiState())
    val state: StateFlow<AlbumUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                // Сначала сервер, при отсутствии сети — полные данные из кэша
                val album =
                    runCatching { catalog.getAlbum(albumId) }
                        .getOrNull()
                        ?: musicCache.cachedAlbum(albumId)
                        ?: error("Альбом недоступен: нет соединения и кэша")
                musicCache.saveAlbum(album)
                _state.update {
                    it.copy(
                        loading = false,
                        name = album.name,
                        artist = album.artist,
                        artistId = album.artistId,
                        coverArt = album.coverArt,
                        starred = album.starred != null,
                        songs = album.song,
                    )
                }
                viewModelScope.launch(Dispatchers.IO) {
                    coverArtResolver.ensure(album.coverArt)
                    album.song.forEach { coverArtResolver.ensure(it.coverArt) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun play(fromIndex: Int = 0) {
        val tracks = _state.value.songs.map { it.toPlaybackTrack() }
        if (tracks.isNotEmpty()) playerController.play(tracks, fromIndex)
    }

    fun shuffle() {
        val tracks =
            _state.value.songs
                .map { it.toPlaybackTrack() }
                .shuffled()
        if (tracks.isNotEmpty()) playerController.play(tracks)
    }

    fun toggleStar() {
        viewModelScope.launch {
            val starred = _state.value.starred
            runCatching {
                if (starred) {
                    annotation.unstar(albumIds = listOf(albumId))
                } else {
                    annotation.star(albumIds = listOf(albumId))
                }
            }.onSuccess {
                _state.update { it.copy(starred = !starred) }
            }.onFailure { android.util.Log.w("SubiAlbum", "star: ${it.message}") }
        }
    }

    fun coverArtUrl(
        id: String?,
        size: Int = 400,
    ): String? = coverArtResolver.model(id, size)
}
