package ru.lazarus.subi.domain.repository

import kotlinx.coroutines.flow.Flow
import ru.lazarus.subi.domain.model.DownloadedCollection
import ru.lazarus.subi.domain.model.PlaybackTrack
import ru.lazarus.subi.subsonic.AlbumWithSongs
import ru.lazarus.subi.subsonic.PlaylistWithSongs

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

    /** Сохранить полные данные альбома (шапка + треки); false — не удалось. */
    suspend fun saveAlbum(album: AlbumWithSongs): Boolean

    /** Альбом из локального кэша или null. */
    suspend fun cachedAlbum(id: String): AlbumWithSongs?

    /**
     * Альбом для офлайн-открытия: полные данные из кэша, а при их отсутствии —
     * восстановление из реестра скачанных альбомов и самих скачанных треков.
     */
    suspend fun offlineAlbum(id: String): AlbumWithSongs?

    /** Сохранить полные данные плейлиста (шапка + треки); false — не удалось. */
    suspend fun savePlaylist(playlist: PlaylistWithSongs): Boolean

    /** Плейлист из локального кэша или null. */
    suspend fun cachedPlaylist(id: String): PlaylistWithSongs?

    /** Плейлист для офлайн-открытия: полные данные или восстановление из треков. */
    suspend fun offlinePlaylist(id: String): PlaylistWithSongs?

    /** Обновить признак лайка в сохранённых данных альбома. */
    suspend fun setAlbumStarred(
        id: String,
        starred: Boolean,
    )

    /** Удалить кэш плейлиста (при удалении плейлиста на сервере). */
    suspend fun deletePlaylistCache(id: String)

    /**
     * Обновить признак «лайкнут» и позицию в избранном по ids из сервера.
     *
     * @param ids id треков в порядке серверного списка `getStarred2`
     *   (первый элемент — последний лайкнутый); этот порядок повторяет
     *   офлайн-избранное.
     */
    suspend fun updateStarredIds(ids: List<String>)

    /** Лайк/анлайк одного трека (из плеера или уведомления). */
    suspend fun setTrackStarred(
        id: String,
        starred: Boolean,
    )

    /** Удалить весь офлайн-кэш: аудиофайлы и все записи в БД. */
    suspend fun clearAll()
}
