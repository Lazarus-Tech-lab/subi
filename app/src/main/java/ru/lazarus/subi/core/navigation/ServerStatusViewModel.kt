package ru.lazarus.subi.core.navigation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.data.prefs.SettingsStore
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.service.FavoriteCacheService
import javax.inject.Inject

/** Проверка доступности сервера при входе в приложение (docs/UX.md §6.2). */
data class ServerStatus(
    val available: Boolean? = null,
    val checking: Boolean = true,
)

@HiltViewModel
class ServerStatusViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clientFactory: SubsonicClientFactory,
    private val settingsStore: SettingsStore,
) : ViewModel() {

    private val _state = MutableStateFlow(ServerStatus())
    val state: StateFlow<ServerStatus> = _state.asStateFlow()

    init {
        // Приложение уже в фореграунде — можно запускать FGS с уведомлением
        viewModelScope.launch {
            if (settingsStore.settings.first().autoCacheFavorites) {
                FavoriteCacheService.start(context)
            }
        }
        check()
    }

    fun check() {
        viewModelScope.launch {
            _state.update { it.copy(checking = true) }
            val ok = try {
                clientFactory.get()?.ping() != null
            } catch (e: Exception) {
                false
            }
            _state.update { it.copy(available = ok, checking = false) }
        }
    }
}
