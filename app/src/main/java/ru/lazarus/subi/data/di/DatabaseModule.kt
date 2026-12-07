package ru.lazarus.subi.data.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ru.lazarus.subi.data.db.MIGRATION_1_2
import ru.lazarus.subi.data.db.MIGRATION_2_3
import ru.lazarus.subi.data.db.MIGRATION_3_4
import ru.lazarus.subi.data.db.MIGRATION_4_5
import ru.lazarus.subi.data.db.MIGRATION_5_6
import ru.lazarus.subi.data.db.MIGRATION_6_7
import ru.lazarus.subi.data.db.SubiDatabase
import ru.lazarus.subi.data.db.dao.ApiCacheDao
import ru.lazarus.subi.data.db.dao.CachedAlbumDao
import ru.lazarus.subi.data.db.dao.CachedPlaylistDao
import ru.lazarus.subi.data.db.dao.CachedTrackDao
import ru.lazarus.subi.data.db.dao.DownloadedCollectionDao
import javax.inject.Singleton

/** Room и DAO — синглтоны на всём времени жизни процесса. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): SubiDatabase = Room
        .databaseBuilder(context, SubiDatabase::class.java, "subi.db")
        .addMigrations(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
        )
        // БД — локальный кэш скачанного. Если поверх свежей сборки ставится
        // более старая схема (например 4 → 2), без этого приложение падает
        // на старте с IllegalStateException «migration not found».
        .fallbackToDestructiveMigrationOnDowngrade()
        .build()

    @Provides
    @Singleton
    fun provideCachedTrackDao(database: SubiDatabase): CachedTrackDao = database.cachedTrackDao()

    @Provides
    @Singleton
    fun provideDownloadedCollectionDao(database: SubiDatabase): DownloadedCollectionDao = database.downloadedCollectionDao()

    @Provides
    @Singleton
    fun provideCachedAlbumDao(database: SubiDatabase): CachedAlbumDao = database.cachedAlbumDao()

    @Provides
    @Singleton
    fun provideCachedPlaylistDao(database: SubiDatabase): CachedPlaylistDao = database.cachedPlaylistDao()

    @Provides
    @Singleton
    fun provideApiCacheDao(database: SubiDatabase): ApiCacheDao = database.apiCacheDao()
}
