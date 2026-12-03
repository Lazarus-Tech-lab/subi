package ru.lazarus.subi.feature.genre

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.data.image.CoverArtResolver
import ru.lazarus.subi.domain.repository.CatalogRepository
import javax.inject.Inject

/**
 * Жанры из избранных треков пользователя; обложки и счётчики исполнителей
 * догружаются с сервера.
 */
data class GenresUiState(
    val loading: Boolean = true,
    val genres: List<UserGenre> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class GenresViewModel
@Inject
constructor(
    private val catalog: CatalogRepository,
    private val coverArtResolver: CoverArtResolver,
) : ViewModel() {
    private val _state = MutableStateFlow(GenresUiState())
    val state: StateFlow<GenresUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    /**
     * Coil-модель обложки (URL `getCoverArt` или локальный файл) по
     * идентификатору `coverArt`: в [UserGenre] хранится только id.
     */
    fun coverArtModel(coverArtId: String?): Any? = coverArtResolver.model(coverArtId, COVER_ART_SIZE)

    /** Уменьшенная копия обложки: растянутая на плитку, она выглядит размытой,
     * пока не загрузится полная. */
    fun coverPreviewModel(coverArtId: String?): Any? = coverArtResolver.model(coverArtId, PREVIEW_COVER_ART_SIZE)

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { catalog.getStarred2() }
                .onSuccess { starred ->
                    val genres = GenreStats.topGenres(starred.song, Int.MAX_VALUE)
                    // Жанры показываем сразу: случайная обложка уже есть у тех,
                    // чьи избранные треки содержат coverArt (GenreStats).
                    _state.update { it.copy(loading = false, genres = genres) }
                    fillMissingCovers(genres)
                    fillArtistCounts(genres)
                }.onFailure { e ->
                    Log.w("SubiGenres", "Не удалось загрузить жанры: ${e.message}")
                    _state.update { it.copy(loading = false, error = e.message) }
                }
        }
    }

    /**
     * Догоняет обложки для жанров, у которых в избранном треке нет `coverArt`:
     * берём случайные треки жанра с сервера (`getRandomSongs?genre=`) и выбираем
     * обложку из них. Запросы идут параллельно, ошибки не валят экран.
     */
    private suspend fun fillMissingCovers(genres: List<UserGenre>) {
        val missing = genres.take(MAX_COVER_FETCH).filter { it.coverArt == null }
        if (missing.isEmpty()) return
        val covers =
            coroutineScope {
                missing.map { genre ->
                    async {
                        genre.name.lowercase() to
                            runCatching {
                                catalog
                                    .getRandomSongs(size = RANDOM_SONGS_PER_GENRE, genre = genre.name)
                                    .song
                                    .mapNotNull { song -> song.coverArt?.takeIf(String::isNotBlank) }
                                    .shuffled()
                                    .firstOrNull()
                            }.getOrNull()
                    }
                }.awaitAll().toMap()
            }
        _state.update { current ->
            current.copy(
                genres =
                current.genres.map { genre ->
                    genre.copy(coverArt = covers[genre.name.lowercase()] ?: genre.coverArt)
                },
            )
        }
    }

    /**
     * Считает исполнителей жанра по альбомам с сервера — той же выборкой
     * (`getAlbumList2?type=byGenre`), что открывает экран исполнителей жанра,
     * чтобы счётчик на плитке совпадал со списком внутри. Запросы идут пачками,
     * ошибка жанра оставляет счётчик пустым (экран не валяется).
     */
    private suspend fun fillArtistCounts(genres: List<UserGenre>) {
        genres.take(MAX_COUNT_FETCH).chunked(PARALLEL_COUNTS).forEach { chunk ->
            val counts =
                coroutineScope {
                    chunk.map { genre ->
                        async {
                            genre.name to
                                runCatching {
                                    GenreStats.artistCount(
                                        catalog
                                            .getAlbumList2(
                                                type = "byGenre",
                                                genre = genre.name,
                                                size = ALBUMS_PER_GENRE,
                                            ).album
                                            .map { album -> album.artist },
                                    )
                                }.getOrNull()
                        }
                    }.awaitAll().toMap()
                }
            _state.update { current ->
                current.copy(
                    genres =
                    current.genres.map { genre ->
                        genre.copy(artistCount = counts[genre.name] ?: genre.artistCount)
                    },
                )
            }
        }
    }

    private companion object {
        /** Размер обложки для плитки жанра. */
        const val COVER_ART_SIZE = 300

        /** Размер превью, которое растягивается на плитку до полной загрузки. */
        const val PREVIEW_COVER_ART_SIZE = 40

        /** Сколько жанров карусели (см. `HOME_GENRE_COUNT`) догоняем с сервера. */
        const val MAX_COVER_FETCH = 8

        /** Сколько случайных треков жанра запрашиваем, чтобы выбрать обложку. */
        const val RANDOM_SONGS_PER_GENRE = 20

        /** Сколько жанров максимум получает счётчик исполнителей. */
        const val MAX_COUNT_FETCH = 40

        /** Сколько запросов на исполнителей жанра летит одновременно. */
        const val PARALLEL_COUNTS = 4

        /** Альбомов на жанр — столько же, сколько запрашивает экран исполнителей. */
        const val ALBUMS_PER_GENRE = 100
    }
}
