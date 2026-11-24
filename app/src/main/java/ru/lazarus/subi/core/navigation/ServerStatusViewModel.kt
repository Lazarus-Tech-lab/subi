package ru.lazarus.subi.core.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.service.FavoriteCacheScheduler
import javax.inject.Inject

/** Проверка доступности сервера при входе в приложение (docs/UX.md §6.2). */
data class ServerStatus(
    val available: Boolean? = null,
    val checking: Boolean = true,
)

@HiltViewModel
class ServerStatusViewModel
@Inject
constructor(
    private val clientFactory: SubsonicClientFactory,
    private val cacheScheduler: FavoriteCacheScheduler,
) : ViewModel() {
    private val _state = MutableStateFlow(ServerStatus())
    val state: StateFlow<ServerStatus> = _state.asStateFlow()

    init {
        // Тихая фоновая сверка кэша: сервис с уведомлением запустится только
        // если появились ещё не скачанные треки — иначе уведомления не будет
        viewModelScope.launch {
            cacheScheduler.startIfNeeded()
        }
        check()
    }

    fun check() {
        viewModelScope.launch {
            _state.update { it.copy(checking = true) }
            val ok =
                try {
                    clientFactory.get()?.ping() != null
                } catch (e: Exception) {
                    false
                }
            _state.update { it.copy(available = ok, checking = false) }
        }
    }
}
