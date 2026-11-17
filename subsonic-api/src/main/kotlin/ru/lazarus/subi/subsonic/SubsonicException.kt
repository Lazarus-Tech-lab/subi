package ru.lazarus.subi.subsonic

/**
 * Ошибка Subsonic API: код из ответа сервера + сообщение.
 * Бросается при `status = "failed"` в ответе.
 */
class SubsonicException(
    val code: Int,
    serverMessage: String? = null,
) : Exception(serverMessage ?: "Subsonic error $code") {

    /** Маппинг кодов ошибок → семантический тип. */
    val kind: ApiErrorKind get() = kindForCode(code)

    /** true для ошибок аутентификации (40, 41). */
    val isAuthenticated: Boolean get() = code in listOf(40, 41)
}

/** Семантический тип ошибки API. */
enum class ApiErrorKind {
    /** Неверный логин или пароль (код 40). */
    WrongCredentials,

    /** Токен не поддерживается (код 41, LDAP). */
    TokenUnsupported,

    /** Несовместимые версии API (коды 20/30). */
    IncompatibleVersion,

    /** Не хватает обязательного параметра (код 10). */
    MissingParameter,

    /** Доступ запрещён (код 50). */
    Forbidden,

    /** Закончился пробный период (код 60). */
    TrialExpired,

    /** Данные не найдено (код 70). */
    NotFound,

    /** Прочие ошибки (код 0, неизвестные коды). */
    Generic,
}

/** Маппинг кодов ошибок Subsonic → ApiErrorKind. */
fun kindForCode(code: Int): ApiErrorKind = when (code) {
    10 -> ApiErrorKind.MissingParameter
    20, 30 -> ApiErrorKind.IncompatibleVersion
    40 -> ApiErrorKind.WrongCredentials
    41 -> ApiErrorKind.TokenUnsupported
    50 -> ApiErrorKind.Forbidden
    60 -> ApiErrorKind.TrialExpired
    70 -> ApiErrorKind.NotFound
    else -> ApiErrorKind.Generic
}
