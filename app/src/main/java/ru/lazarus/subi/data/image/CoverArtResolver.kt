package ru.lazarus.subi.data.image

import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Единая точка работы с обложками: локальный файл если он уже скачан,
 * иначе сетевой URL (без подписи — стабильный ключ кэша Coil).
 *
 * Вызов [ensure] кладёт обложку в постоянный кэш `filesDir/covers`, чтобы
 * она оставалась доступной без сети (каталог, избранное, плеер).
 */
@Singleton
class CoverArtResolver
@Inject
constructor(
    private val coverCache: CoverCache,
    private val clientFactory: SubsonicClientFactory,
) {
    fun model(
        coverArtId: String?,
        size: Int = 300,
    ): String? = coverCache.localUri(coverArtId)
        ?: clientFactory.coverArtUrl(coverArtId, size, signed = false)

    suspend fun ensure(
        coverArtId: String?,
        size: Int = 300,
    ) {
        if (coverArtId.isNullOrBlank()) return
        runCatching { coverCache.ensure(coverArtId, size) }
    }
}
