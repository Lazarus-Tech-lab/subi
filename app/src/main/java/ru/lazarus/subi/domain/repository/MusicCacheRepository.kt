package ru.lazarus.subi.domain.repository

import kotlinx.coroutines.flow.Flow
import ru.lazarus.subi.domain.model.DownloadedCollection
import ru.lazarus.subi.domain.model.PlaybackTrack

/**
 * Офлайн-кэш музыки (docs/PLAN.md, фаза 6).
 *
 * Скачанные треки хранятся на устройстве и могут играть без сети:
 * плеер берёт локальный URI, если он есть, иначе stream-URL сервера.
 */
interface MusicCacheRepository {

    /** Список скачанных треков (наблюдаемый). */
    fun cachedTracks(): Flow<List<PlaybackTrack>>

    /** Скачан ли трек. */
    suspend fun isCached(id: String): Boolean

    /** Локальный `file://` URI трека или `null`, если его нет на диске. */
    suspend fun localUri(id: String): String?

    /** Скачать трек целиком. При ошибке выбрасывает исключение. */
    suspend fun download(track: PlaybackTrack)

    /** Скачать, если ещё нет в кэше (для авто-кэша избранного). */
    suspend fun ensureCached(track: PlaybackTrack)

    /** Удалить трек из кэша (файл + запись в БД). */
    suspend fun remove(id: String)

    /** Загруженные альбомы и плейлисты. */
    fun downloadedAlbums(): Flow<List<DownloadedCollection>>
    fun downloadedPlaylists(): Flow<List<DownloadedCollection>>

    /** Отметить коллекцию как загруженную. */
    suspend fun markCollection(collection: DownloadedCollection)

    /** Удалить коллекцию из реестра. */
    suspend fun removeCollection(id: String)
}
