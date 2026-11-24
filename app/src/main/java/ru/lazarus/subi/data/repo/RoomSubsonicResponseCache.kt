package ru.lazarus.subi.data.repo

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ru.lazarus.subi.data.db.dao.ApiCacheDao
import ru.lazarus.subi.data.db.entity.ApiCacheEntity
import ru.lazarus.subi.subsonic.SubsonicResponseCache
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Хранит ответы API в Room и сообщает, когда данные пришли из кэша.
 *
 * Кэш ограничен [MAX_ENTRIES] последними ответами — случайные поиски не
 * должны вытеснять альбомы и избранное.
 */
@Singleton
class RoomSubsonicResponseCache
@Inject
constructor(
    private val dao: ApiCacheDao,
) : SubsonicResponseCache {
    private val _offline = MutableStateFlow(false)
    val offline: StateFlow<Boolean> = _offline.asStateFlow()

    private var writesSinceTrim = 0

    override fun get(key: String): String? = dao.get(key)

    override fun put(
        key: String,
        value: String,
    ) {
        dao.put(ApiCacheEntity(key = key, body = value))
        if (++writesSinceTrim >= TRIM_EVERY) {
            writesSinceTrim = 0
            dao.trim(MAX_ENTRIES)
        }
    }

    override fun onCacheHit() {
        _offline.value = true
    }

    override fun onNetworkSuccess() {
        _offline.value = false
    }

    private companion object {
        const val MAX_ENTRIES = 400
        const val TRIM_EVERY = 16
    }
}
