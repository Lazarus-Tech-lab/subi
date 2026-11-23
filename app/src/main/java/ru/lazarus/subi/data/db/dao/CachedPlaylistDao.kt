package ru.lazarus.subi.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ru.lazarus.subi.data.db.entity.CachedPlaylistEntity

/** Доступ к кэшу полных данных плейлистов. */
@Dao
interface CachedPlaylistDao {

    @Query("SELECT * FROM cached_playlists WHERE id = :id")
    suspend fun get(id: String): CachedPlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlist: CachedPlaylistEntity)

    @Query("DELETE FROM cached_playlists WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM cached_playlists")
    suspend fun clear()
}
