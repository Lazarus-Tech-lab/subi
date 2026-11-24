package ru.lazarus.subi.service

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import ru.lazarus.subi.data.prefs.SettingsStore
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import ru.lazarus.subi.subsonic.Song
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Решает, нужно ли запускать фоновое кэширование избранного.
 *
 * Сервис с уведомлением запускается только если появились ещё не скачанные
 * треки: при обычном запуске приложения с уже заполненным кэшем сверка
 * идёт в фоне, без уведомлений.
 */
@Singleton
class FavoriteCacheScheduler
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val settingsStore: SettingsStore,
    private val clientFactory: SubsonicClientFactory,
    private val musicCache: MusicCacheRepository,
) {
    suspend fun startIfNeeded(favorites: List<Song>? = null) {
        if (!settingsStore.settings.first().autoCacheFavorites) return

        // Если список уже получен экраном избранного — не ходим на сервер ещё раз
        val songs =
            favorites
                ?: runCatching { clientFactory.get()?.getStarred2()?.song }.getOrNull()
                ?: return

        val cachedIds =
            musicCache
                .cachedTracks()
                .first()
                .map { it.id }
                .toSet()
        if (songs.any { it.id !in cachedIds }) {
            FavoriteCacheService.start(context)
        }
    }
}
