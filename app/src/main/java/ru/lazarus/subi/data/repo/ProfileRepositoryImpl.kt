package ru.lazarus.subi.data.repo

import ru.lazarus.subi.data.navidrome.NavidromeClient
import ru.lazarus.subi.data.session.SessionStore
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.model.NavidromeUser
import ru.lazarus.subi.domain.repository.ProfileRepository
import ru.lazarus.subi.domain.repository.ProfileSessionInfo
import ru.lazarus.subi.domain.repository.ProfileSnapshot
import ru.lazarus.subi.subsonic.SubsonicClient
import ru.lazarus.subi.subsonic.User
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Профиль поверх Subsonic-клиента, Navidrome Native API и [SessionStore].
 *
 * Navidrome: сессии и управление пользователями доступны только через
 * его собственный API (Subsonic-методы `changePassword`/`createUser`
 * там отдают 501); успешный пробный логин и есть признак сервера.
 */
@Singleton
class ProfileRepositoryImpl
@Inject
constructor(
    private val sessionStore: SessionStore,
    private val clientFactory: SubsonicClientFactory,
    private val navidrome: NavidromeClient,
) : ProfileRepository {
    override fun sessionInfo(): ProfileSessionInfo {
        val session = sessionStore.get() ?: return ProfileSessionInfo("", "", false)
        return ProfileSessionInfo(
            username = session.username,
            serverUrl = session.serverUrl,
            rememberPassword = session.rememberPassword,
        )
    }

    override suspend fun load(): ProfileSnapshot {
        val stored = sessionStore.get() ?: error("Нет активной сессии сервера")
        val client = client()

        // Navidrome: свой API — список сессий и управление пользователями
        if (navidrome.login()) {
            val sessions = runCatching { navidrome.sessions() }
            val nowPlaying = runCatching { client.getNowPlaying().entry }
            val users =
                runCatching { navidrome.users() }
                    .getOrDefault(emptyList())
                    .map { it.toSubsonicUser() }
            return ProfileSnapshot(
                isAdmin = navidrome.isAdmin,
                email = null,
                navidrome = true,
                sessions = sessions.getOrDefault(emptyList()),
                sessionsError = sessions.exceptionOrNull()?.message,
                nowPlaying = nowPlaying.getOrDefault(emptyList()),
                users = users,
            )
        }

        // Обычный Subsonic-сервер
        val user = runCatching { client.getUser(stored.username) }.getOrNull()
        val admin = user?.adminRole == true
        val users =
            if (admin) {
                runCatching { client.getUsers().user }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
        return ProfileSnapshot(
            isAdmin = admin,
            email = user?.email,
            navidrome = false,
            sessions = emptyList(),
            sessionsError = null,
            nowPlaying = emptyList(),
            users = users,
        )
    }

    override suspend fun changePassword(newPassword: String) {
        val session = sessionStore.get() ?: error("Нет активной сессии сервера")
        if (navidrome.login()) {
            navidrome.changePassword(newPassword, session.password)
        } else {
            client().changePassword(session.username, newPassword)
        }
        // Пароль подписывает запросы — сохраняем новый, иначе
        // последующие запросы пойдут со старым
        sessionStore.save(session.copy(password = newPassword))
        navidrome.invalidate()
    }

    override suspend fun createUser(
        username: String,
        password: String,
        email: String,
        admin: Boolean,
    ): List<User> {
        val client = client()
        if (navidrome.login()) {
            navidrome.createUser(username, password, email, admin)
            return runCatching { navidrome.users() }
                .getOrDefault(emptyList())
                .map { it.toSubsonicUser() }
        }
        client.createUser(
            username = username,
            password = password,
            email = email,
            adminRole = admin,
        )
        return runCatching { client.getUsers().user }.getOrDefault(emptyList())
    }

    override fun invalidate() = navidrome.invalidate()

    private fun client(): SubsonicClient = clientFactory.get() ?: error("Нет активной сессии сервера")

    /** Navidrome-пользователь → модель Subsonic, которую умеет показывать профиль. */
    private fun NavidromeUser.toSubsonicUser() = User(
        username = userName,
        email = email,
        adminRole = admin,
    )
}
