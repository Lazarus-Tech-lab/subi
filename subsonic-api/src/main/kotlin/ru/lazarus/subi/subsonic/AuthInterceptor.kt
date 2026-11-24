package ru.lazarus.subi.subsonic

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Добавляет к каждому запросу обязательные параметры авторизации Subsonic:
 * `u`, `t`, `s`, `v`, `c`, `f=json`.
 *
 * Соль генерируется заново на каждый запрос.
 */
class AuthInterceptor(
    private val username: String,
    private val password: String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val salt = AuthSigner.newSalt()
        val url =
            chain
                .request()
                .url
                .newBuilder()
                .addQueryParameter("u", username)
                .addQueryParameter("t", AuthSigner.token(password, salt))
                .addQueryParameter("s", salt)
                .addQueryParameter("v", AuthSigner.API_VERSION)
                .addQueryParameter("c", AuthSigner.CLIENT_NAME)
                .addQueryParameter("f", "json")
                .build()
        return chain.proceed(
            chain
                .request()
                .newBuilder()
                .url(url)
                .build(),
        )
    }
}

/** Ошибка парсинга ответа сервера (битый JSON, нет обёртки). */
class SubsonicParseException(
    message: String,
) : Exception(message)
