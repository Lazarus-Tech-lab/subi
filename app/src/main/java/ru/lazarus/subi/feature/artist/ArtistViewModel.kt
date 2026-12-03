package ru.lazarus.subi.feature.artist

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
import ru.lazarus.subi.R
import ru.lazarus.subi.data.image.CoverArtResolver
import ru.lazarus.subi.domain.model.CrossfadeSource
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.domain.repository.CatalogRepository
import ru.lazarus.subi.domain.repository.MediaAnnotationRepository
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
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle,
    private val catalog: CatalogRepository,
    private val annotation: MediaAnnotationRepository,
    private val playerController: PlayerController,
    private val coverArtResolver: CoverArtResolver,
) : ViewModel() {

    private val artistId: String = savedStateHandle["artistId"] ?: ""

    private val _state = MutableStateFlow(ArtistUiState())
    val state: StateFlow<ArtistUiState> = _state.asStateFlow()

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val artist = catalog.getArtist(artistId)
                // Основные данные есть — показываем страницу сразу, не дожидаясь
                // топ-треков и биографии: они необязательные, а на медленных
                // серверах грузятся секундами (часто через внешние сервисы)
                _state.update {
                    it.copy(
                        loading = false,
                        name = artist.name,
                        coverArt = artist.coverArt,
                        albums = artist.album,
                        starred = artist.starred != null,
                    )
                }
                viewModelScope.launch(Dispatchers.IO) {
                    coverArtResolver.ensure(artist.coverArt)
                    artist.album.forEach { coverArtResolver.ensure(it.coverArt) }
                }
                // Топ-треки: параллельно с биографией, вставляем когда готовы
                viewModelScope.launch {
                    val top = runCatching { catalog.getTopSongs(artist.name, 20).song }
                        .getOrDefault(emptyList())
                    _state.update { it.copy(topSongs = top) }
                    viewModelScope.launch(Dispatchers.IO) {
                        top.forEach { coverArtResolver.ensure(it.coverArt) }
                    }
                }
                // Биография — необязательная часть: без агентов Navidrome
                // возвращает пустую строку, ошибку просто игнорируем
                viewModelScope.launch {
                    val bio = runCatching { catalog.getArtistInfo2(artistId).biography }
                        .onFailure { android.util.Log.w("SubiArtist", "Биография: ${it.message}") }
                        .getOrNull()
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                    if (bio != null) _state.update { it.copy(biography = bio) }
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

    /** Поставить трек следующим в текущую очередь, не очищая её. */
    fun playNext(index: Int) {
        val song = _state.value.topSongs.getOrNull(index) ?: return
        playerController.playNext(song.toPlaybackTrack())
    }

    fun shuffleTopSongs() {
        val tracks = _state.value.topSongs.map { it.toPlaybackTrack() }.shuffled()
        if (tracks.isNotEmpty()) playerController.play(tracks)
    }

    /**
     * Следующий случайный исполнитель — для кнопки «Далее» на экране,
     * открытом через «Случайный исполнитель». Текущего стараемся не повторять.
     */
    fun nextRandomArtist(onFound: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val others = catalog.getArtists().index.flatMap { it.artist }
                    .filter { it.id != artistId }
                val withCover = others.filter { !it.coverArt.isNullOrBlank() }
                val next = (withCover.ifEmpty { others }).randomOrNull()
                    ?: error(context.getString(R.string.artist_no_artists))
                onFound(next.id)
            }.onFailure {
                android.util.Log.w("SubiArtist", "Следующий исполнитель: ${it.message}")
            }
        }
    }

    fun playAlbum(album: Album) {
        viewModelScope.launch {
            runCatching {
                catalog.getAlbum(album.id).song
                    .map { it.toPlaybackTrack() }
                    .let { playerController.play(it, source = CrossfadeSource.Album(album.id)) }
            }
        }
    }

    /** Поставить/снять звезду артисту (Subsonic `star/unstar`). */
    fun toggleStar() {
        viewModelScope.launch {
            val starred = _state.value.starred
            runCatching {
                if (starred) {
                    annotation.unstar(artistIds = listOf(artistId))
                } else {
                    annotation.star(artistIds = listOf(artistId))
                }
            }.onSuccess {
                _state.update { it.copy(starred = !starred) }
            }.onFailure { android.util.Log.w("SubiArtist", "star: ${it.message}") }
        }
    }

    /** URL обложки для Coil. */
    fun coverArtUrl(id: String?, size: Int = 300): String? = coverArtResolver.model(id, size)
}
