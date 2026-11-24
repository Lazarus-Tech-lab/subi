package ru.lazarus.subi.data.image

import coil3.ImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import ru.lazarus.subi.data.session.SessionStore
import ru.lazarus.subi.data.session.StoredSession
import ru.lazarus.subi.subsonic.AuthSigner
import java.io.IOException
import java.net.URLEncoder

/**
 * Fetcher для Subsonic-обложек: `getCoverArt?id=...&size=...`.
 *
 * Скачивает изображение по авторизованному URL и отдаёт его в пайплайн Coil
 * (декодирование — штатный BitmapFactoryDecoder).
 *
 * Авторизация добавляется query-параметрами Subsonic (`u`/`t`/`s`/`v`/`c`):
 * для binary-метода `getCoverArt` `f=json` не нужен (см. docs/subsonic-api.md §2, §8).
 *
 * Сессия читается на каждый fetch, поэтому после смены профиля (вход/выход)
 * подставляются актуальные сервер/токен.
 */
class SubsonicCoverArtFetcher(
    private val sessionStore: SessionStore,
    private val okHttpClient: OkHttpClient,
    private val data: Uri,
    private val options: Options,
) : Fetcher {
    override suspend fun fetch(): FetchResult? {
        val session = sessionStore.get() ?: return null
        val response: Response =
            okHttpClient
                .newCall(
                    Request
                        .Builder()
                        .url(authenticatedUrl(data, session))
                        .get()
                        .build(),
                ).execute()
        if (!response.isSuccessful) {
            throw IOException("getCoverArt: HTTP ${response.code}")
        }
        val body = response.body ?: throw IOException("getCoverArt: empty response body")
        return SourceFetchResult(
            source =
            ImageSource(
                source = body.source(),
                fileSystem = options.fileSystem,
            ),
            mimeType =
            response
                .header("Content-Type")
                ?.substringBefore(';')
                ?.takeIf { it.startsWith("image/") },
            dataSource = DataSource.NETWORK,
        )
    }

    /**
     * Строит URL с query-параметрами авторизации поверх полученного URI.
     *
     * Если URI уже подписан (содержит `u`/`t` — так приходят URL из
     * `SubsonicClient.coverArtUrl`/`url`), авторизация не добавляется:
     * иначе сервер получил бы дубли параметров.
     */
    private fun authenticatedUrl(
        uri: Uri,
        session: StoredSession,
    ): String {
        val existing = uri.query.orEmpty()
        val alreadySigned = existing.contains("u=") && existing.contains("t=")
        if (alreadySigned) return uri.toString()

        val salt = AuthSigner.newSalt()
        val query =
            buildString {
                if (existing.isNotBlank()) {
                    append(existing)
                    append('&')
                }
                append("u=").append(URLEncoder.encode(session.username, "UTF-8"))
                append("&t=").append(AuthSigner.token(session.password, salt))
                append("&s=").append(salt)
                append("&v=").append(AuthSigner.API_VERSION)
                append("&c=").append(AuthSigner.CLIENT_NAME)
            }
        return uri
            .newBuilder()
            .scheme(uri.scheme)
            .authority(uri.authority)
            .path(uri.path)
            .query(query)
            .build()
            .toString()
    }

    class Factory(
        private val sessionStore: SessionStore,
        private val okHttpClient: OkHttpClient,
    ) : Fetcher.Factory<Uri> {
        override fun create(
            data: Uri,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher? {
            // Локальные обложки из CoverCache (file://) отдаём штатному
            // Coil-фетчеру: он умеет читать файлы, а наш fetcher добавил бы
            // к file-URI query авторизации и сломал путь.
            val scheme = data.scheme?.lowercase()
            if (scheme != "http" && scheme != "https") return null
            return SubsonicCoverArtFetcher(sessionStore, okHttpClient, data, options)
        }
    }
}
