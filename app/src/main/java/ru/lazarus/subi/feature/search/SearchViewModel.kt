package ru.lazarus.subi.feature.search

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.R
import ru.lazarus.subi.data.image.CoverArtResolver
import ru.lazarus.subi.data.session.SearchHistoryStore
import ru.lazarus.subi.domain.model.PlaybackTrack
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.domain.repository.SearchRepository
import ru.lazarus.subi.service.PlayerController
import ru.lazarus.subi.subsonic.Song
import ru.lazarus.subi.subsonic.SubsonicException
import javax.inject.Inject

/** Тег логов экрана поиска. */
private const val TAG = "SubiSearch"

/**
 * Состояние экрана поиска.
 *
 * @param query текущий текст в поле поиска
 * @param result результат поиска (null — ещё не искали / очищено)
 * @param loading флаг загрузки
 * @param error ошибка поиска
 */
data class SearchUiState(
    val query: String = "",
    val result: SearchResult? = null,
    val loading: Boolean = false,
    val error: SearchError? = null,
    /** Последние запросы (docs/UX.md §4). */
    val history: List<String> = emptyList(),
    /** Где ищем: на сервере или только среди скачанных треков. */
    val source: SearchSource = SearchSource.SERVER,
)

/** Источник результатов поиска. */
enum class SearchSource {
    SERVER,
    LOCAL,
}

/** Результат поиска. */
sealed interface SearchResult {
    data class Success(
        val artists: List<ru.lazarus.subi.subsonic.Artist>,
        val albums: List<ru.lazarus.subi.subsonic.Album>,
        val songs: List<ru.lazarus.subi.subsonic.Song>,
    ) : SearchResult

    /** Пустой результат — ничего не найдено. */
    object Empty : SearchResult
}

/** Ошибка поиска. */
sealed interface SearchError {
    data class Network(
        val message: String,
    ) : SearchError

    data class Server(
        val code: Int,
        val message: String,
    ) : SearchError

    data class Unknown(
        val message: String,
    ) : SearchError
}

