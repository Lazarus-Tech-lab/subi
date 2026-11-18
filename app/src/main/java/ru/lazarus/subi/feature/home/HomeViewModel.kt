package ru.lazarus.subi.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.model.Album
import ru.lazarus.subi.domain.model.HomeSection
import ru.lazarus.subi.domain.model.HomeSectionContent
import ru.lazarus.subi.domain.model.HomeSectionType
import ru.lazarus.subi.domain.model.Playlist
import ru.lazarus.subi.domain.model.Track
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.service.PlayerController
import javax.inject.Inject

/** Состояние главной страницы (docs/UX.md §2.1). */
data class HomeUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val sections: List<HomeSection> = emptyList(),
    val error: String? = null,
)

/**
 * Главная страница — секции-карусели по образцу Wavio.
 *
 * Данные берутся из Subsonic API: recent/newest/frequent альбомы,
 * случайные треки, плейлисты и избранное. При отсутствии сети показывается
 * то, что удалось загрузить (offline-first по docs/ARCHITECTURE.md §4.1).
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val clientFactory: SubsonicClientFactory,
    private val playerController: PlayerController,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init { refresh() }

    /** Загрузить/обновить секции. Динамические секции при обновлении перемешиваются. */
    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(refreshing = true, error = null) }
            val client = clientFactory.get()
            if (client == null) {
                _state.update { it.copy(loading = false, refreshing = false, error = "Сессия не найдена") }
                return@launch
            }

            val sections = mutableListOf<HomeSection>()
            suspend fun add(type: HomeSectionType, title: String, block: suspend () -> List<Any>) {
                val items = try {
                    block()
                } catch (e: Exception) {
                    android.util.Log.e("SubiHome", "Секция «$title» не загружена: ${e.message}")
                    return
                }
                if (items.isEmpty()) return
                val content = when (items.first()) {
                    is Album -> HomeSectionContent.Albums(items.filterIsInstance<Album>())
                    is Track -> HomeSectionContent.Tracks(items.filterIsInstance<Track>())
                    is Playlist -> HomeSectionContent.Playlists(items.filterIsInstance<Playlist>())
                    else -> return
                }
                sections += HomeSection(
                    type = type,
                    title = title,
                    content = content,
                    dynamic = type == HomeSectionType.MostPlayed ||
                        type == HomeSectionType.RandomSongs,
                )
            }

            add(HomeSectionType.RecentlyPlayed, "Недавно прослушанные") {
                client.getAlbumList2("recent", 12).album.map { it.toDomain() }
            }
            add(HomeSectionType.RecentlyAdded, "Недавно добавленные") {
                client.getAlbumList2("newest", 12).album.map { it.toDomain() }
            }
            add(HomeSectionType.MostPlayed, "Популярные альбомы") {
                client.getAlbumList2("frequent", 12).album.map { it.toDomain() }.shuffled()
            }
            add(HomeSectionType.RandomSongs, "Случайные треки") {
                client.getRandomSongs(20).song.map { it.toDomain() }.shuffled()
            }
            add(HomeSectionType.Playlists, "Плейлисты") {
                client.getPlaylists().playlist.map { it.toDomain() }
            }
            add(HomeSectionType.Starred, "Избранное") {
                client.getStarred2().album.map { it.toDomain() }
            }

            _state.update {
                it.copy(
                    loading = false,
                    refreshing = false,
                    sections = sections,
                    error = if (sections.isEmpty()) "Не удалось загрузить каталог" else null,
                )
            }
        }
    }

    /** URL обложки для Coil — без подписи, ключ кэша стабилен. */
    fun coverArtUrl(id: String?, size: Int? = 300): String? =
        clientFactory.coverArtUrl(id, size, signed = false)

    /** Воспроизвести альбом целиком. */
    fun playAlbum(album: Album) {
        viewModelScope.launch {
            runCatching {
                clientFactory.get()?.getAlbum(album.id)?.song
                    ?.map { it.toPlaybackTrack() }
                    ?.let { playerController.play(it) }
            }
        }
    }

    /** Воспроизвести трек. */
    fun playTrack(track: Track) = playerController.play(listOf(track.toPlaybackTrack()))

    /** Воспроизвести плейлист целиком. */
    fun playPlaylist(playlist: Playlist) {
        viewModelScope.launch {
            runCatching {
                clientFactory.get()?.getPlaylist(playlist.id)?.entry
                    ?.map { it.toPlaybackTrack() }
                    ?.let { playerController.play(it) }
            }
        }
    }

    private fun ru.lazarus.subi.subsonic.Album.toDomain() = Album(
        id = id,
        name = name,
        artist = artist,
        artistId = artistId,
        coverArt = coverArt,
        songCount = songCount,
        duration = duration,
        playCount = playCount ?: 0,
        year = year,
        genre = genre,
        starred = starred,
    )

    private fun ru.lazarus.subi.subsonic.Child.toDomain() = Track(
        id = id,
        title = title,
        album = album,
        albumId = albumId,
        artist = artist,
        artistId = artistId,
        coverArt = coverArt,
        trackNumber = track,
        duration = duration,
        playCount = playCount ?: 0,
        starred = starred,
    )

    private fun ru.lazarus.subi.subsonic.Playlist.toDomain() = Playlist(
        id = id,
        name = name,
        coverArt = coverArt,
        songCount = songCount,
        duration = duration,
        owner = owner,
    )
}
