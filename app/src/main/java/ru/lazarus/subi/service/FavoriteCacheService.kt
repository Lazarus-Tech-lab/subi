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
import ru.lazarus.subi.domain.model.DownloadedCollection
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

    // Загрузка — сетевой/дисковый IO, главный поток должен оставаться свободным
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var cancelled = false

    /** Очередь запросов: не теряем «Скачать альбом», если сервис уже занят. */
    private var workerActive = false
    private var currentNotification: Notification? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createChannel()
        currentNotification = buildNotification("Кэширование избранного", 0, 0)
        startForeground(NOTIFICATION_ID, currentNotification!!)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            cancelled = true
            synchronized(queue) { queue.clear() }
            stopSelf()
            return START_NOT_STICKY
        }

        // Повторный startForegroundService на работающем сервисе: подтверждаем
        // foreground (иначе система ждёт startForeground в течение 5 секунд).
        currentNotification?.let { startForeground(NOTIFICATION_ID, it) }
        drain()
        return START_NOT_STICKY
    }

    /** Выполняет запросы из очереди по одному, пока есть работа. */
    private fun drain() {
        if (workerActive) return
        workerActive = true
        scope.launch {
            try {
                while (!cancelled) {
                    val request = synchronized(queue) { queue.removeFirstOrNull() } ?: break
                    // После предыдущей задачи foreground был снят — восстанавливаем
                    currentNotification?.let { startForeground(NOTIFICATION_ID, it) }
                    lastSummary = "Готово"
                    val result = runCatching {
                        when {
                            request.albumId != null ->
                                cacheCollection(request.albumId, isAlbum = true)
                            request.playlistId != null ->
                                cacheCollection(request.playlistId, isAlbum = false)
                            request.favoriteAlbums -> cacheFavoriteAlbums()
                            else -> cacheFavorites()
                        }
                    }
                    result.onFailure { error ->
                        android.util.Log.e(TAG, "Кэширование: ${error.message}")
                        notifyFinal("Ошибка кэширования: ${error.message ?: "неизвестно"}")
                    }
                    if (result.isSuccess && !cancelled) notifyFinal(result.getOrNull().orEmpty())
                }
            } finally {
                workerActive = false
                if (!cancelled && synchronized(queue) { queue.isEmpty() }) stopLater()
            }
        }
    }

    /** Последняя сводка, чтобы показать её, если новый запрос пришёл во время паузы. */
    private var lastSummary: String = "Готово"

    /** Скачать альбом или плейлист целиком (контекстное меню). */
    private suspend fun cacheCollection(id: String, isAlbum: Boolean): String {
        val client = clientFactory.get() ?: error("Нет активной сессии сервера")
        val tracks: List<ru.lazarus.subi.domain.model.PlaybackTrack>
        val name: String
        val coverArt: String?
        if (isAlbum) {
            val album = client.getAlbum(id)
            // Сохраняем шапку и список треков отдельной таблицей — иначе
            // скачанный альбом нельзя открыть без сети
            musicCache.saveAlbum(album)
            tracks = album.song.map { it.toPlaybackTrack() }
            name = album.name
            coverArt = album.coverArt
        } else {
            val playlist = client.getPlaylist(id)
            tracks = playlist.entry.map { it.toPlaybackTrack() }
            name = playlist.name
            coverArt = playlist.coverArt
        }

        val pending = tracks.filterNot { musicCache.isCached(it.id) }
        if (pending.isEmpty()) {
            musicCache.markCollection(
                DownloadedCollection(id, name, coverArt, tracks.size, isAlbum),
            )
            lastSummary = "Уже скачано: $name"
            return lastSummary
        }
        var failedCount = 0
        pending.forEachIndexed { index, track ->
            if (cancelled) return lastSummary
            updateNotification(index + 1, pending.size, track.title)
            runCatching { musicCache.download(track) }
                .onFailure {
                    failedCount++
                    android.util.Log.w(TAG, "Трек ${track.title}: ${it.message}")
                }
        }
        if (cancelled) return lastSummary
        musicCache.markCollection(
            DownloadedCollection(id, name, coverArt, tracks.size, isAlbum),
        )
        lastSummary = if (failedCount == 0) {
            "Готово: загружено ${pending.size} треков — $name"
        } else {
            "Скачано ${pending.size - failedCount} из ${pending.size} треков — $name"
        }
        return lastSummary
    }

    private suspend fun cacheFavorites(): String {
        val client = clientFactory.get() ?: error("Нет активной сессии сервера")
        val all = client.getStarred2().song
        // Треки избранных альбомов могут быть уже скачаны — сохраняем и
        // данные самих альбомов, чтобы их можно было открыть офлайн
        all.mapNotNull { it.albumId }.distinct().forEach { albumId ->
            runCatching { musicCache.saveAlbum(client.getAlbum(albumId)) }
        }
        val pending = all.filterNot { musicCache.isCached(it.id) }

        if (pending.isEmpty()) {
            lastSummary = "Все избранные треки уже скачаны"
            return lastSummary
        }

        var failedCount = 0
        pending.forEachIndexed { index, song ->
            if (cancelled) return lastSummary
            updateNotification(index + 1, pending.size, song.title)
            runCatching { musicCache.download(song.toPlaybackTrack()) }
                .onFailure {
                    failedCount++
                    android.util.Log.w(TAG, "Трек ${song.title}: ${it.message}")
                }
        }

        lastSummary = if (failedCount == 0) {
            "Готово: загружено ${pending.size} треков"
        } else {
            "Скачано ${pending.size - failedCount} из ${pending.size} треков"
        }
        return lastSummary
    }

    /**
     * Скачать избранные альбомы целиком. Каждый альбом добавляется в реестр
     * загруженных коллекций, поэтому появится в разделе «Скачанное».
     */
    private suspend fun cacheFavoriteAlbums(): String {
        val client = clientFactory.get() ?: error("Нет активной сессии сервера")
        val albums = client.getStarred2().album
        if (albums.isEmpty()) {
            lastSummary = "В избранном нет альбомов"
            return lastSummary
        }

        var failedCount = 0
        albums.forEach { album ->
            if (cancelled) return lastSummary
            runCatching { cacheCollection(album.id, isAlbum = true) }
                .onFailure {
                    failedCount++
                    android.util.Log.w(TAG, "Альбом ${album.name}: ${it.message}")
                }
        }
        lastSummary = if (failedCount == 0) {
            "Избранные альбомы скачаны: ${albums.size}"
        } else {
            "Альбомы: скачано ${albums.size - failedCount} из ${albums.size}"
        }
        return lastSummary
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
        val notification = buildNotification("Кэширование: $currentTitle", done, total)
        currentNotification = notification
        NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
    }

    /** Итоговое уведомление (успех / частичный успех / ошибка). */
    private fun notifyFinal(text: String) {
        if (cancelled) return
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Кэш избранного")
            .setContentText(text)
            .setOngoing(false)
            .build()
        currentNotification = notification
        NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        stopForeground(STOP_FOREGROUND_DETACH)
    }

    /** Гасим сервис через паузу — но не если за это время пришла новая работа. */
    private fun stopLater() {
        scope.launch {
            delay(3000)
            val hasWork = synchronized(queue) { queue.isNotEmpty() } || workerActive
            if (!hasWork && !cancelled) stopSelf()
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

        private data class Request(
            val albumId: String? = null,
            val playlistId: String? = null,
            val favoriteAlbums: Boolean = false,
        )

        /** Очередь запросов: сервис один, запросов может быть несколько. */
        private val queue = ArrayDeque<Request>()

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) = start(context, Request())

        /** Скачать альбом по id с тем же уведомлением о прогрессе. */
        fun startAlbum(context: Context, albumId: String) =
            start(context, Request(albumId = albumId))

        /** Скачать плейлист по id. */
        fun startPlaylist(context: Context, playlistId: String) =
            start(context, Request(playlistId = playlistId))

        /** Скачать все избранные альбомы целиком (настройка «Кэшировать избранные альбомы»). */
        fun startFavoriteAlbums(context: Context) =
            start(context, Request(favoriteAlbums = true))

        private fun start(context: Context, request: Request) {
            synchronized(queue) { queue.addLast(request) }
            val intent = Intent(context, FavoriteCacheService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
