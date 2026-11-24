package ru.lazarus.subi.data.repo

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.OkHttpClient
import retrofit2.HttpException
import ru.lazarus.subi.core.util.ServerUrl
import ru.lazarus.subi.data.session.SessionStore
import ru.lazarus.subi.data.session.StoredSession
import ru.lazarus.subi.domain.model.MusicFolder
import ru.lazarus.subi.domain.model.ServerInfo
import ru.lazarus.subi.domain.model.Session
import ru.lazarus.subi.domain.repository.ApiErrorKind
import ru.lazarus.subi.domain.repository.AuthRepository
import ru.lazarus.subi.domain.repository.LoginError
import ru.lazarus.subi.domain.repository.LoginResult
import ru.lazarus.subi.subsonic.SubsonicClient
import ru.lazarus.subi.subsonic.SubsonicException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Вход через `ping`: нормализация URL → проверка учётных данных →
 * best-effort `getMusicFolders` → сохранение профиля сервера.
 *
 * Сессия читается из [SessionStore] синхронно при создании — стартовый
 * маршрут навигации не мерцает (docs/ARCHITECTURE.md §4.3).
 */
@Singleton
class AuthRepositoryImpl
@Inject
constructor(
    private val json: Json,
    private val sessionStore: SessionStore,
    /** Из NetworkModule: в debug логирует запросы входа. */
    private val okHttpClient: OkHttpClient,
) : AuthRepository {
    private val _session =
        MutableStateFlow(
            sessionStore.get()?.let { Session(serverUrl = it.serverUrl, username = it.username) },
        )
    override val session: StateFlow<Session?> = _session.asStateFlow()

    override suspend fun login(
        serverUrl: String,
        username: String,
        password: String,
        rememberPassword: Boolean,
    ): LoginResult {
        val normalizedUrl =
            ServerUrl.normalize(serverUrl)
                ?: return failure(ApiErrorKind.InvalidUrl)
        if (username.isBlank() || password.isBlank()) {
            return failure(ApiErrorKind.MissingParameter)
        }

        // Клиент создаётся с конкретными учётными данными для каждого login
        val api =
            SubsonicClient(
                baseUrl = normalizedUrl,
                user = username,
                password = password,
                httpClient = okHttpClient,
            ).api

        return try {
            val ping = api.ping()
            // Список библиотек не критичен для входа — при отказе просто пустой
            val folders =
                try {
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
        } catch (e: SubsonicException) {
            LoginResult.Failure(
                LoginError(
                    kind = e.code.toDomainErrorKind(),
                    serverMessage = e.message,
                ),
            )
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
        val apiError = parseSubsonicError(body)
        return if (apiError != null) {
            LoginResult.Failure(
                LoginError(
                    kind = apiError.code.toDomainErrorKind(),
                    serverMessage = apiError.message,
                ),
            )
        } else {
            failure(ApiErrorKind.Generic, serverMessage = "HTTP ${e.code()}")
        }
    }

    /** Разобрать ошибку Subsonic из тела HTTP-ответа. */
    private fun parseSubsonicError(body: String?): SubsonicException? {
        if (body.isNullOrBlank()) return null
        return try {
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            val response = root["subsonic-response"] as? JsonObject ?: return null
            val status = (response["status"] as? JsonPrimitive)?.contentOrNull
            if (status != "failed") return null
            val errorObj = response["error"] as? JsonObject ?: return null
            val code = ((errorObj["code"] as? JsonPrimitive)?.content?.toIntOrNull()) ?: 0
            val message = (errorObj["message"] as? JsonPrimitive)?.contentOrNull
            SubsonicException(code, message)
        } catch (e: Exception) {
            null
        }
    }

    private fun failure(
        kind: ApiErrorKind,
        serverMessage: String? = null,
    ): LoginResult = LoginResult.Failure(LoginError(kind = kind, serverMessage = serverMessage))
}

/** Коды ошибок Subsonic → доменный ApiErrorKind. */
private fun Int.toDomainErrorKind(): ApiErrorKind = when (this) {
    10 -> ApiErrorKind.MissingParameter
    20, 30 -> ApiErrorKind.IncompatibleVersion
    40 -> ApiErrorKind.WrongCredentials
    41 -> ApiErrorKind.TokenUnsupported
    50 -> ApiErrorKind.Forbidden
    60 -> ApiErrorKind.TrialExpired
    70 -> ApiErrorKind.NotFound
    else -> ApiErrorKind.Generic
}
