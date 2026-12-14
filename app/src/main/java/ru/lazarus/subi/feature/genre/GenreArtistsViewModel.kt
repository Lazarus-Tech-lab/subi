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
import ru.lazarus.subi.data.image.CoverArtResolver
import ru.lazarus.subi.domain.model.Album
import ru.lazarus.subi.domain.repository.CatalogRepository
import javax.inject.Inject

/** Исполнители выбранного жанра (по альбомам жанра). */
data class GenreArtistsUiState(
    val loading: Boolean = true,
    val artists: List<GenreArtist> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class GenreArtistsViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val catalog: CatalogRepository,
    private val coverArtResolver: CoverArtResolver,
) : ViewModel() {
    val genre: String = savedStateHandle["genre"] ?: ""

    private val _state = MutableStateFlow(GenreArtistsUiState())
    val state: StateFlow<GenreArtistsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    /**
     * Coil-модель обложки (URL `getCoverArt` или локальный файл) по
     * идентификатору `coverArt`: в [GenreArtist] хранится только id.
     */
    fun coverArtModel(coverArtId: String?): Any? = coverArtResolver.model(coverArtId, COVER_ART_SIZE)

    fun refresh() {
        if (genre.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching {
                val albums: List<Album> =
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
                GenreStats.artistsFromAlbums(albums)
            }.onSuccess { artists ->
                _state.update { it.copy(loading = false, artists = artists) }
            }.onFailure { e ->
                Log.w("SubiGenres", "Исполнители жанра «$genre»: ${e.message}")
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    private companion object {
        /** Размер обложки для строки исполнителя. */
        const val COVER_ART_SIZE = 160
    }
}
