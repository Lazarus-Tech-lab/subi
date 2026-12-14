package ru.lazarus.subi.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ru.lazarus.subi.data.db.entity.DownloadedCollectionEntity

/** Реестр загруженных альбомов и плейлистов (по области сервера). */
@Dao
interface DownloadedCollectionDao {
    @Query("SELECT * FROM downloaded_collections WHERE type = :type AND serverKey = :scope ORDER BY downloadedAt DESC")
    fun observeByType(
        type: String,
        scope: String,
    ): Flow<List<DownloadedCollectionEntity>>

    @Query("SELECT * FROM downloaded_collections WHERE id = :id AND serverKey = :scope")
    suspend fun get(
        id: String,
        scope: String,
    ): DownloadedCollectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(collection: DownloadedCollectionEntity)

    @Query("DELETE FROM downloaded_collections WHERE id = :id AND serverKey = :scope")
    suspend fun delete(
        id: String,
        scope: String,
    )

    @Query("DELETE FROM downloaded_collections WHERE serverKey = :scope")
    suspend fun clear(scope: String)

    @Query("UPDATE downloaded_collections SET serverKey = :scope WHERE serverKey = ''")
    suspend fun adoptLegacy(scope: String)
}
