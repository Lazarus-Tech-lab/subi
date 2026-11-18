package ru.lazarus.subi.data.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ru.lazarus.subi.data.db.SubiDatabase
import ru.lazarus.subi.data.db.dao.CachedTrackDao
import javax.inject.Singleton

/** Room и DAO — синглтоны на всём времени жизни процесса. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SubiDatabase =
        Room.databaseBuilder(context, SubiDatabase::class.java, "subi.db").build()

    @Provides
    @Singleton
    fun provideCachedTrackDao(database: SubiDatabase): CachedTrackDao =
        database.cachedTrackDao()
}
