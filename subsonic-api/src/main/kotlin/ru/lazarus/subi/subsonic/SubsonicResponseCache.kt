package ru.lazarus.subi.subsonic

/**
 * Кэш ответов Subsonic API.
 *
 * Позволяет экранам работать офлайн: успешный JSON-ответ сохраняется под ключом
 * запроса, а при отсутствии сети возвращается вместо ошибки. Ключ включает
 * пользователя и параметры запроса, но не одноразовую соль/токен.
 */
interface SubsonicResponseCache {
    fun get(key: String): String?

    fun put(
        key: String,
        value: String,
    )

    /** Вызван после ответа из кэша (сети не было). */
    fun onCacheHit() = Unit

    /** Вызван после успешного ответа сервера. */
    fun onNetworkSuccess() = Unit
}
