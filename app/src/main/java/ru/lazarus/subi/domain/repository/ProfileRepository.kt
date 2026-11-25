package ru.lazarus.subi.domain.repository

/** Данные активной сессии для отображения на экране профиля. */
data class ProfileSessionInfo(
    val username: String,
    val serverUrl: String,
    /** «Запомнить пароль» — иначе сессия живёт только до перезапуска процесса. */
    val rememberPassword: Boolean,
)

/**
 * Снимок данных профиля: сервер Navidrome отдаёт сессии и пользователей
 * своим API, обычный Subsonic — методами `getUser`/`getUsers`.
 */
data class ProfileSnapshot(
    /** Текущий пользователь — админ (доступно управление пользователями). */
    val isAdmin: Boolean,
    val email: String?,
    /** Navidrome: аккаунт распознан через его собственный API. */
    val navidrome: Boolean,
    /** Активные сессии Navidrome (клиенты, подключённые к серверу). */
    val sessions: List<ru.lazarus.subi.domain.model.NavidromeSession>,
    val sessionsError: String?,
    /** Что играют сейчас (Subsonic getNowPlaying) — для подписи к сессиям. */
    val nowPlaying: List<ru.lazarus.subi.subsonic.NowPlayingEntry>,
    /** Пользователи сервера — заполняется только для админа. */
    val users: List<ru.lazarus.subi.subsonic.User>,
)

/**
 * Профиль: данные сессии, аккаунт с сервера, смена пароля и
 * управление пользователями (Subsonic + Navidrome Native API).
 */
interface ProfileRepository {
    /** Данные локального хранилища — для шапки экрана (синхронно). */
    fun sessionInfo(): ProfileSessionInfo

    /** Аккаунт и списки с сервера; при отсутствии сессии бросает ошибку. */
    suspend fun load(): ProfileSnapshot

    /**
     * Смена пароля: Navidrome — через Native API (там нужен текущий пароль),
     * остальные серверы — через Subsonic. После успеха новый пароль
     * сохраняется в хранилище — им подписываются последующие запросы.
     */
    suspend fun changePassword(newPassword: String)

    /** Создание пользователя (только для админа); возвращает свежий список. */
    suspend fun createUser(
        username: String,
        password: String,
        email: String,
        admin: Boolean,
    ): List<ru.lazarus.subi.subsonic.User>

    /** Сбросить кэшированные клиенты (выход из аккаунта). */
    fun invalidate()
}
