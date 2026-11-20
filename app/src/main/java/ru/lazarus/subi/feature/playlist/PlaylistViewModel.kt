package ru.lazarus.subi.feature.playlist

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
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.service.PlayerController
import ru.lazarus.subi.subsonic.Child
import javax.inject.Inject

data class PlaylistUiState(
    val loading: Boolean = true,
    val name: String = "",
    val owner: String? = null,
    val coverArt: String? = null,
    val tracks: List<Child> = emptyList(),
    val error: String? = null,
)

/** Экран плейлиста (docs/UX.md §3.3). */
@HiltViewModel
class PlaylistViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val clientFactory: SubsonicClientFactory,
    private val playerController: PlayerController,
    private val coverArtResolver: CoverArtResolver,
) : ViewModel() {

    private val playlistId: String = savedStateHandle["playlistId"] ?: ""

    private val _state = MutableStateFlow(PlaylistUiState())
    val state: StateFlow<PlaylistUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                val playlist = clientFactory.get()?.getPlaylist(playlistId)
                    ?: error("Сессия не найдена")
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
        val tracks = _state.value.tracks.map { it.toPlaybackTrack() }.shuffled()
        if (tracks.isNotEmpty()) playerController.play(tracks)
    }

    fun coverArtUrl(id: String?, size: Int = 400): String? =
        coverArtResolver.model(id, size)
}
