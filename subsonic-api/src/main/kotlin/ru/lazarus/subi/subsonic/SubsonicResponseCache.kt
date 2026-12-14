package ru.lazarus.subi.subsonic

/**
 * Кэш ответов Subsonic API.
 *
 * Позволяет экранам работать офлайн: успешный JSON-ответ сохраняется под ключом
 * запроса, а при отсутствии сети возвращается вместо ошибки. Ключ включает
 * пользователя и параметры запроса, но не одноразовую соль/токен.
 */
interface SubsonicResponseCache {
    /** Любой сохранённый ответ, включая просроченный (fallback при потере сети). */
    fun get(key: String): String?

    /** Только свежий ответ; просроченный считается отсутствующим. */
    fun getFresh(key: String): String?

    fun put(
        key: String,
        value: String,
    )

    /** Счётчик инвалидаций: меняется после любой успешной мутации на сервере. */
    val invalidationVersion: Long

    /** Сбросить кэш после мутации: иначе `getStarred2`/`getAlbum` покажут старое состояние. */
    suspend fun invalidate()

    /** Вызван после ответа из кэша (сети не было или данные свежие). */
    fun onCacheHit() = Unit

    /** Вызван после успешного ответа сервера. */
    fun onNetworkSuccess() = Unit
}
