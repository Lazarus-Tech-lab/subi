package ru.lazarus.subi.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import ru.lazarus.subi.data.repo.AuthRepositoryImpl
import ru.lazarus.subi.domain.repository.AuthRepository

/** Привязка domain-контрактов к реализациям в data-слое. */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository
}
