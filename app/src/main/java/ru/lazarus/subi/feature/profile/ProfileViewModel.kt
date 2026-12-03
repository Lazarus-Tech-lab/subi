package ru.lazarus.subi.feature.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.R
import ru.lazarus.subi.domain.repository.AuthRepository
import ru.lazarus.subi.domain.repository.ProfileRepository
import ru.lazarus.subi.subsonic.User
import javax.inject.Inject

/** Состояние экрана профиля. */
data class ProfileUiState(
    val loading: Boolean = true,
    val username: String = "",
    val serverUrl: String = "",
    /** Текущий пользователь — админ (доступно управление пользователями). */
    val isAdmin: Boolean = false,
    val email: String? = null,
    /** Пользователи сервера — заполняется только для админа. */
    val users: List<User> = emptyList(),
    /** Результат последнего действия (смена пароля, создание пользователя). */
    val message: String? = null,
    /** [message] — это ошибка, а не успех. */
    val messageError: Boolean = false,
)

/**
 * Профиль: данные активной сессии, смена пароля, управление пользователями
 * (только для админа) и переход в настройки.
 */
@HiltViewModel
class ProfileViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val profileRepository: ProfileRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        load()
    }

    /** Сессия из локального хранилища + данные аккаунта с сервера. */
    private fun load() {
        val session = profileRepository.sessionInfo()
        _state.update {
            it.copy(
                loading = false,
                username = session.username,
                serverUrl = session.serverUrl,
            )
        }
        viewModelScope.launch {
            // Нет сессии — шапка уже заполнена, сервер не дёргаем
            val snapshot = runCatching { profileRepository.load() }.getOrNull() ?: return@launch
            _state.update {
                it.copy(
                    isAdmin = snapshot.isAdmin,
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
                    onSuccess = { context.getString(R.string.profile_password_changed) },
                    onFailure = { it.message ?: context.getString(R.string.profile_password_error) },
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
                    onSuccess = { context.getString(R.string.profile_user_created, username) },
                    onFailure = { it.message ?: context.getString(R.string.profile_user_error) },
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
