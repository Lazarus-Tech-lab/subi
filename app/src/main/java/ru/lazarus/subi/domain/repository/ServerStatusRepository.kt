package ru.lazarus.subi.domain.repository

/** Доступность сервера при входе в приложение (docs/UX.md §6.2). */
interface ServerStatusRepository {
    /** `true`, если сервер ответил на `ping`. */
    suspend fun ping(): Boolean
}
