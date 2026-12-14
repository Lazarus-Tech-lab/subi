package ru.lazarus.subi.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Клиент Navidrome (для списка пользователей в профиле). */
@Serializable
data class NavidromeUser(
    @SerialName("userName") val userName: String = "",
    val email: String? = null,
    @SerialName("isAdmin") val admin: Boolean = false,
)
