package ru.lazarus.subi.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import ru.lazarus.subi.data.repo.AuthRepositoryImpl
import ru.lazarus.subi.data.repo.CatalogRepositoryImpl
import ru.lazarus.subi.data.repo.MediaAnnotationRepositoryImpl
import ru.lazarus.subi.data.repo.MusicCacheRepositoryImpl
import ru.lazarus.subi.data.repo.PlayerExtrasRepositoryImpl
import ru.lazarus.subi.data.repo.PlaylistRepositoryImpl
import ru.lazarus.subi.data.repo.ProfileRepositoryImpl
import ru.lazarus.subi.data.repo.RoomSubsonicResponseCache
import ru.lazarus.subi.data.repo.SearchRepositoryImpl
import ru.lazarus.subi.data.repo.ServerStatusRepositoryImpl
import ru.lazarus.subi.domain.repository.AuthRepository
import ru.lazarus.subi.domain.repository.CatalogRepository
import ru.lazarus.subi.domain.repository.MediaAnnotationRepository
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.domain.repository.PlayerExtrasRepository
import ru.lazarus.subi.domain.repository.PlaylistRepository
import ru.lazarus.subi.domain.repository.ProfileRepository
import ru.lazarus.subi.domain.repository.SearchRepository
import ru.lazarus.subi.domain.repository.ServerStatusRepository
import ru.lazarus.subi.subsonic.SubsonicResponseCache
import javax.inject.Singleton

/** Привязка domain-контрактов к реализациям в data-слое. */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindMusicCacheRepository(impl: MusicCacheRepositoryImpl): MusicCacheRepository

    @Binds
    @Singleton
    abstract fun bindCatalogRepository(impl: CatalogRepositoryImpl): CatalogRepository

    @Binds
    @Singleton
    abstract fun bindPlaylistRepository(impl: PlaylistRepositoryImpl): PlaylistRepository

    @Binds
    @Singleton
    abstract fun bindSearchRepository(impl: SearchRepositoryImpl): SearchRepository

    @Binds
    @Singleton
    abstract fun bindMediaAnnotationRepository(impl: MediaAnnotationRepositoryImpl): MediaAnnotationRepository

    @Binds
    @Singleton
    abstract fun bindPlayerExtrasRepository(impl: PlayerExtrasRepositoryImpl): PlayerExtrasRepository

    @Binds
    @Singleton
    abstract fun bindProfileRepository(impl: ProfileRepositoryImpl): ProfileRepository

    @Binds
    @Singleton
    abstract fun bindServerStatusRepository(impl: ServerStatusRepositoryImpl): ServerStatusRepository

    @Binds
    @Singleton
    abstract fun bindSubsonicResponseCache(impl: RoomSubsonicResponseCache): SubsonicResponseCache
}
