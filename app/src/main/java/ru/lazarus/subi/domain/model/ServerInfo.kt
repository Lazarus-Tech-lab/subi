package ru.lazarus.subi.domain.model

/**
 * Активная сессия — то, что видит UI. Пароль сюда не попадает:
 * он остаётся в data-слое ([ru.lazarus.subi.data.subsonic.SessionStore]).
 */
data class Session(
    val serverUrl: String,
    val username: String,
)

/** Информация о сервере, полученная при входе (`ping` + `getMusicFolders`). */
data class ServerInfo(
    val serverVersion: String?,
    val apiVersion: String?,
    val openSubsonic: Boolean,
    val musicFolders: List<MusicFolder>,
)

/** Библиотека музыки (music folder) — фильтрация по ним появится позже. */
data class MusicFolder(
    val id: String,
    val name: String,
)
