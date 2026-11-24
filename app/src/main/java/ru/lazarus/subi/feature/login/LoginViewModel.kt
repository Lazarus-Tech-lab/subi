package ru.lazarus.subi.feature.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.core.util.ServerUrl
import ru.lazarus.subi.domain.repository.AuthRepository
import ru.lazarus.subi.domain.repository.LoginError
import ru.lazarus.subi.domain.repository.LoginResult
import javax.inject.Inject

/** Состояние экрана входа (docs/UX.md §6.1). */
data class LoginUiState(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    /** «Запомнить пароль» по умолчанию включён. */
    val rememberPassword: Boolean = true,
    val loading: Boolean = false,
    /** Ошибка формата URL — подсветка поля. */
    val urlError: Boolean = false,
    /** Ошибка входа — сообщение под кнопкой. */
    val error: LoginError? = null,
) {
    val canSubmit: Boolean
        get() =
            !loading &&
                serverUrl.isNotBlank() &&
                username.isNotBlank() &&
                password.isNotBlank()
}

@HiltViewModel
class LoginViewModel
@Inject
constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onServerUrlChange(value: String) = _state.update {
        it.copy(serverUrl = value, urlError = false, error = null)
    }

    fun onUsernameChange(value: String) = _state.update {
        it.copy(username = value, error = null)
    }

    fun onPasswordChange(value: String) = _state.update {
        it.copy(password = value, error = null)
    }

    fun onRememberChange(value: Boolean) = _state.update { it.copy(rememberPassword = value) }

    fun login() {
        val current = _state.value
        if (!current.canSubmit) return
        // Валидация URL до сети — чтобы сразу подсветить поле
        if (ServerUrl.normalize(current.serverUrl) == null) {
            _state.update { it.copy(urlError = true, error = null) }
            return
        }
        _state.update { it.copy(loading = true, urlError = false, error = null) }
        viewModelScope.launch {
            val result =
                authRepository.login(
                    serverUrl = current.serverUrl,
                    username = current.username.trim(),
                    password = current.password,
                    rememberPassword = current.rememberPassword,
                )
            when (result) {
                // Успех: сессия обновится → навигация уйдёт с экрана входа
                is LoginResult.Success -> {
                    _state.update { it.copy(loading = false) }
                }

                is LoginResult.Failure -> {
                    _state.update {
                        it.copy(loading = false, error = result.error)
                    }
                }
            }
        }
    }
}
