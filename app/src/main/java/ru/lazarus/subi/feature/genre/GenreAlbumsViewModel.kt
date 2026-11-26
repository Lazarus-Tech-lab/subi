package ru.lazarus.subi.feature.genre

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.domain.model.Album
import ru.lazarus.subi.domain.repository.CatalogRepository
import javax.inject.Inject

/** Альбомы выбранного жанра (`getAlbumList2?type=byGenre`). */
data class GenreAlbumsUiState(
    val loading: Boolean = true,
    val albums: List<Album> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class GenreAlbumsViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val catalog: CatalogRepository,
) : ViewModel() {
    val genre: String = savedStateHandle["genre"] ?: ""

    private val _state = MutableStateFlow(GenreAlbumsUiState())
    val state: StateFlow<GenreAlbumsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (genre.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching {
                catalog.getAlbumList2(type = "byGenre", genre = genre, size = 100).album.map { dto ->
                    Album(
                        id = dto.id,
                        name = dto.name,
                        artist = dto.artist,
                        artistId = dto.artistId,
                        coverArt = dto.coverArt,
                        songCount = dto.songCount,
                        duration = dto.duration,
                        playCount = dto.playCount ?: 0,
                        year = dto.year,
                        genre = dto.genre,
                        starred = dto.starred,
                    )
                }
            }.onSuccess { albums ->
                _state.update { it.copy(loading = false, albums = albums) }
            }.onFailure { e ->
                Log.w("SubiGenres", "Альбомы жанра «$genre»: ${e.message}")
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }
}
