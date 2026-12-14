package ru.lazarus.subi.feature.year

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.domain.model.YearInReview
import ru.lazarus.subi.domain.model.YearInReviewCalculator
import ru.lazarus.subi.domain.model.YearInReviewInput
import ru.lazarus.subi.domain.model.toReviewSong
import ru.lazarus.subi.domain.repository.CatalogRepository
import ru.lazarus.subi.domain.repository.PlaylistRepository
import java.util.Calendar
import javax.inject.Inject

/** Состояние экрана «Итоги года». */
data class YearReviewUiState(
    val loading: Boolean = true,
    val error: Boolean = false,
    val review: YearInReview? = null,
)

/**
 * Собирает итоги только из того, что отдаёт сервер: избранное, самые
 * прослушиваемые альбомы и плейлисты. Никакой локальной телеметрии.
 */
@HiltViewModel
class YearReviewViewModel
@Inject
constructor(
    private val catalog: CatalogRepository,
    private val playlists: PlaylistRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(YearReviewUiState())
    val state: StateFlow<YearReviewUiState> = _state.asStateFlow()

    /** Повторная загрузка (кнопка «Повторить» при ошибке). */
    @Suppress("TooGenericExceptionCaught") // сеть/БД/разбор ответа — любой сбой не должен ронять экран
    fun load() {
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { YearReviewUiState(loading = true) }
            try {
                val year = Calendar.getInstance().get(Calendar.YEAR)
                val frequent =
                    runCatching { catalog.getAlbumList2(type = "frequent", size = TOP_ALBUMS).album }
                        .getOrDefault(emptyList())
                val starred = runCatching { catalog.getStarred2() }.getOrNull()

                // Детали альбомов нужны, чтобы собрать треки с playCount.
                val albumDetails =
                    frequent.take(ALBUM_DETAILS).map { album ->
                        async { runCatching { catalog.getAlbum(album.id) }.getOrNull() }
                    }.awaitAll().filterNotNull()

                val playlistList =
                    runCatching { playlists.getPlaylists() }
                        .getOrDefault(ru.lazarus.subi.subsonic.PlaylistsPayload())
                        .playlist
                        .take(TOP_PLAYLISTS)
                val playlistDetails =
                    playlistList.map { playlist ->
                        async { playlist.id to runCatching { playlists.getPlaylist(playlist.id) }.getOrNull() }
                    }.awaitAll()

                val songs =
                    buildList {
                        starred?.song?.forEach { add(it.toReviewSong()) }
                        albumDetails.forEach { album -> album.song.forEach { add(it.toReviewSong()) } }
                        playlistDetails.forEach { (_, details) ->
                            details?.entry?.forEach { add(it.toReviewSong()) }
                        }
                    }

                val input =
                    YearInReviewInput(
                        year = year,
                        starredArtists = starred?.artist.orEmpty(),
                        albums = frequent + starred?.album.orEmpty(),
                        songs = songs,
                        playlists = playlistList,
                        playlistEntries =
                        playlistDetails.associate { (id, details) ->
                            id to details?.entry?.map { it.toReviewSong() }.orEmpty()
                        },
                    )
                val review = YearInReviewCalculator.calculate(input)
                _state.update { YearReviewUiState(loading = false, review = review) }
            } catch (e: Exception) {
                Log.w(TAG, "Итоги года не загружены: ${e.message}")
                _state.update { YearReviewUiState(loading = false, error = true) }
            }
        }
    }

    init {
        load()
    }

    /** URL обложки для Coil — подписывается сохранённой сессией. */
    fun coverUrl(id: String?): String? = catalog.coverArtUrl(id, size = 600)

    private companion object {
        const val TAG = "SubiYearReview"
        const val TOP_ALBUMS = 50
        const val ALBUM_DETAILS = 6
        const val TOP_PLAYLISTS = 10
    }
}
