package ru.lazarus.subi.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ru.lazarus.subi.data.db.entity.CachedAlbumEntity

/** Доступ к кэшу полных данных альбомов (по области сервера). */
@Dao
interface CachedAlbumDao {
    @Query("SELECT * FROM cached_albums WHERE id = :id AND serverKey = :scope")
    suspend fun get(
        id: String,
        scope: String,
    ): CachedAlbumEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(album: CachedAlbumEntity)

    @Query("DELETE FROM cached_albums WHERE id = :id AND serverKey = :scope")
    suspend fun delete(
        id: String,
        scope: String,
    )

    @Query("DELETE FROM cached_albums WHERE serverKey = :scope")
    suspend fun clear(scope: String)

    @Query("UPDATE cached_albums SET serverKey = :scope WHERE serverKey = ''")
    suspend fun adoptLegacy(scope: String)
}
