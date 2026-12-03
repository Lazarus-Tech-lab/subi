package ru.lazarus.subi.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import ru.lazarus.subi.data.db.dao.CachedAlbumDao
import ru.lazarus.subi.data.db.dao.CachedPlaylistDao
import ru.lazarus.subi.data.db.dao.CachedTrackDao
import ru.lazarus.subi.data.db.dao.DownloadedCollectionDao
import ru.lazarus.subi.data.db.entity.CachedAlbumEntity
import ru.lazarus.subi.data.db.entity.CachedPlaylistEntity
import ru.lazarus.subi.data.db.entity.CachedTrackEntity
import ru.lazarus.subi.data.db.entity.DownloadedCollectionEntity

/**
 * Локальная БД приложения (docs/ARCHITECTURE.md §2, data/db).
 *
 * Пока хранит только реестр скачанных треков; в дальнейшем сюда добавится
 * кэш каталога (альбомы/артисты/плейлисты) и история поиска.
 */
@Database(
    entities = [
        CachedTrackEntity::class,
        DownloadedCollectionEntity::class,
        CachedAlbumEntity::class,
        CachedPlaylistEntity::class,
    ],
    version = 6,
    exportSchema = false,
)
abstract class SubiDatabase : RoomDatabase() {
    abstract fun cachedTrackDao(): CachedTrackDao

    abstract fun downloadedCollectionDao(): DownloadedCollectionDao

    abstract fun cachedAlbumDao(): CachedAlbumDao

    abstract fun cachedPlaylistDao(): CachedPlaylistDao
}

/** Добавлена таблица загруженных альбомов и плейлистов. */
val MIGRATION_1_2 =
    object : Migration(1, 2) {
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

/** Добавлена таблица полных данных скачанных альбомов. */
val MIGRATION_2_3 =
    object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS cached_albums (
                    `id` TEXT NOT NULL,
                    `json` TEXT NOT NULL,
                    `cachedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )
        }
    }

/** В кэше треков появился признак «лайкнут отдельно». */
val MIGRATION_3_4 =
    object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE cached_tracks ADD COLUMN `starred` INTEGER NOT NULL DEFAULT 0",
            )
        }
    }

/** Добавлена таблица полных данных скачанных плейлистов. */
val MIGRATION_4_5 =
    object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS cached_playlists (
                    `id` TEXT NOT NULL,
                    `json` TEXT NOT NULL,
                    `cachedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )
        }
    }

/** В кэше треков появилась позиция в серверном списке избранного. */
val MIGRATION_5_6 =
    object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE cached_tracks ADD COLUMN `starredIndex` INTEGER")
        }
    }
