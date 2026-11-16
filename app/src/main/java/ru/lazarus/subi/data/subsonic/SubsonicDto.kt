package ru.lazarus.subi.data.subsonic

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Модели ответов Subsonic (`f=json`, Фаза 1). Общая обёртка
 * `{"subsonic-response": {...}}` разворачивается конвертером
 * (см. [SubsonicConverterFactory]) — здесь только полезные поля.
 *
 * Неизвестные поля игнорируются (`ignoreUnknownKeys`) — так одинаково
 * работают и базовый API, и OpenSubsonic-расширения.
 */

/** Ответ `ping`: версии и признак OpenSubsonic. */
@Serializable
data class PingPayload(
    /** Строка (`"1.16.1"`) в базовом API; объект в OpenSubsonic. */
    val version: JsonElement? = null,
    val serverVersion: String? = null,
    val openSubsonic: Boolean? = null,
) {
    /** API-версия сервера независимо от формата `version`. */
    val apiVersion: String?
        get() = when (val v = version) {
            is JsonPrimitive -> v.contentOrNull
            is JsonObject -> (v["apiVersion"] as? JsonPrimitive)?.contentOrNull
            else -> null
        }
}

/** Библиотека музыки (`getMusicFolders`). */
@Serializable
data class MusicFolderDto(
    val id: String,
    val name: String? = null,
)

@Serializable
data class MusicFoldersPayload(
    val musicFolders: List<MusicFolderDto> = emptyList(),
)
