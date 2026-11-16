package ru.lazarus.subi.data.subsonic

import java.lang.reflect.Type
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import okhttp3.ResponseBody
import retrofit2.Converter
import retrofit2.Retrofit

/**
 * Конвертер Retrofit для ответов Subsonic:
 * - разворачивает обёртку `{"subsonic-response": {...}}`;
 * - при `status = "failed"` бросает [SubsonicApiException] — даже при
 *   HTTP 200, так как серверы отдают большинство ошибок в теле;
 * - иначе декодирует полезную нагрузку из того же объекта (поля ответа
 *   плоские; `status` и прочие служебные поля в DTO игнорируются).
 *
 * Из-за этого методы API возвращают «голый» payload:
 * `suspend fun ping(): PingPayload`.
 */
class SubsonicConverterFactory private constructor(
    private val json: Json,
) : Converter.Factory() {

    override fun responseBodyConverter(
        type: Type,
        annotations: Array<out Annotation>,
        retrofit: Retrofit,
    ): Converter<ResponseBody, *>? = object : Converter<ResponseBody, Any?> {
        override fun convert(value: ResponseBody): Any? =
            value.use { parseEnvelope(json, it.string(), type) }
    }

    companion object {
        fun create(json: Json): SubsonicConverterFactory = SubsonicConverterFactory(json)
    }
}

/**
 * Разбор тела ответа: обёртка → статус → payload.
 * Внутренняя — используется конвертером и unit-тестами.
 */
@Suppress("UNCHECKED_CAST")
internal fun <T> parseEnvelope(json: Json, body: String, type: Type): T {
    val response = subsonicResponseOf(json, body)
        ?: throw SubsonicParseException("Нет обёртки subsonic-response в ответе сервера")
    if (response.isFailed()) {
        throw SubsonicApiException(response.errorCode(), response.errorMessage())
    }
    val elementSerializer = serializer(type) as KSerializer<T>
    return json.decodeFromJsonElement(elementSerializer, response)
}
