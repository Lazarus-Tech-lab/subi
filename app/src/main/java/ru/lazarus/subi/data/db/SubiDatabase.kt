package ru.lazarus.subi.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import ru.lazarus.subi.data.db.dao.CachedTrackDao
import ru.lazarus.subi.data.db.entity.CachedTrackEntity

/**
 * Локальная БД приложения (docs/ARCHITECTURE.md §2, data/db).
 *
 * Пока хранит только реестр скачанных треков; в дальнейшем сюда добавится
 * кэш каталога (альбомы/артисты/плейлисты) и история поиска.
 */
@Database(
    entities = [CachedTrackEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class SubiDatabase : RoomDatabase() {
    abstract fun cachedTrackDao(): CachedTrackDao
}
