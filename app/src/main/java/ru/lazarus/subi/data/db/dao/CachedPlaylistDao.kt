package ru.lazarus.subi.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ru.lazarus.subi.data.db.entity.CachedPlaylistEntity

/** Доступ к кэшу полных данных плейлистов (по области сервера). */
@Dao
interface CachedPlaylistDao {
    @Query("SELECT * FROM cached_playlists WHERE id = :id AND serverKey = :scope")
    suspend fun get(
        id: String,
        scope: String,
    ): CachedPlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlist: CachedPlaylistEntity)

    @Query("DELETE FROM cached_playlists WHERE id = :id AND serverKey = :scope")
    suspend fun delete(
        id: String,
        scope: String,
    )

    @Query("DELETE FROM cached_playlists WHERE serverKey = :scope")
    suspend fun clear(scope: String)

    @Query("UPDATE cached_playlists SET serverKey = :scope WHERE serverKey = ''")
    suspend fun adoptLegacy(scope: String)
}
