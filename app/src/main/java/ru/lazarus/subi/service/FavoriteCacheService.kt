package ru.lazarus.subi.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.lazarus.subi.R
import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.model.toPlaybackTrack
import ru.lazarus.subi.domain.repository.MusicCacheRepository
import javax.inject.Inject

/**
 * Фоновая загрузка избранных треков с уведомлением о прогрессе.
 *
 * Запускается при включении авто-кэша в настройках, при старте приложения
 * (если настройка включена) и при обновлении избранного. Уже скачанные треки
 * пропускаются — повторно сеть не трогаем.
 */
@AndroidEntryPoint
class FavoriteCacheService : Service() {

    @Inject lateinit var clientFactory: SubsonicClientFactory
    @Inject lateinit var musicCache: MusicCacheRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var cancelled = false

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Кэширование избранного", 0, 0))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            cancelled = true
            stopSelf()
            return START_NOT_STICKY
        }

        val albumId = intent?.getStringExtra(EXTRA_ALBUM_ID)
        scope.launch {
            runCatching { if (albumId != null) cacheAlbum(albumId) else cacheFavorites() }
                .onFailure { error ->
                    android.util.Log.e(TAG, "Кэширование: ${error.message}")
                    showFinal("Ошибка кэширования: ${error.message ?: "неизвестно"}")
                }
        }
        return START_NOT_STICKY
    }

    /** Скачать все треки альбома (контекстное меню альбома). */
    private suspend fun cacheAlbum(albumId: String) {
        val client = clientFactory.get() ?: error("Нет активной сессии сервера")
        val songs = client.getAlbum(albumId).song.map { it.toPlaybackTrack() }
        val pending = songs.filterNot { musicCache.isCached(it.id) }
        if (pending.isEmpty()) {
            showFinal("Альбом уже скачан")
            return
        }
        pending.forEachIndexed { index, track ->
            if (cancelled) return
            updateNotification(index + 1, pending.size, track.title)
            runCatching { musicCache.download(track) }
                .onFailure { android.util.Log.w(TAG, "Трек ${track.title}: ${it.message}") }
        }
        if (!cancelled) showFinal("Готово: загружено ${pending.size} треков альбома")
    }

    private suspend fun cacheFavorites() {
        val client = clientFactory.get() ?: error("Нет активной сессии сервера")
        val all = client.getStarred2().song
        val pending = all.filterNot { musicCache.isCached(it.id) }

        if (pending.isEmpty()) {
            showFinal("Все избранные треки уже скачаны")
            return
        }

        pending.forEachIndexed { index, song ->
            if (cancelled) return
            updateNotification(index + 1, pending.size, song.title)
            runCatching { musicCache.download(song.toPlaybackTrack()) }
                .onFailure { android.util.Log.w(TAG, "Трек ${song.title}: ${it.message}") }
        }

        if (!cancelled) showFinal("Готово: загружено ${pending.size} треков")
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Кэширование музыки",
            NotificationManager.IMPORTANCE_LOW,
        ).apply { description = "Прогресс загрузки треков в офлайн-кэш" }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(title: String, done: Int, total: Int): Notification {
        val cancel = PendingIntent.getService(
            this,
            0,
            Intent(this, FavoriteCacheService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(if (total > 0) "$done из $total треков" else "Подготовка…")
            .setProgress(total, done, total == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_delete, "Отмена", cancel)
            .build()
    }

    private fun updateNotification(done: Int, total: Int, currentTitle: String) {
        NotificationManagerCompat.from(this).notify(
            NOTIFICATION_ID,
            buildNotification("Кэширование: $currentTitle", done, total),
        )
    }

    private fun showFinal(text: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Кэш избранного")
            .setContentText(text)
            .setOngoing(false)
            .build()
        NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        stopForeground(STOP_FOREGROUND_DETACH)
        scope.launch {
            delay(3000)
            stopSelf()
        }
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "SubiCacheService"
        private const val CHANNEL_ID = "music_cache"
        private const val NOTIFICATION_ID = 2001
        private const val ACTION_CANCEL = "ru.lazarus.subi.action.CANCEL_CACHE"
        private const val EXTRA_ALBUM_ID = "album_id"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) = start(context, null)

        /** Скачать альбом по id с тем же уведомлением о прогрессе. */
        fun startAlbum(context: Context, albumId: String) = start(context, albumId)

        private fun start(context: Context, albumId: String?) {
            if (isRunning) return
            val intent = Intent(context, FavoriteCacheService::class.java).apply {
                if (albumId != null) putExtra(EXTRA_ALBUM_ID, albumId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
