package ru.lazarus.subi.data.repo

import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import ru.lazarus.subi.core.util.ServerUrl
import ru.lazarus.subi.data.subsonic.SessionStore
import ru.lazarus.subi.data.subsonic.StoredSession
import ru.lazarus.subi.data.subsonic.SubsonicApiException
import ru.lazarus.subi.data.subsonic.SubsonicClient
import ru.lazarus.subi.data.subsonic.parseSubsonicError
import ru.lazarus.subi.domain.model.MusicFolder
import ru.lazarus.subi.domain.model.ServerInfo
import ru.lazarus.subi.domain.model.Session
import ru.lazarus.subi.domain.repository.ApiErrorKind
import ru.lazarus.subi.domain.repository.AuthRepository
import ru.lazarus.subi.domain.repository.LoginError
import ru.lazarus.subi.domain.repository.LoginResult

/**
 * Вход через `ping`: нормализация URL → проверка учётных данных →
 * best-effort `getMusicFolders` → сохранение профиля сервера.
 *
 * Сессия читается из [SessionStore] синхронно при создании — стартовый
 * маршрут навигации не мерцает (docs/ARCHITECTURE.md §4.3).
 */
@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val subsonicClient: SubsonicClient,
    private val sessionStore: SessionStore,
    private val json: Json,
) : AuthRepository {

    private val _session = MutableStateFlow(
        sessionStore.get()?.let { Session(serverUrl = it.serverUrl, username = it.username) },
    )
    override val session: StateFlow<Session?> = _session.asStateFlow()

    override suspend fun login(
        serverUrl: String,
        username: String,
        password: String,
        rememberPassword: Boolean,
    ): LoginResult {
        val normalizedUrl = ServerUrl.normalize(serverUrl)
            ?: return failure(ApiErrorKind.InvalidUrl)
        if (username.isBlank() || password.isBlank()) {
            return failure(ApiErrorKind.MissingParameter)
        }

        val api = subsonicClient.api(normalizedUrl, username, password)
        return try {
            val ping = api.ping()
            // Список библиотек не критичен для входа — при отказе просто пустой
            val folders = try {
                api.getMusicFolders().musicFolders.map {
                    MusicFolder(id = it.id, name = it.name ?: it.id)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }

            sessionStore.save(
                StoredSession(
                    serverUrl = normalizedUrl,
                    username = username,
                    password = password,
                    rememberPassword = rememberPassword,
                ),
            )
            _session.value = Session(serverUrl = normalizedUrl, username = username)

            LoginResult.Success(
                ServerInfo(
                    serverVersion = ping.serverVersion,
                    apiVersion = ping.apiVersion,
                    openSubsonic = ping.openSubsonic ?: false,
                    musicFolders = folders,
                ),
            )
        } catch (e: SubsonicApiException) {
            LoginResult.Failure(LoginError(kind = e.kind, serverMessage = e.message))
        } catch (e: HttpException) {
            httpFailure(e)
        } catch (e: IOException) {
            failure(ApiErrorKind.Network)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Непредвиденное (битый JSON, сбой сериализации и т.п.)
            failure(ApiErrorKind.Generic, serverMessage = e.message)
        }
    }

    override fun logout() {
        sessionStore.clear()
        _session.value = null
    }

    /** Не-2xx ответ: пробуем вытащить код ошибки Subsonic из тела. */
    private fun httpFailure(e: HttpException): LoginResult {
        val body = runCatching { e.response()?.errorBody()?.use { it.string() } }.getOrNull()
        val apiError = parseSubsonicError(json, body)
        return if (apiError != null) {
            LoginResult.Failure(LoginError(kind = apiError.kind, serverMessage = apiError.message))
        } else {
            failure(ApiErrorKind.Generic, serverMessage = "HTTP ${e.code()}")
        }
    }

    private fun failure(kind: ApiErrorKind, serverMessage: String? = null): LoginResult =
        LoginResult.Failure(LoginError(kind = kind, serverMessage = serverMessage))
}
