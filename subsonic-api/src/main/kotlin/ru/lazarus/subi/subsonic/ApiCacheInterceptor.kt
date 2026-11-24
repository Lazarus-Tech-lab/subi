package ru.lazarus.subi.subsonic

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException

/**
 * Кэш JSON-ответов API на уровне OkHttp.
 *
 * Бинарные методы (stream/getCoverArt/download) не кэшируются — у них нет
 * `f=json`, поэтому в кэш попадают только «catalogue»-ответы.
 */
internal class ApiCacheInterceptor(
    private val cache: SubsonicResponseCache,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val key = cacheKeyFor(request) ?: return chain.proceed(request)

        return try {
            val response = chain.proceed(request)
            val body = response.body
            if (response.isSuccessful && body != null) {
                val bytes = body.bytes()
                val text = String(bytes, Charsets.UTF_8)
                // Ошибки Subsonic приходят с HTTP 200 — их кэшировать нельзя
                if (text.contains("\"status\":\"ok\"")) {
                    cache.put(key, text)
                    cache.onNetworkSuccess()
                }
                return response
                    .newBuilder()
                    .body(bytes.toResponseBody(body.contentType()))
                    .build()
            }
            response
        } catch (e: IOException) {
            val cached = cache.get(key)
            if (cached != null) {
                cache.onCacheHit()
                Response
                    .Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Type", "application/json; charset=utf-8")
                    .header(HEADER_CACHE_HIT, "1")
                    .body(cached.toResponseBody(JSON_TYPE))
                    .build()
            } else {
                throw e
            }
        }
    }

    companion object {
        const val HEADER_CACHE_HIT = "X-Subi-From-Cache"
        private val JSON_TYPE = "application/json".toMediaType()

        /**
         * Ключ однозначно идентифицирует запрос, но не содержит одноразовых t/s/v/c:
         * `u` (пользователь) оставляем, чтобы разные аккаунты не делили кэш.
         */
        private fun cacheKeyFor(request: okhttp3.Request): String? {
            val url = request.url
            if (url.queryParameter("f") != "json") return null
            val stable =
                url
                    .newBuilder()
                    .removeAllQueryParameters("t")
                    .removeAllQueryParameters("s")
                    .removeAllQueryParameters("v")
                    .removeAllQueryParameters("c")
                    .build()
            return "${request.method} $stable"
        }
    }
}
