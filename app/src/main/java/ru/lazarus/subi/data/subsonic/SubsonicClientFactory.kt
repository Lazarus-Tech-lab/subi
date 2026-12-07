package ru.lazarus.subi.data.subsonic

import okhttp3.OkHttpClient
import ru.lazarus.subi.data.session.SessionStore
import ru.lazarus.subi.data.session.StoredSession
import ru.lazarus.subi.subsonic.SubsonicClient
import ru.lazarus.subi.subsonic.SubsonicResponseCache
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Единая точка создания [SubsonicClient] (самописный Retrofit-клиент,
 * модуль `subsonic-api`).
 *
 * Клиент создаётся один раз на связку `(serverUrl, username, password)` и
 * кэшируется: OkHttpClient держит connection pool, поэтому пересоздавать его
 * на каждый экран нельзя. При смене/выходе из сессии кэш сбрасывается
 * ([invalidate]).
 *
 * Здесь же собираются URL для «внешних» потребителей, которым нужна
 * авторизация, но не нужен запрос к API:
 * - обложки — Coil ([coverArtUrl]);
 * - поток воспроизведения — Media3 ([streamUrl]).
 */
@Singleton
class SubsonicClientFactory
@Inject
constructor(
    private val sessionStore: SessionStore,
    /** Из NetworkModule: в debug-сборке логирует запросы (диагностика сети). */
    private val okHttpClient: OkHttpClient,
    private val responseCache: SubsonicResponseCache,
) {
    private data class Key(
        val serverUrl: String,
        val username: String,
        val password: String,
    )

    private var cachedKey: Key? = null
    private var cachedClient: SubsonicClient? = null

    /**
     * Клиент сохранённой сессии.
     *
     * @return `null`, если сессии нет (пользователь не входил / вышел).
     */
    fun get(): SubsonicClient? = sessionStore.get()?.let { get(it) }

    /** Клиент для произвольного профиля (используется при входе — до сохранения сессии). */
    fun get(session: StoredSession): SubsonicClient = synchronized(this) {
        val key = Key(session.serverUrl, session.username, session.password)
        val cached = cachedClient
        if (cached != null && cachedKey == key) return cached

        cachedClient =
            SubsonicClient(
                baseUrl = session.serverUrl,
                user = session.username,
                password = session.password,
                clientName = CLIENT_NAME,
                httpClient = okHttpClient,
                responseCache = responseCache,
            )
        cachedKey = key
        cachedClient!!
    }

    /** Сбрасывает кэшированный клиент (выход из аккаунта, смена сервера). */
    fun invalidate() = synchronized(this) {
        cachedClient = null
        cachedKey = null
    }

    /**
     * Полный URL `getCoverArt` — для Coil.
     *
     * `signed = false` (по умолчанию для UI) даёт стабильный ключ кэша:
     * одноразовая подпись `t`/`s` менялась бы при каждом обращении и
     * сбивала бы disk-cache Coil. Авторизацию на такой URL накладывает
     * `SubsonicCoverArtFetcher` в момент загрузки.
     *
     * @return `null`, если обложка у сущности отсутствует или сессии нет.
     */
    fun coverArtUrl(
        coverArtId: String?,
        size: Int? = null,
        signed: Boolean = false,
    ): String? {
        if (coverArtId.isNullOrBlank()) return null
        return get()?.coverArtUrl(coverArtId, size, signed = signed)
    }

    /**
     * Скачать байты обложки напрямую (для постоянного кэша в `filesDir`).
     *
     * Блокирующий вызов (`ResponseBody.bytes()`) — вызывать на IO-диспетчере.
     *
     * @return `null`, если сессии нет.
     */
    suspend fun coverArtBytes(
        coverArtId: String,
        size: Int? = null,
    ): ByteArray? = get()?.getCoverArt(coverArtId, size)?.bytes()

    /**
     * URL потока `stream` с авторизацией — для Media3.
     *
     * `json = false`: binary-методу формат ответа не нужен (docs/subsonic-api.md §8).
     *
     * @return `null`, если сессии нет (плеер без сервера не работает).
     */
    fun streamUrl(id: String): String? = get()?.let { client ->
        client.url("stream", listOf("id" to id), json = false)
    }

    private companion object {
        const val CLIENT_NAME = "subi"
    }
}
