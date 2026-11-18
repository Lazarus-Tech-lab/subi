package ru.lazarus.subi.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import ru.lazarus.subi.data.db.dao.CachedTrackDao
import ru.lazarus.subi.data.db.dao.DownloadedCollectionDao
import ru.lazarus.subi.data.db.entity.CachedTrackEntity
import ru.lazarus.subi.data.db.entity.DownloadedCollectionEntity

/**
 * Локальная БД приложения (docs/ARCHITECTURE.md §2, data/db).
 *
 * Пока хранит только реестр скачанных треков; в дальнейшем сюда добавится
 * кэш каталога (альбомы/артисты/плейлисты) и история поиска.
 */
@Database(
    entities = [CachedTrackEntity::class, DownloadedCollectionEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class SubiDatabase : RoomDatabase() {
    abstract fun cachedTrackDao(): CachedTrackDao
    abstract fun downloadedCollectionDao(): DownloadedCollectionDao
}

/** Добавлена таблица загруженных альбомов и плейлистов. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS downloaded_collections (
                `id` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `coverArt` TEXT,
                `trackCount` INTEGER NOT NULL,
                `downloadedAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
    }
}
