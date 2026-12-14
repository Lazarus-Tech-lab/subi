package ru.lazarus.subi.data.navidrome

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import ru.lazarus.subi.data.session.SessionStore
import ru.lazarus.subi.domain.model.NavidromeUser
import ru.lazarus.subi.subsonic.SubsonicResponseCache
import java.io.File
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Клиент собственного API Navidrome (не Subsonic).
 *
 * Зачем: в Navidrome сессии (`/api/player`) и управление пользователями
 * доступны только через Native API с JWT; Subsonic-методы
 * `changePassword`/`createUser` там отдают 501. Логин на `/auth/login`
 * по сохранённым логину/паролю serves и как проверка «это Navidrome».
 */
@Suppress("TooManyFunctions")
@Singleton
class NavidromeClient
@Inject
constructor(
    private val okHttpClient: OkHttpClient,
    private val sessionStore: SessionStore,
    private val json: Json,
    private val responseCache: SubsonicResponseCache,
) {
    @Volatile private var token: String? = null

    @Volatile private var tokenOwner: String? = null

    @Volatile private var userId: String? = null

    @Volatile private var admin: Boolean = false

    val isAdmin: Boolean get() = admin
    val currentUserId: String? get() = userId

    /** Пробный логин: true, если сервер — Navidrome и данные верны. */
    suspend fun login(): Boolean = runCatching {
        val session = sessionStore.get() ?: error("Нет активной сессии сервера")
        val text =
            request(
                method = "POST",
                url = "${baseUrl()}/auth/login",
                body = json.encodeToString(LoginRequest(session.username, session.password)),
            )
        val response = json.decodeFromString<LoginResponse>(text)
        if (response.token.isBlank()) error("Пустой токен Navidrome")
        token = response.token
        tokenOwner = session.username
        userId = response.id
        admin = response.isAdmin
        true
    }.getOrElse { error ->
        Log.w(TAG, "Navidrome login: ${error.message}")
        invalidate()
        false
    }

    /** Сбросить токен (смена пароля, выход, новая сессия). */
    fun invalidate() {
        token = null
        tokenOwner = null
        userId = null
        admin = false
    }

    /** Пользователи сервера (не-админу API вернёт 403). */
    suspend fun users(): List<NavidromeUser> {
        val text = request("GET", "${baseUrl()}/api/user/", auth = true)
        return json.decodeFromString<List<NavidromeUser>>(text)
    }

    /** Смена пароля текущего пользователя (Navidrome требует текущий пароль). */
    suspend fun changePassword(
        newPassword: String,
        currentPassword: String,
    ) {
        val id = userId ?: error("Нет профиля Navidrome")
        val body =
            buildJsonObject {
                put("password", newPassword)
                put("currentPassword", currentPassword)
            }.toString()
        request("PUT", "${baseUrl()}/api/user/$id", body = body, auth = true)
        // Navidrome bump'ит token_epoch — наш JWT больше не действует
        invalidate()
    }

    /** Создание пользователя (только админ). */
    suspend fun createUser(
        username: String,
        password: String,
        email: String,
        isAdmin: Boolean,
    ) {
        val body =
            buildJsonObject {
                put("userName", username)
                put("name", username)
                put("email", email)
                put("isAdmin", isAdmin)
                put("password", password)
            }.toString()
        request("POST", "${baseUrl()}/api/user/", body = body, auth = true)
    }

    // ─── Плейлисты: операции, которых нет в Subsonic API ───────────────────

    /** Загрузить свою обложку плейлиста (multipart-поле `image`). */
    suspend fun uploadPlaylistImage(
        playlistId: String,
        image: File,
    ) {
        val body =
            MultipartBody
                .Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("image", image.name, image.asRequestBody("image/jpeg".toMediaType()))
                .build()
        request("POST", "${baseUrl()}/api/playlist/${encode(playlistId)}/image", body, auth = true)
        responseCache.invalidate()
    }

    /** Удалить свою обложку плейлиста. */
    suspend fun removePlaylistImage(playlistId: String) {
        request("DELETE", "${baseUrl()}/api/playlist/${encode(playlistId)}/image", auth = true)
        responseCache.invalidate()
    }

    /**
     * Переставить трек: [from] / [to] — 0-based индексы списка. Navidrome
     * работает с 1-based позициями строк плейлиста (`playlist_tracks.id`),
     * поэтому добавляем единицу и в путь, и в `insert_before`.
     */
    suspend fun reorderPlaylistTrack(
        playlistId: String,
        from: Int,
        to: Int,
    ) {
        val body = buildJsonObject { put("insert_before", (to + 1).toString()) }.toString()
        request(
            "PUT",
            "${baseUrl()}/api/playlist/${encode(playlistId)}/tracks/${from + 1}",
            body,
            auth = true,
        )
        responseCache.invalidate()
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private suspend fun baseUrl(): String = sessionStore.get()?.serverUrl?.trimEnd('/') ?: error("Нет активной сессии сервера")

    private suspend fun request(
        method: String,
        url: String,
        body: String? = null,
        auth: Boolean = false,
    ): String = request(method, url, body?.toRequestBody(JSON_TYPE), auth)

    private suspend fun request(
        method: String,
        url: String,
        body: RequestBody?,
        auth: Boolean,
    ): String = withContext(Dispatchers.IO) {
        val builder =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")

        if (auth) {
            val session = sessionStore.get() ?: error("Нет активной сессии сервера")
            val active =
                token?.takeIf { tokenOwner == session.username }
                    ?: run {
                        if (!login()) error("Не удалось войти в Navidrome")
                        token ?: error("Не удалось получить токен Navidrome")
                    }
            builder.header("X-ND-Authorization", "Bearer $active")
        }

        builder.method(method, body)

        okHttpClient.newCall(builder.build()).execute().use { response ->
            val text = response.body.string()
            if (!response.isSuccessful) {
                throw IllegalStateException("Navidrome ${response.code}: ${text.take(160)}")
            }
            text
        }
    }

    @Serializable
    private data class LoginRequest(
        val username: String,
        val password: String,
    )

    @Serializable
    private data class LoginResponse(
        val token: String = "",
        val id: String? = null,
        val username: String? = null,
        val isAdmin: Boolean = false,
    )

    private companion object {
        const val TAG = "SubiNavidrome"
        val JSON_TYPE = "application/json".toMediaType()
    }
}
