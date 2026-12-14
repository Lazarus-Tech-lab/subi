package ru.lazarus.subi.feature.playlist

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.R
import ru.lazarus.subi.data.image.CoverArtResolver
import ru.lazarus.subi.data.image.PlaylistCoverStore
import ru.lazarus.subi.domain.repository.PlaylistRepository
import ru.lazarus.subi.subsonic.Playlist
import javax.inject.Inject

/** Экран выбора плейлиста для трека (docs/UX.md §3.4). */
data class PlaylistPickerUiState(
    val loading: Boolean = true,
    val playlists: List<Playlist> = emptyList(),
    val error: String? = null,
    val busy: Boolean = false,
)

@HiltViewModel
class PlaylistPickerViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle,
    private val playlists: PlaylistRepository,
    private val coverArtResolver: CoverArtResolver,
    private val playlistCovers: PlaylistCoverStore,
) : ViewModel() {
    private val trackId: String = savedStateHandle["trackId"] ?: ""

    private val _state = MutableStateFlow(PlaylistPickerUiState())
    val state: StateFlow<PlaylistPickerUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { playlists.getPlaylists().playlist }
                .onSuccess { list -> _state.update { it.copy(loading = false, playlists = list) } }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.message) } }
        }
    }

    /** Добавить трек в существующий плейлист и закрыть экран. */
    fun addTo(
        playlistId: String,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            runCatching { playlists.updatePlaylist(playlistId, songIdsToAdd = listOf(trackId)) }
                .onSuccess { onDone() }
                .onFailure { e -> _state.update { it.copy(busy = false, error = e.message) } }
        }
    }

    /** Создать плейлист сразу с этим треком и закрыть экран. */
    fun create(
        name: String,
        onDone: () -> Unit,
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            _state.update { it.copy(error = context.getString(R.string.playlist_enter_name)) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            runCatching { playlists.createPlaylist(name = trimmed, songIds = listOf(trackId)) }
                .onSuccess { onDone() }
                .onFailure { e -> _state.update { it.copy(busy = false, error = e.message) } }
        }
    }

    /** Своя обложка плейлиста, иначе обложка с сервера. */
    fun artwork(
        playlistId: String,
        coverArtId: String?,
    ): String? = playlistCovers.model(playlistId) ?: coverArtResolver.model(coverArtId, 120)
}
