package ru.lazarus.subi.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Сессия Navidrome — клиент, который подключён к серверу (`/api/player`).
 * Navidrome хранит их как «players»: имя клиента, пользователь, IP,
 * время последнего обращения. Это ближайший аналог активных сессий.
 */
@Serializable
data class NavidromeSession(
    val client: String? = null,
    @SerialName("userName") val userName: String? = null,
    val ip: String? = null,
    val lastSeen: String? = null,
    val userAgent: String? = null,
) {
    /** ISO-8601 из ответа → читаемый «2026-11-22 10:15». */
    val lastSeenText: String
        get() = lastSeen?.replace('T', ' ')?.take(16).orEmpty()
}

/** Клиент Navidrome (для списка пользователей в профиле). */
@Serializable
data class NavidromeUser(
    @SerialName("userName") val userName: String = "",
    val email: String? = null,
    @SerialName("isAdmin") val admin: Boolean = false,
)
