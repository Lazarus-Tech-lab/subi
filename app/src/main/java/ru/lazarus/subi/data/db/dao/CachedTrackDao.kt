package ru.lazarus.subi.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ru.lazarus.subi.data.db.entity.CachedTrackEntity

/** Доступ к реестру скачанных треков (все запросы ограничены областью сервера). */
@Dao
interface CachedTrackDao {
    /**
     * Все скачанные треки в порядке отображения: сначала лайкнутые в порядке
     * серверного списка избранного ([CachedTrackEntity.starredIndex], 0 — последний
     * лайкнутый), затем без позиции — по дате скачивания, свежие впереди.
     */
    @Query("SELECT * FROM cached_tracks WHERE serverKey = :scope ORDER BY starredIndex IS NULL, starredIndex ASC, downloadedAt DESC")
    fun observeAll(scope: String): Flow<List<CachedTrackEntity>>

    @Query("SELECT * FROM cached_tracks WHERE id = :id AND serverKey = :scope")
    suspend fun get(
        id: String,
        scope: String,
    ): CachedTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(track: CachedTrackEntity)

    @Query("DELETE FROM cached_tracks WHERE id = :id AND serverKey = :scope")
    suspend fun delete(
        id: String,
        scope: String,
    )

    @Query("DELETE FROM cached_tracks WHERE serverKey = :scope")
    suspend fun clear(scope: String)

    @Update
    suspend fun update(track: CachedTrackEntity)

    /** Пакетное обновление: Room выполнит все UPDATE в одной транзакции. */
    @Update
    suspend fun updateAll(tracks: List<CachedTrackEntity>)

    @Query("SELECT * FROM cached_tracks WHERE serverKey = :scope")
    suspend fun all(scope: String): List<CachedTrackEntity>

    @Query("SELECT filePath FROM cached_tracks WHERE serverKey = :scope")
    suspend fun paths(scope: String): List<String>

    @Query("SELECT COUNT(*) FROM cached_tracks WHERE id = :id AND serverKey = :scope")
    suspend fun count(
        id: String,
        scope: String,
    ): Int

    /** Однократная миграция записей старой схемы (serverKey = '') на текущий сервер. */
    @Query("UPDATE cached_tracks SET serverKey = :scope WHERE serverKey = ''")
    suspend fun adoptLegacy(scope: String)
}
