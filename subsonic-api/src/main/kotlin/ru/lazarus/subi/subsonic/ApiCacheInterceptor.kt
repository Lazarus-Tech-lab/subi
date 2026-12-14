package ru.lazarus.subi.subsonic

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException

/**
 * Кэш JSON-ответов API на уровне OkHttp.
 *
 * Бинарные методы (stream/getCoverArt/download) не кэшируются — у них нет
 * `f=json`. Не кэшируются и мутации/проверка учётных данных: только read-only
 * запросы каталога из [CACHEABLE_ENDPOINTS].
 *
 * Свежий ответ отдаётся без сети; если он просрочен, запрос идёт на сервер,
 * а при потере сети возвращается просроченный ответ как last-resort.
 */
internal class ApiCacheInterceptor(
    private val cache: SubsonicResponseCache,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val key = cacheKeyFor(request) ?: return chain.proceed(request)

        cache.getFresh(key)?.let { fresh ->
            cache.onCacheHit()
            return cachedResponse(request, fresh)
        }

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
            // Сети нет: отдаём даже просроченный ответ, он лучше ошибки
            val stale = cache.get(key) ?: throw e
            cache.onCacheHit()
            cachedResponse(request, stale)
        }
    }

    private fun cachedResponse(
        request: Request,
        body: String,
    ): Response = Response
        .Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .message("OK")
        .header("Content-Type", "application/json; charset=utf-8")
        .header(HEADER_CACHE_HIT, "1")
        .body(body.toResponseBody(JSON_TYPE))
        .build()

    companion object {
        const val HEADER_CACHE_HIT = "X-Subi-From-Cache"
        private val JSON_TYPE = "application/json".toMediaType()

        /**
         * Только безопасные для повторного использования запросы каталога.
         * `ping` исключён: проверка учётных данных всегда должна идти на сервер.
         */
        private val CACHEABLE_ENDPOINTS =
            setOf(
                "getAlbumList2",
                "getStarred2",
                "getAlbum",
                "getArtist",
                "getArtists",
                "getGenres",
                "getPlaylists",
                "getPlaylist",
                // getRandomSongs намеренно НЕ кэшируется: ответ недетерминирован,
                // а ключ зависит только от параметров — одинаковый size=30 давал
                // бы 15 минут одну и ту же «случайную» пачку (лента сниппетов
                // шла по кругу). См. docs/CACHE.md §5.
                "getTopSongs",
                "getArtistInfo2",
                "getSong",
                "getMusicDirectory",
                "getIndexes",
                "search2",
                "search3",
            )

        /**
         * Ключ однозначно идентифицирует запрос, но не содержит одноразовых t/s/v/c:
         * `u` (пользователь) оставляем, чтобы разные аккаунты не делили кэш.
         */
        private fun cacheKeyFor(request: Request): String? {
            val url = request.url
            val eligible =
                request.method == "GET" &&
                    url.queryParameter("f") == "json" &&
                    url.encodedPath.substringAfterLast('/') in CACHEABLE_ENDPOINTS
            if (!eligible) return null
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
