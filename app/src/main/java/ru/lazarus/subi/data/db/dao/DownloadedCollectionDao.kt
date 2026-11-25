package ru.lazarus.subi.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ru.lazarus.subi.data.db.entity.DownloadedCollectionEntity

@Dao
interface DownloadedCollectionDao {
    @Query("SELECT * FROM downloaded_collections WHERE type = :type ORDER BY downloadedAt DESC")
    fun observeByType(type: String): Flow<List<DownloadedCollectionEntity>>

    @Query("SELECT * FROM downloaded_collections WHERE id = :id")
    suspend fun get(id: String): DownloadedCollectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(collection: DownloadedCollectionEntity)

    @Query("DELETE FROM downloaded_collections WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM downloaded_collections")
    suspend fun clear()
}
