package ru.lazarus.subi.data.di

import android.content.Context
import android.content.pm.ApplicationInfo
import coil3.ImageLoader
import coil3.ImageLoader.Builder
import coil3.disk.DiskCache
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import okio.Path.Companion.toOkioPath
import ru.lazarus.subi.data.image.SubsonicCoverArtFetcher
import ru.lazarus.subi.data.session.SessionStore
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/**
 * Сетевые зависимости. AuthInterceptor здесь НЕ создаётся: он привязан
 * к учётным данным конкретного клиента и добавляется в [SubsonicClient].
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    /** JSON: неизвестные поля игнорируем (совместимость с OpenSubsonic). */
    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    /** Базовый клиент: таймауты 15 с (docs/API.md §1), лог — только debug. */
    @Provides
    @Singleton
    fun provideOkHttpClient(
        @ApplicationContext context: Context,
    ): OkHttpClient {
        val logging =
            HttpLoggingInterceptor().apply {
                level =
                    if (isDebugBuild(context)) {
                        HttpLoggingInterceptor.Level.BODY
                    } else {
                        HttpLoggingInterceptor.Level.NONE
                    }
            }
        return OkHttpClient
            .Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    /**
     * Coil ImageLoader: скачивает обложки (`getCoverArt`) с Subsonic-авторизацией
     * через [SubsonicCoverArtFetcher.Factory] (memory + disk cache).
     *
     * Дисковой кэш — в `cacheDir/image_cache` (по умолчанию Coil кладёт его в
     * системный temp, который может быть очищен в любой момент).
     */
    @Provides
    @Singleton
    fun provideSubsonicImageLoader(
        @ApplicationContext context: Context,
        sessionStore: SessionStore,
        okHttpClient: OkHttpClient,
    ): ImageLoader = ImageLoader
        .Builder(context)
        .components {
            add(SubsonicCoverArtFetcher.Factory(sessionStore, okHttpClient))
        }.diskCache(
            DiskCache
                .Builder()
                .directory(context.cacheDir.toOkioPath() / "image_cache")
                .build(),
        ).build()

    private fun isDebugBuild(context: Context): Boolean = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
}
