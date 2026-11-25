package ru.lazarus.subi.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.domain.model.NavidromeSession
import ru.lazarus.subi.domain.repository.AuthRepository
import ru.lazarus.subi.domain.repository.ProfileRepository
import ru.lazarus.subi.subsonic.NowPlayingEntry
import ru.lazarus.subi.subsonic.User
import javax.inject.Inject

/** Состояние экрана профиля. */
data class ProfileUiState(
    val loading: Boolean = true,
    val username: String = "",
    val serverUrl: String = "",
    /** «Запомнить пароль» — иначе сессия живёт только до перезапуска процесса. */
    val rememberPassword: Boolean = false,
    /** Текущий пользователь — админ (доступно управление пользователями). */
    val isAdmin: Boolean = false,
    val email: String? = null,
    /** Пользователи сервера — заполняется только для админа. */
    val users: List<User> = emptyList(),
    /** Navidrome: аккаунт распознан через его собственный API. */
    val navidrome: Boolean = false,
    /** Активные сессии Navidrome (клиенты, подключённые к серверу). */
    val sessions: List<NavidromeSession> = emptyList(),
    val sessionsError: String? = null,
    /** Что играют сейчас (Subsonic getNowPlaying) — для подписи к сессиям. */
    val nowPlaying: List<NowPlayingEntry> = emptyList(),
    /** Результат последнего действия (смена пароля, создание пользователя). */
    val message: String? = null,
    /** [message] — это ошибка, а не успех. */
    val messageError: Boolean = false,
)

/**
 * Профиль: данные активной сессии, смена пароля, управление пользователями
 * (только для админа), активные сессии Navidrome и переход в настройки.
 */
@HiltViewModel
class ProfileViewModel
@Inject
constructor(
    private val profileRepository: ProfileRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        load()
    }

    /** Обновить данные профиля и список сессий. */
    fun refresh() = load()

    /** Сессия из локального хранилища + данные аккаунта с сервера. */
    private fun load() {
        val session = profileRepository.sessionInfo()
        _state.update {
            it.copy(
                loading = false,
                username = session.username,
                serverUrl = session.serverUrl,
                rememberPassword = session.rememberPassword,
            )
        }
        viewModelScope.launch {
            // Нет сессии — шапка уже заполнена, сервер не дёргаем
            val snapshot = runCatching { profileRepository.load() }.getOrNull() ?: return@launch
            _state.update {
                it.copy(
                    navidrome = snapshot.navidrome,
                    isAdmin = snapshot.isAdmin,
                    sessions = snapshot.sessions,
                    sessionsError = snapshot.sessionsError,
                    nowPlaying = snapshot.nowPlaying,
                    email = snapshot.email,
                    users = snapshot.users,
                )
            }
        }
    }

    /** Смена пароля: Navidrome — через Native API, остальные — через Subsonic. */
    fun changePassword(newPassword: String) {
        viewModelScope.launch {
            val result = runCatching { profileRepository.changePassword(newPassword) }
            showMessage(
                result.fold(
                    onSuccess = { "Пароль изменён" },
                    onFailure = { it.message ?: "Не удалось сменить пароль" },
                ),
                error = result.isFailure,
            )
        }
    }

    /** Создание пользователя (только для админа). */
    fun createUser(
        username: String,
        password: String,
        email: String,
        admin: Boolean,
    ) {
        viewModelScope.launch {
            val result =
                runCatching {
                    val users =
                        profileRepository.createUser(
                            username = username.trim(),
                            password = password,
                            email = email.trim(),
                            admin = admin,
                        )
                    _state.update { it.copy(users = users) }
                }
            showMessage(
                result.fold(
                    onSuccess = { "Пользователь $username создан" },
                    onFailure = { it.message ?: "Не удалось создать пользователя" },
                ),
                error = result.isFailure,
            )
        }
    }

    /** Выход из аккаунта: чистит профиль, навигация вернёт экран входа. */
    fun logout() {
        profileRepository.invalidate()
        authRepository.logout()
    }

    private fun showMessage(
        text: String,
        error: Boolean,
    ) {
        _state.update { it.copy(message = text, messageError = error) }
    }
}
