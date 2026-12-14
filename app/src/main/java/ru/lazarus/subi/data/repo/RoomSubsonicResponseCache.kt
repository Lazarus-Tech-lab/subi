package ru.lazarus.subi.data.repo

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import ru.lazarus.subi.data.db.dao.ApiCacheDao
import ru.lazarus.subi.data.db.entity.ApiCacheEntity
import ru.lazarus.subi.data.session.SessionStore
import ru.lazarus.subi.data.session.cacheScope
import ru.lazarus.subi.subsonic.SubsonicResponseCache
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Хранит ответы API в Room и сообщает, когда данные пришли из кэша.
 *
 * Ключ дополнительно префиксуется областью (сервер, пользователь), а сам URL
 * запроса уже содержит адрес сервера. Кэш ограничен [MAX_ENTRIES] последними
 * ответами — случайные поиски не должны вытеснять альбомы и избранное.
 * Свежим считается ответ не старше [TTL_MS]; просроченный остаётся как
 * last-resort для офлайна.
 */
@Singleton
class RoomSubsonicResponseCache
@Inject
constructor(
    private val dao: ApiCacheDao,
    private val sessionStore: SessionStore,
) : SubsonicResponseCache {
    private val _offline = MutableStateFlow(false)
    val offline: StateFlow<Boolean> = _offline.asStateFlow()

    private var writesSinceTrim = 0
    private val version = AtomicLong(0)

    override val invalidationVersion: Long get() = version.get()

    private fun scoped(key: String): String = "${cacheScope(sessionStore.get()).ifEmpty { "none" }}|$key"

    override fun get(key: String): String? = dao.get(scoped(key))

    override fun getFresh(key: String): String? = dao.getFresh(scoped(key), System.currentTimeMillis() - TTL_MS)

    override fun put(
        key: String,
        value: String,
    ) {
        dao.put(ApiCacheEntity(key = scoped(key), body = value))
        if (++writesSinceTrim >= TRIM_EVERY) {
            writesSinceTrim = 0
            dao.trim(MAX_ENTRIES)
        }
    }

    override suspend fun invalidate() = withContext(Dispatchers.IO) {
        dao.clear()
        version.incrementAndGet()
        _offline.value = false
    }

    override fun onCacheHit() {
        _offline.value = true
    }

    override fun onNetworkSuccess() {
        _offline.value = false
    }

    private companion object {
        /** 15 минут: каталог меняется редко, но избранное должно обновляться без перезапуска. */
        const val TTL_MS = 15L * 60 * 1000
        const val MAX_ENTRIES = 400
        const val TRIM_EVERY = 16
    }
}
