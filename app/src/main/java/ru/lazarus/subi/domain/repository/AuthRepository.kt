package ru.lazarus.subi.domain.repository

import kotlinx.coroutines.flow.StateFlow
import ru.lazarus.subi.domain.model.ServerInfo
import ru.lazarus.subi.domain.model.Session

/**
 * Классы ошибок API/входа. Коды ошибок Subsonic маппятся в эти виды
 * в data-слое (таблица — docs/API.md §4), UI показывает человекочитаемые
 * сообщения по [ApiErrorKind].
 */
enum class ApiErrorKind {
    /** Адрес сервера не прошёл валидацию. */
    InvalidUrl,

    /** Нет сети / сервер недоступен / таймаут. */
    Network,

    /** Неверный логин или пароль (код 40). */
    WrongCredentials,

    /** Сервер не поддерживает токенную авторизацию (код 41, LDAP). */
    TokenUnsupported,

    /** Несовместимые версии API (коды 20/30). */
    IncompatibleVersion,

    /** Не хватает обязательного параметра (код 10) — ошибка запроса. */
    MissingParameter,

    /** Доступ запрещён (код 50). */
    Forbidden,

    /** Закончился пробный период сервера (код 60). */
    TrialExpired,

    /** Данные не найдено (код 70). */
    NotFound,

    /** Прочие ошибки сервера (код 0, неизвестные коды, HTTP-ошибки). */
    Generic,
}

data class LoginError(
    val kind: ApiErrorKind,
    /** Оригинальное сообщение сервера — показываем для [ApiErrorKind.Generic]. */
    val serverMessage: String? = null,
)

sealed interface LoginResult {
    data class Success(
        val serverInfo: ServerInfo,
    ) : LoginResult

    data class Failure(
        val error: LoginError,
    ) : LoginResult
}

/** Контракт аутентификации: вход, выход, состояние сессии. */
interface AuthRepository {
    /** Текущая сессия; `null` — требуется вход. */
    val session: StateFlow<Session?>

    /**
     * Проверяет учётные данные через `ping` (best-effort забирает
     * `getMusicFolders`), при успехе сохраняет профиль сервера.
     */
    suspend fun login(
        serverUrl: String,
        username: String,
        password: String,
        rememberPassword: Boolean,
    ): LoginResult

    /** Выходит из аккаунта: очищает сохранённый профиль. */
    fun logout()
}
