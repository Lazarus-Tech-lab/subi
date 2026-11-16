package ru.lazarus.subi.data.subsonic

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import ru.lazarus.subi.domain.repository.ApiErrorKind

/**
 * Ошибка API Subsonic: код из ответа + сообщение сервера.
 * Бросается конвертером при `status = "failed"` (см. [SubsonicConverterFactory]).
 */
class SubsonicApiException(
    val code: Int,
    serverMessage: String? = null,
) : Exception(serverMessage ?: "Subsonic error $code") {
    val kind: ApiErrorKind get() = kindForCode(code)
}

/** Ответ сервера не в формате Subsonic (нет обёртки, битый JSON). */
class SubsonicParseException(message: String) : Exception(message)

/**
 * Маппинг кодов ошибок Subsonic → общий класс.
 * Таблица кодов — docs/API.md §4 (официальная спецификация + Navidrome).
 */
fun kindForCode(code: Int): ApiErrorKind = when (code) {
    10 -> ApiErrorKind.MissingParameter
    20, 30 -> ApiErrorKind.IncompatibleVersion
    40 -> ApiErrorKind.WrongCredentials
    41 -> ApiErrorKind.TokenUnsupported // токен не поддерживается (LDAP)
    50 -> ApiErrorKind.Forbidden
    60 -> ApiErrorKind.TrialExpired
    70 -> ApiErrorKind.NotFound
    else -> ApiErrorKind.Generic
}

/**
 * Разбирает обёртку ошибки из тела не-2xx ответа (Retrofit отдаёт её
 * через `HttpException.response().errorBody()`). `null`, если тело не
 * является ответом Subsonic с `status = "failed"`.
 */
fun parseSubsonicError(json: Json, body: String?): SubsonicApiException? {
    if (body.isNullOrBlank()) return null
    return try {
        val response = subsonicResponseOf(json, body) ?: return null
        if (!response.isFailed()) return null
        SubsonicApiException(response.errorCode(), response.errorMessage())
    } catch (e: Exception) {
        null
    }
}

/** Объект `subsonic-response` из тела ответа; `null` — не разобрано. */
internal fun subsonicResponseOf(json: Json, body: String): JsonObject? =
    (json.parseToJsonElement(body) as? JsonObject)?.get("subsonic-response") as? JsonObject

internal fun JsonObject.isFailed(): Boolean =
    (get("status") as? JsonPrimitive)?.contentOrNull == "failed"

internal fun JsonObject.errorCode(): Int =
    ((this["error"] as? JsonObject)?.get("code") as? JsonPrimitive)?.intOrNull ?: 0

internal fun JsonObject.errorMessage(): String? =
    ((this["error"] as? JsonObject)?.get("message") as? JsonPrimitive)?.contentOrNull
