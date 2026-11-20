package ru.lazarus.subi.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ru.lazarus.subi.data.db.entity.CachedAlbumEntity

/** Доступ к кэшу полных данных альбомов. */
@Dao
interface CachedAlbumDao {

    @Query("SELECT * FROM cached_albums WHERE id = :id")
    suspend fun get(id: String): CachedAlbumEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(album: CachedAlbumEntity)

    @Query("DELETE FROM cached_albums WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM cached_albums")
    suspend fun clear()
}
