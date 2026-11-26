package ru.lazarus.subi.feature.genre

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.domain.repository.CatalogRepository
import javax.inject.Inject

/** Жанры из избранных треков пользователя (без внешних сервисов). */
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
) : ViewModel() {
    private val _state = MutableStateFlow(GenresUiState())
    val state: StateFlow<GenresUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { catalog.getStarred2().song }
                .onSuccess { songs ->
                    _state.update {
                        it.copy(loading = false, genres = GenreStats.topGenres(songs, Int.MAX_VALUE))
                    }
                }.onFailure { e ->
                    Log.w("SubiGenres", "Не удалось загрузить жанры: ${e.message}")
                    _state.update { it.copy(loading = false, error = e.message) }
                }
        }
    }
}
