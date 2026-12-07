package ru.lazarus.subi.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ru.lazarus.subi.data.db.entity.ApiCacheEntity

/** Синхронный доступ: вызывается из OkHttp-перехватчика, не с главного потока. */
@Dao
interface ApiCacheDao {
    @Query("SELECT body FROM api_cache WHERE key = :key")
    fun get(key: String): String?

    /** Свежий ответ: просроченные записи считаются отсутствующими. */
    @Query("SELECT body FROM api_cache WHERE key = :key AND cachedAt >= :since")
    fun getFresh(
        key: String,
        since: Long,
    ): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun put(entry: ApiCacheEntity)

    /** Оставляем только последние N ответов — кэш не должен расти бесконечно. */
    @Query(
        "DELETE FROM api_cache WHERE key NOT IN " +
            "(SELECT key FROM api_cache ORDER BY cachedAt DESC LIMIT :keep)",
    )
    fun trim(keep: Int)

    @Query("DELETE FROM api_cache")
    fun clear()
}
