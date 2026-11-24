package ru.lazarus.subi.data.di

import android.content.Context
import android.net.Uri
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

/**
 * Дисковый кэш аудио (docs/PLAN.md «Фаза 6+ — офлайн»).
 *
 * Проигранные треки остаются на диске, поэтому повторное воспроизведение
 * (и воспроизведение без сети) не требует повторной загрузки с сервера.
 * Ограничение размера — [MAX_CACHE_BYTES], старые данные вытесняются LRU.
 */
@Module
@InstallIn(SingletonComponent::class)
object PlaybackCacheModule {
    private const val CACHE_DIR = "audio_stream_cache"
    private const val MAX_CACHE_BYTES = 512L * 1024 * 1024 // 512 МиБ

    @Provides
    @Singleton
    fun provideAudioCache(
        @ApplicationContext context: Context,
    ): Cache = SimpleCache(
        File(context.cacheDir, CACHE_DIR),
        LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES),
        StandaloneDatabaseProvider(context),
    )

    /**
     * Источник данных для ExoPlayer: сначала кэш, потом сеть.
     *
     * Ключ кэша — URL без авторизационных параметров: соль `s` и токен `t`
     * у Subsonic меняются на каждый запрос, иначе кэш никогда не попадал бы.
     */
    @Provides
    @Singleton
    fun provideCacheDataSourceFactory(
        @ApplicationContext context: Context,
        cache: Cache,
    ): CacheDataSource.Factory {
        val keyFactory =
            CacheKeyFactory { dataSpec ->
                val uri: Uri = dataSpec.uri
                if (uri.scheme == "file" || uri.scheme == "content") {
                    uri.toString()
                } else {
                    val stable = uri.buildUpon().clearQuery()
                    uri.queryParameterNames
                        .filterNot { it in AUTH_PARAMS }
                        .forEach { name ->
                            uri.getQueryParameter(name)?.let { stable.appendQueryParameter(name, it) }
                        }
                    stable.build().toString()
                }
            }
        return CacheDataSource
            .Factory()
            .setCache(cache)
            .setCacheKeyFactory(keyFactory)
            .setUpstreamDataSourceFactory(DefaultDataSource.Factory(context))
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    private val AUTH_PARAMS = setOf("u", "t", "s", "v", "c", "f")
}
