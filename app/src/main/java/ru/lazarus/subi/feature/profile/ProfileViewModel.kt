package ru.lazarus.subi.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.lazarus.subi.data.navidrome.NavidromeClient
import ru.lazarus.subi.data.navidrome.NavidromeSession
import ru.lazarus.subi.data.navidrome.NavidromeUser
import ru.lazarus.subi.data.session.SessionStore
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.repository.AuthRepository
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
    private val sessionStore: SessionStore,
    private val clientFactory: SubsonicClientFactory,
    private val navidrome: NavidromeClient,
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
        val session = sessionStore.get()
        _state.update {
            it.copy(
                loading = false,
                username = session?.username.orEmpty(),
                serverUrl = session?.serverUrl.orEmpty(),
                rememberPassword = session?.rememberPassword ?: false,
            )
        }
        viewModelScope.launch {
            val stored = sessionStore.get() ?: return@launch
            val client = clientFactory.get() ?: return@launch

            // Navidrome: свой API — список сессий и управление пользователями.
            // Успешный логин и есть признак того, что сервер — Navidrome.
            if (navidrome.login()) {
                val sessions = runCatching { navidrome.sessions() }
                val nowPlaying = runCatching { client.getNowPlaying().entry }
                val users =
                    runCatching { navidrome.users() }
                        .getOrDefault(emptyList())
                        .map { it.toSubsonicUser() }
                _state.update {
                    it.copy(
                        navidrome = true,
                        isAdmin = navidrome.isAdmin,
                        sessions = sessions.getOrDefault(emptyList()),
                        sessionsError = sessions.exceptionOrNull()?.message,
                        nowPlaying = nowPlaying.getOrDefault(emptyList()),
                        users = users,
                    )
                }
                return@launch
            }

            // Обычный Subsonic-сервер
            val user = runCatching { client.getUser(stored.username) }.getOrNull()
            val admin = user?.adminRole == true
            val users =
                if (admin) {
                    runCatching { client.getUsers().user }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
            _state.update {
                it.copy(
                    navidrome = false,
                    sessions = emptyList(),
                    sessionsError = null,
                    nowPlaying = emptyList(),
                    isAdmin = admin,
                    email = user?.email,
                    users = users,
                )
            }
        }
    }

    /** Смена пароля: Navidrome — через Native API, остальные — через Subsonic. */
    fun changePassword(newPassword: String) {
        viewModelScope.launch {
            val s = _state.value
            val currentPassword = sessionStore.get()?.password.orEmpty()
            val result =
                runCatching {
                    val client = clientFactory.get() ?: error("Нет активной сессии сервера")
                    if (s.navidrome) {
                        navidrome.changePassword(newPassword, currentPassword)
                    } else {
                        client.changePassword(s.username, newPassword)
                    }
                    // Пароль подписывает запросы — сохраняем новый, иначе
                    // последующие запросы пойдут со старым
                    sessionStore.get()?.let { stored ->
                        sessionStore.save(stored.copy(password = newPassword))
                    }
                    navidrome.invalidate()
                }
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
                    val client = clientFactory.get() ?: error("Нет активной сессии сервера")
                    if (_state.value.navidrome) {
                        navidrome.createUser(username.trim(), password, email.trim(), admin)
                    } else {
                        client.createUser(
                            username = username.trim(),
                            password = password,
                            email = email.trim(),
                            adminRole = admin,
                        )
                    }
                    val users =
                        if (_state.value.navidrome) {
                            runCatching { navidrome.users() }
                                .getOrDefault(emptyList())
                                .map { it.toSubsonicUser() }
                        } else {
                            runCatching { client.getUsers().user }.getOrDefault(emptyList())
                        }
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
        navidrome.invalidate()
        authRepository.logout()
    }

    private fun showMessage(
        text: String,
        error: Boolean,
    ) {
        _state.update { it.copy(message = text, messageError = error) }
    }
}

/** Navidrome-пользователь → модель, которую уже умеет показывать профиль. */
private fun NavidromeUser.toSubsonicUser() = User(
    username = userName,
    email = email,
    adminRole = admin,
)
