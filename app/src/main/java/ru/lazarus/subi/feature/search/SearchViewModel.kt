package ru.lazarus.subi.feature.search

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.net.URLEncoder
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.data.session.SessionStore
import ru.lazarus.subi.subsonic.AuthSigner
import ru.lazarus.subi.subsonic.SubsonicClient
import ru.lazarus.subi.subsonic.SubsonicException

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
)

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
    data class Network(val message: String) : SearchError
    data class Server(val code: Int, val message: String) : SearchError
    data class Unknown(val message: String) : SearchError
}

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val sessionStore: SessionStore,
) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var searchJob: Job? = null

    /** Обновить текст в поле поиска. */
    fun onQueryChange(value: String) = _state.update {
        it.copy(query = value, error = null, result = null)
    }

    /** Выполнить поиск. */
    fun search() {
        val current = _state.value
        if (current.query.isBlank()) return

        // Отменяем предыдущий запрос, чтобы не было «гонки» результатов
        searchJob?.cancel()
        val query = current.query.trim()

        _state.update { it.copy(loading = true, error = null, result = null) }

        Log.d(TAG, "Поиск: запрос «${current.query.trim()}»")

        searchJob = viewModelScope.launch {
            val session = sessionStore.get()
            if (session == null) {
                _state.update { it.copy(loading = false, error = SearchError.Unknown("Сессия не найдена")) }
                return@launch
            }

            val client = SubsonicClient(
                baseUrl = session.serverUrl,
                user = session.username,
                password = session.password,
                clientName = "subi",
            )

            // Полный URL запроса (base + endpoint + auth-параметры + query) и тело запроса
            val salt = AuthSigner.newSalt()
            val fullUrl = "${session.serverUrl.trimEnd('/')}/rest/search3" +
                "?u=${URLEncoder.encode(session.username, "UTF-8")}" +
                "&t=${AuthSigner.token(session.password, salt)}" +
                "&s=${URLEncoder.encode(salt, "UTF-8")}" +
                "&v=${AuthSigner.API_VERSION}" +
                "&c=${AuthSigner.CLIENT_NAME}" +
                "&f=json" +
                "&query=${URLEncoder.encode(query, "UTF-8")}" +
                "&artistCount=50&albumCount=50&songCount=50"
            Log.d(TAG, "Поиск: полный URL → $fullUrl")
            Log.d(TAG, "Поиск: тело запроса → GET, тело запроса пустое")

            try {
                val response = client.search3(
                    query = query,
                    artistCount = 50,
                    albumCount = 50,
                    songCount = 50,
                )

                val hasResults = response.artist.isNotEmpty() ||
                    response.album.isNotEmpty() ||
                    response.song.isNotEmpty()

                Log.d(
                    TAG,
                    "Поиск: ответ получен. Запрос «${current.query.trim()}» → " +
                        "artists=${response.artist.size}, albums=${response.album.size}, songs=${response.song.size}, hasResults=$hasResults",
                )
                Log.d(TAG, "Поиск: тело ответа → $response")

                val result = if (hasResults) {
                    SearchResult.Success(
                        artists = response.artist,
                        albums = response.album,
                        songs = response.song,
                    )
                } else {
                    SearchResult.Empty
                }

                _state.update { it.copy(loading = false, result = result) }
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
                        error = SearchError.Server(e.code, e.message ?: "Ошибка сервера"),
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Поиск: ошибка сети/клиента. Запрос «${current.query.trim()}» → ${e.message}")
                _state.update {
                    it.copy(
                        loading = false,
                        error = SearchError.Network(e.message ?: "Ошибка сети"),
                    )
                }
            }
        }
    }

    /** Сбросить результат поиска. */
    fun clearResult() = _state.update {
        it.copy(result = null, error = null)
    }

    /**
     * Coil-модель обложки (полный URL `getCoverArt` с авторизацией) по `coverArtId`
     * сущности (альбом/трек). `null`, если идентификатор обложки отсутствует —
     * UI покажет фолбэк (иконку) вместо картинки.
     */
    fun coverArtModel(coverArtId: String?, size: Int? = null): Any? {
        val session = sessionStore.get() ?: return null
        return SubsonicClient(
            baseUrl = session.serverUrl,
            user = session.username,
            password = session.password,
        ).coverArtUrl(coverArtId, size)
    }
}
