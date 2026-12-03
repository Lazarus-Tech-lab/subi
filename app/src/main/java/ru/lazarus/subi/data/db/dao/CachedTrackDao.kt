package ru.lazarus.subi.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ru.lazarus.subi.data.db.entity.CachedTrackEntity

/** Доступ к реестру скачанных треков. */
@Dao
interface CachedTrackDao {
    /**
     * Все скачанные треки в порядке отображения: сначала лайкнутые в порядке
     * серверного списка избранного ([starredIndex], 0 — последний лайкнутый),
     * затем без позиции (ещё не синхронизированные) — по дате скачивания,
     * свежие впереди. Остальные треки — по дате скачивания, свежие впереди.
     */
    @Query("SELECT * FROM cached_tracks ORDER BY starredIndex IS NULL, starredIndex ASC, downloadedAt DESC")
    fun observeAll(): Flow<List<CachedTrackEntity>>

    @Query("SELECT * FROM cached_tracks WHERE id = :id")
    suspend fun get(id: String): CachedTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(track: CachedTrackEntity)

    @Query("DELETE FROM cached_tracks WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM cached_tracks")
    suspend fun clear()

    @androidx.room.Update
    suspend fun update(track: CachedTrackEntity)

    @Query("SELECT * FROM cached_tracks")
    suspend fun all(): List<CachedTrackEntity>

    @Query("SELECT COUNT(*) FROM cached_tracks WHERE id = :id")
    suspend fun count(id: String): Int
}
