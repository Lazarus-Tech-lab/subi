package ru.lazarus.subi.feature.artist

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
import ru.lazarus.subi.subsonic.Album
import ru.lazarus.subi.subsonic.Child
import javax.inject.Inject

/** Состояние экрана исполнителя (docs/UX.md §3.2). */
data class ArtistUiState(
    val loading: Boolean = true,
    val name: String = "",
    val coverArt: String? = null,
    val albums: List<Album> = emptyList(),
    val topSongs: List<Child> = emptyList(),
    val starred: Boolean = false,
    /** Биография из getArtistInfo2 (может быть пустой — тогда секцию не показываем). */
    val biography: String? = null,
    val error: String? = null,
)

/** Альбомы + топ-треки артиста через `getArtist` / `getTopSongs`. */
@HiltViewModel
class ArtistViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val clientFactory: SubsonicClientFactory,
    private val playerController: PlayerController,
    private val coverArtResolver: CoverArtResolver,
) : ViewModel() {

    private val artistId: String = savedStateHandle["artistId"] ?: ""

    private val _state = MutableStateFlow(ArtistUiState())
    val state: StateFlow<ArtistUiState> = _state.asStateFlow()

    init { load() }

    private fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val client = clientFactory.get()
                    ?: error("Сессия не найдена")
                val artist = client.getArtist(artistId)
                val top = runCatching { client.getTopSongs(artist.name, 20).song }
                    .getOrDefault(emptyList())
                // Биография — необязательная часть: без агентов Navidrome
                // возвращает пустую строку, ошибку просто игнорируем
                val bio = runCatching { client.getArtistInfo2(artistId).biography }
                    .onFailure { android.util.Log.w("SubiArtist", "Биография: ${it.message}") }
                    .getOrNull()
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                _state.update {
                    it.copy(
                        loading = false,
                        name = artist.name,
                        coverArt = artist.coverArt,
                        albums = artist.album,
                        topSongs = top,
                        starred = artist.starred != null,
                        biography = bio,
                    )
                }
                viewModelScope.launch(Dispatchers.IO) {
                    coverArtResolver.ensure(artist.coverArt)
                    artist.album.forEach { coverArtResolver.ensure(it.coverArt) }
                    top.forEach { coverArtResolver.ensure(it.coverArt) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun playTopSongs(fromIndex: Int = 0) {
        val tracks = _state.value.topSongs.map { it.toPlaybackTrack() }
        if (tracks.isNotEmpty()) playerController.play(tracks, fromIndex)
    }

    fun shuffleTopSongs() {
        val tracks = _state.value.topSongs.map { it.toPlaybackTrack() }.shuffled()
        if (tracks.isNotEmpty()) playerController.play(tracks)
    }

    fun playAlbum(album: Album) {
        viewModelScope.launch {
            runCatching {
                clientFactory.get()?.getAlbum(album.id)?.song
                    ?.map { it.toPlaybackTrack() }
                    ?.let { playerController.play(it) }
            }
        }
    }

    /** URL обложки для Coil. */
    /** Поставить/снять звезду артисту (Subsonic `star/unstar`). */
    fun toggleStar() {
        viewModelScope.launch {
            val starred = _state.value.starred
            runCatching {
                val client = clientFactory.get() ?: error("Нет сессии")
                if (starred) client.unstar(artistIds = listOf(artistId))
                else client.star(artistIds = listOf(artistId))
            }.onSuccess {
                _state.update { it.copy(starred = !starred) }
            }.onFailure { android.util.Log.w("SubiArtist", "star: ${it.message}") }
        }
    }

    fun coverArtUrl(id: String?, size: Int = 300): String? =
        coverArtResolver.model(id, size)
}