@Suppress("TooManyFunctions")
@HiltViewModel
class SearchViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val searchRepo: SearchRepository,
    private val playerController: PlayerController,
    private val historyStore: SearchHistoryStore,
    private val coverArtResolver: CoverArtResolver,
    private val musicCache: MusicCacheRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var cachedTracks: List<PlaybackTrack> = emptyList()

    init {
        _state.update { it.copy(history = historyStore.getHistory()) }
        viewModelScope.launch {
            musicCache.cachedTracks().collectLatest { cachedTracks = it }
        }
    }

    /** Переключить источник и сразу переискать, если есть запрос. */
    fun onSourceChange(source: SearchSource) {
        _state.update { it.copy(source = source, result = null, error = null) }
        if (_state.value.query.isNotBlank()) search()
    }

    /** Обновить текст в поле поиска. */
    fun onQueryChange(value: String) = _state.update {
        it.copy(
            query = value,
            error = null,
            result = null,
            history = if (value.isBlank()) historyStore.getHistory() else it.history,
        )
    }

    /** Повторить запрос из истории. */
    fun applyHistory(query: String) = onQueryChange(query)

    fun removeHistory(query: String) {
        historyStore.remove(query)
        _state.update { it.copy(history = historyStore.getHistory()) }
    }

    fun clearHistory() {
        historyStore.clear()
        _state.update { it.copy(history = emptyList()) }
    }

    /** Выполнить поиск. */
    fun search() {
        val current = _state.value
        if (current.query.isBlank()) return

        // Отменяем предыдущий запрос, чтобы не было «гонки» результатов
        searchJob?.cancel()
        val query = current.query.trim()

        _state.update { it.copy(loading = true, error = null, result = null) }

        if (current.source == SearchSource.LOCAL) {
            searchLocal(query)
            return
        }

        Log.d(TAG, "Поиск: запрос «$query»")

        searchJob =
            viewModelScope.launch {
                try {
                    val response =
                        searchRepo.search3(
                            query = query,
                            artistCount = 50,
                            albumCount = 50,
                            songCount = 50,
                        )

                    val hasResults =
                        response.artist.isNotEmpty() ||
                            response.album.isNotEmpty() ||
                            response.song.isNotEmpty()

                    Log.d(
                        TAG,
                        "Поиск: ответ получен. Запрос «${current.query.trim()}» → " +
                            "artists=${response.artist.size}, albums=${response.album.size}, songs=${response.song.size}, hasResults=$hasResults",
                    )
                    Log.d(TAG, "Поиск: тело ответа → $response")

                    val result =
                        if (hasResults) {
                            SearchResult.Success(
                                artists = response.artist,
                                albums = response.album,
                                songs = response.song,
                            )
                        } else {
                            SearchResult.Empty
                        }

                    historyStore.add(query)
                    _state.update {
                        it.copy(
                            loading = false,
                            result = result,
                            history = historyStore.getHistory(),
                        )
                    }
                    if (result is SearchResult.Success) {
                        viewModelScope.launch(Dispatchers.IO) {
                            (
                                result.artists.map { it.coverArt } +
                                    result.albums.map { it.coverArt } +
                                    result.songs.map { it.coverArt }
                                ).distinct()
                                .forEach { coverArtResolver.ensure(it) }
                        }
                    }
                    Log.d(
                        TAG,
                        "Поиск: финальное состояние: loading=${_state.value.loading}, " +
                            "result=$result, error=${_state.value.error}, query=${current.query}",
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: SubsonicException) {
                    Log.e(TAG, "Поиск: ошибка сервера. Запрос «${current.query.trim()}» → code=${e.code}, message=${e.message}")
                    _state.update {
                        it.copy(
                            loading = false,
                            error = SearchError.Server(e.code, e.message ?: context.getString(R.string.error_generic)),
                        )
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Поиск: ошибка сети/клиента. Запрос «${current.query.trim()}» → ${e.message}")
                    _state.update {
                        it.copy(
                            loading = false,
                            error = SearchError.Network(e.message ?: context.getString(R.string.error_network)),
                        )
                    }
                }
            }
    }

    /** Поиск только по скачанным трекам — без сети и без запроса к серверу. */
    private fun searchLocal(query: String) {
        val songs =
            cachedTracks
                .filter { LocalSearch.matches(it, query) }
                .map(LocalSearch::toSong)
        historyStore.add(query)
        _state.update {
            it.copy(
                loading = false,
                result =
                if (songs.isEmpty()) {
                    SearchResult.Empty
                } else {
                    SearchResult.Success(emptyList(), emptyList(), songs)
                },
                history = historyStore.getHistory(),
            )
        }
    }

    /** Сбросить результат поиска. */
    fun clearResult() = _state.update {
        it.copy(result = null, error = null)
    }

    /**
     * Coil-модель обложки (URL `getCoverArt` без авторизации) по `coverArtId`
     * сущности (альбом/трек). URL неподписанный — это стабильный кэш-ключ Coil,
     * авторизацию добавляет `SubsonicCoverArtFetcher`. `null`, если идентификатор
     * обложки отсутствует — UI покажет фолбэк (иконку) вместо картинки.
     */
    fun coverArtModel(
        coverArtId: String?,
        size: Int? = null,
    ): Any? = coverArtResolver.model(coverArtId, size ?: 300)

    /**
     * Воспроизвести список найденных треков, начиная с нажатого (docs/UX.md §3).
     *
     * Очередь — все песни текущего результата: так после трека по колечку
     * играет следующий из выдачи, а не случайный трек каталога.
     */
    fun playSongs(startIndex: Int) {
        val songs = (state.value.result as? SearchResult.Success)?.songs ?: return
        if (songs.isEmpty() || startIndex !in songs.indices) return
        playerController.play(songs.map { it.toPlaybackTrack() }, startIndex)
    }

    /** Воспроизвести очередь из результатов поиска, начиная с трека [song]. */
    fun playSong(song: Song) {
        val songs = (state.value.result as? SearchResult.Success)?.songs.orEmpty()
        val index = songs.indexOfFirst { it.id == song.id }
        if (index >= 0) {
            playSongs(index)
        } else {
            // Результат мог сброситься при изменении поля — играем хотя бы сам трек
            playerController.play(listOf(song.toPlaybackTrack()))
        }
    }

    /** Поставить трек следующим в текущую очередь, не очищая её. */
    fun playNext(song: Song) {
        playerController.playNext(song.toPlaybackTrack())
    }
}
