package ru.lazarus.subi.subsonic

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.serializer
import okhttp3.ResponseBody
import retrofit2.Converter
import retrofit2.Retrofit
import java.lang.reflect.Type

/**
 * Конвертер Retrofit для ответов Subsonic:
 * - разворачивает обёртку {"subsonic-response": {...}};
 * - при status = "failed" бросает SubsonicException;
 * - декодирует полезную нагрузку из того же объекта.
 */
class SubsonicConverterFactory private constructor(
    private val json: Json,
) : Converter.Factory() {
    override fun responseBodyConverter(
        type: Type,
        annotations: Array<out Annotation>,
        retrofit: Retrofit,
    ): Converter<ResponseBody, *>? = object : Converter<ResponseBody, Any?> {
        override fun convert(value: ResponseBody): Any? = value.use { parseEnvelope(json, it.string(), type) }
    }

    companion object {
        fun create(json: Json): SubsonicConverterFactory = SubsonicConverterFactory(json)
    }
}

/**
 * Разбор тела ответа: обёртка -> статус -> payload.
 */
@Suppress("UNCHECKED_CAST")
internal fun <T> parseEnvelope(
    json: Json,
    body: String,
    type: Type,
): T {
    val response =
        subsonicResponseOf(json, body)
            ?: throw SubsonicParseException("Нет обёртки subsonic-response в ответе сервера")
    if (response.isFailed()) {
        throw SubsonicException(response.errorCode(), response.errorMessage())
    }
    val element = resultsElement(response)
    val elementSerializer = serializer(type) as KSerializer<T>
    return json.decodeFromJsonElement(elementSerializer, element)
}

/**
 * Элемент, содержащий результаты метода. Для методов с именованным
 * результатом (`searchResult2`, `searchResult3`) — вложенный объект;
 * для остальных — сам объект `subsonic-response`.
 */
private fun resultsElement(response: JsonObject): JsonElement {
    // Методы Subsonic кладут результат в именованное поле обёртки.
    // Без разворота DTO получает пустой объект и все списки пустыми.
    val keys =
        listOf(
            "searchResult2",
            "searchResult3",
            "starred2",
            "starred",
            "albumList",
            "albumList2",
            "randomSongs",
            "songsByGenre",
            "topSongs",
            "playlists",
            "playlist",
            "album",
            "artist",
            "artists",
            "genres",
            "song",
            "nowPlaying",
            "license",
            "musicFolders",
            "indexes",
            "directory",
            "artistInfo",
            "artistInfo2",
            "albumInfo",
            "similarSongs",
            "similarSongs2",
            "lyrics",
            "lyricsList",
            "podcasts",
            "internetRadioStations",
            "users",
            "user",
            "bookmarks",
        )
    return keys.firstNotNullOfOrNull { response[it] } ?: response
}

/** Разобрать тело как SubsonicResponse (для проверки). */
internal fun parseSubsonicResponse(
    json: Json,
    body: String,
): SubsonicResponse? = try {
    val root =
        json.parseToJsonElement(body) as? JsonObject
            ?: return null
    (root["subsonic-response"] as? JsonObject)?.let {
        json.decodeFromJsonElement(serializer(), it)
    }
} catch (e: Exception) {
    null
}

/** Проверить, является ли тело ошибкой Subsonic. */
internal fun parseSubsonicError(
    json: Json,
    body: String?,
): SubsonicException? {
    if (body.isNullOrBlank()) return null
    return try {
        val response = subsonicResponseOf(json, body) ?: return null
        if (!response.isFailed()) return null
        SubsonicException(response.errorCode(), response.errorMessage())
    } catch (e: Exception) {
        null
    }
}

/** Объект subsonic-response из тела ответа; null - не разобрано. */
internal fun subsonicResponseOf(
    json: Json,
    body: String,
): JsonObject? {
    val root = json.parseToJsonElement(body) as? JsonObject ?: return null
    return root["subsonic-response"] as? JsonObject
}

internal fun JsonObject.isFailed(): Boolean {
    val status = (get("status") as? JsonPrimitive)?.content
    return status == "failed"
}

internal fun JsonObject.errorCode(): Int {
    val code = ((this["error"] as? JsonObject)?.get("code") as? JsonPrimitive)?.content
    return code?.toIntOrNull() ?: 0
}

internal fun JsonObject.errorMessage(): String? {
    val msg = (this["error"] as? JsonObject)?.get("message") as? JsonPrimitive
    return msg?.content
}
