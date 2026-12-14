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
import ru.lazarus.subi.data.prefs.CrossfadeStore
import ru.lazarus.subi.domain.model.CrossfadeSetting
import ru.lazarus.subi.domain.model.CrossfadeSource
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.domain.repository.CatalogRepository
import ru.lazarus.subi.domain.repository.MediaAnnotationRepository
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.service.PlayerController
import ru.lazarus.subi.subsonic.AlbumWithSongs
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
    val crossfade: CrossfadeSetting = CrossfadeSetting.INHERIT,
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
    private val crossfadeStore: CrossfadeStore,
) : ViewModel() {
    private val albumId: String = savedStateHandle["albumId"] ?: ""
    private val crossfadeSource = CrossfadeSource.Album(albumId)

    private val _state = MutableStateFlow(AlbumUiState())
    val state: StateFlow<AlbumUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            crossfadeStore.settingFlow(crossfadeSource).collect { setting ->
                _state.update { it.copy(crossfade = setting) }
            }
        }
        viewModelScope.launch {
            // Скачанный альбом открывается из кэша сразу: сервер может быть
            // недоступен, а ждать 15-секундного таймаута не должен даже
            // тот, кто просто хочет посмотреть свои треки
            val local = runCatching { musicCache.offlineAlbum(albumId) }.getOrNull()
            if (local != null) {
                show(local)
                // Сервер — только фоновое обновление; ошибка здесь не
                // превращает уже показанный офлайн-альбом в недоступный
                runCatching { catalog.getAlbum(albumId) }
                    .onSuccess { fresh ->
                        musicCache.saveAlbum(fresh)
                        show(fresh)
                    }
                return@launch
            }

            // Кэша нет — без сервера альбом действительно недоступен
            runCatching { catalog.getAlbum(albumId) }
                .onSuccess { album ->
                    musicCache.saveAlbum(album)
                    show(album)
                }
                .onFailure { e ->
                    android.util.Log.w("SubiAlbum", "getAlbum: ${e.message}")
                    _state.update {
                        it.copy(loading = false, error = "Альбом недоступен: нет соединения и кэша")
                    }
                }
        }
    }

    private fun show(album: AlbumWithSongs) {
        _state.update {
            it.copy(
                loading = false,
                error = null,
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
    }

    fun play(fromIndex: Int = 0) {
        val tracks = _state.value.songs.map { it.toPlaybackTrack() }
        if (tracks.isNotEmpty()) playerController.play(tracks, fromIndex, crossfadeSource)
    }

    /** Индивидуальная настройка плавного перехода для этого альбома. */
    fun setCrossfade(setting: CrossfadeSetting) = viewModelScope.launch {
        crossfadeStore.setSetting(crossfadeSource, setting)
    }

    /** Поставить трек следующим в текущую очередь, не очищая её. */
    fun playNext(index: Int) {
        val track = _state.value.songs.getOrNull(index) ?: return
        playerController.playNext(track.toPlaybackTrack())
    }

    fun shuffle() {
        val tracks =
            _state.value.songs
                .map { it.toPlaybackTrack() }
                .shuffled()
        if (tracks.isNotEmpty()) playerController.play(tracks, source = crossfadeSource)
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
                musicCache.setAlbumStarred(albumId, !starred)
            }.onFailure { android.util.Log.w("SubiAlbum", "star: ${it.message}") }
        }
    }

    fun coverArtUrl(
        id: String?,
        size: Int = 400,
    ): String? = coverArtResolver.model(id, size)
}
